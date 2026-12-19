package org.pots.potsmod.gui.screen;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.loader.api.FabricLoader;
import org.pots.potsmod.PotsmodClient;
import org.pots.potsmod.gui.screen.CharacterAtlasLayout.Point;
import org.pots.potsmod.gui.screen.ClassAtlasMenu.Entry;
import org.pots.potsmod.gui.screen.ClassAtlasMenu.Kind;
import org.pots.potsmod.util.AtomicFiles;

/** Local display state only. The slot on Entry still owns all server interactions. */
final class CharacterAtlasPositions {
   private static final Gson JSON = new Gson();
   private static final Type TYPE = new TypeToken<Map<String, Saved>>() {}.getType();
   private static final int MAX_BYTES = 1024 * 1024;
   private static final int MAX_RECORDS = 4096;
   private static Map<String, Saved> saved;
   private static boolean damaged;

   private CharacterAtlasPositions() {}

   static Key key(UUID account, Entry entry) {
      if (account == null) return null;
      String profile = account + "/";
      if (entry.kind() != Kind.SAVED) {
         return new Key(profile + entry.kind().name().toLowerCase(Locale.ROOT) + "/" + entry.slot(), "", false);
      }
      UUID stable = CharacterAtlasNotes.nativeCharacterId(entry);
      if (stable != null) return new Key(profile + "id/" + stable, "", false);
      String signature = entry.type().name() + "\n" + entry.classLabel().strip().toLowerCase(Locale.ROOT) + "\n"
            + entry.name().strip().toLowerCase(Locale.ROOT);
      return new Key(profile + "slot/" + entry.slot(), signature, true);
   }

   static Point get(UUID account, Entry entry) {
      Key key = key(account, entry);
      if (key == null) return null;
      return find(key, entry.level(), data());
   }

   static Point find(Key key, int level, Map<String, Saved> table) {
      Saved position = table.get(key.id());
      if (position == null || !key.signature().equals(position.signature())) return null;
      if (key.fallback() && level > 0 && position.level() > level) return null;
      return new Point(position.x(), position.y());
   }

   static boolean save(UUID account, List<Entry> current, Map<Key, Point> changes, boolean reset) {
      if (account == null) return false;
      Map<String, Saved> copy = new HashMap<>(data());
      if (reset) copy.keySet().removeIf(id -> id.startsWith(account + "/"));
      for (Entry entry : current) {
         Key key = key(account, entry);
         Point point = changes.get(key);
         if (point != null) copy.put(key.id(), new Saved(key.signature(), entry.level(), point.x(), point.y()));
      }
      if (copy.size() > MAX_RECORDS) return false;
      if (copy.equals(saved)) return true;
      Path file = file();
      try {
         if (damaged) {
            AtomicFiles.preserveDamaged(file);
            damaged = false;
         }
         AtomicFiles.write(file, writer -> JSON.toJson(copy, TYPE, writer));
         saved = copy;
         return true;
      } catch (IOException | RuntimeException error) {
         PotsmodClient.LOGGER.warn("Could not save local character positions", error);
         return false;
      }
   }

   static void clearKnownEmpty(UUID account, List<Entry> entries) {
      if (account == null) return;
      var current = data();
      var expired = new java.util.ArrayList<String>();
      for (Entry entry : entries) {
         if (entry.kind() != Kind.EMPTY) continue;
         String id = account + "/slot/" + entry.slot();
         if (current.containsKey(id)) expired.add(id);
      }
      if (expired.isEmpty()) return;
      var copy = new HashMap<>(current);
      expired.forEach(copy::remove);
      try {
         AtomicFiles.write(file(), writer -> JSON.toJson(copy, TYPE, writer));
         saved = copy;
      } catch (IOException | RuntimeException error) {
         PotsmodClient.LOGGER.warn("Could not clear obsolete character positions", error);
      }
   }

   private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("potsmod-character-positions.json"); }

   private static Map<String, Saved> data() {
      if (saved != null) return saved;
      saved = new HashMap<>();
      Path file = file();
      if (!Files.isRegularFile(file)) return saved;
      try {
         if (Files.size(file) > MAX_BYTES) throw new IOException("Character positions file is too large");
         try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            Map<String, Saved> parsed = JSON.fromJson(reader, TYPE);
            if (parsed != null) {
               if (parsed.size() > MAX_RECORDS) throw new IOException("Too many character positions");
               parsed.entrySet().removeIf(e -> e.getKey() == null || e.getValue() == null);
               saved.putAll(parsed);
            }
         }
      } catch (IOException | RuntimeException error) {
         damaged = true;
         PotsmodClient.LOGGER.warn("Could not read local character positions", error);
      }
      return saved;
   }

   record Key(String id, String signature, boolean fallback) {}
   record Saved(String signature, int level, int x, int y) {}
}
