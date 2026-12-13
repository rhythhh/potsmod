package org.pots.potsmod.chat;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import org.pots.potsmod.PotsmodClient;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.ImageInputStream;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ImagePreviewManager {
    public static final String HOVER_MARKER = "[POTS_IMG]";
    private static final int CONNECT_TIMEOUT_MS = 10000;
    private static final int READ_TIMEOUT_MS = 10000;
    private static final long MAX_IMAGE_BYTES = 12_582_912L;
    private static final long MAX_SHARE_PAGE_BYTES = 1_048_576L;
    private static final int MAX_GIF_FRAMES = 60;
    private static final long MAX_IMAGE_PIXELS = 16_777_216L;
    private static final int DEFAULT_FRAME_DELAY_MS = 100;
    private static final int MAX_CACHED = 16;

    private static final Pattern OG_IMAGE_PATTERN = Pattern.compile(
            "<meta\\s+(?:[^>]*?)(?:property=[\"']og:image[\"'][^>]*?content=[\"']([^\"']+)[\"']|content=[\"']([^\"']+)[\"'][^>]*?property=[\"']og:image[\"'])",
            Pattern.CASE_INSENSITIVE
    );

    private static final Set<String> TRUSTED_HOSTS = Set.of(
            "cdn.discordapp.com",
            "media.discordapp.net",
            "i.imgur.com",
            "media.tenor.com",
            "media1.tenor.com",
            "c.tenor.com",
            "media.giphy.com",
            "i.giphy.com"
    );

    private static final Set<String> SHARE_HOSTS = Set.of(
            "tenor.com",
            "www.tenor.com",
            "giphy.com",
            "www.giphy.com",
            "imgur.com",
            "www.imgur.com",
            "klipy.com",
            "www.klipy.com"
    );

    private enum PreviewState { DOWNLOADING, LOADED, ERROR }

    private static final class Frames {
        final NativeImage[] images;
        final int[] delaysMs;

        Frames(NativeImage[] images, int[] delaysMs) {
            this.images = images;
            this.delaysMs = delaysMs;
        }

        void close() {
            for (NativeImage ni : images) {
                if (ni != null) {
                    try {
                        ni.close();
                    } catch (Throwable ignored) {}
                }
            }
        }
    }

    private static final ConcurrentHashMap<String, PreviewState> states = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, Identifier[]> textures = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, Frames> pendingImages = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, int[]> frameDelays = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, Integer> sourceWidths = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, Integer> sourceHeights = new ConcurrentHashMap<>();
    private static final ConcurrentLinkedDeque<String> loadOrder = new ConcurrentLinkedDeque<>();

    private ImagePreviewManager() {}

    public static boolean isAllowedHost(String url) {
        if (url == null || url.isEmpty()) return false;
        try {
            URI uri = URI.create(url);
            String scheme = uri.getScheme();
            if (!"https".equalsIgnoreCase(scheme) && !"http".equalsIgnoreCase(scheme)) return false;
            String host = uri.getHost();
            if (host == null) return false;
            host = host.toLowerCase(Locale.ROOT);
            return TRUSTED_HOSTS.contains(host)
                    || host.endsWith(".discordapp.com")
                    || host.endsWith(".discordapp.net")
                    || host.endsWith(".tenor.com")
                    || host.endsWith(".giphy.com")
                    || host.endsWith(".klipy.com");
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean isShareHost(String url) {
        if (url == null || url.isEmpty()) return false;
        try {
            String host = URI.create(url).getHost();
            return host != null && SHARE_HOSTS.contains(host.toLowerCase(Locale.ROOT));
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean isPreviewable(String url) {
        if (isShareHost(url)) return true;
        return isAllowedHost(url) && url.matches("(?i).*\\.(png|jpe?g|gif|webp|bmp)(\\?.*)?$");
    }

    public static boolean isTrustedImageUrl(String url) {
        return isPreviewable(url);
    }

    private static PreviewState prepareTexture(String url) {
        if (url == null || url.isBlank()) return PreviewState.ERROR;
        PreviewState state = states.get(url);
        if (state == null) {
            PreviewState initial = isPreviewable(url) ? PreviewState.DOWNLOADING : PreviewState.ERROR;
            PreviewState prev = states.putIfAbsent(url, initial);
            state = prev != null ? prev : initial;
            if (prev == null && initial == PreviewState.DOWNLOADING) {
                downloadImage(url);
                state = states.getOrDefault(url, PreviewState.DOWNLOADING);
            }
        }

        if (state == PreviewState.DOWNLOADING && pendingImages.containsKey(url)) {
            Frames frames = pendingImages.remove(url);
            if (frames != null) {
                try {
                    evictIfNeeded();
                    int count = frames.images.length;
                    Identifier[] ids = new Identifier[count];
                    int w = frames.images[0].getWidth();
                    int h = frames.images[0].getHeight();
                    sourceWidths.put(url, w);
                    sourceHeights.put(url, h);

                    for (int i = 0; i < count; i++) {
                        DynamicTexture tex = new DynamicTexture(() -> "potsmod_chat_preview", frames.images[i]);
                        Identifier id = Identifier.fromNamespaceAndPath("potsmod", "chat_preview_" + Math.abs(url.hashCode()) + "_" + i);
                        Minecraft.getInstance().getTextureManager().register(id, tex);
                        ids[i] = id;
                    }

                    textures.put(url, ids);
                    frameDelays.put(url, frames.delaysMs);
                    loadOrder.addLast(url);
                    states.put(url, PreviewState.LOADED);
                    state = PreviewState.LOADED;
                    PotsmodClient.LOGGER.info("Uploaded chat image texture ({} frames, {}x{}): {}", count, w, h, url);
                } catch (Throwable t) {
                    PotsmodClient.LOGGER.warn("Failed to upload chat image texture {}: {}", url, t.toString());
                    frames.close();
                    states.put(url, PreviewState.ERROR);
                    state = PreviewState.ERROR;
                }
            }
        }
        return state;
    }

    public static void renderSlice(GuiGraphics graphics, String url, int row, int totalRows, int x, int topY, int lineHeight, int maxWidth, float opacity) {
        if (url == null || url.isEmpty() || maxWidth <= 0) return;

        PreviewState state = prepareTexture(url);
        int color = ARGB.white(opacity);
        Identifier[] frames = textures.get(url);

        if (state != PreviewState.LOADED || frames == null || frames.length == 0) {
            if (row == 0) {
                String msg = state == PreviewState.ERROR ? "Failed to load image" : "Loading image...";
                graphics.drawString(Minecraft.getInstance().font, msg, x, topY + 1, color);
            }
            return;
        }

        Integer srcW = sourceWidths.get(url);
        Integer srcH = sourceHeights.get(url);
        if (srcW == null || srcH == null || srcW <= 0 || srcH <= 0) return;

        int frameIdx = currentFrameIndex(url, frames.length);
        float scale = Math.min(1.0f, Math.min((float) maxWidth / srcW, (float) (totalRows * lineHeight) / srcH));
        int drawW = Math.max(1, Math.round(srcW * scale));
        int drawH = Math.max(1, Math.round(srcH * scale));

        int sliceTop = row * lineHeight;
        int sliceH = Math.min(lineHeight, drawH - sliceTop);
        if (sliceH > 0) {
            graphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    frames[frameIdx],
                    x, topY,
                    0.0f, (float) sliceTop,
                    drawW, sliceH,
                    drawW, drawH,
                    color
            );
        }
    }

    private static int currentFrameIndex(String url, int count) {
        if (count <= 1) return 0;
        int[] delays = frameDelays.get(url);
        if (delays == null || delays.length != count) return 0;
        long totalMs = 0;
        for (int d : delays) totalMs += d;
        if (totalMs <= 0) return 0;
        long pos = System.currentTimeMillis() % totalMs;
        long acc = 0;
        for (int i = 0; i < delays.length; i++) {
            acc += delays[i];
            if (pos < acc) return i;
        }
        return 0;
    }

    private static void evictIfNeeded() {
        while (loadOrder.size() >= MAX_CACHED) {
            String oldest = loadOrder.pollFirst();
            if (oldest == null) break;
            states.remove(oldest);
            frameDelays.remove(oldest);
            sourceWidths.remove(oldest);
            sourceHeights.remove(oldest);
            Identifier[] oldTex = textures.remove(oldest);
            if (oldTex != null) {
                for (Identifier id : oldTex) {
                    Minecraft.getInstance().getTextureManager().release(id);
                }
            }
        }
    }

    private static void downloadImage(String url) {
        PotsmodClient.LOGGER.info("Downloading chat image: {}", url);
        CompletableFuture.runAsync(() -> {
            try {
                String targetUrl = url;
                if (isShareHost(url)) {
                    String resolved = resolveShareImageUrl(url);
                    if (resolved == null || !isAllowedHost(resolved)) {
                        PotsmodClient.LOGGER.warn("Could not resolve share URL {}: {}", url, resolved);
                        states.put(url, PreviewState.ERROR);
                        return;
                    }
                    targetUrl = resolved;
                }

                URLConnection conn = URI.create(targetUrl).toURL().openConnection();
                conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
                conn.setReadTimeout(READ_TIMEOUT_MS);
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)");

                try (InputStream in = conn.getInputStream()) {
                    byte[] bytes = readBounded(in, MAX_IMAGE_BYTES);
                    if (bytes == null || bytes.length == 0) {
                        PotsmodClient.LOGGER.warn("Empty or oversized image download: {}", targetUrl);
                        states.put(url, PreviewState.ERROR);
                        return;
                    }
                    Frames frames = decodeFrames(bytes);
                    if (frames == null || frames.images.length == 0) {
                        PotsmodClient.LOGGER.warn("Failed to decode image ({} bytes): {}", bytes.length, targetUrl);
                        states.put(url, PreviewState.ERROR);
                        return;
                    }
                    Frames old = pendingImages.put(url, frames);
                    if (old != null) old.close();
                    PotsmodClient.LOGGER.info("Ready to upload chat image ({} frames, {}x{}): {}", frames.images.length, frames.images[0].getWidth(), frames.images[0].getHeight(), url);
                }
            } catch (Throwable t) {
                PotsmodClient.LOGGER.warn("Failed to load chat image {}: {}", url, t.toString());
                states.put(url, PreviewState.ERROR);
            }
        });
    }

    private static String resolveShareImageUrl(String shareUrl) {
        try {
            URLConnection conn = URI.create(shareUrl).toURL().openConnection();
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)");
            try (InputStream in = conn.getInputStream()) {
                byte[] bytes = readBounded(in, MAX_SHARE_PAGE_BYTES);
                if (bytes == null) return null;
                String html = new String(bytes, StandardCharsets.UTF_8);
                Matcher m = OG_IMAGE_PATTERN.matcher(html);
                if (m.find()) {
                    String g = m.group(1) != null ? m.group(1) : m.group(2);
                    if (g != null && !g.isBlank()) return g;
                }
            }
        } catch (Exception e) {
            PotsmodClient.LOGGER.warn("Failed to resolve share page {}: {}", shareUrl, e.toString());
        }
        return null;
    }

    private static byte[] readBounded(InputStream in, long maxBytes) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        long total = 0;
        int n;
        while ((n = in.read(buf)) != -1) {
            total += n;
            if (total > maxBytes) return null;
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    private static Frames decodeFrames(byte[] bytes) throws IOException {
        try (ImageInputStream iis = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (iis == null) return null;
            Iterator<ImageReader> readers = ImageIO.getImageReaders(iis);
            if (!readers.hasNext()) return null;
            ImageReader reader = readers.next();
            try {
                reader.setInput(iis, false, false);
                int numFrames = Math.min(reader.getNumImages(true), MAX_GIF_FRAMES);
                if (numFrames <= 0) return null;

                BufferedImage first = reader.read(0);
                if (first == null) return null;
                int w = first.getWidth();
                int h = first.getHeight();
                if ((long) w * h > MAX_IMAGE_PIXELS) return null;

                if (numFrames == 1) {
                    return new Frames(new NativeImage[]{toNativeImage(first)}, new int[]{DEFAULT_FRAME_DELAY_MS});
                }

                NativeImage[] frames = new NativeImage[numFrames];
                int[] delays = new int[numFrames];
                BufferedImage canvas = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = canvas.createGraphics();
                g.setComposite(AlphaComposite.SrcOver);

                for (int i = 0; i < numFrames; i++) {
                    BufferedImage raw = (i == 0) ? first : reader.read(i);
                    g.drawImage(raw, 0, 0, null);
                    frames[i] = toNativeImage(canvas);
                    delays[i] = readDelayMs(reader.getImageMetadata(i));
                }
                g.dispose();
                return new Frames(frames, delays);
            } finally {
                reader.dispose();
            }
        }
    }

    private static NativeImage toNativeImage(BufferedImage bi) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(bi, "png", baos);
        return NativeImage.read(new ByteArrayInputStream(baos.toByteArray()));
    }

    private static int readDelayMs(IIOMetadata metadata) {
        if (metadata == null) return DEFAULT_FRAME_DELAY_MS;
        try {
            String format = metadata.getNativeMetadataFormatName();
            if (format == null) return DEFAULT_FRAME_DELAY_MS;
            var root = metadata.getAsTree(format);
            var children = root.getChildNodes();
            for (int i = 0; i < children.getLength(); i++) {
                var node = children.item(i);
                if ("GraphicControlExtension".equals(node.getNodeName())) {
                    var attr = node.getAttributes().getNamedItem("delayTime");
                    if (attr != null) {
                        int val = Integer.parseInt(attr.getNodeValue()) * 10;
                        return val > 0 ? val : DEFAULT_FRAME_DELAY_MS;
                    }
                }
            }
        } catch (Exception ignored) {}
        return DEFAULT_FRAME_DELAY_MS;
    }
}
