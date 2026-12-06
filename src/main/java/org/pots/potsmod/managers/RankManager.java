package org.pots.potsmod.managers;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import org.pots.potsmod.PotsmodClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public final class RankManager {
    private static final String RANKS_URL = "http://157.90.92.33:27380/ranks";
    private static final Identifier PILL_FONT_ID = Identifier.fromNamespaceAndPath("minecraft", "banner/pill");
    private static final FontDescription PILL_FONT = new FontDescription.Resource(PILL_FONT_ID);

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    private static final Map<String, RankInfo> BY_USERNAME = new ConcurrentHashMap<>();
    private static ScheduledExecutorService scheduler;

    public record RankInfo(String username, String pill, int color1, Integer color2) {}

    private RankManager() {}

    public static void init() {
        if (scheduler != null) return;
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "Potsmod-RankAPI");
            t.setDaemon(true);
            return t;
        });
        scheduler.scheduleAtFixedRate(RankManager::refresh, 0, 5, TimeUnit.MINUTES);
    }

    public static RankInfo getByUsername(String username) {
        init();
        if (username == null || username.isBlank()) return null;
        String key = username.trim().toLowerCase(Locale.ROOT);
        RankInfo direct = BY_USERNAME.get(key);
        if (direct != null) return direct;

        // Handle "username/nickname" or "Rank username/nickname"
        int slash = key.indexOf('/');
        String base = slash > 0 ? key.substring(0, slash).trim() : key;
        direct = BY_USERNAME.get(base);
        if (direct != null) return direct;

        int lastSpace = base.lastIndexOf(' ');
        if (lastSpace >= 0 && lastSpace < base.length() - 1) {
            return BY_USERNAME.get(base.substring(lastSpace + 1));
        }
        return null;
    }

    public static void refresh() {
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(RANKS_URL))
                    .timeout(Duration.ofSeconds(60))
                    .GET()
                    .build();
            HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() != 200) return;

            JsonObject root = JsonParser.parseString(res.body()).getAsJsonObject();
            if (!root.has("players") || !root.get("players").isJsonObject()) return;

            JsonObject players = root.getAsJsonObject("players");
            Map<String, RankInfo> updated = new ConcurrentHashMap<>();

            for (Map.Entry<String, JsonElement> entry : players.entrySet()) {
                if (!entry.getValue().isJsonObject()) continue;
                JsonObject obj = entry.getValue().getAsJsonObject();
                String username = obj.has("username") ? obj.get("username").getAsString() : entry.getKey();
                String pill = obj.has("pill") ? obj.get("pill").getAsString() : "";
                if (pill.isEmpty()) continue;

                int c1 = parseHex(obj.has("color") && !obj.get("color").isJsonNull() ? obj.get("color").getAsString() : "#ffffff", 0xFFFFFF);
                Integer c2 = obj.has("color2") && !obj.get("color2").isJsonNull()
                        ? parseHex(obj.get("color2").getAsString(), c1)
                        : null;

                updated.put(username.toLowerCase(Locale.ROOT), new RankInfo(username, pill, c1, c2));
            }

            BY_USERNAME.clear();
            BY_USERNAME.putAll(updated);
            PotsmodClient.LOGGER.info("Loaded {} player ranks from RankAPI", updated.size());
        } catch (Exception e) {
            PotsmodClient.LOGGER.warn("Failed to refresh rank API: {}", e.getMessage());
        }
    }

    public static RankInfo defaultPots(String username) {
        return new RankInfo(username, "pots", 0x8b7c63, 0xecd6b6);
    }

    public static Component buildColoredTextComponent(String text, RankInfo rank) {
        return buildColoredTextComponent(text, rank, false);
    }

    public static Component buildColoredTextComponent(String text, RankInfo rank, boolean italic) {
        if (text == null || text.isEmpty()) {
            return Component.empty();
        }
        if (rank.color2() == null) {
            return Component.literal(text).setStyle(Style.EMPTY.withColor(TextColor.fromRgb(rank.color1())).withItalic(italic));
        }
        int[] codePoints = text.codePoints().toArray();
        MutableComponent out = Component.empty();
        int len = Math.max(1, codePoints.length - 1);
        for (int i = 0; i < codePoints.length; i++) {
            float t = (float) i / (float) len;
            int rgb = lerpRgb(rank.color1(), rank.color2(), t);
            out.append(Component.literal(new String(Character.toChars(codePoints[i])))
                    .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(rgb)).withItalic(italic)));
        }
        return out;
    }

    private static final RankInfo POTSMOD_PILL_RANK = new RankInfo("potsmod", "potsmod", 0xC83B1E, 0xB45A23);

    public static MutableComponent buildPotsmodPrefix() {
        return Component.empty()
                .append(buildPillComponent(POTSMOD_PILL_RANK))
                .append(Component.literal(" "));
    }

    public static Component buildPillComponent(RankInfo rank) {
        String encoded = pillLabel(rank.pill());
        if (rank.color2() == null) {
            Style style = Style.EMPTY.withFont(PILL_FONT).withColor(TextColor.fromRgb(rank.color1()));
            return Component.literal(encoded).setStyle(style);
        }

        int[] codePoints = encoded.codePoints().toArray();
        MutableComponent out = Component.empty();
        int len = Math.max(1, codePoints.length - 1);
        for (int i = 0; i < codePoints.length; i++) {
            float t = (float) i / (float) len;
            int rgb = lerpRgb(rank.color1(), rank.color2(), t);
            Style style = Style.EMPTY.withFont(PILL_FONT).withColor(TextColor.fromRgb(rgb));
            out.append(Component.literal(new String(Character.toChars(codePoints[i]))).setStyle(style));
        }
        return out;
    }

    private static String pillLabel(String label) {
        StringBuilder out = new StringBuilder();
        out.appendCodePoint(57440).appendCodePoint(851967);
        for (int i = 0; i < label.length(); ++i) {
            int letter = Character.toLowerCase(label.charAt(i)) - 97;
            if (letter < 0 || letter >= 26) continue;
            out.appendCodePoint(57392 + letter).appendCodePoint(851967);
        }
        out.appendCodePoint(57442);
        return out.toString();
    }

    private static int parseHex(String hex, int fallback) {
        try {
            String clean = hex.startsWith("#") ? hex.substring(1) : hex;
            return Integer.parseInt(clean, 16) & 0xFFFFFF;
        } catch (Exception e) {
            return fallback;
        }
    }

    private static int lerpRgb(int c1, int c2, float t) {
        int r1 = (c1 >> 16) & 0xFF, g1 = (c1 >> 8) & 0xFF, b1 = c1 & 0xFF;
        int r2 = (c2 >> 16) & 0xFF, g2 = (c2 >> 8) & 0xFF, b2 = c2 & 0xFF;
        int r = Math.round(r1 + (r2 - r1) * t);
        int g = Math.round(g1 + (g2 - g1) * t);
        int b = Math.round(b1 + (b2 - b1) * t);
        return ((r << 16) | (g << 8) | b) ^ 1;
    }
}
