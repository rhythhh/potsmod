package org.pots.potsmod.models.events;

import com.wynntils.services.map.pois.TerritoryPoi;
import lombok.Generated;
import org.pots.potsmod.eventbus.EventInfo;
import org.pots.potsmod.eventbus.Preference;

@EventInfo(
   preference = Preference.CALLER
)
public class TerritoryTooltipHeightEvent {
   private final TerritoryPoi territoryPoi;
   private float additionalHeight;

   public void addHeight(float height) {
      this.additionalHeight += height;
   }

   @Generated
   public TerritoryPoi getTerritoryPoi() {
      return this.territoryPoi;
   }

   @Generated
   public float getAdditionalHeight() {
      return this.additionalHeight;
   }

   @Generated
   public TerritoryTooltipHeightEvent(TerritoryPoi territoryPoi) {
      this.territoryPoi = territoryPoi;
   }
}
