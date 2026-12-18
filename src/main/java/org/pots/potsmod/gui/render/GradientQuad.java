package org.pots.potsmod.gui.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;

public record GradientQuad(Matrix3x2f pose, int left, int right, int top, int bottom, ScreenRectangle scissorArea, int hueColor)
   implements GuiElementRenderState {
   public void buildVertices(VertexConsumer vertices) {
      vertices.addVertexWith2DPose(this.pose, (float)this.left, (float)this.top).setColor(-1);
      vertices.addVertexWith2DPose(this.pose, (float)this.left, (float)this.bottom).setColor(-1);
      vertices.addVertexWith2DPose(this.pose, (float)this.right, (float)this.bottom).setColor(this.hueColor);
      vertices.addVertexWith2DPose(this.pose, (float)this.right, (float)this.top).setColor(this.hueColor);
      vertices.addVertexWith2DPose(this.pose, (float)this.left, (float)this.top).setColor(0);
      vertices.addVertexWith2DPose(this.pose, (float)this.left, (float)this.bottom).setColor(-16777216);
      vertices.addVertexWith2DPose(this.pose, (float)this.right, (float)this.bottom).setColor(-16777216);
      vertices.addVertexWith2DPose(this.pose, (float)this.right, (float)this.top).setColor(0);
   }

   @NotNull
   public RenderPipeline pipeline() {
      return net.minecraft.client.renderer.RenderPipelines.GUI;
   }

   @NotNull
   public TextureSetup textureSetup() {
      return TextureSetup.noTexture();
   }

   @Nullable
   public ScreenRectangle bounds() {
      return this.scissorArea().intersection(new ScreenRectangle(this.left(), this.top(), this.right() - this.left(), this.bottom() - this.top()));
   }
}
