package org.pots.potsmod.managers;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;
import java.text.Normalizer;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import lombok.Generated;
import org.pots.potsmod.models.records.TerritoryBase;
import org.pots.potsmod.util.FileUtils;

public final class TerritoryBaseManager {
   private static final String TERRITORY_FILE = "assets/potsmod/territory-base.json";
   private static final Gson GSON = new Gson();
   private static final Map<String, TerritoryBase> TERRITORIES = new HashMap<>();
   private static final Map<String, String> CANONICAL_NAMES = new HashMap<>();
   private static final Set<String> AMBIGUOUS = new HashSet<>();

   public static void init() {
      Type type = TypeToken.getParameterized(Map.class, new Type[]{String.class, JsonObject.class}).getType();
      Map<String, JsonObject> root = (Map<String, JsonObject>)GSON.fromJson(FileUtils.readFile(TERRITORY_FILE), type);
      TERRITORIES.clear();
      CANONICAL_NAMES.clear();
      AMBIGUOUS.clear();
      if (root != null) {
         for (Entry<String, JsonObject> entry : root.entrySet()) {
            if (!entry.getKey().equals("_meta")) {
               TERRITORIES.put(entry.getKey(), TerritoryBase.fromJson(entry.getValue()));
               String key = normalizeName(entry.getKey());
               String prior = CANONICAL_NAMES.putIfAbsent(key, entry.getKey());
               if (prior != null && !prior.equals(entry.getKey())) AMBIGUOUS.add(key);
            }
         }
      }
   }

   public static Map<String, TerritoryBase> getTerritories() {
      return Collections.unmodifiableMap(TERRITORIES);
   }

   public static TerritoryBase getTerritory(String name) {
      String canonical = canonicalName(name);
      return canonical == null ? null : TERRITORIES.get(canonical);
   }

   /** Accept only an exact or uniquely normalized catalog identity. */
   public static String canonicalName(String name) {
      if (name == null) return null;
      if (TERRITORIES.containsKey(name)) return name;
      String key = normalizeName(name);
      if(AMBIGUOUS.contains(key))return null;
      String found=CANONICAL_NAMES.get(key); if(found!=null)return found;
      // Only strip decoration from the ends, never substring-match an actual word.
      String bare=key.replaceAll("^[\\p{S}\\p{P}\\p{Z}]+|[\\p{S}\\p{P}\\p{Z}]+$", "").strip();
      if(AMBIGUOUS.contains(bare))return null;
      found=CANONICAL_NAMES.get(bare);if(found!=null)return found;
      // Wynncraft's custom font can render literal U+00C0 as an icon. Strip
      // only that observed prefix, never arbitrary leading letters or words.
      if(bare.startsWith("à")){
         String unmarked=bare.substring(1).strip();
         return AMBIGUOUS.contains(unmarked)?null:CANONICAL_NAMES.get(unmarked);
      }
      return null;
   }

   private static String normalizeName(String name) {
      return Normalizer.normalize(name.replaceAll("(?i)§[0-9A-FK-ORX]", ""), Normalizer.Form.NFKC)
         .replace('\u2019', '\'').replace('\u2018', '\'')
         .replaceAll("[\\p{Cf}\\p{Co}]", "")
         .replaceFirst("^\\s*\\[!\\]\\s*", "")
         .replaceFirst("(?i)\\s*\\(HQ\\)\\s*$", "")
         .replaceAll("[\\p{Z}\\s]+", " ").strip().toLowerCase(Locale.ROOT);
   }

   @Generated
   private TerritoryBaseManager() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
