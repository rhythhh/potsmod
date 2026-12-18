package org.pots.potsmod.gui.component;

import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import org.pots.potsmod.config.setting.ConfigSetting;
import org.pots.potsmod.config.setting.FloatSetting;
import org.pots.potsmod.config.setting.IntSetting;
import org.pots.potsmod.gui.GuiStyle;
import org.pots.potsmod.render.Render2D;

public class NumberStepper {
   public static final int BTN_SIZE = 14;
   private final ConfigSetting<?> setting;
   private final boolean isInt;
   private final float min;
   private final float max;
   private final float step;
   private int x;
   private int y;
   private int width;
   private long lastStepTime = 0L;

   public NumberStepper(ConfigSetting<?> setting) {
      this.setting = setting;
      if (setting instanceof IntSetting intSetting) {
         this.isInt = true;
         this.min = (float)intSetting.getMin();
         this.max = (float)intSetting.getMax();
         this.step = 1.0F;
      } else {
         if (!(setting instanceof FloatSetting floatSetting)) {
            throw new IllegalArgumentException("NumberStepper requires IntSetting or FloatSetting");
         }

         this.isInt = false;
         this.min = floatSetting.getMin();
         this.max = floatSetting.getMax();
         this.step = 0.1F;
      }
   }

   public void setPosition(int x, int y, int width) {
      this.x = x;
      this.y = y;
      this.width = width;
   }

   public void render(GuiGraphics g, Font font, int mouseX, int mouseY) {
      int minusX = this.x;
      int plusX = this.x + this.width - 14;
      int btnY = this.y + 2;
      boolean hoverMinus = mouseX >= minusX && mouseX <= minusX + 14 && mouseY >= btnY && mouseY <= btnY + 14;
      boolean hoverPlus = mouseX >= plusX && mouseX <= plusX + 14 && mouseY >= btnY && mouseY <= btnY + 14;
      Render2D.shaderRoundedSurface(g, minusX, btnY, 14, 14, 7, hoverMinus ? -14013910 : -14937074, hoverMinus ? 1441114187 : 901085762);
      int minusW = font.width("-");
      g.drawString(font, GuiStyle.styled("-"), minusX + (14 - minusW) / 2, btnY + (14 - 9) / 2, hoverMinus ? -5963 : -8230057, false);
      String valStr = this.isInt ? String.valueOf(this.setting.get()) : String.format(Locale.ROOT, "%.1f", (Float)this.setting.get());
      int valW = font.width(GuiStyle.styled(valStr));
      int valX = this.x + (this.width - valW) / 2;
      g.drawString(font, GuiStyle.styled(valStr), valX, this.y + 4, -2588, false);
      Render2D.shaderRoundedSurface(g, plusX, btnY, 14, 14, 7, hoverPlus ? -14013910 : -14937074, hoverPlus ? 1441114187 : 901085762);
      int plusW = font.width("+");
      g.drawString(font, GuiStyle.styled("+"), plusX + (14 - plusW) / 2, btnY + (14 - 9) / 2, hoverPlus ? -5963 : -8230057, false);
   }

   public boolean mouseClicked(double mx, double my, int button) {
      if (button != 0) {
         return false;
      } else {
         int minusX = this.x;
         int plusX = this.x + this.width - 14;
         int btnY = this.y + 2;
         if (mx >= (double)minusX && mx <= (double)(minusX + 14) && my >= (double)btnY && my <= (double)(btnY + 14)) {
            this.stepValue(-1);
            return true;
         } else if (mx >= (double)plusX && mx <= (double)(plusX + 14) && my >= (double)btnY && my <= (double)(btnY + 14)) {
            this.stepValue(1);
            return true;
         } else {
            return false;
         }
      }
   }

   private void stepValue(int dir) {
      if (this.isInt) {
         int cur = (Integer)this.setting.get();
         int next = Math.clamp((long)(cur + dir), (int)this.min, (int)this.max);
         ((ConfigSetting<Integer>)this.setting).set(next);
      } else {
         float cur = (Float)this.setting.get();
         float next = Math.clamp(cur + (float)dir * this.step, this.min, this.max);
         ((ConfigSetting<Float>)this.setting).set(next);
      }
   }
}
