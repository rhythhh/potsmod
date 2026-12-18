package org.pots.potsmod.config.setting;

import lombok.Generated;

public class ButtonSetting extends ConfigSetting<Runnable> {
   private final Runnable action;
   private final String buttonText;

   public ButtonSetting(String id, String title, String description, Runnable action, String buttonText) {
      super(id, title, description, SettingKind.BUTTON, () -> action, a -> {
      });
      this.action = action;
      this.buttonText = buttonText;
   }

   public Runnable get() {
      return (Runnable)super.get();
   }

   @Override
   public String format() {
      return "";
   }

   @Override
   public boolean tryParseAndSet(String rawValue) {
      return false;
   }

   @Generated
   public Runnable getAction() {
      return this.action;
   }

   @Generated
   public String getButtonText() {
      return this.buttonText;
   }
}
