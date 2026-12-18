package org.pots.potsmod.features.economysandbox;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.wynntils.core.components.Models;
import com.wynntils.models.items.items.gui.TerritoryItem;
import com.wynntils.models.territories.type.GuildResourceValues;
import com.wynntils.models.territories.type.TerritoryUpgrade;
import com.wynntils.services.map.pois.TerritoryPoi;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import org.pots.potsmod.PotsmodClient;
import org.pots.potsmod.mixin.wynntils.TerritoryModelAccessor;
import org.pots.potsmod.models.api.TerritoryResponse;
import org.pots.potsmod.util.TerritoryUtils;
import org.pots.potsmod.util.WynncraftAPI;

public final class LiveTerritoryDataManager {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final Map<String, LiveTerritoryDataManager.CachedTerritory> CACHE = new LinkedHashMap<>();
   private static final Map<String, TerritoryResponse> API_CACHE = new HashMap<>();

   public static void syncWithWynncraftAPI() {
      try {
         WynncraftAPI.territoryResponseAsync().thenAccept(map -> {
            if (map != null && !map.isEmpty()) {
               synchronized (LiveTerritoryDataManager.class) {
                  API_CACHE.putAll((Map<? extends String, ? extends TerritoryResponse>)map);
                  boolean changed = false;

                  for (Entry<String, TerritoryResponse> entry : map.entrySet()) {
                     String name = entry.getKey();
                     TerritoryResponse resp = entry.getValue();
                     if (resp != null && resp.treasury() != null) {
                        LiveTerritoryDataManager.CachedTerritory cached = CACHE.get(name);
                        if (cached != null) {
                           cached.treasury = resp.treasury();
                           changed = true;
                        }
                     }
                  }

                  if (changed) {
                     saveToDisk();
                  }
               }
            }
         }).exceptionally(e -> null);
      } catch (Throwable var1) {
      }
   }

   public static synchronized void updateFromWynntils(Collection<TerritoryItem> items) {
      if (items != null && !items.isEmpty()) {
         String knownHq = null;

         try {
            String guildName = Models.Guild.getGuildName();
            if (guildName != null && !guildName.isEmpty()) {
               Optional<String> hqOpt = TerritoryUtils.getHQ(guildName);
               if (hqOpt.isPresent()) {
                  knownHq = hqOpt.get();
               }
            }
         } catch (Throwable var17) {
         }

         for (TerritoryItem item : items) {
            if (item != null && item.getName() != null) {
               String name = item.getName();
               boolean isHq = item.isHeadquarters();
               if (!isHq) {
                  if (knownHq != null && knownHq.equalsIgnoreCase(name)) {
                     isHq = true;
                  } else {
                     try {
                        TerritoryPoi poi = ((TerritoryModelAccessor)(Object)Models.Territory).getTerritoryPoiMap().get(name);
                        if (poi != null && poi.getTerritoryInfo() != null && poi.getTerritoryInfo().isHeadquarters()) {
                           isHq = true;
                        }
                     } catch (Throwable var16) {
                     }
                  }
               }

               EconomySandboxData.TreasuryTier tier = null;
               TerritoryResponse apiResp = API_CACHE.get(name);
               if (apiResp != null && apiResp.treasury() != null) {
                  try {
                     tier = EconomySandboxData.TreasuryTier.valueOf(apiResp.treasury());
                  } catch (Exception var15) {
                  }
               }

               if (tier == null) {
                  try {
                     TerritoryPoi poi = ((TerritoryModelAccessor)(Object)Models.Territory).getTerritoryPoiMap().get(name);
                     if (poi != null && poi.getTerritoryInfo() != null && poi.getTerritoryInfo().getTreasury() != null) {
                        GuildResourceValues tr = poi.getTerritoryInfo().getTreasury();

                        tier = switch (tr) {
                           case VERY_HIGH -> EconomySandboxData.TreasuryTier.VERY_HIGH;
                           case HIGH -> EconomySandboxData.TreasuryTier.HIGH;
                           case MEDIUM -> EconomySandboxData.TreasuryTier.MEDIUM;
                           case LOW -> EconomySandboxData.TreasuryTier.LOW;
                           case VERY_LOW, NONE -> EconomySandboxData.TreasuryTier.VERY_LOW;
                           default -> throw new MatchException(null, null);
                        };
                     }
                  } catch (Throwable var14) {
                  }
               }

               if (tier == null) {
                  float b = item.getTreasuryBonus();
                  if (b >= 0.0F) {
                     int hops = -1;

                     try {
                        hops = TerritoryUtils.getHQDistance(name);
                     } catch (Throwable var13) {
                     }

                     double distMod = 1.0;
                     if (hops >= 0) {
                        distMod = switch (hops) {
                           case 0, 1, 2 -> 1.0;
                           case 3 -> 0.85;
                           case 4 -> 0.7;
                           case 5 -> 0.55;
                           default -> 0.4;
                        };
                     }

                     float pct = (b > 1.0F ? b : b * 100.0F) / (float)distMod;
                     if (pct >= 27.5F) {
                        tier = EconomySandboxData.TreasuryTier.VERY_HIGH;
                     } else if (pct >= 22.5F) {
                        tier = EconomySandboxData.TreasuryTier.HIGH;
                     } else if (pct >= 15.0F) {
                        tier = EconomySandboxData.TreasuryTier.MEDIUM;
                     } else if (pct >= 5.0F) {
                        tier = EconomySandboxData.TreasuryTier.LOW;
                     } else {
                        tier = EconomySandboxData.TreasuryTier.VERY_LOW;
                     }
                  }
               }

               Map<String, Integer> upgMap = new HashMap<>();
               if (item.getUpgrades() != null) {
                  for (Entry<TerritoryUpgrade, Integer> e : item.getUpgrades().entrySet()) {
                     if (e.getKey() != null && e.getValue() != null) {
                        upgMap.put(e.getKey().name(), e.getValue());
                     }
                  }
               }

               CACHE.put(name, new LiveTerritoryDataManager.CachedTerritory(name, isHq, item.getTreasuryBonus(), tier != null ? tier.name() : null, upgMap));
            }
         }

         saveToDisk();
      }
   }

   public static synchronized LiveTerritoryDataManager.CachedTerritory getCached(String name) {
      return CACHE.get(name);
   }

   public static synchronized void saveToDisk() {
      try {
         Path path = getSavePath();
         Files.createDirectories(path.getParent());

         try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            GSON.toJson(CACHE, writer);
         }
      } catch (Exception var6) {
         PotsmodClient.LOGGER.error("Failed to save live territories cache", var6);
      }
   }

   public static synchronized void loadFromDisk() {
      try {
         Path path = getSavePath();
         if (!Files.exists(path)) {
            return;
         }

         try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            Type type = (new TypeToken<Map<String, LiveTerritoryDataManager.CachedTerritory>>() {
            }).getType();
            Map<String, LiveTerritoryDataManager.CachedTerritory> map = (Map<String, LiveTerritoryDataManager.CachedTerritory>)GSON.fromJson(reader, type);
            if (map != null) {
               CACHE.clear();
               CACHE.putAll(map);
            }
         }
      } catch (Exception var6) {
         PotsmodClient.LOGGER.error("Failed to load live territories cache", var6);
      }
   }

   private static Path getSavePath() {
      Minecraft mc = Minecraft.getInstance();
      return mc.gameDirectory.toPath().resolve("config").resolve("rmod_live_territories.json");
   }

   static {
      loadFromDisk();
      syncWithWynncraftAPI();
   }

   public static class CachedTerritory {
      public String name;
      public boolean isHq;
      public float treasuryBonus;
      public String treasury;
      public Map<String, Integer> upgrades = new HashMap<>();

      public CachedTerritory() {
      }

      public CachedTerritory(String name, boolean isHq, float treasuryBonus, String treasury, Map<String, Integer> upgrades) {
         this.name = name;
         this.isHq = isHq;
         this.treasuryBonus = treasuryBonus;
         this.treasury = treasury;
         if (upgrades != null) {
            this.upgrades.putAll(upgrades);
         }
      }
   }
}
