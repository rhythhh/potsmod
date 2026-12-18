package org.pots.potsmod.features.economysandbox;

import com.wynntils.core.components.Models;
import com.wynntils.models.territories.TerritoryInfo;
import com.wynntils.models.territories.type.GuildResourceValues;
import com.wynntils.models.territories.type.TerritoryUpgrade;
import java.util.Collection;
import java.util.Map.Entry;

final class GuildImportRoster {
   static EconomySandboxState stage(String guild, Collection<ImportRow> items, EconomySandboxState previous) {
      if (items.isEmpty()) {
         throw new IllegalArgumentException("The territory list is empty");
      } else {
         EconomySandboxState fresh = new EconomySandboxState();
         fresh.getTributes().putAll(previous.getTributes());
         fresh.setDefaultTreasury(previous.getDefaultTreasury());
         String hq = null;

         for (ImportRow row : items) {
            String name = row.name();
            if (name.isEmpty() || fresh.isAdded(name)) {
               throw new IllegalArgumentException("Duplicate or unreadable territory");
            }

            EconomyTerritoryState out = fresh.addTerritory(name);
            if (row.hq()) {
               if (hq != null) {
                  throw new IllegalArgumentException("The list contains two headquarters");
               }

               hq = name;
            }

            for (Entry<TerritoryUpgrade, Integer> entry : row.upgrades().entrySet()) {
               EconomySandboxData.SandboxUpgrade upgrade = EconomySandboxData.SandboxUpgrade.valueOf(entry.getKey().name());
               if (entry.getValue() < 0 || entry.getValue() > upgrade.getMaxLevel()) {
                  throw new IllegalArgumentException("Unrecognised upgrade level");
               }

               out.setUpgradeLevel(upgrade, entry.getValue());
            }
         }

         fresh.setHqTerritory(hq);

         for (ImportRow row : items) {
            String namex = row.name();
            EconomySandboxData.TreasuryTier tier = null;
            TerritoryInfo api = Models.Territory.getApiTerritoryInfo(namex);
            if (api != null
               && api.getGuildInfo() != null
               && guild.equalsIgnoreCase(api.getGuild())
               && api.getTreasury() != null
               && api.getTreasury() != GuildResourceValues.NONE) {
               tier = EconomySandboxData.TreasuryTier.valueOf(api.getTreasury().name());
            }

            if (tier == null) {
               int hops = fresh.getHqDistance(namex);
               double observed = (double)row.treasuryBonus();
               if (observed >= 0.0 && (hops >= 0 || observed == 0.0)) {
                  double distance = EconomySandboxData.getTreasuryDistanceModifier(hops);

                  for (EconomySandboxData.TreasuryTier candidate : EconomySandboxData.TreasuryTier.values()) {
                     if (Math.abs(candidate.getRate() * 100.0 * distance - observed) < 0.06) {
                        tier = candidate;
                     }
                  }
               }
            }

            fresh.getTerritory(namex).setTreasury(tier);
         }

         return fresh;
      }
   }
}
