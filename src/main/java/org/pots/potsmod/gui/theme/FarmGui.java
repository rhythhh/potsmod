package org.pots.potsmod.gui.theme;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.pots.potsmod.gui.GuiStyle;

public final class FarmGui {
   public static final int INK = -15263461;
   public static final int SURFACE = -14343127;
   public static final int PANEL = -14079956;
   public static final int RAIL = -14272722;
   public static final int GOLD = -1655433;
   public static final int CREAM = -4916;
   public static final int SECONDARY = -3095628;
   public static final int MUTED = -4870748;
   public static final int RULE = -11975350;
   public static final int COPPER = -7966630;
   public static final int HOVER = -12500169;
   public static final int CONTROL = -14934494;
   public static final GuiTheme PALETTE = new GuiTheme(-14343127, -14079956, -4916, -3095628, -4870748, -13619152, -1655433, -1878257392, -14934494, -7966630);
   private static final Identifier SPRITES = Identifier.fromNamespaceAndPath("potsmod", "textures/gui/farm-icons.png");
   private static final Identifier BARN = Identifier.fromNamespaceAndPath("potsmod", "textures/gui/farm-banner.png");
   private static final int TILE = 16;
   private static final int ATLAS = 64;
   private static final int ART_W = 1200;
   private static final int ART_H = 680;

   private FarmGui() {
   }

   public static void sprite(GuiGraphics g, FarmGui.Icon icon, int x, int y, int size) {
      int slot = icon.ordinal();
      g.blit(RenderPipelines.GUI_TEXTURED, SPRITES, x, y, (float)(slot % 4 * 16), (float)(slot / 4 * 16), size, size, 16, 16, 64, 64);
   }

   public static FarmGui.Crop barnCrop(int x, int y, int w, int h) {
      int rw = Math.min(1200, Math.max(1, (int)Math.round(680.0 * (double)w / (double)h)));
      int rh = Math.min(680, Math.max(1, (int)Math.round(1200.0 * (double)h / (double)w)));
      return new FarmGui.Crop(x, y, w, h, Math.clamp((long)(740 - rw / 2), 0, 1200 - rw), Math.clamp((long)(294 - rh / 2), 0, 680 - rh), rw, rh);
   }

   public static void banner(GuiGraphics g, int x, int y, int w, int h) {
      if (w > 0 && h > 0) {
         FarmGui.Crop c = barnCrop(x, y, w, h);
         g.blit(RenderPipelines.GUI_TEXTURED, BARN, x, y, (float)c.sx, (float)c.sy, w, h, c.sw, c.sh, 1200, 680);
      }
   }

   public static void frame(GuiGraphics g, int x, int y, int w, int h, int fill) {
      if (w >= 12 && h >= 12) {
         pixelBox(g, x + 2, y + 3, w, h, -1878325237, 4);
         pixelBox(g, x, y, w, h, -15263461, 4);
         pixelBox(g, x + 1, y + 1, w - 2, h - 2, -8236492, 3);
         pixelBox(g, x + 2, y + 2, w - 4, h - 4, -4356271, 2);
         pixelBox(g, x + 3, y + 3, w - 6, h - 6, -11785438, 1);
         g.fill(x + 4, y + 4, x + w - 4, y + h - 4, fill);
         rivet(g, x + 3, y + 3);
         rivet(g, x + w - 6, y + 3);
         rivet(g, x + 3, y + h - 6);
         rivet(g, x + w - 6, y + h - 6);
      }
   }

   public static void binding(GuiGraphics g, int x, int y, int h) {
      if (h >= 40) {
         g.fill(x, y, x + 3, y + h, -15260386);

         for (int i = 1; i <= 3; i++) {
            int by = y + h * i / 4;
            g.fill(x - 1, by, x + 4, by + 3, -14670056);
            g.fill(x, by, x + 4, by + 1, -3033708);
            g.fill(x + 2, by + 1, x + 4, by + 2, -7112870);
         }
      }
   }

   public static void leafTag(GuiGraphics g, int x, int y, int h) {
      if (h >= 8) {
         g.fill(x, y + 2, x + 3, y + h - 2, -7560845);
         g.fill(x + 1, y + 1, x + 3, y + 4, -3944815);
         g.fill(x + 3, y + h / 2 - 1, x + 5, y + h / 2 + 1, -7560845);
      }
   }

   public static void sprig(GuiGraphics g, int x, int y) {
      String[] pattern = new String[]{
         ".........a....",
         "...aa...aba...",
         "..acba...a....",
         "...aa...s.....",
         ".....s..s.....",
         "......ss..dd..",
         "...dd..s.ded..",
         "..ded..ssd....",
         "...ddd.s......",
         "......ss......",
         "....ss........",
         "...s.........."
      };

      for (int j = 0; j < pattern.length; j++) {
         for (int i = 0; i < pattern[j].length(); i++) {
            int color = switch (pattern[j].charAt(i)) {
               case 'a' -> -3229752;
               case 'b' -> -1655433;
               case 'c' -> -4916;
               case 'd' -> -10058392;
               case 'e' -> -6510980;
               default -> 0;
               case 's' -> -7759508;
            };
            if (color != 0) {
               g.fill(x + i * 2, y + j * 2, x + i * 2 + 2, y + j * 2 + 2, color);
            }
         }
      }
   }

   public static void toolFrame(GuiGraphics g, Font f, int x, int y, int w, int h, String title) {
      frame(g, x, y, w, h, -14343127);
      if (h >= 28 && w >= 32) {
         g.fill(x + 4, y + 4, x + w - 4, y + 25, -14272722);
         leafTag(g, x + 8, y + 7, 12);
         text(g, f, title, x + 19, y + 10, w - 32, -4916);
         divider(g, x + 4, y + 25, w - 8);
      }
   }

   public static void emptyPage(GuiGraphics g, Font f, int x, int y, int w, int h, FarmGui.Icon icon, String title, String hint) {
      if (w >= 64 && h >= 36) {
         int cy = y + h / 2;
         sprite(g, icon, x + w / 2 - 9, cy - 26, 18);
         centered(g, f, title, x + 5, cy - 4, w - 10, 13, -4916);
         centered(g, f, hint, x + 5, cy + 11, w - 10, 13, -3095628);
      }
   }

   private static void rivet(GuiGraphics g, int x, int y) {
      g.fill(x, y, x + 3, y + 3, -8631248);
      g.fill(x, y, x + 2, y + 2, -1655433);
      g.fill(x, y, x + 1, y + 1, -4916);
   }

   public static void pixelBox(GuiGraphics g, int x, int y, int w, int h, int fill, int cut) {
      if (w > 0 && h > 0) {
         int c = Math.max(0, Math.min(cut, (Math.min(w, h) - 1) / 2));
         if (c == 0) {
            g.fill(x, y, x + w, y + h, fill);
         } else {
            g.fill(x, y + c, x + w, y + h - c, fill);
            g.fill(x + c, y, x + w - c, y + c, fill);
            g.fill(x + c, y + h - c, x + w - c, y + h, fill);
         }
      }
   }

   public static void inset(GuiGraphics g, int x, int y, int w, int h, int fill, int edge) {
      pixelBox(g, x, y, w, h, edge, 2);
      pixelBox(g, x + 1, y + 1, w - 2, h - 2, fill, 1);
   }

   public static void edge(GuiGraphics g, int x, int y, int w, int h, int radius, int fill, int color) {
      inset(g, x, y, w, h, fill, color);
   }

   public static void divider(GuiGraphics g, int x, int y, int w) {
      if (w > 0) {
         g.fill(x, y, x + w, y + 1, -11975350);
      }
   }

   public static void heading(GuiGraphics g, Font font, String text, int x, int y, int maxWidth, float scale, int color) {
      if (maxWidth > 0) {
         g.pose().pushMatrix();
         g.pose().translate((float)x, (float)y);
         g.pose().scale(scale, scale);
         text(g, font, text, 0, 0, (int)((float)maxWidth / scale), color);
         g.pose().popMatrix();
      }
   }

   public static void text(GuiGraphics g, Font font, String text, int x, int y, int maxWidth, int color) {
      if (maxWidth > 0 && text != null && !text.isEmpty()) {
         Component styled = GuiStyle.styled(text);
         if (font.width(styled) <= maxWidth) {
            g.drawString(font, styled, x, y, color, false);
         } else {
            Component tail = GuiStyle.styled("…");
            int room = maxWidth - font.width(tail);
            if (room > 0) {
               Component clipped = Component.literal("")
                  .append(font.substrByWidth(styled, room).getString().stripTrailing())
                  .append("…")
                  .withStyle(styled.getStyle());
               g.drawString(font, clipped, x, y, color, false);
            }
         }
      }
   }

   public static void centered(GuiGraphics g, Font font, String text, int x, int y, int w, int h, int color) {
      int span = Math.min(w, GuiStyle.styledWidth(font, text));
      text(g, font, text, x + (w - span) / 2, y + (h - 9) / 2 + 1, w, color);
   }

   public static void toggle(GuiGraphics g, int x, int y, boolean on, boolean focused) {
      inset(g, x, y + 1, 35, 13, on ? -12364755 : -13227734, focused ? -1655433 : (on ? -8284326 : -7836063));
      int knobX = x + (on ? 22 : 0);
      inset(g, knobX, y - 1, 13, 17, on ? -1323374 : -5663099, -15263461);
      g.fill(knobX + 1, y, knobX + 12, y + 2, on ? -4916 : -3952739);
      g.fill(knobX + 5, y + 4, knobX + 6, y + 11, -6980512);
      g.fill(knobX + 8, y + 4, knobX + 9, y + 11, -6980512);
      sprite(g, on ? FarmGui.Icon.CHECK : FarmGui.Icon.CROSS, x + (on ? 4 : 16), y - 1, 16);
   }

   public static void swatch(GuiGraphics g, int x, int y, int w, int h, int rgb, boolean focus) {
      inset(g, x, y, w, h, -15263461, focus ? -1655433 : -7966630);
      g.fill(x + 2, y + 2, x + w - 2, y + h - 2, 0xFF000000 | rgb);
      g.fill(x + 2, y + 2, x + w - 2, y + 4, 1157627903);
      g.fill(x + 2, y + h - 4, x + w - 2, y + h - 2, 855638016);
   }

   public static record Crop(int x, int y, int w, int h, int sx, int sy, int sw, int sh) {
      public double imageX(double screen) {
         return (double)this.sx + (screen - (double)this.x) * (double)this.sw / (double)this.w;
      }

      public double imageY(double screen) {
         return (double)this.sy + (screen - (double)this.y) * (double)this.sh / (double)this.h;
      }

      public int screenX(double image) {
         return this.x + (int)Math.round((image - (double)this.sx) * (double)this.w / (double)this.sw);
      }

      public int screenY(double image) {
         return this.y + (int)Math.round((image - (double)this.sy) * (double)this.h / (double)this.sh);
      }
   }

   public static enum Icon {
      POTATO,
      GRID,
      SLIDERS,
      SHIELD,
      CHAT,
      HUD,
      IGNORE,
      KEYS,
      SEARCH,
      NEXT,
      PREV,
      PIN,
      FLAG,
      CHECK,
      CROSS,
      DIAMOND;
   }
}
