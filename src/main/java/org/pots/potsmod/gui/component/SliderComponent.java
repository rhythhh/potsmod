package org.pots.potsmod.gui.component;

import java.util.List;
import java.util.Locale;
import lombok.Generated;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.util.FormattedCharSequence;
import org.pots.potsmod.config.setting.ConfigSetting;
import org.pots.potsmod.config.setting.FloatSetting;
import org.pots.potsmod.config.setting.IntSetting;
import org.pots.potsmod.gui.GuiStyle;
import org.pots.potsmod.gui.theme.GuiTheme;
import org.pots.potsmod.render.Render2D;

public class SliderComponent implements ConfigComponent {
   public static final int HEIGHT = 18;
   private static final int TRACK_HEIGHT = 4;
   private static final int GRABBER_SIZE = 8;
   private final ConfigSetting<?> setting;
   private final float min;
   private final float max;
   private final boolean isInt;
   private int x;
   private int y;
   private int width;
   private int trackX;
   private int trackWidth;
   private int height = 18;
   private boolean dragging;
   private float renderPercentage;
   private float dragSquish;
   private EditBox editBox;

   public SliderComponent(ConfigSetting<?> setting) {
      this.setting = setting;
      if (setting instanceof IntSetting intSetting) {
         this.min = (float)intSetting.getMin();
         this.max = (float)intSetting.getMax();
         this.isInt = true;
      } else {
         if (!(setting instanceof FloatSetting floatSetting)) {
            throw new IllegalArgumentException("SliderComponent requires IntSetting or FloatSetting");
         }

         this.min = floatSetting.getMin();
         this.max = floatSetting.getMax();
         this.isInt = false;
      }

      this.renderPercentage = this.getProgress();
   }

   public EditBox createEditBox(Font font, GuiTheme theme) {
      int inputHeight = Math.max(16, 9 + 4);
      this.editBox = new EditBox(font, 0, 0, 30, inputHeight, GuiStyle.styled(""));
      this.editBox.setBordered(false);
      this.editBox.setHeight(inputHeight);
      this.editBox.setTextColor(-1);
      this.editBox.setTextColorUneditable(-1);
      GuiStyle.applyFont(this.editBox, "");
      this.editBox.setValue(this.formatValue());
      this.editBox.setResponder(this::onTextChanged);
      return this.editBox;
   }

   @Override
   public List<EditBox> createEditBoxes(Font font, GuiTheme theme) {
      return List.of(this.createEditBox(font, theme));
   }

   private void onTextChanged(String text) {
      if (!this.dragging) {
         try {
            if (this.isInt) {
               int val = Integer.parseInt(text);
               val = Math.clamp((long)val, (int)this.min, (int)this.max);
               ((ConfigSetting<Integer>)this.setting).set(val);
            } else {
               float val = Float.parseFloat(text);
               val = Math.clamp(val, this.min, this.max);
               ((ConfigSetting<Float>)this.setting).set(val);
            }

            this.renderPercentage = this.getProgress();
         } catch (NumberFormatException var3) {
         }
      }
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
      int textColor = -1;
      int centerY = this.y + this.height / 2;
      List<FormattedCharSequence> lines = WrappedText.lines(font, this.setting.getTitle(), this.labelMaxWidth(this.width));
      WrappedText.draw(g, font, lines, this.x, WrappedText.centeredY(this.y, this.height, WrappedText.height(font, lines)), textColor);
      this.renderPercentage = this.getProgress();
      this.dragSquish *= 0.82F;
      String valueText = this.formatValue();
      int minBoxWidth = Math.max(30, GuiStyle.styledWidth(font, valueText) + 8);
      int valueWidth = Math.max(minBoxWidth, (int)((float)this.width * 0.15F));
      int valueX = this.x + this.width - valueWidth;
      int controlX = this.x + (int)((float)this.width * 0.45F);
      this.trackWidth = Math.max(50, valueX - 8 - controlX);
      this.trackX = controlX;
      int trackY = centerY - 2;
      Render2D.shaderRoundedRect(g, this.trackX, trackY, this.trackWidth, 4, 2, theme.sliderTrack());
      int filledWidth = Math.round(this.renderPercentage * (float)this.trackWidth);
      if (filledWidth > 0) {
         Render2D.shaderRoundedRect(g, this.trackX, trackY, Math.min(this.trackWidth, filledWidth), 4, 2, theme.accentColor());
      }

      float grabberCenterX = (float)this.trackX + this.renderPercentage * (float)this.trackWidth;
      int knobD = 8;
      int gx = Math.round(grabberCenterX - (float)knobD / 2.0F);
      int gy = centerY - knobD / 2;
      Render2D.shaderRoundedRect(g, gx, gy, knobD, knobD, knobD / 2, -1);
      Render2D.shaderRoundedRect(g, gx + 2, gy + 2, knobD - 4, knobD - 4, (knobD - 4) / 2, theme.accentColor());
      int boxHeight = this.editBox != null ? this.editBox.getHeight() : Math.max(18, 9 + 6);
      int boxY = centerY - boxHeight / 2;
      int boxBorder = this.editBox != null && this.editBox.isFocused() ? theme.accentColor() : -14013124;
      Render2D.shaderRoundedSurface(g, valueX, boxY, valueWidth, boxHeight, 5, -15461090, boxBorder);
      if (this.editBox != null) {
         boolean active = opacity > 10;
         this.editBox.visible = active;
         this.editBox.active = active;
         this.editBox.setEditable(active);
         if (!this.editBox.isFocused()) {
            this.editBox.setValue(valueText);
            this.editBox.moveCursorToStart(false);
         }

         GuiStyle.layoutBorderlessEditBox(this.editBox, font, valueX + 6, boxY, valueWidth - 12, boxHeight);
      } else {
         int textWidth = GuiStyle.styledWidth(font, valueText);
         g.drawString(font, GuiStyle.styled(valueText), valueX + (valueWidth - textWidth) / 2, centerY - 9 / 2 + 1, textColor, false);
      }
   }

   @Override
   public void updateClipVisibility(int clipTop, int clipBottom) {
      if (this.editBox != null) {
         int centerY = this.y + this.height / 2;
         int editY = centerY - this.editBox.getHeight() / 2;
         int editBottom = editY + this.editBox.getHeight();
         boolean visible = editY >= clipTop && editBottom <= clipBottom;
         if (!visible) {
            this.hide();
         }
      }
   }

   @Override
   public void hide() {
      if (this.editBox != null) {
         this.editBox.setX(-300);
         this.editBox.setY(-300);
         this.editBox.setFocused(false);
         this.editBox.visible = false;
         this.editBox.active = false;
         this.editBox.setEditable(false);
      }
   }

   @Override
   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (button == 0
         && mouseX >= (double)(this.trackX - 3)
         && mouseX <= (double)(this.trackX + this.trackWidth + 3)
         && mouseY >= (double)this.y
         && mouseY <= (double)(this.y + this.height)) {
         this.dragging = true;
         this.updateValueFromMouse(mouseX);
         return true;
      } else {
         return false;
      }
   }

   @Override
   public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
      if (this.dragging) {
         this.dragSquish = Math.min(3.0F, this.dragSquish + (float)Math.abs(deltaX) * 0.35F);
         this.updateValueFromMouse(mouseX);
         return true;
      } else {
         return false;
      }
   }

   @Override
   public boolean mouseReleased(double mouseX, double mouseY, int button) {
      if (this.dragging) {
         this.dragging = false;
         return true;
      } else {
         return false;
      }
   }

   private float getProgress() {
      if (this.max == this.min) {
         return 0.0F;
      } else {
         Number value = (Number)this.setting.get();
         return Math.clamp((value.floatValue() - this.min) / (this.max - this.min), 0.0F, 1.0F);
      }
   }

   private String formatValue() {
      return this.isInt
         ? Integer.toString(((Number)this.setting.get()).intValue())
         : String.format(Locale.ROOT, "%.2f", ((Number)this.setting.get()).floatValue());
   }

   private int labelMaxWidth(int width) {
      return Math.max(1, (int)((float)width * 0.45F) - 10);
   }

   private void updateValueFromMouse(double mouseX) {
      float percent = (float)((mouseX - (double)this.trackX) / (double)this.trackWidth);
      percent = Math.clamp(percent, 0.0F, 1.0F);
      if (this.isInt) {
         int value = Math.round(this.min + percent * (this.max - this.min));
         ((ConfigSetting<Integer>)this.setting).set(value);
      } else {
         float value = this.min + percent * (this.max - this.min);
         ((ConfigSetting<Float>)this.setting).set(value);
      }
   }

   @Generated
   @Override
   public int getHeight() {
      return this.height;
   }
}
