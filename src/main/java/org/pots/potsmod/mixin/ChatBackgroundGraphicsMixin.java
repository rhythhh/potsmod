package org.pots.potsmod.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FormattedCharSequence;
import org.pots.potsmod.chat.InlineChatImages;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   targets = {"net/minecraft/client/gui/components/ChatComponent$DrawingBackgroundGraphicsAccess"}
)
public class ChatBackgroundGraphicsMixin {
   @Shadow
   @Final
   private GuiGraphics graphics;

   @Inject(
      method = {"handleMessage"},
      at = {@At("RETURN")}
   )
   private void potsmod$drawInlineImage(int textY, float opacity, FormattedCharSequence line, CallbackInfoReturnable<Boolean> cir) {
      InlineChatImages.renderRow(this.graphics, textY, opacity, line);
   }
}
