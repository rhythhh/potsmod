package org.pots.potsmod.gui.component;

import java.util.List;
import lombok.Generated;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FormattedCharSequence;
import org.pots.potsmod.config.setting.ButtonSetting;
import org.pots.potsmod.gui.GuiStyle;
import org.pots.potsmod.gui.theme.GuiTheme;
import org.pots.potsmod.render.Render2D;

public class ButtonComponent implements ConfigComponent {
   public static final int HEIGHT = 18;
   private static final int BUTTON_WIDTH = 60;
   private static final int BUTTON_HEIGHT = 14;
   private static final int BUTTON_RIGHT_PADDING = 4;
   private static final int LABEL_CONTROL_GAP = 8;
   private final ButtonSetting setting;
   private int x;
   private int y;
   private int width;
   private int height = 18;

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
      this.height = WrappedText.rowHeight(font, lines, 18);
   }

   @Override
   public void render(GuiGraphics g, Font font, int mouseX, int mouseY, GuiTheme theme, int opacity) {
      this.updateLabelLayout(font, this.width);
      int textColor = -1;
      int centerY = this.y + this.height / 2;
      List<FormattedCharSequence> lines = WrappedText.lines(font, this.setting.getTitle(), this.labelMaxWidth(this.width));
      WrappedText.draw(g, font, lines, this.x, WrappedText.centeredY(this.y, this.height, WrappedText.height(font, lines)), textColor);
      int buttonX = this.x + this.width - 60 - 4;
      int buttonY = centerY - 7;
      boolean hovered = mouseX >= buttonX && mouseX <= buttonX + 60 && mouseY >= buttonY && mouseY <= buttonY + 14;
      int btnBg = hovered ? Render2D.withAlpha(theme.accentColor(), 35) : -15461090;
      int btnBorder = hovered ? theme.accentColor() : -14144708;
      Render2D.shaderRoundedSurface(g, buttonX, buttonY, 60, 14, 4, btnBg, btnBorder);
      String btnText = this.setting.getButtonText();
      if (btnText != null) {
         int tw = font.width(GuiStyle.styled(btnText));
         g.drawString(font, GuiStyle.styled(btnText), buttonX + (60 - tw) / 2, buttonY + (14 - 9) / 2 + 1, textColor, false);
      }
   }

   @Override
   public boolean mouseClicked(double mx, double my, int button) {
      if (button == 0) {
         int centerY = this.y + this.height / 2;
         int buttonX = this.x + this.width - 60 - 4;
         int buttonY = centerY - 7;
         if (mx >= (double)buttonX && mx <= (double)(buttonX + 60) && my >= (double)buttonY && my <= (double)(buttonY + 14)) {
            Runnable action = this.setting.get();
            if (action != null) {
               action.run();
            }

            return true;
         }
      }

      return false;
   }

   private int labelMaxWidth(int width) {
      return Math.max(1, width - 60 - 4 - 8);
   }

   @Generated
   public ButtonComponent(ButtonSetting setting) {
      this.setting = setting;
   }

   @Generated
   @Override
   public int getHeight() {
      return this.height;
   }
}
