package org.pots.potsmod.features.territorymap;

import com.wynntils.core.components.Models;
import com.wynntils.models.guild.profile.GuildProfile;
import com.wynntils.models.territories.TerritoryInfo;
import com.wynntils.models.territories.TerritoryInfo.GuildInfo;
import com.wynntils.services.map.pois.TerritoryPoi;
import com.wynntils.utils.colors.CommonColors;
import com.wynntils.utils.colors.CustomColor;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Disconnect;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Join;
import net.minecraft.ChatFormatting;
import org.pots.potsmod.features.TerritoryApiFeature;
import org.pots.potsmod.managers.FeatureManager;

public final class MapOwnership {
   private static final long PENDING_MS = 300000L;
   private static final long SKEW_MS = 30000L;
   private static final Map<String, MapOwnership.Cell> cells = new HashMap<>();

   private static long captureRevision;

   static long captureRevision() { return captureRevision; }

   private static void reset() {
      cells.clear();
      captureRevision++;
   }

   private MapOwnership() {
   }

   public static void registerSessionReset() {
      ClientPlayConnectionEvents.JOIN.register((Join)(handler, sender, client) -> reset());
      ClientPlayConnectionEvents.DISCONNECT.register((Disconnect)(handler, client) -> reset());
   }

   private static String key(String territory) {
      return territory.replace('’', '\'');
   }

   private static boolean sameTag(String a, String b) {
      return a != null && b != null && !a.isBlank() && a.equalsIgnoreCase(b);
   }

   private static boolean dated(TerritoryInfo r) {
      return r != null && r.getAcquired() != null && r.getGuildInfo() != null;
   }

   private static TerritoryInfo newer(TerritoryInfo a, TerritoryInfo b) {
      return !dated(b) ? a : (dated(a) && !b.getAcquired().isAfter(a.getAcquired()) ? a : b);
   }

   private static boolean usable(TerritoryInfo r) {
      return r != null && r.getGuildInfo() != null && (r.hasDetails() || !r.getGuildInfo().equals(GuildInfo.NONE));
   }

   private static TerritoryInfo supplemental(String name) {
      TerritoryApiFeature feed = FeatureManager.getTerritoryApiFeature();
      return feed == null ? null : feed.freshRow(name);
   }

   public static void captured(String territoryName, String guildPrefix) {
      String territory = ChatFormatting.stripFormatting(territoryName);
      String prefix = ChatFormatting.stripFormatting(guildPrefix);
      if (territory != null && prefix != null && !territory.isBlank() && !prefix.isBlank()) {
         String name = key(territory);
         MapOwnership.Cell c = cells.computeIfAbsent(name, n -> new MapOwnership.Cell());
         if (c.pending == null || !sameTag(c.pending.owner.tag(), prefix)) {
            captureRevision++;
            Instant wall = Instant.now();
            TerritoryInfo api = Models.Territory.getApiTerritoryInfo(territory);
            TerritoryInfo newest = newer(api, supplemental(territory));
            TerritoryInfo previous = c.high;
            if (dated(newest) && (previous == null || newest.getAcquired().isAfter(previous.getAcquired()))) {
               c.high = newest;
            }

            if (dated(c.high)
               && sameTag(prefix, c.high.getGuildPrefix())
               && (c.pending == null || c.high != previous)
               && Math.abs(wall.toEpochMilli() - c.high.getAcquired().toEpochMilli()) <= 30000L) {
               c.pending = null;
            } else {
               GuildInfo guild = guildForPrefix(prefix);
               c.pending = new MapOwnership.Pending(new MapOwnership.Owner(guild, wall), wall, System.nanoTime() + 300000000000L);
            }
         }
      }
   }

   private static GuildInfo guildForPrefix(String prefix) {
      Optional<GuildProfile> profile = Models.Guild.getGuildProfile(Models.Guild.getGuildNameFromString(prefix));
      if (profile.isPresent() && sameTag(prefix, profile.get().prefix())) {
         GuildProfile g = profile.get();
         return new GuildInfo(g.name(), g.prefix(), Optional.ofNullable(g.color()));
      } else {
         for (TerritoryPoi poi : Models.Territory.getTerritoryPois()) {
            TerritoryInfo r = poi.getTerritoryInfo();
            if (usable(r) && sameTag(prefix, r.getGuildPrefix())) {
               return r.getGuildInfo();
            }
         }

         return new GuildInfo("", prefix, Optional.empty());
      }
   }

   static TerritoryInfo matchingDetails(String territory, MapOwnership.Owner owner, TerritoryInfo preferred) {
      MapOwnership.Cell c = cells.get(key(territory));
      if (c != null && c.pending != null) {
         return null;
      } else if (!owner.matches(preferred) || preferred.getAcquired() != null && owner.acquired() != null && !owner.acquired().equals(preferred.getAcquired())) {
         return c != null && owner.matches(c.high) ? c.high : null;
      } else {
         return preferred;
      }
   }

   static MapOwnership.Owner resolve(String territory, TerritoryInfo visible, TerritoryInfo api) {
      return resolve(territory, visible, api, supplemental(territory), System.nanoTime());
   }

   static MapOwnership.Owner resolve(String territory, TerritoryInfo visible, TerritoryInfo api, TerritoryInfo supplement, long now) {
      if (territory != null && !territory.isBlank()) {
         MapOwnership.Cell c = cells.computeIfAbsent(key(territory), n -> new MapOwnership.Cell());
         TerritoryInfo newest = newer(newer(dated(visible) ? visible : null, api), supplement);
         MapOwnership.Pending p = c.pending;
         if (p != null) {
            if (dated(newest)) {
               boolean confirms = p.owner.matches(newest)
                  && (c.high == null || newest.getAcquired().isAfter(c.high.getAcquired()))
                  && newest.getAcquired().toEpochMilli() >= p.received.toEpochMilli() - 30000L;
               boolean supersedes = !p.owner.matches(newest)
                  && (c.high == null || newest.getAcquired().isAfter(c.high.getAcquired()))
                  && newest.getAcquired().toEpochMilli() > p.received.toEpochMilli() + 30000L;
               if (confirms || supersedes) {
                  c.high = newest;
                  c.pending = null;
                  return c.from(newest);
               }
            }

            if (now - p.deadline >= 0L) {
               return MapOwnership.Owner.UNKNOWN;
            } else {
               return p.owner.guild().name().isEmpty() && usable(visible) && p.owner.matches(visible)
                  ? new MapOwnership.Owner(visible.getGuildInfo(), p.owner.acquired())
                  : p.owner;
            }
         } else {
            if (dated(newest)
               && (
                  c.high == null
                     || newest.getAcquired().isAfter(c.high.getAcquired())
                     || newest.getAcquired().equals(c.high.getAcquired()) && sameTag(newest.getGuildPrefix(), c.high.getGuildPrefix())
               )) {
               c.high = newest;
            }

            return c.high != null ? c.from(c.high) : c.from(usable(visible) ? visible : (usable(api) ? api : (usable(supplement) ? supplement : null)));
         }
      } else {
         return MapOwnership.Owner.UNKNOWN;
      }
   }

   private static final class Cell {
      TerritoryInfo high;
      MapOwnership.Pending pending;
      TerritoryInfo winner;
      MapOwnership.Owner memo;

      MapOwnership.Owner from(TerritoryInfo row) {
         if (row == null) {
            return MapOwnership.Owner.UNKNOWN;
         } else {
            if (this.winner != row || this.memo == null) {
               this.winner = row;
               this.memo = new MapOwnership.Owner(row.getGuildInfo(), row.getAcquired());
            }

            return this.memo;
         }
      }
   }

   static record Owner(GuildInfo guild, Instant acquired) {
      static final MapOwnership.Owner UNKNOWN = new MapOwnership.Owner(null, null);

      String name() {
         return this.guild == null ? null : this.guild.name();
      }

      String tag() {
         return this.guild == null ? null : this.guild.prefix();
      }

      CustomColor color() {
         return this.guild == null
            ? CommonColors.WHITE
            : this.guild
               .color()
               .orElseGet(
                  () -> this.name() != null && !this.name().isBlank()
                        ? Objects.requireNonNullElse(Models.Guild.getColor(this.name()), CommonColors.WHITE)
                        : CommonColors.WHITE
               );
      }

      boolean matches(TerritoryInfo row) {
         return this.guild != null && row != null && row.getGuildInfo() != null && MapOwnership.sameTag(this.tag(), row.getGuildPrefix());
      }
   }

   private static record Pending(MapOwnership.Owner owner, Instant received, long deadline) {
   }
}
