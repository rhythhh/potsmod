package org.pots.potsmod.features;

import com.wynntils.core.components.Models;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.eventbus.REventBus;
import org.pots.potsmod.eventbus.Subscribe;
import org.pots.potsmod.models.events.BossBarNameEvent;
import org.pots.potsmod.models.events.CommandSentEvent;
import org.pots.potsmod.util.McUtils;

public class AutoStreamFeature extends Feature {
   private long lastSeen;
   private long lastStreamed;
   private boolean streamEnabled = false;

   @Override
   public void init() {
      REventBus.subscribe(this);
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> this.runSafe("onTick", () -> this.onTick(client)));
      this.setEnabled(false);
   }

   public void enable() {
      Minecraft mc = Minecraft.getInstance();
      if (!this.streamEnabled && mc.getConnection() != null) {
         mc.getConnection().sendCommand("stream");
         this.streamEnabled = true;
      }

      this.setEnabled(true);
      McUtils.logMessageToClient("Auto stream enabled!");
   }

   public void disable() {
      ClientPacketListener connection = Minecraft.getInstance().getConnection();
      if (this.streamEnabled && connection != null) {
         connection.sendCommand("stream");
         this.streamEnabled = false;
      }

      this.setEnabled(false);
      McUtils.logMessageToClient("Auto stream disabled!");
   }

   public void toggle() {
      if (this.isEnabled()) {
         this.disable();
      } else {
         this.enable();
      }
   }

   private void onTick(Minecraft mc) {
      if (!Models.WorldState.onWorld()) {
         this.lastStreamed = System.currentTimeMillis();
         this.streamEnabled = false;
      } else if (!this.isDisabled() && mc.getConnection() != null) {
         long currentTime = System.currentTimeMillis();
         boolean isStreamCooldownOver = currentTime - this.lastSeen >= (long)PotsmodConfig.getData().getStreamCooldown();
         boolean isCommandCooldownOver = currentTime - this.lastStreamed >= (long)PotsmodConfig.getData().getStreamRetryIntervalMs();
         if (isStreamCooldownOver && isCommandCooldownOver) {
            mc.getConnection().sendCommand("stream");
            this.lastStreamed = currentTime;
            this.streamEnabled = true;
         }
      }
   }

   @Subscribe
   private void onBossBar(BossBarNameEvent event) {
      if (event.getTitle().getString().contains("Streamer mode enabled")) {
         this.lastSeen = System.currentTimeMillis();
      }
   }

   @Subscribe
   private void onCommand(CommandSentEvent event) {
      if (event.command().startsWith("stream")) {
         this.streamEnabled = !this.streamEnabled;
         if (this.isEnabled()) {
            this.disable();
         }
      }
   }
}
