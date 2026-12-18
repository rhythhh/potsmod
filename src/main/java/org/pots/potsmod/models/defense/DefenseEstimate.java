package org.pots.potsmod.models.defense;

import com.wynntils.models.territories.type.TerritoryUpgrade;
import java.util.List;
import java.util.Map;

public record DefenseEstimate(Map<TerritoryUpgrade, Integer> defenses, List<String> stats, Map<TerritoryUpgrade, StockEvidence.Bounds> ranges) {
   public static final Map<TerritoryUpgrade, Integer> HQ_LEVELS = Map.of(
      TerritoryUpgrade.DAMAGE,
      11,
      TerritoryUpgrade.ATTACK,
      11,
      TerritoryUpgrade.HEALTH,
      11,
      TerritoryUpgrade.DEFENCE,
      11,
      TerritoryUpgrade.TOWER_AURA,
      3,
      TerritoryUpgrade.TOWER_VOLLEY,
      3,
      TerritoryUpgrade.TOWER_MULTI_ATTACKS,
      1
   );
   public static final DefenseEstimate EMPTY = new DefenseEstimate(Map.of(), List.of());

   public DefenseEstimate(Map<TerritoryUpgrade, Integer> defenses, List<String> stats) {
      this(defenses, stats, Map.of());
   }

   public boolean ranged() {
      return !this.ranges.isEmpty();
   }
}
