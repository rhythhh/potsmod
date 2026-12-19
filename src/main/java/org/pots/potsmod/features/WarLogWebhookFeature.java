package org.pots.potsmod.features;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.wynntils.core.components.Models;
import com.wynntils.services.map.pois.TerritoryPoi;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.Chat;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.Game;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import org.pots.potsmod.PotsmodClient;
import org.pots.potsmod.chat.GuildChatPrivacy;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.managers.TerritoryBaseManager;
import org.pots.potsmod.mixin.wynntils.TerritoryModelAccessor;
import org.pots.potsmod.models.records.TerritoryBase;

public class WarLogWebhookFeature extends Feature {
   private static final int EMBED_COLOR = 7030534;
   private static final Pattern TERRITORY_LINE = Pattern.compile("^(.+?)\\s*\\[([A-Za-z0-9_]+)]\\s*$");
   private static final Pattern CAPTURE_LINE = Pattern.compile("(?i)(?:Captured|has captured)\\s+(.+?)\\s+from\\s+(.+?)\\s*\\[([A-Za-z0-9_]+)]");
   private static final Pattern USERNAME_TOKEN = Pattern.compile("^[A-Za-z0-9_]{3,16}$");
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5L)).build();
   private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "Potsmod-WarLogWebhook");
      t.setDaemon(true);
      return t;
   });
   private final Set<String> warTeam = new LinkedHashSet<>();
   private String lastCaptureLine = null;
   private String initHeader = null;
   private String initDamage = null;
   private String initHealth = null;
   private String endHeader = null;
   private String endDamage = null;
   private String endHealth = null;
   private String endTimeInWar = null;
   private String endDps = null;

   public static boolean isValidDiscordWebhook(String url) {
      if (url == null) {
         return false;
      } else {
         String trimmed = url.trim();
         return trimmed.startsWith("https://discord.com/api/webhooks/") || trimmed.startsWith("https://discordapp.com/api/webhooks/");
      }
   }

   @Override
   public void init() {
      ClientReceiveMessageEvents.GAME.register((Game)(message, overlay) -> {
         if (!overlay) {
            this.onMessage(message);
         }
      });
      ClientReceiveMessageEvents.CHAT.register((Chat)(message, signedMessage, gameProfile, params, timestamp) -> this.onMessage(message));
      ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
   }

   private void onTick(Minecraft mc) {
      if (this.isEnabled() && mc.level != null && mc.player != null) {
         if (PotsmodConfig.getData().isWarLogIncludeTeam()) {
            Scoreboard sb = mc.level.getScoreboard();
            Objective sidebar = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
            if (sidebar != null) {
               String title = ChatFormatting.stripFormatting(sidebar.getDisplayName().getString());
               if (title != null) {
                  boolean inWarScoreboard = false;

                  for (PlayerScoreEntry entry : sb.listPlayerScores(sidebar)) {
                     String owner = entry.owner();
                     PlayerTeam team = sb.getPlayersTeam(owner);
                     String rawLine = PlayerTeam.formatNameForTeam(team, Component.literal(owner)).getString();
                     String clean = ChatFormatting.stripFormatting(rawLine);
                     if (clean != null) {
                        clean = clean.trim();
                        if (!clean.isEmpty() && (clean.contains("Tower") || clean.contains("Time in War") || clean.contains("War:"))) {
                           inWarScoreboard = true;
                           break;
                        }
                     }
                  }

                  if (inWarScoreboard) {
                     ClientPacketListener connection = mc.getConnection();

                     for (AbstractClientPlayer player : mc.level.players()) {
                        if (!(player.distanceToSqr(mc.player) > 4096.0) && (connection == null || connection.getPlayerInfo(player.getUUID()) != null)) {
                           String name = player.getGameProfile().name();
                           if (name != null && USERNAME_TOKEN.matcher(name).matches()) {
                              this.warTeam.add(name);
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private void onMessage(Component message) {
      if (this.isEnabled() && !GuildChatPrivacy.isPrivateComponent(message)) {
         String raw = ChatFormatting.stripFormatting(message.getString());
         if (raw != null && !raw.isBlank()) {
            Matcher capMatcher = CAPTURE_LINE.matcher(raw);
            if (capMatcher.find()) {
               this.lastCaptureLine = "Captured "
                  + capMatcher.group(1).trim()
                  + " from "
                  + capMatcher.group(2).trim()
                  + " ["
                  + capMatcher.group(3).trim()
                  + "]";
            }

            if (raw.contains("Tower Stats - Initial") && raw.contains("Tower Stats - End")) {
               int endIdx = raw.indexOf("Tower Stats - End");
               this.resetBlocks();
               this.parseInitialBlock(raw.substring(0, endIdx));
               this.parseEndBlock(raw.substring(endIdx));
               this.dispatchWebhook();
            } else if (raw.contains("Tower Stats - Initial")) {
               this.resetBlocks();
               this.parseInitialBlock(raw);
            } else if (raw.contains("Tower Stats - End")) {
               this.parseEndBlock(raw);
               this.dispatchWebhook();
            }
         }
      }
   }

   private static String cleanLine(String line) {
      return line.replaceAll("[\\uE000-\\uF8FF\\uD800-\\uDFFF]+", "").replaceAll("^[^A-Za-z0-9=\\[]+", "").trim();
   }

   private void resetBlocks() {
      this.initHeader = null;
      this.initDamage = null;
      this.initHealth = null;
      this.endHeader = null;
      this.endDamage = null;
      this.endHealth = null;
      this.endTimeInWar = null;
      this.endDps = null;
   }

   private void parseInitialBlock(String text) {
      String atkSpeed = null;
      String defense = null;

      for (String line : text.split("\\r?\\n")) {
         String l = cleanLine(line);
         if (!l.isEmpty() && !l.startsWith("===") && !l.startsWith("---") && !l.contains("Tower Stats - Initial")) {
            if (this.initHeader == null && TERRITORY_LINE.matcher(l).matches()) {
               this.initHeader = formatTerritoryHeader(l);
            } else if (l.startsWith("Damage:")) {
               this.initDamage = "Damage: " + l.substring("Damage:".length()).trim().replace(" - ", "-");
            } else if (l.startsWith("Attack Speed:")) {
               atkSpeed = l.substring("Attack Speed:".length()).trim();
            } else if (l.startsWith("Health:")) {
               this.initHealth = "Health: " + l.substring("Health:".length()).trim();
            } else if (l.startsWith("Defense:")) {
               defense = l.substring("Defense:".length()).trim();
            }
         }
      }

      if (this.initDamage != null && atkSpeed != null) {
         this.initDamage = this.initDamage + " (" + atkSpeed + ")";
      }

      if (this.initHealth != null && defense != null) {
         this.initHealth = this.initHealth + " (" + defense + ")";
      }
   }

   private void parseEndBlock(String text) {
      String atkSpeed = null;
      String defense = null;

      for (String line : text.split("\\r?\\n")) {
         String l = cleanLine(line);
         if (!l.isEmpty() && !l.startsWith("===") && !l.startsWith("---") && !l.contains("Tower Stats - End")) {
            if (this.endHeader == null && TERRITORY_LINE.matcher(l).matches()) {
               this.endHeader = formatTerritoryHeader(l);
            } else if (l.startsWith("Damage:")) {
               this.endDamage = "Damage: " + l.substring("Damage:".length()).trim().replace(" - ", "-");
            } else if (l.startsWith("Attack Speed:")) {
               atkSpeed = l.substring("Attack Speed:".length()).trim();
            } else if (l.startsWith("Health:")) {
               this.endHealth = "Health: " + l.substring("Health:".length()).trim();
            } else if (l.startsWith("Defense:")) {
               defense = l.substring("Defense:".length()).trim();
            } else if (l.startsWith("Time in War:")) {
               this.endTimeInWar = l;
            } else if (l.startsWith("DPS:")) {
               this.endDps = l;
            }
         }
      }

      if (this.endDamage != null && atkSpeed != null) {
         this.endDamage = this.endDamage + " (" + atkSpeed + ")";
      }

      if (this.endHealth != null && defense != null) {
         this.endHealth = this.endHealth + " (" + defense + ")";
      }
   }

   private static String formatTerritoryHeader(String line) {
      Matcher m = TERRITORY_LINE.matcher(line);
      return m.matches() ? "**" + m.group(1).trim() + "** [" + m.group(2).trim() + "]" : "**" + line + "**";
   }

   private void dispatchWebhook() {
      String webhookUrl = PotsmodConfig.getData().getWarLogWebhookUrl();
      if (isValidDiscordWebhook(webhookUrl)) {
         boolean captured = this.lastCaptureLine != null && !this.lastCaptureLine.isBlank();
         String fallbackHeader = this.endHeader != null ? this.endHeader : (this.initHeader != null ? this.initHeader : "Territory");
         String title = fallbackHeader.replace("**", "");
         String territoryName = extractTerritoryName(title);
         boolean isHq = false;
         int conns = -1;
         if (!territoryName.isEmpty()) {
            try {
               TerritoryPoi poi = ((TerritoryModelAccessor)(Object)Models.Territory).getTerritoryPoiMap().get(territoryName);
               if (poi != null && poi.getTerritoryInfo() != null) {
                  isHq = poi.getTerritoryInfo().isHeadquarters();
               }
            } catch (Exception var10) {
            }

            TerritoryBase base = TerritoryBaseManager.getTerritory(territoryName);
            if (base != null && base.connections() != null) {
               conns = base.connections().size();
            }
         }

         String contentText;
         if (captured) {
            contentText = isHq ? this.lastCaptureLine.replaceFirst("(?i)^Captured\\s+", "Sniped ") : this.lastCaptureLine;
         } else {
            contentText = (isHq ? "Sniped " : "War completed: ") + title;
         }

         String jsonBody = buildWarPayload(
            title,
            contentText,
            7030534,
            this.initDamage,
            this.initHealth,
            this.endDamage,
            this.endHealth,
            this.endTimeInWar,
            this.endDps,
            isHq,
            conns,
            PotsmodConfig.getData().isWarLogIncludeTeam() ? this.warTeam : Set.of()
         );
         this.warTeam.clear();
         this.lastCaptureLine = null;
         EXECUTOR.submit(
            () -> {
               try {
                  HttpRequest req = HttpRequest.newBuilder()
                     .uri(URI.create(webhookUrl.trim()))
                     .timeout(Duration.ofSeconds(10L))
                     .header("Content-Type", "application/json")
                     .header("User-Agent", "Potsmod-Client")
                     .POST(BodyPublishers.ofString(jsonBody))
                     .build();
                  HttpResponse<String> resp = HTTP.send(req, BodyHandlers.ofString());
                  if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                     PotsmodClient.LOGGER.warn("WarLogWebhook returned HTTP {}", resp.statusCode());
                  }
               } catch (Exception var4x) {
                  PotsmodClient.LOGGER.warn("WarLogWebhook dispatch failed: {}", var4x.getMessage());
               }
            }
         );
      }
   }

   public void sendTestWebhook(FabricClientCommandSource source) {
      String webhookUrl = PotsmodConfig.getData().getWarLogWebhookUrl();
      if (!isValidDiscordWebhook(webhookUrl)) {
         source.sendError(Component.literal("§c[Potsmod] Invalid or empty Discord webhook URL. Set it in /pm config -> War Log Webhook."));
      } else {
         Set<String> testTeam = new LinkedHashSet<>();
         if (PotsmodConfig.getData().isWarLogIncludeTeam()) {
            testTeam.add(Minecraft.getInstance().getUser().getName());
         }

         String jsonBody = buildWarPayload(
            "Detlas [TEST]",
            "Test war log from Potsmod",
            7030534,
            "Damage: 1,000 - 1,500",
            "Health: 300,000",
            "Damage: 1,000 - 1,500 (0.5x)",
            "Health: 300,000 (10.0%)",
            "Time in War: 0m 42s",
            "Team DPS: 7,142",
            false,
            -1,
            testTeam
         );
         source.sendFeedback(Component.literal("§e[Potsmod] Sending test war log webhook..."));
         EXECUTOR.submit(
            () -> {
               try {
                  HttpRequest req = HttpRequest.newBuilder()
                     .uri(URI.create(webhookUrl.trim()))
                     .timeout(Duration.ofSeconds(10L))
                     .header("Content-Type", "application/json")
                     .header("User-Agent", "Potsmod-Client")
                     .POST(BodyPublishers.ofString(jsonBody))
                     .build();
                  HttpResponse<String> resp = HTTP.send(req, BodyHandlers.ofString());
                  Minecraft.getInstance().execute(() -> {
                     if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                        source.sendFeedback(Component.literal("§a[Potsmod] Test war log webhook sent! (HTTP " + resp.statusCode() + ")"));
                     } else {
                        source.sendError(Component.literal("§c[Potsmod] Webhook returned HTTP " + resp.statusCode()));
                     }
                  });
               } catch (Exception var5) {
                  PotsmodClient.LOGGER.warn("WarLogWebhook test dispatch failed: {}", var5.getMessage());
                  Minecraft.getInstance().execute(() -> source.sendError(Component.literal("§c[Potsmod] Webhook test failed: " + var5.getMessage())));
               }
            }
         );
      }
   }

   private static String buildWarPayload(
      String title,
      String contentText,
      int color,
      String initDamage,
      String initHealth,
      String endDamage,
      String endHealth,
      String endTimeInWar,
      String endDps,
      boolean isHq,
      int conns,
      Set<String> team
   ) {
      JsonArray fields = new JsonArray();
      StringBuilder initialVal = new StringBuilder();
      if (initDamage != null) {
         initialVal.append(formatStatLine(initDamage)).append("\n");
      }

      if (initHealth != null) {
         initialVal.append(formatStatLine(initHealth));
      }

      if (!initialVal.isEmpty()) {
         fields.add(makeField("Initial", initialVal.toString().trim(), true));
      }

      StringBuilder endVal = new StringBuilder();
      if (endDamage != null) {
         endVal.append(formatStatLine(endDamage)).append("\n");
      }

      if (endHealth != null) {
         endVal.append(formatStatLine(endHealth));
      }

      if (!endVal.isEmpty()) {
         fields.add(makeField("End", endVal.toString().trim(), true));
      }

      StringBuilder summaryVal = new StringBuilder();
      if (endTimeInWar != null) {
         summaryVal.append(formatStatLine(endTimeInWar)).append("\n");
      }

      if (endDps != null) {
         summaryVal.append(formatStatLine(endDps)).append("\n");
      }

      if (isHq) {
         summaryVal.append("**Headquarter:** true\n");
         if (conns >= 0) {
            summaryVal.append("**Conns:** ").append(conns);
         }
      }

      if (!summaryVal.isEmpty()) {
         fields.add(makeField("Summary", summaryVal.toString().trim(), false));
      }

      if (team != null && !team.isEmpty()) {
         fields.add(makeField("Team (" + team.size() + ")", String.join(", ", team), false));
      }

      JsonObject footer = new JsonObject();
      footer.addProperty("text", "Potsmod War Log");
      JsonObject embed = new JsonObject();
      embed.addProperty("title", title);
      embed.add("fields", fields);
      embed.addProperty("color", color);
      embed.add("footer", footer);
      embed.addProperty("timestamp", Instant.now().toString());
      JsonArray embeds = new JsonArray();
      embeds.add(embed);
      JsonObject allowedMentions = new JsonObject();
      allowedMentions.add("parse", new JsonArray());
      JsonObject payload = new JsonObject();
      payload.addProperty("content", contentText);
      payload.add("embeds", embeds);
      payload.add("attachments", new JsonArray());
      payload.add("allowed_mentions", allowedMentions);
      return payload.toString();
   }

   private static JsonObject makeField(String name, String value, boolean inline) {
      JsonObject field = new JsonObject();
      field.addProperty("name", name);
      field.addProperty("value", value);
      field.addProperty("inline", inline);
      return field;
   }

   private static String extractTerritoryName(String title) {
      if (title == null) {
         return "";
      } else {
         Matcher m = TERRITORY_LINE.matcher(title.trim());
         return m.matches() ? m.group(1).trim() : title.trim();
      }
   }

   private static String formatStatLine(String line) {
      int colon = line.indexOf(58);
      return colon > 0 && colon < line.length() - 1 ? "**" + line.substring(0, colon + 1).trim() + "** " + line.substring(colon + 1).trim() : line;
   }
}
