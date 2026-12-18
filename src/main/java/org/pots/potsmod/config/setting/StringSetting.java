package org.pots.potsmod.config.setting;

import java.util.function.Consumer;
import java.util.function.Supplier;
import lombok.Generated;

public class StringSetting extends ConfigSetting<String> {
   private final int maxLength;

   public StringSetting(String id, String title, String description, Supplier<String> getter, Consumer<String> setter) {
      this(id, title, description, getter, setter, 256);
   }

   public StringSetting(String id, String title, String description, Supplier<String> getter, Consumer<String> setter, int maxLength) {
      super(id, title, description, SettingKind.STRING, getter, setter);
      this.maxLength = maxLength;
   }

   @Override
   public String format() {
      return this.get();
   }

   @Override
   public boolean tryParseAndSet(String rawValue) {
      this.set(rawValue);
      return true;
   }

   @Generated
   public int getMaxLength() {
      return this.maxLength;
   }
}
