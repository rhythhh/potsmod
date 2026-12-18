package org.pots.potsmod.managers;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import lombok.Generated;
import org.pots.potsmod.models.records.TerritoryBase;
import org.pots.potsmod.util.FileUtils;

public final class TerritoryBaseManager {
   private static final String TERRITORY_FILE = "territory.json";
   private static final Gson GSON = new Gson();
   private static final Map<String, TerritoryBase> TERRITORIES = new HashMap<>();

   public static void init() {
      Type type = TypeToken.getParameterized(Map.class, new Type[]{String.class, JsonObject.class}).getType();
      Map<String, JsonObject> root = (Map<String, JsonObject>)GSON.fromJson(FileUtils.readFile("territory.json"), type);
      TERRITORIES.clear();
      if (root != null) {
         for (Entry<String, JsonObject> entry : root.entrySet()) {
            if (!entry.getKey().equals("_meta")) {
               TERRITORIES.put(entry.getKey(), TerritoryBase.fromJson(entry.getValue()));
            }
         }
      }
   }

   public static Map<String, TerritoryBase> getTerritories() {
      return Collections.unmodifiableMap(TERRITORIES);
   }

   public static TerritoryBase getTerritory(String name) {
      return TERRITORIES.get(name);
   }

   @Generated
   private TerritoryBaseManager() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
