package org.pots.potsmod.models.defense;

import java.util.ArrayList;
import java.util.List;

public final class ReserveEstimator {
   private ReserveEstimator() {
   }

   static int predict(ReserveEstimator.Sample sample, int primary, int bonus, int fixed, int offset, boolean atCapacity) {
      long drain = (long)(primary / 36 + bonus / 36 + fixed / 36) * 36L * (long)sample.phase;
      long start = atCapacity ? 3600L * (long)sample.limit : 60L * (long)(primary + bonus + fixed);
      int elapsed = (sample.phase + offset) / sample.period * sample.period;
      long produced = (long)sample.generation * (long)elapsed;
      return (int)Math.floorDiv(start - drain + produced, 3600L);
   }

   static List<ReserveEstimator.Estimate> fits(ReserveEstimator.Sample now, ReserveEstimator.Sample before, int fixed, int[] core, int[] bonuses, boolean hq) {
      if (now != null && now.valid() && fixed >= 0) {
         if (before != null
            && (!before.valid() || before.limit != now.limit || before.generation != now.generation || before.period != now.period || before.phase == now.phase)
            )
          {
            before = null;
         }

         ArrayList<ReserveEstimator.Estimate> choices = new ArrayList<>();
         int best = Integer.MAX_VALUE;
         int offsets = now.generation > 0 ? now.period : 1;

         for (int bonus = 0; bonus < bonuses.length; bonus++) {
            for (int level = 0; level < core.length; level++) {
               if ((long)(core[level] + bonuses[bonus] + fixed) <= (long)now.limit * 60L) {
                  int quality = Integer.MAX_VALUE;
                  int preference = Integer.MAX_VALUE;

                  for (int cap = hq ? 1 : 0; cap <= 1; cap++) {
                     if (cap != 1 || now.phase != 0 && (!hq || now.held != now.limit)) {
                        for (int offset = 0; offset < offsets; offset++) {
                           int stock = predict(now, core[level], bonuses[bonus], fixed, offset, cap == 1);
                           if (now.held == now.limit && !hq) {
                              stock = Math.min(now.limit, stock);
                           }

                           int error = Math.abs(stock - now.held);
                           if (error <= 1) {
                              boolean prior = before != null && predict(before, core[level], bonuses[bonus], fixed, offset, cap == 1) == before.held;
                              int rank = error * 2 + (prior ? 0 : 1);
                              int tie = (offset > 0 ? 2 : 0) + cap;
                              if (rank < quality || rank == quality && tie < preference) {
                                 quality = rank;
                                 preference = tie;
                              }
                           }
                        }
                     }
                  }

                  if (quality != Integer.MAX_VALUE && quality <= best) {
                     if (quality < best) {
                        choices.clear();
                        best = quality;
                     }

                     choices.add(new ReserveEstimator.Estimate(level, bonus, quality / 2, preference));
                  }
               }
            }
         }

         if (now.generation > 0 && choices.size() > 1) {
            int minBill = choices.stream().mapToInt(e -> core[e.level] + bonuses[e.bonus]).min().orElse(0);
            choices.replaceAll(
               e -> new ReserveEstimator.Estimate(e.level, e.bonus, e.error, (core[e.level] + bonuses[e.bonus] == minBill ? 0 : 2) + e.preference % 2)
            );
         }

         return choices;
      } else {
         return List.of();
      }
   }

   public static ReserveEstimator.Prediction resolve(
      List<ReserveEstimator.Sample> samples, List<ReserveEstimator.Sample> earlier, int[] fixed, int[][] core, int[][] bonuses, boolean hq, int tier
   ) {
      ReserveEstimator.Path[] paths = new ReserveEstimator.Path[59];
      paths[0] = new ReserveEstimator.Path(null, null, 0);
      boolean uncertain = hq;
      int error = 0;

      for (int i = 0; i < 4; i++) {
         List<ReserveEstimator.Estimate> choices = fits(samples.get(i), earlier == null ? null : earlier.get(i), fixed[i], core[i], bonuses[i], hq);
         if (choices.isEmpty()) {
            return null;
         }

         uncertain |= choices.size() > 1;
         error += choices.getFirst().error;
         ReserveEstimator.Path[] next = new ReserveEstimator.Path[paths.length];

         for (ReserveEstimator.Estimate option : choices) {
            int contribution = option.level;
            if (i < 2 && option.bonus > 0) {
               contribution += option.bonus + (i == 0 ? 3 : 5);
            }

            for (int score = 0; score + contribution < next.length; score++) {
               if (paths[score] != null) {
                  int cost = paths[score].penalty + option.preference;
                  ReserveEstimator.Path old = next[score + contribution];
                  if (old == null || cost < old.penalty) {
                     next[score + contribution] = new ReserveEstimator.Path(paths[score], option, cost);
                  }
               }
            }
         }

         paths = next;
      }

      ReserveEstimator.Path picked = null;
      int best = Integer.MAX_VALUE;

      for (int scorex = 0; scorex < paths.length; scorex++) {
         if (paths[scorex] != null) {
            int category = scorex < 6 ? 1 : (scorex < 19 ? 2 : (scorex < 31 ? 3 : (scorex < 49 ? 4 : 5)));
            int penalty = Math.abs(category - tier) * 13 + paths[scorex].penalty;
            if (penalty < best) {
               picked = paths[scorex];
               best = penalty;
            }
         }
      }

      if (picked != null && best < 26 && (tier != 1 || best < 13)) {
         ArrayList<ReserveEstimator.Estimate> result = new ArrayList<>(4);

         for (ReserveEstimator.Path path = picked; path.choice != null; path = path.previous) {
            result.addFirst(path.choice);
         }

         return new ReserveEstimator.Prediction(List.copyOf(result), error, uncertain || error > 0 || best >= 13);
      } else {
         return null;
      }
   }

   public static record Estimate(int level, int bonus, int error, int preference) {
   }

   private static record Path(ReserveEstimator.Path previous, ReserveEstimator.Estimate choice, int penalty) {
   }

   public static record Prediction(List<ReserveEstimator.Estimate> estimates, int error, boolean uncertain) {
   }

   public static record Sample(int held, int limit, int generation, int period, int phase) {
      public boolean hasStockSignal() {
         // No balance and no local generation don't distinguish a genuine zero upgrade
         // from an empty or unfunded stockpile. Keep the row for provenance, not as evidence.
         return valid() && this.held < this.limit && (this.held > 0 || this.generation > 0);
      }

      public boolean valid() {
         return this.held >= 0
            && this.limit > 0
            && this.held <= this.limit
            && this.generation >= 0
            && this.period >= 1
            && this.period <= 4
            && this.phase >= 0
            && this.phase < 60;
      }
   }
}
