package org.pots.potsmod.features;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.minecraft.client.Minecraft;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.models.bind.CustomBindEntry;
import org.pots.potsmod.util.KeyUtil;

public class CustomBindsFeature extends Feature {
   private final Map<String, Boolean> keyPressStates = new HashMap<>();

   @Override
   public void init() {
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> {
         if (!PotsmodConfig.getData().isCustomBindsEnabled() || client.player == null || client.getConnection() == null) {
            this.keyPressStates.clear();
         } else if (client.screen != null) {
            this.keyPressStates.clear();
         } else {
            List<CustomBindEntry> binds = PotsmodConfig.getData().getCustomBinds();
            if (binds != null && !binds.isEmpty()) {
               for (CustomBindEntry bind : binds) {
                  String key = bind.getKey();
                  if (key != null && !key.isBlank() && !key.equalsIgnoreCase("")) {
                     String bindId = bind.getId();
                     boolean isDown = KeyUtil.isDown(key);
                     boolean wasDown = this.keyPressStates.getOrDefault(bindId, false);
                     if (isDown && !wasDown) {
                        this.keyPressStates.put(bindId, true);
                        this.executeBind(client, bind);
                     } else if (!isDown) {
                        this.keyPressStates.put(bindId, false);
                     }
                  }
               }
            } else {
               this.keyPressStates.clear();
            }
         }
      });
   }

   private void executeBind(Minecraft client, CustomBindEntry bind) {
      String cmd = bind.getCommand();
      if (cmd != null && !cmd.isBlank()) {
         String trimmed = cmd.trim();

         while (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1).trim();
         }

         if (!trimmed.isEmpty()) {
            if (client.getConnection() != null) {
               client.getConnection().sendCommand(trimmed);
            }
         }
      }
   }
}
