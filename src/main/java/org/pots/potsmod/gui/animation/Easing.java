package org.pots.potsmod.gui.animation;

import java.util.function.Function;
import lombok.Generated;

public enum Easing implements Function<Double, Double> {
   LINEAR(t -> t),
   EASE_OUT_EXPO(t -> t >= 1.0 ? 1.0 : 1.0 - Math.pow(2.0, -10.0 * t)),
   EASE_OUT_CUBIC(t -> {
      double f = t - 1.0;
      return f * f * f + 1.0;
   }),
   EASE_OUT_QUINT(t -> {
      double f = t - 1.0;
      return f * f * f * f * f + 1.0;
   });

   private final Function<Double, Double> function;

   public Double apply(Double t) {
      return this.function.apply(t);
   }

   @Generated
   private Easing(final Function<Double, Double> function) {
      this.function = function;
   }
}
