package org.pots.potsmod.features;

import java.net.http.HttpHeaders;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.TimeUnit;

final class TerritoryPollPolicy {
   static final long NORMAL_MS = 10000L;
   private static final long ALIGN_COOLDOWN_NS = TimeUnit.MINUTES.toNanos(1L);
   private static final long ALIGN_MAX_DELAY_NS = TimeUnit.MILLISECONDS.toNanos(2500L);
   private int failures;
   private long lastAlignment;
   private boolean aligned;
   private long notBefore;
   private boolean scheduled;

   boolean ready(long now) {
      return !this.scheduled || now - this.notBefore >= 0L;
   }

   void reset() {
      this.failures = 0;
      this.scheduled = false;
      this.aligned = false;
   }

   void success(long started, long now, long cacheRemainingMs) {
      this.failures = 0;
      // Preserve a ten-second floor between starts and at least one second after a slow reply.
      long next = Math.max(started, now - TimeUnit.MILLISECONDS.toNanos(NORMAL_MS - 1000L))
         + TimeUnit.MILLISECONDS.toNanos(NORMAL_MS);
      if (cacheRemainingMs >= 0L && cacheRemainingMs <= 2000L
         && (!this.aligned || now - this.lastAlignment >= ALIGN_COOLDOWN_NS)) {
         // When we keep seeing the shared cache just before it expires, shift a single poll
         // to just after the *following* cache boundary. Never send an extra request.
         long phased = now + TimeUnit.MILLISECONDS.toNanos(NORMAL_MS + cacheRemainingMs + 200L);
         if (phased - next > 0L && phased - next <= ALIGN_MAX_DELAY_NS) {
            next = phased;
            this.lastAlignment = now;
            this.aligned = true;
         }
      }

      this.scheduled = true;
      this.notBefore = next;
   }

   static long cacheRemainingNearExpiry(HttpHeaders headers) {
      if (!"shared".equalsIgnoreCase(headers.firstValue("cache-source").orElse(""))
         || !headers.allValues("cache-control").stream()
            .flatMap(v -> java.util.Arrays.stream(v.split(",")))
            .anyMatch(v -> v.trim().equalsIgnoreCase("max-age=10"))) {
         return -1L;
      }

      try {
         long age = Long.parseLong(headers.firstValue("age").orElse("-1"));
         if (age < 8L || age > 10L) return -1L;
         ZonedDateTime date = ZonedDateTime.parse(headers.firstValue("date").orElse(""), DateTimeFormatter.RFC_1123_DATE_TIME);
         ZonedDateTime expiry = ZonedDateTime.parse(headers.firstValue("expires").orElse(""), DateTimeFormatter.RFC_1123_DATE_TIME);
         long remaining = expiry.toInstant().toEpochMilli() - date.toInstant().toEpochMilli();
         return remaining >= 0L && remaining <= 2000L ? remaining : -1L;
      } catch (RuntimeException ignored) {
         return -1L;
      }
   }

   long failure(long now, String retryAfter, Instant wall) {
      long backoff = Math.min(300000L, NORMAL_MS << Math.min(this.failures++, 5));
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
