package org.pots.potsmod.gui.screen;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

final class BarnyardLife {
   static final double PERIOD = 6500.0;
   static final double WALK = 1650.0;
   static final double GROUND = 0.0;
   private static final long TALK = 2000L;
   private final Random random;
   private final List<BarnyardLife.Chore> deck = new ArrayList<>(10);
   private BarnyardLife.Chore chore = BarnyardLife.Chore.SNACK;
   private double from = 0.7;
   private double dragX;
   private double dragLift;
   private double grabX;
   private double grabLift;
   private double peakSpeed;
   private double dropX;
   private double dropLift;
   private long phaseAt = Long.MIN_VALUE;
   private long movementAt;
   private long releasedAt = Long.MIN_VALUE;
   private long talkAt = Long.MIN_VALUE;
   private String reaction;
   private boolean dragging;
   private BarnyardLife.Chore quietSelection;
   private boolean called;

   void sendTo(long now, BarnyardLife.Chore next, boolean quiet) {
      BarnyardLife.Pose current = this.pose(now, quiet);
      if (!this.dragging) {
         this.from = current.x();
         this.chore = next;
         this.phaseAt = now;
         this.releasedAt = Long.MIN_VALUE;
         this.reaction = quiet ? next.line : "On my way!";
         this.talkAt = now;
         this.called = true;
         this.quietSelection = quiet ? next : null;
      }
   }

   void workAfterDrop(BarnyardLife.Chore next, boolean quiet) {
      if (!this.dragging) {
         this.chore = next;
         this.called = true;
         this.quietSelection = quiet ? next : null;
      }
   }

   BarnyardLife(long seed) {
      this.random = new Random(seed);
   }

   private BarnyardLife.Chore next() {
      if (this.deck.isEmpty()) {
         Collections.addAll(this.deck, BarnyardLife.Chore.values());
         Collections.shuffle(this.deck, this.random);
         if (this.deck.getLast() == this.chore) {
            Collections.swap(this.deck, 0, this.deck.size() - 1);
         }
      }

      return this.deck.removeLast();
   }

   private void update(long now) {
      if (this.phaseAt == Long.MIN_VALUE) {
         this.phaseAt = now;
      }

      if (!this.dragging && (this.releasedAt == Long.MIN_VALUE || now - this.releasedAt >= 2000L)) {
         if ((double)(now - this.phaseAt) > 195000.0) {
            this.phaseAt = now - 6500L;
         }

         while ((double)(now - this.phaseAt) >= 6500.0) {
            this.from = this.chore.station;
            this.chore = this.next();
            this.called = false;
            this.phaseAt += 6500L;
         }
      }
   }

   BarnyardLife.Pose pose(long now, boolean quiet) {
      this.update(now);
      double t = (double)Math.max(0L, now - this.phaseAt);
      double f = Math.clamp(t / 1650.0, 0.0, 1.0);
      f = f * f * (3.0 - 2.0 * f);
      boolean justDropped = this.releasedAt != Long.MIN_VALUE && now - this.releasedAt < 2000L;
      String line = null;
      if (this.reaction != null && now - this.talkAt >= 0L && now - this.talkAt < 2000L) {
         line = this.reaction;
      } else if (!quiet && !this.dragging && !justDropped && t >= 3050.0 && t < 4900.0 && (this.called || (this.chore.ordinal() & 1) == 0)) {
         line = this.chore.line;
      }

      if (this.dragging) {
         return new BarnyardLife.Pose(this.chore, this.dragX, this.dragLift, 0.0, false, true, line);
      } else if (justDropped) {
         double elapsed = (double)Math.max(0L, now - this.releasedAt);
         double lift = quiet ? 0.0 : this.dropLift * (1.0 - Math.pow(Math.clamp(elapsed / 300.0, 0.0, 1.0), 2.0));
         return new BarnyardLife.Pose(this.chore, this.dropX, lift, 0.0, false, false, line);
      } else if (quiet) {
         return this.quietSelection != null
            ? new BarnyardLife.Pose(this.quietSelection, this.quietSelection.station, 0.0, 0.0, false, false, line)
            : new BarnyardLife.Pose(BarnyardLife.Chore.SNACK, this.releasedAt == Long.MIN_VALUE ? 0.7 : this.dropX, 0.0, 0.0, false, false, line);
      } else {
         return new BarnyardLife.Pose(
            this.chore,
            f >= 1.0 ? this.chore.station : this.from + (this.chore.station - this.from) * f,
            0.0,
            t / 1000.0,
            t < 1650.0 && Math.abs(this.chore.station - this.from) > 0.012,
            false,
            line
         );
      }
   }

   boolean isDragging() {
      return this.dragging;
   }

   void begin(long now, BarnyardLife.Pose p, double x, double lift) {
      this.quietSelection = null;
      this.called = false;
      this.dragging = true;
      this.dragX = p.x;
      this.dragLift = p.lift;
      this.grabX = p.x - x;
      this.grabLift = p.lift - lift;
      this.movementAt = now;
      this.peakSpeed = 0.0;
      this.reaction = null;
   }

   void move(long now, double x, double lift) {
      if (this.dragging) {
         double nx = Math.clamp(x + this.grabX, 0.0, 1.0);
         double ny = Math.clamp(lift + this.grabLift, 0.0, 1.0);
         double d = Math.hypot(nx - this.dragX, (ny - this.dragLift) * 0.43);
         if (d > 1.0E-5) {
            double sec = (double)Math.max(8L, now - this.movementAt) / 1000.0;
            double speed = d / sec;
            double decayed = this.peakSpeed * Math.exp((double)(-Math.max(0L, now - this.movementAt)) / 65.0);
            this.peakSpeed = Math.max(speed, decayed);
            this.movementAt = now;
         }

         this.dragX = nx;
         this.dragLift = ny;
      }
   }

   void release(long now, double x, double lift) {
      if (this.dragging) {
         this.move(now, x, lift);
         boolean rough = this.peakSpeed > 1.8 && now - this.movementAt < 145L;
         this.reaction = rough ? "Ouch!" : "Back to work.";
         this.talkAt = now;
         this.dragging = false;
         this.dropX = this.dragX;
         this.dropLift = this.dragLift;
         this.releasedAt = now;
         this.from = this.dropX;
         this.phaseAt = now + 2000L;
      }
   }

   void cancelDrag(long now) {
      if (this.dragging) {
         this.dragging = false;
         this.dropX = this.dragX;
         this.dropLift = 0.0;
         this.from = this.dragX;
         this.releasedAt = now;
         this.phaseAt = now + 2000L;
         this.reaction = null;
      }
   }

   static enum Chore {
      SOW(0.51, "Grow big!"),
      HOE(0.44, "Nice rows."),
      WATER(0.55, "A little rain."),
      DIG(0.61, "Found a spud!"),
      SNACK(0.73, "Tater break."),
      HAUL(0.41083333333333333, "One more crate!"),
      SWEEP(0.6083333333333333, "Mind the doors!"),
      MEND(0.17, "Scarf sits right."),
      BUTTERFLY(0.56, "Hey, little one!"),
      LANTERN(0.815, "Crate lamp lit.");

      final double station;
      final String line;

      private Chore(double station, String line) {
         this.station = station;
         this.line = line;
      }
   }

   static record Pose(BarnyardLife.Chore chore, double x, double lift, double beat, boolean walking, boolean held, String words) {
   }
}
