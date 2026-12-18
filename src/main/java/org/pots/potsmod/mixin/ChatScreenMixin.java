package org.pots.potsmod.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.ClickEvent.Custom;
import org.pots.potsmod.eventbus.REventBus;
import org.pots.potsmod.models.events.CommandSentEvent;
import org.pots.potsmod.models.events.ExecuteRunnableClickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({ChatScreen.class})
public class ChatScreenMixin {
   @Inject(
      method = {"handleComponentClicked"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/screens/ChatScreen;defaultHandleGameClickEvent(Lnet/minecraft/network/chat/ClickEvent;Lnet/minecraft/client/Minecraft;Lnet/minecraft/client/gui/screens/Screen;)V",
         shift = Shift.BEFORE
      )},
      cancellable = true
   )
   public void clicked(Style style, boolean bl, CallbackInfoReturnable<Boolean> cir, @Local ClickEvent clickEvent) {
      if (clickEvent instanceof Custom custom && ExecuteRunnableClickEvent.ID.equals(custom.id())) {
         custom.payload().<String>flatMap(Tag::asString).ifPresent(key -> {
            Runnable run = ExecuteRunnableClickEvent.get(key);
            if (run != null) {
               run.run();
            }
         });
         cir.setReturnValue(true);
      }
   }

   @WrapOperation(
      method = {"handleChatInput"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;sendCommand(Ljava/lang/String;)V"
      )}
   )
   private void handleChatInput(ClientPacketListener instance, String string, Operation<Void> original) {
      boolean[] canceled = new boolean[]{false};
      CommandSentEvent event = new CommandSentEvent(string);
      REventBus.dispatch(event, ignored -> canceled[0] = true);
      if (!canceled[0]) {
         original.call(new Object[]{instance, event.getCommand()});
      }
   }
}
