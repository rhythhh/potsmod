package org.pots.potsmod.models.defense;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

public record TowerLinks(int direct, int withinThree, boolean hq, boolean complete) {
   public TowerLinks(int direct, int withinThree, boolean hq) {
      this(direct, withinThree, hq, true);
   }

   public double multiplier() {
      return (1.0 + 0.3 * (double)this.direct) * (this.hq ? 1.5 + 0.25 * (double)this.withinThree : 1.0);
   }

   public static TowerLinks count(String start, boolean hq, Function<String, List<String>> graph, Predicate<String> owner) {
      if (start != null && !start.isBlank()) {
         Set<String> seen = new HashSet<>();
         seen.add(start);

         record Step(String name, int depth) {
         }

         ArrayDeque<Step> q = new ArrayDeque<>();
         q.add(new Step(start, 0));
         int direct = 0;
         int external = 0;

         while (!q.isEmpty()) {
            Step step = q.remove();
            if (step.depth < (hq ? 3 : 1)) {
               List<String> routes = graph.apply(step.name);
               if (routes != null) {
                  for (String next : routes) {
                     if (next != null && !next.isBlank() && seen.add(next)) {
                        int depth = step.depth + 1;
                        if (owner.test(next)) {
                           if (depth == 1) {
                              direct++;
                           }

                           if (hq) {
                              external++;
                           }
                        }

                        if (depth < 3 && hq) {
                           q.add(new Step(next, depth));
                        }
                     }
                  }
               }
            }
         }

         return new TowerLinks(direct, external, hq);
      } else {
         return new TowerLinks(0, 0, hq, false);
      }
   }

   public String label() {
      return (!this.complete ? "Partial " : "")
         + (this.hq ? String.format(Locale.ROOT, "Links: %d + %d ext", this.direct, this.withinThree) : "Links: " + this.direct);
   }

   public String effect() {
      return String.format(Locale.ROOT, "DMG/HP %s×%.2f", this.complete ? "" : "≥", this.multiplier());
   }
}
