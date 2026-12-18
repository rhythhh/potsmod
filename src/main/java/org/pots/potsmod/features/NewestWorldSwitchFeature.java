package org.pots.potsmod.features;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.wynntils.core.components.Models;
import java.util.Comparator;
import java.util.List;
import java.util.Map.Entry;
import java.util.concurrent.atomic.AtomicBoolean;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.config.choices.ServerRegionChoice;
import org.pots.potsmod.managers.RankManager;
import org.pots.potsmod.util.KeyUtil;
import org.pots.potsmod.util.WebUtils;

public class NewestWorldSwitchFeature extends Feature {
   private static final String SERVER_LIST_URL = "https://athena.wynntils.com/cache/get/serverList";
   private static final AtomicBoolean FETCHING = new AtomicBoolean(false);
   private boolean wasKeyDown = false;

   @Override
   public void init() {
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> {
         if (client.player == null) {
            this.wasKeyDown = false;
         } else if (!PotsmodConfig.getData().isNewestWorldSwitchEnabled()) {
            this.wasKeyDown = false;
         } else {
            String boundKey = PotsmodConfig.getData().getNewestWorldSwitchKey();
            if (boundKey != null && !boundKey.isEmpty()) {
               boolean isDown = KeyUtil.isDown(boundKey);
               if (isDown && !this.wasKeyDown) {
                  this.wasKeyDown = true;
                  if (client.screen == null) {
                     switchToNewestWorld(client);
                  }
               } else if (!isDown) {
                  this.wasKeyDown = false;
               }
            } else {
               this.wasKeyDown = false;
            }
         }
      });
   }

   public static void switchToNewestWorld(Minecraft client) {
      if (client.player != null && client.getConnection() != null) {
         if (FETCHING.compareAndSet(false, true)) {
            ServerRegionChoice region = PotsmodConfig.getData().getNewestWorldRegion();
            if (region == null) {
               region = ServerRegionChoice.ALL;
            }

            ServerRegionChoice targetRegion = region;
            String currentWorld = Models.WorldState.getCurrentWorldName();
            WebUtils.queryAPIAsyncH("https://athena.wynntils.com/cache/get/serverList")
               .thenApply(res -> {
                  if (res.statusCode() >= 200 && res.statusCode() < 300) {
                     return parseNewestFromJson(res.body(), targetRegion, currentWorld);
                  } else {
                     throw new RuntimeException("HTTP " + res.statusCode());
                  }
               })
               .exceptionally(ex -> findNewestServer(targetRegion, currentWorld))
               .whenComplete(
                  (newestServer, ex) -> {
                     FETCHING.set(false);
                     client.execute(
                        () -> {
                           if (client.player != null && client.getConnection() != null) {
                              if (newestServer != null && !newestServer.isEmpty()) {
                                 client.player
                                    .displayClientMessage(
                                       RankManager.buildPotsmodPrefix()
                                          .append(
                                             Component.literal("Switching to newest world: " + newestServer + " (" + targetRegion.name() + ")...")
                                                .withStyle(ChatFormatting.GREEN)
                                          ),
                                       false
                                    );
                                 client.getConnection().sendCommand("switch " + newestServer);
                              } else {
                                 client.player
                                    .displayClientMessage(
                                       RankManager.buildPotsmodPrefix()
                                          .append(Component.literal("No online servers found for region: " + targetRegion.name()).withStyle(ChatFormatting.RED)),
                                       false
                                    );
                              }
                           }
                        }
                     );
                  }
               );
         }
      }
   }

   private static String parseNewestFromJson(String body, ServerRegionChoice region, String currentWorld) {
      JsonObject root = JsonParser.parseString(body).getAsJsonObject();
      JsonObject servers = root.getAsJsonObject("servers");
      if (servers == null) {
         return null;
      } else {
         String prefix = region == ServerRegionChoice.ALL ? null : region.name();
         return servers.entrySet()
            .stream()
            .filter(e -> ((JsonElement)e.getValue()).isJsonObject())
            .filter(e -> prefix == null || ((String)e.getKey()).startsWith(prefix))
            .filter(e -> currentWorld == null || !((String)e.getKey()).equalsIgnoreCase(currentWorld))
            .max(Comparator.comparingLong(e -> {
               JsonObject obj = ((JsonElement)e.getValue()).getAsJsonObject();
               return obj.has("firstSeen") ? obj.get("firstSeen").getAsLong() : 0L;
            }))
            .map(Entry::getKey)
            .orElse(null);
      }
   }

   public static String findNewestServer(ServerRegionChoice region, String currentWorld) {
      try {
         List<String> sortedServers = Models.ServerList.getServersSortedOnUptime();
         if (sortedServers == null || sortedServers.isEmpty()) {
            return null;
         }

         String prefix = region == ServerRegionChoice.ALL ? null : region.name();

         for (String serverName : sortedServers) {
            if (serverName != null && (prefix == null || serverName.startsWith(prefix)) && (currentWorld == null || !serverName.equalsIgnoreCase(currentWorld))
               )
             {
               return serverName;
            }
         }
      } catch (Exception var6) {
      }

      return null;
   }
}
