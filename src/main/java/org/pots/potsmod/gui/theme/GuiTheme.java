package org.pots.potsmod.gui.theme;

import lombok.Generated;

public record GuiTheme(
   int background,
   int secondary,
   int textColor,
   int secondaryText,
   int trinaryText,
   int overlay,
   int accentColor,
   int shadowColor,
   int sliderTrack,
   int scrollbarColor
) {
   public static GuiTheme defaultTheme() {
      return potatoTheme();
   }

   public static GuiTheme potatoTheme() {
      return builder()
         .background(-15133938)
         .secondary(-14411245)
         .textColor(-2588)
         .secondaryText(-5928075)
         .trinaryText(-8230057)
         .overlay(1880362506)
         .accentColor(-1726389)
         .shadowColor(-2146826748)
         .sliderTrack(-12965860)
         .scrollbarColor(1625663563)
         .build();
   }

   public static GuiTheme darkMonochromeTheme() {
      return potatoTheme();
   }

   @Generated
   public static GuiTheme.GuiThemeBuilder builder() {
      return new GuiTheme.GuiThemeBuilder();
   }

   @Generated
   public static class GuiThemeBuilder {
      @Generated
      private int background;
      @Generated
      private int secondary;
      @Generated
      private int textColor;
      @Generated
      private int secondaryText;
      @Generated
      private int trinaryText;
      @Generated
      private int overlay;
      @Generated
      private int accentColor;
      @Generated
      private int shadowColor;
      @Generated
      private int sliderTrack;
      @Generated
      private int scrollbarColor;

      @Generated
      GuiThemeBuilder() {
      }

      @Generated
      public GuiTheme.GuiThemeBuilder background(int background) {
         this.background = background;
         return this;
      }

      @Generated
      public GuiTheme.GuiThemeBuilder secondary(int secondary) {
         this.secondary = secondary;
         return this;
      }

      @Generated
      public GuiTheme.GuiThemeBuilder textColor(int textColor) {
         this.textColor = textColor;
         return this;
      }

      @Generated
      public GuiTheme.GuiThemeBuilder secondaryText(int secondaryText) {
         this.secondaryText = secondaryText;
         return this;
      }

      @Generated
      public GuiTheme.GuiThemeBuilder trinaryText(int trinaryText) {
         this.trinaryText = trinaryText;
         return this;
      }

      @Generated
      public GuiTheme.GuiThemeBuilder overlay(int overlay) {
         this.overlay = overlay;
         return this;
      }

      @Generated
      public GuiTheme.GuiThemeBuilder accentColor(int accentColor) {
         this.accentColor = accentColor;
         return this;
      }

      @Generated
      public GuiTheme.GuiThemeBuilder shadowColor(int shadowColor) {
         this.shadowColor = shadowColor;
         return this;
      }

      @Generated
      public GuiTheme.GuiThemeBuilder sliderTrack(int sliderTrack) {
         this.sliderTrack = sliderTrack;
         return this;
      }

      @Generated
      public GuiTheme.GuiThemeBuilder scrollbarColor(int scrollbarColor) {
         this.scrollbarColor = scrollbarColor;
         return this;
      }

      @Generated
      public GuiTheme build() {
         return new GuiTheme(
            this.background,
            this.secondary,
            this.textColor,
            this.secondaryText,
            this.trinaryText,
            this.overlay,
            this.accentColor,
            this.shadowColor,
            this.sliderTrack,
            this.scrollbarColor
         );
      }

      @Generated
      @Override
      public String toString() {
         return "GuiTheme.GuiThemeBuilder(background="
            + this.background
            + ", secondary="
            + this.secondary
            + ", textColor="
            + this.textColor
            + ", secondaryText="
            + this.secondaryText
            + ", trinaryText="
            + this.trinaryText
            + ", overlay="
            + this.overlay
            + ", accentColor="
            + this.accentColor
            + ", shadowColor="
            + this.shadowColor
            + ", sliderTrack="
            + this.sliderTrack
            + ", scrollbarColor="
            + this.scrollbarColor
            + ")";
      }
   }
}
