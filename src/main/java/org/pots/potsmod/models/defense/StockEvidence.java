package org.pots.potsmod.models.defense;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class StockEvidence {
   private StockEvidence() {
   }

   public static List<StockEvidence.Bill> sideBills(int[]... costs) {
      Set<StockEvidence.Bill> v = Set.of(StockEvidence.Bill.of());

      for (int[] group : costs) {
         Set<StockEvidence.Bill> next = new LinkedHashSet<>();

         for (StockEvidence.Bill b : v) {
            for (int c : group) {
               next.add(b.add(c));
            }
         }

         v = next;
      }

      return List.copyOf(v);
   }

   private static int score(int cell, int c, int b) {
      return c + (cell < 2 && b > 0 ? b + (cell == 0 ? 3 : 5) : 0);
   }

   public static int reserve(StockEvidence.Bill bill, int gen, int period, int phase, int offset) {
      return (int)Math.floorDiv(60L * (long)bill.cost - 36L * (long)bill.drain * (long)phase + (long)gen * (long)((phase + offset) / period * period), 3600L);
   }

   private static int residual(int held, int gen, int period, int t, StockEvidence.Bill bill) {
      int a = reserve(bill, gen, period, t, 0);
      int b = gen == 0 ? a : reserve(bill, gen, period, t, period - 1);
      return Math.min(Math.abs(a - held), Math.abs(b - held));
   }

   public static StockEvidence.Result solve(
      List<ReserveEstimator.Sample> s,
      ReserveEstimator.Sample emerald,
      int[] xpFees,
      List<StockEvidence.Setup> setups,
      int[][] core,
      int[][] extra,
      List<List<StockEvidence.Bill>> side,
      int tier,
      int global
   ) {
      if (s != null && s.size() == 4 && tier >= 1 && tier <= 5 && emerald != null && emerald.valid()) {
         if (s.stream().filter(x -> x != null && x.valid()).count() < 2L) {
            return null;
         } else {
            List<StockEvidence.Trial> winners = new ArrayList<>();
            int best = Integer.MAX_VALUE;
            List<List<StockEvidence.Choice>> all = new ArrayList<>();

            for (int i = 0; i < 4; i++) {
               ArrayList<StockEvidence.Choice> opts = new ArrayList<>();

               for (int c = 0; c < core[i].length; c++) {
                  for (int b = 0; b < extra[i].length; b++) {
                     opts.add(new StockEvidence.Choice(c, score(i, c, b)));
                  }
               }

               all.add(opts);
            }

            for (StockEvidence.Setup setup : setups) {
               int[] fixed = new int[]{setup.oreFee, setup.cropFee, setup.woodFee, 0};
               int[] emeraldErr = new int[60];
               Arrays.fill(emeraldErr, 999);
               boolean anchored = false;
               if (emerald.held() < emerald.limit()) {
                  for (int t = 0; t < 60; t++) {
                     for (int x : xpFees) {
                        StockEvidence.Bill bill = setup.emeraldBill.add(x);
                        if ((long)bill.cost <= 60L * (long)emerald.limit()) {
                           int e = residual(emerald.held(), emerald.generation(), setup.emeraldPeriod, t, bill);
                           emeraldErr[t] = Math.min(emeraldErr[t], e);
                           if (e <= 2) {
                              anchored = true;
                           }
                        }
                     }
                  }
               }

               for (int t = 0; t < 60; t++) {
                  if ((!anchored || emeraldErr[t] <= 2) && (anchored || t == global)) {
                     List<List<StockEvidence.Choice>> cells = new ArrayList<>();
                     int witnessed = 0;

                     for (int i = 0; i < 4; i++) {
                        ReserveEstimator.Sample row = s.get(i);
                        int p = row != null && row.generation() > 0 ? setup.period : 4;
                        ArrayList<StockEvidence.Choice> good = new ArrayList<>();
                        int threshold = 2;
                        if (row != null && row.valid() && row.held() < row.limit()) {
                           for (int c = 0; c < core[i].length; c++) {
                              for (int b = 0; b < extra[i].length; b++) {
                                 boolean fits = false;

                                 for (StockEvidence.Bill sideBill : side.get(i)) {
                                    int fee = core[i][c];
                                    int bonus = extra[i][b];
                                    int total = sideBill.cost + fixed[i] + fee + bonus;
                                    if ((long)total <= 60L * (long)row.limit()) {
                                       long net = 60L * (long)total - 36L * (long)(sideBill.drain + fixed[i] / 36 + fee / 36 + bonus / 36) * (long)t;
                                       long burst = (long)row.generation() * (long)p;
                                       int a = (int)Math.floorDiv(net + burst * (long)(t / p), 3600L);
                                       int z = row.generation() == 0 ? a : (int)Math.floorDiv(net + burst * (long)((t + p - 1) / p), 3600L);
                                       if (Math.min(Math.abs(a - row.held()), Math.abs(z - row.held())) <= threshold) {
                                          fits = true;
                                          break;
                                       }
                                    }
                                 }

                                 if (fits) {
                                    good.add(new StockEvidence.Choice(c, score(i, c, b)));
                                 }
                              }
                           }
                        }

                        if (!good.isEmpty()) {
                           witnessed++;
                        }

                        cells.add(good);
                     }

                     if (witnessed >= (anchored ? 2 : 3)) {
                        StockEvidence.Trial candidate = new StockEvidence.Trial(cells, witnessed, 100 * (4 - witnessed) + (anchored ? 0 : 8), t);
                        if (candidate.rank <= best && bounds(candidate, all, tier) != null) {
                           if (candidate.rank < best) {
                              best = candidate.rank;
                              winners.clear();
                           }

                           winners.add(candidate);
                        }
                     }
                  }
               }
            }

            if (winners.isEmpty()) {
               return null;
            } else {
               int[] lo = new int[]{99, 99, 99, 99};
               int[] hi = new int[]{-1, -1, -1, -1};
               boolean[] unbound = new boolean[4];
               int t0 = 60;
               int t1 = -1;
               int wit = 4;

               for (StockEvidence.Trial tr : winners) {
                  t0 = Math.min(t0, tr.phase);
                  t1 = Math.max(t1, tr.phase);
                  wit = Math.min(wit, tr.witnessed);
                  StockEvidence.Bounds[] bb = bounds(tr, all, tier);

                  for (int i = 0; i < 4; i++) {
                     if (tr.cells.get(i).isEmpty()) {
                        unbound[i] = true;
                     }

                     lo[i] = Math.min(lo[i], bb[i].min);
                     hi[i] = Math.max(hi[i], bb[i].max);
                  }
               }

               ArrayList<StockEvidence.Bounds> out = new ArrayList<>();

               for (int i = 0; i < 4; i++) {
                  out.add(unbound[i] ? new StockEvidence.Bounds(-1, -1) : new StockEvidence.Bounds(lo[i], hi[i]));
               }

               return new StockEvidence.Result(List.copyOf(out), wit, t0, t1);
            }
         }
      } else {
         return null;
      }
   }

   private static StockEvidence.Bounds[] bounds(StockEvidence.Trial tr, List<List<StockEvidence.Choice>> all, int tier) {
      int[] thresholds = new int[]{0, 6, 19, 31, 49, 59};
      long bucket = (1L << thresholds[tier]) - 1L ^ (1L << thresholds[tier - 1]) - 1L;
      StockEvidence.Bounds[] ret = new StockEvidence.Bounds[4];

      for (int i = 0; i < 4; i++) {
         long others = 1L;

         for (int j = 0; j < 4; j++) {
            if (i != j) {
               long combined = 0L;
               List<StockEvidence.Choice> opts = tr.cells.get(j);
               if (opts.isEmpty()) {
                  opts = all.get(j);
               }

               for (StockEvidence.Choice o : opts) {
                  combined |= others << o.score;
               }

               others = combined;
            }
         }

         int lo = 99;
         int hi = -1;
         List<StockEvidence.Choice> opts = tr.cells.get(i);
         if (opts.isEmpty()) {
            opts = all.get(i);
         }

         for (StockEvidence.Choice o : opts) {
            if ((others << o.score & bucket) != 0L) {
               lo = Math.min(lo, o.core);
               hi = Math.max(hi, o.core);
            }
         }

         if (hi < 0) {
            return null;
         }

         ret[i] = new StockEvidence.Bounds(lo, hi);
      }

      return ret;
   }

   public static record Bill(int cost, int drain) {
      public static StockEvidence.Bill of(int... costs) {
         int sum = 0;
         int drain = 0;

         for (int c : costs) {
            sum += c;
            drain += c / 36;
         }

         return new StockEvidence.Bill(sum, drain);
      }

      public StockEvidence.Bill add(int fee) {
         return new StockEvidence.Bill(this.cost + fee, this.drain + fee / 36);
      }
   }

   public static record Bounds(int min, int max) {
      public boolean known() {
         return this.min >= 0 && this.max >= this.min;
      }
   }

   private static record Choice(int core, int score) {
   }

   public static record Result(List<StockEvidence.Bounds> levels, int witnessed, int firstPhase, int lastPhase) {
   }

   public static record Setup(int oreFee, int cropFee, int woodFee, int period, int emeraldPeriod, StockEvidence.Bill emeraldBill) {
   }

   private static record Trial(List<List<StockEvidence.Choice>> cells, int witnessed, int rank, int phase) {
   }
}
