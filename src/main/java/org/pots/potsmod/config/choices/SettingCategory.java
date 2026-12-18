package org.pots.potsmod.config.choices;

import lombok.Generated;

public enum SettingCategory {
   GENERAL("General"),
   WAR("War"),
   SOCIAL("Social");

   private final String title;

   @Generated
   public String getTitle() {
      return this.title;
   }

   @Generated
   private SettingCategory(final String title) {
      this.title = title;
   }
}
