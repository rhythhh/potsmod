package org.pots.potsmod.models.defense;

import java.util.ArrayList;
import java.util.List;

public final class SnapshotDefenseFit {
   private SnapshotDefenseFit() {
   }

   static long produced100(int generation, int period, int phase) {
      return (long)generation * (long)period / 144L * 4L * (long)(phase / period);
   }

   private static List<ReserveEstimator.Sample> at(List<ReserveEstimator.Sample> samples, int phase) {
      return samples.stream().map(s -> new ReserveEstimator.Sample(s.held(), s.limit(), s.generation(), s.period(), phase)).toList();
   }

   private static boolean observedPulse(SnapshotDefenseFit.EmeraldPulse e, int phase) {
      if (e != null && e.period >= 1 && e.period <= 4 && e.generation > 0 && e.stored >= 0 && e.limit > 0 && e.stored < e.limit) {
         long production = produced100(e.generation, e.period, phase) / 100L;
         return Math.abs(production - (long)e.stored) <= 1L;
      } else {
         return false;
      }
   }

   private static int discrepancy(ReserveEstimator.Prediction p, int tier) {
      int score = 0;

      for (int i = 0; i < 4; i++) {
         ReserveEstimator.Estimate x = p.estimates().get(i);
         score += x.level();
         if (i < 2 && x.bonus() > 0) {
            score += x.bonus() + (i == 0 ? 3 : 5);
         }
      }

      int fitted = score < 6 ? 1 : (score < 19 ? 2 : (score < 31 ? 3 : (score < 49 ? 4 : 5)));
      return Math.abs(tier - fitted);
   }

   public static boolean matchesTier(ReserveEstimator.Prediction prediction, int tier) {
      return prediction != null && discrepancy(prediction, tier) == 0;
   }

   static int cost(SnapshotDefenseFit.Timed t, int tier, int preferred) {
      int preference = 0;

      for (ReserveEstimator.Estimate e : t.prediction.estimates()) {
         preference += e.preference();
      }

      return 2000 * t.prediction.error()
         + 200 * discrepancy(t.prediction, tier)
         + 10 * preference
         + (preferred < 0 ? 0 : Math.min(Math.abs(t.phase - preferred), 9));
   }

   static ReserveEstimator.Prediction bounded(List<ReserveEstimator.Sample> rows, int[] fixed, int[][] core, int[][] extra, int phase, int tier) {
      List<ReserveEstimator.Estimate> out = new ArrayList<>(4);
      int totalError = 0;
      int i = 0;

      label101:
      while (i < 4) {
         ReserveEstimator.Sample s = rows.get(i);
         if (!s.valid() || s.held() >= s.limit() || fixed[i] < 0) {
            return null;
         }

         long best = -1L;
         long residual = Long.MAX_VALUE;
         int level = 0;
         int bonus = 0;
         int phases = s.generation() > 0 ? s.period() : 1;

         for (int offset = 0; offset < phases; offset++) {
            long generation = produced100(s.generation(), s.period(), phase + offset);
            long upper = 36L * Math.ceilDiv(100L * ((long)s.held() + 1L) - generation, 60 - phase) - 1L;
            long billBest = -1L;
            int cBest = 0;
            int bBest = 0;

            for (int b = 0; b < extra[i].length; b++) {
               for (int c = 0; c < core[i].length; c++) {
                  long bill = (long)core[i][c] + (long)extra[i][b] + (long)fixed[i];
                  if (bill > billBest && bill <= Math.min(upper, 60L * (long)s.limit())) {
                     billBest = bill;
                     cBest = c;
                     bBest = b;
                  }
               }
            }

            if (billBest >= 0L) {
               long expected = (billBest * (long)(60 - phase) + 36L * generation) / 3600L;
               long err = Math.abs(expected - (long)s.held());
               if (err <= 1L + Math.ceilDiv(billBest, 3600)) {
                  if (err < residual || err == residual && (best < 0L || billBest < best)) {
                     best = billBest;
                     level = cBest;
                     bonus = bBest;
                     residual = err;
                  }

                  if (offset == 0 && i != 3) {
                     if (best < 0L) {
                        return null;
                     }

                     out.add(new ReserveEstimator.Estimate(level, bonus, (int)residual, 0));
                     totalError += (int)residual;
                     i++;
                     continue label101;
                  }
               }
            }
         }

         return null;
      }

      ReserveEstimator.Prediction result = new ReserveEstimator.Prediction(List.copyOf(out), totalError, true);
      return discrepancy(result, tier) > 1 || tier == 1 && discrepancy(result, tier) > 0 ? null : result;
   }

   public static SnapshotDefenseFit.Timed choose(
      List<ReserveEstimator.Sample> rows,
      List<ReserveEstimator.Sample> earlier,
      int[] fixed,
      int[][] core,
      int[][] extra,
      boolean hq,
      int tier,
      int global,
      SnapshotDefenseFit.EmeraldPulse pulse
   ) {
      if (rows != null && rows.size() == 4 && !rows.stream().anyMatch(s -> s == null || !s.valid()) && tier >= 1 && tier <= 5) {
         boolean hasGlobal = global >= 0 && global < 60;
         ReserveEstimator.Prediction first = hasGlobal ? ReserveEstimator.resolve(at(rows, global), earlier, fixed, core, extra, hq, tier) : null;
         if (hq) {
            return first == null ? null : new SnapshotDefenseFit.Timed(first, global, false);
         } else {
            SnapshotDefenseFit.Timed globalFit = first == null ? null : new SnapshotDefenseFit.Timed(first, global, false);
            if (first == null || pulse != null && (!observedPulse(pulse, global) || first.error() != 0)) {
               SnapshotDefenseFit.Timed local = null;
               SnapshotDefenseFit.Timed upper = null;
               if (pulse != null) {
                  for (int t = 0; t < 60; t++) {
                     if (observedPulse(pulse, t)) {
                        List<ReserveEstimator.Sample> r = at(rows, t);
                        ReserveEstimator.Prediction p = t == global ? first : ReserveEstimator.resolve(r, earlier, fixed, core, extra, false, tier);
                        if (p != null) {
                           SnapshotDefenseFit.Timed x = new SnapshotDefenseFit.Timed(p, t, t != global);
                           if (local == null || cost(x, tier, global) < cost(local, tier, global)) {
                              local = x;
                           }
                        } else if (local == null) {
                           p = bounded(r, fixed, core, extra, t, tier);
                           if (p != null) {
                              SnapshotDefenseFit.Timed x = new SnapshotDefenseFit.Timed(p, t, true);
                              if (upper == null || cost(x, tier, global) < cost(upper, tier, global)) {
                                 upper = x;
                              }
                           }
                        }
                     }
                  }
               }

               if (local == null || globalFit != null && cost(local, tier, global) > cost(globalFit, tier, global)) {
                  if (globalFit != null) {
                     return globalFit;
                  } else if (upper != null) {
                     return upper;
                  } else {
                     if (hasGlobal) {
                        ReserveEstimator.Prediction p = bounded(at(rows, global), fixed, core, extra, global, tier);
                        if (p != null) {
                           return new SnapshotDefenseFit.Timed(p, global, true);
                        }
                     }

                     long witnesses = rows.stream().filter(s -> s.generation() == 0 && s.held() > 0 && s.held() < s.limit()).count();
                     if (witnesses >= 2L && !rows.stream().anyMatch(s -> s.held() >= s.limit())) {
                        int firstAt = -1;
                        int lastAt = -1;

                        for (int tx = 0; tx < 60; tx++) {
                           ReserveEstimator.Prediction p = ReserveEstimator.resolve(at(rows, tx), earlier, fixed, core, extra, false, tier);
                           if (p != null && p.error() == 0 && discrepancy(p, tier) == 0) {
                              if (firstAt < 0) {
                                 firstAt = tx;
                              }

                              if (tx - firstAt > 4) {
                                 return null;
                              }

                              SnapshotDefenseFit.Timed x = new SnapshotDefenseFit.Timed(p, tx, true);
                              if (local == null || cost(x, tier, global) < cost(local, tier, global)) {
                                 local = x;
                              }
                           }
                        }

                        return local;
                     } else {
                        return null;
                     }
                  }
               } else {
                  return local;
               }
            } else {
               return globalFit;
            }
         }
      } else {
         return null;
      }
   }

   public static record EmeraldPulse(int stored, int limit, int generation, int period) {
   }

   public static record Timed(ReserveEstimator.Prediction prediction, int phase, boolean approximate) {
   }
}
