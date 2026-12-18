package org.pots.potsmod.gui.component;

import java.util.List;
import lombok.Generated;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FormattedCharSequence;
import org.pots.potsmod.config.setting.BooleanSetting;
import org.pots.potsmod.gui.theme.GuiTheme;
import org.pots.potsmod.render.Render2D;

public class BooleanComponent implements ConfigComponent {
   public static final int HEIGHT = 18;
   private static final int SWITCH_WIDTH = 24;
   private static final int SWITCH_HEIGHT = 12;
   private static final int SWITCH_RIGHT_PADDING = 4;
   private static final int LABEL_CONTROL_GAP = 8;
   private final BooleanSetting setting;
   private int x;
   private int y;
   private int width;
   private int height = 18;
   private float animAmount = -1.0F;

   public static int switchWidth() {
      return 24;
   }

   public static int switchHeight() {
      return 12;
   }

   public static int switchX(int x, int width) {
      return x + width - 24 - 4;
   }

   public static int switchY(int centerY) {
      return centerY - 6;
   }

   public static boolean isOverSwitch(double mouseX, double mouseY, int switchX, int switchY) {
      return mouseX >= (double)switchX && mouseX <= (double)(switchX + 24) && mouseY >= (double)switchY && mouseY <= (double)(switchY + 12);
   }

   public static void renderToggle(GuiGraphics g, GuiTheme theme, int switchX, int switchY, float animAmount, int opacity) {
      int offTrack = -14671058;
      int offBorder = -13749694;
      int onTrack = theme.accentColor();
      int onBorder = Render2D.withAlpha(theme.accentColor(), 220);
      int trackColor = Render2D.lerpColor(offTrack, onTrack, animAmount);
      int borderColor = Render2D.lerpColor(offBorder, onBorder, animAmount);
      Render2D.shaderRoundedSurface(g, switchX, switchY, 24, 12, 6, trackColor, borderColor);
      int knobSize = 8;
      int knobY = switchY + 2;
      int knobXStart = switchX + 2;
      int knobXEnd = switchX + 24 - 2 - knobSize;
      int knobX = Math.round((float)knobXStart + animAmount * (float)(knobXEnd - knobXStart));
      int knobColor = Render2D.lerpColor(-7035976, -1, animAmount);
      Render2D.shaderRoundedRect(g, knobX, knobY, knobSize, knobSize, knobSize / 2, knobColor);
   }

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
      int centerY = this.y + this.height / 2;
      boolean active = Boolean.TRUE.equals(this.setting.get());
      this.animAmount = this.animate(active);
      int textColor = -1;
      List<FormattedCharSequence> lines = WrappedText.lines(font, this.setting.getTitle(), this.labelMaxWidth(this.width));
      WrappedText.draw(g, font, lines, this.x, WrappedText.centeredY(this.y, this.height, WrappedText.height(font, lines)), textColor);
      renderToggle(g, theme, switchX(this.x, this.width), switchY(centerY), this.animAmount, opacity);
   }

   @Override
   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (button == 0
         && mouseX >= (double)this.x
         && mouseX <= (double)(this.x + this.width)
         && mouseY >= (double)this.y
         && mouseY <= (double)(this.y + this.height)) {
         this.setting.set(Boolean.valueOf(!Boolean.TRUE.equals(this.setting.get())));
         return true;
      } else {
         return false;
      }
   }

   private float animate(boolean active) {
      if (this.animAmount < 0.0F) {
         this.animAmount = active ? 1.0F : 0.0F;
      }

      this.animAmount = (this.animAmount * 4.0F + (active ? 1.0F : 0.0F)) / 5.0F;
      return this.animAmount;
   }

   private int labelMaxWidth(int width) {
      return Math.max(1, width - 24 - 4 - 8);
   }

   @Generated
   public BooleanComponent(BooleanSetting setting) {
      this.setting = setting;
   }

   @Generated
   @Override
   public int getHeight() {
      return this.height;
   }
}
