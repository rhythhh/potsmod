package org.pots.potsmod.gui.screen;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.io.Reader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
import org.pots.potsmod.PotsmodClient;
import org.pots.potsmod.util.AtomicFiles;

/** Local notes; never sent to Wynncraft or confused with the server's nickname. */
final class CharacterAtlasNotes {
   static final int MAX_NAME = 36;
   static final int MAX_DESCRIPTION = 260;
   static final Details BLANK = new Details("", "", null);
   private static final Gson JSON = new Gson();
   private static final Type TYPE = new TypeToken<Map<String, Saved>>() {}.getType();
   private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("potsmod-character-notes.json");
   private static final List<String> ID_KEYS = List.of(
         "character_uuid", "characterUuid", "character_id", "characterId", "class_uuid", "classUuid");
   private static Map<String, Saved> saved;
   private static boolean damaged;

   private CharacterAtlasNotes() {
   }

   static Details read(UUID owner, ClassAtlasMenu.Entry entry) {
      if (owner == null || entry.kind() != ClassAtlasMenu.Kind.SAVED) return BLANK;
      Key key = key(owner, entry);
      Saved note = getNotes().get(key.storage());
      if (note == null || !key.signature().equals(note.signature())) return BLANK;
      // A low-level replacement with the same name/class/slot shouldn't inherit an old note.
      if (key.fallback() && entry.level() > 0 && note.level() > entry.level()) return BLANK;
      return new Details(clean(note.name(), MAX_NAME, false), clean(note.description(), MAX_DESCRIPTION, true), parseColor(note.accent()));
   }

   static boolean put(UUID owner, ClassAtlasMenu.Entry entry, String name, String description, String accentHex) {
      if (owner == null || entry.kind() != ClassAtlasMenu.Kind.SAVED) return false;
      Integer rgb = parseColor(accentHex);
      if (rgb == null && accentHex != null && !accentHex.isBlank()) return false;
      Key key = key(owner, entry);
      Map<String, Saved> copy = new HashMap<>(getNotes());
      String label = clean(name, MAX_NAME, false);
      String detail = clean(description, MAX_DESCRIPTION, true);
      if (label.isBlank() && detail.isBlank() && rgb == null) copy.remove(key.storage());
      else copy.put(key.storage(), new Saved(key.signature(), entry.level(), label, detail, rgb == null ? null : colorHex(rgb)));
      return copy.equals(saved) || store(copy);
   }

   /** Optional local accent. Accepted UI values are RRGGBB and #RRGGBB. */
   static Integer parseColor(String text) {
      if (text == null) return null;
      String value = text.strip();
      if (value.startsWith("#")) value = value.substring(1);
      return value.matches("[0-9A-Fa-f]{6}") ? Integer.parseInt(value, 16) : null;
   }

   static String colorHex(Integer rgb) {
      return rgb == null ? "" : String.format(Locale.ROOT, "#%06X", rgb);
   }

   static void clearKnownEmpty(UUID owner, List<ClassAtlasMenu.Entry> entries) {
      if (owner == null) return;
      var expired = new ArrayList<String>();
      for (ClassAtlasMenu.Entry entry : entries) {
         if (entry.kind() != ClassAtlasMenu.Kind.EMPTY) continue;
         String slot = slotKey(owner, entry.slot());
         if (getNotes().containsKey(slot)) expired.add(slot);
      }
      if (!expired.isEmpty()) {
         Map<String, Saved> copy = new HashMap<>(getNotes());
         expired.forEach(copy::remove);
         store(copy);
      }
   }

   private static Key key(UUID owner, ClassAtlasMenu.Entry entry) {
      UUID nativeId = nativeCharacterId(entry);
      if (nativeId != null) return new Key(owner + "/id/" + nativeId, "", false);
      // Without a server UUID, use the account, real slot and stable server labels. Do
      // not include changing XP, playtime, location or the local display nickname.
      String signature = entry.type().name() + "\n" + entry.classLabel().toLowerCase(Locale.ROOT) + "\n"
            + entry.name().strip().toLowerCase(Locale.ROOT);
      return new Key(slotKey(owner, entry.slot()), signature, true);
   }

   static UUID nativeCharacterId(ClassAtlasMenu.Entry entry) {
      CustomData data = entry.snapshot().get(DataComponents.CUSTOM_DATA);
      if (data == null) return null;
      CompoundTag tag = data.copyTag();
      UUID found = uuidFor(tag, ID_KEYS);
      if (found != null) return found;
      // Only accept explicitly character-scoped UUIDs, never the player's or item UUID.
      return tag.getCompound("character").map(c -> uuidFor(c, List.of("uuid", "id"))).orElse(null);
   }

   private static UUID uuidFor(CompoundTag tag, List<String> names) {
      for (String name : names) {
         String text = tag.getStringOr(name, "");
         if (text.length() == 36) {
            try {
               UUID parsed = UUID.fromString(text);
               if (parsed.toString().equalsIgnoreCase(text)) return parsed;
            } catch (IllegalArgumentException ignored) {
               // A profile label, not a UUID.
            }
         }
         int[] bare = tag.getIntArray(name).orElse(null);
         if (bare != null && bare.length == 4) {
            return new UUID(((long) bare[0] << 32) | Integer.toUnsignedLong(bare[1]),
                  ((long) bare[2] << 32) | Integer.toUnsignedLong(bare[3]));
         }
      }
      return null;
   }

   private static String slotKey(UUID owner, int slot) {
      return owner + "/slot/" + slot;
   }

   private static String clean(String value, int limit, boolean multiline) {
      if (value == null) return "";
      StringBuilder clean = new StringBuilder();
      value.codePoints().filter(cp -> cp != '§' && (!Character.isISOControl(cp) || (multiline && cp == '\n')))
            .limit(limit).forEach(clean::appendCodePoint);
      return clean.toString().strip();
   }

   private static Map<String, Saved> getNotes() {
      if (saved != null) return saved;
      saved = new HashMap<>();
      if (!Files.isRegularFile(FILE)) return saved;
      try (Reader reader = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
         if (Files.size(FILE) > 1024 * 1024) throw new IOException("Character notes file is too large");
         Map<String, Saved> parsed = JSON.fromJson(reader, TYPE);
         if (parsed != null) saved.putAll(parsed);
      } catch (IOException | RuntimeException error) {
         damaged = true;
         PotsmodClient.LOGGER.warn("Could not read local character notes", error);
      }
      return saved;
   }

   private static boolean store(Map<String, Saved> updated) {
      try {
         if (damaged) {
            AtomicFiles.preserveDamaged(FILE);
            damaged = false;
         }
         AtomicFiles.write(FILE, writer -> JSON.toJson(updated, TYPE, writer));
         saved = updated;
         return true;
      } catch (IOException | RuntimeException error) {
         PotsmodClient.LOGGER.warn("Could not save local character notes", error);
         return false;
      }
   }

   record Details(String name, String description, Integer colorRgb) {}
   private record Key(String storage, String signature, boolean fallback) {}
   private record Saved(String signature, int level, String name, String description, String accent) {}
}
