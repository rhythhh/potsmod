package org.pots.potsmod.gui.screen;

final class BarnClimate {
   static final long DAY_MS = 60000L;
   static final long WEATHER_MS = 47000L;

   static BarnClimate.Sky at(long elapsed, boolean cycle, boolean weather, boolean still) {
      long ms = Math.max(0L, elapsed);
      if (still) {
         return new BarnClimate.Sky(0.0, false, 0.0, 0.0, 0.0, 0.0, -1, 0L, false);
      } else {
         double phase = (double)((Math.floorMod(ms, 60000L) + 7200L) % 60000L) / 60000.0;
         boolean moon = phase >= 0.5;
         double arc = moon ? phase * 2.0 - 1.0 : phase * 2.0;
         double height = Math.sin(phase * Math.PI * 2.0);
         double day = cycle ? smooth(0.03, 0.7, height) : 0.0;
         double night = cycle ? smooth(0.03, 0.62, -height) : 0.0;
         double t = (double)Math.floorMod(ms, 47000L) / 47000.0;
         double rain = weather ? smooth(0.25, 0.36, t) * (1.0 - smooth(0.6, 0.74, t)) : 0.0;
         int red = (int)Math.round(255.0 - 122.0 * night - 25.0 * rain);
         int green = (int)Math.round(255.0 - 100.0 * night - 19.0 * rain);
         int blue = (int)Math.round(255.0 - 52.0 * night - 7.0 * rain);
         return new BarnClimate.Sky(phase, moon, arc, day, night, rain, 0xFF000000 | red << 16 | green << 8 | blue, ms, cycle);
      }
   }

   static double smooth(double a, double b, double v) {
      double f = Math.clamp((v - a) / (b - a), 0.0, 1.0);
      return f * f * (3.0 - 2.0 * f);
   }

   static record Sky(double phase, boolean moon, double arc, double day, double night, double rain, int landColor, long ms, boolean dynamic) {
   }
}
