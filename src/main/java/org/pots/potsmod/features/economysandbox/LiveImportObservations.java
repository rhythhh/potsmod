package org.pots.potsmod.features.economysandbox;

import com.wynntils.core.components.Models;
import com.wynntils.models.territories.TerritoryInfo;
import com.wynntils.models.territories.type.GuildResourceValues;
import com.wynntils.models.territories.type.TerritoryUpgrade;
import java.time.Instant;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;

public final class LiveImportObservations {
   private static Map<String, LiveImportObservations.Row> rows = Map.of();
   private static Object connection;
   private static Object world;
   private static long seen;

   private LiveImportObservations() {
   }

   static void clear() {
      rows = Map.of();
      world = null;
      connection = null;
   }

   public static void forget(String name) {
      if (!rows.isEmpty() && name != null) {
         String cleaned = ChatFormatting.stripFormatting(name);
         if (cleaned != null) {
            Map<String, LiveImportObservations.Row> retained = new HashMap<>(rows);
            retained.keySet().removeIf(k -> k.replace('’', '\'').equals(cleaned.replace('’', '\'')));
            rows = Map.copyOf(retained);
         }
      }
   }

   static void record(Minecraft mc, String guild, Collection<ImportRow> items, EconomySandboxState staged) {
      clear();
      if (mc.level != null && mc.getConnection() != null && !guild.isBlank() && guild.equalsIgnoreCase(Models.Guild.getGuildName())) {
         Map<String, LiveImportObservations.Row> captured = new HashMap<>();

         for (ImportRow item : items) {
            String name = item.name();
            TerritoryInfo info = Models.Territory.getApiTerritoryInfo(name);
            if (info != null
               && info.getGuildInfo() != null
               && guild.equalsIgnoreCase(info.getGuild())
               && info.getAcquired() != null
               && info.getAcquired().isAfter(Instant.EPOCH)
               && (
                  info.getDefences() == null
                     || info.getDefences() == GuildResourceValues.NONE
                     || info.getDefences().name().equals(staged.getTerritory(name).getDefenseDifficultyName().toUpperCase(Locale.ROOT).replace(' ', '_'))
               )) {
               EnumMap<TerritoryUpgrade, Integer> levels = new EnumMap<>(TerritoryUpgrade.class);

               for (TerritoryUpgrade upgrade : TerritoryUpgrade.values()) {
                  levels.put(upgrade, item.upgrades().getOrDefault(upgrade, 0));
               }

               captured.put(name, new LiveImportObservations.Row(guild, info.getAcquired(), Map.copyOf(levels)));
            }
         }

         rows = Map.copyOf(captured);
         connection = mc.getConnection();
         world = mc.level;
         seen = System.nanoTime();
      }
   }

   public static Map<TerritoryUpgrade, Integer> getFreshObservedUpgrades(String name, TerritoryInfo selected) {
      if (name != null && selected != null && selected.getGuildInfo() != null && !rows.isEmpty()) {
         Minecraft mc = Minecraft.getInstance();
         if (world != null && world == mc.level && connection == mc.getConnection() && System.nanoTime() - seen < 60000000000L) {
            LiveImportObservations.Row row = rows.get(name);
            if (row != null
               && row.guild.equalsIgnoreCase(Models.Guild.getGuildName())
               && row.guild.equalsIgnoreCase(selected.getGuild())
               && row.acquired.equals(selected.getAcquired())) {
               TerritoryInfo current = Models.Territory.getApiTerritoryInfo(name);
               return current != null
                     && current.getGuildInfo() != null
                     && row.guild.equalsIgnoreCase(current.getGuild())
                     && row.acquired.equals(current.getAcquired())
                  ? row.levels
                  : Map.of();
            } else {
               return Map.of();
            }
         } else {
            return Map.of();
         }
      } else {
         return Map.of();
      }
   }

   private static record Row(String guild, Instant acquired, Map<TerritoryUpgrade, Integer> levels) {
   }
}
