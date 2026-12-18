package org.pots.potsmod.mixin;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.config.PotsmodConfigData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({Entity.class})
public class EntityEyeHeightMixin {
   @Inject(
      method = {"getEyeHeight"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void potsmod$scaleFirstPersonEyeHeight(CallbackInfoReturnable<Float> cir) {
      if ((Object)this instanceof LocalPlayer) {
         PotsmodConfigData cfg = PotsmodConfig.getData();
         if (cfg.isPlayerSizeEnabled() && cfg.isPlayerSizeFirstPersonEnabled()) {
            float size = cfg.getPlayerSize();
            if (Math.abs(size - 1.0F) > 0.001F) {
               cir.setReturnValue((Float)cir.getReturnValue() * size);
            }
         }
      }
   }
}
