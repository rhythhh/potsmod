package org.pots.potsmod.features;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.TimeUnit;

final class TerritoryPollPolicy {
   static final long NORMAL_MS = 10000L;
   private int failures;
   private long notBefore;
   private boolean scheduled;

   boolean ready(long now) {
      return !this.scheduled || now - this.notBefore >= 0L;
   }

   void reset() {
      this.failures = 0;
      this.scheduled = false;
   }

   void success(long now) {
      this.failures = 0;
      this.schedule(now, 10000L);
   }

   long failure(long now, String retryAfter, Instant wall) {
      long backoff = Math.min(300000L, 10000L << Math.min(this.failures++, 5));
      this.failures = Math.min(6, this.failures);
      long delay = Math.max(backoff, retryMillis(retryAfter, wall));
      this.schedule(now, delay);
      return delay;
   }

   private void schedule(long now, long ms) {
      this.scheduled = true;
      this.notBefore = now + TimeUnit.MILLISECONDS.toNanos(ms);
   }

   private static long retryMillis(String raw, Instant wall) {
      if (raw == null) {
         return 0L;
      } else {
         try {
            return TimeUnit.SECONDS.toMillis(Math.clamp(Long.parseLong(raw.trim()), 0L, 86400L));
         } catch (RuntimeException var5) {
            try {
               return Math.clamp(
                  ZonedDateTime.parse(raw.trim(), DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() - wall.toEpochMilli(), 0L, 86400000L
               );
            } catch (RuntimeException var4) {
               return 0L;
            }
         }
      }
   }

   static long tick(String raw) {
      if (raw == null) {
         return 0L;
      } else {
         try {
            return OffsetDateTime.parse(raw.trim().replace(' ', 'T')).toInstant().toEpochMilli();
         } catch (RuntimeException var2) {
            return 0L;
         }
      }
   }
}
