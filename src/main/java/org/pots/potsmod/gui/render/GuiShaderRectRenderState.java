package org.pots.potsmod.gui.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.joml.Vector2f;

public final class GuiShaderRectRenderState implements GuiElementRenderState {
   private final RenderPipeline pipeline;
   private final TextureSetup textureSetup;
   private final Matrix3x2f pose;
   private final int x;
   private final int y;
   private final int width;
   private final int height;
   private final int color;
   private final int param0;
   private final int param1;
   private final int guiWidth;
   private final int guiHeight;
   private final ScreenRectangle bounds;
   private final ScreenRectangle scissorArea;

   public GuiShaderRectRenderState(
      RenderPipeline pipeline,
      Matrix3x2fc pose,
      int x,
      int y,
      int width,
      int height,
      int color,
      int param0,
      int param1,
      int guiWidth,
      int guiHeight,
      ScreenRectangle scissorArea
   ) {
      this.pipeline = pipeline;
      this.textureSetup = TextureSetup.noTexture();
      this.pose = new Matrix3x2f(pose);
      this.x = x;
      this.y = y;
      this.width = Math.max(1, width);
      this.height = Math.max(1, height);
      this.color = color;
      this.param0 = param0;
      this.param1 = param1;
      this.guiWidth = Math.max(1, guiWidth);
      this.guiHeight = Math.max(1, guiHeight);
      this.bounds = new ScreenRectangle(x, y, this.width, this.height).transformAxisAligned(this.pose);
      this.scissorArea = scissorArea;
   }

   public void buildVertices(@NotNull VertexConsumer consumer) {
      this.submitVertex(consumer, (float)this.x, (float)this.y, 0.0F, 0.0F);
      this.submitVertex(consumer, (float)(this.x + this.width), (float)this.y, (float)this.width, 0.0F);
      this.submitVertex(consumer, (float)(this.x + this.width), (float)(this.y + this.height), (float)this.width, (float)this.height);
      this.submitVertex(consumer, (float)this.x, (float)(this.y + this.height), 0.0F, (float)this.height);
   }

   private void submitVertex(VertexConsumer consumer, float px, float py, float localX, float localY) {
      Vector2f transformed = this.pose.transformPosition(px, py, new Vector2f());
      float clipX = transformed.x() / (float)this.guiWidth * 2.0F - 1.0F;
      float clipY = 1.0F - transformed.y() / (float)this.guiHeight * 2.0F;
      consumer.addVertex(clipX, clipY, 0.0F)
         .setColor(this.color >> 16 & 0xFF, this.color >> 8 & 0xFF, this.color & 0xFF, this.color >>> 24 & 0xFF)
         .setUv(localX, localY)
         .setUv1(this.width, this.height)
         .setUv2(this.param0, this.param1)
         .setNormal(0.0F, 0.0F, 1.0F);
   }

   @NotNull
   public RenderPipeline pipeline() {
      return this.pipeline;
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
}
