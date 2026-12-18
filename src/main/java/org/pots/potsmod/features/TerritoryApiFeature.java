package org.pots.potsmod.features;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.wynntils.core.components.Managers;
import com.wynntils.models.territories.TerritoryInfo;
import com.wynntils.models.territories.type.GuildResource;
import java.net.http.HttpResponse;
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
   private long lastAccepted;
   private long territoryLastTick;

   private static TerritoryApiFeature.Result read(HttpResponse<String> reply) {
      if (reply.statusCode() != 200) {
         return new TerritoryApiFeature.Result(reply.statusCode(), reply.headers().firstValue("retry-after").orElse(null), 0L, Map.of());
      } else {
         JsonObject doc = JsonParser.parseString(reply.body()).getAsJsonObject();
         Map<String, TerritoryInfo> parsed = new HashMap<>();

         for (Entry<String, JsonElement> entry : doc.entrySet()) {
            if (entry.getValue().isJsonObject()) {
               JsonObject row = entry.getValue().getAsJsonObject();
               if (row.has("guild") && row.has("location")) {
                  row.addProperty("name", entry.getKey());

                  try {
                     parsed.put(entry.getKey(), TerritoryUtils.territoryInfoFromJson(row));
                  } catch (RuntimeException var7) {
                  }
               }
            }
         }

         if (parsed.isEmpty()) {
            throw new IllegalArgumentException("No usable territory rows");
         } else {
            return new TerritoryApiFeature.Result(
               200, null, TerritoryPollPolicy.tick(reply.headers().firstValue("territorylasttick").orElse(null)), Map.copyOf(parsed)
            );
         }
      }
   }

   private void onTick(Minecraft mc) {
      ClientPacketListener wanted = this.enabled && mc.level != null && mc.player != null && Managers.Connection.onServer() ? mc.getConnection() : null;
      if (wanted != this.active) {
         this.generation++;
         this.active = wanted;
         this.inFlight = false;
         this.rows = Map.of();
         this.territoryLastTick = 0L;
         this.policy.reset();
      }

      if (this.active != null && !this.inFlight && this.policy.ready(System.nanoTime())) {
         this.inFlight = true;
         long ticket = this.generation;
         String base = PotsmodConfig.getData().getApiBase();
         WebUtils.queryRawAPIAsyncH((base.endsWith("/") ? base : base + "/") + "guild/list/territory")
            .thenApply(TerritoryApiFeature::read)
            .whenComplete((res, error) -> mc.execute(() -> {
                  if (ticket == this.generation && this.active == mc.getConnection() && this.enabled) {
                     this.inFlight = false;
                     long now = System.nanoTime();
                     if (error == null && res.status == 200) {
                        this.rows = res.rows;
                        this.lastAccepted = now;
                        this.policy.success(now);
                        if (this.territoryLastTick != res.tick) {
                           this.territoryLastTick = res.tick;
                           REventBus.dispatch(new GuildMapResourcesUpdateEvent());
                        }

                        REventBus.dispatch(new GuildMapUpdateEvent());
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

   public TerritoryInfo freshRow(String name) {
      return name != null && this.fresh() ? this.rows.get(name) : null;
   }

   public TerritoryInfo fillMissing(String name, TerritoryInfo visible) {
      if (visible != null && this.fresh() && visible.getStorage(GuildResource.EMERALD) == null) {
         TerritoryInfo sample = this.rows.get(name);
         return sample != null
               && sample.hasDetails()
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

   private static record Result(int status, String retry, long tick, Map<String, TerritoryInfo> rows) {
   }
}
