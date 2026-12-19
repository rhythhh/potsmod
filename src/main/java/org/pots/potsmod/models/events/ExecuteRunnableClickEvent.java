package org.pots.potsmod.models.events;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.ClickEvent.Custom;
import net.minecraft.resources.Identifier;

public final class ExecuteRunnableClickEvent {
   public static final Identifier ID = Identifier.fromNamespaceAndPath("potsmod", "runnable");
   // Chat keeps only a bounded scrollback. Keep the recent actions usable without
   // giving every old message's callback (and its captured data) a JVM-long lifetime.
   private static final int MAX_ACTIONS = 512;
   private static final Map<String, Runnable> ACTIONS = Collections.synchronizedMap(new LinkedHashMap<>() {
      @Override
      protected boolean removeEldestEntry(Map.Entry<String, Runnable> eldest) {
         return size() > MAX_ACTIONS;
      }
   });

   private ExecuteRunnableClickEvent() {
   }

   public static ClickEvent of(Runnable runnable) {
      String key = UUID.randomUUID().toString();
      ACTIONS.put(key, Objects.requireNonNull(runnable));
      return new Custom(ID, Optional.of(StringTag.valueOf(key)));
   }

   public static Runnable get(String key) {
      return ACTIONS.get(key);
   }
}
