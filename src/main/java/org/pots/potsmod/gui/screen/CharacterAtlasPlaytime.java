package org.pots.potsmod.gui.screen;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Only trust the time actually published on the native slot, not combat level or local guesses. */
final class CharacterAtlasPlaytime {
   static final double UNKNOWN = -1;
   private static final Pattern FIELD = Pattern.compile("^(?:[-–•]\\s*)?(?:time played|play[ -]?time)\\s*:\\s*(.+?)[.]?$",
         Pattern.CASE_INSENSITIVE);
   private static final String AMOUNT = "(?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?";
   private static final Pattern DURATION = Pattern.compile(
         "\\s*(" + AMOUNT + ")\\s*(days?|hours?|hrs?|minutes?|mins?|seconds?|secs?|[dhms])(?!\\p{L})", Pattern.CASE_INSENSITIVE);
   private static final Pattern BARE = Pattern.compile(AMOUNT);

   private CharacterAtlasPlaytime() {
   }

   static double read(List<String> lines) {
      for (String line : lines) {
         var field = FIELD.matcher(line.strip());
         if (!field.matches()) continue;
         double hours = parse(field.group(1).strip());
         if (Double.isFinite(hours) && hours >= 0) return hours;
      }
      return UNKNOWN;
   }

   private static double parse(String value) {
      if (BARE.matcher(value).matches()) return amount(value);
      double hours = 0;
      int seen = 0;
      var matcher = DURATION.matcher(value);
      int position = 0;
      while (position < value.length() && matcher.region(position, value.length()).lookingAt()) {
         int unit = switch (matcher.group(2).toLowerCase(Locale.ROOT).charAt(0)) {
            case 'd' -> 3;
            case 'h' -> 2;
            case 'm' -> 1;
            default -> 0;
         };
         if ((seen & (1 << unit)) != 0) return UNKNOWN;
         seen |= 1 << unit;
         hours += amount(matcher.group(1)) * switch (unit) {
            case 3 -> 24;
            case 2 -> 1;
            case 1 -> 1d / 60;
            default -> 1d / 3600;
         };
         position = matcher.end();
      }
      return seen != 0 && value.substring(position).isBlank() ? hours : UNKNOWN;
   }

   private static double amount(String text) {
      return Double.parseDouble(text.replace(",", ""));
   }
}
