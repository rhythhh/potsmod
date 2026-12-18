package org.pots.potsmod.features.territorymap;

import com.wynntils.models.territories.TerritoryInfo;
import com.wynntils.models.territories.type.GuildResourceValues;
import com.wynntils.models.territories.type.TerritoryUpgrade;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.features.DefenseEstimatesFeature;
import org.pots.potsmod.managers.FeatureManager;
import org.pots.potsmod.models.defense.DefenseEstimate;
import org.pots.potsmod.models.defense.StockEvidence;
import org.pots.potsmod.models.defense.TowerLinks;
import org.pots.potsmod.models.records.TerritoryCombatStats;
import org.pots.potsmod.util.TerritoryUtils;

public final class TerritoryHoverStats {
   private static final List<TerritoryUpgrade> CORE = List.of(
      TerritoryUpgrade.DAMAGE, TerritoryUpgrade.ATTACK, TerritoryUpgrade.HEALTH, TerritoryUpgrade.DEFENCE
   );

   private TerritoryHoverStats() {
   }

   public static String levelSuffix(DefenseEstimate estimate) {
      if (!PotsmodConfig.getData().isMapHoverDefenseLevel() || estimate == null) {
         return "";
      } else if (!estimate.ranged()) {
         Integer level = estimate.defenses().get(TerritoryUpgrade.DEFENCE);
         return level == null ? "" : " (" + level + ")";
      } else {
         StockEvidence.Bounds r = estimate.ranges().get(TerritoryUpgrade.DEFENCE);
         return r != null && r.known() && (r.min() != 0 || r.max() != 11) ? " (" + digits(r) + ")" : "";
      }
   }

   public static DefenseEstimate estimate(String name, TerritoryInfo info) {
      DefenseEstimatesFeature feature = FeatureManager.getDefenseEstimatesFeature();
      return info != null && feature != null
         ? feature.callSafe("render territory estimate", () -> feature.estimate(name, info), DefenseEstimate.EMPTY)
         : DefenseEstimate.EMPTY;
   }

   static List<TerritoryHoverStats.Row> rows(TerritoryInfo info, DefenseEstimate estimate) {
      return rows(info, estimate, false);
   }

   private static List<TerritoryHoverStats.Row> rows(TerritoryInfo info, DefenseEstimate estimate, boolean compact) {
      if (info != null && estimate != null && estimate.ranged()) {
         return ranged(info, estimate, compact);
      } else {
         Map<TerritoryUpgrade, Integer> detected = estimate == null ? Map.of() : estimate.defenses();
         boolean scenario = info != null && info.isHeadquarters() && detected.keySet().containsAll(CORE);
         boolean inferred = !scenario && info != null && detected.keySet().containsAll(CORE);
         Map<TerritoryUpgrade, Integer> levels = !scenario && !inferred ? Map.of() : detected;
         TowerLinks links = info == null ? null : TerritoryUtils.towerLinks(info);
         TerritoryCombatStats stats = !levels.isEmpty() && info != null && info.getGuildInfo() != null ? TerritoryUtils.estimateStats(levels, links) : null;
         boolean lowConfidence = inferred && estimate.stats().stream().<String>map(ChatFormatting::stripFormatting).anyMatch("Low confidence"::equals);
         boolean observed = inferred && estimate.stats().contains("Observed in guild management");
         // Always compute deterministic fallback stats if estimate levels were unavailable (e.g. enemy territories with partial data).
         if (stats == null && info != null) {
            levels = org.pots.potsmod.util.DefenseEstimateUtils.solveSingleFromEvidence(
               null, info, info.getAcquired(), System.currentTimeMillis(), TerritoryUtils.getResStorageLevel(info), TerritoryUtils.getEmeraldStorageLevel(info)
            );
            stats = TerritoryUtils.estimateStats(levels, links);
            lowConfidence = true;
            inferred = true;
         }
         String note = observed
            ? "Guild management · observed"
            : (
               scenario
                  ? "HQ preset · not observed"
                  : (inferred ? (lowConfidence ? "Reserve estimate · low confidence" : "Reserve estimate") : "Insufficient data · levels unknown")
            );
         ArrayList<TerritoryHoverStats.Row> result = new ArrayList<>(format(levels, stats, note, compact, lowConfidence));
         if (links != null) {
            addLinks(result, links, compact);
         }

         return result;
      }
   }

   private static void addLinks(List<TerritoryHoverStats.Row> rows, TowerLinks links, boolean compact) {
      if (compact && links.hq()) {
         rows.add(new TerritoryHoverStats.Row(links.label(), ChatFormatting.GRAY));
         rows.add(new TerritoryHoverStats.Row(links.effect(), ChatFormatting.GRAY));
      } else {
         rows.add(new TerritoryHoverStats.Row(links.label() + " · " + links.effect(), ChatFormatting.GRAY));
      }
   }

   private static String digits(StockEvidence.Bounds b) {
      return b.min() == b.max() ? b.min() + "" : b.min() + "–" + b.max();
   }

   private static String shortNum(double v) {
      if (v >= 1.0E9) {
         return String.format(Locale.ROOT, "%.1fB", v / 1.0E9);
      } else if (v >= 1000000.0) {
         return String.format(Locale.ROOT, "%.1fM", v / 1000000.0);
      } else {
         return v >= 1000.0 ? String.format(Locale.ROOT, "%.1fk", v / 1000.0) : String.format(Locale.ROOT, "%.0f", v);
      }
   }

   private static String interval(double lo, double hi) {
      String a = shortNum(lo);
      String b = shortNum(hi);
      return a.equals(b) ? a : a + "–" + b;
   }

   private static List<TerritoryHoverStats.Row> ranged(TerritoryInfo info, DefenseEstimate e, boolean compact) {
      EnumMap<TerritoryUpgrade, Integer> low = new EnumMap<>(TerritoryUpgrade.class);
      EnumMap<TerritoryUpgrade, Integer> high = new EnumMap<>(TerritoryUpgrade.class);
      boolean partial = false;

      for (TerritoryUpgrade k : CORE) {
         StockEvidence.Bounds r = e.ranges().get(k);
         if (r != null && r.known()) {
            low.put(k, r.min());
            high.put(k, r.max());
         } else {
            partial = true;
         }
      }

      TowerLinks links = TerritoryUtils.towerLinks(info);
      TerritoryCombatStats a = TerritoryUtils.estimateStats(low, links);
      TerritoryCombatStats b = TerritoryUtils.estimateStats(high, links);
      ArrayList<TerritoryHoverStats.Row> rows = new ArrayList<>();
      rows.add(new TerritoryHoverStats.Row("Total Stats:", ChatFormatting.GOLD));
      rows.add(new TerritoryHoverStats.Row(partial ? "Partial estimate · stocks" : "Est. ranges · from reserves", ChatFormatting.GRAY));
      if (low.containsKey(TerritoryUpgrade.DAMAGE)) {
         rows.add(
            new TerritoryHoverStats.Row(
               "(" + digits(e.ranges().get(TerritoryUpgrade.DAMAGE)) + ") Damage: " + interval(a.minDamage(), b.maxDamage()), ChatFormatting.WHITE
            )
         );
      }

      if (low.containsKey(TerritoryUpgrade.ATTACK)) {
         if (low.containsKey(TerritoryUpgrade.DAMAGE)) {
            rows.add(
               new TerritoryHoverStats.Row(
                  "(" + digits(e.ranges().get(TerritoryUpgrade.ATTACK)) + ") DPS: " + interval(a.averageDps(), b.averageDps()), ChatFormatting.WHITE
               )
            );
         } else {
            rows.add(
               new TerritoryHoverStats.Row(
                  "("
                     + digits(e.ranges().get(TerritoryUpgrade.ATTACK))
                     + ") Speed: "
                     + String.format(Locale.ROOT, "%.1f–%.1fx", a.attackSpeed(), b.attackSpeed()),
                  ChatFormatting.WHITE
               )
            );
         }
      }

      if (low.containsKey(TerritoryUpgrade.HEALTH)) {
         rows.add(
            new TerritoryHoverStats.Row(
               "(" + digits(e.ranges().get(TerritoryUpgrade.HEALTH)) + ") HP: " + interval(a.health(), b.health()), ChatFormatting.GOLD
            )
         );
      }

      if (low.containsKey(TerritoryUpgrade.DEFENCE)) {
         if (low.containsKey(TerritoryUpgrade.HEALTH)) {
            rows.add(
               new TerritoryHoverStats.Row("(" + digits(e.ranges().get(TerritoryUpgrade.DEFENCE)) + ") EHP: " + interval(a.ehp(), b.ehp()), ChatFormatting.AQUA)
            );
         } else {
            rows.add(
               new TerritoryHoverStats.Row(
                  "("
                     + digits(e.ranges().get(TerritoryUpgrade.DEFENCE))
                     + ") DEF: "
                     + Math.round(a.defence() * 100.0)
                     + "–"
                     + Math.round(b.defence() * 100.0)
                     + "%",
                  ChatFormatting.AQUA
               )
            );
         }
      }

      ArrayList<String> wide = new ArrayList<>();
      String[] shortNames = new String[]{"dmg", "speed", "HP", "def"};

      for (int i = 0; i < 4; i++) {
         StockEvidence.Bounds r = e.ranges().get(CORE.get(i));
         if (r != null && r.min() == 0 && r.max() == 11) {
            wide.add(shortNames[i]);
         }
      }

      if (!wide.isEmpty()) {
         rows.add(new TerritoryHoverStats.Row("Stock can't narrow " + String.join("/", wide), ChatFormatting.GRAY));
      }

      if (partial) {
         ArrayList<String> missing = new ArrayList<>();
         String[] names = new String[]{"dmg", "speed", "HP", "def"};

         for (int ix = 0; ix < 4; ix++) {
            if (!low.containsKey(CORE.get(ix))) {
               missing.add(names[ix]);
            }
         }

         rows.add(new TerritoryHoverStats.Row("Unresolved: " + String.join(", ", missing), ChatFormatting.GRAY));
      }

      addLinks(rows, links, compact);
      return rows;
   }

   public static List<String> nativeLines(String name, TerritoryInfo info, DefenseEstimate estimate) {
      ArrayList<String> result = new ArrayList<>();
      result.add("");

      for (TerritoryHoverStats.Row row : rows(info, estimate, true)) {
         result.add(row.color + row.text);
      }

      result.add("");
      result.add(ChatFormatting.GOLD + "Queue Time (Fastest)");
      result.add(ChatFormatting.GRAY + Integer.toString(TerritoryUtils.getQueueTime(name)) + " min");
      return result;
   }

   static List<TerritoryHoverStats.Row> format(Map<TerritoryUpgrade, Integer> levels, TerritoryCombatStats stats, String note) {
      return format(levels, stats, note, false, false);
   }

   private static List<TerritoryHoverStats.Row> format(Map<TerritoryUpgrade, Integer> levels, TerritoryCombatStats stats, String note, boolean compact, boolean approx) {
      ArrayList<TerritoryHoverStats.Row> result = new ArrayList<>();
      result.add(new TerritoryHoverStats.Row("Total Stats:", ChatFormatting.GOLD));
      result.add(
         new TerritoryHoverStats.Row(
            compact
               ? note.replace("Insufficient data · levels unknown", "Estimated from tier")
                  .replace("Reserve estimate · low confidence", "Estimated from tier")
               : note,
            ChatFormatting.GRAY
         )
      );
      String approxPrefix = approx ? "~" : "";
      // Show a single Damage value (midpoint of min/max) with "~" prefix when estimated from uncertain data.
      double singleDamage = stats == null ? 0.0 : (stats.minDamage() + stats.maxDamage()) * 0.5;
      String damageText = stats == null ? "—" : approxPrefix + number(singleDamage);
      String speed = stats == null ? "" : String.format(Locale.ROOT, "%.1fx", stats.attackSpeed());
      result.add(
         new TerritoryHoverStats.Row(
            (compact ? "" : "Ⓑ ")
               + "("
               + level(levels, TerritoryUpgrade.DAMAGE)
               + ") Damage: "
               + damageText
               + (!compact && !speed.isEmpty() ? " (" + speed + ")" : ""),
            ChatFormatting.WHITE
         )
      );
      if (compact && !speed.isEmpty()) {
         result.add(new TerritoryHoverStats.Row("Attack speed: " + speed, ChatFormatting.GRAY));
      }

      result.add(
         new TerritoryHoverStats.Row(
            (compact ? "" : "Ⓑ ")
               + "("
               + level(levels, TerritoryUpgrade.ATTACK)
               + ") "
               + (compact ? "DPS: " : "Damage per Second: ")
               + (stats == null ? "—" : approxPrefix + number(stats.averageDps())),
            ChatFormatting.WHITE
         )
      );
      String health = stats == null ? "—" : approxPrefix + number(stats.health()) + String.format(Locale.ROOT, " (%.1f%%)", stats.defence() * 100.0);
      result.add(new TerritoryHoverStats.Row((compact ? "" : "Ⓒ ") + "(" + level(levels, TerritoryUpgrade.HEALTH) + ") Health: " + health, ChatFormatting.GOLD));
      result.add(
         new TerritoryHoverStats.Row(
            (compact ? "" : "Ⓚ ")
               + "("
               + level(levels, TerritoryUpgrade.DEFENCE)
               + ") "
               + (compact ? "EHP: " : "Effective Health: ")
               + (stats == null ? "—" : approxPrefix + number(stats.ehp())),
            ChatFormatting.AQUA
         )
      );
      ArrayList<String> bonuses = new ArrayList<>();
      bonus(bonuses, levels, TerritoryUpgrade.TOWER_AURA, "Aura");
      bonus(bonuses, levels, TerritoryUpgrade.TOWER_VOLLEY, "Volley");
      bonus(bonuses, levels, TerritoryUpgrade.TOWER_MULTI_ATTACKS, "Multi");
      bonus(bonuses, levels, TerritoryUpgrade.STRONGER_MINIONS, "Minions");
      if (!bonuses.isEmpty()) {
         result.add(new TerritoryHoverStats.Row(String.join(", ", bonuses), ChatFormatting.WHITE));
      }

      return result;
   }

   private static String level(Map<TerritoryUpgrade, Integer> levels, TerritoryUpgrade key) {
      Integer value = levels.get(key);
      return value == null ? "?" : value.toString();
   }

   private static void bonus(List<String> labels, Map<TerritoryUpgrade, Integer> levels, TerritoryUpgrade key, String name) {
      int n = levels.getOrDefault(key, 0);
      if (n > 0) {
         labels.add(name + " " + n);
      }
   }

   static String number(double value) {
      if (Double.isInfinite(value)) {
         return "∞";
      } else {
         return value >= 1000000.0 ? String.format(Locale.ROOT, "%.1fM", value / 1000000.0) : String.format(Locale.ROOT, "%,.0f", value);
      }
   }

   public static record Row(String text, ChatFormatting color) {
      Component component() {
         return Component.literal(this.text).withStyle(this.color);
      }
   }
}
