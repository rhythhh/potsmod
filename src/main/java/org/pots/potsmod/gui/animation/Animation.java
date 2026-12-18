package org.pots.potsmod.gui.animation;

import java.util.function.Function;
import lombok.Generated;

public class Animation {
   private Function<Double, Double> easing;
   private long duration;
   private long millis;
   private double value;
   private double destination;
   private boolean finished = true;

   public Animation(Function<Double, Double> easing, long duration) {
      this.easing = easing;
      this.duration = duration;
   }

   public void run(double destination) {
      if (this.destination != destination) {
         this.millis = System.currentTimeMillis();
         this.value = this.getValue();
         this.destination = destination;
         this.finished = false;
      }
   }

   public double getValue() {
      if (this.finished) {
         return this.destination;
      } else {
         double progress = this.getProgress();
         return this.value + (this.destination - this.value) * progress;
      }
   }

   public void setValue(double value) {
      this.value = value;
      this.destination = value;
      this.finished = true;
   }

   public double getProgress() {
      if (this.duration <= 0L) {
         this.finished = true;
         return 1.0;
      } else {
         double progress = (double)(System.currentTimeMillis() - this.millis) / (double)this.duration;
         progress = Math.clamp(progress, 0.0, 1.0);
         if (progress >= 1.0) {
            this.finished = true;
         }

         return this.easing.apply(progress);
      }
   }

   public void reset() {
      this.millis = System.currentTimeMillis();
      this.finished = false;
   }

   @Generated
   public Function<Double, Double> getEasing() {
      return this.easing;
   }

   @Generated
   public long getDuration() {
      return this.duration;
   }

   @Generated
   public long getMillis() {
      return this.millis;
   }

   @Generated
   public double getDestination() {
      return this.destination;
   }

   @Generated
   public boolean isFinished() {
      return this.finished;
   }

   @Generated
   public void setEasing(Function<Double, Double> easing) {
      this.easing = easing;
   }

   @Generated
   public void setDuration(long duration) {
      this.duration = duration;
   }

   @Generated
   public void setMillis(long millis) {
      this.millis = millis;
   }

   @Generated
   public void setDestination(double destination) {
      this.destination = destination;
   }

   @Generated
   public void setFinished(boolean finished) {
      this.finished = finished;
   }
}
