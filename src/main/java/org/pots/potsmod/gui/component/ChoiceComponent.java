package org.pots.potsmod.gui.component;

import java.util.List;
import lombok.Generated;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FormattedCharSequence;
import org.pots.potsmod.config.setting.ChoiceSetting;
import org.pots.potsmod.gui.GuiStyle;
import org.pots.potsmod.gui.render.UiRect;
import org.pots.potsmod.gui.theme.GuiTheme;
import org.pots.potsmod.render.Render2D;

public class ChoiceComponent implements ConfigComponent {
   public static final int HEIGHT = 24;
   private static final int ARROW_WIDTH = 16;
   private static final int MIN_CONTROL_WIDTH = 104;
   private static final int CONTROL_HEIGHT = 14;
   private static final int ROW_SIDE_PADDING = 4;
   private static final int LABEL_GAP = 10;
   private final ChoiceSetting setting;
   private int x;
   private int y;
   private int width;
   private int height = 24;
   private Font lastFont;

   @Override
   public void setPosition(int x, int y, int width) {
      this.x = x;
      this.y = y;
      this.width = width;
   }

   @Override
   public void updateLabelLayout(Font font, int width) {
      this.width = width;
      List<FormattedCharSequence> lines = WrappedText.lines(font, this.setting.getTitle(), this.labelMaxWidth(width));
      this.height = WrappedText.rowHeight(font, lines, 24);
   }

   @Override
   public void render(GuiGraphics g, Font font, int mouseX, int mouseY, GuiTheme theme, int opacity) {
      this.updateLabelLayout(font, this.width);
      this.lastFont = font;
      int textColor = -1;
      List<FormattedCharSequence> lines = WrappedText.lines(font, this.setting.getTitle(), this.labelMaxWidth(this.width));
      WrappedText.draw(g, font, lines, this.x + 1, WrappedText.centeredY(this.y, this.height, WrappedText.height(font, lines)), textColor);
      UiRect control = this.controlRect(font);
      boolean hovered = mouseX >= control.x() && mouseX <= control.right() && mouseY >= control.y() && mouseY <= control.bottom();
      int controlBorder = hovered ? -12696741 : -14144708;
      Render2D.shaderRoundedSurface(g, control.x(), control.y(), control.width(), control.height(), 5, -15461090, controlBorder);
      g.fill(control.x() + 16, control.y() + 2, control.x() + 16 + 1, control.bottom() - 2, -14473934);
      g.fill(control.right() - 16 - 1, control.y() + 2, control.right() - 16, control.bottom() - 2, -14473934);
      int arrowColor = hovered ? theme.accentColor() : -7035976;
      int controlTextY = control.y() + Math.max(0, (control.height() - 9) / 2);
      g.drawString(font, GuiStyle.styled("<"), control.x() + 5, controlTextY, arrowColor, false);
      g.drawString(font, GuiStyle.styled(">"), control.right() - 9, controlTextY, arrowColor, false);
      String label = this.setting.displayValue(this.setting.get());
      int maxLabelWidth = control.width() - 32 - 4;
      if (GuiStyle.styledWidth(font, label) > maxLabelWidth) {
         while (!label.isEmpty() && GuiStyle.styledWidth(font, label + "...") > maxLabelWidth) {
            label = label.substring(0, label.length() - 1);
         }

         label = label + "...";
      }

      int labelWidth = GuiStyle.styledWidth(font, label);
      int labelX = control.x() + (control.width() - labelWidth) / 2;
      g.drawString(font, GuiStyle.styled(label), labelX, controlTextY, textColor, false);
   }

   @Override
   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (button != 0) {
         return false;
      } else {
         UiRect control = this.controlRect(this.lastFont != null ? this.lastFont : Minecraft.getInstance().font);
         if (!(mouseX < (double)control.x()) && !(mouseX > (double)control.right()) && !(mouseY < (double)control.y()) && !(mouseY > (double)control.bottom())) {
            if (mouseX <= (double)(control.x() + 16)) {
               this.setting.previous();
            } else if (mouseX >= (double)(control.right() - 16)) {
               this.setting.next();
            } else {
               this.setting.next();
            }

            return true;
         } else {
            return false;
         }
      }
   }

   private UiRect controlRect(Font font) {
      int controlX = this.x + (int)((float)this.width * 0.45F);
      int controlWidth = Math.max(104, this.x + this.width - 4 - controlX);
      int controlY = this.y + (this.height - 14) / 2;
      return new UiRect(controlX, controlY, controlWidth, 14);
   }

   private int labelMaxWidth(int width) {
      return Math.max(1, (int)((float)width * 0.45F) - 10 - 1);
   }

   @Generated
   public ChoiceComponent(ChoiceSetting setting) {
      this.setting = setting;
   }

   @Generated
   @Override
   public int getHeight() {
      return this.height;
   }
}
