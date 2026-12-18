package org.pots.potsmod.features;

import lombok.Generated;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Disconnect;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Join;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.pots.potsmod.eventbus.REventBus;
import org.pots.potsmod.eventbus.Subscribe;
import org.pots.potsmod.features.radiance.WarStateTracker;
import org.pots.potsmod.managers.OverlayManager;
import org.pots.potsmod.models.events.ChatMessageReceivedEvent;
import org.pots.potsmod.overlays.RadianceOverlaySync;

public class RadianceSyncFeature extends Feature {
   private RadianceOverlaySync overlay;
   private WarStateTracker warStateTracker;

   @Override
   public void init() {
      this.warStateTracker = new WarStateTracker();
      this.overlay = new RadianceOverlaySync(this.warStateTracker);
      REventBus.subscribe(this);
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> this.runSafe("onClientTick", () -> this.onClientTick(client)));
      OverlayManager.registerOverlay(this.overlay);
      ClientPlayConnectionEvents.JOIN.register((Join)(handler, sender, client) -> this.runSafe("onJoin", this::onJoin));
      ClientPlayConnectionEvents.DISCONNECT.register((Disconnect)(handler, client) -> this.runSafe("onJoin", this::onJoin));
   }

   @Subscribe
   public void onChatMessage(ChatMessageReceivedEvent event) {
      if (event.message() != null) {
         this.warStateTracker.handleMessage(event.message().getString());
      }
   }

   public void onClientTick(Minecraft client) {
      this.overlay.onClientTick(client);
   }

   public void onHudRender(GuiGraphics drawContext, DeltaTracker tickCounter) {
      this.overlay.onHudRender(drawContext, tickCounter);
   }

   public void onJoin() {
      this.overlay.onJoin();
   }

   @Generated
   public RadianceOverlaySync getOverlay() {
      return this.overlay;
   }
}
