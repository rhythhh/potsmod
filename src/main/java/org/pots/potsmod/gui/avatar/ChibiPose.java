package org.pots.potsmod.gui.avatar;

import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

public interface ChibiPose {
   float BODY = 0.63F;
   float HEAD = 2.05F;
   float STANDING_HEIGHT = 0.79537505F;

   boolean potsmod$isChibi();

   void potsmod$setChibi(boolean var1);

   static boolean active(HumanoidRenderState state) {
      if (state instanceof ChibiPose pose && pose.potsmod$isChibi()) {
         return true;
      }

      return false;
   }
}
