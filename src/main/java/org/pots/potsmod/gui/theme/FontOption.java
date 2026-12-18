package org.pots.potsmod.gui.theme;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import lombok.Generated;
import net.minecraft.resources.Identifier;

public enum FontOption {
   MINECRAFT_UNIFORM("minecraft_uniform", "Minecraft Uniform", "minecraft", "uniform"),
   MINECRAFT_DEFAULT("minecraft_default", "Minecraft Default", "minecraft", "default"),
   COMFORTAA("comfortaa", "Comfortaa", "potsmod", "comfortaa"),
   ADWAITA_SANS("adwaita_sans", "Adwaita Sans", "potsmod", "adwaita_sans"),
   LIBERATION_SANS("liberation_sans", "Liberation Sans", "potsmod", "liberation_sans"),
   ADWAITA_MONO("adwaita_mono", "Adwaita Mono", "potsmod", "adwaita_mono"),
   JETBRAINS_MONO("jetbrains_mono", "JetBrains Mono", "potsmod", "jetbrains_mono");

   private final String key;
   private final String label;
   private final String namespace;
   private final String fontId;

   public static FontOption resolve(String rawValue) {
      if (rawValue != null && !rawValue.isBlank()) {
         String normalised = rawValue.trim().toLowerCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
         return Arrays.stream(values()).filter(option -> option.key.equals(normalised)).findFirst().orElse(MINECRAFT_DEFAULT);
      } else {
         return MINECRAFT_DEFAULT;
      }
   }

   public static List<String> keys() {
      return Arrays.stream(values()).map(FontOption::getKey).toList();
   }

   public static String labelFor(String key) {
      return resolve(key).getLabel();
   }

   public Identifier fontDescriptionId() {
      return Identifier.fromNamespaceAndPath(this.namespace, this.fontId);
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
   public String getNamespace() {
      return this.namespace;
   }

   @Generated
   public String getFontId() {
      return this.fontId;
   }

   @Generated
   private FontOption(final String key, final String label, final String namespace, final String fontId) {
      this.key = key;
      this.label = label;
      this.namespace = namespace;
      this.fontId = fontId;
   }
}
