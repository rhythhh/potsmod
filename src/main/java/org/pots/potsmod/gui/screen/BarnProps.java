package org.pots.potsmod.gui.screen;

import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;

enum BarnProps {
   SCARECROW(198, 370, 265, 448, BarnyardLife.Chore.MEND),
   PRODUCE(503, 396, 583, 446, BarnyardLife.Chore.HAUL),
   DOOR(690, 324, 800, 427, BarnyardLife.Chore.SWEEP),
   LAMP_CRATE(927, 397, 972, 445, BarnyardLife.Chore.LANTERN);

   final int left;
   final int top;
   final int right;
   final int bottom;
   final BarnyardLife.Chore chore;

   private BarnProps(int x, int y, int r, int b, BarnyardLife.Chore chore) {
      this.left = x;
      this.top = y;
      this.right = r;
      this.bottom = b;
      this.chore = chore;
   }

   static BarnProps hit(double x, double y) {
      for (BarnProps p : values()) {
         if (x >= (double)p.left && x < (double)p.right && y >= (double)p.top && y < (double)p.bottom) {
            return p;
         }
      }

      return null;
   }

   static BarnProps forChore(BarnyardLife.Chore c) {
      for (BarnProps p : values()) {
         if (p.chore == c) {
            return p;
         }
      }

      return null;
   }

   static void paint(GuiGraphics g, FarmLayout.Rect r, BarnProps active, double p, Set<BarnProps> visited, int light) {
      if (active != null || !visited.isEmpty()) {
         BarnBackdrop.enter(g, r, BarnBackdrop.art(r));

         try {
            if (visited.contains(SCARECROW) || active == SCARECROW && p > 0.25) {
               int flip = active == SCARECROW ? (int)Math.round(2.0 * Math.sin(p * 15.0)) : 0;
               rect(g, 215, 406, 247, 411, 12869193, light);
               rect(g, 220, 410, 229, 416, 15964016, light);
               rect(g, 242, 409, 249, 414, 9584448, light);
               rect(g, 247, 411 + flip, 256, 415 + flip, 14525033, light);
            }

            if (active == SCARECROW) {
               double f = BarnClimate.smooth(0.12, 0.72, p);
               int x = (int)Math.round(235.0 + 66.0 * f);
               int y = (int)Math.round(373.0 - 49.0 * f - 12.0 * Math.sin(Math.PI * f));
               if (p < 0.74) {
                  rect(g, x - 5, y - 7, x + 4, y - 2, 3551552, light);
                  rect(g, x + 1, y - 10, x + 6, y - 5, 2434865, light);
                  rect(g, x + 5, y - 8, x + 9, y - 6, 13937264, light);
                  rect(g, x - 7, y - 8 - (int)(3.0 * Math.sin(p * 36.0)), x - 2, y - 4, 5327704, light);
               }
            }

            if (visited.contains(PRODUCE)) {
               potato(g, 557, 405, light);
               potato(g, 565, 402, light);
            }

            if (active == PRODUCE) {
               double f = BarnClimate.smooth(0.14, 0.81, p);
               int x = (int)Math.round(506.0 + 60.0 * f);
               int y = (int)Math.round(415.0 - 14.0 * f - 26.0 * Math.sin(Math.PI * f));
               if (p < 0.85) {
                  potato(g, x, y, light);
               }
            }

            if (active == DOOR) {
               double op = BarnClimate.smooth(0.02, 0.31, p) * (1.0 - BarnClimate.smooth(0.73, 0.98, p));
               int s = (int)Math.round(37.0 * op);
               if (s > 0) {
                  rect(g, 700, 336, 790, 417, 3549230, light);
                  rect(g, 707, 393, 782, 417, 6505007, light);
                  rect(g, 751, 366, 771, 387, 9333056, light);
                  rect(g, 751, 371, 771, 375, 13343571, light);
                  int w = 45 - s;
                  g.blit(RenderPipelines.GUI_TEXTURED, BarnBackdrop.ORIGINAL, 700, 336, (float)(700 + s), 336.0F, w, 81, w, 81, 1200, 680, light);
                  g.blit(RenderPipelines.GUI_TEXTURED, BarnBackdrop.ORIGINAL, 745 + s, 336, 745.0F, 336.0F, w, 81, w, 81, 1200, 680, light);
               }
            }

            if (visited.contains(LAMP_CRATE) || active == LAMP_CRATE && p > 0.2) {
               int y = active == LAMP_CRATE ? 400 - (int)Math.round(7.0 * Math.sin(Math.PI * Math.min(1.0, p / 0.65))) : 400;
               g.fill(937, y - 20, 960, y + 3, 687855239);
               rect(g, 945, y - 17, 954, y - 14, 5259322, light);
               rect(g, 943, y - 14, 946, y + 1, 5521973, light);
               rect(g, 952, y - 14, 955, y + 1, 5521973, light);
               g.fill(946, y - 12, 952, y - 1, -9598);
               g.fill(948, y - 10, 951, y - 4, -3667);
               rect(g, 942, y - 2, 956, y + 2, 6441786, light);
            }
         } finally {
            BarnBackdrop.exit(g);
         }
      }
   }

   private static void potato(GuiGraphics g, int x, int y, int light) {
      rect(g, x - 5, y - 4, x + 5, y + 4, 8279097, light);
      rect(g, x - 7, y - 2, x + 7, y + 2, 13737059, light);
      rect(g, x - 4, y - 4, x + 3, y - 2, 15912065, light);
      rect(g, x + 1, y, x + 3, y + 2, 9723713, light);
   }

   private static void rect(GuiGraphics g, int x, int y, int r, int b, int rgb, int light) {
      int red = (rgb >> 16 & 0xFF) * (light >> 16 & 0xFF) / 255;
      int green = (rgb >> 8 & 0xFF) * (light >> 8 & 0xFF) / 255;
      int blue = (rgb & 0xFF) * (light & 0xFF) / 255;
      g.fill(x, y, r, b, 0xFF000000 | red << 16 | green << 8 | blue);
   }
}
