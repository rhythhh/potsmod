package org.pots.potsmod.mixin;

import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.pots.potsmod.gui.avatar.ChibiPose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin({AvatarRenderState.class})
public abstract class AvatarChibiStateMixin implements ChibiPose {
   @Unique
   private boolean potsmod$chibi;

   @Override
   public boolean potsmod$isChibi() {
      return this.potsmod$chibi;
   }

   @Override
   public void potsmod$setChibi(boolean enabled) {
      this.potsmod$chibi = enabled;
   }
}
