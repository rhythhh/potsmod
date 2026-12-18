package org.pots.potsmod.models.ignore;

import lombok.Generated;

public enum IgnorePlayerMode {
   FAVOURITE(0),
   NONE(3),
   AVOID(4);

   private final int sortOrder;

   @Generated
   public int getSortOrder() {
      return this.sortOrder;
   }

   @Generated
   private IgnorePlayerMode(final int sortOrder) {
      this.sortOrder = sortOrder;
   }
}
