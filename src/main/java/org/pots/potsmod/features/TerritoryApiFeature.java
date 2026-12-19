package org.pots.potsmod.features;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.wynntils.core.components.Managers;
import com.wynntils.models.territories.TerritoryInfo;
import com.wynntils.models.territories.type.GuildResource;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Map.Entry;
import java.util.concurrent.TimeUnit;
import lombok.Generated;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.pots.potsmod.PotsmodClient;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.eventbus.REventBus;
import org.pots.potsmod.models.events.GuildMapResourcesUpdateEvent;
import org.pots.potsmod.models.events.GuildMapUpdateEvent;
import org.pots.potsmod.util.TerritoryUtils;
import org.pots.potsmod.util.WebUtils;

public class TerritoryApiFeature extends Feature {
   private final TerritoryPollPolicy policy = new TerritoryPollPolicy();
   private ClientPacketListener active;
   private long generation;
   private boolean inFlight;
   private Map<String, TerritoryInfo> rows = Map.of();
   // Only the latest immutable response is retained. Identical replies renew freshness without
   // decoding hundreds of rows or invalidating all map/estimate caches again.
   private String lastBody;
   private Map<String, String> declaredHqs = Map.of();
   private boolean completeRows;
   private long revision;
   private long lastAccepted;
   private long territoryLastTick;

   private static TerritoryApiFeature.Result read(HttpResponse<String> reply, String previousBody) {
      if (reply.statusCode() != 200) {
         String retry = reply.headers().firstValue("retry-after").orElse(null);
         if (retry == null && reply.statusCode() == 429) {
            retry = reply.headers().firstValue("ratelimit-reset").orElse(null);
         }
         return new TerritoryApiFeature.Result(reply.statusCode(), retry, 0L, null, null, null, false, -1L);
      } else {
         long tick = TerritoryPollPolicy.tick(reply.headers().firstValue("territorylasttick").orElse(null));
         String body = reply.body();
         long cacheRemaining = TerritoryPollPolicy.cacheRemainingNearExpiry(reply.headers());
         if (body != null && body.equals(previousBody)) return new Result(200, null, tick, null, null, null, false, cacheRemaining);
         JsonObject doc = JsonParser.parseString(body).getAsJsonObject();
         Map<String, String> declared = new HashMap<>();
         // Keep downstream estimates in step with the same canonical marker. A guild can
         // move HQ without recapturing either holding; stale per-territory flags otherwise
         // give the former HQ a second copy of the large HQ tower bonuses.
         Map<String, String> confirmed = new HashMap<>();
         java.util.Set<String> conflicts = new java.util.HashSet<>();
         for (Entry<String, JsonElement> e : doc.entrySet()) {
            JsonObject row = object(e.getValue());
            JsonObject guild = row == null ? null : object(row.get("guild"));
            String identity = identity(guild), target = guild == null ? null : string(guild.get("hq"));
            if (identity == null || target == null) continue;
            JsonObject targetRow = object(doc.get(target));
            if (targetRow == null || !identity.equals(identity(object(targetRow.get("guild"))))) continue;
            String previous = confirmed.putIfAbsent(identity, target);
            if (previous != null && !previous.equals(target)) conflicts.add(identity);
         }
         conflicts.forEach(confirmed::remove);
         Map<String, TerritoryInfo> parsed = new HashMap<>();

         for (Entry<String, JsonElement> entry : doc.entrySet()) {
            if (entry.getValue().isJsonObject()) {
               JsonObject row = entry.getValue().getAsJsonObject();
               if (row.has("guild") && row.has("location")) {
                  row.addProperty("name", entry.getKey());
                  String canonical = confirmed.get(identity(object(row.get("guild"))));
                  if (canonical != null) row.addProperty("hq", canonical.equals(entry.getKey()));

                  try {
                     parsed.put(entry.getKey(), TerritoryUtils.territoryInfoFromJson(row));
                     JsonElement hq = row.getAsJsonObject("guild").get("hq");
                     if (hq != null && hq.isJsonPrimitive() && hq.getAsJsonPrimitive().isString()) {
                        String value = hq.getAsString().trim();
                        if (!value.isEmpty()) declared.put(entry.getKey(), value);
                     }
                  } catch (RuntimeException var7) {
                  }
               }
            }
         }

         if (parsed.isEmpty()) {
            throw new IllegalArgumentException("No usable territory rows");
         } else {
            return new TerritoryApiFeature.Result(
               200, null, tick, Map.copyOf(parsed), Map.copyOf(declared), body, parsed.size() == doc.size(), cacheRemaining
            );
         }
      }
   }

   private static JsonObject object(JsonElement value) {
      return value != null && value.isJsonObject() ? value.getAsJsonObject() : null;
   }

   private static String string(JsonElement value) {
      if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) return null;
      String text = value.getAsString().trim();
      return text.isEmpty() ? null : text;
   }

   private static String identity(JsonObject guild) {
      if (guild == null) return null;
      String uuid = string(guild.get("uuid")), name = string(guild.get("name"));
      return uuid != null ? "u:"+uuid : name != null ? "n:"+name.toLowerCase(java.util.Locale.ROOT) : null;
   }

   private void onTick(Minecraft mc) {
      ClientPacketListener wanted = this.enabled && mc.level != null && mc.player != null && Managers.Connection.onServer() ? mc.getConnection() : null;
      if (wanted != this.active) {
         this.generation++;
         this.active = wanted;
         this.inFlight = false;
         this.rows = Map.of();
         this.declaredHqs = Map.of();
         this.completeRows = false;
         this.lastBody = null;
         this.revision++;
         this.territoryLastTick = 0L;
         this.policy.reset();
      }

      if (this.active != null && !this.inFlight && this.policy.ready(System.nanoTime())) {
         this.inFlight = true;
         long ticket = this.generation;
         String previousBody = this.lastBody;
         long started = System.nanoTime();
         String base = PotsmodConfig.getData().getApiBase();
         WebUtils.queryRawAPIAsyncH((base.endsWith("/") ? base : base + "/") + "guild/list/territory", Duration.ofSeconds(10L))
            .thenApply(reply -> read(reply, previousBody))
            .whenComplete((res, error) -> mc.execute(() -> {
                  if (ticket == this.generation && this.active == mc.getConnection() && this.enabled) {
                     this.inFlight = false;
                     long now = System.nanoTime();
                     if (error == null && res.status == 200) {
                        boolean changed = res.rows != null || !this.fresh();
                        if (res.rows != null) {
                           this.rows = res.rows;
                           this.declaredHqs = res.declared;
                           this.completeRows = res.completeRows;
                           this.lastBody = res.body;
                        }
                        this.lastAccepted = now;
                        this.policy.success(started, now, res.cacheRemainingMs);
                        if (changed) this.revision++;
                        if (this.territoryLastTick != res.tick) {
                           this.territoryLastTick = res.tick;
                           REventBus.dispatch(new GuildMapResourcesUpdateEvent());
                        }

                        if (changed) REventBus.dispatch(new GuildMapUpdateEvent());
                     } else {
                        long delay = this.policy.failure(now, res == null ? null : res.retry, Instant.now());
                        PotsmodClient.LOGGER.debug("Territory refresh unavailable; retry in {} ms", delay);
                     }
                  }
               }));
      }
   }

   private boolean fresh() {
      return !this.rows.isEmpty() && System.nanoTime() - this.lastAccepted <= TimeUnit.SECONDS.toNanos(75L);
   }

   public Collection<TerritoryInfo> freshRows() {
      return (Collection<TerritoryInfo>)(this.fresh() ? this.rows.values() : List.of());
   }

   /** A successful, fully parsed ownership map from the unpaginated territory endpoint. */
   public boolean hasCompleteRows() {
      return this.fresh() && this.completeRows;
   }

   public long sceneRevision() {
      return this.fresh() ? this.revision : ~this.revision;
   }

   public String declaredHeadquarters(String territory) {
      return territory != null && this.fresh() ? this.declaredHqs.get(territory) : null;
   }

   public TerritoryInfo freshRow(String name) {
      return name != null && this.fresh() ? this.rows.get(name) : null;
   }

   public TerritoryInfo fillMissing(String name, TerritoryInfo visible) {
      if (visible != null && this.fresh()) {
         TerritoryInfo sample = this.rows.get(name);
         return sample != null
               && sample.hasDetails()
               && (visible.getStorage(GuildResource.EMERALD) == null || visible.isHeadquarters() != sample.isHeadquarters())
               && Objects.equals(visible.getGuild(), sample.getGuild())
               && (visible.getAcquired() == null || visible.getAcquired().equals(sample.getAcquired()))
            ? sample
            : visible;
      } else {
         return visible;
      }
   }

   @Override
   public void init() {
      ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
   }

   @Generated
   public long getTerritoryLastTick() {
      return this.territoryLastTick;
   }

   private static record Result(int status, String retry, long tick, Map<String, TerritoryInfo> rows, Map<String, String> declared, String body, boolean completeRows, long cacheRemainingMs) {
   }
}
