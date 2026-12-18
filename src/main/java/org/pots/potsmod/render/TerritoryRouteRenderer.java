package org.pots.potsmod.render;

import com.wynntils.core.components.Models;
import com.wynntils.services.map.pois.TerritoryPoi;
import com.wynntils.utils.colors.CustomColor;
import com.wynntils.utils.render.MapRenderer;
import com.wynntils.utils.render.RenderUtils;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Vector2f;
import org.joml.Vector2fc;
import org.pots.potsmod.mixin.wynntils.TerritoryModelAccessor;
import org.pots.potsmod.models.events.HoveredTerritoryInfoRenderEvent;

public final class TerritoryRouteRenderer {
   private static final float MIN_SEGMENT_LENGTH_SQUARED = 1.0E-4F;
   private static final float ROUTE_SAMPLE_LENGTH = 6.0F;
   private static final float MIN_CORNER_RADIUS = 10.0F;
   private static final float CORNER_RIBBON_RADIUS_MULTIPLIER = 1.25F;
   private static final float CORNER_SAMPLE_LENGTH = 3.0F;
   private static final float MAX_CORNER_SEGMENT_FRACTION = 0.45F;
   private static final float ENDPOINT_JOIN_LENGTH = 14.0F;
   private static final long ANIMATION_RESET_GAP_NANOS = Duration.ofMillis(500L).toNanos();
   private static final double NANOS_PER_SECOND = (double)Duration.ofSeconds(1L).toNanos();
   private String animatedTerritory;
   private long animationStartNanos;
   private long lastRenderNanos;

   public void render(
      HoveredTerritoryInfoRenderEvent event,
      String territoryName,
      List<String> headquartersToTerritory,
      TerritoryRouteStyle headquartersToTerritoryStyle,
      List<String> territoryToHeadquarters,
      TerritoryRouteStyle territoryToHeadquartersStyle
   ) {
      double elapsedSeconds = this.animationElapsedSeconds(territoryName);
      this.renderRoute(event, headquartersToTerritory, headquartersToTerritoryStyle, elapsedSeconds);
      this.renderRoute(event, territoryToHeadquarters, territoryToHeadquartersStyle, elapsedSeconds);
   }

   private double animationElapsedSeconds(String territoryName) {
      long now = System.nanoTime();
      if (!Objects.equals(this.animatedTerritory, territoryName) || now - this.lastRenderNanos > ANIMATION_RESET_GAP_NANOS) {
         this.animatedTerritory = territoryName;
         this.animationStartNanos = now;
      }

      this.lastRenderNanos = now;
      return (double)(now - this.animationStartNanos) / NANOS_PER_SECOND;
   }

   private void renderRoute(HoveredTerritoryInfoRenderEvent event, List<String> territoryNames, TerritoryRouteStyle style, double elapsedSeconds) {
      if (style.enabled() && territoryNames.size() >= 2) {
         List<Vector2f> points = this.buildRoute(event, territoryNames, style);
         if (points.size() >= 2) {
            float spacing = this.fittedSpacing(points, style.dotSpacing());
            float phase = this.animationPhase(elapsedSeconds, style, spacing);
            if (!Render2D.shaderRoute(event.guiGraphics(), points, style, phase, spacing)) {
               this.renderFallback(event.guiGraphics(), points, style);
            }
         }
      }
   }

   private List<Vector2f> buildRoute(HoveredTerritoryInfoRenderEvent event, List<String> territoryNames, TerritoryRouteStyle style) {
      List<Vector2f> mapPoints = new ArrayList<>(territoryNames.size());

      for (String territoryName : territoryNames) {
         TerritoryPoi poi = ((TerritoryModelAccessor)(Object)Models.Territory).getTerritoryPoiMap().get(territoryName);
         if (poi == null) {
            return List.of();
         }

         mapPoints.add(
            new Vector2f(
               MapRenderer.getRenderX(poi, event.mapCenterX(), event.centerX(), event.zoomRenderScale()),
               MapRenderer.getRenderZ(poi, event.mapCenterZ(), event.centerZ(), event.zoomRenderScale())
            )
         );
      }

      float cornerRadius = Math.max(10.0F, style.ribbonHalfWidth() * 1.25F);
      return this.removeDuplicatePoints(this.offsetPoints(this.densifyPoints(this.roundCorners(mapPoints, cornerRadius)), style.offset()));
   }

   private List<Vector2f> offsetPoints(List<Vector2f> points, float offset) {
      List<Vector2f> result = new ArrayList<>(points.size());
      float routeLength = this.routeLength(points);
      float routeDistance = 0.0F;

      for (int i = 0; i < points.size(); i++) {
         if (i > 0) {
            routeDistance += points.get(i).distance((Vector2fc)points.get(i - 1));
         }

         Vector2f normal = new Vector2f();
         if (i > 0) {
            this.addSegmentNormal(normal, points.get(i - 1), points.get(i));
         }

         if (i + 1 < points.size()) {
            this.addSegmentNormal(normal, points.get(i), points.get(i + 1));
         }

         if (normal.lengthSquared() > 1.0E-4F) {
            float endpointDistance = Math.min(routeDistance, routeLength - routeDistance);
            normal.normalize(offset * this.smoothstep(endpointDistance / 14.0F));
         }

         result.add(new Vector2f((Vector2fc)points.get(i)).add(normal));
      }

      return result;
   }

   private List<Vector2f> densifyPoints(List<Vector2f> points) {
      if (points.size() < 2) {
         return List.copyOf(points);
      } else {
         List<Vector2f> result = new ArrayList<>();
         result.add(new Vector2f((Vector2fc)points.getFirst()));

         for (int i = 1; i < points.size(); i++) {
            Vector2f start = points.get(i - 1);
            Vector2f end = points.get(i);
            int steps = Math.max(1, (int)Math.ceil((double)(start.distance(end) / 6.0F)));

            for (int step = 1; step <= steps; step++) {
               result.add(new Vector2f(start).lerp(end, (float)step / (float)steps));
            }
         }

         return result;
      }
   }

   private List<Vector2f> roundCorners(List<Vector2f> points, float requestedRadius) {
      if (points.size() < 3) {
         return List.copyOf(points);
      } else {
         List<Vector2f> result = new ArrayList<>();
         result.add(new Vector2f((Vector2fc)points.getFirst()));

         for (int i = 1; i + 1 < points.size(); i++) {
            Vector2f previous = points.get(i - 1);
            Vector2f corner = points.get(i);
            Vector2f next = points.get(i + 1);
            float incomingLength = previous.distance(corner);
            float outgoingLength = corner.distance(next);
            if (!(incomingLength * incomingLength <= 1.0E-4F) && !(outgoingLength * outgoingLength <= 1.0E-4F)) {
               float radius = Math.min(requestedRadius, Math.min(incomingLength, outgoingLength) * 0.45F);
               Vector2f entry = new Vector2f(corner).sub(new Vector2f(corner).sub(previous).normalize(radius));
               Vector2f exit = new Vector2f(corner).add(new Vector2f(next).sub(corner).normalize(radius));
               result.add(entry);
               int steps = Math.max(2, (int)Math.ceil((double)(radius / 3.0F)));

               for (int step = 1; step <= steps; step++) {
                  float progress = (float)step / (float)steps;
                  Vector2f incoming = new Vector2f(entry).lerp(corner, progress);
                  Vector2f outgoing = new Vector2f(corner).lerp(exit, progress);
                  result.add(incoming.lerp(outgoing, progress));
               }
            } else {
               result.add(new Vector2f(corner));
            }
         }

         result.add(new Vector2f((Vector2fc)points.getLast()));
         return result;
      }
   }

   private float fittedSpacing(List<Vector2f> points, float requestedSpacing) {
      float length = this.routeLength(points);
      int lightCount = Math.max(1, Math.round(length / requestedSpacing));
      return length / (float)lightCount;
   }

   private float animationPhase(double elapsedSeconds, TerritoryRouteStyle style, float spacing) {
      double cycle = elapsedSeconds * (double)style.dotSpeed() / (double)style.dotSpacing();
      return (float)((cycle - Math.floor(cycle)) * (double)spacing);
   }

   private float routeLength(List<Vector2f> points) {
      float length = 0.0F;

      for (int i = 1; i < points.size(); i++) {
         length += points.get(i).distance((Vector2fc)points.get(i - 1));
      }

      return length;
   }

   private float smoothstep(float value) {
      float clamped = Math.clamp(value, 0.0F, 1.0F);
      return clamped * clamped * (3.0F - 2.0F * clamped);
   }

   private void addSegmentNormal(Vector2f accumulator, Vector2f start, Vector2f end) {
      float deltaX = end.x - start.x;
      float deltaY = end.y - start.y;
      float lengthSquared = deltaX * deltaX + deltaY * deltaY;
      if (!(lengthSquared <= 1.0E-4F)) {
         float inverseLength = (float)(1.0 / Math.sqrt((double)lengthSquared));
         accumulator.add(-deltaY * inverseLength, deltaX * inverseLength);
      }
   }

   private List<Vector2f> removeDuplicatePoints(List<Vector2f> points) {
      List<Vector2f> result = new ArrayList<>(points.size());

      for (Vector2f point : points) {
         if (result.isEmpty() || result.getLast().distanceSquared(point) > 1.0E-4F) {
            result.add(point);
         }
      }

      return List.copyOf(result);
   }

   private void renderFallback(GuiGraphics guiGraphics, List<Vector2f> points, TerritoryRouteStyle style) {
      CustomColor fallbackColor = CustomColor.fromARGBInt(style.lineArgb());

      for (int i = 1; i < points.size(); i++) {
         Vector2f start = points.get(i - 1);
         Vector2f end = points.get(i);
         RenderUtils.drawLine(guiGraphics, fallbackColor, start.x, start.y, end.x, end.y, style.lineWidth());
      }
   }
}
