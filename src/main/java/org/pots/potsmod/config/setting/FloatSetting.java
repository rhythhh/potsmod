package org.pots.potsmod.config.setting;

import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;
import lombok.Generated;

public class FloatSetting extends ConfigSetting<Float> {
   private final float min;
   private final float max;

   public FloatSetting(String id, String title, String description, float min, float max, Supplier<Float> getter, Consumer<Float> setter) {
      super(id, title, description, SettingKind.FLOAT, getter, setter);
      this.min = min;
      this.max = max;
   }

   @Override
   public String format() {
      return String.format(Locale.ROOT, "%.2f", this.get());
   }

   @Override
   public boolean tryParseAndSet(String rawValue) {
      try {
         float value = Float.parseFloat(rawValue.trim());
         if (!Float.isFinite(value)) {
            return false;
         } else {
            this.set(Float.valueOf(Math.clamp(value, this.min, this.max)));
            return true;
         }
      } catch (NumberFormatException var3) {
         return false;
      }
   }

   @Generated
   public float getMin() {
      return this.min;
   }

   @Generated
   public float getMax() {
      return this.max;
   }
}
