package org.pots.potsmod.gui.screen;

import com.wynntils.core.WynntilsMod;
import com.wynntils.models.character.event.CharacterIdSetEvent;
import com.wynntils.models.worlds.event.WorldStateEvent;
import com.wynntils.models.worlds.type.WorldState;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;

/** Identifies the character the server actually entered, not the card under the cursor. */
public final class CharacterAtlasActive {
   private static final List<String> SHORT_KEYS = List.of("character_id", "characterId");
   private static ClientPacketListener connection;
   private static UUID owner;
   private static String compass = "";
   private static Pending pending;
   private static CharacterRef played;
   private static int clock;
   private static int bookEpoch;
   private static int compassEpoch = -1;

   private CharacterAtlasActive() {
   }

   public static void register() {
      WynntilsMod.registerEventListener(new Hooks());
   }

   public static final class Hooks {
      @SubscribeEvent(priority = EventPriority.HIGHEST)
      public void onCompassId(CharacterIdSetEvent event) {
         Minecraft mc = Minecraft.getInstance();
         if (!scope(mc) || event.getCharacterId() == null) return;
         String id = event.getCharacterId().strip().toLowerCase(Locale.ROOT);
         if (id.matches("[a-z0-9]{8}")) {
            compass = id;
            compassEpoch = bookEpoch;
         }
      }

      @SubscribeEvent(priority = EventPriority.HIGHEST)
      public void onWorldState(WorldStateEvent event) {
         Minecraft mc = Minecraft.getInstance();
         if (!scope(mc)) return;
         if (event.getNewState() == WorldState.CHARACTER_SELECTION && event.getOldState() == WorldState.WORLD) {
            // Wynntils clears the live model as the book opens. Keep the last actually played ID.
            pending = null;
            bookEpoch++;
         } else if (event.getNewState() == WorldState.WORLD) {
            if (event.getOldState() == WorldState.CHARACTER_SELECTION || pending != null) {
               played = pending != null && pending.until() >= clock ? pending.entry() : null;
               // The compass scan can run either before or after this observer on world entry.
               if (compassEpoch != bookEpoch
                     && (played == null || played.nativeId().isEmpty() || !played.nativeId().startsWith(compass))) compass = "";
            }
            pending = null;
         } else if (event.getNewState() == WorldState.HUB || event.getNewState() == WorldState.NOT_CONNECTED) {
            clearSelection();
         }
      }
   }

   public static void tick(Minecraft mc) {
      clock++;
      if (scope(mc) && pending != null && clock > pending.until()) pending = null;
   }

   static void requestPlay(Minecraft mc, ClassAtlasMenu.Entry entry) {
      if (scope(mc) && entry.kind() == ClassAtlasMenu.Kind.SAVED) {
         pending = new Pending(CharacterRef.of(entry), clock + 120);
      }
   }

   static void cancelRequest(Minecraft mc) {
      if (scope(mc)) pending = null;
   }

   static int activeSlot(List<ClassAtlasMenu.Entry> entries) {
      int identified = -1;
      if (!compass.isEmpty()) {
         for (ClassAtlasMenu.Entry entry : entries) {
            if (entry.kind() != ClassAtlasMenu.Kind.SAVED) continue;
            String id = nativeId(entry);
            if (!id.startsWith(compass)) continue;
            if (identified != -1) return -1; // An ambiguous prefix must not mark either plot.
            identified = entry.slot();
         }
      }
      if (identified != -1) return identified;
      if (played == null || (!compass.isEmpty() && !played.nativeId().isEmpty() && !played.nativeId().startsWith(compass))) return -1;
      int candidate = -1;
      for (ClassAtlasMenu.Entry entry : entries) {
         if (!played.matches(entry)) continue;
         if (candidate != -1) return -1;
         candidate = entry.slot();
      }
      return candidate;
   }

   private static boolean scope(Minecraft mc) {
      ClientPacketListener listener = mc.getConnection();
      UUID account = mc.getUser() == null ? null : mc.getUser().getProfileId();
      if (listener != connection || !Objects.equals(account, owner)) clearSelection();
      connection = listener;
      owner = account;
      return listener != null && account != null && listener.getConnection().isConnected();
   }

   private static void clearSelection() {
      compass = "";
      pending = null;
      played = null;
   }

   private static String nativeId(ClassAtlasMenu.Entry entry) {
      UUID uuid = CharacterAtlasNotes.nativeCharacterId(entry);
      if (uuid != null) return uuid.toString();
      CustomData data = entry.snapshot().get(DataComponents.CUSTOM_DATA);
      if (data == null) return "";
      CompoundTag root = data.copyTag();
      for (String key : SHORT_KEYS) {
         String id = root.getStringOr(key, "").strip().toLowerCase(Locale.ROOT);
         if (id.matches("[a-z0-9]{8}")) return id;
      }
      String scoped = root.getCompound("character").map(tag -> tag.getStringOr("id", "")).orElse("").strip().toLowerCase(Locale.ROOT);
      return scoped.matches("[a-z0-9]{8}") ? scoped : "";
   }

   private record Pending(CharacterRef entry, int until) {}

   private record CharacterRef(String nativeId, int slot, String actualName, String type, int level) {
      static CharacterRef of(ClassAtlasMenu.Entry entry) {
         return new CharacterRef(CharacterAtlasActive.nativeId(entry), entry.slot(), entry.name(), entry.type().name(), entry.level());
      }

      boolean matches(ClassAtlasMenu.Entry entry) {
         if (entry.kind() != ClassAtlasMenu.Kind.SAVED) return false;
         if (!nativeId.isEmpty()) return nativeId.equals(CharacterAtlasActive.nativeId(entry));
         return entry.slot() == slot && entry.name().equals(actualName) && entry.type().name().equals(type)
               && (level <= 0 || entry.level() <= 0 || entry.level() >= level);
      }
   }
}
