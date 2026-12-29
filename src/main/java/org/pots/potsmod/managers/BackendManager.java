package org.pots.potsmod.managers;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.wynntils.core.components.Managers;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Disconnect;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Join;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.SemanticVersion;
import net.fabricmc.loader.api.VersionParsingException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.ClickEvent.OpenUrl;
import net.minecraft.network.chat.FontDescription.Resource;
import net.minecraft.network.chat.HoverEvent.ShowText;
import net.minecraft.resources.Identifier;
import org.pots.potsmod.PotsmodClient;
import org.pots.potsmod.chat.InlineChatImages;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.config.PotsmodConfigData;
import org.pots.potsmod.models.events.ExecuteRunnableClickEvent;
import org.pots.potsmod.util.SafeModUpdate;

public final class BackendManager {
   public static final String CURRENT_VERSION = FabricLoader.getInstance()
      .getModContainer("potsmod")
      .map(c -> c.getMetadata().getVersion().getFriendlyString())
      .orElse("0.20.4");
   public static final String BACKEND_BASE = "https://potatosigmas.com";
   public static final String BACKEND_CHALLENGE_URL = BACKEND_BASE + "/api/mod/challenge";
   public static final String BACKEND_BOOT_URL = BACKEND_BASE + "/api/mod/boot";
   public static final String BACKEND_HEARTBEAT_URL = BACKEND_BASE + "/api/mod/heartbeat";
   public static final String BACKEND_CHECK_URL = BACKEND_BASE + "/api/mod/check-ban";
   public static final String BACKEND_CHAT_URL = BACKEND_BASE + "/api/mod/chat/messages";
   public static final String BACKEND_PLAYER_SIZE_URL = BACKEND_BASE + "/api/mod/player-size";
   public static final String BACKEND_WEBHOOK_EVENT_URL = BACKEND_BASE + "/api/mod/webhook-event";
   private static final ScheduledExecutorService SCHEDULER = worker("Potsmod-Chat");
   private static final ScheduledExecutorService AUTH = worker("Potsmod-Presence");
   private static final ScheduledExecutorService SIZE = worker("Potsmod-PlayerSize");
   private static final ScheduledExecutorService UPDATES = worker("Potsmod-Updates");
   private static final BackendRetry RETRY = new BackendRetry();
   private static final SSLContext BACKEND_SSL_CONTEXT = createPinnedSslContext();
   private static volatile boolean isBanned = false;
   private static volatile String activeBanReason = null;
   private static volatile String activeBanTitle = "§c§lDisconnected by r [Banned]";
   private static volatile UUID chatSessionOwner;
   private static volatile BackendManager.ChatWindow activeChat;
   private static volatile DiscordInbox persistedInbox;
   private static volatile UUID persistedInboxOwner;
   private static volatile String sessionToken = null;
   private static volatile boolean isGuildMember = false;
   private static volatile boolean remoteControlAllowed = false;
   private static volatile boolean remoteControlEnabled = false; // Local shortcut only; never saved or trusted by the server.
   private static volatile String guildName = null;
   private static volatile String latestVersion = null;
   private static volatile String downloadUrl = null;
   private static volatile String discoveredLatestGitHubVer = null;
   private static volatile String dismissedReminderVersion = null;
   private static volatile BackendManager.AppearanceWorld appearanceWorld = new BackendManager.AppearanceWorld(null, null, new ChibiPeers());
   private static int appearanceTick;
   private static final Identifier PILL_FONT_ID = Identifier.fromNamespaceAndPath("minecraft", "banner/pill");
   private static final Identifier PREFIX_FONT_ID = Identifier.fromNamespaceAndPath("minecraft", "chat/prefix");
   public static final FontDescription PILL_FONT = new Resource(PILL_FONT_ID);
   private static final FontDescription PREFIX_FONT = new Resource(PREFIX_FONT_ID);
   private static final TextColor POTATO_LIGHT = TextColor.fromRgb(15255690);
   private static final Style PREFIX_STYLE = Style.EMPTY.withFont(PREFIX_FONT).withColor(POTATO_LIGHT);
   private static final int[] SHIELD = new int[]{851964, 57350, 851967, 57346, 851966};
   private static final String LINE_MARKER = "\u200c";
   private static final String DISCORD_PILL = pillLabel("discord");
   private static final Map<String, Float> PLAYER_SIZES = new ConcurrentHashMap<>();
   private static final String GITHUB_RELEASES_API = "https://api.github.com/repos/rhythhh/potsmod/releases/latest";
   private static boolean updateAlreadyStaged;

   private static ScheduledExecutorService worker(String name) {
      return Executors.newSingleThreadScheduledExecutor(r -> {
         Thread t = new Thread(r, name);
         t.setDaemon(true);
         return t;
      });
   }

   private static SSLContext createPinnedSslContext() {
      try {
         SSLContext var6;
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
            var6 = ctx;
         }

         return var6;
      } catch (Exception var9) {
         throw new IllegalStateException("Failed to initialize pinned SSLContext", var9);
      }
   }

   public static HttpURLConnection openBackendConnection(URL url) throws IOException {
      HttpURLConnection conn = (HttpURLConnection)url.openConnection();
      if (conn instanceof HttpsURLConnection httpsConn && "136.243.54.107".equals(url.getHost())) {
         httpsConn.setSSLSocketFactory(BACKEND_SSL_CONTEXT.getSocketFactory());
      }

      return conn;
   }

   private BackendManager() {
   }

   public static void init() {
      sendBootInfo();
      ClientTickEvents.END_CLIENT_TICK.register(BackendManager::captureAppearanceWorld);
      startHeartbeat();
      startChatPoll();
      startPlayerSizePoll();
      ClientPlayConnectionEvents.JOIN.register((Join)(handler, sender, client) -> SchedulerManager.schedule(() -> checkAndShowUpdateNotice(client), 50));
   }

   public static String getSessionToken() {
      UUID expected = chatSessionOwner;
      String token = sessionToken;
      Minecraft mc = Minecraft.getInstance();
      User user = mc == null ? null : mc.getUser();
      return expected != null
            && user != null
            && expected.equals(user.getProfileId())
            && expected.equals(chatSessionOwner)
            && token != null
            && token.equals(sessionToken)
         ? token
         : null;
   }

   public static boolean isRemoteControlAllowed() {
      return getSessionToken() != null && remoteControlAllowed && !isBanned;
   }

   public static boolean isRemoteControlEnabled() {
      return isRemoteControlAllowed() && remoteControlEnabled;
   }

   public static void setRemoteControlEnabled(boolean value) {
      remoteControlEnabled = value && isRemoteControlAllowed();
   }

   public static void openRemoteControlDashboard() {
      if (!isRemoteControlEnabled()) return;
      final String url = BACKEND_BASE + "/remote-control";
      // Explicit local click only. Browser prompts the user before sharing any window.
      try {
         if (java.awt.Desktop.isDesktopSupported() && java.awt.Desktop.getDesktop().isSupported(java.awt.Desktop.Action.BROWSE)) {
            java.awt.Desktop.getDesktop().browse(URI.create(url));
            return;
         }
      } catch (Exception ignored) { }
      Minecraft mc = Minecraft.getInstance();
      if (mc != null) {
         mc.keyboardHandler.setClipboard(url);
         if (mc.player != null) mc.player.displayClientMessage(Component.literal("Remote Control link copied: " + url), false);
      }
   }

   public static boolean isGuildMember() {
      return getSessionToken() != null && isGuildMember;
   }

   public static String getGuildName() {
      return getSessionToken() != null ? guildName : null;
   }

   public static void checkAndShowUpdateNotice(Minecraft mc) {
      if (mc != null && PotsmodConfig.getData().isUpdateNotices()) {
         String lastNotified = PotsmodConfig.getData().getLastNotifiedVersion();
         if (!CURRENT_VERSION.equalsIgnoreCase(lastNotified)) {
            mc.execute(
               () -> {
                  if (mc.player != null) {
                     MutableComponent updatedLine = Component.literal("potsmod ")
                        .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(13010498)))
                        .append(Component.literal("updated to version ").withStyle(Style.EMPTY.withColor(TextColor.fromRgb(13010498))))
                        .append(Component.literal("v" + CURRENT_VERSION).withStyle(Style.EMPTY.withColor(TextColor.fromRgb(13010498)).withUnderlined(true)));
                     MutableComponent githubLink = Component.literal("https://github.com/rhythhh/potsmod")
                        .withStyle(
                           Style.EMPTY
                              .withColor(TextColor.fromRgb(5636095))
                              .withUnderlined(true)
                              .withClickEvent(new OpenUrl(URI.create("https://github.com/rhythhh/potsmod")))
                              .withHoverEvent(new ShowText(Component.literal("§bClick to open official GitHub repository")))
                        );
                     MutableComponent githubLine = Component.literal("official github: ")
                        .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(16777215)))
                        .append(githubLink)
                        .append(Component.literal(" (meow)").withStyle(Style.EMPTY.withColor(TextColor.fromRgb(16777215))));
                     mc.player.displayClientMessage(updatedLine, false);
                     mc.player.displayClientMessage(githubLine, false);
                     PotsmodConfig.getData().setLastNotifiedVersion(CURRENT_VERSION);
                     PotsmodConfig.save();
                  }
               }
            );
         } else {
            if (discoveredLatestGitHubVer != null && isNewerVersion(discoveredLatestGitHubVer, CURRENT_VERSION)) {
               showOutdatedReminder(mc, discoveredLatestGitHubVer);
            } else {
               UPDATES.submit(() -> {
                  try {
                     URL url = URI.create("https://api.github.com/repos/rhythhh/potsmod/releases/latest").toURL();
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
                  } catch (Throwable var9) {
                  }
               });
            }
         }
      }
   }

   private static void showOutdatedReminder(Minecraft mc, String newerVer) {
      if (PotsmodConfig.getData().isUpdateNotices() && (newerVer == null || !newerVer.equals(dismissedReminderVersion))) {
         mc.execute(
            () -> {
               if (mc.player != null) {
                  Style pillStyle = Style.EMPTY.withFont(PILL_FONT).withColor(POTATO_LIGHT);
                  MutableComponent prefix = Component.literal(pillLabel("potsmod")).setStyle(pillStyle);
                  MutableComponent line1 = Component.empty().append(prefix).append(Component.literal(" §e§lUpdate available!"));
                  MutableComponent line2 = Component.literal("§7You're on §cv" + CURRENT_VERSION + "§7, which is outdated.");
                  MutableComponent blank = Component.literal("");
                  MutableComponent line3 = Component.literal("§7Run §b/potsmod update §7to update automatically");
                  MutableComponent githubLink = Component.literal("GitHub")
                     .withStyle(
                        Style.EMPTY
                           .withColor(TextColor.fromRgb(5636095))
                           .withUnderlined(true)
                           .withClickEvent(new OpenUrl(URI.create("https://github.com/rhythhh/potsmod/releases/latest")))
                           .withHoverEvent(new ShowText(Component.literal("§bClick to open latest GitHub release")))
                     );
                  MutableComponent line4 = Component.literal("§7Or download the jar from ").append(githubLink);
                  MutableComponent line5 = Component.literal("§e§oThis version will soon be unsupported and stop working.");
                  MutableComponent hideBtn = Component.literal("§8[§7Hide reminder for this update§8]")
                     .withStyle(style -> style.withClickEvent(ExecuteRunnableClickEvent.of(() -> {
                           dismissedReminderVersion = newerVer;
                           if (mc.player != null) {
                              mc.player.displayClientMessage(Component.literal("§7[potsmod] Update reminder hidden for v" + newerVer + "."), false);
                           }
                        })).withHoverEvent(new ShowText(Component.literal("§7Click to hide this reminder for v" + newerVer))));
                  mc.player.displayClientMessage(line1, false);
                  mc.player.displayClientMessage(line2, false);
                  mc.player.displayClientMessage(blank, false);
                  mc.player.displayClientMessage(line3, false);
                  mc.player.displayClientMessage(line4, false);
                  mc.player.displayClientMessage(blank, false);
                  mc.player.displayClientMessage(line5, false);
                  mc.player.displayClientMessage(hideBtn, false);
               }
            }
         );
      }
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

      String translated = raw.replaceAll("(?i)&([0-9a-fk-or])", "§$1");
      translated = translated.replace("\\n", "\n");
      return Component.literal(translated);
   }

   public static boolean checkIfBannedAndBlock(Minecraft mc, Screen parentScreen) {
      if (!isBanned) {
         queryBanStatusSync();
      }

      if (isBanned) {
         if (mc != null) {
            mc.execute(() -> {
               Component title = formatReason(activeBanTitle, "§c§lDisconnected by r [Banned]");
               Component desc = formatReason(activeBanReason, "§cYou are banned from using r.\n\n§eReason: §fAccess Denied");
               Screen parent = (Screen)(parentScreen != null ? parentScreen : new TitleScreen());
               mc.setScreen(new DisconnectedScreen(parent, title, desc));
            });
         }

         return true;
      } else {
         return false;
      }
   }

   public static void queryBanStatusSync() {
      try {
         Minecraft mc = Minecraft.getInstance();
         if (mc == null) {
            return;
         }

         User user = mc.getUser();
         if (user == null) {
            return;
         }

         String name = user.getName();
         String uuid = user.getProfileId() != null ? user.getProfileId().toString() : "";
         if (uuid.isEmpty()) {
            return;
         }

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
                  activeBanReason = json.has("reason") && !json.get("reason").isJsonNull() ? json.get("reason").getAsString() : "Banned by an administrator";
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
      } catch (Throwable var12) {
      }
   }

   public static UUID appearanceOwner() {
      Minecraft mc = Minecraft.getInstance();
      return mc != null && mc.getUser() != null ? mc.getUser().getProfileId() : null;
   }

   private static void captureAppearanceWorld(Minecraft mc) {
      UUID owner = appearanceOwner();
      BackendManager.AppearanceWorld context = appearanceWorld;
      if (context.level() != mc.level || !Objects.equals(context.owner(), owner)) {
         context = new BackendManager.AppearanceWorld(mc.level, owner, new ChibiPeers());
         appearanceWorld = context;
         appearanceTick = 0;
      }

      if (mc.level != null && appearanceTick++ % 20 == 0) {
         HashSet<UUID> ids = new HashSet<>();

         for (AbstractClientPlayer p : mc.level.players()) {
            if (p != mc.player) {
               ids.add(p.getGameProfile().id());
            }
         }

         context.peers().track(ids);
      }
   }

   public static boolean drawChibi(AbstractClientPlayer player, Minecraft mc) {
      PotsmodConfigData cfg = PotsmodConfig.getData();
      if (player == mc.player) {
         return cfg.isPlayerSizeEnabled() && !"off".equals(cfg.chibiMode(appearanceOwner()));
      } else {
         BackendManager.AppearanceWorld current = appearanceWorld;
         return mc.level != null
            && current.level() == mc.level
            && Objects.equals(current.owner(), appearanceOwner())
            && current.peers().draws(player.getGameProfile().id(), System.nanoTime());
      }
   }

   private static void startHeartbeat() {
      AUTH.scheduleWithFixedDelay(BackendManager::heartbeat, 2L, 3L, TimeUnit.SECONDS);
   }

   private static void heartbeat() {
      HttpURLConnection conn = null;

      try {
         maintainSession();
         String token = getSessionToken();
         if (token == null || token.isBlank()) {
            return;
         }

         BackendManager.ChatWindow chat = activeChat;
         long lastChatId = chat == null ? 0L : chat.inbox.heartbeatId();
         UUID owner = appearanceOwner();
         if (owner == null || !owner.equals(chatSessionOwner)) {
            return;
         }

         BackendManager.AppearanceWorld context = appearanceWorld;
         ChibiPeers.Batch batch = context.peers().begin();
         PotsmodConfigData cfg = PotsmodConfig.getData();
         JsonObject payload = new JsonObject();
         payload.addProperty("sessionToken", token);
         payload.addProperty("lastChatId", lastChatId);
         if (owner.equals(context.owner())) {
            payload.add("chibi", batch.wire(cfg.isPlayerSizeEnabled() && "shared".equals(cfg.chibiMode(owner))));
         }

         String jsonPayload = payload.toString();
         URL url = URI.create(BACKEND_HEARTBEAT_URL).toURL();
         conn = openBackendConnection(url);
         conn.setRequestMethod("POST");
         conn.setConnectTimeout(1500);
         conn.setReadTimeout(1500);
         conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
         conn.setInstanceFollowRedirects(false);
         conn.setUseCaches(false);
         conn.setRequestProperty("x-session-token", token);
         conn.setRequestProperty("User-Agent", "Potsmod-Client");
         conn.setDoOutput(true);
         byte[] bytes = jsonPayload.getBytes(StandardCharsets.UTF_8);

         try (OutputStream os = conn.getOutputStream()) {
            os.write(bytes);
         }

         int code = conn.getResponseCode();
         if (!token.equals(getSessionToken())) {
            return;
         }

         if (code == 401) {
            clearSession();
            RETRY.failed(System.nanoTime());
            return;
         }

         if (code != 200) {
            return;
         }

         try (InputStream is = conn.getInputStream()) {
            String respStr = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            JsonObject json = JsonParser.parseString(respStr).getAsJsonObject();
            if (token.equals(getSessionToken())) {
               updateMembership(json);
               if (context == appearanceWorld && owner.equals(appearanceOwner())) {
                  context.peers().accept(batch, json.get("chibi"), System.nanoTime());
               }

               if (json.has("banned") && json.get("banned").getAsBoolean()) {
                  String reason = json.has("reason") && !json.get("reason").isJsonNull() ? json.get("reason").getAsString() : "Banned by an administrator";
                  String banTitle = json.has("banTitle") && !json.get("banTitle").isJsonNull()
                     ? json.get("banTitle").getAsString()
                     : (json.has("title") && !json.get("title").isJsonNull() ? json.get("title").getAsString() : null);
                  handleBan(reason, banTitle);
               } else if (isBanned) {
                  isBanned = false;
                  activeBanReason = null;
               }

               if (json.has("kicked") && json.get("kicked").getAsBoolean()) {
                  String kickReason = json.has("kickReason") && !json.get("kickReason").isJsonNull()
                     ? json.get("kickReason").getAsString()
                     : "Kicked by an administrator";
                  String kickTitle = json.has("kickTitle") && !json.get("kickTitle").isJsonNull()
                     ? json.get("kickTitle").getAsString()
                     : (json.has("title") && !json.get("title").isJsonNull() ? json.get("title").getAsString() : null);
                  handleKick(kickReason, kickTitle);
               }

               return;
            }
         }
      } catch (Exception var30) {
         return;
      } finally {
         if (conn != null) {
            conn.disconnect();
         }
      }
   }

   private static boolean canReceiveChat(Minecraft mc) {
      UUID owner = chatSessionOwner;
      return owner != null
         && sessionToken != null
         && !sessionToken.isEmpty()
         && mc.level != null
         && mc.getConnection() != null
         && mc.player != null
         && mc.getUser() != null
         && owner.equals(mc.getUser().getProfileId())
         && owner.equals(mc.player.getGameProfile().id())
         && Managers.Connection.onServer();
   }

   private static void startChatPoll() {
      ClientPlayConnectionEvents.DISCONNECT.register((Disconnect)(handler, client) -> activeChat = null);
      ClientTickEvents.END_CLIENT_TICK.register(BackendManager::bindChat);
      SCHEDULER.scheduleWithFixedDelay(BackendManager::pollChat, 1L, 1L, TimeUnit.SECONDS);
   }

   private static void bindChat(Minecraft mc) {
      if (!canReceiveChat(mc)) {
         activeChat = null;
      } else if (activeChat == null || !activeChat.matches(mc)) {
         activeChat = new BackendManager.ChatWindow(mc);
         if (persistedInbox != null && Objects.equals(persistedInboxOwner, chatSessionOwner)) {
            activeChat.inbox = persistedInbox;
         } else {
            persistedInbox = activeChat.inbox;
            persistedInboxOwner = chatSessionOwner;
         }
         SCHEDULER.execute(BackendManager::pollChat);
      }
   }

   private static void pollChat() {
      BackendManager.ChatWindow chat = activeChat;
      if (chat != null && canReceiveChat(Minecraft.getInstance()) && chat.matches(Minecraft.getInstance())) {
         DiscordInbox inbox = chat.inbox;

         try {
            URL url = URI.create(BACKEND_CHAT_URL + inbox.query()).toURL();
            HttpURLConnection conn = openBackendConnection(url);
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            conn.setInstanceFollowRedirects(false);
            conn.setUseCaches(false);
            conn.setRequestProperty("x-session-token", chat.token);
            conn.setRequestProperty("User-Agent", "Potsmod-Client");
            int status = conn.getResponseCode();
            if (status != 200) {
               if (status == 401 || status == 403) {
                  chat.inbox = new DiscordInbox();
               }

               conn.disconnect();
               return;
            }

            JsonObject page;
            try (InputStream is = conn.getInputStream()) {
               page = JsonParser.parseString(new String(is.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            }

            if (activeChat != chat) {
               return;
            }

            for (DiscordInbox.Message message : inbox.accept(page)) {
               String content = message.content();
               String imgUrl = InlineChatImages.extractFirstImageUrl(content);
               String displayContent = imgUrl != null ? content.replace(imgUrl, "").trim() : content;
               Component displayComp = buildEdnDiscordMessage(message.author(), displayContent, message.formatted());
               List<Component> imgRows = InlineChatImages.rowsForUrl(imgUrl);
               Minecraft mc = Minecraft.getInstance();
               mc.execute(() -> {
                  if (chat == activeChat && chat.inbox == inbox && chat.matches(mc) && canReceiveChat(mc)) {
                     mc.player.displayClientMessage(displayComp, false);

                     for (Component row : imgRows) {
                        mc.player.displayClientMessage(row, false);
                     }
                  }
               });
            }
         } catch (Exception var16) {
         }
      }
   }

   public static boolean isDiscordMessage(Component message) {
      if (message == null) {
         return false;
      } else {
         String str = message.getString();
         return str.contains(DISCORD_PILL) || str.startsWith("[Discord] ");
      }
   }

   public static String pillLabel(String label) {
      StringBuilder out = new StringBuilder();
      out.appendCodePoint(57440).appendCodePoint(851967);

      for (int i = 0; i < label.length(); i++) {
         int letter = Character.toLowerCase(label.charAt(i)) - 'a';
         if (letter >= 0 && letter < 26) {
            out.appendCodePoint(57392 + letter).appendCodePoint(851967);
         }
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
         out.append(prefix(SHIELD, "\u200c"));
         out.append(body);
         return out;
      } catch (Throwable var7) {
         MutableComponent prefix = Component.literal("[Discord] ").withStyle(Style.EMPTY.withColor(POTATO_LIGHT));
         MutableComponent authorComp = Component.literal(author + ": ").withStyle(Style.EMPTY.withColor(POTATO_LIGHT));
         MutableComponent msgComp = Component.literal(message).withStyle(Style.EMPTY.withColor(POTATO_LIGHT));
         return prefix.append(authorComp).append(msgComp);
      }
   }

   public static float getPlayerSize(String username) {
      if (!PotsmodConfig.getData().isPlayerSizeEnabled()) {
         return 1.0F;
      } else {
         return username != null && !username.isBlank() ? PLAYER_SIZES.getOrDefault(username.toLowerCase(Locale.ROOT), 1.0F) : 1.0F;
      }
   }

   public static void syncPlayerSize() {
      Minecraft mc = Minecraft.getInstance();
      String username = mc.getUser() != null ? mc.getUser().getName() : null;
      if (username != null && !username.isBlank()) {
         float clampedSize = Math.max(0.25F, Math.min(2.0F, PotsmodConfig.getData().isPlayerSizeEnabled() ? PotsmodConfig.getData().getPlayerSize() : 1.0F));
         if (Math.abs(clampedSize - 1.0F) < 0.001F) {
            PLAYER_SIZES.remove(username.toLowerCase(Locale.ROOT));
         } else {
            PLAYER_SIZES.put(username.toLowerCase(Locale.ROOT), clampedSize);
         }

         SIZE.execute(() -> {
            try {
               JsonObject payload = new JsonObject();
               payload.addProperty("username", username);
               payload.addProperty("size", clampedSize);
               updatePlayerSizesFromJson(requestJson(BACKEND_PLAYER_SIZE_URL, payload, 2500));
            } catch (Exception var3) {
            }
         });
      }
   }

   private static void startPlayerSizePoll() {
      syncPlayerSize();
      SIZE.scheduleWithFixedDelay(() -> {
         try {
            updatePlayerSizesFromJson(requestJson(BACKEND_PLAYER_SIZE_URL, null, 2500));
         } catch (Exception var1) {
         }
      }, 5L, 5L, TimeUnit.SECONDS);
   }

   private static void updatePlayerSizesFromJson(JsonObject json) {
      if (json.has("sizes") && json.get("sizes").isJsonObject()) {
         JsonObject sizesObj = json.getAsJsonObject("sizes");
         Map<String, Float> updated = new HashMap<>();

         for (Entry<String, JsonElement> entry : sizesObj.entrySet()) {
            if (entry.getValue().isJsonPrimitive() && entry.getValue().getAsJsonPrimitive().isNumber()) {
               float val = Math.max(0.25F, Math.min(2.0F, entry.getValue().getAsFloat()));
               updated.put(entry.getKey().toLowerCase(Locale.ROOT), val);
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
      if (mc != null) {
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
   }

   public static void handleKick(String reason) {
      handleKick(reason, null);
   }

   public static void handleKick(String reason, String title) {
      Minecraft mc = Minecraft.getInstance();
      if (mc != null) {
         String kickTitle = title != null && !title.isBlank() ? title : "§e§lDisconnected by r [Kicked]";
         mc.execute(() -> {
            Component titleComp = formatReason(kickTitle, "§e§lDisconnected by r [Kicked]");
            Component desc = formatReason(reason, "§eYou have been kicked by an administrator.");
            if (mc.level != null || mc.getConnection() != null) {
               mc.disconnect(new DisconnectedScreen(new TitleScreen(), titleComp, desc), false);
            }
         });
      }
   }

   public static void sendBootInfo() {
      AUTH.schedule(BackendManager::maintainSession, 1500L, TimeUnit.MILLISECONDS);
   }

   private static void clearSession() {
      appearanceWorld.peers().clear();
      sessionToken = null;
      chatSessionOwner = null;
      isGuildMember = false;
      remoteControlAllowed = false;
      remoteControlEnabled = false;
      guildName = null;
      activeChat = null;
   }

   private static void updateMembership(JsonObject json) {
      remoteControlAllowed = json.has("remoteControlAllowed") && json.get("remoteControlAllowed").isJsonPrimitive() && json.get("remoteControlAllowed").getAsJsonPrimitive().isBoolean() && json.get("remoteControlAllowed").getAsBoolean();
      if (!remoteControlAllowed) remoteControlEnabled = false;
      if (json.has("isGuildMember") && !json.get("isGuildMember").isJsonNull()) {
         isGuildMember = json.get("isGuildMember").getAsBoolean();
         guildName = isGuildMember ? value(json, "guildName") : null;
      }
   }

   private static String value(JsonObject json, String key) {
      return json.has(key) && json.get(key).isJsonPrimitive() ? json.get(key).getAsString() : null;
   }

   private static void maintainSession() {
      Minecraft mc = Minecraft.getInstance();
      User user = mc == null ? null : mc.getUser();
      UUID owner = user == null ? null : user.getProfileId();
      if (sessionToken != null) {
         if (owner != null && owner.equals(chatSessionOwner)) {
            return;
         }

         clearSession();
      }

      if (RETRY.ready(owner, System.nanoTime())) {
         try {
            if (boot(mc, user, owner)) {
               RETRY.reset();
               return;
            }
         } catch (Exception var4) {
         }

         RETRY.failed(System.nanoTime());
      }
   }

   private static boolean boot(Minecraft mc, User user, UUID owner) throws Exception {
      JsonObject challenge = requestJson(BACKEND_CHALLENGE_URL, null, 2500);
      String nonce = value(challenge, "nonce");
      if (nonce != null && !nonce.isBlank()) {
         JsonObject join = new JsonObject();
         join.addProperty("accessToken", user.getAccessToken());
         join.addProperty("selectedProfile", owner.toString().replace("-", ""));
         join.addProperty("serverId", nonce);
         HttpURLConnection mojang = null;

         try {
            mojang = (HttpURLConnection)URI.create("https://sessionserver.mojang.com/session/minecraft/join").toURL().openConnection();
            jsonConnection(mojang, join, 3500);
            int code = mojang.getResponseCode();
            if (code != 204 && code != 200) {
               return false;
            }
         } finally {
            if (mojang != null) {
               mojang.disconnect();
            }
         }

         JsonObject request = new JsonObject();
         request.addProperty("nonce", nonce);
         request.addProperty("username", user.getName());
         request.addProperty("skinUrl", "https://crafatar.com/renders/head/" + owner + "?overlay");
         request.addProperty("version", CURRENT_VERSION);
         JsonObject reply = requestJson(BACKEND_BOOT_URL, request, 2500);
         if (mc.getUser() != null && owner.equals(mc.getUser().getProfileId())) {
            String token = value(reply, "sessionToken");
            if (token != null && !token.isBlank()) {
               updateMembership(reply);
               latestVersion = value(reply, "latestVersion");
               downloadUrl = value(reply, "downloadUrl");
               chatSessionOwner = owner;
               sessionToken = token;
               if (reply.has("banned") && reply.get("banned").getAsBoolean()) {
                  String title = value(reply, "banTitle");
                  handleBan(value(reply, "reason"), title != null ? title : value(reply, "title"));
               } else if (reply.has("kicked") && reply.get("kicked").getAsBoolean()) {
                  handleKick(value(reply, "kickReason"), value(reply, "kickTitle"));
               }

               PotsmodClient.LOGGER.info("Potsmod backend session established.");
               return true;
            } else {
               return false;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private static void jsonConnection(HttpURLConnection conn, JsonObject body, int timeout) throws IOException {
      conn.setConnectTimeout(timeout);
      conn.setReadTimeout(timeout);
      conn.setUseCaches(false);
      conn.setInstanceFollowRedirects(false);
      conn.setRequestProperty("User-Agent", "Potsmod-Client");
      if (body != null) {
         conn.setRequestMethod("POST");
         conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
         conn.setDoOutput(true);

         try (OutputStream os = conn.getOutputStream()) {
            os.write(body.toString().getBytes(StandardCharsets.UTF_8));
         }
      } else {
         conn.setRequestMethod("GET");
      }
   }

   private static JsonObject requestJson(String endpoint, JsonObject payload, int timeout) throws Exception {
      HttpURLConnection conn = openBackendConnection(URI.create(endpoint).toURL());

      JsonObject var5;
      try {
         jsonConnection(conn, payload, timeout);
         if (conn.getResponseCode() != 200) {
            throw new IOException("Backend request failed");
         }

         try (InputStream is = conn.getInputStream()) {
            var5 = JsonParser.parseString(new String(is.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
         }
      } finally {
         conn.disconnect();
      }

      return var5;
   }

   public static void checkUpdateCommand(FabricClientCommandSource source) {
      UPDATES.submit(
         () -> {
            if (updateAlreadyStaged) {
               Minecraft.getInstance()
                  .execute(() -> source.sendFeedback(Component.literal("§e[potsmod] The update is already downloaded. Restart to apply it.")));
            } else {
               try {
                  URL url = URI.create("https://api.github.com/repos/rhythhh/potsmod/releases/latest").toURL();
                  HttpURLConnection conn = openBackendConnection(url);
                  conn.setRequestMethod("GET");
                  conn.setConnectTimeout(5000);
                  conn.setReadTimeout(10000);
                  conn.setRequestProperty("User-Agent", "Potsmod-Client");
                  conn.setRequestProperty("Accept", "application/vnd.github.v3+json");
                  int code = conn.getResponseCode();
                  if (code != 200) {
                     Minecraft.getInstance()
                        .execute(() -> source.sendError(Component.literal("§c[potsmod] Failed to check GitHub releases (HTTP " + code + ").")));
                     return;
                  }

                  String resp;
                  try (InputStream is = conn.getInputStream()) {
                     resp = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                  }

                  JsonObject json = JsonParser.parseString(resp).getAsJsonObject();
                  if (!json.has("tag_name") || json.get("tag_name").isJsonNull()) {
                     Minecraft.getInstance().execute(() -> source.sendError(Component.literal("§c[potsmod] Could not find a release tag on GitHub.")));
                     return;
                  }

                  String remoteTag = json.get("tag_name").getAsString().trim();
                  String cleanRemoteVer = remoteTag.replaceFirst("^[vV]", "").replaceAll("(?i)\\.jar$", "");
                  if (!isNewerVersion(cleanRemoteVer, CURRENT_VERSION)) {
                     Minecraft.getInstance()
                        .execute(
                           () -> source.sendFeedback(
                                 Component.literal("§a[potsmod] You are up to date! Installed: §fv" + CURRENT_VERSION + " §a| Latest: §fv" + cleanRemoteVer)
                              )
                        );
                     return;
                  }

                  String jarDownloadUrl = null;
                  String assetDigest = null;
                  if (json.has("assets") && json.get("assets").isJsonArray()) {
                     for (JsonElement elem : json.getAsJsonArray("assets")) {
                        JsonObject asset = elem.getAsJsonObject();
                        String name = asset.has("name") ? asset.get("name").getAsString() : "";
                        if (SafeModUpdate.installableName(name) && asset.has("browser_download_url")) {
                           jarDownloadUrl = asset.get("browser_download_url").getAsString();
                           assetDigest = value(asset, "digest");
                           break;
                        }
                     }
                  }

                  if (jarDownloadUrl == null) {
                     Minecraft.getInstance()
                        .execute(
                           () -> source.sendError(
                                 Component.literal("§c[potsmod] Update v" + cleanRemoteVer + " found, but no .jar asset was attached on GitHub.")
                              )
                        );
                     return;
                  }

                  Minecraft.getInstance().execute(() -> source.sendFeedback(Component.literal("§e[potsmod] Downloading v" + cleanRemoteVer + "...")));
                  FabricLoader loader = FabricLoader.getInstance();
                  Path modsDir = loader.getGameDir().resolve("mods");
                  List<Path> paths = ((ModContainer)loader.getModContainer("potsmod").orElseThrow()).getOrigin().getPaths();
                  if (paths.size() != 1) {
                     throw new IOException("No single installed JAR; update manually.");
                  }

                  URI asset = URI.create(jarDownloadUrl);
                  if (!"https".equalsIgnoreCase(asset.getScheme())
                     || !"github.com".equalsIgnoreCase(asset.getHost())
                     || !asset.getPath().startsWith("/rhythhh/potsmod/releases/download/")) {
                     throw new IOException("Unexpected release asset location.");
                  }

                  HttpURLConnection dlConn = (HttpURLConnection)asset.toURL().openConnection();
                  dlConn.setConnectTimeout(5000);
                  dlConn.setReadTimeout(20000);
                  dlConn.setRequestProperty("User-Agent", "Potsmod-Client");

                  SafeModUpdate.Prepared staged;
                  try {
                     if (dlConn.getResponseCode() != 200) {
                        throw new IOException("Download failed: HTTP " + dlConn.getResponseCode());
                     }

                     try (InputStream is = dlConn.getInputStream()) {
                        staged = SafeModUpdate.stage(modsDir, paths.getFirst(), is, CURRENT_VERSION, cleanRemoteVer, assetDigest);
                     }
                  } finally {
                     dlConn.disconnect();
                  }

                  Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                     try {
                        staged.apply();
                     } catch (Exception var2x) {
                        PotsmodClient.LOGGER.error("Could not apply staged update; old JAR retained.", var2x);
                     }
                  }, "Potsmod-Updater"));
                  updateAlreadyStaged = true;
                  Minecraft.getInstance()
                     .execute(
                        () -> source.sendFeedback(Component.literal("§a[potsmod] Downloaded v" + cleanRemoteVer + "! Restart your game to apply the update."))
                     );
               } catch (Throwable var31) {
                  Minecraft.getInstance().execute(() -> source.sendError(Component.literal("§c[potsmod] Update check failed: " + var31.getMessage())));
               }
            }
         }
      );
   }

   private static boolean isNewerVersion(String remote, String current) {
      if (remote != null && current != null) {
         try {
            SemanticVersion latest = SemanticVersion.parse(remote.trim().replaceFirst("^[vV]", ""));
            SemanticVersion installed = SemanticVersion.parse(current.trim().replaceFirst("^[vV]", ""));
            return latest.compareTo(installed) > 0;
         } catch (VersionParsingException var4) {
            return false;
         }
      } else {
         return false;
      }
   }

   private static record AppearanceWorld(ClientLevel level, UUID owner, ChibiPeers peers) {
   }

   private static final class ChatWindow {
      final ClientLevel world;
      final ClientPacketListener connection;
      final String token;
      volatile DiscordInbox inbox = new DiscordInbox();

      ChatWindow(Minecraft mc) {
         this.world = mc.level;
         this.connection = mc.getConnection();
         this.token = BackendManager.sessionToken;
      }

      boolean matches(Minecraft mc) {
         return this.world == mc.level && this.connection == mc.getConnection() && this.token != null && this.token.equals(BackendManager.getSessionToken());
      }
   }
}
