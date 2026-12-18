package org.pots.potsmod.features;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import org.joml.Matrix4f;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.config.PotsmodConfigData;
import org.pots.potsmod.eventbus.REventBus;
import org.pots.potsmod.eventbus.Subscribe;
import org.pots.potsmod.models.events.HeldItemBobbingEvent;
import org.pots.potsmod.models.events.HeldItemRenderEvent;

public class ViewModelTransformationFeature extends Feature {
   @Override
   public void init() {
      REventBus.subscribe(this);
   }

   @Subscribe
   public void modifyRender(HeldItemRenderEvent event) {
      if (event.hand() == InteractionHand.MAIN_HAND) {
         PotsmodConfigData config = PotsmodConfig.getData();
         event.matrix()
            .mulPose(
               new Matrix4f()
                  .translate((float)config.getXOffset() / 100.0F, (float)config.getYOffset() / 100.0F, (float)config.getZOffset() / 100.0F)
                  .rotateX((float)Math.toRadians((double)config.getXRotation()))
                  .rotateY((float)Math.toRadians((double)config.getYRotation()))
                  .rotateZ((float)Math.toRadians((double)config.getZRotation()))
                  .scale(config.getItemScale())
            );
      }
   }

   @Subscribe
   public void onHeldItemBobbing(HeldItemBobbingEvent event) {
      if (PotsmodConfig.getData().isDisableHeldBobbing()) {
         Minecraft mc = event.minecraft();
         if (mc != null && mc.player != null && mc.gameMode != null) {
            if ((Boolean)mc.options.bobView().get()) {
               if (mc.options.getCameraType().isFirstPerson()) {
                  if (!event.sleeping()) {
                     if (!mc.options.hideGui) {
                        if (mc.gameMode.getPlayerMode() != GameType.SPECTATOR) {
                           int light = mc.getEntityRenderDispatcher().getPackedLightCoords(mc.player, event.tickProgress());
                           event.itemInHandRenderer()
                              .renderHandsWithItems(event.tickProgress(), event.matrixStack(), mc.gameRenderer.getSubmitNodeStorage(), mc.player, light);
                           event.cancel();
                        }
                     }
                  }
               }
            }
         }
      }
   }
}
