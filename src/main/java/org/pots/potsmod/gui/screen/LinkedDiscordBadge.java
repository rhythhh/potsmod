package org.pots.potsmod.gui.screen;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.ByteBuffer;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.pots.potsmod.gui.theme.FarmGui;
import org.pots.potsmod.managers.BackendManager;

/** Screen-local, self-only profile. No public lookup by Minecraft/Discord name. */
final class LinkedDiscordBadge {
    private static final ExecutorService WORKER=Executors.newSingleThreadExecutor(r->{
        Thread thread=new Thread(r,"Potsmod-DiscordProfile");thread.setDaemon(true);return thread;
    });
    private static final Identifier TEXTURE=Identifier.fromNamespaceAndPath("potsmod","own_discord_avatar");
    private String session, displayName, avatarUrl;
    private boolean registered, pending;
    private int width, height, generation;
    private long nextCheck;

    void render(GuiGraphics g,Font font,int x,int y,int available) {
        Minecraft mc=Minecraft.getInstance();
        String token=BackendManager.getSessionToken();
        if(token==null || token.isBlank()) {
            if(session!=null || registered || pending) clear(mc);
            return;
        }
        if(!Objects.equals(session,token)) {clear(mc);session=token;}
        long now=System.nanoTime();
        if(!pending && now>=nextCheck) {
            pending=true;
            int request=generation;
            String cached=registered?avatarUrl:null;
            WORKER.execute(()->{
                Result result=null;
                try {result=get(token,cached);} catch(Exception ignored) {}
                Result response=result;
                mc.execute(()->apply(mc,token,request,response));
            });
        }
        if(displayName==null || available<18)return;
        int dimension=Math.min(20,available);
        if(registered)g.blit(RenderPipelines.GUI_TEXTURED,TEXTURE,x,y,0F,0F,dimension,dimension,width,height,width,height);
        int inset=registered?dimension+5:0;
        if(available-inset>=16)FarmGui.text(g,font,displayName,x+inset,y+(dimension-9)/2,available-inset,0xffece0cc);
    }

    private void apply(Minecraft mc,String token,int request,Result result) {
        if(request!=generation || !Objects.equals(session,token) ||
           !Objects.equals(BackendManager.getSessionToken(),token)) {
           if(result!=null && result.image()!=null) result.image().close();
           if(request==generation) clear(mc);
           return;
        }
        pending=false;
        nextCheck=System.nanoTime()+(result==null?15L:45L)*1_000_000_000L;
        if(result==null || result.name()==null) {clearTexture(mc);return;}
        if(result.image()==null) {
            if(!registered || !Objects.equals(result.url(),avatarUrl))clearTexture(mc);
            displayName=result.name();avatarUrl=result.url();
            return;
        }
        clearTexture(mc);
        NativeImage image=result.image();
        width=image.getWidth();height=image.getHeight();
        DynamicTexture texture=null;
        try {
            texture=new DynamicTexture(()->"potsmod_own_discord_avatar",image);
            mc.getTextureManager().register(TEXTURE,texture);
            registered=true;displayName=result.name();avatarUrl=result.url();
        } catch(RuntimeException ignored) {
            if(texture!=null)texture.close();else image.close();
            clearTexture(mc);displayName=result.name();avatarUrl=result.url();
        }
    }

    void clear(Minecraft mc) {
        generation++;
        pending=false;
        session=null;
        nextCheck=0;
        clearTexture(mc);
    }

    private void clearTexture(Minecraft mc) {
        if(registered)mc.getTextureManager().release(TEXTURE);
        registered=false;displayName=null;avatarUrl=null;width=0;height=0;
    }

    private static Result get(String token,String cached) throws Exception {
        byte[] response;
        HttpURLConnection backend=BackendManager.openBackendConnection(URI.create(BackendManager.BACKEND_BASE+"/api/mod/self-discord").toURL());
        try {
            backend.setRequestMethod("GET");
            backend.setInstanceFollowRedirects(false);
            backend.setConnectTimeout(2500);backend.setReadTimeout(3500);
            backend.setRequestProperty("x-session-token",token);
            if(backend.getResponseCode()!=200)return null;
            try(InputStream in=backend.getInputStream()){response=in.readNBytes(8193);}
            if(response.length>8192)return null;
        } finally {backend.disconnect();}
        JsonObject wire=JsonParser.parseString(new String(response,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        if(!wire.has("profile") || wire.get("profile").isJsonNull())return new Result(null,null,null);
        JsonObject profile=wire.getAsJsonObject("profile");
        String name=profile.get("displayName").getAsString();
        String url=profile.get("avatarUrl").getAsString();
        if(name.isBlank() || name.length()>128 || name.codePoints().anyMatch(c->Character.isISOControl(c)||(c>=0x202a&&c<=0x202e)||(c>=0x2066&&c<=0x2069)))return null;
        URI uri=URI.create(url);
        if(!"https".equals(uri.getScheme()) || !"cdn.discordapp.com".equals(uri.getHost()) ||
           uri.getPort()!=-1 || uri.getUserInfo()!=null || uri.getFragment()!=null ||
           !uri.getPath().matches("/(?:avatars/\\d{16,22}/(?:a_)?[a-fA-F0-9]{32}\\.png|guilds/\\d{16,22}/users/\\d{16,22}/avatars/(?:a_)?[a-fA-F0-9]{32}\\.png|embed/avatars/[0-5]\\.png)") ||
           (uri.getQuery()!=null && !uri.getQuery().equals("size=64")))return null;
        if(url.equals(cached))return new Result(name,url,null);
        // A CDN failure must not blank a separately confirmed, authorized display name.
        try {return new Result(name,url,fetchImage(uri));}catch(Exception unavailable){return new Result(name,url,null);}
    }
    private static NativeImage fetchImage(URI uri) throws Exception {
        byte[] data;
        HttpURLConnection cdn=(HttpURLConnection)uri.toURL().openConnection();
        try {
            cdn.setRequestMethod("GET");cdn.setInstanceFollowRedirects(false);
            cdn.setConnectTimeout(3000);cdn.setReadTimeout(3500);
            // No session token, cookies, or account identifiers sent separately to Discord.
            if(cdn.getResponseCode()!=200)return null;
            try(InputStream in=cdn.getInputStream()){data=in.readNBytes(262145);}
            if(data.length<24 || data.length>262144)return null;
        } finally {cdn.disconnect();}
        ByteBuffer header=ByteBuffer.wrap(data);
        if(header.getLong()!=0x89504e470d0a1a0aL || header.getInt()!=13 || header.getInt()!=0x49484452)return null;
        int w=header.getInt(),h=header.getInt();
        if(w<1 || h<1 || w>256 || h>256)return null;
        NativeImage image=NativeImage.read(new ByteArrayInputStream(data));
        if(image.getWidth()!=w || image.getHeight()!=h){image.close();return null;}
        return image;
    }

    private record Result(String name,String url,NativeImage image){}
}
