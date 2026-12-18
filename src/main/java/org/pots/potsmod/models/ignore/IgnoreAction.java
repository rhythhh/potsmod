package org.pots.potsmod.models.ignore;

import lombok.Generated;

public enum IgnoreAction {
   IGNORE(true, "add"),
   UNIGNORE(false, "remove");

   private final boolean ignoredState;
   private final String commandAction;

   public IgnoreAction opposite() {
      return this == IGNORE ? UNIGNORE : IGNORE;
   }

   @Generated
   public boolean isIgnoredState() {
      return this.ignoredState;
   }

   @Generated
   public String getCommandAction() {
      return this.commandAction;
   }

   @Generated
   private IgnoreAction(final boolean ignoredState, final String commandAction) {
      this.ignoredState = ignoredState;
      this.commandAction = commandAction;
   }
}
