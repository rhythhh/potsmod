package org.pots.potsmod.gui.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.joml.Vector2f;
import org.joml.Vector2fc;
import org.pots.potsmod.render.TerritoryRouteStyle;

public final class GuiRouteRenderState implements GuiElementRenderState {
   private static final float MAX_CORE_RADIUS = 4.0F;
   private static final float MAX_GLOW_RADIUS = 8.0F;
   private static final float MAX_LIGHT_HALF_LENGTH = 16.0F;
   private static final float CURVATURE_WIDTH_RATIO = 0.85F;
   private static final float MAX_MITER_SCALE = 2.4F;
   private static final float MIN_DIRECTION_LENGTH_SQUARED = 1.0E-4F;
   private static final float MIN_MITER_DENOMINATOR = 0.001F;
   private static final float ROUTE_LENGTH_PACK_SCALE = 10.0F;
   private static final float SPACING_PACK_SCALE = 10.0F;
   private static final int PHASE_BITS = 8;
   private static final int PHASE_STEPS = 256;
   private static final int PHASE_MASK = 255;
   private static final int DOT_RADIUS_BITS = 7;
   private static final int DOT_RADIUS_MASK = 127;
   private static final int SPACING_BITS = 10;
   private static final int SPACING_MASK = 1023;
   private static final int DOT_GLOW_RADIUS_BITS = 5;
   private static final int DOT_GLOW_RADIUS_MASK = 31;
   private static final int OPACITY_BITS = 5;
   private static final int OPACITY_MASK = 31;
   private static final int LIGHT_HALF_LENGTH_MASK = 255;
   private final TextureSetup textureSetup = TextureSetup.noTexture();
   private final Matrix3x2f pose;
   private final List<GuiRouteRenderState.RibbonPoint> points;
   private final float routeLength;
   private final float encodedLineCoreRadius;
   private final float encodedLineGlowRadius;
   private final float lineGlowOpacity;
   private final int lineColor;
   private final int dotColor;
   private final int packedPhaseAndDotRadius;
   private final int packedSpacingAndDotGlowRadius;
   private final int packedOpacities;
   private final int guiWidth;
   private final int guiHeight;
   private final ScreenRectangle bounds;
   private final ScreenRectangle scissorArea;

   public GuiRouteRenderState(
      Matrix3x2fc pose,
      List<Vector2f> routePoints,
      TerritoryRouteStyle style,
      float phase,
      float spacing,
      int guiWidth,
      int guiHeight,
      ScreenRectangle scissorArea
   ) {
      this.pose = new Matrix3x2f(pose);
      int encodedLightHalfLength = encodeBits(style.dotLength() * 0.5F, 16.0F, 255);
      this.lineColor = encodedLightHalfLength << 24 | style.lineColor() & 16777215;
      this.dotColor = style.dotColor() & 16777215;
      this.encodedLineCoreRadius = encodeUnit(style.lineWidth() * 0.5F, 4.0F);
      this.encodedLineGlowRadius = encodeUnit(style.lineGlowRadius(), 8.0F);
      this.lineGlowOpacity = Math.clamp(style.lineGlowOpacity(), 0.0F, 1.0F);
      this.packedPhaseAndDotRadius = packPhaseAndDotRadius(phase, spacing, style);
      this.packedSpacingAndDotGlowRadius = packSpacingAndDotGlowRadius(spacing, style);
      this.packedOpacities = packOpacities(style);
      this.guiWidth = Math.max(1, guiWidth);
      this.guiHeight = Math.max(1, guiHeight);
      this.scissorArea = scissorArea;
      GuiRouteRenderState.RouteGeometry geometry = createGeometry(routePoints, style.ribbonHalfWidth(), style.coreHalfWidth());
      this.points = geometry.points();
      this.routeLength = geometry.length();
      this.bounds = this.calculateBounds(this.points);
   }

   private static float encodeUnit(float value, float maximum) {
      return Math.clamp(value / maximum, 0.0F, 1.0F);
   }

   private static int packPhaseAndDotRadius(float phase, float spacing, TerritoryRouteStyle style) {
      float phaseFraction = phase / Math.max(spacing, 1.0F);
      int encodedPhase = Math.clamp((long)((int)(phaseFraction * 256.0F)), 0, 255);
      int encodedDotRadius = encodeBits(style.dotSize() * 0.5F, 4.0F, 127);
      return encodedPhase | encodedDotRadius << 8;
   }

   private static int packSpacingAndDotGlowRadius(float spacing, TerritoryRouteStyle style) {
      int encodedSpacing = Math.clamp((long)Math.round(spacing * 10.0F), 0, 1023);
      int encodedDotGlowRadius = encodeBits(style.dotGlowRadius(), 8.0F, 31);
      return encodedSpacing | encodedDotGlowRadius << 10;
   }

   private static int packOpacities(TerritoryRouteStyle style) {
      int encodedLineOpacity = encodeBits(style.lineOpacity(), 1.0F, 31);
      int encodedLightOpacity = encodeBits(style.dotOpacity(), 1.0F, 31);
      int encodedLightGlowOpacity = encodeBits(style.dotGlowOpacity(), 1.0F, 31);
      return encodedLineOpacity | encodedLightOpacity << 5 | encodedLightGlowOpacity << 10;
   }

   private static int encodeBits(float value, float maximum, int mask) {
      return Math.clamp((long)Math.round(value / maximum * (float)mask), 0, mask);
   }

   private static GuiRouteRenderState.RouteGeometry createGeometry(List<Vector2f> source, float halfRibbonWidth, float minimumHalfRibbonWidth) {
      if (source.size() < 2) {
         return new GuiRouteRenderState.RouteGeometry(List.of(), 0.0F);
      } else {
         List<Float> distances = new ArrayList<>(source.size());
         distances.add(0.0F);
         float totalLength = 0.0F;

         for (int i = 1; i < source.size(); i++) {
            totalLength += source.get(i).distance((Vector2fc)source.get(i - 1));
            distances.add(totalLength);
         }

         List<GuiRouteRenderState.RibbonPoint> result = new ArrayList<>(source.size());

         for (int i = 0; i < source.size(); i++) {
            Vector2f point = source.get(i);
            Vector2f previousDirection = i > 0 ? direction(source.get(i - 1), point) : null;
            Vector2f nextDirection = i + 1 < source.size() ? direction(point, source.get(i + 1)) : null;
            Vector2f center = new Vector2f(point);
            float routeDistance = distances.get(i);
            float pointHalfRibbonWidth = curvatureLimitedWidth(source, i, halfRibbonWidth, minimumHalfRibbonWidth);
            Vector2f offset;
            if (previousDirection == null) {
               center.sub(new Vector2f(nextDirection).mul(pointHalfRibbonWidth));
               routeDistance -= pointHalfRibbonWidth;
               offset = normal(nextDirection).mul(pointHalfRibbonWidth);
            } else if (nextDirection == null) {
               center.add(new Vector2f(previousDirection).mul(pointHalfRibbonWidth));
               routeDistance += pointHalfRibbonWidth;
               offset = normal(previousDirection).mul(pointHalfRibbonWidth);
            } else {
               Vector2f tangent = new Vector2f(previousDirection).add(nextDirection);
               if (tangent.lengthSquared() < 1.0E-4F) {
                  offset = normal(nextDirection).mul(pointHalfRibbonWidth);
               } else {
                  tangent.normalize();
                  Vector2f miter = normal(tangent);
                  float denominator = miter.dot(normal(nextDirection));
                  float scale = Math.abs(denominator) < 0.001F ? pointHalfRibbonWidth : pointHalfRibbonWidth / denominator;
                  scale = Math.clamp(scale, -pointHalfRibbonWidth * 2.4F, pointHalfRibbonWidth * 2.4F);
                  offset = miter.mul(scale);
               }
            }

            result.add(
               new GuiRouteRenderState.RibbonPoint(new Vector2f(center), new Vector2f(center).add(offset), new Vector2f(center).sub(offset), routeDistance)
            );
         }

         return new GuiRouteRenderState.RouteGeometry(List.copyOf(result), totalLength);
      }
   }

   private static float curvatureLimitedWidth(List<Vector2f> points, int index, float requestedWidth, float minimumWidth) {
      if (index != 0 && index + 1 != points.size()) {
         Vector2f incoming = direction(points.get(index - 1), points.get(index));
         Vector2f outgoing = direction(points.get(index), points.get(index + 1));
         float turnSinHalf = (float)Math.sqrt((double)Math.max(0.0F, (1.0F - Math.clamp(incoming.dot(outgoing), -1.0F, 1.0F)) * 0.5F));
         if (turnSinHalf * turnSinHalf <= 1.0E-4F) {
            return requestedWidth;
         } else {
            float adjacentLength = Math.min(
               points.get(index).distance((Vector2fc)points.get(index - 1)), points.get(index).distance((Vector2fc)points.get(index + 1))
            );
            float curvatureRadius = adjacentLength / (2.0F * turnSinHalf);
            return Math.clamp(curvatureRadius * 0.85F, minimumWidth, requestedWidth);
         }
      } else {
         return requestedWidth;
      }
   }

   private static Vector2f direction(Vector2f start, Vector2f end) {
      Vector2f result = new Vector2f(end).sub(start);
      return result.lengthSquared() < 1.0E-4F ? new Vector2f(1.0F, 0.0F) : result.normalize();
   }

   private static Vector2f normal(Vector2f direction) {
      return new Vector2f(-direction.y, direction.x);
   }

   private ScreenRectangle calculateBounds(List<GuiRouteRenderState.RibbonPoint> ribbonPoints) {
      if (ribbonPoints.isEmpty()) {
         return ScreenRectangle.empty();
      } else {
         float minX = Float.POSITIVE_INFINITY;
         float minY = Float.POSITIVE_INFINITY;
         float maxX = Float.NEGATIVE_INFINITY;
         float maxY = Float.NEGATIVE_INFINITY;

         for (GuiRouteRenderState.RibbonPoint point : ribbonPoints) {
            Vector2f transformedLeft = this.pose.transformPosition(point.left(), new Vector2f());
            Vector2f transformedRight = this.pose.transformPosition(point.right(), new Vector2f());
            minX = Math.min(minX, Math.min(transformedLeft.x, transformedRight.x));
            minY = Math.min(minY, Math.min(transformedLeft.y, transformedRight.y));
            maxX = Math.max(maxX, Math.max(transformedLeft.x, transformedRight.x));
            maxY = Math.max(maxY, Math.max(transformedLeft.y, transformedRight.y));
         }

         int left = (int)Math.floor((double)minX);
         int top = (int)Math.floor((double)minY);
         int right = (int)Math.ceil((double)maxX);
         int bottom = (int)Math.ceil((double)maxY);
         return new ScreenRectangle(left, top, Math.max(1, right - left), Math.max(1, bottom - top));
      }
   }

   public void buildVertices(@NotNull VertexConsumer consumer) {
      int packedLength = Math.round(this.routeLength * 10.0F);

      for (int i = 1; i < this.points.size(); i++) {
         GuiRouteRenderState.RibbonPoint start = this.points.get(i - 1);
         GuiRouteRenderState.RibbonPoint end = this.points.get(i);
         Vector2f segmentDirection = direction(start.center(), end.center());
         Vector2f segmentNormal = normal(segmentDirection);
         this.submitVertex(consumer, start, start.left(), segmentNormal, packedLength);
         this.submitVertex(consumer, end, end.left(), segmentNormal, packedLength);
         this.submitVertex(consumer, end, end.right(), segmentNormal, packedLength);
         this.submitVertex(consumer, start, start.right(), segmentNormal, packedLength);
      }
   }

   private void submitVertex(VertexConsumer consumer, GuiRouteRenderState.RibbonPoint point, Vector2f position, Vector2f segmentNormal, int packedLength) {
      Vector2f transformed = this.pose.transformPosition(position, new Vector2f());
      Vector2f offset = new Vector2f(position).sub(point.center());
      float sideDistance = offset.dot(segmentNormal);
      float clipX = transformed.x / (float)this.guiWidth * 2.0F - 1.0F;
      float clipY = 1.0F - transformed.y / (float)this.guiHeight * 2.0F;
      consumer.addVertex(clipX, clipY, (float)this.dotColor)
         .setColor(this.lineColor >> 16 & 0xFF, this.lineColor >> 8 & 0xFF, this.lineColor & 0xFF, this.lineColor >>> 24 & 0xFF)
         .setUv(point.distance(), sideDistance)
         .setUv1(packedLength, this.packedPhaseAndDotRadius)
         .setUv2(this.packedSpacingAndDotGlowRadius, this.packedOpacities)
         .setNormal(this.encodedLineCoreRadius, this.encodedLineGlowRadius, this.lineGlowOpacity);
   }

   @NotNull
   public RenderPipeline pipeline() {
      return RenderPipelines.GUI_ROUTE;
   }

   @NotNull
   public TextureSetup textureSetup() {
      return this.textureSetup;
   }

   public ScreenRectangle scissorArea() {
      return this.scissorArea;
   }

   public ScreenRectangle bounds() {
      return this.bounds;
   }

   private static record RibbonPoint(Vector2f center, Vector2f left, Vector2f right, float distance) {
   }

   private static record RouteGeometry(List<GuiRouteRenderState.RibbonPoint> points, float length) {
   }
}
