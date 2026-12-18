package org.pots.potsmod.gui.theme;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import lombok.Generated;

public enum ThemeOption {
   DEFAULT("default", "Potato", GuiTheme.potatoTheme()),
   POTATO("potato", "Potato", GuiTheme.potatoTheme()),
   DARK("dark", "Dark", GuiTheme.darkMonochromeTheme()),
   OCEAN(
      "ocean",
      "Ocean",
      GuiTheme.builder()
         .background(-15920873)
         .secondary(-15328478)
         .textColor(-1)
         .secondaryText(-7629666)
         .trinaryText(-9537919)
         .overlay(1610612736)
         .accentColor(-1)
         .shadowColor(0)
         .sliderTrack(-14604755)
         .scrollbarColor(1358954495)
         .build()
   ),
   CUSTOM("custom", "Custom", GuiTheme.darkMonochromeTheme());

   private final String key;
   private final String label;
   private final GuiTheme theme;

   public static ThemeOption resolve(String rawValue) {
      if (rawValue != null && !rawValue.isBlank()) {
         String normalised = rawValue.trim().toLowerCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
         return Arrays.stream(values()).filter(o -> o.key.equals(normalised)).findFirst().orElse(DEFAULT);
      } else {
         return DEFAULT;
      }
   }

   public static List<String> keys() {
      return Arrays.stream(values()).map(ThemeOption::getKey).toList();
   }

   public static String labelFor(String key) {
      return resolve(key).getLabel();
   }

   @Generated
   public String getKey() {
      return this.key;
   }

   @Generated
   public String getLabel() {
      return this.label;
   }

   @Generated
   public GuiTheme getTheme() {
      return this.theme;
   }

   @Generated
   private ThemeOption(final String key, final String label, final GuiTheme theme) {
      this.key = key;
      this.label = label;
      this.theme = theme;
   }
}
