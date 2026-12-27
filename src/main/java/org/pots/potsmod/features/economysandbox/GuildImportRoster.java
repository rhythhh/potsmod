package org.pots.potsmod.features.economysandbox;

import com.wynntils.models.territories.type.TerritoryUpgrade;
import java.util.Collection;
import java.util.Map.Entry;
import org.pots.potsmod.managers.TerritoryBaseManager;

final class GuildImportRoster {
   static EconomySandboxState stage(Collection<ImportRow> items, EconomySandboxState previous) {
      if (items.isEmpty()) {
         throw new IllegalArgumentException("The territory list is empty");
      } else {
         EconomySandboxState fresh = new EconomySandboxState();
         fresh.getTributes().putAll(previous.getTributes());
         fresh.setDefaultTreasury(previous.getDefaultTreasury());
         String hq = null;

         for (ImportRow row : items) {
            String name = TerritoryBaseManager.canonicalName(row.name());
            if (name == null || fresh.isAdded(name)) {
               throw new IllegalArgumentException("Duplicate or unknown territory in guild roster: " + row.name());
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

         // If the server replaces the text HQ marker with a rendered icon,
         // the exact API roster or the known capacity table supplies HQ first.
         // A lone observed marker is usable only when no other HQ evidence
         // and no contradictory normal capacity is available.
         if(hq==null){
            var marked=items.stream().filter(ImportRow::glyphMarker).toList();
            if(marked.size()==1){
               ImportRow candidate=marked.getFirst();
               boolean normal=candidate.storage().entrySet().stream().anyMatch(x->ImportRow.storageLevel(x.getKey(),x.getValue().limit(),false)>=0);
               if(!normal)hq=TerritoryBaseManager.canonicalName(candidate.name());
            }
         }
         fresh.setHqTerritory(hq);
         // A displayed cap identifies its storage upgrade exactly, if the
         // tooltip did not also state that level. Explicit levels win.
         for(ImportRow row:items){
            var out=fresh.getTerritory(TerritoryBaseManager.canonicalName(row.name()));
            if(out==null)continue;
            for(var item:row.storage().entrySet()){
               boolean em=item.getKey()==com.wynntils.models.territories.type.GuildResource.EMERALD;
               var up=em?TerritoryUpgrade.EMERALD_STORAGE:TerritoryUpgrade.RESOURCE_STORAGE;
               int level=ImportRow.storageLevel(item.getKey(),item.getValue().limit(),out.isHq());
               if(level>=0&&!row.upgrades().containsKey(up))out.setUpgradeLevel(EconomySandboxData.SandboxUpgrade.valueOf(up.name()),level);
            }
         }

         for (ImportRow row : items) {
            String namex = TerritoryBaseManager.canonicalName(row.name());
            EconomySandboxData.TreasuryTier tier = null;
            // The management menu is the observation. Do not overwrite it
            // with an unrelated API refresh, or guess a tier from an ambiguous
            // rate (for example 0% on an unconnected territory).
            int hops = fresh.getHqDistance(namex);
            double distance = EconomySandboxData.getTreasuryDistanceModifier(hops);
            if (hops >= 0 && distance > 0.0 && row.treasuryBonus() >= 0.0f) {
               for (EconomySandboxData.TreasuryTier candidate : EconomySandboxData.TreasuryTier.values()) {
                  if (Math.abs(candidate.getRate() * 100.0 * distance - row.treasuryBonus()) < 0.06) {
                     if (tier != null) {
                        tier = null;
                        break;
                     }
                     tier = candidate;
                  }
               }
            }

            fresh.getTerritory(namex).setTreasury(tier);
         }

         for(ImportRow row:items){
            String name=TerritoryBaseManager.canonicalName(row.name());
            ObservedProduction.capture(fresh,fresh.getTerritory(name),row.production());
            ObservedProduction.captureStorage(fresh,fresh.getTerritory(name),row.storage());
         }
         return fresh;
      }
   }
}
