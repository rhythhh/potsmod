package org.pots.potsmod.models.events;

import lombok.Generated;
import net.minecraft.network.chat.Component;
import org.pots.potsmod.eventbus.EventInfo;
import org.pots.potsmod.eventbus.Preference;

@EventInfo(
   preference = Preference.CALLER
)
public class ChatModifyEvent {
   private Component message;

   @Generated
   public Component getMessage() {
      return this.message;
   }

   @Generated
   public void setMessage(Component message) {
      this.message = message;
   }

   @Generated
   public ChatModifyEvent(Component message) {
      this.message = message;
   }
}
