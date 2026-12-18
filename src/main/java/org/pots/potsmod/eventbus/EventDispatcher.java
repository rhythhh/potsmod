package org.pots.potsmod.eventbus;

public interface EventDispatcher {
   void dispatch(Object var1);

   void dispatch(Object var1, CancelableCallback var2);
}
