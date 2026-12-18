package org.pots.potsmod.managers;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

final class BackendRetry {
   private UUID account;
   private long notBefore;
   private int failures;
   private boolean waiting;

   boolean ready(UUID current, long now) {
      if (!Objects.equals(this.account, current)) {
         this.account = current;
         this.reset();
      }

      return current != null && (!this.waiting || now - this.notBefore >= 0L);
   }

   void failed(long now) {
      long seconds = Math.min(300L, 3L << Math.min(this.failures, 7));
      this.notBefore = now + TimeUnit.SECONDS.toNanos(seconds);
      this.failures = Math.min(7, this.failures + 1);
      this.waiting = true;
   }

   void reset() {
      this.waiting = false;
      this.failures = 0;
   }
}
