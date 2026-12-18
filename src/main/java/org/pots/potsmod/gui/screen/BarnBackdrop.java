package org.pots.potsmod.gui.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.pots.potsmod.gui.theme.FarmGui;

final class BarnBackdrop {
   static final Identifier ORIGINAL = texture("banner");
   private static final Identifier LAND = texture("land");
   private static final Identifier DUSK = texture("sky-dusk");
   private static final Identifier DAY = texture("sky-day");
   private static final Identifier NIGHT = texture("sky-night");
   private long opened = System.nanoTime() / 1000000L;

   private static Identifier texture(String n) {
      return Identifier.fromNamespaceAndPath("potsmod", "textures/gui/farm-" + n + ".png");
   }

   private static int rgba(int rgb, double opacity) {
      return (int)Math.round(Math.clamp(opacity, 0.0, 1.0) * 255.0) << 24 | rgb & 16777215;
   }

   static FarmGui.Crop art(FarmLayout.Rect r) {
      return FarmGui.barnCrop(r.x(), r.y(), r.w(), r.h());
   }

   static void enter(GuiGraphics g, FarmLayout.Rect r, FarmGui.Crop a) {
      g.enableScissor(r.x(), r.y(), r.right(), r.bottom() - 2);
      g.pose().pushMatrix();
      g.pose().translate((float)r.x(), (float)r.y());
      g.pose().scale((float)r.w() / (float)a.sw(), (float)r.h() / (float)a.sh());
      g.pose().translate((float)(-a.sx()), (float)(-a.sy()));
   }

   static void exit(GuiGraphics g) {
      g.pose().popMatrix();
      g.disableScissor();
   }

   private static void plate(GuiGraphics g, Identifier id, int color) {
      int w = id == LAND ? 1200 : 300;
      int h = id == LAND ? 680 : 170;
      if (color >>> 24 > 0) {
         g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0.0F, 0.0F, 1200, 680, w, h, w, h, color);
      }
   }

   BarnClimate.Sky render(GuiGraphics g, FarmLayout.Rect r, boolean cycle, boolean weather, boolean quiet) {
      BarnClimate.Sky sky = BarnClimate.at(System.nanoTime() / 1000000L - this.opened, cycle, weather, quiet);
      if (!sky.dynamic()) {
         FarmGui.banner(g, r.x(), r.y(), r.w(), r.h());
         if (sky.rain() > 0.001) {
            g.fill(r.x(), r.y(), r.right(), r.bottom() - 2, rgba(4609656, 0.2 * sky.rain()));
         }

         return sky;
      } else {
         FarmGui.Crop a = art(r);
         enter(g, r, a);

         try {
            plate(g, DUSK, -1);
            plate(g, DAY, rgba(16777215, sky.day()));
            plate(g, NIGHT, rgba(16777215, sky.night()));
            double stars = sky.night() * (1.0 - 0.82 * sky.rain());
            if (stars > 0.01) {
               for (int i = 0; i < 70; i++) {
                  int x = (53 + 193 * i + i * i * 31) % 1200;
                  int y = 105 + (19 + i * 67 + i * i * 13) % 232;
                  double glint = 0.58 + 0.24 * Math.sin((double)sky.ms() * 7.5E-4 + (double)i);
                  g.fill(x, y, x + (i % 7 == 0 ? 4 : 2), y + (i % 7 == 0 ? 4 : 2), rgba(16770758, stars * glint));
               }
            }

            int horizon = Math.min(368, a.sy() + a.sh() - 12);
            int top = Math.min(horizon - 24, Math.max(111, a.sy() + 34));
            int x = (int)Math.round((double)a.sx() + (double)a.sw() * (0.035 + 0.93 * sky.arc()));
            int y = (int)Math.round((double)horizon - (double)(horizon - top) * Math.sin(Math.PI * sky.arc()));
            if (sky.moon()) {
               moon(g, x, y);
            } else {
               sun(g, x, y);
            }

            double veil = sky.rain();
            clouds(g, sky.ms(), 58 + Math.max(50, a.sy()), veil, sky.night());
            if (veil > 0.001) {
               g.fill(0, 0, 1200, 680, rgba(5860486, 0.38 * veil));
            }

            plate(g, LAND, sky.landColor());
            if (sky.night() > 0.025) {
               int glow = rgba(16763766, sky.night() * 0.93);
               g.fill(729, 239, 761, 254, glow);
               g.fill(628, 345, 646, 362, glow);
               g.fill(844, 345, 862, 362, glow);
            }
         } finally {
            exit(g);
         }

         return sky;
      }
   }

   private static void sun(GuiGraphics g, int x, int y) {
      disk(g, x, y, 37, 973067921);
      disk(g, x, y, 30, -2046833799);
      disk(g, x, y, 24, -8320);
      g.fill(x - 11, y - 15, x + 5, y - 12, -5980);
   }

   private static void disk(GuiGraphics g, int x, int y, int r, int col) {
      int k = Math.max(2, r / 5);

      for (int j = -r; j < r; j += k) {
         int half = (int)Math.round(Math.sqrt(Math.max(0.0, (double)(r * r) - Math.pow((double)j + (double)k * 0.5, 2.0))) / (double)k) * k;
         if (half > 0) {
            g.fill(x - half, y + j, x + half, y + Math.min(r, j + k), col);
         }
      }
   }

   private static void moon(GuiGraphics g, int x, int y) {
      String[] pattern = new String[]{"    xx   ", "  xxxx   ", " xxxxx   ", " xxxx    ", " xxxx    ", " xxxx   x", "  xxxxxxx", "   xxxxx ", "     xx  "};

      for (int j = 0; j < pattern.length; j++) {
         for (int i = 0; i < pattern[j].length(); i++) {
            if (pattern[j].charAt(i) == 'x') {
               g.fill(x + (i - 4) * 5, y + (j - 4) * 5, x + (i - 3) * 5, y + (j - 3) * 5, (i + j) % 7 == 0 ? -5259312 : -5170);
            }
         }
      }
   }

   private static void clouds(GuiGraphics g, long ms, int base, double wet, double night) {
      int count = 2 + (int)Math.ceil(wet * 3.0);

      for (int i = 0; i < count; i++) {
         int x = (int)(((long)i * 369L + ms % 720000L / 65L + 118L) % 1390L) - 95;
         int y = base + i * 37 % 77;
         int w = 78 + 11 * (i % 3);
         int mid = rgba(night > 0.45 ? 8884652 : 15254956, i < 2 ? 0.55 : 0.7 * wet);
         int shade = rgba(night > 0.45 ? 5726591 : 11572382, i < 2 ? 0.65 : 0.8 * wet);
         g.fill(x, y + 14, x + w, y + 20, shade);
         g.fill(x + 6, y + 9, x + w - 10, y + 16, mid);
         g.fill(x + 19, y + 3, x + w - 27, y + 13, mid);
         g.fill(x + 27, y, x + w - 34, y + 8, mid);
      }
   }

   void rain(GuiGraphics g, FarmLayout.Rect r, BarnClimate.Sky s) {
      double rain = s.rain();
      if (!(rain < 0.01)) {
         g.enableScissor(r.x(), r.y(), r.right(), r.bottom() - 2);

         try {
            int n = Math.clamp((long)(r.w() / 10), 12, 53);

            for (int i = 0; i < n; i++) {
               long phase = Math.floorMod(s.ms() + (long)(137 * i), 1100L);
               int y = r.y() - 6 + (int)(((long)r.h() + 8L) * phase / 1100L);
               int x = r.x() + Math.floorMod(i * 127 + 11 * (i % 3) - (int)(phase / 55L), r.w());
               int shade = rgba(12639980, rain * (i % 3 == 0 ? 0.58 : 0.35));
               g.fill(x, y, x + 1, y + 3, shade);
               g.fill(x - 1, y + 3, x, y + 5, shade);
            }
         } finally {
            g.disableScissor();
         }
      }
   }
}
