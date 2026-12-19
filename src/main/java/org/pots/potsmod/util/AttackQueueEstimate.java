package org.pots.potsmod.util;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/** Open-route estimate only. Public map links do not describe the server's route conditions. */
final class AttackQueueEstimate {
   private AttackQueueEstimate() {
   }

   static String key(String value) {
      return value == null ? "" : value.strip().replace('’', '\'').toLowerCase(Locale.ROOT);
   }

   static Map<String, Integer> byDestination(String headquarters,
         Function<String, ? extends Collection<String>> links) {
      String start = key(headquarters);
      if (start.isEmpty()) return Map.of();
      ArrayDeque<String> pending = new ArrayDeque<>();
      Map<String, Integer> minutes = new HashMap<>();
      pending.add(start);
      // Open-route estimate: one base minute plus one per link. Keep the HQ baseline
      // for comparison even though your own HQ cannot actually be attacked.
      minutes.put(start, 1);
      while (!pending.isEmpty()) {
         String from = pending.removeFirst();
         Collection<String> neighbors = links.apply(from);
         if (neighbors == null) continue;
         for (String neighbor : neighbors) {
            String next = key(neighbor);
            if (!next.isEmpty() && minutes.putIfAbsent(next, minutes.get(from) + 1) == null) {
               pending.addLast(next);
            }
         }
      }
      return Map.copyOf(minutes);
   }

   /** Trust a unique candidate within one source, never blend moving HQ flags across sources. */
   static String headquarters(List<? extends Collection<String>> sources, Map<String, String> owners,
         Collection<String> guildIdentities) {
      for (Collection<String> source : sources) {
         List<String> candidates = source.stream().map(AttackQueueEstimate::key)
            .filter(name -> !name.isEmpty() && guildIdentities.contains(owners.getOrDefault(name, "")))
            .distinct().limit(2).toList();
         if (candidates.size() == 1) return candidates.getFirst();
      }
      return "";
   }

   static String label(String territory, boolean guildKnown, String hq, boolean friendly, Map<String, Integer> minutes) {
      return label(territory, guildKnown, hq, friendly, minutes, MissingHq.UNCONFIRMED);
   }

   enum MissingHq {
      NO_MAP_DATA("Waiting for map data"),
      NO_HOLDINGS("No owned territories · check /guild attack"),
      UNCONFIRMED("HQ not confirmed · check /guild manage");

      final String label;
      MissingHq(String label) { this.label = label; }
   }

   static MissingHq missingHq(boolean hasMapRows, boolean completeSnapshot, boolean ownsTerritory) {
      if (!hasMapRows) return MissingHq.NO_MAP_DATA;
      return completeSnapshot && !ownsTerritory ? MissingHq.NO_HOLDINGS : MissingHq.UNCONFIRMED;
   }

   static String label(String territory, boolean guildKnown, String hq, boolean friendly,
         Map<String, Integer> minutes, MissingHq missingHq) {
      String target = key(territory);
      if (!guildKnown) return "Guild not detected in game";
      if (target.isEmpty()) return "Unknown";
      if (hq.isEmpty()) return missingHq.label;
      Integer estimate = minutes.get(target);
      if (estimate == null) return "No open route in map data";
      return "~" + estimate + "m" + (friendly ? " · own territory" : "");
   }
}
