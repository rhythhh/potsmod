package org.pots.potsmod.features.radiance;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.Generated;

public final class RadianceCooldownParser {
   private static final Pattern FORMAT_CODES = Pattern.compile("(?:\\u00A7|\\u00C2\\u00A7|&)[0-9a-fk-or]", 2);
   private static final Pattern COOLDOWN_PATTERN = Pattern.compile("(?i)\\bradiance\\b\\D*\\(?\\s*(\\d{1,2})\\s*:\\s*(\\d{2})\\s*\\)?");

   public static Double remainingSeconds(String text) {
      String cleaned = sanitize(text);
      if (cleaned.isBlank()) {
         return null;
      } else {
         for (String line : cleaned.split("\\n")) {
            Double seconds = remainingSecondsFromLine(line);
            if (seconds != null) {
               return seconds;
            }
         }

         return null;
      }
   }

   private static Double remainingSecondsFromLine(String line) {
      if (line.isBlank()) {
         return null;
      } else {
         Matcher matcher = COOLDOWN_PATTERN.matcher(line);
         if (!matcher.find()) {
            return null;
         } else {
            int minutes = parseIntSafe(matcher.group(1));
            int seconds = parseIntSafe(matcher.group(2));
            return minutes >= 0 && seconds >= 0 ? (double)minutes * 60.0 + (double)seconds : null;
         }
      }
   }

   private static String sanitize(String value) {
      if (value == null) {
         return "";
      } else {
         String cleaned = value.replace("\u0000", "");
         cleaned = FORMAT_CODES.matcher(cleaned).replaceAll("");
         cleaned = cleaned.replaceAll("&\\{[^}]*}", "");
         cleaned = cleaned.replaceAll("&\\[[^]]*]", "");
         cleaned = cleaned.replaceAll("&<[^>]*>", "");
         return cleaned.trim();
      }
   }

   private static int parseIntSafe(String value) {
      try {
         return Integer.parseInt(value);
      } catch (NumberFormatException var2) {
         return -1;
      }
   }

   @Generated
   private RadianceCooldownParser() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
