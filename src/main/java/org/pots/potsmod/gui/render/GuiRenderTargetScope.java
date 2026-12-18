package org.pots.potsmod.gui.render;

public record GuiRenderTargetScope(com.mojang.blaze3d.pipeline.RenderTarget previous) implements AutoCloseable {
   @Override
   public void close() {
      GuiRenderTargetOverride.restore(this.previous);
   }
}
