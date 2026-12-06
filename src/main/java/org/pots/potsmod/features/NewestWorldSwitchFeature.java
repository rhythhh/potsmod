package org.pots.potsmod.features;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.wynntils.core.components.Models;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.config.choices.ServerRegionChoice;
import org.pots.potsmod.util.KeyUtil;
import org.pots.potsmod.util.WebUtils;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

public class NewestWorldSwitchFeature extends Feature {

    private static final String SERVER_LIST_URL = "https://athena.wynntils.com/cache/get/serverList";
    private static final AtomicBoolean FETCHING = new AtomicBoolean(false);
    private boolean wasKeyDown = false;

    @Override
    public void init() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) {
                wasKeyDown = false;
                return;
            }

            if (!PotsmodConfig.getData().isNewestWorldSwitchEnabled()) {
                wasKeyDown = false;
                return;
            }

            String boundKey = PotsmodConfig.getData().getNewestWorldSwitchKey();
            if (boundKey == null || boundKey.isEmpty()) {
                wasKeyDown = false;
                return;
            }

            boolean isDown = KeyUtil.isDown(boundKey);
            if (isDown && !wasKeyDown) {
                wasKeyDown = true;
                if (client.screen == null) {
                    switchToNewestWorld(client);
                }
            } else if (!isDown) {
                wasKeyDown = false;
            }
        });
    }

    public static void switchToNewestWorld(Minecraft client) {
        if (client.player == null || client.getConnection() == null) return;
        if (!FETCHING.compareAndSet(false, true)) return;

        ServerRegionChoice region = PotsmodConfig.getData().getNewestWorldRegion();
        if (region == null) region = ServerRegionChoice.ALL;
        final ServerRegionChoice targetRegion = region;
        final String currentWorld = Models.WorldState.getCurrentWorldName();

        WebUtils.queryAPIAsyncH(SERVER_LIST_URL)
                .thenApply(res -> {
                    if (res.statusCode() < 200 || res.statusCode() >= 300) {
                        throw new RuntimeException("HTTP " + res.statusCode());
                    }
                    return parseNewestFromJson(res.body(), targetRegion, currentWorld);
                })
                .exceptionally(ex -> findNewestServer(targetRegion, currentWorld))
                .whenComplete((newestServer, ex) -> {
                    FETCHING.set(false);
                    client.execute(() -> {
                        if (client.player == null || client.getConnection() == null) return;

                        if (newestServer == null || newestServer.isEmpty()) {
                            client.player.displayClientMessage(
                                    org.pots.potsmod.managers.RankManager.buildPotsmodPrefix()
                                            .append(Component.literal("No online servers found for region: " + targetRegion.name())
                                                    .withStyle(ChatFormatting.RED)),
                                    false
                            );
                            return;
                        }

                        client.player.displayClientMessage(
                                org.pots.potsmod.managers.RankManager.buildPotsmodPrefix()
                                        .append(Component.literal("Switching to newest world: " + newestServer + " (" + targetRegion.name() + ")...")
                                                .withStyle(ChatFormatting.GREEN)),
                                false
                        );

                        client.getConnection().sendCommand("switch " + newestServer);
                    });
                });
    }

    private static String parseNewestFromJson(String body, ServerRegionChoice region, String currentWorld) {
        JsonObject root = JsonParser.parseString(body).getAsJsonObject();
        JsonObject servers = root.getAsJsonObject("servers");
        if (servers == null) return null;

        String prefix = region == ServerRegionChoice.ALL ? null : region.name();
        return servers.entrySet().stream()
                .filter(e -> e.getValue().isJsonObject())
                .filter(e -> prefix == null || e.getKey().startsWith(prefix))
                .filter(e -> currentWorld == null || !e.getKey().equalsIgnoreCase(currentWorld))
                .max(Comparator.comparingLong(e -> {
                    JsonObject obj = e.getValue().getAsJsonObject();
                    return obj.has("firstSeen") ? obj.get("firstSeen").getAsLong() : 0L;
                }))
                .map(Map.Entry::getKey)
                .orElse(null);
    }

    public static String findNewestServer(ServerRegionChoice region, String currentWorld) {
        try {
            List<String> sortedServers = Models.ServerList.getServersSortedOnUptime();
            if (sortedServers == null || sortedServers.isEmpty()) {
                return null;
            }

            String prefix = region == ServerRegionChoice.ALL ? null : region.name();
            for (String serverName : sortedServers) {
                if (serverName == null) continue;
                if (prefix != null && !serverName.startsWith(prefix)) continue;
                if (currentWorld != null && serverName.equalsIgnoreCase(currentWorld)) continue;
                return serverName;
            }
        } catch (Exception ignored) {}

        return null;
    }
}
