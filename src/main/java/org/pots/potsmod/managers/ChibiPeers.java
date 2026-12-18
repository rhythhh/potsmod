package org.pots.potsmod.managers;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

final class ChibiPeers {
   private static final long FRESH = TimeUnit.SECONDS.toNanos(45L);
   private Map<UUID, String> tracked = Map.of();
   private volatile Map<UUID, Long> active = Map.of();
   private int cursor;

   static String key(UUID id) {
      try {
         byte[] bytes = ("potsmod/chibi/1:" + id.toString().replace("-", "")).getBytes(StandardCharsets.US_ASCII);
         return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
      } catch (NoSuchAlgorithmException var2) {
         throw new AssertionError(var2);
      }
   }

   synchronized void track(Set<UUID> visible) {
      if (!this.tracked.keySet().equals(visible)) {
         Map<UUID, String> next = new HashMap<>();

         for (UUID id : visible) {
            String cached = this.tracked.get(id);
            next.put(id, cached != null ? cached : key(id));
         }

         this.tracked = Map.copyOf(next);
         Map<UUID, Long> alive = new HashMap<>(this.active);
         alive.keySet().retainAll(visible);
         this.active = Map.copyOf(alive);
      }
   }

   synchronized ChibiPeers.Batch begin() {
      TreeSet<String> all = new TreeSet<>();
      this.tracked.values().forEach(k -> all.add(k.substring(0, 2)));
      ArrayList<String> buckets = new ArrayList<>(all);
      Set<String> selected = new LinkedHashSet<>();
      if (!buckets.isEmpty()) {
         int amount = Math.min(64, buckets.size());

         for (int i = 0; i < amount; i++) {
            selected.add(buckets.get((this.cursor + i) % buckets.size()));
         }

         this.cursor = (this.cursor + amount) % buckets.size();
      }

      HashMap<UUID, String> expected = new HashMap<>();
      this.tracked.forEach((id, k) -> {
         if (selected.contains(k.substring(0, 2))) {
            expected.put(id, k);
         }
      });
      return new ChibiPeers.Batch(Set.copyOf(selected), Map.copyOf(expected));
   }

   synchronized void accept(ChibiPeers.Batch batch, JsonElement response, long now) {
      if (response != null && response.isJsonObject()) {
         JsonObject obj = response.getAsJsonObject();
         JsonElement keys = obj.get("keys");
         JsonElement v = obj.get("v");
         if (v != null && v.isJsonPrimitive() && v.getAsJsonPrimitive().isNumber() && "1".equals(v.getAsString()) && keys != null && keys.isJsonArray()) {
            Set<String> included = new HashSet<>();

            for (JsonElement item : keys.getAsJsonArray()) {
               if (item.isJsonPrimitive() && item.getAsJsonPrimitive().isString()) {
                  included.add(item.getAsString());
               }
            }

            HashMap<UUID, Long> next = new HashMap<>();
            this.active.forEach((id, until) -> {
               if (until - now > 0L && this.tracked.containsKey(id) && !batch.expected.containsKey(id)) {
                  next.put(id, until);
               }
            });
            batch.expected.forEach((id, key) -> {
               if (key.equals(this.tracked.get(id)) && included.contains(key)) {
                  next.put(id, now + FRESH);
               }
            });
            this.active = Map.copyOf(next);
         } else {
            this.active = Map.of();
         }
      } else {
         this.active = Map.of();
      }
   }

   boolean draws(UUID id, long now) {
      Long until = this.active.get(id);
      return until != null && until - now > 0L;
   }

   synchronized void clear() {
      this.active = Map.of();
   }

   static record Batch(Set<String> buckets, Map<UUID, String> expected) {
      JsonObject wire(boolean enabled) {
         JsonObject obj = new JsonObject();
         obj.addProperty("v", 1);
         obj.addProperty("enabled", enabled);
         JsonArray a = new JsonArray();
         this.buckets.forEach(a::add);
         obj.add("buckets", a);
         return obj;
      }
   }
}
