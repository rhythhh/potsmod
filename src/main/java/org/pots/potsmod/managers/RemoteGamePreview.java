package org.pots.potsmod.managers;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import org.pots.potsmod.gui.screen.PreviewPairScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * An explicitly paired, one-way preview of the Minecraft framebuffer only.
 * Never starts from a server request, never starts at boot, and never handles commands.
 */
public final class RemoteGamePreview {
   private static final String BASE = BackendManager.BACKEND_BASE + "/api/mod/remote-control/";
   private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "Potsmod-GamePreview"); t.setDaemon(true); return t;
   });
   private static final AtomicLong BUSY_RUN = new AtomicLong(-1);
   private static volatile long nextStatusAt;
   private static volatile String lastStatus = "Not sharing.";
   private static volatile String shareId;
   private static volatile String sourceToken;
   private static volatile long generation;
   private static volatile long nextAt;
   private static volatile long until;
   private static volatile boolean starting;
   private RemoteGamePreview() {}

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(RemoteGamePreview::tick);
      ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> stop("Disconnected from the game."));
      HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("potsmod","game_preview_notice"), (graphics, delta) -> {
         if (shareId == null) return;
         Minecraft mc = Minecraft.getInstance();
         String text = "Sharing";
         int w = mc.font.width(text);
         graphics.fill(4,4,18+w,17,0xED282424);
         graphics.fill(7,8,11,12,0xFFFF7669);
         graphics.drawString(mc.font,text,14,6,0xFFFFFFFF,false);
      });
   }

   public static boolean isEnabled() { return starting || shareId != null; }
   public static boolean isStarting() { return starting; }
   public static String status() { return lastStatus; }

   public static void requestStart() { if (!isEnabled()) openPairScreen(); }
   public static void openPairScreen() {
      Minecraft mc = Minecraft.getInstance();
      if (mc == null || mc.player == null || mc.level == null || !BackendManager.isRemoteControlAllowed()) return;
      if (!(mc.screen instanceof PreviewPairScreen)) mc.setScreen(new PreviewPairScreen(mc.screen));
   }

   /** Invoked by the local Start sharing button, never by the backend. */
   public static synchronized void startFromScreen(PreviewPairScreen form, String code) {
      Minecraft mc=Minecraft.getInstance();
      if (mc.screen != form || isEnabled()) return;
      String session=BackendManager.getSessionToken();
      if (!BackendManager.isRemoteControlAllowed() || session==null || mc.level==null || mc.player==null) {
         form.feedback("Game session not authorized. Check your account access."); return;
      }
      if(mc.options.hideGui) { form.feedback("Show your game HUD before starting."); return; }
      if(code==null || !code.matches("[A-Za-z0-9_-]{32}")) { form.feedback("Paste the full 32-character code from your dashboard."); return; }
      long run=++generation;starting=true;BUSY_RUN.set(-1);
      lastStatus="Connecting…";
      form.feedback(lastStatus);
      WORKER.execute(() -> {
         String granted=null;
         int http=0;
         try {
            JsonObject body=new JsonObject();body.addProperty("code",code);
            Reply r=request("start",session,null,"application/json",body.toString().getBytes(StandardCharsets.UTF_8));
            http=r.status;
            if (r.status==200) {
               JsonObject reply=JsonParser.parseString(new String(r.body,StandardCharsets.UTF_8)).getAsJsonObject();
               if (reply.has("id")) {
                  String value=reply.get("id").getAsString();
                  if (value.matches("[A-Za-z0-9_-]{32}")) granted=value;
               }
            }
         } catch(Exception ignored) {}
         final String id=granted;
         final int result=http;
         Minecraft.getInstance().execute(() -> {
            synchronized(RemoteGamePreview.class) {
               if(run!=generation || !starting || id==null || mc.screen!=form || !BackendManager.isRemoteControlAllowed() || !session.equals(BackendManager.getSessionToken()) || mc.options.hideGui || mc.level==null || mc.player==null) {
                  if(run==generation){
                     starting=false;
                     lastStatus=switch(result) {
                        case 401 -> "Game session not authorized. Check your account access.";
                        case 403 -> "Code expired, used, or mistyped. Copy a new one.";
                        case 429,503 -> "Service busy. Try again shortly.";
                        case 200 -> "Game session changed. Pair again to share.";
                        default -> "Could not connect. Check your connection and retry.";
                     };
                     if(mc.screen==form) form.feedback(lastStatus);
                  }
                  if(id!=null) WORKER.execute(()->sendStop(session,id));
                  return;
               }
               sourceToken=session; shareId=id;starting=false;nextAt=0;nextStatusAt=0;
               until=System.currentTimeMillis()+60L*60_000L;
               lastStatus="Sharing from this game.";
               mc.setScreen(null); // Only after the explicit local start has succeeded.
               notice("Sharing your game. Stop in General → Remote Control.");

            }
         });
      });
   }

   public static void stop() { stop("Local session stopped."); }
   private static synchronized void stop(String reason) {
      if (!isEnabled()) return;
      generation++;starting=false;
      String prior=shareId,session=sourceToken;
      shareId=null;sourceToken=null;nextAt=0;nextStatusAt=0;until=0;
      lastStatus=reason;
      if(prior!=null && session!=null) WORKER.execute(()->sendStop(session,prior));
      notice("Game preview off: " + reason);
   }
   private static void sendStop(String session,String id) {
      try { request("stop",session,id,"application/json",new byte[0]); } catch(Exception ignored) {}
   }

   private static void tick(Minecraft mc) {
      String id=shareId,session=sourceToken;
      if (id==null) return;
      long now=System.currentTimeMillis(),run=generation;
      if (!BackendManager.isRemoteControlAllowed() || session==null || !session.equals(BackendManager.getSessionToken())) {stop("Account access or game session changed.");return;}
      if (mc.level==null || mc.player==null) {stop("Disconnected from the game.");return;}
      if (now>=until) {stop("The one-hour session ended.");return;}
      if (mc.options.hideGui) {stop("The sharing indicator was hidden (F1).");return;}
      if(mc.screen!=null) {
         // No images in menus. Keep only the already-consented session alive.
         if(now>=nextStatusAt && BUSY_RUN.compareAndSet(-1,run)) {
            nextStatusAt=now+5000;
            WORKER.execute(()->{
               try {
                  if (run==generation && id.equals(shareId)) {
                     Reply p=request("status",session,id,"application/json",new byte[0]);
                     interpretStatus(mc,run,p.status);
                  }
               }catch(Exception ignored){}finally{BUSY_RUN.compareAndSet(run,-1);}
            });
         }
         return;
      }
      if(BUSY_RUN.get()==run && now>Math.max(nextAt,nextStatusAt)+12_000){stop("Preview upload timed out.");return;}
      if(now<nextAt || !BUSY_RUN.compareAndSet(-1,run))return;
      nextAt=now+5000;
      try {
         Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> {
            try {
               WORKER.execute(() -> {
                  try (NativeImage capture=image) {
                     if (run!=generation || !id.equals(shareId)) return;
                     int w=capture.getWidth(),h=capture.getHeight();
                     if(w<=0||h<=0) return;
                     double scale=Math.min(1.0,Math.min(800.0/w,450.0/h));
                     int width=Math.max(1,(int)(w*scale)),height=Math.max(1,(int)(h*scale));
                     BufferedImage downsampled=new BufferedImage(width,height,BufferedImage.TYPE_INT_RGB);
                     for(int y=0;y<height;y++)for(int x=0;x<width;x++)downsampled.setRGB(x,y,capture.getPixel(Math.min(w-1,x*w/width),Math.min(h-1,y*h/height)));
                     ByteArrayOutputStream out=new ByteArrayOutputStream();
                     if(!ImageIO.write(downsampled,"jpg",out)||out.size()>384*1024 || run!=generation || !id.equals(shareId)) return;
                     Reply reply=request("frame",session,id,"image/jpeg",out.toByteArray());
                     interpretStatus(mc,run,reply.status);
                  }catch(Exception ignored){}finally{BUSY_RUN.compareAndSet(run,-1);}
               });
            }catch(RuntimeException e){image.close();BUSY_RUN.compareAndSet(run,-1);}
         });
      } catch(RuntimeException e){BUSY_RUN.compareAndSet(run,-1);}
   }

   private static void interpretStatus(Minecraft mc,long run,int status) {
      String reason=switch(status) {
         case 401,403 -> "Game session or access was revoked.";
         case 409 -> "Sharing was stopped on the website or the session expired.";
         default -> null;
      };
      if(reason!=null)mc.execute(()->{if(run==generation)stop(reason);});
   }

   private record Reply(int status,byte[] body) {}
   private static Reply request(String action,String session,String id,String type,byte[] body) throws Exception {
      HttpURLConnection connection=BackendManager.openBackendConnection(URI.create(BASE+action).toURL());
      try{
         connection.setConnectTimeout(2500);connection.setReadTimeout(3500);
         connection.setInstanceFollowRedirects(false);connection.setUseCaches(false);
         connection.setRequestMethod("POST");connection.setRequestProperty("x-session-token",session);
         if(id!=null)connection.setRequestProperty("x-share-id",id);
         connection.setRequestProperty("Content-Type",type);
         connection.setDoOutput(true);connection.setFixedLengthStreamingMode(body.length);
         try(OutputStream out=connection.getOutputStream()){out.write(body);}
         int status=connection.getResponseCode();
         try(InputStream in=status>=200&&status<300?connection.getInputStream():connection.getErrorStream()){
            return new Reply(status,in==null?new byte[0]:in.readNBytes(4096));
         }
      }finally{connection.disconnect();}
   }
   private static void notice(String text) {
      Minecraft mc=Minecraft.getInstance();if(mc!=null)mc.execute(()->{if(mc.player!=null)mc.player.displayClientMessage(Component.literal(text),false);});
   }
}
