package org.pots.potsmod.features.radiance;

import java.util.regex.Pattern;
import lombok.Generated;

public class WarStateTracker {
   private static final Pattern WAR_START_PATTERN = Pattern.compile("The war battle will start in \\d+ seconds\\.", 2);
   private static final Pattern WAR_END_PATTERN = Pattern.compile("Your guild has (?:lost|won) the war for .+", 2);
   private static final Pattern WAR_DEATH_PATTERN = Pattern.compile("You have died at .+", 2);
   private static final String SERVER_CONNECT_MARKER = "Connected to server:";
   private boolean inWar;

   private static String normaliseLine(String line) {
      String normalised = line.replaceAll("(?i)§[0-9a-fk-or]", "");
      normalised = normalised.replaceAll("(?i)&[0-9a-fk-or]", "");
      normalised = normalised.replaceAll("&\\{[^}]*}", "");
      normalised = normalised.replaceAll("&\\[[^]]*]", "");
      normalised = normalised.replaceAll("&<[^>]*>", "");
      return normalised.replaceAll("\\s+", " ").trim();
   }

   public void reset() {
      this.inWar = false;
   }

   public void handleMessage(String message) {
      if (message != null && !message.isBlank()) {
         for (String line : message.split("\\n")) {
            this.handleLine(line);
         }
      }
   }

   private void handleLine(String line) {
      String normalised = normaliseLine(line);
      if (!normalised.isBlank()) {
         if (WAR_START_PATTERN.matcher(normalised).find()) {
            this.inWar = true;
         } else if (WAR_END_PATTERN.matcher(normalised).find() || WAR_DEATH_PATTERN.matcher(normalised).find() || normalised.contains("Connected to server:")) {
            this.inWar = false;
         }
      }
   }

   @Generated
   public boolean isInWar() {
      return this.inWar;
   }
}
