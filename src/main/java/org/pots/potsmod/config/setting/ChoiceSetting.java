package org.pots.potsmod.config.setting;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import lombok.Generated;

public class ChoiceSetting extends ConfigSetting<String> {
   private final Supplier<List<String>> optionsSupplier;
   private final Function<String, String> labelResolver;

   public ChoiceSetting(
      String id,
      String title,
      String description,
      Supplier<String> getter,
      Consumer<String> setter,
      List<String> options,
      Function<String, String> labelResolver
   ) {
      this(id, title, description, getter, setter, () -> options, labelResolver);
   }

   public ChoiceSetting(
      String id,
      String title,
      String description,
      Supplier<String> getter,
      Consumer<String> setter,
      Supplier<List<String>> optionsSupplier,
      Function<String, String> labelResolver
   ) {
      super(id, title, description, SettingKind.CHOICE, getter, setter);
      this.optionsSupplier = optionsSupplier;
      this.labelResolver = labelResolver;
   }

   public List<String> getOptions() {
      return List.copyOf(this.optionsSupplier.get());
   }

   @Override
   public String format() {
      return this.displayValue(this.get());
   }

   @Override
   public boolean tryParseAndSet(String rawValue) {
      String resolved = this.resolveOption(rawValue);
      if (resolved == null) {
         return false;
      } else {
         this.set(resolved);
         return true;
      }
   }

   public void next() {
      this.cycle(1);
   }

   public void previous() {
      this.cycle(-1);
   }

   public String displayValue(String value) {
      return this.labelResolver.apply(value);
   }

   private void cycle(int direction) {
      List<String> options = this.getOptions();
      if (!options.isEmpty()) {
         int currentIndex = options.indexOf(this.resolveOption(this.get()));
         if (currentIndex < 0) {
            currentIndex = 0;
         }

         int nextIndex = Math.floorMod(currentIndex + direction, options.size());
         this.set(options.get(nextIndex));
      }
   }

   private String resolveOption(String rawValue) {
      List<String> options = this.getOptions();
      if (rawValue != null && !rawValue.isBlank()) {
         String normalised = this.normalise(rawValue);

         for (String option : options) {
            if (this.normalise(option).equals(normalised) || this.normalise(this.displayValue(option)).equals(normalised)) {
               return option;
            }
         }

         return null;
      } else {
         return options.isEmpty() ? null : options.getFirst();
      }
   }

   private String normalise(String value) {
      return value.trim().toLowerCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
   }

   @Generated
   public Supplier<List<String>> getOptionsSupplier() {
      return this.optionsSupplier;
   }

   @Generated
   public Function<String, String> getLabelResolver() {
      return this.labelResolver;
   }
}
