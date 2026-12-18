package org.pots.potsmod.features;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.wynntils.core.components.Managers;
import com.wynntils.core.components.Models;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.pots.potsmod.PotsmodClient;
import org.pots.potsmod.chat.CapturedMessage;
import org.pots.potsmod.chat.GuildRelayParser;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.config.PotsmodConfigData;
import org.pots.potsmod.managers.BackendManager;
import org.pots.potsmod.managers.FeatureManager;
import org.pots.potsmod.managers.RankManager;
import org.pots.potsmod.util.ItemTooltipRenderer;
import org.pots.potsmod.utils.PlayerResolver;

public class GuildWebhookFeature extends Feature {
   private static final String BACKEND_EVENT_URL = BackendManager.BACKEND_WEBHOOK_EVENT_URL;
   private static final ExecutorService ASYNC_POOL = Executors.newFixedThreadPool(2, r -> {
      Thread t = new Thread(r, "RMod-GuildWebhook-Worker");
      t.setDaemon(true);
      return t;
   });
   private static final Pattern FORMAT_CODES = Pattern.compile("(?i)[§&][0-9a-fk-orx]|&\\{[^}]+\\}|&<[^>]+>|&\\[[^\\]]+\\]");
   private static final Pattern BANK_PATTERN = Pattern.compile(
      "^([^:]{1,64}?)\\s+(deposited|withdrew)\\s+(.+?)\\s+(?:to|from)\\s+the Guild Bank\\s+\\((.+)\\)$", 2
   );
   private static final Pattern QUANTITY_PATTERN = Pattern.compile("^(?:(\\d+)x\\s+)?(.+)$");
   private static final Pattern CHARGES_PATTERN = Pattern.compile("^(.*?)(?:\\s+\\[([^\\]]+)\\])?$");
   private static final Pattern REWARD_PATTERN = Pattern.compile("^([^:]{1,64}?)\\s+rewarded\\s+(.+?)\\s+to\\s+(.+?)(?:\\s+from Guild Rewards)?$", 2);
   private static final Pattern ECONOMY_PATTERN = Pattern.compile(
      "^(?:[^:]{1,64} changed \\d+ (?:upgrades|bonuses) on .+|[^:]{1,64} changed the (?:global )?(?:ally )?tax(?: of .+)? to \\d+%|[^:]{1,64} changed (?:the global style|the style of .+) to (?:fastest|cheapest)|[^:]{1,64} changed (?:the global borders|the borders of .+) to (?:open|close)|[^:]{1,64} set the guild headquarters to .+|[^:]{1,64} set .+ (?:bonus|upgrade) to level \\d+ on .+|[^:]{1,64} removed .+ (?:bonus|upgrade) from .+|[^:]{1,64} applied the loadout(?:\\s+|:).+ on .+|Territory .+ (?:is using|is producing) more resources than it can store[!.]?|Territory .+ production has stabil(?:ised|ized)[.!]?)$",
      2
   );
   private static final Pattern ECO_UPGRADES_CHANGED = Pattern.compile("^([^:]{1,64})\\s+changed\\s+(\\d+)\\s+(?:upgrades|bonuses)\\s+on\\s+(.+)$", 2);
   private static final Pattern ECO_TAX_CHANGED = Pattern.compile(
      "^([^:]{1,64})\\s+changed\\s+the\\s+(?:(global|ally)\\s+)?tax(?:\\s+of\\s+(.+?))?\\s+to\\s+(\\d+)%$", 2
   );
   private static final Pattern ECO_STYLE_CHANGED = Pattern.compile(
      "^([^:]{1,64})\\s+changed\\s+(?:the global style|the style of (.+?))\\s+to\\s+(fastest|cheapest)$", 2
   );
   private static final Pattern ECO_BORDERS_CHANGED = Pattern.compile(
      "^([^:]{1,64})\\s+changed\\s+(?:the global borders|the borders of (.+?))\\s+to\\s+(open|close)$", 2
   );
   private static final Pattern ECO_HQ_SET = Pattern.compile("^([^:]{1,64})\\s+set\\s+the\\s+guild\\s+headquarters\\s+to\\s+(.+)$", 2);
   private static final Pattern ECO_UPGRADE_SET = Pattern.compile(
      "^([^:]{1,64})\\s+set\\s+(.+?)\\s+(?:bonus|upgrade)\\s+to\\s+level\\s+(\\d+)\\s+on\\s+(.+)$", 2
   );
   private static final Pattern ECO_UPGRADE_REMOVED = Pattern.compile("^([^:]{1,64})\\s+removed\\s+(.+?)\\s+(?:bonus|upgrade)\\s+from\\s+(.+)$", 2);
   private static final Pattern ECO_LOADOUT_APPLIED = Pattern.compile("^([^:]{1,64})\\s+applied\\s+the\\s+loadout(?:\\s+|:\\s*)(.+?)\\s+on\\s+(.+)$", 2);
   private static final Pattern ECO_CAPACITY_WARNING = Pattern.compile(
      "^Territory\\s+(.+?)\\s+(is using|is producing)\\s+more\\s+resources\\s+than\\s+it\\s+can\\s+store[!.]?$", 2
   );
   private static final Pattern ECO_STABILIZED = Pattern.compile("^Territory\\s+(.+?)\\s+production\\s+has\\s+stabil(?:ised|ized)[.!]?$", 2);
   private final Map<String, Long> recentDebounce = new ConcurrentHashMap<>();

   @Override
   public void init() {
   }

   public static void onIncomingSystemChat(Component comp, boolean overlay) {
      if (!overlay && comp != null) {
         GuildWebhookFeature feature = FeatureManager.getGuildWebhookFeature();
         if (feature != null && feature.isEnabled() && Managers.Connection.onServer() && !BackendManager.isDiscordMessage(comp)) {
            feature.handleRawPacket(comp);
         }
      }
   }

   private void handleRawPacket(Component comp) {
      String raw = comp.getString();
      if (!raw.isBlank() && !ChatEncryptionFeature.isEncryptedMessage(raw)) {
         Optional<CapturedMessage> parsed = GuildRelayParser.parse(comp);
         if (parsed.isPresent()) {
            CapturedMessage msg = parsed.get();
            if (PotsmodConfig.getData().permitsLocalRelay("guild_chat") && !ChatEncryptionFeature.isEncryptedMessage(msg.message())) {
               this.dispatchGuildChat(msg, comp);
            }
         } else {
            String normalized = normalize(raw);
            if (!normalized.isEmpty()) {
               if (!PotsmodConfig.getData().isGuildBankWebhookEnabled() || !this.checkGuildBankMessage(normalized, comp)) {
                  if (PotsmodConfig.getData().isEconomyWebhookEnabled()) {
                     this.checkEconomyMessage(normalized, comp);
                  }
               }
            }
         }
      }
   }

   private synchronized boolean shouldSendRelay(CapturedMessage msg) {
      long now = System.currentTimeMillis();
      this.recentDebounce.entrySet().removeIf(e -> now - e.getValue() > 4000L);
      String key = msg.username().toLowerCase(Locale.ROOT) + ":" + normalizeRelay(msg.message());
      Long prev = this.recentDebounce.put(key, now);
      return prev == null || now - prev >= 1500L;
   }

   private static String normalizeRelay(String s) {
      return s == null ? "" : s.strip().replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
   }

   private static void populateSecurityMetadata(JsonObject backendEvent, String realPlayer, String rawSender) {
      if (BackendManager.getSessionToken() != null) {
         backendEvent.addProperty("sessionToken", BackendManager.getSessionToken());
      }

      Minecraft mc = Minecraft.getInstance();
      boolean isOwn = false;
      if (mc.player != null) {
         String myIgn = mc.player.getGameProfile().name();
         if (realPlayer != null && myIgn.equalsIgnoreCase(realPlayer)) {
            isOwn = true;
         } else if (rawSender != null && myIgn.equalsIgnoreCase(rawSender)) {
            isOwn = true;
         } else if (rawSender != null) {
            String resolvedReal = PlayerResolver.resolveRealName(null, rawSender);
            if (myIgn.equalsIgnoreCase(resolvedReal)) {
               isOwn = true;
            }
         }

         if (isOwn && mc.player.getGameProfile().id() != null) {
            backendEvent.addProperty("playerUuid", mc.player.getGameProfile().id().toString());
         }
      }

      if (isOwn) {
         backendEvent.addProperty("isOwn", true);
      }
   }

   private void dispatchGuildChat(CapturedMessage msg, Component rawComp) {
      String session = BackendManager.getSessionToken();
      String guild = BackendManager.getGuildName();
      LocalPlayer player = Minecraft.getInstance().player;
      if (player != null
         && session != null
         && !session.isBlank()
         && BackendManager.isGuildMember()
         && guild != null
         && !guild.isBlank()
         && (!Models.Guild.isInGuild() || guild.equalsIgnoreCase(Models.Guild.getGuildName()))
         && this.shouldSendRelay(msg)) {
         String realPlayer = msg.username();
         String rawSender = msg.nickname();
         String message = msg.message();
         RankManager.RankInfo rank = RankManager.getByUsername(realPlayer);
         String rankPrefix = "";
         if (rank != null && rank.pill() != null && !rank.pill().isEmpty()) {
            String p = rank.pill().trim();
            rankPrefix = Character.toUpperCase(p.charAt(0)) + p.substring(1).toLowerCase(Locale.ROOT) + " ";
         }

         String namePart = rawSender != null && !rawSender.isEmpty() && !realPlayer.equalsIgnoreCase(rawSender) ? realPlayer + "/" + rawSender : realPlayer;
         String formattedSender = rankPrefix + namePart;
         JsonObject backendEvent = new JsonObject();
         backendEvent.addProperty("type", "guild_chat");
         backendEvent.addProperty("sessionToken", session);
         if (realPlayer.equalsIgnoreCase(player.getGameProfile().name())) {
            backendEvent.addProperty("isOwn", true);
            if (player.getGameProfile().id() != null) {
               backendEvent.addProperty("playerUuid", player.getGameProfile().id().toString());
            }
         }

         backendEvent.addProperty("realPlayerName", realPlayer);
         backendEvent.addProperty("rawPlayerName", rawSender);
         backendEvent.addProperty("message", message);
         backendEvent.addProperty("text", formattedSender + ": " + message);
         Component itemHover = PotsmodConfig.getData().isRelayItemImages() ? ItemTooltipRenderer.extractItemHover(rawComp) : null;
         if (itemHover != null) {
            byte[] png = ItemTooltipRenderer.renderTooltipPng(itemHover);
            if (png != null && png.length > 0) {
               backendEvent.addProperty("itemImageBase64", Base64.getEncoder().encodeToString(png));
            }
         }

         ASYNC_POOL.submit(() -> {
            if (PotsmodConfig.getData().permitsLocalRelay("guild_chat") && session.equals(BackendManager.getSessionToken()) && BackendManager.isGuildMember()) {
               if (!PotsmodConfig.getData().isRelayItemImages()) {
                  backendEvent.remove("itemImageBase64");
               }

               postToBackend(BACKEND_EVENT_URL, backendEvent.toString(), session);
            }
         });
      }
   }

   public static String normalize(String s) {
      if (s != null && !s.isBlank()) {
         s = FORMAT_CODES.matcher(s).replaceAll("");
         s = s.replace("§", "").replace("�", "");
         s = s.replace("\u200c", "").replace("\u200b", "");
         StringBuilder sb = new StringBuilder(s.length());
         int i = 0;

         while (i < s.length()) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            int type = Character.getType(cp);
            if (type != 18 && type != 19 && (cp < 57344 || cp > 63743) && cp < 786432) {
               sb.appendCodePoint(cp);
            }
         }

         s = sb.toString().replaceAll("\\s+", " ");
         return s.trim();
      } else {
         return "";
      }
   }

   private boolean isDebounced(String key) {
      long now = System.currentTimeMillis();
      this.recentDebounce.entrySet().removeIf(e -> now - e.getValue() > 3000L);
      Long prev = this.recentDebounce.put(key, now);
      return prev != null && now - prev < 400L;
   }

   private boolean checkGuildBankMessage(String text, Component comp) {
      PotsmodConfigData config = PotsmodConfig.getData();
      String webhookUrl = config.getGuildBankWebhookUrl();
      if (text.contains("Guild Bank") && (text.contains("deposited") || text.contains("withdrew"))) {
         Matcher matcher = BANK_PATTERN.matcher(text);
         if (matcher.matches()) {
            String rawPlayer = matcher.group(1).trim();
            String action = matcher.group(2).trim().toLowerCase(Locale.ROOT);
            String rawItemPart = matcher.group(3).trim();
            String accessTier = matcher.group(4).trim();
            int quantity = 1;
            String itemName = rawItemPart;
            Matcher qm = QUANTITY_PATTERN.matcher(rawItemPart);
            if (qm.matches()) {
               if (qm.group(1) != null) {
                  try {
                     quantity = Integer.parseInt(qm.group(1));
                  } catch (NumberFormatException var27) {
                  }
               }

               itemName = qm.group(2).trim();
            }

            String charges = null;
            Matcher cm = CHARGES_PATTERN.matcher(itemName);
            if (cm.matches()) {
               itemName = cm.group(1).trim();
               charges = cm.group(2);
            }

            String debounceKey = "bank:" + action + ":" + rawPlayer + ":" + quantity + ":" + itemName + ":" + accessTier;
            if (this.isDebounced(debounceKey)) {
               return true;
            }

            boolean isDeposit = "deposited".equalsIgnoreCase(action);
            String realPlayer = PlayerResolver.resolveRealName(comp, rawPlayer);
            String title = isDeposit ? "\ud83d\udce5 Guild Bank Deposit" : "\ud83d\udce4 Guild Bank Withdrawal";
            int color = isDeposit ? 3066993 : 15158332;
            JsonObject directPayload = new JsonObject();
            directPayload.addProperty("username", realPlayer);
            directPayload.addProperty("avatar_url", "https://visage.surgeplay.com/face/128/" + realPlayer);
            JsonArray embeds = new JsonArray();
            JsonObject embed = new JsonObject();
            embed.addProperty("title", title);
            embed.addProperty(
               "description",
               "**"
                  + realPlayer
                  + "** "
                  + action
                  + " **"
                  + quantity
                  + "x "
                  + itemName
                  + "** "
                  + (charges != null ? "`[" + charges + "]` " : "")
                  + (isDeposit ? "to" : "from")
                  + " the Guild Bank `("
                  + accessTier
                  + ")`"
            );
            embed.addProperty("color", color);
            embed.addProperty("timestamp", Instant.now().toString());
            JsonObject author = new JsonObject();
            author.addProperty("name", realPlayer);
            author.addProperty("icon_url", "https://visage.surgeplay.com/bust/128/" + realPlayer);
            embed.add("author", author);
            JsonArray fields = new JsonArray();
            fields.add(createField("Player", realPlayer, true));
            fields.add(createField("Action", isDeposit ? "Deposit" : "Withdrawal", true));
            fields.add(createField("Item", quantity + "x " + itemName + (charges != null ? " [" + charges + "]" : ""), true));
            fields.add(createField("Access Tier", accessTier, true));
            embed.add("fields", fields);
            JsonObject footer = new JsonObject();
            footer.addProperty("text", "Wynncraft Guild Logger");
            footer.addProperty("icon_url", "https://visage.surgeplay.com/face/64/Steve");
            embed.add("footer", footer);
            embeds.add(embed);
            directPayload.add("embeds", embeds);
            JsonObject backendEvent = new JsonObject();
            backendEvent.addProperty("type", isDeposit ? "bank_deposit" : "bank_withdraw");
            populateSecurityMetadata(backendEvent, realPlayer, rawPlayer);
            backendEvent.addProperty("realPlayerName", realPlayer);
            backendEvent.addProperty("rawPlayerName", rawPlayer);
            backendEvent.addProperty("action", action);
            backendEvent.addProperty("quantity", quantity);
            backendEvent.addProperty("item", itemName);
            if (charges != null) {
               backendEvent.addProperty("charges", charges);
            }

            backendEvent.addProperty("accessTier", accessTier);
            backendEvent.addProperty("text", text);
            backendEvent.add("fields", fields);
            this.dispatchWebhook(backendEvent, webhookUrl, directPayload);
            return true;
         }
      }

      Matcher rm = REWARD_PATTERN.matcher(text);
      if (rm.matches()) {
         String actor = rm.group(1).trim();
         String reward = rm.group(2).trim();
         String recipient = rm.group(3).trim();
         String debounceKeyx = "reward:" + actor + ":" + reward + ":" + recipient;
         if (this.isDebounced(debounceKeyx)) {
            return true;
         } else {
            String realPlayer = PlayerResolver.resolveRealName(comp, actor);
            JsonObject directPayload = new JsonObject();
            directPayload.addProperty("username", realPlayer);
            directPayload.addProperty("avatar_url", "https://visage.surgeplay.com/face/128/" + realPlayer);
            JsonArray embeds = new JsonArray();
            JsonObject embed = new JsonObject();
            embed.addProperty("title", "\ud83c\udf81 Guild Reward Claimed");
            embed.addProperty("description", "**" + realPlayer + "** rewarded **" + reward + "** to **" + recipient + "** from Guild Rewards");
            embed.addProperty("color", 10181046);
            embed.addProperty("timestamp", Instant.now().toString());
            JsonObject author = new JsonObject();
            author.addProperty("name", realPlayer);
            author.addProperty("icon_url", "https://visage.surgeplay.com/bust/128/" + realPlayer);
            embed.add("author", author);
            JsonArray fields = new JsonArray();
            fields.add(createField("Dispenser", realPlayer, true));
            fields.add(createField("Recipient", recipient, true));
            fields.add(createField("Reward", reward, true));
            embed.add("fields", fields);
            JsonObject footer = new JsonObject();
            footer.addProperty("text", "Wynncraft Guild Logger");
            footer.addProperty("icon_url", "https://visage.surgeplay.com/face/64/Steve");
            embed.add("footer", footer);
            embeds.add(embed);
            directPayload.add("embeds", embeds);
            JsonObject backendEvent = new JsonObject();
            backendEvent.addProperty("type", "bank_reward");
            populateSecurityMetadata(backendEvent, realPlayer, actor);
            backendEvent.addProperty("realPlayerName", realPlayer);
            backendEvent.addProperty("rawPlayerName", actor);
            backendEvent.addProperty("action", "rewarded");
            backendEvent.addProperty("reward", reward);
            backendEvent.addProperty("recipient", recipient);
            backendEvent.addProperty("text", text);
            backendEvent.add("fields", fields);
            this.dispatchWebhook(backendEvent, webhookUrl, directPayload);
            return true;
         }
      } else {
         return false;
      }
   }

   private boolean checkEconomyMessage(String text, Component comp) {
      PotsmodConfigData config = PotsmodConfig.getData();
      String webhookUrl = config.getEconomyWebhookUrl();
      if (!ECONOMY_PATTERN.matcher(text).matches()) {
         return false;
      } else {
         String debounceKey = "eco:" + text;
         if (this.isDebounced(debounceKey)) {
            return true;
         } else {
            String title = "⚙️ Territory Economy Modification";
            int color = 3447003;
            String actor = "Guild Member";
            String territory = null;
            String subType = "eco_general";
            String extraItem = null;
            String extraVal = null;
            String extraScope = null;
            JsonArray fields = new JsonArray();
            Matcher m;
            if ((m = ECO_UPGRADES_CHANGED.matcher(text)).matches()) {
               actor = m.group(1).trim();
               String count = m.group(2).trim();
               territory = m.group(3).trim();
               title = "\ud83d\udee0️ Territory Upgrades Changed";
               color = 3447003;
               subType = "eco_upgrades";
               extraVal = count;
               fields.add(createField("Actor", actor, true));
               fields.add(createField("Territory", territory, true));
               fields.add(createField("Changes", count + " upgrades/bonuses", true));
            } else if ((m = ECO_TAX_CHANGED.matcher(text)).matches()) {
               actor = m.group(1).trim();
               String scope = m.group(2) != null ? m.group(2).trim() : "Guild";
               String terr = m.group(3) != null ? m.group(3).trim() : "Global";
               String tax = m.group(4).trim();
               title = "\ud83d\udcb0 Territory Tax Adjusted";
               color = 15844367;
               subType = "eco_tax";
               extraScope = scope;
               extraVal = tax;
               territory = terr;
               fields.add(createField("Actor", actor, true));
               fields.add(createField("Scope / Territory", scope + " • " + terr, true));
               fields.add(createField("New Tax", tax + "%", true));
            } else if ((m = ECO_STYLE_CHANGED.matcher(text)).matches()) {
               actor = m.group(1).trim();
               String terr = m.group(2) != null ? m.group(2).trim() : "Global";
               String style = m.group(3).trim();
               title = "⚡ Production Style Updated";
               color = 10181046;
               subType = "eco_style";
               extraVal = style;
               territory = terr;
               fields.add(createField("Actor", actor, true));
               fields.add(createField("Territory", terr, true));
               fields.add(createField("Style", style.toUpperCase(Locale.ROOT), true));
            } else if ((m = ECO_BORDERS_CHANGED.matcher(text)).matches()) {
               actor = m.group(1).trim();
               String terr = m.group(2) != null ? m.group(2).trim() : "Global";
               String borderState = m.group(3).trim();
               title = "\ud83d\udee1️ Territory Borders Adjusted";
               color = 1752220;
               subType = "eco_borders";
               extraVal = borderState;
               territory = terr;
               fields.add(createField("Actor", actor, true));
               fields.add(createField("Territory", terr, true));
               fields.add(createField("Borders", borderState.toUpperCase(Locale.ROOT), true));
            } else if ((m = ECO_HQ_SET.matcher(text)).matches()) {
               actor = m.group(1).trim();
               territory = m.group(2).trim();
               title = "\ud83d\udc51 Guild Headquarters Relocated";
               color = 15105570;
               subType = "eco_hq";
               fields.add(createField("Actor", actor, true));
               fields.add(createField("New Headquarters", territory, true));
            } else if ((m = ECO_UPGRADE_SET.matcher(text)).matches()) {
               actor = m.group(1).trim();
               String upgrade = m.group(2).trim();
               String level = m.group(3).trim();
               territory = m.group(4).trim();
               title = "\ud83d\udd27 Upgrade Level Changed";
               color = 2719929;
               subType = "eco_upgrade_set";
               extraItem = upgrade;
               extraVal = level;
               fields.add(createField("Actor", actor, true));
               fields.add(createField("Territory", territory, true));
               fields.add(createField("Upgrade", upgrade + " (Level " + level + ")", true));
            } else if ((m = ECO_UPGRADE_REMOVED.matcher(text)).matches()) {
               actor = m.group(1).trim();
               String upgrade = m.group(2).trim();
               territory = m.group(3).trim();
               title = "\ud83d\uddd1️ Upgrade Removed";
               color = 15158332;
               subType = "eco_upgrade_removed";
               extraItem = upgrade;
               fields.add(createField("Actor", actor, true));
               fields.add(createField("Territory", territory, true));
               fields.add(createField("Removed Upgrade", upgrade, true));
            } else if ((m = ECO_LOADOUT_APPLIED.matcher(text)).matches()) {
               actor = m.group(1).trim();
               String loadout = m.group(2).trim();
               territory = m.group(3).trim();
               title = "\ud83d\udccb Eco Loadout Applied";
               color = 9323693;
               subType = "eco_loadout";
               extraItem = loadout;
               fields.add(createField("Actor", actor, true));
               fields.add(createField("Territory", territory, true));
               fields.add(createField("Loadout", loadout, true));
            } else if ((m = ECO_CAPACITY_WARNING.matcher(text)).matches()) {
               territory = m.group(1).trim();
               String action = m.group(2).trim();
               title = "⚠️ Territory Storage Overflow Warning";
               color = 15105570;
               subType = "eco_capacity";
               extraVal = action;
               fields.add(createField("Territory", territory, true));
               fields.add(createField("Condition", action + " more resources than storage capacity!", false));
            } else if ((m = ECO_STABILIZED.matcher(text)).matches()) {
               territory = m.group(1).trim();
               title = "✅ Territory Production Stabilized";
               color = 3066993;
               subType = "eco_stabilized";
               fields.add(createField("Territory", territory, true));
               fields.add(createField("Status", "Production has stabilized.", true));
            } else {
               fields.add(createField("Event", text, false));
            }

            String realPlayer = PlayerResolver.resolveRealName(comp, actor);
            JsonObject directPayload = new JsonObject();
            directPayload.addProperty("username", realPlayer);
            directPayload.addProperty("avatar_url", "https://visage.surgeplay.com/face/128/" + realPlayer);
            JsonArray embeds = new JsonArray();
            JsonObject embed = new JsonObject();
            embed.addProperty("title", title);
            embed.addProperty("description", text);
            embed.addProperty("color", color);
            embed.addProperty("timestamp", Instant.now().toString());
            JsonObject authorObj = new JsonObject();
            authorObj.addProperty("name", realPlayer);
            authorObj.addProperty("icon_url", "https://visage.surgeplay.com/bust/128/" + realPlayer);
            embed.add("author", authorObj);
            embed.add("fields", fields);
            JsonObject footer = new JsonObject();
            footer.addProperty("text", "Wynncraft Guild Logger");
            footer.addProperty("icon_url", "https://visage.surgeplay.com/face/64/Steve");
            embed.add("footer", footer);
            embeds.add(embed);
            directPayload.add("embeds", embeds);
            JsonObject backendEvent = new JsonObject();
            backendEvent.addProperty("type", "eco");
            backendEvent.addProperty("subType", subType);
            populateSecurityMetadata(backendEvent, realPlayer, actor);
            if (extraItem != null) {
               backendEvent.addProperty("item", extraItem);
            }

            if (extraVal != null) {
               backendEvent.addProperty("quantity", extraVal);
            }

            if (extraVal != null) {
               backendEvent.addProperty("extraVal", extraVal);
            }

            if (extraScope != null) {
               backendEvent.addProperty("scope", extraScope);
            }

            backendEvent.addProperty("realPlayerName", realPlayer);
            backendEvent.addProperty("rawPlayerName", actor);
            if (territory != null) {
               backendEvent.addProperty("territory", territory);
            }

            backendEvent.addProperty("text", text);
            backendEvent.addProperty("eventTitle", title);
            backendEvent.addProperty("eventColor", String.format("#%06X", 16777215 & color));
            backendEvent.add("fields", fields);
            this.dispatchWebhook(backendEvent, webhookUrl, directPayload);
            return true;
         }
      }
   }

   private static JsonObject createField(String name, String value, boolean inline) {
      JsonObject f = new JsonObject();
      f.addProperty("name", name);
      f.addProperty("value", value);
      f.addProperty("inline", inline);
      return f;
   }

   private void dispatchWebhook(JsonObject backendEvent, String fallbackWebhookUrl, JsonObject directPayload) {
      ASYNC_POOL.submit(
         () -> {
            PotsmodConfigData prefs = PotsmodConfig.getData();
            String type = backendEvent.get("type").getAsString();
            if (prefs.permitsLocalRelay(type)) {
               int status = postToBackend(BACKEND_EVENT_URL, backendEvent.toString(), BackendManager.getSessionToken());
               if (status != 401 && status != 403) {
                  if ((status < 200 || status >= 300)
                     && PotsmodConfig.getData().permitsLocalRelay(type)
                     && fallbackWebhookUrl != null
                     && !fallbackWebhookUrl.isBlank()) {
                     try {
                        postHttp(fallbackWebhookUrl, directPayload.toString());
                     } catch (Exception var7) {
                        PotsmodClient.LOGGER.error("Fallback webhook post failed", var7);
                     }
                  }
               }
            }
         }
      );
   }

   private static int postToBackend(String endpoint, String json, String token) {
      HttpURLConnection conn = null;

      int code;
      try {
         conn = BackendManager.openBackendConnection(URI.create(endpoint).toURL());
         conn.setRequestMethod("POST");
         conn.setRequestProperty("Content-Type", "application/json");
         conn.setRequestProperty("User-Agent", "r-MinecraftClient");
         conn.setInstanceFollowRedirects(false);
         if (token != null) {
            conn.setRequestProperty("x-session-token", token);
         }

         conn.setConnectTimeout(2000);
         conn.setReadTimeout(3000);
         conn.setDoOutput(true);
         byte[] bytes = json.getBytes(StandardCharsets.UTF_8);

         try (OutputStream os = conn.getOutputStream()) {
            os.write(bytes);
         }

         code = conn.getResponseCode();
         if (code < 200 || code >= 300) {
            PotsmodClient.LOGGER.warn("Backend webhook returned status {}", code);
         }

         return code;
      } catch (Exception var15) {
         PotsmodClient.LOGGER.warn("Backend webhook dispatch failed ({})", var15.getClass().getSimpleName());
         code = -1;
      } finally {
         if (conn != null) {
            conn.disconnect();
         }
      }

      return code;
   }

   private static void postHttp(String urlStr, String json) throws Exception {
      HttpURLConnection conn = (HttpURLConnection)URI.create(urlStr).toURL().openConnection();
      conn.setRequestMethod("POST");
      conn.setRequestProperty("Content-Type", "application/json");
      conn.setRequestProperty("User-Agent", "r-MinecraftClient");
      conn.setConnectTimeout(6000);
      conn.setReadTimeout(6000);
      conn.setDoOutput(true);
      byte[] bytes = json.getBytes(StandardCharsets.UTF_8);

      try (OutputStream os = conn.getOutputStream()) {
         os.write(bytes);
      }

      int respCode = conn.getResponseCode();
      if (respCode < 200 || respCode >= 300) {
         PotsmodClient.LOGGER.warn("Discord webhook returned response code {}", respCode);
      }
   }
}
