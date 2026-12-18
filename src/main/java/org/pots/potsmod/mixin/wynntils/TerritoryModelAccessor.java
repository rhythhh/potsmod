package org.pots.potsmod.mixin.wynntils;

import com.wynntils.models.territories.TerritoryModel;
import com.wynntils.services.map.pois.TerritoryPoi;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({TerritoryModel.class})
public interface TerritoryModelAccessor {
   @Accessor("territoryPoiMap")
   Map<String, TerritoryPoi> getTerritoryPoiMap();
}
