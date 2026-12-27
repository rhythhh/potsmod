package org.pots.potsmod.features.economysandbox;

import com.wynntils.models.territories.type.GuildResource;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import lombok.Generated;
import org.pots.potsmod.managers.TerritoryBaseManager;
import org.pots.potsmod.models.records.TerritoryBase;

public class EconomySandboxState {
   private final Map<String, EconomyTerritoryState> addedTerritories = new LinkedHashMap<>();
   private final Set<String> selectedTerritories = new LinkedHashSet<>();
   private final Map<GuildResource, Integer> tributes = new EnumMap<>(GuildResource.class);
   private EconomySandboxData.TreasuryTier defaultTreasury = EconomySandboxData.TreasuryTier.VERY_LOW;
   private String hqTerritory = null;
   private transient Map<String, Integer> hqDistanceCache = new HashMap<>();
   private transient boolean distanceCacheDirty = true;

   public EconomySandboxState() {
      for (GuildResource resource : GuildResource.values()) {
         this.tributes.put(resource, 0);
      }
   }

   public void clearAll() {
      this.addedTerritories.clear();
      this.selectedTerritories.clear();
      this.hqTerritory = null;
      this.defaultTreasury = EconomySandboxData.TreasuryTier.VERY_LOW;

      for (GuildResource resource : GuildResource.values()) {
         this.tributes.put(resource, 0);
      }

      this.invalidateDistanceCache();
   }

   public boolean isAdded(String territoryName) {
      return this.addedTerritories.containsKey(territoryName);
   }

   public EconomyTerritoryState getTerritory(String territoryName) {
      return this.addedTerritories.get(territoryName);
   }

   public Map<String, EconomyTerritoryState> getTerritories() {
      return this.addedTerritories;
   }

   public EconomyTerritoryState addTerritory(String territoryName) {
      if (!this.addedTerritories.containsKey(territoryName)) {
         EconomyTerritoryState state = new EconomyTerritoryState(territoryName);
         this.addedTerritories.put(territoryName, state);
         this.invalidateDistanceCache();
         return state;
      } else {
         return this.addedTerritories.get(territoryName);
      }
   }

   public void removeTerritory(String territoryName) {
      EconomyTerritoryState removed = this.addedTerritories.remove(territoryName);
      if (removed != null) {
         this.selectedTerritories.remove(territoryName);
         if (territoryName.equals(this.hqTerritory)) {
            this.hqTerritory = null;
         }

         this.invalidateDistanceCache();
      }
   }

   public void toggleHq(String territoryName) {
      if (territoryName != null && this.addedTerritories.containsKey(territoryName)) {
         if (territoryName.equals(this.hqTerritory)) {
            EconomyTerritoryState current = this.addedTerritories.get(territoryName);
            if (current != null) {
               current.setHq(false);
            }

            this.hqTerritory = null;
         } else {
            if (this.hqTerritory != null && this.addedTerritories.containsKey(this.hqTerritory)) {
               this.addedTerritories.get(this.hqTerritory).setHq(false);
            }

            this.hqTerritory = territoryName;
            this.addedTerritories.get(territoryName).setHq(true);
         }

         this.invalidateDistanceCache();
      }
   }

   public void setHqTerritory(String territoryName) {
      if (this.hqTerritory != null && this.addedTerritories.containsKey(this.hqTerritory)) {
         this.addedTerritories.get(this.hqTerritory).setHq(false);
      }

      this.hqTerritory = territoryName;
      if (territoryName != null && this.addedTerritories.containsKey(territoryName)) {
         this.addedTerritories.get(territoryName).setHq(true);
      }

      this.invalidateDistanceCache();
   }

   public void invalidateDistanceCache() {
      this.distanceCacheDirty = true;
   }

   public int getHqDistance(String territoryName) {
      if (this.distanceCacheDirty) {
         this.recalculateHqDistances();
      }

      return this.hqDistanceCache.getOrDefault(territoryName, -1);
   }

   private void recalculateHqDistances() {
      this.hqDistanceCache.clear();
      this.distanceCacheDirty = false;
      if (this.hqTerritory != null && this.addedTerritories.containsKey(this.hqTerritory)) {
         Queue<String> queue = new ArrayDeque<>();
         queue.add(this.hqTerritory);
         this.hqDistanceCache.put(this.hqTerritory, 0);

         while (!queue.isEmpty()) {
            String current = queue.poll();
            int currentDist = this.hqDistanceCache.get(current);
            TerritoryBase base = TerritoryBaseManager.getTerritory(current);
            if (base != null && base.connections() != null) {
               for (String neighbor : base.connections()) {
                  if (this.addedTerritories.containsKey(neighbor) && !this.hqDistanceCache.containsKey(neighbor)) {
                     this.hqDistanceCache.put(neighbor, currentDist + 1);
                     queue.add(neighbor);
                  }
               }
            }
         }
      }
   }

   public double getTreasuryBonus(String territoryName) {
      EconomyTerritoryState terr = this.addedTerritories.get(territoryName);
      if (terr == null) {
         return 0.0;
      } else {
         EconomySandboxData.TreasuryTier tier = terr.getTreasury() != null ? terr.getTreasury() : this.defaultTreasury;
         int hops = this.getHqDistance(territoryName);
         double distMod = EconomySandboxData.getTreasuryDistanceModifier(hops);
         return tier.getRate() * distMod;
      }
   }

   public int getTerritoryProduction(String territoryName, GuildResource resource) {
      Integer observed = ObservedProduction.value(this, territoryName, resource);
      if(observed!=null)return observed;
      EconomyTerritoryState terr = this.addedTerritories.get(territoryName);
      if (terr == null) {
         return 0;
      } else {
         TerritoryBase base = TerritoryBaseManager.getTerritory(territoryName);
         if (base == null) {
            return 0;
         } else {
            int baseProd = base.getProduction(resource);
            if (baseProd <= 0) {
               return 0;
            } else {
               double treasuryBonus = this.getTreasuryBonus(territoryName);
               if (resource == GuildResource.EMERALD) {
                  double effEm = EconomySandboxData.EMERALD_MODIFIERS.get(terr.getUpgradeLevel(EconomySandboxData.SandboxUpgrade.EFFICIENT_EMERALDS));
                  double rateEm = EconomySandboxData.RATE_MODIFIERS.get(terr.getUpgradeLevel(EconomySandboxData.SandboxUpgrade.EMERALD_RATE));
                  return (int)Math.round((double)baseProd * (1.0 + treasuryBonus) * effEm * rateEm);
               } else {
                  double effRes = EconomySandboxData.RESOURCE_MODIFIERS.get(terr.getUpgradeLevel(EconomySandboxData.SandboxUpgrade.EFFICIENT_RESOURCES));
                  double rateRes = EconomySandboxData.RATE_MODIFIERS.get(terr.getUpgradeLevel(EconomySandboxData.SandboxUpgrade.RESOURCE_RATE));
                  return (int)Math.round((double)baseProd * (1.0 + treasuryBonus) * effRes * rateRes);
               }
            }
         }
      }
   }

   public int getTerritoryStorageCap(String territoryName, GuildResource resource) {
      EconomyTerritoryState terr = this.addedTerritories.get(territoryName);
      if (terr == null) {
         return 0;
      } else {
         boolean isHq = terr.isHq();
         return resource == GuildResource.EMERALD
            ? EconomySandboxData.getEmeraldStorageCap(terr.getUpgradeLevel(EconomySandboxData.SandboxUpgrade.EMERALD_STORAGE), isHq)
            : EconomySandboxData.getResourceStorageCap(terr.getUpgradeLevel(EconomySandboxData.SandboxUpgrade.RESOURCE_STORAGE), isHq);
      }
   }

   public long getTerritoryUsage(String territoryName, GuildResource resource) {
      EconomyTerritoryState terr = this.addedTerritories.get(territoryName);
      if (terr == null) {
         return 0L;
      } else {
         long sum = 0L;

         for (EconomySandboxData.SandboxUpgrade upgrade : EconomySandboxData.SandboxUpgrade.values()) {
            if (upgrade.getCostResource() == resource) {
               sum += upgrade.getCost(terr.getUpgradeLevel(upgrade));
            }
         }

         return sum;
      }
   }

   public int getOverallProduction(GuildResource resource) {
      int sum = 0;

      for (String terrName : this.addedTerritories.keySet()) {
         sum += this.getTerritoryProduction(terrName, resource);
      }

      int tribute = this.tributes.getOrDefault(resource, 0);
      if (tribute > 0) {
         sum += tribute;
      }

      return sum;
   }

   public int getOverallStorageMax(GuildResource resource) {
      int sum = 0;

      for (String terrName : this.addedTerritories.keySet()) {
         sum += this.getTerritoryStorageCap(terrName, resource);
      }

      return sum;
   }

   public long getOverallUsage(GuildResource resource) {
      long sum = 0L;

      for (String terrName : this.addedTerritories.keySet()) {
         sum += this.getTerritoryUsage(terrName, resource);
      }

      int tribute = this.tributes.getOrDefault(resource, 0);
      if (tribute < 0) {
         sum += (long)(-tribute);
      }

      return sum;
   }

   public long getOverallDelta(GuildResource resource) {
      return (long)this.getOverallProduction(resource) - this.getOverallUsage(resource);
   }

   public void selectAll() {
      this.selectedTerritories.clear();
      this.selectedTerritories.addAll(this.addedTerritories.keySet());
   }

   public void selectNone() {
      this.selectedTerritories.clear();
   }

   public void removeSelected() {
      for (String name : new ArrayList<>(this.selectedTerritories)) {
         this.removeTerritory(name);
      }

      this.selectedTerritories.clear();
   }

   public void resetSelected() {
      for (String name : this.selectedTerritories) {
         EconomyTerritoryState terr = this.addedTerritories.get(name);
         if (terr != null) {
            terr.resetUpgrades();
            terr.setTreasury(null);
            if (terr.isHq()) {
               terr.setHq(false);
               this.hqTerritory = null;
            }
         }
      }

      this.invalidateDistanceCache();
   }

   public void applyBestStoragesForSelected() {
      for (String name : this.selectedTerritories) {
         EconomyTerritoryState terr = this.addedTerritories.get(name);
         if (terr != null) {
            boolean isHq = terr.isHq();
            long minEms = Math.round(
               (double)(this.getTerritoryUsage(name, GuildResource.EMERALD) + (long)this.getTerritoryProduction(name, GuildResource.EMERALD)) / 60.0
            );
            int bestEmLevel = 0;

            for (int lvl = 0; lvl <= EconomySandboxData.SandboxUpgrade.EMERALD_STORAGE.getMaxLevel(); bestEmLevel = lvl++) {
               if ((long)EconomySandboxData.getEmeraldStorageCap(lvl, isHq) >= minEms) {
                  bestEmLevel = lvl;
                  break;
               }
            }

            terr.setUpgradeLevel(EconomySandboxData.SandboxUpgrade.EMERALD_STORAGE, bestEmLevel);
            long minRes = 0L;

            for (GuildResource res : GuildResource.values()) {
               if (res != GuildResource.EMERALD) {
                  long needed = Math.round((double)(this.getTerritoryUsage(name, res) + (long)this.getTerritoryProduction(name, res)) / 60.0);
                  minRes = Math.max(minRes, needed);
               }
            }

            int bestResLevel = 0;

            for (int lvlx = 0; lvlx <= EconomySandboxData.SandboxUpgrade.RESOURCE_STORAGE.getMaxLevel(); bestResLevel = lvlx++) {
               if ((long)EconomySandboxData.getResourceStorageCap(lvlx, isHq) >= minRes) {
                  bestResLevel = lvlx;
                  break;
               }
            }

            terr.setUpgradeLevel(EconomySandboxData.SandboxUpgrade.RESOURCE_STORAGE, bestResLevel);
         }
      }
   }

   public int getLowestUpgradeLevelForSelected(EconomySandboxData.SandboxUpgrade upgrade) {
      if (this.selectedTerritories.isEmpty()) {
         return 0;
      } else {
         int min = Integer.MAX_VALUE;

         for (String name : this.selectedTerritories) {
            EconomyTerritoryState state = this.addedTerritories.get(name);
            if (state != null) {
               min = Math.min(min, state.getUpgradeLevel(upgrade));
            }
         }

         return min == Integer.MAX_VALUE ? 0 : min;
      }
   }

   public void setUpgradeLevelForSelected(EconomySandboxData.SandboxUpgrade upgrade, int level) {
      for (String name : this.selectedTerritories) {
         EconomyTerritoryState state = this.addedTerritories.get(name);
         if (state != null) {
            state.setUpgradeLevel(upgrade, level);
         }
      }
   }

   public void modifyUpgradeLevelForSelected(EconomySandboxData.SandboxUpgrade upgrade, int delta) {
      int baseLevel = this.getLowestUpgradeLevelForSelected(upgrade);
      int newLevel = Math.clamp((long)(baseLevel + delta), 0, upgrade.getMaxLevel());
      this.setUpgradeLevelForSelected(upgrade, newLevel);
   }

   @Generated
   public Map<String, EconomyTerritoryState> getAddedTerritories() {
      return this.addedTerritories;
   }

   @Generated
   public Set<String> getSelectedTerritories() {
      return this.selectedTerritories;
   }

   @Generated
   public Map<GuildResource, Integer> getTributes() {
      return this.tributes;
   }

   @Generated
   public EconomySandboxData.TreasuryTier getDefaultTreasury() {
      return this.defaultTreasury;
   }

   @Generated
   public String getHqTerritory() {
      return this.hqTerritory;
   }

   @Generated
   public Map<String, Integer> getHqDistanceCache() {
      return this.hqDistanceCache;
   }

   @Generated
   public boolean isDistanceCacheDirty() {
      return this.distanceCacheDirty;
   }

   @Generated
   public void setDefaultTreasury(EconomySandboxData.TreasuryTier defaultTreasury) {
      this.defaultTreasury = defaultTreasury;
   }

   @Generated
   public void setHqDistanceCache(Map<String, Integer> hqDistanceCache) {
      this.hqDistanceCache = hqDistanceCache;
   }

   @Generated
   public void setDistanceCacheDirty(boolean distanceCacheDirty) {
      this.distanceCacheDirty = distanceCacheDirty;
   }
}
