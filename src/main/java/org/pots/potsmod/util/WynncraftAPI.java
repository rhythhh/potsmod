package org.pots.potsmod.util;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import lombok.Generated;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.models.api.GuildResponse;
import org.pots.potsmod.models.api.TerritoryResponse;

public final class WynncraftAPI {
   private static final Gson gson = new Gson();

   public static CompletableFuture<Map<String, TerritoryResponse>> territoryResponseAsync() {
      Type type = TypeToken.getParameterized(Map.class, new Type[]{String.class, TerritoryResponse.class}).getType();
      return WebUtils.queryAPIAsync(PotsmodConfig.getData().getApiBase() + "guild/list/territory").thenApply(json -> {
         Map<String, TerritoryResponse> response = (Map<String, TerritoryResponse>)gson.fromJson(json, type);
         return response == null ? Map.of() : response;
      });
   }

   public static CompletableFuture<GuildResponse> guildResponseAsync(String guildName) {
      return WebUtils.queryAPIAsync(guildUrl(guildName)).thenApply(json -> (GuildResponse)gson.fromJson(json, GuildResponse.class));
   }

   private static String guildUrl(String guildName) {
      String safeGuildName = guildName == null ? "" : guildName;
      String encodedGuildName = URLEncoder.encode(safeGuildName, StandardCharsets.UTF_8).replace("+", "%20");
      return PotsmodConfig.getData().getApiBase() + "guild/%s?identifier=username".formatted(encodedGuildName);
   }

   @Generated
   private WynncraftAPI() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
