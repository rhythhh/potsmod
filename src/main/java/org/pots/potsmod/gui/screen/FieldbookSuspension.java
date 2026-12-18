package org.pots.potsmod.gui.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

final class FieldbookSuspension {
   private static final Identifier ATLAS = Identifier.fromNamespaceAndPath("potsmod", "textures/gui/fieldbook-rope.png");
   private static final int TEXTURE = 32;
   private static final int REPEAT = 16;

   private FieldbookSuspension() {
   }

   static void draw(GuiGraphics g, FarmLayout.Rect frame) {
      if (frame.w() >= 60 && frame.y() > 2) {
         int inset = Math.clamp((long)(frame.w() / 4), 17, frame.w() / 2 - 9);
         tie(g, frame.x() + inset, frame.y(), false);
         tie(g, frame.right() - inset, frame.y(), true);
      }
   }

   private static void tie(GuiGraphics g, int x, int railY, boolean right) {
      int u = right ? 8 : 0;
      int last = Math.max(0, railY - 5);
      int y = last;

      while (y > 0) {
         int length = Math.min(16, y);
         int drift = Math.min(7, (last - y + 7) / 16);
         int sx = x - 4 + (right ? drift : -drift);
         g.blit(RenderPipelines.GUI_TEXTURED, ATLAS, sx, y - length, (float)u, (float)(16 - length), 8, length, 8, length, 32, 32);
         y -= length;
      }

      y = railY - 5;
      int cut = Math.max(0, -y);
      g.blit(RenderPipelines.GUI_TEXTURED, ATLAS, x - 6, Math.max(0, y), right ? 16.0F : 0.0F, (float)(16 + cut), 12, 9 - cut, 12, 9 - cut, 32, 32);
   }
}
