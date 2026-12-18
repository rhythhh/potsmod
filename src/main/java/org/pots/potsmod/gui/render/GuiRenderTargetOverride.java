package org.pots.potsmod.gui.render;

import lombok.Generated;

public final class GuiRenderTargetOverride {
   private static final ThreadLocal<com.mojang.blaze3d.pipeline.RenderTarget> CURRENT = new ThreadLocal<>();

   public static com.mojang.blaze3d.pipeline.RenderTarget get() {
      return CURRENT.get();
   }

   public static GuiRenderTargetScope push(com.mojang.blaze3d.pipeline.RenderTarget renderTarget) {
      com.mojang.blaze3d.pipeline.RenderTarget previous = CURRENT.get();
      CURRENT.set(renderTarget);
      return new GuiRenderTargetScope(previous);
   }

   static void restore(com.mojang.blaze3d.pipeline.RenderTarget previous) {
      if (previous == null) {
         CURRENT.remove();
      } else {
         CURRENT.set(previous);
      }
   }

   @Generated
   private GuiRenderTargetOverride() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
