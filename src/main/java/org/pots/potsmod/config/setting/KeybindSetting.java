package org.pots.potsmod.config.setting;

import java.util.function.Consumer;
import java.util.function.Supplier;
import org.pots.potsmod.util.KeyUtil;

public class KeybindSetting extends ConfigSetting<String> {
   public KeybindSetting(String id, String title, String description, Supplier<String> getter, Consumer<String> setter) {
      super(id, title, description, SettingKind.KEYBIND, getter, setter);
   }

   @Override
   public String format() {
      return KeyUtil.getDisplayName(this.get());
   }

   @Override
   public boolean tryParseAndSet(String rawValue) {
      this.set(KeyUtil.normalizeKey(rawValue, ""));
      return true;
   }
}
