package org.pots.potsmod.managers;

import com.mojang.blaze3d.platform.InputConstants.Type;
import java.util.HashMap;
import java.util.Map.Entry;
import lombok.Generated;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.resources.Identifier;

public final class KeybindManager {
   private static Category CATEGORY;
   private static HashMap<KeyMapping, Runnable> keybinds;

   public static void init() {
      CATEGORY = Category.register(Identifier.fromNamespaceAndPath("potsmod", "config"));
      keybinds = new HashMap<>();
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> {
         if (client.player != null) {
            for (Entry<KeyMapping, Runnable> entry : keybinds.entrySet()) {
               if (entry.getKey().consumeClick()) {
                  entry.getValue().run();
               }
            }
         }
      });
   }

   public static void registerKeybinding(String name, int key, Runnable action) {
      KeyMapping mapping = new KeyMapping(name, Type.KEYSYM, key, CATEGORY);
      mapping = KeyBindingHelper.registerKeyBinding(mapping);
      keybinds.put(mapping, action);
   }

   @Generated
   private KeybindManager() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
