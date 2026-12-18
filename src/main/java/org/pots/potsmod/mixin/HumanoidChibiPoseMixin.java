package org.pots.potsmod.mixin;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.pots.potsmod.gui.avatar.ChibiPose;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({HumanoidModel.class})
public abstract class HumanoidChibiPoseMixin {
   @Shadow
   @Final
   public ModelPart head;

   @Inject(
      method = {"setupAnim"},
      at = {@At("TAIL")}
   )
   private void potsmod$chibiHead(HumanoidRenderState state, CallbackInfo ci) {
      if (ChibiPose.active(state)) {
         this.head.xScale *= 2.05F;
         this.head.yScale *= 2.05F;
         this.head.zScale *= 2.05F;
      }
   }
}
