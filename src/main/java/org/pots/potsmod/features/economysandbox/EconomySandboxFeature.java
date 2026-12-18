package org.pots.potsmod.features.economysandbox;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.ModifyGame;
import net.minecraft.client.Minecraft;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.eventbus.REventBus;
import org.pots.potsmod.eventbus.Subscribe;
import org.pots.potsmod.features.Feature;
import org.pots.potsmod.models.events.ChatModifyEvent;
import org.pots.potsmod.util.KeyUtil;

public class EconomySandboxFeature extends Feature {
   private boolean wasKeyDown = false;

   @Override
   public void init() {
      ClientReceiveMessageEvents.MODIFY_GAME
         .register(
            (ModifyGame)(message, overlay) -> PotsmodConfig.getData().isEconomyShareLinks() && message != null && !overlay
                  ? EconomySandboxStorage.makeShareCodeClickable(message)
                  : message
         );
      REventBus.subscribe(this);
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> {
         if (client.player == null) {
            this.wasKeyDown = false;
         } else {
            String boundKey = PotsmodConfig.getData().getEconomySandboxKey();
            if (boundKey != null && !boundKey.isEmpty()) {
               boolean isDown = KeyUtil.isDown(boundKey);
               if (isDown && !this.wasKeyDown) {
                  this.wasKeyDown = true;
                  if (client.screen == null) {
                     client.setScreen(new EconomySandboxScreen());
                  } else if (client.screen instanceof EconomySandboxScreen) {
                     client.setScreen(null);
                  }
               } else if (!isDown) {
                  this.wasKeyDown = false;
               }
            } else {
               this.wasKeyDown = false;
            }
         }
      });
   }

   @Subscribe
   public void onChatModify(ChatModifyEvent event) {
      if (PotsmodConfig.getData().isEconomyShareLinks() && event.getMessage() != null) {
         event.setMessage(EconomySandboxStorage.makeShareCodeClickable(event.getMessage()));
      }
   }

   public void openScreen() {
      Minecraft client = Minecraft.getInstance();
      client.setScreen(new EconomySandboxScreen());
   }
}
