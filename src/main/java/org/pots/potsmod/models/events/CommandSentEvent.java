package org.pots.potsmod.models.events;

import lombok.Generated;
import org.pots.potsmod.eventbus.Cancelable;

public class CommandSentEvent implements Cancelable {
   private String command;

   public String command() {
      return this.command;
   }

   @Generated
   public String getCommand() {
      return this.command;
   }

   @Generated
   public void setCommand(String command) {
      this.command = command;
   }

   @Generated
   public CommandSentEvent(String command) {
      this.command = command;
   }
}
