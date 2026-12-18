package org.pots.potsmod.util;

public final class WarTowerLevels {
   private static final int[] HEALTH = new int[]{300000, 450000, 600000, 750000, 960000, 1200000, 1500000, 1800000, 2160000, 2280000, 2580000, 2820000};
   private static final int[] SPEED = new int[]{50, 75, 100, 125, 161, 200, 250, 300, 360, 380, 420, 470};
   private static final int[] DEFENSE = new int[]{1000, 4000, 5500, 6250, 7000, 7500, 7900, 8200, 8400, 8600, 8800, 9000};

   private WarTowerLevels() {
   }

   public static String infer(int low, int high, long health, double speed, double defense) {
      int a = lookup(SPEED, speed);
      int d = lookup(DEFENSE, defense);
      if (a >= 0 && d >= 0 && low > 0 && high >= low && health > 0L && health <= 230584300921369395L) {
         String match = null;

         for (int damage = 0; damage < HEALTH.length; damage++) {
            int base = 1000 + 400 * damage;
            long lower = Math.max(40L, 40L * (long)(low - 1) / (long)base + 1L);
            long upper = (40L * ((long)low + 1L) - 1L) / (long)base;

            for (long bonus = lower; bonus <= upper; bonus++) {
               if (possibleBonus(bonus) && Math.abs(40L * (long)high - (long)(base * 3 / 2) * bonus) < 40L) {
                  for (int h = 0; h < HEALTH.length; h++) {
                     if (Math.abs(40L * health - (long)HEALTH[h] * bonus) < 40L) {
                        String candidate = damage + "/" + a + "/" + h + "/" + d;
                        if (match != null && !match.equals(candidate)) {
                           return "unknown";
                        }

                        match = candidate;
                     }
                  }
               }
            }
         }

         return match == null ? "unknown" : match;
      } else {
         return "unknown";
      }
   }

   private static int lookup(int[] values, double value) {
      if (!Double.isFinite(value)) {
         return -1;
      } else {
         long hundredths = Math.round(value * 100.0);

         for (int i = 0; i < values.length; i++) {
            if ((long)values[i] == hundredths) {
               return i;
            }
         }

         return -1;
      }
   }

   private static boolean possibleBonus(long numerator) {
      if ((numerator - 40L) % 12L == 0L) {
         return true;
      } else {
         for (long factor = 1L; factor <= numerator / factor; factor++) {
            if (numerator % factor == 0L) {
               long other = numerator / factor;
               if (factor >= 10L && (factor - 10L) % 3L == 0L && other >= 6L || other >= 10L && (other - 10L) % 3L == 0L && factor >= 6L) {
                  return true;
               }
            }
         }

         return false;
      }
   }
}
