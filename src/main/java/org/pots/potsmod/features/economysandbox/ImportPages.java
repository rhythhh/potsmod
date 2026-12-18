package org.pots.potsmod.features.economysandbox;

import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ImportPages<T> {
   static final int PAPER = 14;
   static final int PREVIOUS = 9;
   static final int NEXT = 27;
   static final int GRID_END = 45;
   static final int PAGE = 35;
   static final int UNKNOWN = -1;
   private static final Pattern PAPER_COUNT = Pattern.compile("^Territories\\s*\\[\\s*(\\d{1,3})(?:\\s+territor(?:y|ies))?\\s*]$", 2);
   private final Map<String, T> roster = new LinkedHashMap<>();
   private Set<String> departed = Set.of();
   private boolean atFirst;
   private boolean complete;
   private int moves;

   static boolean grid(int slot) {
      return slot >= 0 && slot < 45 && slot % 9 >= 2;
   }

   static String guild(String title, String menu) {
      if (title != null && title.endsWith(": " + menu)) {
         String candidate = title.substring(0, title.length() - 2 - menu.length()).strip();
         return !candidate.isBlank() && candidate.indexOf(58) < 0 ? candidate : "";
      } else {
         return "";
      }
   }

   static boolean territoryPaper(String name) {
      return name.equalsIgnoreCase("Territories")
         || name.regionMatches(true, 0, "Territories [", 0, "Territories [".length()) && name.endsWith("]") && name.length() > "Territories []".length();
   }

   static int paperCount(String name) {
      Matcher m = PAPER_COUNT.matcher(name);
      return m.matches() ? Integer.parseInt(m.group(1)) : -1;
   }

   Map<String, T> result() {
      if (!this.complete) {
         throw new IllegalStateException("Still missing territory pages");
      } else {
         return Collections.unmodifiableMap(this.roster);
      }
   }

   boolean mustRewind(boolean previous) {
      return !this.atFirst && previous;
   }

   boolean matchesWith(Set<String> page, Set<String> published) {
      if (published.isEmpty()) {
         return false;
      } else {
         HashSet<String> union = new HashSet<>(this.roster.keySet());
         union.addAll(page);
         return union.equals(published);
      }
   }

   ImportPages.Move consider(Map<String, T> page, boolean previous, boolean next, boolean authoritative, int expected) {
      if (this.complete || page.isEmpty() || page.size() > 35 || this.moves > 36) {
         return ImportPages.Move.WAIT;
      } else if (!Collections.disjoint(page.keySet(), this.departed)) {
         return ImportPages.Move.WAIT;
      } else if (!this.atFirst && previous) {
         if (!authoritative) {
            return ImportPages.Move.WAIT;
         } else {
            this.departed = Set.copyOf(page.keySet());
            this.moves++;
            return ImportPages.Move.PREVIOUS_PAGE;
         }
      } else if (this.atFirst && !previous) {
         return ImportPages.Move.WAIT;
      } else if (!Collections.disjoint(page.keySet(), this.roster.keySet())) {
         return ImportPages.Move.WAIT;
      } else if (next && page.size() != 35) {
         return ImportPages.Move.WAIT;
      } else {
         int n = this.roster.size() + page.size();
         if (expected < 0 || n <= expected && (!next || n < expected) && (next || n == expected)) {
            if (expected < 0 && !authoritative) {
               return ImportPages.Move.WAIT;
            } else {
               this.atFirst = true;
               this.roster.putAll(page);
               if (next) {
                  this.departed = Set.copyOf(page.keySet());
                  this.moves++;
                  return ImportPages.Move.NEXT_PAGE;
               } else {
                  this.complete = true;
                  return ImportPages.Move.FINISH;
               }
            }
         } else {
            return ImportPages.Move.WAIT;
         }
      }
   }

   static enum Move {
      WAIT,
      PREVIOUS_PAGE,
      NEXT_PAGE,
      FINISH;
   }
}
