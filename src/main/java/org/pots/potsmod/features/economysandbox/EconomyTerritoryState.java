package org.pots.potsmod.features.economysandbox;

import java.util.EnumMap;
import java.util.Map;
import lombok.Generated;

public class EconomyTerritoryState {
   private final String name;
   private final Map<EconomySandboxData.SandboxUpgrade, Integer> upgrades = new EnumMap<>(EconomySandboxData.SandboxUpgrade.class);
   private EconomySandboxData.TreasuryTier treasury;
   final Map<com.wynntils.models.territories.type.GuildResource,Integer> seenRates = new EnumMap<>(com.wynntils.models.territories.type.GuildResource.class);
   final Map<com.wynntils.models.territories.type.GuildResource,Double> seenFactors = new EnumMap<>(com.wynntils.models.territories.type.GuildResource.class);
   final Map<com.wynntils.models.territories.type.GuildResource,ImportRow.Storage> seenStorage = new EnumMap<>(com.wynntils.models.territories.type.GuildResource.class);
   final Map<com.wynntils.models.territories.type.GuildResource,Integer> seenStorageBase = new EnumMap<>(com.wynntils.models.territories.type.GuildResource.class);
   private boolean hq;

   public EconomyTerritoryState(String name) {
      this.name = name;
      this.resetUpgrades();
   }

   public EconomyTerritoryState(EconomyTerritoryState other) {
      this.name = other.name;
      this.upgrades.putAll(other.upgrades);
      this.seenRates.putAll(other.seenRates); this.seenFactors.putAll(other.seenFactors);
      this.seenStorage.putAll(other.seenStorage); this.seenStorageBase.putAll(other.seenStorageBase);
      this.treasury = other.treasury;
      this.hq = other.hq;
   }

   public int getUpgradeLevel(EconomySandboxData.SandboxUpgrade upgrade) {
      return this.upgrades.getOrDefault(upgrade, 0);
   }

   public void setUpgradeLevel(EconomySandboxData.SandboxUpgrade upgrade, int level) {
      int clamped = Math.clamp((long)level, 0, upgrade.getMaxLevel());
      this.upgrades.put(upgrade, clamped);
   }

   public void modifyUpgradeLevel(EconomySandboxData.SandboxUpgrade upgrade, int delta) {
      this.setUpgradeLevel(upgrade, this.getUpgradeLevel(upgrade) + delta);
   }

   public void resetUpgrades() {
      for (EconomySandboxData.SandboxUpgrade upgrade : EconomySandboxData.SandboxUpgrade.values()) {
         this.upgrades.put(upgrade, 0);
      }
   }

   public int getDefenseDifficultyTotal() {
      int total = this.getUpgradeLevel(EconomySandboxData.SandboxUpgrade.DAMAGE)
         + this.getUpgradeLevel(EconomySandboxData.SandboxUpgrade.ATTACK)
         + this.getUpgradeLevel(EconomySandboxData.SandboxUpgrade.HEALTH)
         + this.getUpgradeLevel(EconomySandboxData.SandboxUpgrade.DEFENCE)
         + this.getUpgradeLevel(EconomySandboxData.SandboxUpgrade.TOWER_AURA)
         + this.getUpgradeLevel(EconomySandboxData.SandboxUpgrade.TOWER_VOLLEY);
      if (this.getUpgradeLevel(EconomySandboxData.SandboxUpgrade.TOWER_AURA) == 0) {
         total -= 5;
      }

      if (this.getUpgradeLevel(EconomySandboxData.SandboxUpgrade.TOWER_VOLLEY) == 0) {
         total -= 3;
      }

      return total;
   }

   public int getDefenseDifficultyTier() {
      int total = this.getDefenseDifficultyTotal();
      if (total < -2) {
         return 0;
      } else if (total < 11) {
         return 1;
      } else if (total < 23) {
         return 2;
      } else {
         return total < 41 ? 3 : 4;
      }
   }

   public String getDefenseDifficultyName() {
      return switch (this.getDefenseDifficultyTier()) {
         case 0 -> "Very Low";
         case 1 -> "Low";
         case 2 -> "Medium";
         case 3 -> "High";
         default -> "Very High";
      };
   }

   public int getDefenseDifficultyColor() {
      return switch (this.getDefenseDifficultyTier()) {
         case 0 -> -16733696;
         case 1 -> -11141291;
         case 2 -> -171;
         case 3 -> -43691;
         default -> -5636096;
      };
   }

   @Generated
   public String getName() {
      return this.name;
   }

   @Generated
   public Map<EconomySandboxData.SandboxUpgrade, Integer> getUpgrades() {
      return this.upgrades;
   }

   @Generated
   public EconomySandboxData.TreasuryTier getTreasury() {
      return this.treasury;
   }

   @Generated
   public boolean isHq() {
      return this.hq;
   }

   @Generated
   public void setTreasury(EconomySandboxData.TreasuryTier treasury) {
      this.treasury = treasury;
   }

   @Generated
   public void setHq(boolean hq) {
      this.hq = hq;
   }
}
