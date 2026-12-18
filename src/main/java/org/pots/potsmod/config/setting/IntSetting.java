package org.pots.potsmod.config.setting;

import java.util.function.Consumer;
import java.util.function.Supplier;
import lombok.Generated;

public class IntSetting extends ConfigSetting<Integer> {
   private final int min;
   private final int max;

   public IntSetting(String id, String title, String description, int min, int max, Supplier<Integer> getter, Consumer<Integer> setter) {
      super(id, title, description, SettingKind.INTEGER, getter, setter);
      this.min = min;
      this.max = max;
   }

   @Override
   public String format() {
      return Integer.toString(this.get());
   }

   @Override
   public boolean tryParseAndSet(String rawValue) {
      try {
         int value = Integer.parseInt(rawValue.trim());
         this.set(Integer.valueOf(Math.clamp((long)value, this.min, this.max)));
         return true;
      } catch (NumberFormatException var3) {
         return false;
      }
   }

   @Generated
   public int getMin() {
      return this.min;
   }

   @Generated
   public int getMax() {
      return this.max;
   }
}
