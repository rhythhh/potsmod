package org.pots.potsmod.features;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.wynntils.core.components.Models;
import com.wynntils.services.map.pois.TerritoryPoi;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import org.pots.potsmod.PotsmodClient;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.managers.TerritoryBaseManager;
import org.pots.potsmod.models.records.TerritoryBase;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Relays Wynntils Tower Stats (Initial + End) and war scoreboard team
 * to a user-configured Discord webhook as a JSON embed.
 */
public class WarLogWebhookFeature extends Feature {

    private static final int EMBED_COLOR = 7030534;
    private static final Pattern TERRITORY_LINE = Pattern.compile("^(.+?)\\s*\\[([A-Za-z0-9_]+)]\\s*$");
    private static final Pattern CAPTURE_LINE = Pattern.compile("(?i)(?:Captured|has captured)\\s+(.+?)\\s+from\\s+(.+?)\\s*\\[([A-Za-z0-9_]+)]");
    private static final Pattern USERNAME_TOKEN = Pattern.compile("^[A-Za-z0-9_]{3,16}$");

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Potsmod-WarLogWebhook");
        t.setDaemon(true);
        return t;
    });

    private final Set<String> warTeam = new LinkedHashSet<>();
    private String lastCaptureLine = null;

    // Initial block
    private String initHeader = null;
    private String initDamage = null;
    private String initHealth = null;

    // End block
    private String endHeader = null;
    private String endDamage = null;
    private String endHealth = null;
    private String endTimeInWar = null;
    private String endDps = null;

    public static boolean isValidDiscordWebhook(String url) {
        if (url == null) return false;
        String trimmed = url.trim();
        return trimmed.startsWith("https://discord.com/api/webhooks/")
                || trimmed.startsWith("https://discordapp.com/api/webhooks/");
    }

    @Override
    public void init() {
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) onMessage(message);
        });
        ClientReceiveMessageEvents.CHAT.register((message, signedMessage, gameProfile, params, timestamp) ->
                onMessage(message));
        ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
    }

    private void onTick(Minecraft mc) {
        if (!isEnabled() || mc.level == null || mc.player == null) return;
        if (!PotsmodConfig.getData().isWarLogIncludeTeam()) return;

        Scoreboard sb = mc.level.getScoreboard();
        Objective sidebar = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (sidebar == null) return;

        String title = ChatFormatting.stripFormatting(sidebar.getDisplayName().getString());
        if (title == null) return;

        boolean inWarScoreboard = false;

        for (PlayerScoreEntry entry : sb.listPlayerScores(sidebar)) {
            String owner = entry.owner();
            PlayerTeam team = sb.getPlayersTeam(owner);
            String rawLine = PlayerTeam.formatNameForTeam(team, Component.literal(owner)).getString();
            String clean = ChatFormatting.stripFormatting(rawLine);
            if (clean == null) continue;
            clean = clean.trim();
            if (clean.isEmpty()) continue;

            if (clean.contains("Tower") || clean.contains("Time in War") || clean.contains("War:")) {
                inWarScoreboard = true;
                break;
            }
        }

        if (inWarScoreboard) {
            var connection = mc.getConnection();
            for (var player : mc.level.players()) {
                if (player.distanceToSqr(mc.player) > 64.0 * 64.0) continue;
                if (connection != null && connection.getPlayerInfo(player.getUUID()) == null) continue;
                String name = player.getGameProfile().name();
                if (name != null && USERNAME_TOKEN.matcher(name).matches()) {
                    warTeam.add(name);
                }
            }
        }
    }

    private void onMessage(Component message) {
        if (!isEnabled() || message == null) return;
        String raw = ChatFormatting.stripFormatting(message.getString());
        if (raw == null || raw.isBlank()) return;

        Matcher capMatcher = CAPTURE_LINE.matcher(raw);
        if (capMatcher.find()) {
            lastCaptureLine = "Captured " + capMatcher.group(1).trim()
                    + " from " + capMatcher.group(2).trim()
                    + " [" + capMatcher.group(3).trim() + "]";
        }

        if (raw.contains("Tower Stats - Initial") && raw.contains("Tower Stats - End")) {
            int endIdx = raw.indexOf("Tower Stats - End");
            resetBlocks();
            parseInitialBlock(raw.substring(0, endIdx));
            parseEndBlock(raw.substring(endIdx));
            dispatchWebhook();
        } else if (raw.contains("Tower Stats - Initial")) {
            resetBlocks();
            parseInitialBlock(raw);
        } else if (raw.contains("Tower Stats - End")) {
            parseEndBlock(raw);
            dispatchWebhook();
        }
    }

    private static String cleanLine(String line) {
        // Strip Wynntils PUA prefix glyphs, emojis, and leading/trailing whitespace
        return line.replaceAll("[\\uE000-\\uF8FF\\uD800-\\uDFFF]+", "")
                .replaceAll("^[^A-Za-z0-9=\\[]+", "")
                .trim();
    }

    private void resetBlocks() {
        initHeader = null;
        initDamage = null;
        initHealth = null;
        endHeader = null;
        endDamage = null;
        endHealth = null;
        endTimeInWar = null;
        endDps = null;
    }

    private void parseInitialBlock(String text) {
        String atkSpeed = null;
        String defense = null;
        for (String line : text.split("\\r?\\n")) {
            String l = cleanLine(line);
            if (l.isEmpty() || l.startsWith("===") || l.startsWith("---") || l.contains("Tower Stats - Initial")) continue;
            if (initHeader == null && TERRITORY_LINE.matcher(l).matches()) {
                initHeader = formatTerritoryHeader(l);
            } else if (l.startsWith("Damage:")) {
                initDamage = "Damage: " + l.substring("Damage:".length()).trim().replace(" - ", "-");
            } else if (l.startsWith("Attack Speed:")) {
                atkSpeed = l.substring("Attack Speed:".length()).trim();
            } else if (l.startsWith("Health:")) {
                initHealth = "Health: " + l.substring("Health:".length()).trim();
            } else if (l.startsWith("Defense:")) {
                defense = l.substring("Defense:".length()).trim();
            }
        }
        if (initDamage != null && atkSpeed != null) {
            initDamage = initDamage + " (" + atkSpeed + ")";
        }
        if (initHealth != null && defense != null) {
            initHealth = initHealth + " (" + defense + ")";
        }
    }

    private void parseEndBlock(String text) {
        String atkSpeed = null;
        String defense = null;
        for (String line : text.split("\\r?\\n")) {
            String l = cleanLine(line);
            if (l.isEmpty() || l.startsWith("===") || l.startsWith("---") || l.contains("Tower Stats - End")) continue;
            if (endHeader == null && TERRITORY_LINE.matcher(l).matches()) {
                endHeader = formatTerritoryHeader(l);
            } else if (l.startsWith("Damage:")) {
                endDamage = "Damage: " + l.substring("Damage:".length()).trim().replace(" - ", "-");
            } else if (l.startsWith("Attack Speed:")) {
                atkSpeed = l.substring("Attack Speed:".length()).trim();
            } else if (l.startsWith("Health:")) {
                endHealth = "Health: " + l.substring("Health:".length()).trim();
            } else if (l.startsWith("Defense:")) {
                defense = l.substring("Defense:".length()).trim();
            } else if (l.startsWith("Time in War:")) {
                endTimeInWar = l;
            } else if (l.startsWith("DPS:")) {
                endDps = l;
            }
        }
        if (endDamage != null && atkSpeed != null) {
            endDamage = endDamage + " (" + atkSpeed + ")";
        }
        if (endHealth != null && defense != null) {
            endHealth = endHealth + " (" + defense + ")";
        }
    }

    private static String formatTerritoryHeader(String line) {
        Matcher m = TERRITORY_LINE.matcher(line);
        if (m.matches()) {
            return "**" + m.group(1).trim() + "** [" + m.group(2).trim() + "]";
        }
        return "**" + line + "**";
    }

    private void dispatchWebhook() {
        String webhookUrl = PotsmodConfig.getData().getWarLogWebhookUrl();
        if (!isValidDiscordWebhook(webhookUrl)) return;

        boolean captured = lastCaptureLine != null && !lastCaptureLine.isBlank();
        String fallbackHeader = endHeader != null ? endHeader : (initHeader != null ? initHeader : "Territory");
        String title = fallbackHeader.replace("**", "");
        String territoryName = extractTerritoryName(title);

        boolean isHq = false;
        int conns = -1;
        if (!territoryName.isEmpty()) {
            try {
                TerritoryPoi poi = ((org.pots.potsmod.mixin.wynntils.TerritoryModelAccessor) (Object) Models.Territory).getTerritoryPoiMap().get(territoryName);
                if (poi != null && poi.getTerritoryInfo() != null) {
                    isHq = poi.getTerritoryInfo().isHeadquarters();
                }
            } catch (Exception ignored) {
            }
            TerritoryBase base = TerritoryBaseManager.getTerritory(territoryName);
            if (base != null && base.connections() != null) {
                conns = base.connections().size();
            }
        }

        String contentText;
        if (captured) {
            contentText = isHq ? lastCaptureLine.replaceFirst("(?i)^Captured\\s+", "Sniped ") : lastCaptureLine;
        } else {
            contentText = (isHq ? "Sniped " : "War completed: ") + title;
        }

        String jsonBody = buildWarPayload(
                title,
                contentText,
                EMBED_COLOR,
                initDamage,
                initHealth,
                endDamage,
                endHealth,
                endTimeInWar,
                endDps,
                isHq,
                conns,
                PotsmodConfig.getData().isWarLogIncludeTeam() ? warTeam : Set.of()
        );

        warTeam.clear();
        lastCaptureLine = null;

        EXECUTOR.submit(() -> {
            try {
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(webhookUrl.trim()))
                        .timeout(Duration.ofSeconds(10))
                        .header("Content-Type", "application/json")
                        .header("User-Agent", "Potsmod-Client")
                        .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                        .build();
                HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                    PotsmodClient.LOGGER.warn("WarLogWebhook returned HTTP {}", resp.statusCode());
                }
            } catch (Exception e) {
                PotsmodClient.LOGGER.warn("WarLogWebhook dispatch failed: {}", e.getMessage());
            }
        });
    }

    /**
     * Sends a sample war log embed to the configured Discord webhook so the user can verify
     * their webhook URL and formatting in-game without waiting for a real war.
     */
    public void sendTestWebhook(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        String webhookUrl = PotsmodConfig.getData().getWarLogWebhookUrl();
        if (!isValidDiscordWebhook(webhookUrl)) {
            source.sendError(Component.literal("§c[Potsmod] Invalid or empty Discord webhook URL. Set it in /pm config -> War Log Webhook."));
            return;
        }

        Set<String> testTeam = new LinkedHashSet<>();
        if (PotsmodConfig.getData().isWarLogIncludeTeam()) {
            testTeam.add(Minecraft.getInstance().getUser().getName());
        }

        String jsonBody = buildWarPayload(
                "Detlas [TEST]",
                "Test war log from Potsmod",
                EMBED_COLOR,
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

        EXECUTOR.submit(() -> {
            try {
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(webhookUrl.trim()))
                        .timeout(Duration.ofSeconds(10))
                        .header("Content-Type", "application/json")
                        .header("User-Agent", "Potsmod-Client")
                        .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                        .build();
                HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
                Minecraft.getInstance().execute(() -> {
                    if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                        source.sendFeedback(Component.literal("§a[Potsmod] Test war log webhook sent! (HTTP " + resp.statusCode() + ")"));
                    } else {
                        source.sendError(Component.literal("§c[Potsmod] Webhook returned HTTP " + resp.statusCode()));
                    }
                });
            } catch (Exception e) {
                PotsmodClient.LOGGER.warn("WarLogWebhook test dispatch failed: {}", e.getMessage());
                Minecraft.getInstance().execute(() ->
                        source.sendError(Component.literal("§c[Potsmod] Webhook test failed: " + e.getMessage())));
            }
        });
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
        if (initDamage != null) initialVal.append(formatStatLine(initDamage)).append("\n");
        if (initHealth != null) initialVal.append(formatStatLine(initHealth));
        if (!initialVal.isEmpty()) {
            fields.add(makeField("Initial", initialVal.toString().trim(), true));
        }

        StringBuilder endVal = new StringBuilder();
        if (endDamage != null) endVal.append(formatStatLine(endDamage)).append("\n");
        if (endHealth != null) endVal.append(formatStatLine(endHealth));
        if (!endVal.isEmpty()) {
            fields.add(makeField("End", endVal.toString().trim(), true));
        }

        StringBuilder summaryVal = new StringBuilder();
        if (endTimeInWar != null) summaryVal.append(formatStatLine(endTimeInWar)).append("\n");
        if (endDps != null) summaryVal.append(formatStatLine(endDps)).append("\n");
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
        if (title == null) return "";
        Matcher m = TERRITORY_LINE.matcher(title.trim());
        if (m.matches()) {
            return m.group(1).trim();
        }
        return title.trim();
    }

    private static String formatStatLine(String line) {
        int colon = line.indexOf(':');
        if (colon > 0 && colon < line.length() - 1) {
            return "**" + line.substring(0, colon + 1).trim() + "** " + line.substring(colon + 1).trim();
        }
        return line;
    }
}
