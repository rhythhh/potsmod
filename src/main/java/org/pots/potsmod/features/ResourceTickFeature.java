package org.pots.potsmod.features;

import com.wynntils.core.components.Models;
import com.wynntils.models.territories.TerritoryInfo;
import com.wynntils.models.territories.type.GuildResource;
import com.wynntils.services.map.pois.TerritoryPoi;
import com.wynntils.utils.type.CappedValue;
import lombok.Getter;
import org.pots.potsmod.eventbus.REventBus;
import org.pots.potsmod.eventbus.Subscribe;
import org.pots.potsmod.managers.FeatureManager;
import org.pots.potsmod.managers.OverlayManager;
import org.pots.potsmod.models.events.GuildMapResourcesUpdateEvent;
import org.pots.potsmod.overlays.ResourceTickOverlay;
import org.pots.potsmod.util.MathUtils;
import org.pots.potsmod.util.TerritoryUtils;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class ResourceTickFeature extends Feature {
    private static final int RESOURCE_TICK_OFFSET_SECONDS = 2;
    @Getter
    private int currentMapTick = -1;
    private long lastCalcTimeMs = 0L;

    public int getCurrentMapTick() {
        long now = System.currentTimeMillis();
        if (currentMapTick <= 0 || now - lastCalcTimeMs > 2000L) {
            currentMapTick = calcMapTick();
            lastCalcTimeMs = now;
        }
        return currentMapTick;
    }
    private Instant lastResTick = null;
    @Getter
    private ResourceTickOverlay resTickOverlay;

    @Override
    public void init() {
        REventBus.subscribe(this);
        resTickOverlay = new ResourceTickOverlay(this::getSecondsUntilResTick);
        OverlayManager.registerOverlay(resTickOverlay);
    }

    @Subscribe
    public void onGuildMapResourcesUpdate(GuildMapResourcesUpdateEvent event) {
        Instant territoryLastTick = Instant.ofEpochMilli(FeatureManager.getTerritoryApiFeature().getTerritoryLastTick());

        currentMapTick = calcMapTick();
        lastResTick = territoryLastTick.minusSeconds(currentMapTick + RESOURCE_TICK_OFFSET_SECONDS);
    }

    private int calcMapTick() {
        java.util.Collection<TerritoryPoi> territoryPois = Models.Territory.getTerritoryPois();
        List<Integer> mapTicks = new ArrayList<>();
        Instant oneMinuteAgo = Instant.now().minusSeconds(60);

        for (TerritoryPoi poi : territoryPois) {
            if (poi == null)
                continue;
            TerritoryInfo territoryInfo = poi.getTerritoryInfo();
            if (territoryInfo == null)
                continue;
            if (territoryInfo.getAcquired() != null && territoryInfo.getAcquired().isAfter(oneMinuteAgo))
                continue;
            if (territoryInfo.isHeadquarters())
                continue;

            int emeraldGeneration = territoryInfo.getGeneration(GuildResource.EMERALD);
            if (emeraldGeneration < 250000)
                continue;

            boolean hasResourceProductionBuff = false;
            for (GuildResource resource : TerritoryUtils.RESOURCES) {
                if (!resource.isMaterialResource())
                    continue;
                if (territoryInfo.getGeneration(resource) >= 4800) {
                    hasResourceProductionBuff = true;
                    break;
                }
            }
            if (hasResourceProductionBuff)
                continue;

            CappedValue emeraldStorage = territoryInfo.getStorage(GuildResource.EMERALD);
            if (emeraldStorage == null || emeraldStorage.max() < 6000)
                continue;
            int resourceStorageLevel = TerritoryUtils.getResStorageLevel(territoryInfo);
            if (resourceStorageLevel < 1)
                continue;

            int resourceStorageCost = TerritoryUtils.resStorageLevelToCost(resourceStorageLevel);
            float emeraldsPerMin = (emeraldGeneration - resourceStorageCost) / 60f;
            mapTicks.add(Math.round((emeraldStorage.current() / emeraldsPerMin) * 60));
        }
        return MathUtils.mode(mapTicks);
    }

    public int getSecondsUntilResTick() {
        if (lastResTick == null)
            return -1;
        int secondsSinceResTick = (int) java.time.Duration.between(lastResTick, Instant.now()).getSeconds();
        return 60 - (secondsSinceResTick % 60);
    }
}
