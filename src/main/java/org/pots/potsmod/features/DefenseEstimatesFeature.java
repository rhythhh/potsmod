package org.pots.potsmod.features;

import com.wynntils.core.components.Models;
import com.wynntils.models.territories.TerritoryInfo;
import com.wynntils.models.territories.type.GuildResource;
import com.wynntils.models.territories.type.GuildResourceValues;
import com.wynntils.models.territories.type.TerritoryUpgrade;
import com.wynntils.services.map.pois.TerritoryPoi;
import com.wynntils.utils.type.CappedValue;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import org.pots.potsmod.PotsmodClient;
import org.pots.potsmod.eventbus.REventBus;
import org.pots.potsmod.eventbus.Subscribe;
import org.pots.potsmod.features.economysandbox.LiveImportObservations;
import org.pots.potsmod.features.territorymap.TerritoryHoverStats;
import org.pots.potsmod.managers.FeatureManager;
import org.pots.potsmod.models.defense.DefenseEstimate;
import org.pots.potsmod.models.events.GuildMapResourcesUpdateEvent;
import org.pots.potsmod.models.events.GuildMapUpdateEvent;
import org.pots.potsmod.models.events.TerritoryTooltipHeightEvent;
import org.pots.potsmod.models.events.TerritoryTooltipRenderEvent;
import org.pots.potsmod.render.Render2D;
import org.pots.potsmod.util.DefenseEstimateUtils;
import org.pots.potsmod.util.TerritoryUtils;

public class DefenseEstimatesFeature extends Feature {
   private final Map<String, DefenseEstimatesFeature.Cached> estimateCache = new ConcurrentHashMap<>(16);
   private int lastCachedMapTick = -1;

   private static int coverage(TerritoryInfo row) {
      if (row != null && row.getGuildInfo() != null && row.getDefences() != null && row.getDefences() != GuildResourceValues.NONE) {
         int materials = 0;

         for (GuildResource resource : GuildResource.values()) {
            CappedValue v = row.getStorage(resource);
            boolean ok = v != null && v.max() > 0 && v.current() >= 0 && v.current() <= v.max();
            if (resource == GuildResource.EMERALD && !ok) {
               return -1;
            }

            if (resource.isMaterialResource() && ok) {
               materials++;
            }
         }

         return materials;
      } else {
         return -1;
      }
   }

   private static boolean compatible(TerritoryInfo a, TerritoryInfo b) {
      return a == null
         || b != null
            && a.getGuildInfo() != null
            && b.getGuildInfo() != null
            && Objects.equals(a.getGuild(), b.getGuild())
            && (a.getAcquired() == null || b.getAcquired() == null || a.getAcquired().equals(b.getAcquired()));
   }

   public TerritoryInfo sourceFor(String name, TerritoryInfo visible) {
      if (name != null && !name.isBlank()) {
         TerritoryInfo api = Models.Territory.getApiTerritoryInfo(name);
         TerritoryInfo selected = TerritoryUtils.territoryInfo(name);
         TerritoryApiFeature feed = FeatureManager.getTerritoryApiFeature();
         TerritoryInfo supplemental = feed == null ? null : feed.freshRow(name);
         TerritoryInfo most = null;
         int best = -1;

         for (TerritoryInfo candidate : new TerritoryInfo[]{selected, api, supplemental, visible}) {
            if (compatible(visible, candidate) && compatible(api, candidate)) {
               int n = coverage(candidate);
               if (n == 4) {
                  return candidate;
               }

               if (n >= 2 && n > best) {
                  most = candidate;
                  best = n;
               }
            }
         }

         if (most != null) {
            return most;
         } else {
            return visible != null ? visible : selected;
         }
      } else {
         return null;
      }
   }

   public DefenseEstimate estimate(String territoryName, TerritoryInfo territoryInfo) {
      territoryInfo = this.sourceFor(territoryName, territoryInfo);
      if (territoryInfo != null && compatible(Models.Territory.getApiTerritoryInfo(territoryName), territoryInfo)) {
         if (!territoryInfo.isHeadquarters()) {
            Map<TerritoryUpgrade, Integer> observed = LiveImportObservations.getFreshObservedUpgrades(territoryName, territoryInfo);
            if (!observed.isEmpty()) {
               return new DefenseEstimate(observed, List.of("Observed in guild management"));
            }
         }

         int currentMapTick = TerritoryUtils.getMapTick();
         if (currentMapTick != this.lastCachedMapTick) {
            this.estimateCache.clear();
            this.lastCachedMapTick = currentMapTick;
         }

         DefenseEstimatesFeature.Cached cached = this.estimateCache.get(territoryName);
         if (cached == null || cached.source() != territoryInfo || cached.estimate() == DefenseEstimate.EMPTY && System.nanoTime() - cached.at() >= 2000000000L
            )
          {
            DefenseEstimate estimate = DefenseEstimateUtils.estimate(territoryName, territoryInfo);
            this.estimateCache.put(territoryName, new DefenseEstimatesFeature.Cached(territoryInfo, estimate, System.nanoTime()));
            return estimate;
         } else {
            return cached.estimate();
         }
      } else {
         return DefenseEstimate.EMPTY;
      }
   }

   @Subscribe
   public void renderTooltip(TerritoryTooltipRenderEvent event) {
      for (String line : this.tooltipLines(event.territoryPoi())) {
         Render2D.tooltipLine(event.guiGraphics(), event.xOffset(), event.renderYOffset(), line);
      }
   }

   @Subscribe
   public void increaseTooltipHeight(TerritoryTooltipHeightEvent event) {
      try {
         event.addHeight((float)this.tooltipLineCount(event.getTerritoryPoi()) * 10.0F);
      } catch (RuntimeException var3) {
         PotsmodClient.LOGGER.warn("Failed to calculate defense estimate tooltip height", var3);
      }
   }

   private List<String> tooltipLines(TerritoryPoi territoryPoi) {
      String name = territoryPoi.getName();
      TerritoryInfo source = this.sourceFor(name, territoryPoi.getTerritoryInfo());
      return TerritoryHoverStats.nativeLines(name, source, this.estimate(name, source));
   }

   private int tooltipLineCount(TerritoryPoi territoryPoi) {
      return this.tooltipLines(territoryPoi).size();
   }

   @Override
   public void init() {
      this.estimateCache.clear();
      REventBus.subscribe(this);
   }

   public void clearCache() {
      this.estimateCache.clear();
   }

   @Subscribe
   public void onTerritoryChanged(GuildMapUpdateEvent event) {
      this.clearCache();
   }

   @Subscribe
   public void onGuildMapResourcesUpdate(GuildMapResourcesUpdateEvent event) {
      this.clearCache();
   }

   private static record Cached(TerritoryInfo source, DefenseEstimate estimate, long at) {
   }
}
