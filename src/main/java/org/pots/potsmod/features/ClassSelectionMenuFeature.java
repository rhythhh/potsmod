package org.pots.potsmod.features;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ChestMenu;
import org.pots.potsmod.gui.screen.ClassSelectionScreen;

public final class ClassSelectionMenuFeature {
   private static final String CLASS_SELECTION_TITLE = "\udaff\udfd5\ue01f";
   private static boolean initialized;

   private ClassSelectionMenuFeature() {
   }

   public static void init() {
      if (initialized) {
         return;
      }
      initialized = true;
      ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
         if (screen instanceof AbstractContainerScreen<?> containerScreen && containerScreen.getMenu() instanceof ChestMenu chestMenu) {
            String title = screen.getTitle().getString();
            if (title.contains(CLASS_SELECTION_TITLE) || "Select a Character".equals(title.strip())) {
               client.execute(() -> {
                  if (client.screen == screen) {
                     client.setScreen(new ClassSelectionScreen(chestMenu, null));
                  }
               });
            }
         }
      });
   }
}
