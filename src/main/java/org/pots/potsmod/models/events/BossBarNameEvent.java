package org.pots.potsmod.models.events;

import lombok.Generated;
import net.minecraft.network.chat.Component;
import org.pots.potsmod.eventbus.EventInfo;
import org.pots.potsmod.eventbus.Preference;

@EventInfo(
   preference = Preference.CALLER
)
public class BossBarNameEvent {
   private Component title;

   @Generated
   public Component getTitle() {
      return this.title;
   }

   @Generated
   public void setTitle(Component title) {
      this.title = title;
   }

   @Generated
   public BossBarNameEvent(Component title) {
      this.title = title;
   }
}
