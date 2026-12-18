package org.pots.potsmod.util;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import lombok.Generated;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

public final class FeatureHelpManager {
   private static final Map<String, String> EXPLANATIONS = new HashMap<>();
   private static boolean loaded = false;

   public static synchronized void ensureLoaded() {
      if (!loaded) {
         loaded = true;

         try {
            Identifier id = Identifier.fromNamespaceAndPath("potsmod", "feature_explanations.json");
            Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(id);
            if (resource.isPresent()) {
               try (InputStreamReader reader = new InputStreamReader(resource.get().open(), StandardCharsets.UTF_8)) {
                  JsonObject obj = JsonParser.parseReader(reader).getAsJsonObject();

                  for (String key : obj.keySet()) {
                     EXPLANATIONS.put(key, obj.get(key).getAsString());
                  }
               }
            }
         } catch (Throwable var8) {
         }
      }
   }

   public static String getExplanation(String featureId, String title, String fallbackDesc) {
      ensureLoaded();
      if (featureId != null && EXPLANATIONS.containsKey(featureId)) {
         return EXPLANATIONS.get(featureId);
      } else if (fallbackDesc != null && !fallbackDesc.isBlank()) {
         return fallbackDesc;
      } else {
         return title != null ? "Configuration settings for " + title + "." : "Feature explanation.";
      }
   }

   @Generated
   private FeatureHelpManager() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
