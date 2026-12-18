package org.pots.potsmod.functions;

import com.wynntils.core.components.Models;
import com.wynntils.core.consumers.functions.arguments.FunctionArguments;
import com.wynntils.services.map.pois.TerritoryPoi;
import java.util.Optional;
import org.pots.potsmod.managers.FeatureManager;
import org.pots.potsmod.mixin.wynntils.TerritoryModelAccessor;
import org.pots.potsmod.util.TerritoryUtils;

public final class WarFunctions {
   public static class HqTimerFunction extends RFunction<String> {
      public String getValue(FunctionArguments arguments) {
         Optional<String> hq = TerritoryUtils.getHQ(Models.Guild.getGuildName());
         if (hq.isEmpty()) {
            return "";
         } else {
            TerritoryPoi poi = ((TerritoryModelAccessor)(Object)Models.Territory).getTerritoryPoiMap().get(hq.get());
            return poi.getTerritoryInfo().getReadableRelativeTimeAcquired();
         }
      }
   }

   public static class ResTickFunction extends RFunction<Integer> {
      public Integer getValue(FunctionArguments arguments) {
         return FeatureManager.getResTickFeature().getSecondsUntilResTick();
      }
   }
}
