package org.pots.potsmod.eventbus;

import lombok.Generated;
import net.minecraft.client.Minecraft;

public final class REventBus {
   static final EventBus EVENT_BUS = new EventBus(task -> Minecraft.getInstance().execute(task));

   public static void subscribe(Object listener) {
      EVENT_BUS.subscribe(listener);
   }

   public static void unsubscribe(Object listener) {
      EVENT_BUS.unsubscribe(listener);
   }

   public static void dispatch(Object event) {
      EVENT_BUS.dispatch(event);
   }

   public static void dispatch(Object event, CancelableCallback callback) {
      EVENT_BUS.dispatch(event, callback);
   }

   @Generated
   private REventBus() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
