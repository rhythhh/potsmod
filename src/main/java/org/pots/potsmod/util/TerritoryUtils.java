package org.pots.potsmod.util;

import com.google.gson.JsonObject;
import com.wynntils.core.components.Models;
import com.wynntils.models.territories.TerritoryInfo;
import com.wynntils.models.territories.TerritoryInfo.TerritoryDeserializer;
import com.wynntils.models.territories.type.GuildResource;
import com.wynntils.models.territories.type.GuildResourceValues;
import com.wynntils.models.territories.type.TerritoryUpgrade;
import com.wynntils.models.territories.type.TerritoryUpgrade.Level;
import com.wynntils.services.map.pois.TerritoryPoi;
import com.wynntils.utils.type.CappedValue;
import com.wynntils.utils.type.Pair;
import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import lombok.Generated;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.pots.potsmod.eventbus.REventBus;
import org.pots.potsmod.eventbus.Subscribe;
import org.pots.potsmod.features.TerritoryApiFeature;
import org.pots.potsmod.managers.FeatureManager;
import org.pots.potsmod.managers.TerritoryBaseManager;
import org.pots.potsmod.mixin.wynntils.TerritoryModelAccessor;
import org.pots.potsmod.models.defense.TowerLinks;
import org.pots.potsmod.models.events.GuildMapUpdateEvent;
import org.pots.potsmod.models.records.TerritoryBase;
import org.pots.potsmod.models.records.TerritoryCombatStats;
import org.pots.potsmod.models.records.TerritoryInfoDepth;

public final class TerritoryUtils {
   public static final GuildResource[] RESOURCES = GuildResource.values();
   private static final TerritoryUtils.HQDistanceCache HQ_DISTANCE_CACHE = new TerritoryUtils.HQDistanceCache();
   private static final TerritoryUtils.QueueTimeCache QUEUE_TIME_CACHE = new TerritoryUtils.QueueTimeCache();

   public static int resStorageCapToLevel(int maxResourceStorage) {
      return switch (maxResourceStorage) {
         case 300 -> 0;
         case 600 -> 1;
         case 1200 -> 2;
         case 2400 -> 3;
         case 4500 -> 4;
         case 10200 -> 5;
         case 24000 -> 6;
         default -> -1;
      };
   }

   public static int resStorageLevelToCost(int resStorageLevel) {
      return Math.toIntExact(TerritoryUpgrade.RESOURCE_STORAGE.getLevels()[resStorageLevel].cost());
   }

   public static int getResStorageLevel(TerritoryInfo territoryInfo) {
      int hqModifier = territoryInfo.isHeadquarters() ? 5 : 1;

      for (GuildResource resource : GuildResource.values()) {
         if (resource.isMaterialResource()) {
            CappedValue storage = territoryInfo.getStorage(resource);
            if (storage != null) {
               return resStorageCapToLevel(storage.max() / hqModifier);
            }
         }
      }

      return 0;
   }

   public static int emeraldStorageLevelToCost(int emeraldStorageLevel) {
      return Math.toIntExact(TerritoryUpgrade.EMERALD_STORAGE.getLevels()[emeraldStorageLevel].cost());
   }

   public static int getEmeraldStorageLevel(TerritoryInfo territoryInfo) {
      int base = territoryInfo.isHeadquarters() ? 5000 : 3000;
      CappedValue storage = territoryInfo.getStorage(GuildResource.EMERALD);
      if (storage == null) {
         return 0;
      } else {
         int bonus = storage.max() * 100 / base - 100;
         Level[] levels = TerritoryUpgrade.EMERALD_STORAGE.getLevels();

         for (int i = 0; i < levels.length; i++) {
            if (levels[i].bonus() == (double)bonus) {
               return i;
            }
         }

         return -1;
      }
   }

   public static int getMapTick() {
      return FeatureManager.getResTickFeature() == null ? -1 : FeatureManager.getResTickFeature().getCurrentMapTick();
   }

   public static int getHQDistance(String territoryName) {
      return HQ_DISTANCE_CACHE.get(territoryName);
   }

   public static String getQueueEstimateLabel(String territoryName) {
      return QUEUE_TIME_CACHE.get(territoryName);
   }

   public static Optional<String> getHQ(String guild) {
      if (guild != null && !guild.isEmpty()) {
         try {
            Collection<TerritoryPoi> territories = Models.Territory.getTerritoryPois();
            if (territories == null) {
               return Optional.empty();
            }

            for (TerritoryPoi terr : territories) {
               if (terr != null) {
                  TerritoryInfo info = terr.getTerritoryInfo();
                  if (info != null && guild.equals(info.getGuildInfo().name()) && info.isHeadquarters()) {
                     return Optional.ofNullable(terr.getName());
                  }
               }
            }
         } catch (Throwable var5) {
         }

         return Optional.empty();
      } else {
         return Optional.empty();
      }
   }

   public static int getTerrCount(String guild) {
      if (guild != null && !guild.isEmpty()) {
         int cnt = 0;

         try {
            Collection<TerritoryPoi> territories = Models.Territory.getTerritoryPois();
            if (territories == null) {
               return 0;
            }

            for (TerritoryPoi terr : territories) {
               if (terr != null) {
                  TerritoryInfo info = terr.getTerritoryInfo();
                  if (info != null && guild.equals(info.getGuildInfo().name())) {
                     cnt++;
                  }
               }
            }
         } catch (Throwable var6) {
         }

         return cnt;
      } else {
         return 0;
      }
   }

   private static TerritoryInfo getLiveTerritoryInfo(String territoryName) {
      return territoryInfo(territoryName);
   }

   public static double getTreasuryBonus(String territoryName) {
      return getTreasuryBonus(territoryName, getLiveTerritoryInfo(territoryName));
   }

   public static double getTreasuryBonus(String territoryName, TerritoryInfo territory) {
      return treasuryBonus(territoryName, territory, false);
   }

   static double estimateTreasuryBonus(String territoryName, TerritoryInfo territory) {
      return treasuryBonus(territoryName, territory, territory.getLocation() != null);
   }

   private static double treasuryBonus(String territoryName, TerritoryInfo territory, boolean nativeApi) {
      try {
         if (territory == null) {
            territory = getLiveTerritoryInfo(territoryName);
         }

         if (territory == null) {
            return 0.0;
         } else {
            GuildResourceValues level = territory.getTreasury();
            if (level != null && level.getLevel() > 1) {
               double tresValue = switch (level) {
                  case NONE, VERY_LOW -> 0.0;
                  case LOW -> 0.1;
                  case MEDIUM -> 0.2;
                  case HIGH -> 0.25;
                  case VERY_HIGH -> 0.3;
                  default -> throw new MatchException(null, null);
               };
               int distance = nativeApi ? estimateHqDistance(territory) : getHQDistance(territoryName);

               double distanceModifier = switch (distance) {
                  case 0, 1, 2 -> 1.0;
                  case 3 -> 0.85;
                  case 4 -> 0.7;
                  case 5 -> 0.55;
                  default -> 0.4;
               };
               return tresValue * distanceModifier;
            } else {
               return 0.0;
            }
         }
      } catch (Throwable var9) {
         return 0.0;
      }
   }

   public static double getProductionModifier(String territoryName, GuildResource resource) {
      return getProductionModifier(territoryName, resource, getLiveTerritoryInfo(territoryName));
   }

   public static double getProductionModifier(String territoryName, GuildResource resource, TerritoryInfo info) {
      try {
         TerritoryBase base = TerritoryBaseManager.getTerritory(territoryName);
         if (base == null) {
            return 0.0;
         } else {
            int baseProd = base.getProduction(resource);
            if (baseProd == 0) {
               return 0.0;
            } else {
               if (info == null) {
                  info = getLiveTerritoryInfo(territoryName);
               }

               if (info == null) {
                  return 0.0;
               } else {
                  int currProd = info.getGeneration(resource);
                  return (double)currProd / (double)baseProd;
               }
            }
         }
      } catch (Throwable var6) {
         return 0.0;
      }
   }

   public static TerritoryInfo territoryInfo(String territoryName) {
      if (territoryName != null && !territoryName.isBlank()) {
         TerritoryInfo api = Models.Territory.getApiTerritoryInfo(territoryName);
         TerritoryPoi poi = ((TerritoryModelAccessor)(Object)Models.Territory).getTerritoryPoiMap().get(territoryName);
         TerritoryInfo advance = poi == null ? null : poi.getTerritoryInfo();
         boolean compatible = advance != null
            && (
               api == null
                  || Objects.equals(api.getGuild(), advance.getGuild())
                     && (api.getAcquired() == null || advance.getAcquired() == null || Objects.equals(api.getAcquired(), advance.getAcquired()))
            );
         TerritoryInfo selected = !compatible || !advance.hasDetails() && api != null ? api : advance;
         TerritoryApiFeature feed = FeatureManager.getTerritoryApiFeature();
         if (selected == null) {
            return feed == null ? null : feed.freshRow(territoryName);
         } else {
            return feed == null ? selected : feed.fillMissing(territoryName, selected);
         }
      } else {
         return null;
      }
   }

   public static TerritoryInfo bounds(String name, TerritoryInfo visible) {
      if (visible != null && visible.getLocation() != null) {
         return visible;
      } else {
         TerritoryInfo api = Models.Territory.getApiTerritoryInfo(name);
         if (api != null && api.getLocation() != null) {
            return api;
         } else {
            TerritoryApiFeature feed = FeatureManager.getTerritoryApiFeature();
            api = feed == null ? null : feed.freshRow(name);
            return api != null && api.getLocation() != null ? api : null;
         }
      }
   }

   private static List<String> routes(String name, TerritoryInfo info) {
      if (info != null && info.getTradingRoutes() != null && !info.getTradingRoutes().isEmpty()) {
         return info.getTradingRoutes();
      } else {
         TerritoryInfo api = Models.Territory.getApiTerritoryInfo(name);
         if (api != null && api != info && api.getTradingRoutes() != null && !api.getTradingRoutes().isEmpty()) {
            return api.getTradingRoutes();
         } else {
            TerritoryBase base = TerritoryBaseManager.getTerritory(name);
            return base != null && base.connections() != null ? base.connections() : List.of();
         }
      }
   }

   public static TerritoryCombatStats estimateStats(Map<TerritoryUpgrade, Integer> upgrades, TerritoryInfo info) {
      return estimateStats(upgrades, towerLinks(info));
   }

   public static TerritoryCombatStats estimateStats(Map<TerritoryUpgrade, Integer> upgrades, TowerLinks links) {
      double multiplier = links.multiplier();
      double damageMultiplier = upgradeMultiplier(upgrades, TerritoryUpgrade.DAMAGE);
      double minDamage = 1000.0 * damageMultiplier * multiplier;
      double maxDamage = 1500.0 * damageMultiplier * multiplier;
      double attackSpeed = attackRate(upgrades);
      double health = 300000.0 * upgradeMultiplier(upgrades, TerritoryUpgrade.HEALTH) * multiplier;
      double defence = 0.1 * upgradeMultiplier(upgrades, TerritoryUpgrade.DEFENCE);
      double ehp = defence >= 1.0 ? Double.POSITIVE_INFINITY : health / (1.0 - defence);
      return new TerritoryCombatStats(minDamage, maxDamage, attackSpeed, health, defence, ehp);
   }

   private static double attackRate(Map<TerritoryUpgrade, Integer> upgrades) {
      Level[] levels = TerritoryUpgrade.ATTACK.getLevels();
      int level = upgrades == null ? 0 : upgrades.getOrDefault(TerritoryUpgrade.ATTACK, 0);
      int clamped = Math.clamp((long)level, 0, levels.length - 1);
      // Sequoia Map's tower calculator has two rates that differ from the nominal menu percentages.
      // https://github.com/OneNoted/sequoia-map/blob/9b221b6071c0ecdc4c5548159c4af935913bb613/shared/src/tower.rs#L19-L21
      return switch (clamped) {
         case 4 -> 1.61;
         case 10 -> 4.35;
         default -> 0.5 * (1.0 + levels[clamped].bonus() / 100.0);
      };
   }

   private static double upgradeMultiplier(Map<TerritoryUpgrade, Integer> upgrades, TerritoryUpgrade upgrade) {
      int level = upgrades == null ? 0 : upgrades.getOrDefault(upgrade, 0);
      Level[] levels = upgrade.getLevels();
      int clampedLevel = Math.clamp((long)level, 0, levels.length - 1);
      return 1.0 + levels[clampedLevel].bonus() / 100.0;
   }

   private static TerritoryInfo estimateNeighbor(TerritoryInfo root, String name) {
      if (root.getLocation() != null) {
         TerritoryInfo api = Models.Territory.getApiTerritoryInfo(name);
         return api != null ? api : territoryInfo(name);
      } else {
         TerritoryInfo advancement = territoryInfo(name);
         return advancement != null ? advancement : Models.Territory.getApiTerritoryInfo(name);
      }
   }

   private static int estimateHqDistance(TerritoryInfo root) {
      HashSet<String> seen = new HashSet<>();
      seen.add(root.getName());
      ArrayDeque<TerritoryInfoDepth> queue = new ArrayDeque<>();
      queue.addLast(new TerritoryInfoDepth(root, 0));

      while (!queue.isEmpty()) {
         TerritoryInfoDepth entry = queue.removeFirst();
         TerritoryInfo node = entry.info();
         if (node.isHeadquarters() && Objects.equals(root.getGuild(), node.getGuild())) {
            return entry.depth();
         }

         if (entry.depth() < 5 && node.getTradingRoutes() != null) {
            for (String name : node.getTradingRoutes()) {
               if (name != null && seen.add(name)) {
                  TerritoryInfo neighbor = estimateNeighbor(root, name);
                  if (neighbor != null) {
                     queue.addLast(new TerritoryInfoDepth(neighbor, entry.depth() + 1));
                  }
               }
            }
         }
      }

      return Integer.MAX_VALUE;
   }

   public static TowerLinks towerLinks(TerritoryInfo root) {
      if (root != null && root.getGuildInfo() != null) {
         String owner = root.getGuild();
         String start = root.getName();
         Map<String, TerritoryInfo> nodes = new HashMap<>();
         Function<String, TerritoryInfo> read = name -> {
            if (Objects.equals(start, name)) {
               return root;
            } else {
               if (!nodes.containsKey(name)) {
                  nodes.put(name, estimateNeighbor(root, name));
               }

               return nodes.get(name);
            }
         };
         boolean[] complete = new boolean[]{true};
         TowerLinks links = TowerLinks.count(
            start,
            root.isHeadquarters(),
            name -> {
               TerritoryInfo node = read.apply(name);
               List<String> graph = routes(name, node);
               if (graph.isEmpty()
                  && (node == null || node.getTradingRoutes() == null || node.getTradingRoutes().isEmpty())
                  && TerritoryBaseManager.getTerritory(name) == null) {
                  complete[0] = false;
               }

               return graph;
            },
            name -> {
               TerritoryInfo node = read.apply(name);
               if (node == null || node.getGuildInfo() == null) {
                  complete[0] = false;
               }

               return owner != null && !owner.isBlank() && node != null && node.getGuildInfo() != null && owner.equals(node.getGuild());
            }
         );
         return complete[0] ? links : new TowerLinks(links.direct(), links.withinThree(), links.hq(), false);
      } else {
         return new TowerLinks(0, 0, false, false);
      }
   }

   public static Set<String> reach(String start, int maxDepth) {
      if (start != null && maxDepth > 0) {
         TerritoryInfo startInfo = territoryInfo(start);
         if (startInfo == null) {
            return Collections.emptySet();
         } else {
            String guild = startInfo.getGuildInfo().name();
            if (guild != null && !guild.isBlank()) {
               Set<String> visited = new HashSet<>();

               record Step(String name, TerritoryInfo info, int depth) {
               }

               ArrayDeque<Step> queue = new ArrayDeque<>();
               visited.add(start);
               queue.addLast(new Step(start, startInfo, 0));
               Set<String> reachable = new HashSet<>();

               while (!queue.isEmpty()) {
                  Step current = queue.removeFirst();
                  if (current.depth < maxDepth) {
                     for (String connection : routes(current.name, current.info)) {
                        if (connection != null && visited.add(connection)) {
                           TerritoryInfo connected = territoryInfo(connection);
                           if (connected != null) {
                              if (guild.equals(connected.getGuild())) {
                                 reachable.add(connection);
                              }

                              queue.addLast(new Step(connection, connected, current.depth + 1));
                           }
                        }
                     }
                  }
               }

               return reachable;
            } else {
               return Collections.emptySet();
            }
         }
      } else {
         return Collections.emptySet();
      }
   }

   public static Pair<List<String>, List<String>> getResPaths(String territoryName) {
      TerritoryInfo startTerr = territoryInfo(territoryName);
      if (startTerr == null) {
         return new Pair(List.of(), List.of());
      } else {
         String guild = startTerr.getGuildInfo().name();
         if (guild == null) {
            return new Pair(List.of(), List.of());
         } else {
            Optional<String> HQName = getHQ(guild);
            if (HQName.isEmpty()) {
               return new Pair(List.of(), List.of());
            } else {
               List<String> forward = getPath(HQName.get(), territoryName, true);
               List<String> backward = getPath(territoryName, HQName.get(), true);
               return new Pair(forward, backward);
            }
         }
      }
   }

   public static List<String> getPath(String startTerritoryName, String endTerritoryName, boolean cheapest) {
      if (startTerritoryName.equals(endTerritoryName)) {
         return List.of(startTerritoryName);
      } else {
         record Entry(String name, double cost, int distance) {
         }

         Queue<Entry> queue;

         if (cheapest) {
            queue = new PriorityQueue<>(Comparator.comparingDouble(Entry::cost).thenComparingInt(Entry::distance));
         } else {
            queue = new PriorityQueue<>(Comparator.comparingInt(Entry::distance));
         }

         Map<String, String> parents = new HashMap<>();
         queue.add(new Entry(startTerritoryName, 1.0, 0));
         parents.put(startTerritoryName, startTerritoryName);
         TerritoryInfo start = territoryInfo(startTerritoryName);
         TerritoryInfo end = territoryInfo(endTerritoryName);
         if (start != null && end != null) {
            String startGuild = Objects.toString(start.getGuild(), "");
            String endGuild = Objects.toString(end.getGuild(), "");
            boolean useAllies = Objects.equals(Models.Guild.getGuildName(), startGuild);
            boolean finished = false;

            while (!queue.isEmpty() && !finished) {
               Entry next = queue.poll();
               String terrName = next.name();
               double cost = next.cost();
               int distance = next.distance();
               TerritoryBase baseTerritory = TerritoryBaseManager.getTerritory(terrName);

               for (String connName : baseTerritory != null && baseTerritory.connections() != null
                  ? baseTerritory.connections()
                  : routes(terrName, territoryInfo(terrName))) {
                  if (!parents.containsKey(connName)) {
                     if (connName.equals(endTerritoryName)) {
                        finished = true;
                        parents.put(connName, terrName);
                        break;
                     }

                     double connCost = cost;
                     if (cheapest) {
                        TerritoryInfo connInfo = territoryInfo(connName);
                        if (connInfo == null) {
                           continue;
                        }

                        String connGuild = Objects.toString(connInfo.getGuild(), "");
                        if (!startGuild.equals(connGuild) && !endGuild.equals(connGuild)) {
                           if (useAllies && Models.Guild.isAllied(connGuild)) {
                              connCost = cost * 1.05;
                           } else {
                              connCost = cost * 1.7;
                           }
                        }
                     }

                     queue.add(new Entry(connName, connCost, distance + 1));
                     parents.put(connName, terrName);
                  }
               }
            }

            if (!finished) {
               return List.of();
            } else {
               List<String> path = new ArrayList<>();
               String prev = endTerritoryName;
               path.add(endTerritoryName);

               while (!prev.equals(startTerritoryName)) {
                  prev = parents.get(prev);
                  path.add(prev);
               }

               return path.reversed();
            }
         } else {
            return List.of();
         }
      }
   }

   public static TerritoryInfo territoryInfoFromJson(JsonObject json) {
      if (!json.has("name") && json.has("territory")) {
         json.add("name", json.get("territory"));
      }

      return new TerritoryDeserializer().deserialize(json, TerritoryInfo.class, null);
   }

   @Generated
   private TerritoryUtils() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }

   private static class HQDistanceCache {
      private final Map<String, Integer> cache = new HashMap<>();

      public HQDistanceCache() {
         REventBus.subscribe(this);
      }

      @Subscribe
      public void onGuildMapUpdate(GuildMapUpdateEvent event) {
         this.cache.clear();
      }

      public int get(String territoryName) {
         Integer dist = this.cache.get(territoryName);
         if (dist != null) {
            return dist;
         } else {
            this.computeHQDistances(territoryName);
            return this.cache.getOrDefault(territoryName, Integer.MAX_VALUE);
         }
      }

      private void computeHQDistances(String territoryName) {
         try {
            TerritoryInfo startTerr = TerritoryUtils.territoryInfo(territoryName);
            if (startTerr == null) {
               return;
            }

            String guild = startTerr.getGuildInfo().name();
            if (guild == null || guild.isEmpty()) {
               return;
            }

            Optional<String> HQName = TerritoryUtils.getHQ(guild);
            if (HQName.isEmpty()) {
               return;
            }

            if (!territoryName.equals(HQName.get()) && this.cache.containsKey(HQName.get())) {
               return;
            }

            startTerr = TerritoryUtils.territoryInfo(HQName.get());
            if (startTerr == null) {
               return;
            }

            this.cache.put(HQName.get(), 0);
            int cnt = TerritoryUtils.getTerrCount(guild);
            ArrayDeque<Pair<TerritoryInfo, Integer>> queue = new ArrayDeque<>();
            Set<String> checked = new HashSet<>();
            queue.add(new Pair(startTerr, 0));
            checked.add(HQName.get());

            while (!queue.isEmpty()) {
               Pair<TerritoryInfo, Integer> next = queue.poll();
               if (next != null && next.a() != null) {
                  TerritoryInfo terr = (TerritoryInfo)next.a();
                  int dist = (Integer)next.b();
                  List<String> conns = TerritoryUtils.routes(terr.getName(), terr);
                  if (conns != null) {
                     for (String connName : conns) {
                        if (connName != null && !checked.contains(connName)) {
                           checked.add(connName);
                           TerritoryInfo conn = TerritoryUtils.territoryInfo(connName);
                           if (conn != null) {
                              if (guild.equals(conn.getGuildInfo().name())) {
                                 this.cache.put(connName, dist + 1);
                                 if (--cnt <= 0) {
                                    return;
                                 }
                              }

                              queue.add(new Pair(conn, dist + 1));
                           }
                        }
                     }
                  }
               }
            }
         } catch (Throwable var15) {
         }
      }
   }

   private static class QueueTimeCache {
      private static final long REFRESH_NS = TimeUnit.SECONDS.toNanos(5L);
      private Snapshot snapshot;

      public QueueTimeCache() {
         REventBus.subscribe(this);
      }

      @Subscribe
      public synchronized void onGuildMapUpdate(GuildMapUpdateEvent event) {
         this.snapshot = null;
      }

      public synchronized String get(String territoryName) {
         try {
            ClientPacketListener connection = Minecraft.getInstance().getConnection();
            String guild = connection == null ? "" : guildName();
            if (guild.isEmpty()) {
               this.snapshot = null;
               return AttackQueueEstimate.label(territoryName, false, "", false, Map.of());
            }
            long now = System.nanoTime();
            if (this.snapshot == null || this.snapshot.connection.get() != connection || !guild.equals(this.snapshot.guild)
                  || now - this.snapshot.checkedAt >= REFRESH_NS) {
               this.snapshot = compute(connection, guild, now);
            }
            return AttackQueueEstimate.label(territoryName, true, this.snapshot.hq,
               this.snapshot.ownTerritories.contains(AttackQueueEstimate.key(territoryName)), this.snapshot.minutes,
               this.snapshot.missingHq);
         } catch (RuntimeException | LinkageError error) {
            return "Unknown";
         }
      }

      private static String guildName() {
         String raw = Models.Guild.getGuildName();
         if (raw == null) return "";
         String clean = ChatFormatting.stripFormatting(raw).strip();
         if (clean.startsWith("[") && clean.endsWith("]") && clean.length() > 2) {
            clean = clean.substring(1, clean.length() - 1).strip();
         }
         return clean;
      }

      private static Snapshot compute(ClientPacketListener connection, String guild, long now) {
         TerritoryApiFeature feed = FeatureManager.getTerritoryApiFeature();
         Map<String, TerritoryInfo> official = new HashMap<>();
         if (feed != null) feed.freshRows().forEach(info -> index(official, info));

         Map<String, TerritoryBase> bundled = new HashMap<>();
         Map<String, TerritoryInfo> mapApi = new HashMap<>();
         Map<String, TerritoryInfo> visible = new HashMap<>();
         Map<String, TerritoryInfo> advancements = new HashMap<>();
         Set<String> names = new HashSet<>();
         TerritoryBaseManager.getTerritories().forEach((name, base) -> {
            names.add(name);
            bundled.put(AttackQueueEstimate.key(name), base);
         });
         for (TerritoryPoi poi : Models.Territory.getTerritoryPois()) {
            if (poi == null) continue;
            names.add(poi.getName());
            index(visible, poi.getTerritoryInfo());
         }
         if ((Object) Models.Territory instanceof TerritoryModelAccessor accessor) {
            // Wynntils' public POI list can be API-backed even when a server advancement
            // has the actual freshly configured HQ. Read the separate native POI source.
            Map<String, TerritoryPoi> raw = accessor.getTerritoryPoiMap();
            if (raw != null) raw.forEach((name, poi) -> {
               names.add(name);
               if (poi != null) index(advancements, poi.getTerritoryInfo());
            });
         }
         for (String name : names) {
            if (name != null && !name.isBlank()) index(mapApi, Models.Territory.getApiTerritoryInfo(name));
         }

         String canonical = Models.Guild.getGuildNameFromString(guild);
         String prefix = Models.Guild.getGuildProfile(canonical)
            .map(profile -> AttackQueueEstimate.key(profile.prefix())).orElse("");
         Set<String> guildIdentities = new HashSet<>();
         guildIdentities.add(AttackQueueEstimate.key(guild));
         String canonicalKey = AttackQueueEstimate.key(canonical);
         if (!canonicalKey.isEmpty()) guildIdentities.add(canonicalKey);
         if (!prefix.isEmpty()) guildIdentities.add(prefix);

         Map<String, TerritoryInfo> current = new HashMap<>(visible);
         mapApi.forEach((key, row) -> current.merge(key, row, QueueTimeCache::newerOwner));
         advancements.forEach((key, row) -> current.merge(key, row, QueueTimeCache::newerOwner));
         official.forEach((key, row) -> current.merge(key, row, QueueTimeCache::newerOwner));

         Map<String, String> owners = new HashMap<>();
         current.forEach((name, info) -> owners.put(name, owner(info, guildIdentities)));
         Set<String> ownTerritories = new HashSet<>();
         owners.forEach((name, identity) -> {
            if (guildIdentities.contains(identity)) ownTerritories.add(name);
         });
         List<String> declared = feed == null ? List.of() : official.values().stream()
            .filter(info -> guildIdentities.contains(owner(info, guildIdentities)))
            .map(info -> feed.declaredHeadquarters(info.getName()))
            .filter(Objects::nonNull).distinct().limit(2).toList();
         // The same official row also has a top-level HQ flag. If the nested guild declaration
         // and flags are absent/inconsistent, try the Wynntils API and in-game advancement snapshot
         // independently. A candidate contradicted by newer ownership cannot win.
         String hq = AttackQueueEstimate.headquarters(
            List.of(declared, flagged(official, guildIdentities), flagged(advancements, guildIdentities),
               flagged(mapApi, guildIdentities), flagged(visible, guildIdentities)),
            owners, guildIdentities);

         Map<String, Integer> minutes = AttackQueueEstimate.byDestination(hq, name -> {
            TerritoryInfo info = official.get(name);
            if (info == null) info = mapApi.get(name);
            // A present API row's empty link list is not permission to invent stale links.
            if (info != null && info.getTradingRoutes() != null) return info.getTradingRoutes();
            info = visible.get(name);
            if (info != null && info.getTradingRoutes() != null && !info.getTradingRoutes().isEmpty()) return info.getTradingRoutes();
            TerritoryBase base = bundled.get(name);
            return base == null ? List.of() : base.connections();
         });
         // Fully parsed is not necessarily complete if a configured proxy returns a partial
         // map. Require broad coverage of the available bundled and native world topology
         // before inferring the absence of holdings from a lack of owner matches.
         long knownNames = names.stream().map(AttackQueueEstimate::key).filter(name -> !name.isEmpty()).distinct().count();
         boolean complete = feed != null && feed.hasCompleteRows() && official.size() >= 100
            && official.size() >= knownNames * 0.9;
         var missingHq = AttackQueueEstimate.missingHq(!current.isEmpty(), complete, !ownTerritories.isEmpty());
         return new Snapshot(new WeakReference<>(connection), guild, now, hq, Set.copyOf(ownTerritories), minutes, missingHq);
      }

      private static String owner(TerritoryInfo info, Set<String> guildIdentities) {
         if (info.getGuildInfo() == null) return "";
         String name = AttackQueueEstimate.key(info.getGuild());
         if (guildIdentities.contains(name)) return name;
         String prefix = AttackQueueEstimate.key(info.getGuildPrefix());
         return guildIdentities.contains(prefix) ? prefix : name;
      }

      private static List<String> flagged(Map<String, TerritoryInfo> rows, Set<String> guildIdentities) {
         return rows.entrySet().stream()
            .filter(entry -> entry.getValue().isHeadquarters() && guildIdentities.contains(owner(entry.getValue(), guildIdentities)))
            .map(Map.Entry::getKey).toList();
      }

      private static TerritoryInfo newerOwner(TerritoryInfo previous, TerritoryInfo preferred) {
         if (preferred.getGuildInfo() == null) return previous;
         if (previous.getGuildInfo() == null) return preferred;
         if (previous.getAcquired() != null
               && (preferred.getAcquired() == null || previous.getAcquired().isAfter(preferred.getAcquired()))) return previous;
         return preferred;
      }

      private static void index(Map<String, TerritoryInfo> rows, TerritoryInfo info) {
         if (info != null && !AttackQueueEstimate.key(info.getName()).isEmpty()) {
            rows.put(AttackQueueEstimate.key(info.getName()), info);
         }
      }

      private record Snapshot(WeakReference<ClientPacketListener> connection, String guild, long checkedAt, String hq,
                              Set<String> ownTerritories, Map<String, Integer> minutes, AttackQueueEstimate.MissingHq missingHq) {
      }
   }
}
