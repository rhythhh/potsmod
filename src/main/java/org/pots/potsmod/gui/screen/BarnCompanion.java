package org.pots.potsmod.gui.screen;

import java.util.EnumSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.pots.potsmod.gui.theme.FarmGui;

final class BarnCompanion {
   private final BarnyardLife life = new BarnyardLife(System.nanoTime());
   private final EnumSet<BarnProps> visited = EnumSet.noneOf(BarnProps.class);
   private boolean allowProps;
   private boolean quietDrag;
   private static final int OUT = -12505551;
   private static final int[] PAL = new int[]{0, -12176328, -7776194, -3896749, -1198491, -8287, -12164024, -7428525, -11175544, -5976368, -3440240, -600643};
   private static final String[] POTATO = new String[]{" 11  ", "1331 ", "14531", " 331 ", " 11  "};
   private static final String[] SEEDS = new String[]{" 111 ", " 323 ", "13431", "14231", " 111 "};
   private static final String[] HOE = new String[]{"  111", "  821", "   2 ", "  3  ", " 2   ", "2    "};
   private static final String[] CAN = new String[]{"  11  ", " 181  ", " 18811", "998981", " 18811", "  11  "};
   private static final String[] SPADE = new String[]{"   13", "   31", "  3  ", " 31  ", "188  ", " 91  "};
   private static final String[] BASKET = new String[]{"  111  ", " 3   3 ", "1474741", "1333331", " 24342 ", "  111  "};
   private static final String[] BROOM = new String[]{"   13", "   31", "  3  ", " 2   ", "1434 ", "3444 ", " 44  "};
   private static final String[] HAMMER = new String[]{"1881", " 831", "  3 ", "  2 "};
   private static final String[] RAIL = new String[]{"1   1  ", "3   3  ", "232323 ", "3   3  ", "3   3  "};
   private static final String[] MOTH = new String[]{"A   A", "BA1AB", " A1A ", "  1  "};
   private static final String[] LAMP = new String[]{" 11 ", " 31 ", "1441", "1551", " 11 "};
   private static final String[] SPROUT = new String[]{"7 7", " 6 ", " 2 "};
   private static final String[] GLINT = new String[]{" 5 ", "545", " 5 "};

   private static long now() {
      return System.nanoTime() / 1000000L;
   }

   private static boolean fits(FarmLayout.Rect r) {
      return r != null && r.w() >= 80 && r.h() >= 30;
   }

   int[] spot(FarmLayout.Rect r, long clock, boolean quiet) {
      BarnCompanion.Stage s = BarnCompanion.Stage.fit(r);
      BarnyardLife.Pose p = this.life.pose(clock, quiet);
      int feet = s.y(p.lift());
      return new int[]{s.x(p.x()), feet, feet - Math.round(15.0F * s.scale)};
   }

   boolean click(FarmLayout.Rect r, double x, double y, boolean enabled, boolean quiet, boolean draggable, boolean props) {
      if (enabled && fits(r) && r.contains(x, y)) {
         long clock = now();
         BarnCompanion.Stage s = BarnCompanion.Stage.fit(r);
         BarnyardLife.Pose p = this.life.pose(clock, quiet);
         int px = s.x(p.x());
         int py = s.y(p.lift());
         if (draggable
            && x >= (double)px - 8.5 * (double)s.scale
            && x <= (double)px + 8.5 * (double)s.scale
            && y >= (double)((float)py - 23.0F * s.scale)
            && y <= (double)((float)py + s.scale)) {
            this.allowProps = props;
            this.quietDrag = quiet;
            this.life.begin(clock, p, s.u(x), s.v(y));
            return true;
         } else {
            BarnProps prop = props ? BarnProps.hit(s.crop.imageX(x), s.crop.imageY(y)) : null;
            if (prop == null) {
               return false;
            } else {
               this.life.sendTo(clock, prop.chore, quiet);
               return true;
            }
         }
      } else {
         return false;
      }
   }

   boolean drag(FarmLayout.Rect r, double x, double y) {
      if (this.life.isDragging() && fits(r)) {
         BarnCompanion.Stage s = BarnCompanion.Stage.fit(r);
         this.life.move(now(), s.u(x), s.v(y));
         return true;
      } else {
         return false;
      }
   }

   boolean release(FarmLayout.Rect r, double x, double y) {
      if (this.life.isDragging() && fits(r)) {
         BarnCompanion.Stage s = BarnCompanion.Stage.fit(r);
         this.life.release(now(), s.u(x), s.v(y));
         BarnProps prop = this.allowProps && r.contains(x, y) ? BarnProps.hit(s.crop.imageX(x), s.crop.imageY(y)) : null;
         if (prop != null) {
            this.life.workAfterDrop(prop.chore, this.quietDrag);
         }

         return true;
      } else {
         return false;
      }
   }

   void cancelDrag() {
      this.life.cancelDrag(now());
   }

   void render(GuiGraphics g, Font font, FarmLayout.Rect r, boolean enabled, boolean quiet, boolean speech, boolean props, int tint) {
      if (fits(r) && enabled) {
         BarnyardLife.Pose p = this.life.pose(now(), quiet);
         BarnCompanion.Stage s = BarnCompanion.Stage.fit(r);
         if (props) {
            BarnProps active = p.held() || p.walking() || !(Math.abs(p.x() - p.chore().station) < 1.0E-5) || !quiet && !(p.beat() >= 1.65)
               ? null
               : BarnProps.forChore(p.chore());
            double progress = quiet ? 0.52 : Math.clamp((p.beat() * 1000.0 - 1650.0) / 4850.0, 0.0, 1.0);
            if (active != null && progress >= 0.3) {
               this.visited.add(active);
            }

            BarnProps.paint(g, r, active, progress, this.visited, tint);
         }

         int x = s.x(p.x());
         int y = s.y(p.lift());
         float z = s.scale;
         Minecraft mc = Minecraft.getInstance();
         PlayerSkin skin = mc.player == null ? DefaultPlayerSkin.get(mc.getGameProfile()) : mc.player.getSkin();
         Identifier atlas = skin.body().texturePath();
         g.enableScissor(r.x(), r.y(), r.right(), r.bottom() - 2);
         g.fill(x - Math.round(6.0F * z), s.floor - Math.round(2.0F * z), x + Math.round(6.0F * z), s.floor, 2016683560);
         g.fill(x - Math.round(8.0F * z), s.floor - Math.round(z), x + Math.round(8.0F * z), s.floor, 1379149352);
         g.pose().pushMatrix();
         g.pose().translate((float)x, (float)y);
         g.pose().scale(z, z);

         try {
            draw(g, atlas, skin.model() == PlayerModelType.SLIM, p, quiet);
         } finally {
            g.pose().popMatrix();
         }

         if (speech && p.words() != null) {
            bubble(g, font, r, x, y - Math.round(25.0F * z), p.words());
         }

         g.disableScissor();
      } else {
         this.cancelDrag();
      }
   }

   private static void piece(GuiGraphics g, Identifier a, int x, int y, int w, int h, int u, int v, int uw, int vh) {
      g.blit(RenderPipelines.GUI_TEXTURED, a, x, y, (float)u, (float)v, w, h, uw, vh, 64, 64);
   }

   private static void bodyPart(GuiGraphics g, Identifier a, int x, int y, int w, int h, int u, int v, int ou, int ov, int sw, int sh) {
      piece(g, a, x, y, w, h, u, v, sw, sh);
      piece(g, a, x, y, w, h, ou, ov, sw, sh);
   }

   private static void draw(GuiGraphics g, Identifier atlas, boolean slim, BarnyardLife.Pose p, boolean quiet) {
      double t = p.beat();
      boolean acting = !p.walking() && !p.held();
      int paw = !quiet && Math.sin(t * 5.0) > 0.0 ? 1 : 0;
      int step = p.walking() && Math.sin(t * 14.0) > 0.0 ? 1 : 0;
      int crouch = !acting || quiet || p.chore() != BarnyardLife.Chore.DIG && p.chore() != BarnyardLife.Chore.SOW ? 0 : paw;
      int headY = -22 + crouch + step;
      int torsoY = -11 + crouch + step;
      int armY = torsoY + 1 - (p.held() ? 2 : 0);
      int workArm = !acting || p.chore() != BarnyardLife.Chore.SNACK && p.chore() != BarnyardLife.Chore.MEND ? 0 : paw * 2 + 1;
      if (p.walking()) {
         workArm = step;
         armY -= 1 - step;
      }

      g.fill(-5, headY - 1, 5, headY, -12505551);
      g.fill(-7, headY + 1, -6, headY + 10, -12505551);
      g.fill(6, headY + 1, 7, headY + 10, -12505551);
      g.fill(-5, headY + 11, 5, headY + 12, -12505551);
      g.fill(-4, -5, 4, 0, -12505551);
      bodyPart(g, atlas, -4, -5 + step, 4, 5 - step, 4, 20, 4, 36, 4, 12);
      bodyPart(g, atlas, 0, -5, 4, 5 - step, 20, 52, 4, 52, 4, 12);
      g.fill(-4, -1, 0, 0, 1730880813);
      g.fill(0, -1 - step, 4, -step, 1730880813);
      bodyPart(g, atlas, -4, torsoY, 8, 7, 20, 20, 20, 36, 8, 12);
      int aw = slim ? 2 : 3;
      int sw = slim ? 3 : 4;
      bodyPart(g, atlas, -4 - aw, armY, aw, 5, 44, 20, 44, 36, sw, 12);
      bodyPart(g, atlas, 4, armY - workArm, aw, 5, 36, 52, 52, 52, sw, 12);
      piece(g, atlas, -6, headY, 12, 11, 8, 8, 8, 8);
      piece(g, atlas, -6, headY - 1, 12, 12, 40, 8, 8, 8);
      if (acting) {
         drawChore(g, p.chore(), quiet ? 0.0 : t, paw, workArm, quiet);
      }

      if (p.held()) {
         sprite(g, -10, -15, GLINT);
         sprite(g, 8, -20, GLINT);
      }
   }

   private static void sprite(GuiGraphics g, int x, int y, String[] rows) {
      for (int j = 0; j < rows.length; j++) {
         String row = rows[j];
         int i = 0;

         while (i < row.length()) {
            char c = row.charAt(i);
            int start = i++;

            while (i < row.length() && row.charAt(i) == c) {
               i++;
            }

            if (c != ' ') {
               g.fill(x + start, y + j, x + i, y + j + 1, PAL[Character.digit(c, 16)]);
            }
         }
      }
   }

   private static void drawChore(GuiGraphics g, BarnyardLife.Chore chore, double t, int beat, int reach, boolean still) {
      int bob = still ? 0 : (int)Math.round(Math.sin(t * 3.0));
      switch (chore) {
         case SOW:
            sprite(g, 5, -8, SEEDS);
            sprite(g, 10, -3, SPROUT);
            g.fill(9, -5 + beat, 10, -4 + beat, PAL[4]);
            break;
         case HOE:
            sprite(g, 6, -10 + beat, HOE);
            g.fill(8, -2, 13, -1, PAL[2]);
            break;
         case WATER:
            sprite(g, -12, -9, CAN);
            g.fill(-13, -3 + beat, -12, -2 + beat, PAL[9]);
            sprite(g, -15, -3, SPROUT);
            break;
         case DIG:
            sprite(g, 6, -9 + beat, SPADE);
            sprite(g, 10, -4 + beat, POTATO);
            break;
         case SNACK:
            sprite(g, 4, -11 - reach, POTATO);
            if (beat == 1) {
               g.fill(9, -12, 10, -11, PAL[5]);
            }
            break;
         case HAUL:
            sprite(g, -4, -8 + bob, BASKET);
            break;
         case SWEEP:
            sprite(g, 5, -9 + bob, BROOM);
            g.fill(12 + beat, -1, 15 + beat, 0, PAL[3]);
            break;
         case MEND:
            sprite(g, 6, -13 - reach, HAMMER);
            sprite(g, 8, -5, RAIL);
            break;
         case BUTTERFLY:
            sprite(g, 8 + bob, -19 + beat, MOTH);
            sprite(g, 9, -3, SPROUT);
            break;
         case LANTERN:
            if (!still) {
               g.fill(5, -9, 12, -2, 889176422);
            }

            sprite(g, 6, -9 + bob, LAMP);
      }
   }

   private static void bubble(GuiGraphics g, Font f, FarmLayout.Rect r, int cx, int top, String words) {
      float z = r.h() < 78 ? 0.77F : 0.91F;
      int w = Math.round((float)f.width(words) * z) + 8;
      if (w < r.w() - 6) {
         int h = Math.round(9.0F * z) + 5;
         int x = Math.clamp((long)(cx - w / 2), r.x() + 2, r.right() - w - 2);
         int y = Math.clamp((long)(top - h - 3), r.y() + 2, r.bottom() - h - 4);
         g.fill(x + 1, y, x + w - 1, y + h, -12505551);
         g.fill(x, y + 1, x + w, y + h - 1, -12505551);
         g.fill(x + 1, y + 1, x + w - 1, y + h - 1, -4667);
         int tail = Math.clamp((long)cx, x + 3, x + w - 4);
         g.fill(tail - 1, y + h - 1, tail + 2, y + h + 1, -12505551);
         g.fill(tail, y + h - 1, tail + 1, y + h, -4667);
         g.pose().pushMatrix();
         g.pose().translate((float)x + 4.0F, (float)y + 2.0F);
         g.pose().scale(z, z);
         g.drawString(f, words, 0, 0, -12505551, false);
         g.pose().popMatrix();
      }
   }

   private static record Stage(FarmGui.Crop crop, int left, int right, int floor, int loft, float scale) {
      static BarnCompanion.Stage fit(FarmLayout.Rect r) {
         float s = Math.clamp((float)r.h() / 80.0F, 0.76F, 1.8F);
         int pad = (int)Math.ceil((double)(13.0F * s));
         FarmGui.Crop crop = BarnBackdrop.art(r);
         int floor = Math.clamp((long)crop.screenY(445.0), r.y() + Math.round(24.0F * s), r.bottom() - 3);
         return new BarnCompanion.Stage(crop, r.x() + pad, r.right() - pad, floor, Math.max(1, floor - r.y() - Math.round(27.0F * s)), s);
      }

      int x(double f) {
         return Math.clamp((long)this.crop.screenX(1200.0 * f), this.left, this.right);
      }

      int y(double lift) {
         return (int)Math.round((double)this.floor - (double)this.loft * lift);
      }

      double u(double px) {
         return this.crop.imageX(px) / 1200.0;
      }

      double v(double py) {
         return ((double)this.floor - py) / (double)this.loft;
      }
   }
}
