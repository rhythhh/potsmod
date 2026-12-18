package org.pots.potsmod.render;

public record TerritoryRouteStyle(boolean enabled, int lineColor, float lineWidth, float glowStrength, float lightLength, float lightSpacing, float lightSpeed) {
   private static final float ROUTE_OFFSET = 1.6F;
   private static final float LINE_OPACITY = 0.85F;
   private static final float LINE_GLOW_RADIUS = 1.8F;
   private static final float LINE_GLOW_STRENGTH_MULTIPLIER = 0.56F;
   private static final float LIGHT_COLOR_BLEND = 0.5F;
   private static final float MIN_LIGHT_WIDTH = 2.4F;
   private static final float LIGHT_WIDTH_MULTIPLIER = 1.5F;
   private static final float LIGHT_OPACITY = 0.92F;
   private static final float MIN_LIGHT_GLOW_RADIUS = 2.5F;
   private static final float MIN_RIBBON_HALF_WIDTH = 2.0F;
   private static final float CORE_EDGE_PADDING = 1.0F;
   private static final float GLOW_EXTENT_MULTIPLIER = 3.0F;

   public float offset() {
      return 1.6F;
   }

   public float lineOpacity() {
      return 0.85F;
   }

   public float lineGlowRadius() {
      return 1.8F;
   }

   public float lineGlowOpacity() {
      return this.glowStrength * 0.56F;
   }

   public int dotColor() {
      return blendTowardWhite(this.lineColor, 0.5F);
   }

   public float dotSize() {
      return Math.max(2.4F, this.lineWidth * 1.5F);
   }

   public float dotLength() {
      return this.lightLength;
   }

   public float dotOpacity() {
      return 0.92F;
   }

   public float dotGlowRadius() {
      return Math.max(2.5F, this.lineWidth * 1.5F);
   }

   public float dotGlowOpacity() {
      return this.glowStrength;
   }

   public float dotSpacing() {
      return this.lightSpacing;
   }

   public float dotSpeed() {
      return this.lightSpeed;
   }

   public float coreHalfWidth() {
      return Math.max(this.lineWidth * 0.5F, this.dotSize() * 0.5F) + 1.0F;
   }

   public float ribbonHalfWidth() {
      float glowHalfWidth = Math.max(this.lineGlowRadius(), this.dotGlowRadius()) * 3.0F;
      return Math.max(2.0F, Math.max(this.coreHalfWidth(), glowHalfWidth));
   }

   public int lineArgb() {
      int alpha = Math.clamp((long)Math.round(216.75F), 0, 255);
      return alpha << 24 | this.lineColor & 16777215;
   }

   private static int blendTowardWhite(int color, float amount) {
      int red = blendChannel(color >> 16 & 0xFF, amount);
      int green = blendChannel(color >> 8 & 0xFF, amount);
      int blue = blendChannel(color & 0xFF, amount);
      return red << 16 | green << 8 | blue;
   }

   private static int blendChannel(int channel, float amount) {
      return Math.round((float)channel + (float)(255 - channel) * amount);
   }
}
