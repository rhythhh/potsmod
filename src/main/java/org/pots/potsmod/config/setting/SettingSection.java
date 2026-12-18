package org.pots.potsmod.config.setting;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.pots.potsmod.config.choices.SettingCategory;

public record SettingSection(
   String id,
   String title,
   String description,
   SettingCategory category,
   Supplier<Boolean> enabledGetter,
   Consumer<Boolean> enabledSetter,
   List<ConfigSetting<?>> settings
) {
   public static SettingSection standard(
      String id,
      String title,
      String description,
      SettingCategory category,
      Supplier<Boolean> enabledGetter,
      Consumer<Boolean> enabledSetter,
      List<ConfigSetting<?>> settings
   ) {
      return new SettingSection(id, title, description, category, enabledGetter, enabledSetter, settings);
   }

   public boolean hasToggle() {
      return this.enabledGetter != null && this.enabledSetter != null;
   }

   public boolean isEnabled() {
      return this.enabledGetter != null && Boolean.TRUE.equals(this.enabledGetter.get());
   }

   public void setEnabled(boolean enabled) {
      if (this.enabledSetter != null) {
         this.enabledSetter.accept(enabled);
      }
   }
}
