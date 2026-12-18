package org.pots.potsmod.gui.component;

import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import org.pots.potsmod.config.setting.ConfigSetting;
import org.pots.potsmod.config.setting.FloatSetting;
import org.pots.potsmod.config.setting.IntSetting;
import org.pots.potsmod.gui.GuiStyle;
import org.pots.potsmod.render.Render2D;

public class SliderControl {
   public static final int TRACK_HEIGHT = 2;
   public static final int KNOB_SIZE = 8;
   private final ConfigSetting<?> setting;
   private final boolean isInt;
   private final float min;
   private final float max;
   private int x;
   private int y;
   private int width;
   private boolean dragging;

   public SliderControl(ConfigSetting<?> setting) {
      this.setting = setting;
      if (setting instanceof IntSetting intSetting) {
         this.isInt = true;
         this.min = (float)intSetting.getMin();
         this.max = (float)intSetting.getMax();
      } else {
         if (!(setting instanceof FloatSetting floatSetting)) {
            throw new IllegalArgumentException("SliderControl requires IntSetting or FloatSetting");
         }

         this.isInt = false;
         this.min = floatSetting.getMin();
         this.max = floatSetting.getMax();
      }
   }

   public void setPosition(int x, int y, int width) {
      this.x = x;
      this.y = y;
      this.width = width;
   }

   public float getProgress() {
      if (this.isInt) {
         int val = (Integer)this.setting.get();
         return ((float)val - this.min) / (this.max - this.min);
      } else {
         float val = (Float)this.setting.get();
         return (val - this.min) / (this.max - this.min);
      }
   }

   public void render(GuiGraphics g, Font font, int mouseX, int mouseY) {
      String valStr = this.isInt ? String.valueOf(this.setting.get()) : String.format(Locale.ROOT, "%.2f", (Float)this.setting.get());
      int valW = font.width(GuiStyle.styled(valStr));
      int trackW = this.width - valW - 10;
      int trackY = this.y + 7;
      Render2D.shaderRoundedRect(g, this.x, trackY, trackW, 2, 1, -12965860);
      float progress = Math.clamp(this.getProgress(), 0.0F, 1.0F);
      int filledW = Math.round(progress * (float)trackW);
      if (filledW > 0) {
         Render2D.shaderRoundedRect(g, this.x, trackY, Math.min(trackW, filledW), 2, 1, -2847952);
      }

      int knobX = this.x + Math.round(progress * (float)trackW) - 4;
      int knobY = trackY + 1 - 4;
      Render2D.shaderRoundedRect(g, knobX, knobY, 8, 8, 4, -2588);
      g.drawString(font, GuiStyle.styled(valStr), this.x + trackW + 8, this.y + 4, -2588, false);
   }

   public boolean mouseClicked(double mx, double my, int button) {
      if (button != 0) {
         return false;
      } else {
         if (this.isInt) {
            String.valueOf(this.setting.get());
         } else {
            String.format(Locale.ROOT, "%.2f", (Float)this.setting.get());
         }

         int valW = 20;
         int trackW = this.width - valW - 10;
         if (mx >= (double)(this.x - 2) && mx <= (double)(this.x + trackW + 2) && my >= (double)this.y && my <= (double)(this.y + 16)) {
            this.dragging = true;
            this.updateValueFromMouse(mx, trackW);
            return true;
         } else {
            return false;
         }
      }
   }

   public boolean mouseReleased(double mx, double my, int button) {
      if (button == 0 && this.dragging) {
         this.dragging = false;
         return true;
      } else {
         return false;
      }
   }

   public void mouseDragged(double mx, double my, int button) {
      if (this.dragging) {
         if (this.isInt) {
            String.valueOf(this.setting.get());
         } else {
            String.format(Locale.ROOT, "%.2f", (Float)this.setting.get());
         }

         int valW = 20;
         int trackW = this.width - valW - 10;
         this.updateValueFromMouse(mx, trackW);
      }
   }

   private void updateValueFromMouse(double mx, int trackW) {
      float pct = (float)((mx - (double)this.x) / (double)trackW);
      pct = Math.clamp(pct, 0.0F, 1.0F);
      if (this.isInt) {
         int val = Math.round(this.min + pct * (this.max - this.min));
         ((ConfigSetting<Integer>)this.setting).set(val);
      } else {
         float val = this.min + pct * (this.max - this.min);
         ((ConfigSetting<Float>)this.setting).set(val);
      }
   }
}
