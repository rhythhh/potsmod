package org.pots.potsmod.eventbus;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.ForkJoinPool;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import lombok.Generated;
import org.pots.potsmod.features.Feature;

public final class EventBus implements EventDispatcher {
   @Generated
   private static final Logger log = Logger.getLogger(EventBus.class.getName());
   private final ConcurrentHashMap<Class<?>, ConcurrentLinkedDeque<EventBus.ListenerInfo>> listeners = new ConcurrentHashMap<>();
   private final Consumer<Runnable> mainThreadConsumer;

   public void subscribe(Object listener) {
      Set<Class<?>> hierarchy = new LinkedHashSet<>();

      for (Class<?> current = listener.getClass(); current != null; current = current.getSuperclass()) {
         hierarchy.add(current);
      }

      hierarchy.stream()
         .flatMap(type -> Arrays.stream(type.getDeclaredMethods()))
         .filter(method -> method.getParameterCount() == 1 && method.isAnnotationPresent(Subscribe.class))
         .forEach(method -> this.subscribeMethod(listener, method));
   }

   private void subscribeMethod(Object listener, Method method) {
      if (!method.canAccess(listener)) {
         method.setAccessible(true);
      }

      Parameter parameter = method.getParameters()[0];
      Class<?> eventType = parameter.getType();
      Subscribe subscribe = method.getAnnotation(Subscribe.class);
      EventInfo eventInfo = eventType.getAnnotation(EventInfo.class);
      Preference preference = eventInfo != null ? eventInfo.preference() : subscribe.value();
      this.listeners
         .compute(
            eventType,
            (type, currentListeners) -> {
               ConcurrentLinkedDeque<EventBus.ListenerInfo> next = currentListeners == null ? new ConcurrentLinkedDeque<>() : currentListeners;
               EventBus.ListenerInfo info = new EventBus.ListenerInfo(
                  listener, method, eventType, preference, Cancelable.class.isAssignableFrom(eventType), subscribe.priority()
               );
               if (next.stream().noneMatch(existing -> existing.sameTarget(info))) {
                  next.add(info);
               }

               return next.stream()
                  .sorted((left, right) -> Integer.compare(right.priority(), left.priority()))
                  .collect(Collectors.toCollection(ConcurrentLinkedDeque::new));
            }
         );
   }

   public void unsubscribe(Object listener) {
      this.listeners.values().stream().flatMap(Collection::stream).forEach(listenerInfo -> {
         if (listener.equals(listenerInfo.target())) {
            this.listeners.computeIfPresent(listenerInfo.eventType(), (type, currentListeners) -> {
               currentListeners.remove(listenerInfo);
               return currentListeners;
            });
         }
      });
   }

   @Override
   public void dispatch(Object event, CancelableCallback callback) {
      ConcurrentLinkedDeque<EventBus.ListenerInfo> matchedListeners = this.listeners.get(event.getClass());
      if (matchedListeners == null || matchedListeners.isEmpty()) {
         matchedListeners = this.listeners.get(Object.class);
      }

      if (matchedListeners != null && !matchedListeners.isEmpty()) {
         for (EventBus.ListenerInfo listenerInfo : matchedListeners) {
            switch (listenerInfo.preference()) {
               case MAIN:
                  this.mainThreadConsumer.accept(() -> this.dispatchToListener(event, listenerInfo));
                  break;
               case DISPATCH:
               case CALLER:
                  this.dispatchToListener(event, listenerInfo);
                  break;
               case POOL:
                  if (listenerInfo.cancelable()) {
                     this.dispatchToListener(event, listenerInfo);
                  } else {
                     ForkJoinPool.commonPool().submit(() -> this.dispatchToListener(event, listenerInfo));
                  }
            }

            if (listenerInfo.cancelable() && CancelableState.isCanceled((Cancelable)event)) {
               callback.canceled(event);
               break;
            }
         }

         if (event instanceof Cancelable cancelable) {
            CancelableState.clear(cancelable);
         }
      }
   }

   @Override
   public void dispatch(Object event) {
      this.dispatch(event, ignored -> log.warning("Event " + event.getClass().getName() + " was canceled without a callback"));
   }

   private void dispatchToListener(Object event, EventBus.ListenerInfo listenerInfo) {
      if (listenerInfo.target() instanceof Feature feature && feature.isDisabled()) {
         return;
      }

      try {
         listenerInfo.method().invoke(listenerInfo.target(), event);
      } catch (Throwable var7) {
         Throwable cause = var7 instanceof InvocationTargetException invocationTargetException ? invocationTargetException.getCause() : var7;
         if (listenerInfo.target() instanceof Feature feature) {
            feature.disableAfterCrash(listenerInfo.method().getName(), cause);
            return;
         }

         log.log(Level.SEVERE, "Problem invoking listener", cause);
      }
   }

   @Generated
   public EventBus(Consumer<Runnable> mainThreadConsumer) {
      this.mainThreadConsumer = mainThreadConsumer;
   }

   private static record ListenerInfo(Object target, Method method, Class<?> eventType, Preference preference, boolean cancelable, int priority) {
      private boolean sameTarget(EventBus.ListenerInfo other) {
         return Objects.equals(this.target, other.target) && Objects.equals(this.method, other.method);
      }
   }
}
