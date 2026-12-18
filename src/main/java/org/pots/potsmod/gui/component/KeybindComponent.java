package org.pots.potsmod.gui.component;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import java.util.List;
import lombok.Generated;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.util.FormattedCharSequence;
import org.pots.potsmod.config.setting.KeybindSetting;
import org.pots.potsmod.gui.GuiStyle;
import org.pots.potsmod.gui.theme.GuiTheme;
import org.pots.potsmod.render.Render2D;
import org.pots.potsmod.util.KeyUtil;

public class KeybindComponent implements ConfigComponent {
   public static final int HEIGHT = 18;
   private static final int MIN_BUTTON_WIDTH = 64;
   private static final int BUTTON_HEIGHT = 14;
   private static final int BUTTON_RIGHT_PADDING = 4;
   private static final int LABEL_CONTROL_GAP = 8;
   private static KeybindComponent activeCapturing = null;
   private final KeybindSetting setting;
   private int x;
   private int y;
   private int width;
   private int height = 18;
   private boolean capturing = false;

   public static void clearActiveCapturing() {
      if (activeCapturing != null) {
         activeCapturing.capturing = false;
         activeCapturing = null;
      }
   }

   public void cancelCapture() {
      this.capturing = false;
      if (activeCapturing == this) {
         activeCapturing = null;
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
      int btnW = this.computeButtonWidth(font);
      int maxLabelW = Math.max(1, width - btnW - 4 - 8);
      List<FormattedCharSequence> lines = WrappedText.lines(font, this.setting.getTitle(), maxLabelW);
      this.height = WrappedText.rowHeight(font, lines, 18);
   }

   private int computeButtonWidth(Font font) {
      String text = this.capturing ? "Press a key..." : KeyUtil.getDisplayName(this.setting.get());
      int tw = font.width(GuiStyle.styled(text));
      return Math.max(64, tw + 14);
   }

   @Override
   public void render(GuiGraphics g, Font font, int mouseX, int mouseY, GuiTheme theme, int opacity) {
      this.updateLabelLayout(font, this.width);
      int textColor = -1;
      int centerY = this.y + this.height / 2;
      int btnW = this.computeButtonWidth(font);
      int maxLabelW = Math.max(1, this.width - btnW - 4 - 8);
      List<FormattedCharSequence> lines = WrappedText.lines(font, this.setting.getTitle(), maxLabelW);
      WrappedText.draw(g, font, lines, this.x, WrappedText.centeredY(this.y, this.height, WrappedText.height(font, lines)), textColor);
      int buttonX = this.x + this.width - btnW - 4;
      int buttonY = centerY - 7;
      boolean hovered = mouseX >= buttonX && mouseX <= buttonX + btnW && mouseY >= buttonY && mouseY <= buttonY + 14;
      int btnBg = this.capturing ? Render2D.withAlpha(theme.accentColor(), 45) : -15461090;
      int btnBorder = this.capturing ? theme.accentColor() : (hovered ? -12696741 : -14144708);
      Render2D.shaderRoundedSurface(g, buttonX, buttonY, btnW, 14, 4, btnBg, btnBorder);
      String display = this.capturing ? "> Press key <" : KeyUtil.getDisplayName(this.setting.get());
      int btnTextColor = this.capturing ? theme.accentColor() : -1906448;
      int tw = font.width(GuiStyle.styled(display));
      g.drawString(font, GuiStyle.styled(display), buttonX + (btnW - tw) / 2, buttonY + (14 - 9) / 2 + 1, btnTextColor, false);
   }

   @Override
   public boolean mouseClicked(double mx, double my, int button) {
      Font font = Minecraft.getInstance().font;
      int btnW = this.computeButtonWidth(font);
      int centerY = this.y + this.height / 2;
      int buttonX = this.x + this.width - btnW - 4;
      int buttonY = centerY - 7;
      boolean overButton = mx >= (double)buttonX && mx <= (double)(buttonX + btnW) && my >= (double)buttonY && my <= (double)(buttonY + 14);
      if (this.capturing) {
         if (button == 1) {
            this.setting.set("");
            this.cancelCapture();
            return true;
         } else if (button >= 2) {
            Key mouseKey = Type.MOUSE.getOrCreate(button);
            this.setting.set(mouseKey.getName());
            this.cancelCapture();
            return true;
         } else if (button == 0 && overButton) {
            this.cancelCapture();
            return true;
         } else if (button == 0) {
            this.cancelCapture();
            return false;
         } else {
            return true;
         }
      } else {
         if (overButton) {
            if (button == 0) {
               if (activeCapturing != null && activeCapturing != this) {
                  activeCapturing.cancelCapture();
               }

               activeCapturing = this;
               this.capturing = true;
               return true;
            }

            if (button == 1) {
               this.setting.set("");
               return true;
            }
         }

         return false;
      }
   }

   @Override
   public boolean keyPressed(KeyEvent event) {
      if (!this.capturing) {
         return false;
      } else {
         int key = event.key();
         if (key == 256) {
            this.cancelCapture();
            return true;
         } else if (key != 259 && key != 261) {
            Key inputKey = InputConstants.getKey(event);
            if (inputKey != null && inputKey != InputConstants.UNKNOWN) {
               this.setting.set(inputKey.getName());
            }

            this.cancelCapture();
            return true;
         } else {
            this.setting.set("");
            this.cancelCapture();
            return true;
         }
      }
   }

   @Generated
   public KeybindComponent(KeybindSetting setting) {
      this.setting = setting;
   }

   @Generated
   public static KeybindComponent getActiveCapturing() {
      return activeCapturing;
   }

   @Generated
   @Override
   public int getHeight() {
      return this.height;
   }

   @Generated
   public boolean isCapturing() {
      return this.capturing;
   }
}
