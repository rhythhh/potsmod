package org.pots.potsmod.gui.component;

import java.util.List;
import lombok.Generated;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import org.pots.potsmod.config.setting.ChoiceSetting;
import org.pots.potsmod.gui.GuiStyle;
import org.pots.potsmod.render.Render2D;

public class DropdownControl {
   public static final int HEIGHT = 18;
   private static final int CHEVRON_WIDTH = 12;
   private final ChoiceSetting setting;
   private boolean open;
   private int x;
   private int y;
   private int width;

   public DropdownControl(ChoiceSetting setting) {
      this.setting = setting;
   }

   public void setPosition(int x, int y, int width) {
      this.x = x;
      this.y = y;
      this.width = width;
   }

   public void renderButton(GuiGraphics g, Font font, int mouseX, int mouseY) {
      boolean hovered = this.isOverButton((double)mouseX, (double)mouseY);
      int bg = hovered ? -14279660 : -14937074;
      int border = this.open ? -1726389 : (hovered ? 1441114187 : 901085762);
      Render2D.shaderRoundedSurface(g, this.x, this.y, this.width, 18, 4, bg, border);
      String display = this.setting.displayValue(this.setting.get());
      int maxTextW = this.width - 12 - 8;
      if (font.width(GuiStyle.styled(display)) > maxTextW) {
         while (!display.isEmpty() && font.width(GuiStyle.styled(display + "...")) > maxTextW) {
            display = display.substring(0, display.length() - 1);
         }

         display = display + "...";
      }

      int textY = this.y + (18 - 9) / 2 + 1;
      g.drawString(font, GuiStyle.styled(display), this.x + 6, textY, -2588, false);
      int cx = this.x + this.width - 9;
      int cy = this.y + 9;
      if (this.open) {
         g.fill(cx - 3, cy + 1, cx + 4, cy + 2, -8230057);
         g.fill(cx - 2, cy, cx + 3, cy + 1, -8230057);
         g.fill(cx - 1, cy - 1, cx + 2, cy, -8230057);
      } else {
         g.fill(cx - 3, cy - 1, cx + 4, cy, -8230057);
         g.fill(cx - 2, cy, cx + 3, cy + 1, -8230057);
         g.fill(cx - 1, cy + 1, cx + 2, cy + 2, -8230057);
      }
   }

   public void renderPopup(GuiGraphics g, Font font, int mouseX, int mouseY) {
      if (this.open) {
         List<String> options = this.setting.getOptions();
         int itemH = 16;
         int totalH = options.size() * itemH + 4;
         int popupY = this.y + 18 + 2;
         Render2D.shaderRoundedSurface(g, this.x, popupY, this.width, totalH, 4, -15461356, 822083583);

         for (int i = 0; i < options.size(); i++) {
            String opt = options.get(i);
            int iy = popupY + 2 + i * itemH;
            boolean hovered = mouseX >= this.x && mouseX <= this.x + this.width && mouseY >= iy && mouseY < iy + itemH;
            boolean selected = opt.equals(this.setting.get());
            if (hovered) {
               Render2D.shaderRoundedRect(g, this.x + 2, iy, this.width - 4, itemH, 3, -14277082);
            }

            int textColor = selected ? -5963 : (hovered ? -3355444 : -8230057);
            String label = this.setting.displayValue(opt);
            int maxLabelW = Math.max(10, this.width - 12);
            if (font.width(GuiStyle.styled(label)) > maxLabelW) {
               while (!label.isEmpty() && font.width(GuiStyle.styled(label + "...")) > maxLabelW) {
                  label = label.substring(0, label.length() - 1);
               }

               label = label + "...";
            }

            g.drawString(font, GuiStyle.styled(label), this.x + 6, iy + (itemH - 9) / 2 + 1, textColor, false);
         }
      }
   }

   public boolean isOverButton(double mx, double my) {
      return mx >= (double)this.x && mx <= (double)(this.x + this.width) && my >= (double)this.y && my <= (double)(this.y + 18);
   }

   public boolean isOverPopup(double mx, double my) {
      if (!this.open) {
         return false;
      } else {
         int itemH = 16;
         int totalH = this.setting.getOptions().size() * itemH + 4;
         int popupY = this.y + 18 + 2;
         return mx >= (double)this.x && mx <= (double)(this.x + this.width) && my >= (double)popupY && my <= (double)(popupY + totalH);
      }
   }

   public boolean mouseClicked(double mx, double my, int button) {
      if (button != 0) {
         return false;
      } else if (this.isOverButton(mx, my)) {
         this.open = !this.open;
         return true;
      } else {
         if (this.open && this.isOverPopup(mx, my)) {
            int itemH = 16;
            int popupY = this.y + 18 + 2;
            int index = (int)((my - (double)popupY - 2.0) / (double)itemH);
            List<String> options = this.setting.getOptions();
            if (index >= 0 && index < options.size()) {
               this.setting.set(options.get(index));
               this.open = false;
               return true;
            }
         }

         if (this.open) {
            this.open = false;
            return true;
         } else {
            return false;
         }
      }
   }

   @Generated
   public boolean isOpen() {
      return this.open;
   }

   @Generated
   public void setOpen(boolean open) {
      this.open = open;
   }
}
