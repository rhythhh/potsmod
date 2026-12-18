package org.pots.potsmod.gui.component;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import lombok.Generated;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.KeyEvent;
import org.pots.potsmod.config.setting.KeybindSetting;
import org.pots.potsmod.gui.GuiStyle;
import org.pots.potsmod.render.Render2D;
import org.pots.potsmod.util.KeyUtil;

public class KeybindChip {
   public static final int HEIGHT = 16;
   public static final int MIN_WIDTH = 48;
   private static KeybindChip activeCapturing = null;
   private final KeybindSetting setting;
   private boolean capturing;
   private int x;
   private int y;
   private int width;

   public KeybindChip(KeybindSetting setting) {
      this.setting = setting;
   }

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

   public void setPosition(int x, int y, int width) {
      this.x = x;
      this.y = y;
      this.width = Math.max(48, width);
   }

   public int getWidth(Font font) {
      String text = this.capturing ? "Press key" : KeyUtil.getDisplayName(this.setting.get());
      return Math.max(48, font.width(GuiStyle.styled(text)) + 12);
   }

   public void render(GuiGraphics g, Font font, int mouseX, int mouseY) {
      boolean hovered = mouseX >= this.x && mouseX <= this.x + this.width && mouseY >= this.y && mouseY <= this.y + 16;
      int bg = this.capturing ? -14013910 : (hovered ? -14279660 : -14937074);
      int border = this.capturing ? -1 : (hovered ? 1441114187 : 901085762);
      Render2D.shaderRoundedSurface(g, this.x, this.y, this.width, 16, 4, bg, border);
      String text = this.capturing ? "..." : KeyUtil.getDisplayName(this.setting.get());
      int textColor = this.capturing ? -5963 : (hovered ? -2039584 : -8230057);
      int tw = font.width(GuiStyle.styled(text));
      g.drawString(font, GuiStyle.styled(text), this.x + (this.width - tw) / 2, this.y + (16 - 9) / 2 + 1, textColor, false);
   }

   public boolean mouseClicked(double mx, double my, int button) {
      boolean over = mx >= (double)this.x && mx <= (double)(this.x + this.width) && my >= (double)this.y && my <= (double)(this.y + 16);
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
         } else {
            return true;
         }
      } else if (over && button == 0) {
         if (activeCapturing != null && activeCapturing != this) {
            activeCapturing.cancelCapture();
         }

         this.capturing = true;
         activeCapturing = this;
         return true;
      } else {
         return false;
      }
   }

   public boolean keyPressed(KeyEvent event) {
      if (!this.capturing) {
         return false;
      } else {
         int key = event.key();
         if (key == 256) {
            this.cancelCapture();
            return true;
         } else if (key != 261 && key != 259) {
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
   public static KeybindChip getActiveCapturing() {
      return activeCapturing;
   }

   @Generated
   public boolean isCapturing() {
      return this.capturing;
   }
}
