package org.pots.potsmod.features;

import com.wynntils.core.components.Models;
import com.wynntils.models.territories.TerritoryInfo;
import com.wynntils.models.territories.type.GuildResource;
import com.wynntils.services.map.pois.TerritoryPoi;
import com.wynntils.utils.type.CappedValue;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import lombok.Generated;
import org.pots.potsmod.eventbus.REventBus;
import org.pots.potsmod.eventbus.Subscribe;
import org.pots.potsmod.managers.FeatureManager;
import org.pots.potsmod.managers.OverlayManager;
import org.pots.potsmod.models.events.GuildMapResourcesUpdateEvent;
import org.pots.potsmod.overlays.ResourceTickOverlay;
import org.pots.potsmod.util.MathUtils;
import org.pots.potsmod.util.TerritoryUtils;

public class ResourceTickFeature extends Feature {
   private static final int RESOURCE_TICK_OFFSET_SECONDS = 2;
   private int currentMapTick = -1;
   private long lastCalcTimeMs = 0L;
   private Instant lastResTick = null;
   private ResourceTickOverlay resTickOverlay;

   public int getCurrentMapTick() {
      long now = System.currentTimeMillis();
      if (this.currentMapTick <= 0 || now - this.lastCalcTimeMs > 2000L) {
         this.currentMapTick = this.calcMapTick();
         this.lastCalcTimeMs = now;
      }

      return this.currentMapTick;
   }

   @Override
   public void init() {
      REventBus.subscribe(this);
      this.resTickOverlay = new ResourceTickOverlay(this::getSecondsUntilResTick);
      OverlayManager.registerOverlay(this.resTickOverlay);
   }

   @Subscribe
   public void onGuildMapResourcesUpdate(GuildMapResourcesUpdateEvent event) {
      Instant territoryLastTick = Instant.ofEpochMilli(FeatureManager.getTerritoryApiFeature().getTerritoryLastTick());
      this.currentMapTick = this.calcMapTick();
      this.lastResTick = this.currentMapTick > 0 && this.currentMapTick < 60 && territoryLastTick.toEpochMilli() > 0L
         ? territoryLastTick.minusSeconds((long)(this.currentMapTick + 2))
         : null;
   }

   private int calcMapTick() {
      TerritoryApiFeature api = FeatureManager.getTerritoryApiFeature();
      Collection<TerritoryInfo> infos = (Collection<TerritoryInfo>)(api == null ? List.of() : api.freshRows());
      if (infos.isEmpty()) {
         infos = Models.Territory.getTerritoryPois().stream().filter(Objects::nonNull).<TerritoryInfo>map(TerritoryPoi::getTerritoryInfo).toList();
      }

      List<Integer> mapTicks = new ArrayList<>();
      Instant oneMinuteAgo = Instant.now().minusSeconds(60L);

      for (TerritoryInfo territoryInfo : infos) {
         if (territoryInfo != null
            && (territoryInfo.getAcquired() == null || !territoryInfo.getAcquired().isAfter(oneMinuteAgo))
            && !territoryInfo.isHeadquarters()) {
            int emeraldGeneration = territoryInfo.getGeneration(GuildResource.EMERALD);
            if (emeraldGeneration >= 250000) {
               boolean hasResourceProductionBuff = false;

               for (GuildResource resource : TerritoryUtils.RESOURCES) {
                  if (resource.isMaterialResource() && territoryInfo.getGeneration(resource) >= 4800) {
                     hasResourceProductionBuff = true;
                     break;
                  }
               }

               if (!hasResourceProductionBuff) {
                  CappedValue emeraldStorage = territoryInfo.getStorage(GuildResource.EMERALD);
                  if (emeraldStorage != null && emeraldStorage.max() >= 6000) {
                     int resourceStorageLevel = TerritoryUtils.getResStorageLevel(territoryInfo);
                     if (resourceStorageLevel >= 1) {
                        int resourceStorageCost = TerritoryUtils.resStorageLevelToCost(resourceStorageLevel);
                        float emeraldsPerMin = (float)(emeraldGeneration - resourceStorageCost) / 60.0F;
                        mapTicks.add(Math.round((float)emeraldStorage.current() / emeraldsPerMin * 60.0F));
                     }
                  }
               }
            }
         }
      }

      return mapTicks.isEmpty() ? -1 : MathUtils.mode(mapTicks);
   }

   public int getSecondsUntilResTick() {
      TerritoryApiFeature feature = FeatureManager.getTerritoryApiFeature();
      long tick = feature == null ? 0L : feature.getTerritoryLastTick();
      long age = System.currentTimeMillis() - tick;
      if (this.lastResTick != null && tick > 0L && age >= -5000L && age <= 120000L) {
         int secondsSinceResTick = (int)Duration.between(this.lastResTick, Instant.now()).getSeconds();
         return 60 - secondsSinceResTick % 60;
      } else {
         return -1;
      }
   }

   @Generated
   public ResourceTickOverlay getResTickOverlay() {
      return this.resTickOverlay;
   }
}
