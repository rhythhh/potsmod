package org.pots.potsmod.chat;

import com.mojang.blaze3d.platform.NativeImage;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.ImageInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import org.pots.potsmod.PotsmodClient;
import org.pots.potsmod.config.PotsmodConfig;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public final class ImagePreviewManager {
   public static final String HOVER_MARKER = "[POTS_IMG]";
   private static final int CONNECT_TIMEOUT_MS = 10000;
   private static final int READ_TIMEOUT_MS = 10000;
   private static final long MAX_IMAGE_BYTES = 12582912L;
   private static final long MAX_SHARE_PAGE_BYTES = 1048576L;
   private static final int MAX_GIF_FRAMES = 60;
   private static final long MAX_IMAGE_PIXELS = 16777216L;
   private static final int DEFAULT_FRAME_DELAY_MS = 100;
   private static final int MAX_CACHED = 16;
   private static final long CACHE_PIXELS = 25165824L;
   private static long installedPixels;
   private static final AtomicLong serial = new AtomicLong();
   private static final Pattern OG_IMAGE_PATTERN = Pattern.compile(
      "<meta\\s+(?:[^>]*?)(?:property=[\"']og:image[\"'][^>]*?content=[\"']([^\"']+)[\"']|content=[\"']([^\"']+)[\"'][^>]*?property=[\"']og:image[\"'])", 2
   );
   private static final Set<String> TRUSTED_HOSTS = Set.of(
      "cdn.discordapp.com", "media.discordapp.net", "i.imgur.com", "media.tenor.com", "media1.tenor.com", "c.tenor.com", "media.giphy.com", "i.giphy.com"
   );
   private static final Set<String> SHARE_HOSTS = Set.of(
      "tenor.com", "www.tenor.com", "giphy.com", "www.giphy.com", "imgur.com", "www.imgur.com", "klipy.com", "www.klipy.com"
   );
   private static final ConcurrentHashMap<String, ImagePreviewManager.PreviewState> states = new ConcurrentHashMap<>();
   private static final ConcurrentHashMap<String, Identifier[]> textures = new ConcurrentHashMap<>();
   private static final ConcurrentHashMap<String, ImagePreviewManager.Frames> pendingImages = new ConcurrentHashMap<>();
   private static final ConcurrentHashMap<String, int[]> frameDelays = new ConcurrentHashMap<>();
   private static final ConcurrentHashMap<String, Integer> sourceWidths = new ConcurrentHashMap<>();
   private static final ConcurrentHashMap<String, Integer> sourceHeights = new ConcurrentHashMap<>();
   private static final ConcurrentLinkedDeque<String> loadOrder = new ConcurrentLinkedDeque<>();
   private static final ConcurrentLinkedDeque<String> failedOrder = new ConcurrentLinkedDeque<>();

   private static void failed(String url) {
      states.put(url, ImagePreviewManager.PreviewState.ERROR);
      failedOrder.addLast(url);

      while (failedOrder.size() > 16) {
         String oldest = failedOrder.pollFirst();
         if (oldest != null) {
            states.remove(oldest, ImagePreviewManager.PreviewState.ERROR);
         }
      }
   }

   private ImagePreviewManager() {
   }

   public static boolean isAllowedHost(String url) {
      if (url != null && !url.isEmpty()) {
         try {
            URI uri = URI.create(url);
            String scheme = uri.getScheme();
            if (!"https".equalsIgnoreCase(scheme) && !"http".equalsIgnoreCase(scheme)) {
               return false;
            } else {
               String host = uri.getHost();
               if (host == null) {
                  return false;
               } else {
                  host = host.toLowerCase(Locale.ROOT);
                  return TRUSTED_HOSTS.contains(host)
                     || host.endsWith(".discordapp.com")
                     || host.endsWith(".discordapp.net")
                     || host.endsWith(".tenor.com")
                     || host.endsWith(".giphy.com")
                     || host.endsWith(".klipy.com");
               }
            }
         } catch (Exception var4) {
            return false;
         }
      } else {
         return false;
      }
   }

   private static boolean isShareHost(String url) {
      if (url != null && !url.isEmpty()) {
         try {
            String host = URI.create(url).getHost();
            return host != null && SHARE_HOSTS.contains(host.toLowerCase(Locale.ROOT));
         } catch (Exception var2) {
            return false;
         }
      } else {
         return false;
      }
   }

   public static boolean isPreviewable(String url) {
      return isShareHost(url) ? true : isAllowedHost(url) && url.matches("(?i).*\\.(png|jpe?g|gif|webp|bmp)(\\?.*)?$");
   }

   public static boolean isTrustedImageUrl(String url) {
      return isPreviewable(url);
   }

   private static ImagePreviewManager.PreviewState prepareTexture(String url) {
      if (url != null && !url.isBlank()) {
         ImagePreviewManager.PreviewState state = states.get(url);
         if (state == null) {
            if (!isPreviewable(url)) {
               return ImagePreviewManager.PreviewState.ERROR;
            }

            if (states.values().stream().filter(v -> v == ImagePreviewManager.PreviewState.DOWNLOADING).limit(2L).count() >= 2L) {
               return ImagePreviewManager.PreviewState.DOWNLOADING;
            }

            ImagePreviewManager.PreviewState initial = ImagePreviewManager.PreviewState.DOWNLOADING;
            ImagePreviewManager.PreviewState prev = states.putIfAbsent(url, initial);
            state = prev != null ? prev : initial;
            if (prev == null && initial == ImagePreviewManager.PreviewState.DOWNLOADING) {
               downloadImage(url);
               state = states.getOrDefault(url, ImagePreviewManager.PreviewState.DOWNLOADING);
            }
         }

         if (state == ImagePreviewManager.PreviewState.DOWNLOADING && pendingImages.containsKey(url)) {
            ImagePreviewManager.Frames frames = pendingImages.remove(url);
            if (frames != null) {
               int count = frames.images.length;
               Identifier[] ids = new Identifier[count];

               try {
                  int w = frames.images[0].getWidth();
                  int h = frames.images[0].getHeight();
                  evictIfNeeded((long)count * (long)w * (long)h);
                  long textureNumber = serial.incrementAndGet();
                  sourceWidths.put(url, w);
                  sourceHeights.put(url, h);

                  for (int i = 0; i < count; i++) {
                     DynamicTexture tex = new DynamicTexture(() -> "potsmod_chat_preview", frames.images[i]);
                     Identifier id = Identifier.fromNamespaceAndPath("potsmod", "chat_preview_" + textureNumber + "_" + i);
                     frames.images[i] = null;

                     try {
                        Minecraft.getInstance().getTextureManager().register(id, tex);
                     } catch (Throwable var13) {
                        tex.close();
                        throw var13;
                     }

                     ids[i] = id;
                  }

                  installedPixels += (long)w * (long)h * (long)count;
                  textures.put(url, ids);
                  frameDelays.put(url, frames.delaysMs);
                  loadOrder.addLast(url);
                  states.put(url, ImagePreviewManager.PreviewState.LOADED);
                  state = ImagePreviewManager.PreviewState.LOADED;
                  PotsmodClient.LOGGER.debug("Uploaded chat image texture ({} frames, {}x{})", new Object[]{count, w, h});
               } catch (Throwable var14) {
                  PotsmodClient.LOGGER.warn("Failed to upload chat image texture ({})", var14.getClass().getSimpleName());

                  for (Identifier registered : ids) {
                     if (registered != null) {
                        Minecraft.getInstance().getTextureManager().release(registered);
                     }
                  }

                  sourceWidths.remove(url);
                  sourceHeights.remove(url);
                  frames.close();
                  failed(url);
                  state = ImagePreviewManager.PreviewState.ERROR;
               }
            }
         }

         return state;
      } else {
         return ImagePreviewManager.PreviewState.ERROR;
      }
   }

   public static void renderSlice(GuiGraphics graphics, String url, int row, int totalRows, int x, int topY, int lineHeight, int maxWidth, float opacity) {
      if (url != null && !url.isEmpty() && maxWidth > 0) {
         ImagePreviewManager.PreviewState state = prepareTexture(url);
         int color = ARGB.white(opacity);
         Identifier[] frames = textures.get(url);
         if (state == ImagePreviewManager.PreviewState.LOADED && frames != null && frames.length != 0) {
            Integer srcW = sourceWidths.get(url);
            Integer srcH = sourceHeights.get(url);
            if (srcW != null && srcH != null && srcW > 0 && srcH > 0) {
               int frameIdx = PotsmodConfig.getData().isAnimatedChatImages() ? currentFrameIndex(url, frames.length) : 0;
               float scale = Math.min(1.0F, Math.min((float)maxWidth / (float)srcW.intValue(), (float)(totalRows * lineHeight) / (float)srcH.intValue()));
               int drawW = Math.max(1, Math.round((float)srcW.intValue() * scale));
               int drawH = Math.max(1, Math.round((float)srcH.intValue() * scale));
               int sliceTop = row * lineHeight;
               int sliceH = Math.min(lineHeight, drawH - sliceTop);
               if (sliceH > 0) {
                  graphics.blit(RenderPipelines.GUI_TEXTURED, frames[frameIdx], x, topY, 0.0F, (float)sliceTop, drawW, sliceH, drawW, drawH, color);
               }
            }
         } else {
            if (row == 0) {
               String msg = state == ImagePreviewManager.PreviewState.ERROR ? "Failed to load image" : "Loading image...";
               graphics.drawString(Minecraft.getInstance().font, msg, x, topY + 1, color);
            }
         }
      }
   }

   private static int currentFrameIndex(String url, int count) {
      if (count <= 1) {
         return 0;
      } else {
         int[] delays = frameDelays.get(url);
         if (delays != null && delays.length == count) {
            long totalMs = 0L;

            for (int d : delays) {
               totalMs += (long)d;
            }

            if (totalMs <= 0L) {
               return 0;
            } else {
               long pos = System.currentTimeMillis() % totalMs;
               long acc = 0L;

               for (int i = 0; i < delays.length; i++) {
                  acc += (long)delays[i];
                  if (pos < acc) {
                     return i;
                  }
               }

               return 0;
            }
         } else {
            return 0;
         }
      }
   }

   private static void evictIfNeeded(long incoming) {
      while (loadOrder.size() >= 16 || installedPixels + incoming > 25165824L) {
         String oldest = loadOrder.pollFirst();
         if (oldest != null) {
            states.remove(oldest);
            frameDelays.remove(oldest);
            int w = sourceWidths.getOrDefault(oldest, 0);
            int h = sourceHeights.getOrDefault(oldest, 0);
            sourceWidths.remove(oldest);
            sourceHeights.remove(oldest);
            Identifier[] oldTex = textures.remove(oldest);
            if (oldTex == null) {
               continue;
            }

            installedPixels -= (long)w * (long)h * (long)oldTex.length;

            for (Identifier id : oldTex) {
               Minecraft.getInstance().getTextureManager().release(id);
            }
            continue;
         }
         break;
      }
   }

   private static void downloadImage(String url) {
      PotsmodClient.LOGGER.debug("Downloading a chat preview");
      CompletableFuture.runAsync(() -> {
         try {
            String targetUrl = url;
            if (isShareHost(url)) {
               String resolved = resolveShareImageUrl(url);
               if (resolved == null || !isAllowedHost(resolved)) {
                  PotsmodClient.LOGGER.debug("Could not resolve chat preview");
                  failed(url);
                  return;
               }

               targetUrl = resolved;
            }

            URLConnection conn = URI.create(targetUrl).toURL().openConnection();
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)");

            try (InputStream in = conn.getInputStream()) {
               byte[] bytes = readBounded(in, 12582912L);
               if (bytes != null && bytes.length != 0) {
                  ImagePreviewManager.Frames frames = decodeFrames(bytes);
                  if (frames != null && frames.images.length != 0) {
                     ImagePreviewManager.Frames old = pendingImages.put(url, frames);
                     if (old != null) {
                        old.close();
                     }

                     Minecraft.getInstance().execute(() -> prepareTexture(url));
                     return;
                  }

                  PotsmodClient.LOGGER.debug("Could not decode chat image ({} bytes)", bytes.length);
                  failed(url);
                  return;
               }

               PotsmodClient.LOGGER.debug("Empty or oversized chat image download");
               failed(url);
            }
         } catch (Throwable var9) {
            PotsmodClient.LOGGER.debug("Could not load chat image ({})", var9.getClass().getSimpleName());
            failed(url);
         }
      });
   }

   private static String resolveShareImageUrl(String shareUrl) {
      try {
         URLConnection conn = URI.create(shareUrl).toURL().openConnection();
         conn.setConnectTimeout(10000);
         conn.setReadTimeout(10000);
         conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)");

         String html;
         try (InputStream in = conn.getInputStream()) {
            byte[] bytes = readBounded(in, 1048576L);
            if (bytes != null) {
               html = new String(bytes, StandardCharsets.UTF_8);
               Matcher m = OG_IMAGE_PATTERN.matcher(html);
               if (m.find()) {
                  String g = m.group(1) != null ? m.group(1) : m.group(2);
                  if (g != null && !g.isBlank()) {
                     return g;
                  }
               }

               return null;
            }

            html = null;
         }

         return html;
      } catch (Exception var10) {
         PotsmodClient.LOGGER.debug("Could not resolve chat image page ({})", var10.getClass().getSimpleName());
         return null;
      }
   }

   private static byte[] readBounded(InputStream in, long maxBytes) throws IOException {
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      byte[] buf = new byte[8192];
      long total = 0L;

      int n;
      while ((n = in.read(buf)) != -1) {
         total += (long)n;
         if (total > maxBytes) {
            return null;
         }

         out.write(buf, 0, n);
      }

      return out.toByteArray();
   }

   private static ImagePreviewManager.Frames decodeFrames(byte[] bytes) throws IOException {
      ImagePreviewManager.Frames var34;
      try (ImageInputStream iis = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
         if (iis == null) {
            return null;
         }

         Iterator<ImageReader> readers = ImageIO.getImageReaders(iis);
         if (!readers.hasNext()) {
            return null;
         }

         ImageReader reader = readers.next();

         try {
            reader.setInput(iis, false, false);
            int numFrames = Math.min(reader.getNumImages(true), 60);
            if (numFrames <= 0) {
               return null;
            }

            int w = reader.getWidth(0);
            int h = reader.getHeight(0);
            if (!fitsFrame(w, h)) {
               return null;
            }

            if ((long)w * (long)h * (long)numFrames > 16777216L) {
               numFrames = 1;
            }

            BufferedImage first = reader.read(0);
            if (first == null) {
               return null;
            }

            if (numFrames == 1) {
               return new ImagePreviewManager.Frames(new NativeImage[]{toNativeImage(first)}, new int[]{100});
            }

            ImagePreviewManager.Frames frames = new ImagePreviewManager.Frames(new NativeImage[numFrames], new int[numFrames]);
            BufferedImage canvas = new BufferedImage(w, h, 2);
            Graphics2D g = canvas.createGraphics();
            boolean completed = false;

            try {
               g.setComposite(AlphaComposite.SrcOver);

               for (int i = 0; i < numFrames; i++) {
                  if (!fitsFrame(reader.getWidth(i), reader.getHeight(i))) {
                     return null;
                  }

                  BufferedImage raw = i == 0 ? first : reader.read(i);
                  g.drawImage(raw, 0, 0, null);
                  frames.images[i] = toNativeImage(canvas);
                  frames.delaysMs[i] = readDelayMs(reader.getImageMetadata(i));
               }

               completed = true;
               var34 = frames;
            } finally {
               g.dispose();
               if (!completed) {
                  frames.close();
               }
            }
         } finally {
            reader.dispose();
         }
      }

      return var34;
   }

   static boolean fitsFrame(int width, int height) {
      return width > 0 && height > 0 && (long)width * (long)height <= 16777216L;
   }

   private static NativeImage toNativeImage(BufferedImage bi) throws IOException {
      ByteArrayOutputStream baos = new ByteArrayOutputStream();
      ImageIO.write(bi, "png", baos);
      return NativeImage.read(new ByteArrayInputStream(baos.toByteArray()));
   }

   private static int readDelayMs(IIOMetadata metadata) {
      if (metadata == null) {
         return 100;
      } else {
         try {
            String format = metadata.getNativeMetadataFormatName();
            if (format == null) {
               return 100;
            }

            Node root = metadata.getAsTree(format);
            NodeList children = root.getChildNodes();

            for (int i = 0; i < children.getLength(); i++) {
               Node node = children.item(i);
               if ("GraphicControlExtension".equals(node.getNodeName())) {
                  Node attr = node.getAttributes().getNamedItem("delayTime");
                  if (attr != null) {
                     int val = Integer.parseInt(attr.getNodeValue()) * 10;
                     return val > 0 ? val : 100;
                  }
               }
            }
         } catch (Exception var8) {
         }

         return 100;
      }
   }

   private static final class Frames {
      final NativeImage[] images;
      final int[] delaysMs;

      Frames(NativeImage[] images, int[] delaysMs) {
         this.images = images;
         this.delaysMs = delaysMs;
      }

      void close() {
         for (NativeImage ni : this.images) {
            if (ni != null) {
               try {
                  ni.close();
               } catch (Throwable var6) {
               }
            }
         }
      }
   }

   private static enum PreviewState {
      DOWNLOADING,
      LOADED,
      ERROR;
   }
}
