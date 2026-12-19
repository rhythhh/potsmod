package org.pots.potsmod.mixin.wynnextras;

import java.util.Optional;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import org.pots.potsmod.eventbus.REventBus;
import org.pots.potsmod.models.events.SlotRenderEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Surrogate;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "julianh06.wynnextras.features.bankoverlay.BankOverlay2")
public class BankOverlayMixin {
   @Inject(
      method = {"renderItemOverlays"},
      at = {@At("RETURN")},
      require = 0
   )
   private static void renderOverlay(GuiGraphics context, ItemStack stack, int x, int y, CallbackInfo ci) {
      REventBus.dispatch(new SlotRenderEvent(context, stack, x, y));
   }

   @Surrogate
   private static void renderOverlay(GuiGraphics context, ItemStack stack, int x, int y, Optional<?> item, CallbackInfo ci) {
      REventBus.dispatch(new SlotRenderEvent(context, stack, x, y));
   }
}
