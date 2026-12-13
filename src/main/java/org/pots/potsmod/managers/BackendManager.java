package org.pots.potsmod.managers;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import org.pots.potsmod.PotsmodClient;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public final class BackendManager {
    public static final String CURRENT_VERSION = net.fabricmc.loader.api.FabricLoader.getInstance()
            .getModContainer("potsmod")
            .map(c -> c.getMetadata().getVersion().getFriendlyString())
            .orElse("0.20.4");
    public static final String BACKEND_BASE = "https://136.243.54.107:28958";
    public static final String BACKEND_CHALLENGE_URL = BACKEND_BASE + "/api/mod/challenge";
    public static final String BACKEND_BOOT_URL = BACKEND_BASE + "/api/mod/boot";
    public static final String BACKEND_HEARTBEAT_URL = BACKEND_BASE + "/api/mod/heartbeat";
    public static final String BACKEND_CHECK_URL = BACKEND_BASE + "/api/mod/check-ban";
    public static final String BACKEND_CHAT_URL = BACKEND_BASE + "/api/mod/chat/messages";

    private static final ScheduledExecutorService SCHEDULER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "Potsmod-Backend-Thread");
        t.setDaemon(true);
        return t;
    });

    private static final SSLContext BACKEND_SSL_CONTEXT = createPinnedSslContext();

    private static SSLContext createPinnedSslContext() {
        try (InputStream certStream = BackendManager.class.getResourceAsStream("/cert.pem")) {
            if (certStream == null) {
                throw new IllegalStateException("Missing /cert.pem in mod resources");
            }
            CertificateFactory cf = CertificateFactory.getInstance("X.509");
            Certificate cert = cf.generateCertificate(certStream);
            KeyStore ks = KeyStore.getInstance(KeyStore.getDefaultType());
            ks.load(null, null);
            ks.setCertificateEntry("pots-backend", cert);
            TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            tmf.init(ks);
            SSLContext ctx = SSLContext.getInstance("TLS");
            ctx.init(null, tmf.getTrustManagers(), null);
            return ctx;
        } catch (Exception e) {
            throw new IllegalStateException("Failed to initialize pinned SSLContext", e);
        }
    }

    public static HttpURLConnection openBackendConnection(URL url) throws java.io.IOException {
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        if (conn instanceof HttpsURLConnection httpsConn && "136.243.54.107".equals(url.getHost())) {
            httpsConn.setSSLSocketFactory(BACKEND_SSL_CONTEXT.getSocketFactory());
        }
        return conn;
    }

    private static volatile boolean booted = false;
    private static volatile boolean isBanned = false;
    private static volatile String activeBanReason = null;
    private static volatile String activeBanTitle = "§c§lDisconnected by r [Banned]";
    private static volatile long lastChatId = 0;
    private static final java.util.Set<Long> PROCESSED_CHAT_IDS = java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<>());

    private static volatile String sessionToken = null;
    private static volatile boolean isGuildMember = false;
    private static volatile String guildName = null;
    private static volatile String latestVersion = null;
    private static volatile String downloadUrl = null;
    private static volatile String discoveredLatestGitHubVer = null;
    private static volatile String dismissedReminderVersion = null;

    private BackendManager() {}

    public static void init() {
        sendBootInfo();
        startHeartbeat();
        startChatPoll();
        startPlayerSizePoll();

        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            // Delay 50 ticks (~2.5s) so the notice pops up cleanly after world/server join spam
            SchedulerManager.schedule(() -> checkAndShowUpdateNotice(client), 50);
        });
    }

    public static String getSessionToken() {
        return sessionToken;
    }

    public static boolean isGuildMember() {
        return isGuildMember;
    }

    public static String getGuildName() {
        return guildName;
    }

    public static void checkAndShowUpdateNotice(Minecraft mc) {
        if (mc == null) return;
        String lastNotified = org.pots.potsmod.config.PotsmodConfig.getData().getLastNotifiedVersion();

        // 1. First time login after updating
        if (!CURRENT_VERSION.equalsIgnoreCase(lastNotified)) {
            mc.execute(() -> {
                if (mc.player != null) {
                    // Line 1: potsmod updated to version v0.20.1 (potato brown + underscore)
                    MutableComponent updatedLine = Component.literal("potsmod ")
                            .withStyle(Style.EMPTY.withColor(net.minecraft.network.chat.TextColor.fromRgb(0xC68642)))
                            .append(Component.literal("updated to version ")
                                    .withStyle(Style.EMPTY.withColor(net.minecraft.network.chat.TextColor.fromRgb(0xC68642))))
                            .append(Component.literal("v" + CURRENT_VERSION)
                                    .withStyle(Style.EMPTY.withColor(net.minecraft.network.chat.TextColor.fromRgb(0xC68642)).withUnderlined(true)));

                    // Line 2: official github: https://github.com/rhythhh/potsmod (meow)
                    MutableComponent githubLink = Component.literal("https://github.com/rhythhh/potsmod")
                            .withStyle(Style.EMPTY
                                    .withColor(net.minecraft.network.chat.TextColor.fromRgb(0x55FFFF))
                                    .withUnderlined(true)
                                    .withClickEvent(new net.minecraft.network.chat.ClickEvent.OpenUrl(URI.create("https://github.com/rhythhh/potsmod")))
                                    .withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(Component.literal("§bClick to open official GitHub repository"))));

                    MutableComponent githubLine = Component.literal("official github: ")
                            .withStyle(Style.EMPTY.withColor(net.minecraft.network.chat.TextColor.fromRgb(0xFFFFFF)))
                            .append(githubLink)
                            .append(Component.literal(" (meow)").withStyle(Style.EMPTY.withColor(net.minecraft.network.chat.TextColor.fromRgb(0xFFFFFF))));

                    mc.player.displayClientMessage(updatedLine, false);
                    mc.player.displayClientMessage(githubLine, false);

                    org.pots.potsmod.config.PotsmodConfig.getData().setLastNotifiedVersion(CURRENT_VERSION);
                    org.pots.potsmod.config.PotsmodConfig.save();
                }
            });
            return;
        }

        // 2. Reminder message when mod is outdated
        if (discoveredLatestGitHubVer != null && isNewerVersion(discoveredLatestGitHubVer, CURRENT_VERSION)) {
            showOutdatedReminder(mc, discoveredLatestGitHubVer);
        } else {
            SCHEDULER.submit(() -> {
                try {
                    URL url = URI.create(GITHUB_RELEASES_API).toURL();
                    HttpURLConnection conn = openBackendConnection(url);
                    conn.setRequestMethod("GET");
                    conn.setConnectTimeout(4000);
                    conn.setReadTimeout(6000);
                    conn.setRequestProperty("User-Agent", "Potsmod-Client");
                    conn.setRequestProperty("Accept", "application/vnd.github.v3+json");

                    if (conn.getResponseCode() == 200) {
                        String resp;
                        try (InputStream is = conn.getInputStream()) {
                            resp = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                        }
                        JsonObject json = JsonParser.parseString(resp).getAsJsonObject();
                        if (json.has("tag_name") && !json.get("tag_name").isJsonNull()) {
                            String remoteTag = json.get("tag_name").getAsString().trim();
                            String cleanRemoteVer = remoteTag.replaceFirst("^[vV]", "").replaceAll("(?i)\\.jar$", "");
                            discoveredLatestGitHubVer = cleanRemoteVer;
                            if (isNewerVersion(cleanRemoteVer, CURRENT_VERSION)) {
                                showOutdatedReminder(mc, cleanRemoteVer);
                            }
                        }
                    }
                } catch (Throwable ignored) {}
            });
        }
    }

    private static void showOutdatedReminder(Minecraft mc, String newerVer) {
        if (newerVer != null && newerVer.equals(dismissedReminderVersion)) return;
        mc.execute(() -> {
            if (mc.player == null) return;

            Style pillStyle = Style.EMPTY.withFont(PILL_FONT).withColor(POTATO_LIGHT);
            MutableComponent prefix = Component.literal(pillLabel("potsmod")).setStyle(pillStyle);

            MutableComponent line1 = Component.empty()
                    .append(prefix)
                    .append(Component.literal(" §e§lUpdate available!"));

            MutableComponent line2 = Component.literal("§7You're on §cv" + CURRENT_VERSION + "§7, which is outdated.");

            MutableComponent blank = Component.literal("");

            MutableComponent line3 = Component.literal("§7Run §b/potsmod update §7to update automatically");

            MutableComponent githubLink = Component.literal("GitHub")
                    .withStyle(Style.EMPTY
                            .withColor(net.minecraft.network.chat.TextColor.fromRgb(0x55FFFF))
                            .withUnderlined(true)
                            .withClickEvent(new net.minecraft.network.chat.ClickEvent.OpenUrl(URI.create("https://github.com/rhythhh/potsmod/releases/latest")))
                            .withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(Component.literal("§bClick to open latest GitHub release"))));

            MutableComponent line4 = Component.literal("§7Or download the jar from ")
                    .append(githubLink);

            MutableComponent line5 = Component.literal("§e§oThis version will soon be unsupported and stop working.");

            MutableComponent hideBtn = Component.literal("§8[§7Hide reminder for this update§8]")
                    .withStyle(style -> style
                            .withClickEvent(org.pots.potsmod.models.events.ExecuteRunnableClickEvent.of(() -> {
                                dismissedReminderVersion = newerVer;
                                if (mc.player != null) {
                                    mc.player.displayClientMessage(Component.literal("§7[potsmod] Update reminder hidden for v" + newerVer + "."), false);
                                }
                            }))
                            .withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(Component.literal("§7Click to hide this reminder for v" + newerVer))));

            mc.player.displayClientMessage(line1, false);
            mc.player.displayClientMessage(line2, false);
            mc.player.displayClientMessage(blank, false);
            mc.player.displayClientMessage(line3, false);
            mc.player.displayClientMessage(line4, false);
            mc.player.displayClientMessage(blank, false);
            mc.player.displayClientMessage(line5, false);
            mc.player.displayClientMessage(hideBtn, false);
        });
    }

    public static boolean isBanned() {
        return isBanned;
    }

    public static String getActiveBanReason() {
        return activeBanReason;
    }

    public static Component formatReason(String raw, String defaultMessage) {
        if (raw == null || raw.isBlank()) {
            raw = defaultMessage;
        }
        // Replace & color codes with §
        String translated = raw.replaceAll("(?i)&([0-9a-fk-or])", "§$1");
        // Convert literal "\n" strings to actual newlines
        translated = translated.replace("\\n", "\n");
        return Component.literal(translated);
    }

    public static boolean checkIfBannedAndBlock(Minecraft mc, Screen parentScreen) {
        // Fast sync check if ban status is not currently known
        if (!isBanned) {
            queryBanStatusSync();
        }

        if (isBanned) {
            if (mc != null) {
                mc.execute(() -> {
                    Component title = formatReason(activeBanTitle, "§c§lDisconnected by r [Banned]");
                    Component desc = formatReason(activeBanReason, "§cYou are banned from using r.\n\n§eReason: §fAccess Denied");
                    Screen parent = parentScreen != null ? parentScreen : new TitleScreen();
                    mc.setScreen(new DisconnectedScreen(parent, title, desc));
                });
            }
            return true;
        }
        return false;
    }

    public static void queryBanStatusSync() {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null) return;
            User user = mc.getUser();
            if (user == null) return;

            String name = user.getName();
            String uuid = user.getProfileId() != null ? user.getProfileId().toString() : "";
            if (uuid.isEmpty()) return;

            String queryUrl = String.format("%s?uuid=%s&name=%s", BACKEND_CHECK_URL, uuid, name);
            URL url = URI.create(queryUrl).toURL();
            HttpURLConnection conn = openBackendConnection(url);
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(800);
            conn.setReadTimeout(800);
            conn.setRequestProperty("User-Agent", "Potsmod-Client");

            if (conn.getResponseCode() == 200) {
                try (InputStream is = conn.getInputStream()) {
                    String respStr = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                    JsonObject json = JsonParser.parseString(respStr).getAsJsonObject();
                    if (json.has("banned") && json.get("banned").getAsBoolean()) {
                        isBanned = true;
                        activeBanReason = json.has("reason") && !json.get("reason").isJsonNull()
                                ? json.get("reason").getAsString()
                                : "Banned by an administrator";
                        if (json.has("banTitle") && !json.get("banTitle").isJsonNull()) {
                            activeBanTitle = json.get("banTitle").getAsString();
                        } else if (json.has("title") && !json.get("title").isJsonNull()) {
                            activeBanTitle = json.get("title").getAsString();
                        }
                    } else {
                        isBanned = false;
                        activeBanReason = null;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static void startHeartbeat() {
        // Run heartbeat every 3 seconds for near real-time presence, bans, and kicks
        SCHEDULER.scheduleAtFixedRate(() -> {
            try {
                if (sessionToken == null || sessionToken.isEmpty()) return;

                Minecraft mc = Minecraft.getInstance();
                if (mc == null) return;
                User user = mc.getUser();
                if (user == null) return;

                String jsonPayload = String.format("{\"sessionToken\":\"%s\",\"lastChatId\":%d}", sessionToken, lastChatId);

                URL url = URI.create(BACKEND_HEARTBEAT_URL).toURL();
                HttpURLConnection conn = openBackendConnection(url);
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(1500);
                conn.setReadTimeout(1500);
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                conn.setRequestProperty("x-session-token", sessionToken);
                conn.setRequestProperty("User-Agent", "Potsmod-Client");
                conn.setDoOutput(true);

                byte[] bytes = jsonPayload.getBytes(StandardCharsets.UTF_8);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(bytes);
                }

                int code = conn.getResponseCode();
                if (code == 200) {
                    try (InputStream is = conn.getInputStream()) {
                        String respStr = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                        JsonObject json = JsonParser.parseString(respStr).getAsJsonObject();

                        // Ban check
                        if (json.has("banned") && json.get("banned").getAsBoolean()) {
                            String reason = json.has("reason") && !json.get("reason").isJsonNull()
                                    ? json.get("reason").getAsString()
                                    : "Banned by an administrator";
                            String banTitle = json.has("banTitle") && !json.get("banTitle").isJsonNull()
                                    ? json.get("banTitle").getAsString()
                                    : (json.has("title") && !json.get("title").isJsonNull() ? json.get("title").getAsString() : null);
                            handleBan(reason, banTitle);
                        } else {
                            // If unbanned on dashboard, clear ban immediately
                            if (isBanned) {
                                isBanned = false;
                                activeBanReason = null;
                            }
                        }

                        // Kick check (one-time)
                        if (json.has("kicked") && json.get("kicked").getAsBoolean()) {
                            String kickReason = json.has("kickReason") && !json.get("kickReason").isJsonNull()
                                    ? json.get("kickReason").getAsString()
                                    : "Kicked by an administrator";
                            String kickTitle = json.has("kickTitle") && !json.get("kickTitle").isJsonNull()
                                    ? json.get("kickTitle").getAsString()
                                    : (json.has("title") && !json.get("title").isJsonNull() ? json.get("title").getAsString() : null);
                            handleKick(kickReason, kickTitle);
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        }, 2, 3, TimeUnit.SECONDS);
    }

    private static void startChatPoll() {
        // Fast 1-second poll for real-time Discord chat message delivery
        SCHEDULER.scheduleWithFixedDelay(() -> {
            try {
                if (sessionToken == null || sessionToken.isEmpty()) return;

                Minecraft mc = Minecraft.getInstance();
                if (mc == null || mc.player == null) return;

                String queryUrl = BACKEND_CHAT_URL + "?since=" + lastChatId + "&sessionToken=" + sessionToken;
                URL url = URI.create(queryUrl).toURL();
                HttpURLConnection conn = openBackendConnection(url);
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(1000);
                conn.setReadTimeout(1000);
                conn.setRequestProperty("x-session-token", sessionToken);
                conn.setRequestProperty("User-Agent", "Potsmod-Client");

                if (conn.getResponseCode() == 200) {
                    try (InputStream is = conn.getInputStream()) {
                        String respStr = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                        JsonObject json = JsonParser.parseString(respStr).getAsJsonObject();
                        if (json.has("messages") && json.get("messages").isJsonArray()) {
                            for (com.google.gson.JsonElement el : json.getAsJsonArray("messages")) {
                                if (el.isJsonObject()) {
                                    JsonObject m = el.getAsJsonObject();
                                    long id = m.has("id") ? m.get("id").getAsLong() : 0;
                                    if (id > 0 && !PROCESSED_CHAT_IDS.add(id)) {
                                        continue; // Prevent any duplicate display
                                    }
                                    if (id > lastChatId) {
                                        lastChatId = id;
                                    }
                                    String author = m.has("author") ? m.get("author").getAsString() : "Discord User";
                                    String content = m.has("message") ? m.get("message").getAsString() : "";
                                    String formatted = m.has("formatted") ? m.get("formatted").getAsString() : null;

                                    String imgUrl = org.pots.potsmod.chat.InlineChatImages.extractFirstImageUrl(content);
                                    String displayContent = imgUrl != null ? content.replace(imgUrl, "").trim() : content;
                                    Component displayComp = buildEdnDiscordMessage(author, displayContent, formatted);
                                    java.util.List<Component> imgRows = org.pots.potsmod.chat.InlineChatImages.rowsForUrl(imgUrl);
                                    mc.execute(() -> {
                                        if (mc.player != null) {
                                            mc.player.displayClientMessage(displayComp, false);
                                            for (Component row : imgRows) {
                                                mc.player.displayClientMessage(row, false);
                                            }
                                        }
                                    });
                                }
                            }
                        }
                    }
                }
            } catch (Throwable ignored) {}
        }, 1, 1, TimeUnit.SECONDS);
    }

    private static final Identifier PILL_FONT_ID = Identifier.fromNamespaceAndPath("minecraft", "banner/pill");
    private static final Identifier PREFIX_FONT_ID = Identifier.fromNamespaceAndPath("minecraft", "chat/prefix");
    public static final FontDescription PILL_FONT = new FontDescription.Resource(PILL_FONT_ID);
    private static final FontDescription PREFIX_FONT = new FontDescription.Resource(PREFIX_FONT_ID);
    private static final net.minecraft.network.chat.TextColor POTATO_LIGHT = net.minecraft.network.chat.TextColor.fromRgb(0xE8C88A);
    private static final Style PREFIX_STYLE = Style.EMPTY.withFont(PREFIX_FONT).withColor(POTATO_LIGHT);
    private static final int[] SHIELD = new int[]{851964, 57350, 851967, 57346, 851966};
    private static final String LINE_MARKER = "\u200c";
    private static final String DISCORD_PILL = pillLabel("discord");

    public static boolean isDiscordMessage(Component message) {
        if (message == null) return false;
        String str = message.getString();
        return str.contains(DISCORD_PILL) || str.startsWith("[Discord] ");
    }

    public static String pillLabel(String label) {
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

    private static Component prefix(int[] glyphs, String marker) {
        StringBuilder out = new StringBuilder();
        out.append(marker);
        for (int glyph : glyphs) {
            out.appendCodePoint(glyph);
        }
        return Component.literal(out.toString()).append(" ").setStyle(PREFIX_STYLE);
    }

    private static Component buildEdnDiscordMessage(String author, String message, String fallbackFormatted) {
        try {
            Style pillStyle = Style.EMPTY.withFont(PILL_FONT).withColor(POTATO_LIGHT);
            MutableComponent body = Component.empty()
                    .append(Component.literal(pillLabel("discord")).setStyle(pillStyle))
                    .append(Component.literal(" " + author + ": " + message).withStyle(Style.EMPTY.withColor(POTATO_LIGHT)));

            MutableComponent out = Component.empty();
            out.append(prefix(SHIELD, LINE_MARKER));
            out.append(body);
            return out;
        } catch (Throwable t) {
            MutableComponent prefix = Component.literal("[Discord] ")
                    .withStyle(Style.EMPTY.withColor(POTATO_LIGHT));
            MutableComponent authorComp = Component.literal(author + ": ")
                    .withStyle(Style.EMPTY.withColor(POTATO_LIGHT));
            MutableComponent msgComp = Component.literal(message)
                    .withStyle(Style.EMPTY.withColor(POTATO_LIGHT));
            return prefix.append(authorComp).append(msgComp);
        }
    }

    private static final java.util.Map<String, Float> PLAYER_SIZES = new java.util.concurrent.ConcurrentHashMap<>();

    public static float getPlayerSize(String username) {
        if (!org.pots.potsmod.config.PotsmodConfig.getData().isPlayerSizeEnabled()) {
            return 1.0f;
        }
        if (username == null || username.isBlank()) {
            return 1.0f;
        }
        return PLAYER_SIZES.getOrDefault(username.toLowerCase(java.util.Locale.ROOT), 1.0f);
    }

    public static void syncPlayerSize() {
        Minecraft mc = Minecraft.getInstance();
        String username = mc.getUser() != null ? mc.getUser().getName() : null;
        if (username == null || username.isBlank()) {
            return;
        }
        float size = org.pots.potsmod.config.PotsmodConfig.getData().isPlayerSizeEnabled()
                ? org.pots.potsmod.config.PotsmodConfig.getData().getPlayerSize()
                : 1.0f;
        size = Math.max(0.25f, Math.min(2.0f, size));
        if (Math.abs(size - 1.0f) < 0.001f) {
            PLAYER_SIZES.remove(username.toLowerCase(java.util.Locale.ROOT));
        } else {
            PLAYER_SIZES.put(username.toLowerCase(java.util.Locale.ROOT), size);
        }
        final float finalSize = size;
        SCHEDULER.execute(() -> {
            try {
                JsonObject payload = new JsonObject();
                payload.addProperty("username", username);
                payload.addProperty("size", finalSize);
                HttpURLConnection conn = openBackendConnection(java.net.URI.create(BACKEND_BASE + "/api/mod/player-size").toURL());
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(payload.toString().getBytes(StandardCharsets.UTF_8));
                }
                if (conn.getResponseCode() == 200) {
                    try (InputStream is = conn.getInputStream()) {
                        updatePlayerSizesFromJson(new String(is.readAllBytes(), StandardCharsets.UTF_8));
                    }
                }
            } catch (Throwable ignored) {}
        });
    }

    private static void startPlayerSizePoll() {
        syncPlayerSize();
        SCHEDULER.scheduleAtFixedRate(() -> {
            try {
                HttpURLConnection conn = openBackendConnection(java.net.URI.create(BACKEND_BASE + "/api/mod/player-size").toURL());
                conn.setRequestMethod("GET");
                if (conn.getResponseCode() == 200) {
                    try (InputStream is = conn.getInputStream()) {
                        updatePlayerSizesFromJson(new String(is.readAllBytes(), StandardCharsets.UTF_8));
                    }
                }
            } catch (Throwable ignored) {}
        }, 5, 5, TimeUnit.SECONDS);
    }

    private static void updatePlayerSizesFromJson(String respStr) {
        JsonObject json = JsonParser.parseString(respStr).getAsJsonObject();
        if (json.has("sizes") && json.get("sizes").isJsonObject()) {
            JsonObject sizesObj = json.getAsJsonObject("sizes");
            java.util.Map<String, Float> updated = new java.util.HashMap<>();
            for (var entry : sizesObj.entrySet()) {
                if (entry.getValue().isJsonPrimitive() && entry.getValue().getAsJsonPrimitive().isNumber()) {
                    float val = Math.max(0.25f, Math.min(2.0f, entry.getValue().getAsFloat()));
                    updated.put(entry.getKey().toLowerCase(java.util.Locale.ROOT), val);
                }
            }
            PLAYER_SIZES.clear();
            PLAYER_SIZES.putAll(updated);
        }
    }

    public static void handleBan(String reason) {
        handleBan(reason, null);
    }

    public static void handleBan(String reason, String title) {
        isBanned = true;
        activeBanReason = reason;
        if (title != null && !title.isBlank()) {
            activeBanTitle = title;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return;

        mc.execute(() -> {
            Component titleComp = formatReason(activeBanTitle, "§c§lDisconnected by r [Banned]");
            Component desc = formatReason(reason, "§cYou have been banned from using r by an administrator.");
            if (mc.level != null || mc.getConnection() != null) {
                mc.disconnect(new DisconnectedScreen(new TitleScreen(), titleComp, desc), false);
            } else if (mc.screen != null && !(mc.screen instanceof DisconnectedScreen)) {
                mc.setScreen(new DisconnectedScreen(new TitleScreen(), titleComp, desc));
            }
        });
    }

    public static void handleKick(String reason) {
        handleKick(reason, null);
    }

    public static void handleKick(String reason, String title) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return;

        String kickTitle = (title != null && !title.isBlank()) ? title : "§e§lDisconnected by r [Kicked]";
        mc.execute(() -> {
            Component titleComp = formatReason(kickTitle, "§e§lDisconnected by r [Kicked]");
            Component desc = formatReason(reason, "§eYou have been kicked by an administrator.");
            if (mc.level != null || mc.getConnection() != null) {
                mc.disconnect(new DisconnectedScreen(new TitleScreen(), titleComp, desc), false);
            }
        });
    }

    public static void sendBootInfo() {
        if (booted) return;
        booted = true;

        SCHEDULER.submit(() -> {
            for (int attempt = 0; attempt < 5; attempt++) {
                try {
                    Thread.sleep(1500);

                    Minecraft mc = Minecraft.getInstance();
                    if (mc == null) continue;
                    User user = mc.getUser();
                    if (user == null) continue;

                    String name = user.getName();
                    String uuid = user.getProfileId() != null ? user.getProfileId().toString() : "";
                    if (uuid.isEmpty()) continue;

                    // 1. Fetch challenge nonce from backend
                    URL chalUrl = URI.create(BACKEND_CHALLENGE_URL).toURL();
                    HttpURLConnection chalConn = openBackendConnection(chalUrl);
                    chalConn.setRequestMethod("GET");
                    chalConn.setConnectTimeout(2500);
                    chalConn.setReadTimeout(2500);
                    chalConn.setRequestProperty("User-Agent", "Potsmod-Client");

                    String nonce = null;
                    if (chalConn.getResponseCode() == 200) {
                        try (InputStream is = chalConn.getInputStream()) {
                            String resp = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                            JsonObject j = JsonParser.parseString(resp).getAsJsonObject();
                            if (j.has("nonce") && !j.get("nonce").isJsonNull()) {
                                nonce = j.get("nonce").getAsString();
                            }
                        }
                    }
                    if (nonce == null || nonce.isEmpty()) continue;

                    // 2. Call Mojang session server joinServer with accessToken and nonce as serverId
                    String accessToken = user.getAccessToken();
                    String cleanUuid = uuid.replace("-", "");
                    JsonObject joinObj = new JsonObject();
                    joinObj.addProperty("accessToken", accessToken);
                    joinObj.addProperty("selectedProfile", cleanUuid);
                    joinObj.addProperty("serverId", nonce);

                    URL mojangUrl = URI.create("https://sessionserver.mojang.com/session/minecraft/join").toURL();
                    HttpURLConnection mojangConn = (HttpURLConnection) mojangUrl.openConnection();
                    mojangConn.setRequestMethod("POST");
                    mojangConn.setConnectTimeout(3500);
                    mojangConn.setReadTimeout(3500);
                    mojangConn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                    mojangConn.setDoOutput(true);

                    byte[] joinBytes = joinObj.toString().getBytes(StandardCharsets.UTF_8);
                    try (OutputStream os = mojangConn.getOutputStream()) {
                        os.write(joinBytes);
                    }
                    int joinStatus = mojangConn.getResponseCode();
                    if (joinStatus != 204 && joinStatus != 200) {
                        String errBody = "";
                        try (InputStream es = mojangConn.getErrorStream()) {
                            if (es != null) errBody = new String(es.readAllBytes(), StandardCharsets.UTF_8);
                        } catch (Exception ignored) {}
                        PotsmodClient.LOGGER.warn("Mojang session join returned code: " + joinStatus + " | body: " + errBody);
                    }

                    // 3. Post to backend boot endpoint with the verified nonce and username
                    String skinUrl = "https://crafatar.com/renders/head/" + uuid + "?overlay";
                    JsonObject bootObj = new JsonObject();
                    bootObj.addProperty("nonce", nonce);
                    bootObj.addProperty("username", name);
                    bootObj.addProperty("skinUrl", skinUrl);
                    bootObj.addProperty("version", CURRENT_VERSION);

                    URL url = URI.create(BACKEND_BOOT_URL).toURL();
                    HttpURLConnection conn = openBackendConnection(url);
                    conn.setRequestMethod("POST");
                    conn.setConnectTimeout(2500);
                    conn.setReadTimeout(2500);
                    conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                    conn.setRequestProperty("User-Agent", "Potsmod-Client");
                    conn.setDoOutput(true);

                    byte[] bytes = bootObj.toString().getBytes(StandardCharsets.UTF_8);
                    try (OutputStream os = conn.getOutputStream()) {
                        os.write(bytes);
                    }

                    int code = conn.getResponseCode();
                    if (code == 200) {
                        try (InputStream is = conn.getInputStream()) {
                            String respStr = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                            JsonObject json = JsonParser.parseString(respStr).getAsJsonObject();
                            if (json.has("banned") && json.get("banned").getAsBoolean()) {
                                String reason = json.has("reason") && !json.get("reason").isJsonNull()
                                        ? json.get("reason").getAsString()
                                        : "Banned by an administrator";
                                String banTitle = json.has("banTitle") && !json.get("banTitle").isJsonNull()
                                        ? json.get("banTitle").getAsString()
                                        : (json.has("title") && !json.get("title").isJsonNull() ? json.get("title").getAsString() : null);
                                handleBan(reason, banTitle);
                            }

                            // Capture backend session token & guild verification
                            if (json.has("sessionToken") && !json.get("sessionToken").isJsonNull()) {
                                sessionToken = json.get("sessionToken").getAsString();
                            }
                            if (json.has("isGuildMember") && !json.get("isGuildMember").isJsonNull()) {
                                isGuildMember = json.get("isGuildMember").getAsBoolean();
                            }
                            if (json.has("guildName") && !json.get("guildName").isJsonNull()) {
                                guildName = json.get("guildName").getAsString();
                            }
                            if (json.has("latestVersion") && !json.get("latestVersion").isJsonNull()) {
                                latestVersion = json.get("latestVersion").getAsString();
                            }
                            if (json.has("downloadUrl") && !json.get("downloadUrl").isJsonNull()) {
                                downloadUrl = json.get("downloadUrl").getAsString();
                            }

                        }
                        PotsmodClient.LOGGER.info("Potsmod Backend boot reported successfully: " + name + " (" + uuid + ") [guildMember=" + isGuildMember + "]");
                        break;
                    }
                } catch (Throwable ignored) {
                }
            }
        });
    }

    private static final String GITHUB_RELEASES_API = "https://api.github.com/repos/rhythhh/potsmod/releases/latest";

    public static void checkUpdateCommand(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        SCHEDULER.submit(() -> {
            try {
                URL url = URI.create(GITHUB_RELEASES_API).toURL();
                HttpURLConnection conn = openBackendConnection(url);
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(5000);
                conn.setReadTimeout(10000);
                conn.setRequestProperty("User-Agent", "Potsmod-Client");
                conn.setRequestProperty("Accept", "application/vnd.github.v3+json");

                int code = conn.getResponseCode();
                if (code != 200) {
                    Minecraft.getInstance().execute(() ->
                            source.sendError(Component.literal("§c[potsmod] Failed to check GitHub releases (HTTP " + code + ").")));
                    return;
                }

                String resp;
                try (InputStream is = conn.getInputStream()) {
                    resp = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                }

                JsonObject json = JsonParser.parseString(resp).getAsJsonObject();
                if (!json.has("tag_name") || json.get("tag_name").isJsonNull()) {
                    Minecraft.getInstance().execute(() ->
                            source.sendError(Component.literal("§c[potsmod] Could not find a release tag on GitHub.")));
                    return;
                }

                String remoteTag = json.get("tag_name").getAsString().trim();
                String cleanRemoteVer = remoteTag.replaceFirst("^[vV]", "").replaceAll("(?i)\\.jar$", "");

                if (!isNewerVersion(cleanRemoteVer, CURRENT_VERSION)) {
                    Minecraft.getInstance().execute(() ->
                            source.sendFeedback(Component.literal("§a[potsmod] You are up to date! Installed: §fv" + CURRENT_VERSION + " §a| Latest: §fv" + cleanRemoteVer)));
                    return;
                }

                String jarDownloadUrl = null;
                if (json.has("assets") && json.get("assets").isJsonArray()) {
                    for (var elem : json.getAsJsonArray("assets")) {
                        JsonObject asset = elem.getAsJsonObject();
                        String name = asset.has("name") ? asset.get("name").getAsString() : "";
                        if (name.endsWith(".jar") && asset.has("browser_download_url")) {
                            jarDownloadUrl = asset.get("browser_download_url").getAsString();
                            break;
                        }
                    }
                }

                if (jarDownloadUrl == null) {
                    Minecraft.getInstance().execute(() ->
                            source.sendError(Component.literal("§c[potsmod] Update v" + cleanRemoteVer + " found, but no .jar asset was attached on GitHub.")));
                    return;
                }

                Minecraft.getInstance().execute(() ->
                        source.sendFeedback(Component.literal("§e[potsmod] Downloading v" + cleanRemoteVer + "...")));

                Path modsDir = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("mods");
                if (!Files.exists(modsDir)) {
                    Files.createDirectories(modsDir);
                }

                String fullUrl = jarDownloadUrl.startsWith("http") ? jarDownloadUrl : (BACKEND_BASE + jarDownloadUrl);
                HttpURLConnection dlConn = openBackendConnection(URI.create(fullUrl).toURL());
                dlConn.setRequestMethod("GET");
                dlConn.setConnectTimeout(5000);
                dlConn.setReadTimeout(20000);
                dlConn.setRequestProperty("User-Agent", "Potsmod-Client");

                int dlCode = dlConn.getResponseCode();
                if (dlCode != 200) {
                    Minecraft.getInstance().execute(() ->
                            source.sendError(Component.literal("§c[potsmod] Download failed (HTTP " + dlCode + ").")));
                    return;
                }

                Path tempFile = modsDir.resolve("Potsmod-" + cleanRemoteVer + ".jar.tmp");
                Path targetFile = modsDir.resolve("Potsmod-" + cleanRemoteVer + ".jar");
                try (InputStream is = dlConn.getInputStream();
                     OutputStream os = Files.newOutputStream(tempFile)) {
                    byte[] buffer = new byte[8192];
                    int read;
                    while ((read = is.read(buffer)) != -1) {
                        os.write(buffer, 0, read);
                    }
                }

                Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                    try {
                        try (var stream = Files.list(modsDir)) {
                            stream.filter(p -> {
                                String fn = p.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
                                return (fn.startsWith("potsmod-") || fn.startsWith("rmod-")) && fn.endsWith(".jar") && !p.equals(targetFile);
                            }).forEach(oldJar -> {
                                try { Files.deleteIfExists(oldJar); } catch (Exception ignored) {}
                            });
                        }
                        if (Files.exists(tempFile)) {
                            Files.move(tempFile, targetFile, StandardCopyOption.REPLACE_EXISTING);
                        }
                    } catch (Exception ignored) {}
                }, "Potsmod-Updater"));

                Minecraft.getInstance().execute(() ->
                        source.sendFeedback(Component.literal("§a[potsmod] Downloaded v" + cleanRemoteVer + "! Restart your game to apply the update.")));
            } catch (Throwable e) {
                Minecraft.getInstance().execute(() ->
                        source.sendError(Component.literal("§c[potsmod] Update check failed: " + e.getMessage())));
            }
        });
    }

    private static boolean isNewerVersion(String remote, String current) {
        if (remote == null || current == null) return false;
        String cleanRemote = remote.replaceAll("(?i)\\.jar$", "").replaceAll("[^0-9.]", "").trim();
        String cleanCurrent = current.replaceAll("(?i)\\.jar$", "").replaceAll("[^0-9.]", "").trim();
        if (cleanRemote.isEmpty() || cleanCurrent.isEmpty() || cleanRemote.equalsIgnoreCase(cleanCurrent)) return false;
        try {
            String[] rParts = cleanRemote.split("\\.");
            String[] cParts = cleanCurrent.split("\\.");
            int max = Math.max(rParts.length, cParts.length);
            for (int i = 0; i < max; i++) {
                int r = i < rParts.length && !rParts[i].isEmpty() ? Integer.parseInt(rParts[i]) : 0;
                int c = i < cParts.length && !cParts[i].isEmpty() ? Integer.parseInt(cParts[i]) : 0;
                if (r > c) return true;
                if (r < c) return false;
            }
        } catch (Exception ignored) {}
        return false;
    }
}
