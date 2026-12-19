package org.pots.potsmod.features.territorymap;

import com.wynntils.models.territories.TerritoryInfo;
import com.wynntils.models.territories.type.GuildResource;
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

   private static final String ORE = GuildResource.ORE.getSymbol() + " ";
   private static final String CROP = GuildResource.CROP.getSymbol() + " ";
   private static final String FISH = GuildResource.FISH.getSymbol() + " ";
   private static final String WOOD = GuildResource.WOOD.getSymbol() + " ";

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
      if (info != null && estimate != null && estimate.ranged()) {
         return ranged(info, estimate);
      } else {
         Map<TerritoryUpgrade, Integer> levels = estimate == null ? Map.of() : estimate.defenses();
         TowerLinks links = info == null ? null : TerritoryUtils.towerLinks(info);
         boolean hasLevels = CORE.stream().anyMatch(levels::containsKey);
         TerritoryCombatStats stats = hasLevels && info != null && info.getGuildInfo() != null
            ? TerritoryUtils.estimateStats(levels, links) : null;
         List<String> evidence = estimate == null ? List.of() : estimate.stats().stream()
            .map(ChatFormatting::stripFormatting).toList();
         String note;
         if (stats == null) {
            note = "Insufficient data · levels unknown";
         } else if (evidence.contains("Observed in guild management")) {
            note = "Guild management · observed";
         } else if (info.isHeadquarters() && evidence.stream().noneMatch(n -> n.startsWith("Estimated from"))) {
            note = "HQ preset · not observed";
         } else if (evidence.contains("Estimated from tier")) {
            note = "Estimated from tier";
         } else {
            note = evidence.contains("Low confidence") ? "Estimated from reserves · low confidence" : "Estimated from reserves";
         }
         ArrayList<TerritoryHoverStats.Row> result = new ArrayList<>(format(levels, stats, note));
         if (links != null) {
            addLinks(result, links, estimate);
         }

         return result;
      }
   }

   static void addLinks(List<Row> rows, TowerLinks links, DefenseEstimate estimate) {
      StringBuilder label = new StringBuilder("conns ").append(links.direct());
      if (links.hq()) label.append(" · ").append(links.withinThree()).append(" within 3");
      if (!links.complete()) label.append(" · partial");
      if (estimate != null) {
         appendBonus(label, estimate, TerritoryUpgrade.TOWER_MULTI_ATTACKS, "Multi");
         appendBonus(label, estimate, TerritoryUpgrade.TOWER_AURA, "Aura");
         appendBonus(label, estimate, TerritoryUpgrade.TOWER_VOLLEY, "Volley");
         appendBonus(label, estimate, TerritoryUpgrade.STRONGER_MINIONS, "Minions");
      }
      rows.add(new Row(label.toString(), ChatFormatting.GRAY));
   }

   private static void appendBonus(StringBuilder label, DefenseEstimate estimate, TerritoryUpgrade upgrade, String name) {
      if (estimate.ranged()) {
         StockEvidence.Bounds range = estimate.ranges().get(upgrade);
         if (range != null && range.known() && range.min() > 0) label.append(", ").append(name).append(' ').append(digits(range));
      } else {
         Integer level = estimate.defenses().get(upgrade);
         if (level != null && level > 0) label.append(", ").append(name).append(' ').append(level);
      }
   }

   private static String digits(StockEvidence.Bounds b) {
      return b.min() == b.max() ? b.min() + "" : b.min() + "–" + b.max();
   }

   private static String interval(double lo, double hi) {
      String a = number(lo);
      String b = number(hi);
      return a.equals(b) ? a : a + " - " + b;
   }

   static String dpsInterval(double low, double high) {
      String a = dpsNumber(low);
      String b = dpsNumber(high);
      return a.equals(b) ? a : a + " - " + b;
   }

   private static String dpsNumber(double value) {
      return Double.isFinite(value) && value >= 1_000_000.0
         ? String.format(Locale.ROOT, "%.2fM", value / 1_000_000.0)
         : number(value);
   }

   private static String preciseInterval(double lo, double hi, String format) {
      String a = String.format(Locale.ROOT, format, lo);
      String b = String.format(Locale.ROOT, format, hi);
      return a.equals(b) ? a : a + " - " + b;
   }

   private static String rangedLevel(DefenseEstimate e, TerritoryUpgrade upgrade) {
      StockEvidence.Bounds range = e.ranges().get(upgrade);
      return range == null || !range.known() ? "?" : digits(range);
   }

   private static List<TerritoryHoverStats.Row> ranged(TerritoryInfo info, DefenseEstimate e) {
      EnumMap<TerritoryUpgrade, Integer> low = new EnumMap<>(TerritoryUpgrade.class);
      EnumMap<TerritoryUpgrade, Integer> high = new EnumMap<>(TerritoryUpgrade.class);
      for (TerritoryUpgrade k : CORE) {
         StockEvidence.Bounds range = e.ranges().get(k);
         if (range != null && range.known()) {
            low.put(k, range.min());
            high.put(k, range.max());
         }
      }

      TowerLinks links = TerritoryUtils.towerLinks(info);
      TerritoryCombatStats a = TerritoryUtils.estimateStats(low, links);
      TerritoryCombatStats b = TerritoryUtils.estimateStats(high, links);
      boolean damage = low.containsKey(TerritoryUpgrade.DAMAGE);
      boolean attack = low.containsKey(TerritoryUpgrade.ATTACK);
      boolean health = low.containsKey(TerritoryUpgrade.HEALTH);
      boolean defence = low.containsKey(TerritoryUpgrade.DEFENCE);
      ArrayList<TerritoryHoverStats.Row> rows = new ArrayList<>();
      rows.add(new TerritoryHoverStats.Row("Total Stats:", ChatFormatting.GOLD));
      rows.add(new TerritoryHoverStats.Row(low.size() == CORE.size() ? "Estimated from reserves" : "Partial estimate from reserves", ChatFormatting.GRAY));
      addValues(rows,
         rangedLevel(e, TerritoryUpgrade.DAMAGE), damage ? interval(a.minDamage(), b.maxDamage()) : "—",
         rangedLevel(e, TerritoryUpgrade.ATTACK), attack ? preciseInterval(a.attackSpeed(), b.attackSpeed(), "%.2f") : "—",
         rangedLevel(e, TerritoryUpgrade.HEALTH), health ? interval(a.health(), b.health()) : "—",
         rangedLevel(e, TerritoryUpgrade.DEFENCE), defence ? percentInterval(a.defence(), b.defence()) : "—",
         health && defence ? interval(a.ehp(), b.ehp()) : "—",
         damage && attack ? dpsInterval(a.minDps(), b.maxDps()) : "—");
      addLinks(rows, links, e);
      return rows;
   }

   public static List<String> nativeLines(String name, TerritoryInfo info, DefenseEstimate estimate) {
      ArrayList<String> result = new ArrayList<>();
      result.add("");

      for (TerritoryHoverStats.Row row : rows(info, estimate)) {
         result.add(row.text.isEmpty() ? "" : row.color + row.text);
      }

      result.add("");
      result.add(ChatFormatting.GOLD + "Fastest Queue (est.)");
      result.add(ChatFormatting.GRAY + TerritoryUtils.getQueueEstimateLabel(name));
      return result;
   }

   static List<TerritoryHoverStats.Row> format(Map<TerritoryUpgrade, Integer> levels, TerritoryCombatStats stats, String note) {
      ArrayList<TerritoryHoverStats.Row> result = new ArrayList<>();
      result.add(new TerritoryHoverStats.Row("Total Stats:", ChatFormatting.GOLD));
      result.add(new TerritoryHoverStats.Row(note, ChatFormatting.GRAY));
      boolean damage = stats != null && levels.containsKey(TerritoryUpgrade.DAMAGE);
      boolean attack = stats != null && levels.containsKey(TerritoryUpgrade.ATTACK);
      boolean health = stats != null && levels.containsKey(TerritoryUpgrade.HEALTH);
      boolean defence = stats != null && levels.containsKey(TerritoryUpgrade.DEFENCE);
      addValues(result,
         level(levels, TerritoryUpgrade.DAMAGE), damage ? interval(stats.minDamage(), stats.maxDamage()) : "—",
         level(levels, TerritoryUpgrade.ATTACK), attack ? String.format(Locale.ROOT, "%.2f", stats.attackSpeed()) : "—",
         level(levels, TerritoryUpgrade.HEALTH), health ? number(stats.health()) : "—",
         level(levels, TerritoryUpgrade.DEFENCE), defence ? percent(stats.defence()) : "—",
         health && defence ? number(stats.ehp()) : "—",
         damage && attack ? dpsInterval(stats.minDps(), stats.maxDps()) : "—");
      return result;
   }

   private static void addValues(List<Row> rows,
         String damageLevel, String damage, String attackLevel, String speed,
         String healthLevel, String health, String defenceLevel, String defence, String ehp, String dps) {
      rows.add(new Row(ORE + "(" + damageLevel + ") Damage: " + damage, ChatFormatting.WHITE));
      rows.add(new Row(CROP + "(" + attackLevel + ") Attack Speed: " + speed, ChatFormatting.WHITE));
      rows.add(new Row(WOOD + "(" + healthLevel + ") Health: " + health, ChatFormatting.GOLD));
      rows.add(new Row(FISH + "(" + defenceLevel + ") Defense: " + defence, ChatFormatting.AQUA));
      rows.add(new Row("", ChatFormatting.GRAY));
      rows.add(new Row(WOOD + "EHP: " + ehp, ChatFormatting.GOLD));
      rows.add(new Row(ORE + "DPS: " + dps, ChatFormatting.WHITE));
   }

   private static String percent(double fraction) {
      return String.format(Locale.ROOT, "%.1f", fraction * 100.0).replaceFirst("\\.0$", "") + "%";
   }

   private static String percentInterval(double low, double high) {
      String a = percent(low);
      String b = percent(high);
      return a.equals(b) ? a : a + " - " + b;
   }

   private static String level(Map<TerritoryUpgrade, Integer> levels, TerritoryUpgrade key) {
      Integer value = levels.get(key);
      return value == null ? "?" : value.toString();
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
