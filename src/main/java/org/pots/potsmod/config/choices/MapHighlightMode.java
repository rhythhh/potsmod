package org.pots.potsmod.config.choices;

/** Relational highlights are separate from the selected tile outline. */
public enum MapHighlightMode {
   TERRITORY_ONLY, CONNECTIONS, EXTERNALS, BOTH;

   public MapHighlightMode next() {
      return values()[(ordinal() + 1) % values().length];
   }

   public boolean connections() { return this == CONNECTIONS || this == BOTH; }
   public boolean externals() { return this == EXTERNALS || this == BOTH; }
}
