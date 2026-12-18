package org.pots.potsmod.gui.component;

import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.util.FormattedCharSequence;
import org.pots.potsmod.config.setting.ColorSetting;
import org.pots.potsmod.gui.GuiStyle;
import org.pots.potsmod.gui.render.GradientQuad;
import org.pots.potsmod.gui.render.UiRect;
import org.pots.potsmod.gui.theme.GuiTheme;
import org.pots.potsmod.render.Render2D;

public class ColorPickerComponent implements ConfigComponent {
   public static final int CLOSED_HEIGHT = 18;
   public static final int OPENED_HEIGHT = 116;
   private static final int SWATCH_SIZE = 12;
   private static final int SWATCH_RIGHT_PADDING = 4;
   private static final int HEX_WIDTH = 50;
   private static final int HEX_GAP = 8;
   private static final int LABEL_CONTROL_GAP = 8;
   private static final int PICKER_PANEL_GAP = 2;
   private static final int PICKER_BOTTOM_PADDING = 4;
   private final ColorSetting setting;
   private boolean expanded;
   private float hue;
   private float saturation;
   private float value;
   private boolean draggingSV;
   private boolean draggingHue;
   private boolean syncingHexInput;
   private int x;
   private int y;
   private int width;
   private int closedHeight = 18;
   private EditBox hexInput;

   public ColorPickerComponent(ColorSetting setting) {
      this.setting = setting;
      float[] hsv = Render2D.rgbToHsv(setting.get() & 16777215);
      this.hue = hsv[0];
      this.saturation = hsv[1];
      this.value = hsv[2];
   }

   public EditBox createEditBox(Font font, GuiTheme theme) {
      int inputHeight = Math.max(16, 9 + 4);
      this.hexInput = new EditBox(font, 0, 0, 46, inputHeight, GuiStyle.styled("Hex"));
      this.hexInput.setBordered(false);
      this.hexInput.setHeight(inputHeight);
      this.hexInput.setTextColor(-1);
      GuiStyle.applyFont(this.hexInput, "Hex");
      this.setHexInputValue(this.hex(this.setting.get() & 16777215));
      this.hexInput.setResponder(this::onHexChanged);
      return this.hexInput;
   }

   @Override
   public List<EditBox> createEditBoxes(Font font, GuiTheme theme) {
      return List.of(this.createEditBox(font, theme));
   }

   private String getHex() {
      return this.hex(this.currentRgb());
   }

   private String hex(int rgb) {
      return String.format("#%06X", rgb & 16777215);
   }

   private void onHexChanged(String text) {
      if (!this.syncingHexInput) {
         if (!this.draggingHue && !this.draggingSV) {
            if (text.startsWith("#")) {
               text = text.substring(1);
            }

            if (text.length() == 6) {
               try {
                  int rgb = Integer.parseInt(text, 16);
                  this.syncHsvFromRgb(rgb);
                  this.commitColor(rgb);
               } catch (NumberFormatException var3) {
               }
            }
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
   public int getHeight() {
      return this.expanded ? this.closedHeight + this.openedExtraHeight() : this.closedHeight;
   }

   @Override
   public void updateLabelLayout(Font font, int width) {
      this.width = width;
      List<FormattedCharSequence> lines = WrappedText.lines(font, this.setting.getTitle(), this.labelMaxWidth(width));
      this.closedHeight = WrappedText.rowHeight(font, lines, 18);
   }

   @Override
   public void render(GuiGraphics g, Font font, int mouseX, int mouseY, GuiTheme theme, int opacity) {
      this.syncFromSettingIfIdle();
      this.updateLabelLayout(font, this.width);
      int textColor = -1;
      int centerY = this.y + this.closedHeight / 2;
      List<FormattedCharSequence> lines = WrappedText.lines(font, this.setting.getTitle(), this.labelMaxWidth(this.width));
      WrappedText.draw(g, font, lines, this.x, WrappedText.centeredY(this.y, this.closedHeight, WrappedText.height(font, lines)), textColor);
      int swatchX = this.swatchX();
      int swatchY = centerY - 6;
      int currentColor = 0xFF000000 | Render2D.hsvToRgb(this.hue, this.saturation, this.value);
      Render2D.shaderRoundedSurface(g, swatchX - 1, swatchY - 1, 14, 14, 4, currentColor, this.expanded ? theme.accentColor() : -14144708);
      int hexX = this.hexX();
      int hexHeight = this.hexInput != null ? this.hexInput.getHeight() : Math.max(18, 9 + 6);
      int hexY = centerY - hexHeight / 2;
      if (this.hexInput != null) {
         int border = this.hexInput.isFocused() ? theme.accentColor() : -14144708;
         Render2D.shaderRoundedSurface(g, hexX, hexY, 50, hexHeight, 5, -15461090, border);
         boolean active = opacity > 10;
         this.hexInput.visible = active;
         this.hexInput.active = active;
         this.hexInput.setEditable(active);
         if (!this.hexInput.isFocused()) {
            this.setHexInputValue(this.getHex());
            this.hexInput.moveCursorToStart(false);
         }

         GuiStyle.layoutBorderlessEditBox(this.hexInput, font, hexX + 6, hexY, 38, hexHeight);
      }

      if (this.expanded) {
         int panelX = this.x + 4;
         int panelY = this.pickerPanelY();
         int panelW = this.width - 8;
         int panelH = this.pickerPanelHeight();
         Render2D.shaderRoundedSurface(g, panelX, panelY, panelW, panelH, 6, -15461090, -14144708);
         int svX = panelX + 4;
         int svY = panelY + 4;
         int svW = panelW - 8;
         int svH = 70;
         this.renderSVField(g, svX, svY, svW, svH, 255);
         Render2D.outline(g, new UiRect(svX - 1, svY - 1, svW + 2, svH + 2), -14144708);
         int crossX = svX + Math.round(this.saturation * (float)svW);
         int crossY = svY + Math.round((1.0F - this.value) * (float)svH);
         Render2D.circle(g, crossX, crossY, 6, -1);
         Render2D.circle(g, crossX, crossY, 4, currentColor);
         int hueX = panelX + 4;
         int hueY = svY + svH + 6;
         int hueW = panelW - 8;
         int hueH = 8;
         this.renderHueBar(g, hueX, hueY, hueW, hueH, 255);
         Render2D.outline(g, new UiRect(hueX - 1, hueY - 1, hueW + 2, hueH + 2), -1);
         float huePointer = this.hue / 360.0F * (float)hueW;
         int markerX = hueX + Math.round(huePointer);
         Render2D.shaderRoundedRect(g, markerX - 2, hueY - 1, 4, hueH + 2, 2, -1);
      }
   }

   private void renderSVField(GuiGraphics g, int fx, int fy, int fw, int fh, int opacity) {
      g.guiRenderState
         .submitGuiElement(
            new GradientQuad(g.pose(), fx, fx + fw, fy, fy + fh, g.scissorStack.peek(), Render2D.withAlpha(Render2D.hsvToRgb(this.hue, 1.0F, 1.0F), opacity))
         );
   }

   private void renderHueBar(GuiGraphics g, int bx, int by, int bw, int bh, int opacity) {
      for (int i = 0; i < bw; i++) {
         float h = (float)i / (float)bw * 360.0F;
         int color = Render2D.withAlpha(Render2D.hsvToRgb(h, 1.0F, 1.0F), opacity);
         g.fill(bx + i, by, bx + i + 1, by + bh, color);
      }
   }

   @Override
   public void updateClipVisibility(int clipTop, int clipBottom) {
      if (this.hexInput != null) {
         int centerY = this.y + this.closedHeight / 2;
         int editY = centerY - this.hexInput.getHeight() / 2;
         int editBottom = editY + this.hexInput.getHeight();
         boolean visible = editY >= clipTop && editBottom <= clipBottom;
         if (!visible) {
            this.hide();
         }
      }
   }

   @Override
   public void hide() {
      if (this.hexInput != null) {
         this.hexInput.setX(-300);
         this.hexInput.setY(-300);
         this.hexInput.setFocused(false);
         this.hexInput.visible = false;
         this.hexInput.active = false;
         this.hexInput.setEditable(false);
      }
   }

   @Override
   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (button != 0) {
         return false;
      } else {
         this.syncFromSettingIfIdle();
         if (mouseX >= (double)this.x && mouseX <= (double)(this.x + this.width) && mouseY >= (double)this.y && mouseY <= (double)(this.y + this.closedHeight)) {
            if (mouseX >= (double)this.hexX() && mouseX <= (double)(this.hexX() + 50)) {
               return false;
            } else {
               this.expanded = !this.expanded;
               return true;
            }
         } else if (!this.expanded) {
            return false;
         } else {
            int panelX = this.x + 4;
            int panelY = this.pickerPanelY();
            int panelW = this.width - 8;
            int svX = panelX + 4;
            int svY = panelY + 4;
            int svW = panelW - 8;
            int svH = 70;
            if (mouseX >= (double)svX && mouseX <= (double)(svX + svW) && mouseY >= (double)svY && mouseY <= (double)(svY + svH)) {
               this.draggingSV = true;
               this.updateSV(mouseX, mouseY, svX, svY, svW, svH);
               return true;
            } else {
               int hueX = panelX + 4;
               int hueY = svY + svH + 6;
               int hueW = panelW - 8;
               int hueH = 8;
               if (mouseX >= (double)hueX && mouseX <= (double)(hueX + hueW) && mouseY >= (double)(hueY - 2) && mouseY <= (double)(hueY + hueH + 2)) {
                  this.draggingHue = true;
                  this.updateHue(mouseX, hueX, hueW);
                  return true;
               } else {
                  return false;
               }
            }
         }
      }
   }

   @Override
   public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
      if (this.draggingSV) {
         int panelX = this.x + 4;
         int panelY = this.pickerPanelY();
         int panelW = this.width - 8;
         int svX = panelX + 4;
         int svY = panelY + 4;
         int svW = panelW - 8;
         int svH = 70;
         this.updateSV(mouseX, mouseY, svX, svY, svW, svH);
         return true;
      } else if (this.draggingHue) {
         int panelX = this.x + 4;
         int panelW = this.width - 8;
         int hueX = panelX + 4;
         int hueW = panelW - 8;
         this.updateHue(mouseX, hueX, hueW);
         return true;
      } else {
         return false;
      }
   }

   @Override
   public boolean mouseReleased(double mouseX, double mouseY, int button) {
      if (!this.draggingSV && !this.draggingHue) {
         return false;
      } else {
         this.draggingSV = false;
         this.draggingHue = false;
         return true;
      }
   }

   private int swatchX() {
      return this.x + this.width - 12 - 4;
   }

   private int hexX() {
      return this.swatchX() - 50 - 8;
   }

   private int labelMaxWidth(int width) {
      return Math.max(1, width - 12 - 4 - 50 - 8 - 8);
   }

   private int pickerPanelY() {
      return this.y + this.closedHeight + 2;
   }

   private int pickerPanelHeight() {
      return 92;
   }

   private int openedExtraHeight() {
      return 2 + this.pickerPanelHeight() + 4;
   }

   private void setHexInputValue(String value) {
      this.syncingHexInput = true;

      try {
         this.hexInput.setValue(value);
      } finally {
         this.syncingHexInput = false;
      }
   }

   private void updateSV(double mouseX, double mouseY, int gradX, int gradY, int gradW, int gradH) {
      this.saturation = Math.clamp((float)(mouseX - (double)gradX) / (float)gradW, 0.0F, 1.0F);
      this.value = Math.clamp(1.0F - (float)(mouseY - (double)gradY) / (float)gradH, 0.0F, 1.0F);
      this.commitColor(this.currentRgb());
   }

   private void updateHue(double mouseX, int hueBarX, int hueBarW) {
      this.hue = Math.clamp((float)(mouseX - (double)hueBarX) / (float)hueBarW * 360.0F, 0.0F, 359.9F);
      this.commitColor(this.currentRgb());
   }

   private void syncFromSettingIfIdle() {
      if (!this.draggingHue && !this.draggingSV && (this.hexInput == null || !this.hexInput.isFocused())) {
         int settingRgb = this.setting.get() & 16777215;
         if (settingRgb != this.currentRgb()) {
            this.syncHsvFromRgb(settingRgb);
         }
      }
   }

   private void syncHsvFromRgb(int rgb) {
      float[] hsv = Render2D.rgbToHsv(rgb & 16777215);
      this.hue = hsv[0];
      this.saturation = hsv[1];
      this.value = hsv[2];
   }

   private int currentRgb() {
      return Render2D.hsvToRgb(this.hue, this.saturation, this.value) & 16777215;
   }

   private void commitColor(int rgb) {
      int normalisedRgb = rgb & 16777215;
      if ((this.setting.get() & 16777215) != normalisedRgb) {
         this.setting.set(Integer.valueOf(normalisedRgb));
      }
   }
}
