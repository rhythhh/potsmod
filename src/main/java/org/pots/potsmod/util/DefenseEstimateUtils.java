package org.pots.potsmod.util;

import com.wynntils.core.components.Models;
import com.wynntils.models.territories.TerritoryInfo;
import com.wynntils.models.territories.type.GuildResource;
import com.wynntils.models.territories.type.GuildResourceValues;
import com.wynntils.models.territories.type.TerritoryUpgrade;
import com.wynntils.models.territories.type.TerritoryUpgrade.Level;
import com.wynntils.services.map.pois.TerritoryPoi;
import com.wynntils.utils.type.CappedValue;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import lombok.Generated;
import net.minecraft.ChatFormatting;
import org.pots.potsmod.models.defense.DefenseEstimate;
import org.pots.potsmod.models.defense.EmeraldProductionUpgrade;
import org.pots.potsmod.models.defense.ReserveEstimator;
import org.pots.potsmod.models.defense.ResourceProductionUpgrade;
import org.pots.potsmod.models.defense.SnapshotDefenseFit;
import org.pots.potsmod.models.defense.StockEvidence;
import org.pots.potsmod.models.records.TerritoryCombatStats;

public final class DefenseEstimateUtils {
   private static final Map<Integer, List<EmeraldProductionUpgrade>> EMERALD_MODIFIER_MAPPING = getEmeraldModifierMapping();
   private static final Map<Integer, List<ResourceProductionUpgrade>> RESOURCE_MODIFIER_MAPPING = getResourceModifierMapping();
   private static final List<TerritoryUpgrade> DEFENSE_ESTIMATE_ORDER = List.of(
      TerritoryUpgrade.DAMAGE, TerritoryUpgrade.ATTACK, TerritoryUpgrade.HEALTH, TerritoryUpgrade.DEFENCE
   );
   private static final List<TerritoryUpgrade> BONUS_ESTIMATE_ORDER = List.of(
      TerritoryUpgrade.TOWER_AURA, TerritoryUpgrade.TOWER_VOLLEY, TerritoryUpgrade.STRONGER_MINIONS, TerritoryUpgrade.TOWER_MULTI_ATTACKS
   );
   private static final GuildResource[] MATERIALS = new GuildResource[]{GuildResource.ORE, GuildResource.CROP, GuildResource.WOOD, GuildResource.FISH};
   private static final TerritoryUpgrade[] EXTRAS = new TerritoryUpgrade[]{
      TerritoryUpgrade.TOWER_VOLLEY, TerritoryUpgrade.TOWER_AURA, TerritoryUpgrade.STRONGER_MINIONS, TerritoryUpgrade.TOWER_MULTI_ATTACKS
   };
   private static final int[][] CORE_COSTS = DEFENSE_ESTIMATE_ORDER.stream().map(DefenseEstimateUtils::prices).toArray(int[][]::new);
   private static final int[][] EXTRA_COSTS = Arrays.stream(EXTRAS).map(DefenseEstimateUtils::prices).toArray(int[][]::new);
   private static final List<List<StockEvidence.Bill>> SIDE_BILLS = List.of(
      StockEvidence.sideBills(prices(TerritoryUpgrade.PVP_DAMAGE)),
      StockEvidence.sideBills(prices(TerritoryUpgrade.MOB_DAMAGE)),
      StockEvidence.sideBills(prices(TerritoryUpgrade.GATHERING_EXPERIENCE), prices(TerritoryUpgrade.EMERALD_SEEKING)),
      StockEvidence.sideBills(prices(TerritoryUpgrade.MOB_EXPERIENCE), prices(TerritoryUpgrade.TOME_SEEKING))
   );
   private static final int[] XP_COSTS = prices(TerritoryUpgrade.XP_SEEKING);
   private static final Map<String, DefenseEstimateUtils.History> RECENT = new LinkedHashMap<>(16, 0.75F, true);
   private static final long HISTORY_MS = 180000L;

   private static Map<Integer, List<EmeraldProductionUpgrade>> getEmeraldModifierMapping() {
      Map<Integer, List<EmeraldProductionUpgrade>> result = new HashMap<>();
      Level[] effLevels = TerritoryUpgrade.EFFICIENT_EMERALDS.getLevels();
      Level[] rateLevels = TerritoryUpgrade.EMERALD_RATE.getLevels();

      for (int effLvl = 0; effLvl < effLevels.length; effLvl++) {
         for (int rateLvl = 0; rateLvl < rateLevels.length; rateLvl++) {
            double eff = effLevels[effLvl].bonus();
            double rate = rateLevels[rateLvl].bonus();
            int modifier = (int)Math.round((100.0 + eff) * (4.0 / rate));
            result.computeIfAbsent(modifier, k -> new ArrayList<>());
            result.get(modifier)
               .add(new EmeraldProductionUpgrade(effLvl, rateLvl, Math.toIntExact(effLevels[effLvl].cost()), Math.toIntExact(rateLevels[rateLvl].cost())));
         }
      }

      return Map.copyOf(result);
   }

   private static Map<Integer, List<ResourceProductionUpgrade>> getResourceModifierMapping() {
      Map<Integer, List<ResourceProductionUpgrade>> result = new HashMap<>();
      Level[] effLevels = TerritoryUpgrade.EFFICIENT_RESOURCES.getLevels();
      Level[] rateLevels = TerritoryUpgrade.RESOURCE_RATE.getLevels();

      for (int effLvl = 0; effLvl < effLevels.length; effLvl++) {
         for (int rateLvl = 0; rateLvl < rateLevels.length; rateLvl++) {
            double eff = effLevels[effLvl].bonus();
            double rate = rateLevels[rateLvl].bonus();
            int modifier = (int)Math.round((100.0 + eff) * (4.0 / rate));
            ResourceProductionUpgrade upgrade = new ResourceProductionUpgrade(
               effLvl, rateLvl, Math.toIntExact(effLevels[effLvl].cost()) + Math.toIntExact(rateLevels[rateLvl].cost())
            );
            result.computeIfAbsent(modifier, k -> new ArrayList<>()).add(upgrade);
         }
      }

      return Map.copyOf(result);
   }

   private static int[] prices(TerritoryUpgrade upgrade) {
      return Arrays.stream(upgrade.getLevels()).mapToInt(level -> Math.toIntExact(level.cost())).toArray();
   }

   private static boolean sameStock(List<ReserveEstimator.Sample> a, List<ReserveEstimator.Sample> b) {
      for (int i = 0; i < 4; i++) {
         ReserveEstimator.Sample x = a.get(i);
         ReserveEstimator.Sample y = b.get(i);
         if (x.held() != y.held() || x.limit() != y.limit() || x.generation() != y.generation() || x.period() != y.period()) {
            return false;
         }
      }

      return true;
   }

   private static synchronized DefenseEstimateUtils.Snapshot previous(String name, DefenseEstimateUtils.Snapshot current) {
      DefenseEstimateUtils.History h = RECENT.get(name);
      if (h != null && h.latest.owner.equals(current.owner)) {
         DefenseEstimateUtils.Snapshot s = sameStock(h.latest.samples, current.samples) ? h.earlier : h.latest;
         return s != null && current.time - s.time <= 180000L ? s : null;
      } else {
         return null;
      }
   }

   private static synchronized void remember(String name, DefenseEstimateUtils.Snapshot current, DefenseEstimateUtils.Snapshot earlier) {
      DefenseEstimateUtils.History last = RECENT.get(name);
      if (last == null || !last.latest.owner.equals(current.owner) || !last.latest.samples.equals(current.samples) || current.time - last.latest.time > 180000L
         )
       {
         RECENT.put(name, new DefenseEstimateUtils.History(current, earlier));
         if (RECENT.size() > 512) {
            RECENT.remove(RECENT.keySet().iterator().next());
         }
      }
   }

   private static int fallbackPhase() {
      int[] steps = new int[15];
      int best = -1;

      for (TerritoryPoi poi : Models.Territory.getTerritoryPois()) {
         TerritoryInfo info = poi == null ? null : poi.getTerritoryInfo();
         if (info != null && !info.isHeadquarters() && info.getDefences() == GuildResourceValues.VERY_LOW) {
            CappedValue emeralds = info.getStorage(GuildResource.EMERALD);
            int hourly = info.getGeneration(GuildResource.EMERALD);
            if (emeralds != null && emeralds.max() == 3000 && hourly >= 9000 && hourly < 12000 && TerritoryUtils.getResStorageLevel(info) == 0) {
               int step = (int)Math.round((double)emeralds.current() * 900.0 / (double)hourly);
               if (step >= 0 && step < steps.length && !(Math.abs((double)emeralds.current() - (double)(hourly * step) / 900.0) >= 1.01)) {
                  steps[step]++;
                  if (best < 0 || steps[step] > steps[best]) {
                     best = step;
                  }
               }
            }
         }
      }

      return best >= 0 && steps[best] >= 3 ? best * 4 : -1;
   }

   public static boolean hasDefenseTier(TerritoryInfo info) {
      return info != null && info.getDefences() != null
         && info.getDefences().getLevel() >= 1 && info.getDefences().getLevel() <= 5;
   }

   public static DefenseEstimate estimate(String territoryName, TerritoryInfo info) {
      if (info == null || territoryName == null || territoryName.isBlank()) {
         return DefenseEstimate.EMPTY;
      } else if (info.isHeadquarters() && info.getGuildInfo() != null) {
         return new DefenseEstimate(DefenseEstimate.HQ_LEVELS, estimateStats(DefenseEstimate.HQ_LEVELS, info));
      } else {
         if (!hasDefenseTier(info) || info.getGuildInfo() == null) {
            return DefenseEstimate.EMPTY;
         }

         GuildResourceValues tier = info.getDefences();
         CappedValue emeralds = info.getStorage(GuildResource.EMERALD);
         if (emeralds != null && emeralds.max() > 0 && emeralds.current() >= 0 && emeralds.current() <= emeralds.max()) {
            Instant acquired = info.getAcquired();
            if (acquired == null) {
               TerritoryInfo profile = Models.Territory.getApiTerritoryInfo(territoryName);
               if (profile != null && Objects.equals(info.getGuild(), profile.getGuild())) {
                  acquired = profile.getAcquired();
               }
            }

            long now = System.currentTimeMillis();
            // Resource fields refresh only once a minute, independently of the tier/ownership payload.
            // Avoid fitting pre-capture balances during that window or a second asynchronous transition.
            boolean recentlyCaptured = acquired != null && acquired.toEpochMilli() > now - 120000L;
            {
               int phase = TerritoryUtils.getMapTick();
               boolean coarse = phase < 0 || phase >= 60;
               if (coarse) {
                  phase = fallbackPhase();
               }

               if (phase < 0 || phase >= 60) {
                  phase = -1;
               }

               double treasury = TerritoryUtils.estimateTreasuryBonus(territoryName, info) + 1.0;
               ArrayList<ReserveEstimator.Sample> samples = new ArrayList<>(4);
               boolean unknownProduction = false;
               boolean missingMaterial = false;
               boolean noMaterialSignal = false;
               boolean simpleEmeraldClock = !recentlyCaptured && !info.isHeadquarters() && TerritoryUtils.getResStorageLevel(info) == 0;
               List<ResourceProductionUpgrade> producers = null;

               for (GuildResource resource : MATERIALS) {
                  CappedValue stored = info.getStorage(resource);
                  int generation = info.getGeneration(resource);
                  if (stored != null && stored.max() > 0 && stored.current() >= 0 && stored.current() <= stored.max() && generation >= 0) {
                     int period = 4;
                     if (generation > 0) {
                        List<ResourceProductionUpgrade> variants = RESOURCE_MODIFIER_MAPPING.get(modifier(territoryName, info, resource, treasury));
                        if (variants == null) {
                           unknownProduction = true;
                           simpleEmeraldClock = false;
                        } else {
                           if (producers == null) {
                              producers = new ArrayList<>(variants);
                           } else {
                              producers.retainAll(variants);
                           }

                           ResourceProductionUpgrade upgrade = variants.stream().min(Comparator.comparingInt(ResourceProductionUpgrade::cost)).orElseThrow();
                           if (upgrade.cost() != 0) {
                              simpleEmeraldClock = false;
                           }

                           period = (int)TerritoryUpgrade.RESOURCE_RATE.getLevels()[upgrade.resourceRate()].bonus();
                        }
                     }

                     ReserveEstimator.Sample sample = new ReserveEstimator.Sample(stored.current(), stored.max(), generation, period, Math.max(0, phase));
                     noMaterialSignal |= !sample.hasStockSignal();
                     if (!sample.valid()) {
                        missingMaterial = true;
                        samples.add(new ReserveEstimator.Sample(-1, 0, 0, 4, 0));
                     } else {
                        samples.add(sample);
                     }
                  } else {
                     missingMaterial = true;
                     samples.add(new ReserveEstimator.Sample(-1, 0, 0, 4, 0));
                  }
               }

               DefenseEstimateUtils.Owner owner = new DefenseEstimateUtils.Owner(
                  info.getGuild(), acquired, info.isHeadquarters(), tier, info.getTreasury(), info.getGeneration(GuildResource.EMERALD), emeralds.max()
               );
               DefenseEstimateUtils.Snapshot current = new DefenseEstimateUtils.Snapshot(owner, List.copyOf(samples), now);
               DefenseEstimateUtils.Snapshot previous = previous(territoryName, current);
               int storageLevel = TerritoryUtils.getEmeraldStorageLevel(info);
               int woodCost = storageLevel > 0 ? TerritoryUtils.emeraldStorageLevelToCost(storageLevel) : 0;
               List<EmeraldProductionUpgrade> options = EMERALD_MODIFIER_MAPPING.get(modifier(territoryName, info, GuildResource.EMERALD, treasury));
               if (options == null) {
                  options = List.of(new EmeraldProductionUpgrade(0, 0, 0, 0));
                  unknownProduction = true;
                  simpleEmeraldClock = false;
               }

               SnapshotDefenseFit.Timed selected = null;

               for (EmeraldProductionUpgrade option : options) {
                  int[] fixed = new int[]{option.oreCost(), option.cropCost(), woodCost, 0};
                  SnapshotDefenseFit.EmeraldPulse pulse = simpleEmeraldClock
                     ? new SnapshotDefenseFit.EmeraldPulse(
                        emeralds.current(),
                        emeralds.max(),
                        info.getGeneration(GuildResource.EMERALD),
                        (int)TerritoryUpgrade.EMERALD_RATE.getLevels()[option.emeraldRate()].bonus()
                     )
                     : null;
                  // At capacity or with an unfunded, non-producing stockpile, a single
                  // reserve value doesn't distinguish real levels. Let the bounds model
                  // use any remaining informative rows, or fall back to the public tier.
                  SnapshotDefenseFit.Timed timed = !missingMaterial && !noMaterialSignal && simpleEmeraldClock
                     ? SnapshotDefenseFit.choose(
                        samples,
                        previous == null ? null : previous.samples,
                        fixed,
                        CORE_COSTS,
                        EXTRA_COSTS,
                        info.isHeadquarters(),
                        tier.getLevel(),
                        phase,
                        pulse
                     )
                     : null;
                  if (timed != null && SnapshotDefenseFit.matchesTier(timed.prediction(), tier.getLevel())
                     && (selected == null || timed.prediction().error() < selected.prediction().error())) {
                     selected = timed;
                  }
               }

               boolean pointAtCeiling = selected != null && selected.prediction().estimates().stream().anyMatch(x -> x.level() >= 10);
               if (!simpleEmeraldClock || selected == null || pointAtCeiling) {
                  ArrayList<StockEvidence.Setup> setups = new ArrayList<>();
                  int storage = TerritoryUtils.getResStorageLevel(info);
                  if (producers == null) {
                     producers = List.of(new ResourceProductionUpgrade(0, 0, 0));
                  }

                  if (storage >= 0 && storageLevel >= 0 && !unknownProduction) {
                     for (ResourceProductionUpgrade prod : producers) {
                        for (EmeraldProductionUpgrade money : options) {
                           Level er = TerritoryUpgrade.EMERALD_RATE.getLevels()[money.emeraldRate()];
                           Level rr = TerritoryUpgrade.RESOURCE_RATE.getLevels()[prod.resourceRate()];
                           Level re = TerritoryUpgrade.EFFICIENT_RESOURCES.getLevels()[prod.efficientResources()];
                           StockEvidence.Bill emeraldFee = StockEvidence.Bill.of(
                              TerritoryUtils.resStorageLevelToCost(storage), Math.toIntExact(re.cost()), Math.toIntExact(rr.cost())
                           );
                           setups.add(new StockEvidence.Setup(money.oreCost(), money.cropCost(), woodCost, (int)rr.bonus(), (int)er.bonus(), emeraldFee));
                        }
                     }
                  }

                  ReserveEstimator.Sample purse = new ReserveEstimator.Sample(
                     emeralds.current(), emeralds.max(), info.getGeneration(GuildResource.EMERALD), 4, 0
                  );
                  StockEvidence.Result evidence = recentlyCaptured
                     ? null
                     : StockEvidence.solve(samples, purse, XP_COSTS, setups, CORE_COSTS, EXTRA_COSTS, SIDE_BILLS, tier.getLevel(), phase);
                  EnumMap<TerritoryUpgrade, Integer> singleLevels = solveSingleFromEvidence(
                     evidence, info, acquired, now, storage, storageLevel
                  );
                  List<String> stats = new ArrayList<>(estimateStats(singleLevels, info));
                  if (evidence == null) {
                     stats.add(ChatFormatting.GRAY + "Estimated from tier");
                  }
                  boolean exact = evidence != null
                     && evidence.levels().stream().allMatch(b -> b != null && b.known() && b.min() == b.max());
                  if (!exact) {
                     stats.add(ChatFormatting.GRAY + "Low confidence");
                  }

                  return new DefenseEstimate(Map.copyOf(singleLevels), List.copyOf(stats));
               }

               if (selected == null) {
                  EnumMap<TerritoryUpgrade, Integer> fallbackLevels = solveSingleFromEvidence(
                     null, info, acquired, now, TerritoryUtils.getResStorageLevel(info), storageLevel
                  );
                  List<String> stats = new ArrayList<>(estimateStats(fallbackLevels, info));
                  stats.add(ChatFormatting.GRAY + "Estimated from tier");
                  stats.add(ChatFormatting.GRAY + "Low confidence");
                  return new DefenseEstimate(Map.copyOf(fallbackLevels), List.copyOf(stats));
               } else {
                  ReserveEstimator.Prediction best = selected.prediction();
                  int acceptedPhase = selected.phase();
                  List<ReserveEstimator.Sample> phased = samples.stream()
                     .map(s -> new ReserveEstimator.Sample(s.held(), s.limit(), s.generation(), s.period(), acceptedPhase))
                     .toList();
                  remember(territoryName, new DefenseEstimateUtils.Snapshot(owner, phased, now), previous);
                  EnumMap<TerritoryUpgrade, Integer> levels = new EnumMap<>(TerritoryUpgrade.class);

                  for (int ix = 0; ix < MATERIALS.length; ix++) {
                     ReserveEstimator.Estimate match = best.estimates().get(ix);
                     levels.put(DEFENSE_ESTIMATE_ORDER.get(ix), match.level());
                     levels.put(EXTRAS[ix], match.bonus());
                  }

                  List<String> stats = new ArrayList<>(estimateStats(levels, info));
                  if (best.uncertain() || selected.approximate() || coarse || unknownProduction || options.size() > 1 || storageLevel < 0) {
                     stats.add(ChatFormatting.GRAY + "Low confidence");
                  }

                  return new DefenseEstimate(Map.copyOf(levels), List.copyOf(stats));
               }
            }
         } else {
            // Even if emerald storage or tier metadata is partial, provide a deterministic tier-based estimate
            // so territory tooltips never hide Total Stats.
            if (info.getGuildInfo() != null) {
               EnumMap<TerritoryUpgrade, Integer> fallback = solveSingleFromEvidence(
                  null, info, info.getAcquired(), System.currentTimeMillis(), TerritoryUtils.getResStorageLevel(info), TerritoryUtils.getEmeraldStorageLevel(info)
               );
               List<String> stats = new ArrayList<>(estimateStats(fallback, info));
               stats.add(ChatFormatting.GRAY + "Estimated from tier");
               stats.add(ChatFormatting.GRAY + "Low confidence");
               return new DefenseEstimate(Map.copyOf(fallback), List.copyOf(stats));
            }
            return DefenseEstimate.EMPTY;
         }
      }
   }

   /**
    * Deterministically resolves a single upgrade level per core stat (DAMAGE, ATTACK, HEALTH, DEFENCE)
    * from StockEvidence bounds (when available) combined with defense tier, treasury, links, storage,
    * and held-for duration.
    *
    * When bounds cannot isolate a stat (e.g. full storage or [0..7]), we start at the interior midpoint
    * of each stat's feasible range and shift proportionally by slack to match the reported tier's expected
    * core score (accounting for typical bonus upgrades on High/Very High). This avoids collapsing to 0 or max.
    */
   public static EnumMap<TerritoryUpgrade, Integer> solveSingleFromEvidence(
      StockEvidence.Result evidence,
      TerritoryInfo info,
      Instant acquired,
      long nowMs,
      int resStorageLevel,
      int emeraldStorageLevel
   ) {
      int[] lo = new int[4];
      int[] hi = new int[4];
      for (int i = 0; i < 4; i++) {
         StockEvidence.Bounds b = evidence != null && i < evidence.levels().size() ? evidence.levels().get(i) : null;
         if (b != null && b.known()) {
            lo[i] = Math.clamp(b.min(), 0, 11);
            hi[i] = Math.clamp(b.max(), lo[i], 11);
         } else {
            lo[i] = 0;
            hi[i] = 11;
         }
      }

      if (!hasDefenseTier(info)) {
         return new EnumMap<>(TerritoryUpgrade.class);
      }
      int tierLevel = info.getDefences().getLevel();
      org.pots.potsmod.models.defense.TowerLinks links = info == null ? null : TerritoryUtils.towerLinks(info);
      int directLinks = links == null ? 0 : links.direct();
      GuildResourceValues treasury = info == null ? null : info.getTreasury();

      // Target core sum across the 4 primary upgrades based on reported defense tier:
      // Very Low (0..5) -> 4 (balanced prior with positive estimates, not measured),
      // Low (6..18) -> 12,
      // Medium (19..30) -> 22, High (31..48) -> 30 (with Aura/Volley/Multi making up the rest),
      // Very High (49+) -> 38.
      int targetSum = switch (tierLevel) {
         // Time since capture constrains reserve freshness, not the upgrades themselves.
         case 1 -> 4;
         case 2 -> 12;
         case 3 -> 22;
         case 4 -> 30;
         case 5 -> 38;
         default -> 12;
      };

      // Small deterministic nudges from treasury, links, and storage capacity when unbound.
      if (tierLevel >= 2) {
         if (treasury != null && treasury.getLevel() >= GuildResourceValues.MEDIUM.getLevel()) {
            targetSum += 1;
         }
         if (directLinks >= 3) {
            targetSum += 1;
         }
         if (resStorageLevel >= 2 || emeraldStorageLevel >= 2) {
            targetSum += 1;
         }
      }

      int sumLo = lo[0] + lo[1] + lo[2] + lo[3];
      int sumHi = hi[0] + hi[1] + hi[2] + hi[3];
      targetSum = Math.clamp(targetSum, sumLo, sumHi);

      // Avoid snapping every uncertain stat to its extreme bound when interior values exist.
      if (sumHi - sumLo >= 4) {
         if (targetSum == sumLo && tierLevel >= 2) {
            targetSum = sumLo + 1;
         } else if (targetSum == sumHi && tierLevel < 5) {
            targetSum = sumHi - 1;
         }
      }

      double[] raw = new double[4];
      int[] slack = new int[4];
      int totalSlack = 0;
      double midSum = 0.0;
      for (int i = 0; i < 4; i++) {
         raw[i] = (lo[i] + hi[i]) * 0.5;
         slack[i] = hi[i] - lo[i];
         totalSlack += slack[i];
         midSum += raw[i];
      }

      double delta = targetSum - midSum;
      if (totalSlack > 0 && Math.abs(delta) > 1e-6) {
         // Iteratively shift proportionally to remaining headroom toward targetSum.
         for (int iter = 0; iter < 4; iter++) {
            double remDelta = targetSum - (raw[0] + raw[1] + raw[2] + raw[3]);
            if (Math.abs(remDelta) < 1e-6) {
               break;
            }
            double weightSum = 0.0;
            double[] cap = new double[4];
            for (int i = 0; i < 4; i++) {
               cap[i] = remDelta > 0 ? Math.max(0.0, hi[i] - raw[i]) : Math.max(0.0, raw[i] - lo[i]);
               weightSum += cap[i];
            }
            if (weightSum < 1e-6) {
               break;
            }
            for (int i = 0; i < 4; i++) {
               raw[i] = Math.clamp(raw[i] + remDelta * (cap[i] / weightSum), lo[i], hi[i]);
            }
         }
      }

      int[] chosen = new int[4];
      int chosenSum = 0;
      for (int i = 0; i < 4; i++) {
         chosen[i] = Math.clamp((int)Math.floor(raw[i]), lo[i], hi[i]);
         chosenSum += chosen[i];
      }

      // Deterministic remainder distribution so chosenSum == targetSum.
      while (chosenSum < targetSum) {
         int bestIdx = -1;
         double bestFrac = -1.0;
         for (int i = 0; i < 4; i++) {
            if (chosen[i] < hi[i]) {
               double frac = raw[i] - chosen[i];
               if (frac > bestFrac) {
                  bestFrac = frac;
                  bestIdx = i;
               }
            }
         }
         if (bestIdx < 0) {
            break;
         }
         chosen[bestIdx]++;
         chosenSum++;
      }

      EnumMap<TerritoryUpgrade, Integer> levels = new EnumMap<>(TerritoryUpgrade.class);
      for (int i = 0; i < 4; i++) {
         levels.put(DEFENSE_ESTIMATE_ORDER.get(i), chosen[i]);
      }
      return levels;
   }

   private static int modifier(String name, TerritoryInfo info, GuildResource resource, double treasury) {
      return (int)Math.round(TerritoryUtils.getProductionModifier(name, resource, info) / treasury * 100.0);
   }

   private static List<String> estimateStats(Map<TerritoryUpgrade, Integer> upgrades, TerritoryInfo info) {
      TerritoryCombatStats stats = TerritoryUtils.estimateStats(upgrades, info);
      return List.of(
         formatDamageLine(stats),
         formatHealthLine(stats),
         ChatFormatting.GRAY + "Avg DPS: " + ChatFormatting.RED + formatStat(stats.averageDps()),
         ChatFormatting.GRAY + "EHP: " + ChatFormatting.GREEN + formatStat(stats.ehp())
      );
   }

   private static String formatDamageLine(TerritoryCombatStats stats) {
      return ChatFormatting.GRAY
         + "DMG: "
         + ChatFormatting.RED
         + formatStat(stats.minDamage())
         + ChatFormatting.DARK_RED
         + "-"
         + ChatFormatting.RED
         + formatStat(stats.maxDamage())
         + ChatFormatting.GRAY
         + " ("
         + ChatFormatting.AQUA
         + String.format(Locale.ROOT, "%.2f", stats.attackSpeed())
         + "x"
         + ChatFormatting.GRAY
         + ")";
   }

   private static String formatHealthLine(TerritoryCombatStats stats) {
      return ChatFormatting.GRAY
         + "HP: "
         + ChatFormatting.GREEN
         + formatStat(stats.health())
         + ChatFormatting.GRAY
         + " ("
         + ChatFormatting.BLUE
         + formatPercent(stats.defence())
         + ChatFormatting.GRAY
         + ")";
   }

   private static String formatStat(double value) {
      return String.format(Locale.ROOT, "%,d", Math.round(value));
   }

   private static String formatPercent(double value) {
      return String.format(Locale.ROOT, "%.1f%%", value * 100.0);
   }

   public static List<String> tooltipLines(String territoryName, DefenseEstimate estimate) {
      List<String> lines = new ArrayList<>();
      if (estimate != DefenseEstimate.EMPTY) {
         Map<TerritoryUpgrade, Integer> defenses = estimate.defenses();
         lines.add("");
         lines.add(ChatFormatting.GOLD + "Predicted Defences");

         for (TerritoryUpgrade upgrade : DEFENSE_ESTIMATE_ORDER) {
            Integer level = defenses.get(upgrade);
            lines.add(ChatFormatting.GRAY + upgrade.getName() + ": " + ChatFormatting.WHITE + (level == null ? "—" : level));
         }

         for (TerritoryUpgrade upgrade : BONUS_ESTIMATE_ORDER) {
            int level = defenses.getOrDefault(upgrade, 0);
            if (level > 0) {
               lines.add(ChatFormatting.GRAY + upgrade.getName() + ": " + ChatFormatting.WHITE + level);
            }
         }

         lines.add("");
         lines.add(ChatFormatting.GOLD + "Predicted Stats");
         lines.addAll(estimate.stats());
      }

      lines.add("");
      lines.add(ChatFormatting.GOLD + "Fastest Queue (est.)");
      lines.add(ChatFormatting.GRAY + TerritoryUtils.getQueueEstimateLabel(territoryName));
      return lines;
   }

   @Generated
   private DefenseEstimateUtils() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }

   private static record History(DefenseEstimateUtils.Snapshot latest, DefenseEstimateUtils.Snapshot earlier) {
   }

   private static record Owner(
      String guild, Instant acquired, boolean hq, GuildResourceValues tier, GuildResourceValues treasury, int emeraldGeneration, int emeraldLimit
   ) {
   }

   private static record Snapshot(DefenseEstimateUtils.Owner owner, List<ReserveEstimator.Sample> samples, long time) {
   }
}
