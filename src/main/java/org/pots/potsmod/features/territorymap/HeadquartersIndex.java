package org.pots.potsmod.features.territorymap;

import java.util.*;

/** Resolves a whole snapshot, rather than asking every tile independently if it is an HQ. */
final class HeadquartersIndex {
    record Evidence(String territory, String guildKey, String declared, Boolean officialHq, boolean nativeHq) {}

    static Set<String> resolve(List<Evidence> evidence) {
        Map<String, List<Evidence>> groups = new HashMap<>();
        for (Evidence e : evidence) {
            if (e.guildKey != null && !e.guildKey.isBlank()) groups.computeIfAbsent(e.guildKey, k -> new ArrayList<>()).add(e);
        }
        Set<String> result = new HashSet<>();
        for (List<Evidence> group : groups.values()) {
            Map<String, String> owned = new HashMap<>();
            for (Evidence e : group) owned.put(fold(e.territory), e.territory);
            Set<String> declared = new HashSet<>(), official = new HashSet<>(), nativeOnly = new HashSet<>();
            boolean sawDeclaration = false;
            for (Evidence e : group) {
                if (e.declared != null && !e.declared.isBlank()) {
                    sawDeclaration = true;
                    String target = owned.get(fold(e.declared));
                    if (target != null) declared.add(target);
                }
                if (Boolean.TRUE.equals(e.officialHq)) official.add(e.territory);
                if (e.officialHq == null && e.nativeHq) nativeOnly.add(e.territory);
            }
            // Only choose an owned, unambiguous target. Never guess based on capture time:
            // moving HQ doesn't change a territory's acquisition timestamp.
            if (declared.size() == 1) result.add(declared.iterator().next());
            else if (official.size() == 1 && (!sawDeclaration || declared.contains(official.iterator().next()))) result.add(official.iterator().next());
            else if (!sawDeclaration && official.isEmpty() && nativeOnly.size() == 1) result.add(nativeOnly.iterator().next());
        }
        return result;
    }

    private static String fold(String name) { return name.trim().replace('’',(char)39).toLowerCase(Locale.ROOT); }
    private HeadquartersIndex() {}
}
