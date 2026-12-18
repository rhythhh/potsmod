package org.pots.potsmod.gui.component;

import net.minecraft.client.gui.GuiGraphics;
import org.pots.potsmod.render.Render2D;

public class ToggleSwitch {
   public static final int WIDTH = 24;
   public static final int HEIGHT = 12;

   public static void render(GuiGraphics g, int x, int y, float animProgress) {
      int trackColor = Render2D.lerpColor(-13425896, -2847952, animProgress);
      int borderColor = Render2D.lerpColor(901085762, -674491, animProgress);
      Render2D.shaderRoundedSurface(g, x, y, 24, 12, 6, trackColor, borderColor);
      int knobSize = 8;
      int knobY = y + 2;
      int startX = x + 2;
      int endX = x + 24 - 2 - knobSize;
      int knobX = Math.round((float)startX + animProgress * (float)(endX - startX));
      int knobColor = Render2D.lerpColor(-8230057, -1814, animProgress);
      Render2D.shaderRoundedRect(g, knobX, knobY, knobSize, knobSize, knobSize / 2, knobColor);
   }
}
