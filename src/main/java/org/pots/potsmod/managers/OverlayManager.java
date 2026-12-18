package org.pots.potsmod.managers;

import java.util.ArrayList;
import java.util.List;
import lombok.Generated;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import org.pots.potsmod.gui.screen.OverlayManagerScreen;
import org.pots.potsmod.models.render.TextOverlay;

public final class OverlayManager {
   private static final List<TextOverlay> TEXT_OVERLAYS = new ArrayList<>();

   public static void init() {
      HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("potsmod", "overlays"), OverlayManager::onHudRender);
   }

   public static void openConfig() {
      openConfig(TEXT_OVERLAYS);
   }

   public static void openConfig(List<? extends TextOverlay> overlays) {
      Minecraft minecraft = Minecraft.getInstance();
      List<TextOverlay> selectedOverlays = new ArrayList<>(overlays);
      minecraft.setScreen(new OverlayManagerScreen(minecraft.screen, selectedOverlays));
   }

   public static void registerOverlay(TextOverlay overlay) {
      TEXT_OVERLAYS.add(overlay);
   }

   private static void onHudRender(GuiGraphics drawContext, DeltaTracker tickCounter) {
      if (!(Minecraft.getInstance().screen instanceof OverlayManagerScreen)) {
         int centreX = Minecraft.getInstance().getWindow().getGuiScaledWidth() / 2;
         int centreY = Minecraft.getInstance().getWindow().getGuiScaledHeight() / 2;
         TEXT_OVERLAYS.forEach(overlay -> {
            if (overlay.isEnabled()) {
               drawContext.pose().pushMatrix();
               drawContext.pose().translate((float)centreX, (float)centreY);
               drawContext.pose().translate((float)overlay.getXOffset(), (float)overlay.getYOffset());
               drawContext.pose().scale(overlay.getScale(), overlay.getScale());
               overlay.onHudRender(drawContext, tickCounter);
               drawContext.pose().popMatrix();
            }
         });
      }
   }

   @Generated
   private OverlayManager() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
