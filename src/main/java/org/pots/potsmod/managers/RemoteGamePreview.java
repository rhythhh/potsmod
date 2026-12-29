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
import java.util.concurrent.atomic.AtomicBoolean;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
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
   private static final AtomicBoolean BUSY = new AtomicBoolean(false);
   private static volatile String pairCode = "";
   private static volatile String shareId;
   private static volatile String sourceToken;
   private static volatile long generation;
   private static volatile long nextAt;
   private static volatile long until;
   private static volatile boolean starting;
   private RemoteGamePreview() {}

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(RemoteGamePreview::tick);
      ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> stop());
      HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("potsmod","game_preview_notice"), (graphics, delta) -> {
         if (shareId == null) return;
         Minecraft mc = Minecraft.getInstance();
         String text = "POTS · SHARING ON — stop in General";
         int w = mc.font.width(text);
         graphics.fill(6, 6, 14+w, 21, 0xD046241C);
         graphics.drawString(mc.font, text, 10, 10, 0xFFFFDD9C, true);
      });
   }

   public static String getPairCode() { return pairCode; }
   public static void setPairCode(String value) {
      pairCode = value == null ? "" : value.trim().replaceAll("\\s", "");
      if (pairCode.length() > 32) pairCode = pairCode.substring(0,32);
   }
   public static boolean isEnabled() { return starting || shareId != null; }

   public static void requestStart() {
      Minecraft mc=Minecraft.getInstance();
      if (mc == null || mc.player == null || mc.level == null || isEnabled() || !BackendManager.isRemoteControlAllowed()) return;
      if(mc.options.hideGui){notice("Show the game HUD before starting preview sharing.");return;}
      String code=pairCode;
      if (!code.matches("[A-Za-z0-9_-]{32}")) { notice("Enter the one-time pairing code from your private Remote Control page first."); return; }
      Screen previous=mc.screen;
      mc.setScreen(new ConfirmScreen(consent -> {
         if (!consent) { mc.setScreen(previous); return; }
         String session=BackendManager.getSessionToken();
         if (!BackendManager.isRemoteControlAllowed() || session==null || mc.level==null) { mc.setScreen(previous); notice("Remote Control is not authorized."); return; }
         pairCode="";
         mc.setScreen(null);
         start(session,code);
      }, Component.literal("Share your Minecraft game?"), Component.literal("Your Minecraft game frames (including visible game chat) will be sent to your paired personal website viewer about every 5 seconds, for up to one hour. No desktop capture. Sharing is visible in the HUD and stops when you disconnect or turn it off."), Component.literal("Start sharing"), Component.literal("Cancel")));
   }

   private static synchronized void start(String session,String code) {
      if (isEnabled()) return;
      long run=++generation;starting=true;BUSY.set(false);
      notice("Connecting game preview…");
      WORKER.execute(() -> {
         String granted=null;
         try {
            JsonObject body=new JsonObject();body.addProperty("code",code);
            Reply r=request("start",session,null,"application/json",body.toString().getBytes(StandardCharsets.UTF_8));
            if (r.status==200) {
               JsonObject reply=JsonParser.parseString(new String(r.body,StandardCharsets.UTF_8)).getAsJsonObject();
               if (reply.has("id")) {
                  String value=reply.get("id").getAsString();
                  if (value.matches("[A-Za-z0-9_-]{32}")) granted=value;
               }
            }
         } catch(Exception ignored) {}
         final String id=granted;
         Minecraft.getInstance().execute(() -> {
            synchronized(RemoteGamePreview.class) {
               if(run!=generation || !starting || id==null || !BackendManager.isRemoteControlAllowed() || !session.equals(BackendManager.getSessionToken())) {
                  if(run==generation){starting=false;notice("Could not start preview. Generate a fresh pairing code and retry.");}
                  if(id!=null) WORKER.execute(()->sendStop(session,id));
                  return;
               }
               sourceToken=session; shareId=id;starting=false;nextAt=0;until=System.currentTimeMillis()+60L*60_000L;
               notice("Game preview sharing ON. Use Potsmod → Remote Control to stop.");
            }
         });
      });
   }

   public static synchronized void stop() {
      pairCode="";
      if (!isEnabled()) return;
      generation++;starting=false;
      String prior=shareId,session=sourceToken;
      shareId=null;sourceToken=null;nextAt=0;until=0;
      if(prior!=null && session!=null) WORKER.execute(()->sendStop(session,prior));
      notice("Game preview sharing OFF.");
   }
   private static void sendStop(String session,String id) {
      try { request("stop",session,id,"application/json",new byte[0]); } catch(Exception ignored) {}
   }

   private static void tick(Minecraft mc) {
      String id=shareId,session=sourceToken;
      if (id==null) return;
      if (!BackendManager.isRemoteControlAllowed() || session==null || !session.equals(BackendManager.getSessionToken()) || mc.level==null || mc.player==null || System.currentTimeMillis()>=until) {stop();return;}
      // Never capture settings, pairing UI, title screen, or a game with its visibility indicator hidden.
      if(mc.options.hideGui){stop();return;}
      if(mc.screen!=null)return;
      long now=System.currentTimeMillis();
      if(BUSY.get()&&now>nextAt+12_000){stop();return;}
      if(now<nextAt || !BUSY.compareAndSet(false,true))return;
      nextAt=now+5000;long run=generation;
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
                     if(reply.status==401||reply.status==403||reply.status==409)mc.execute(()->{if(run==generation)stop();});
                  }catch(Exception ignored){}finally{BUSY.set(false);}
               });
            }catch(RuntimeException e){image.close();BUSY.set(false);}
         });
      } catch(RuntimeException e){BUSY.set(false);}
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
