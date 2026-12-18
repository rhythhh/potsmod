package org.pots.potsmod.mixin.wynntils;

import com.wynntils.screens.maps.AbstractMapScreen;
import com.wynntils.screens.maps.widgets.MapButton;
import com.wynntils.services.map.pois.Poi;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin({AbstractMapScreen.class})
public interface AbstractMapScreenAccessor {
   @Accessor("mapButtons")
   List<MapButton> potsmodMapButtons();

   @Invoker("isMouseOverZoomHandle")
   boolean potsmodOverZoomHandle(double var1, double var3);

   @Accessor("mapCenterX")
   float getMapCenterX();

   @Accessor("mapCenterZ")
   float getMapCenterZ();

   @Accessor("centerX")
   float getCenterX();

   @Accessor("centerZ")
   float getCenterZ();

   @Accessor("zoomRenderScale")
   float getZoomRenderScale();

   @Accessor("hovered")
   Poi getHovered();

   @Accessor("zoomLevel")
   float getZoomLevel();

   @Accessor("mapCenterX")
   void setMapCenterX(float var1);

   @Accessor("mapCenterZ")
   void setMapCenterZ(float var1);

   @Invoker("setZoomLevel")
   void callSetZoomLevel(float var1);

   @Invoker("updateMapCenter")
   void callUpdateMapCenter(float var1, float var2);

   @Invoker("addMapButton")
   void callAddMapButton(MapButton var1);
}
