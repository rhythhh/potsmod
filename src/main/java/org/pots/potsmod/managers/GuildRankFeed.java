package org.pots.potsmod.managers;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import java.util.regex.Pattern;
import javax.net.ssl.HttpsURLConnection;
import org.pots.potsmod.util.AtomicFiles;

final class GuildRankFeed {
   static final long MAX_AGE_MS = TimeUnit.MINUTES.toMillis(30L);
   static final String PALETTE_MEDIA_TYPE = "application/vnd.potatosigmas.rank-palette+json";
   private static final int LIMIT = 262144;
   private static final int MAX_ROWS = 500;
   private static final Pattern NAME = Pattern.compile("[a-zA-Z0-9_]{1,16}");
   private static final Pattern COLOR = Pattern.compile("#[a-fA-F0-9]{6}");
   private static final Pattern UNSAFE = Pattern.compile("[§\\p{Cc}\\p{Zl}\\p{Zp}\\u202a-\\u202e\\u2066-\\u2069]");
   private final LongSupplier now;
   private volatile GuildRankFeed.Snapshot current;

   GuildRankFeed(LongSupplier now) {
      this.now = now;
   }

   GuildRankFeed.Role lookup(String username) {
      GuildRankFeed.Snapshot snapshot = this.current;
      if (snapshot != null && this.fresh(snapshot.confirmedAt()) && username != null && !username.isBlank()) {
         int slash = username.indexOf(47);
         String account = (slash < 0 ? username : username.substring(0, slash)).strip();
         int lastSpace = account.lastIndexOf(32);
         if (lastSpace >= 0) {
            account = account.substring(lastSpace + 1);
         }

         return snapshot.roles().get(account.toLowerCase(Locale.ROOT));
      } else {
         return null;
      }
   }

   private boolean fresh(long confirmed) {
      long time = this.now.getAsLong();
      return confirmed >= 0L && confirmed <= time && time - confirmed < MAX_AGE_MS;
   }

   static int delaySeconds(int failures) {
      return failures <= 0 ? 60 : Math.min(60, 2 << Math.min(failures - 1, 5));
   }

   static byte[] fetch(URI endpoint) throws IOException {
      if ("https".equals(endpoint.getScheme())
         && endpoint.getHost() != null
         && endpoint.getUserInfo() == null
         && endpoint.getFragment() == null
         && endpoint.getQuery() == null) {
         HttpsURLConnection request = (HttpsURLConnection)endpoint.toURL().openConnection();
         request.setInstanceFollowRedirects(false);
         request.setConnectTimeout(5000);
         request.setReadTimeout(8000);
         request.setRequestProperty("Accept", PALETTE_MEDIA_TYPE + ", application/json");

         byte[] var5;
         try {
            int status = request.getResponseCode();
            if (status != 200) {
               throw new IOException("Rank feed HTTP " + status);
            }

            String type = request.getContentType();
            if (type == null || !isJsonResponse(type) || request.getContentLengthLong() > 262144L) {
               throw invalid();
            }

            try (InputStream input = request.getInputStream()) {
               var5 = bounded(input);
            }
         } finally {
            request.disconnect();
         }

         return var5;
      } else {
         throw new IOException("Expected a public HTTPS rank endpoint");
      }
   }

   private static boolean isJsonResponse(String contentType) {
      String mediaType = contentType.split(";", 2)[0].strip();
      return "application/json".equalsIgnoreCase(mediaType) || PALETTE_MEDIA_TYPE.equalsIgnoreCase(mediaType);
   }

   private static byte[] bounded(InputStream stream) throws IOException {
      byte[] bytes = stream.readNBytes(262145);
      if (bytes.length > 262144) {
         throw invalid();
      } else {
         return bytes;
      }
   }

   int update(byte[] payload) throws IOException {
      Map<String, GuildRankFeed.Role> roles = parseRows(object(payload));
      this.current = new GuildRankFeed.Snapshot(this.now.getAsLong(), roles);
      return roles.size();
   }

   private static JsonObject object(byte[] bytes) throws IOException {
      if (bytes.length > 262144) {
         throw invalid();
      } else {
         try {
            return JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
         } catch (RuntimeException var2) {
            throw invalid();
         }
      }
   }

   private static Map<String, GuildRankFeed.Role> parseRows(JsonObject object) throws IOException {
      JsonElement list = object.get("roster");
      if (list != null && list.isJsonArray() && list.getAsJsonArray().size() <= 500) {
         Map<String, GuildRankFeed.Role> out = new HashMap<>();
         HashSet<String> conflicts = new HashSet<>();

         for (JsonElement element : list.getAsJsonArray()) {
            if (element.isJsonObject()) {
               JsonObject row = element.getAsJsonObject();
               String name = string(row, "name");
               String title = string(row, "title");
               String ink = string(row, "rankColor");
               if (name != null
                  && NAME.matcher(name).matches()
                  && title != null
                  && !title.isBlank()
                  && title.length() <= 64
                  && !UNSAFE.matcher(title).find()
                  && ink != null
                  && COLOR.matcher(ink).matches()) {
                  String key = name.toLowerCase(Locale.ROOT);
                  int c1 = Integer.parseInt(ink.substring(1), 16);
                  Integer c2 = secondaryColor(row);
                  GuildRankFeed.Role role = new GuildRankFeed.Role(name, title.strip(), c1, c2);
                  if (out.putIfAbsent(key, role) != null) {
                     conflicts.add(key);
                  }
               }
            }
         }

         conflicts.forEach(out::remove);
         if (out.isEmpty()) {
            throw invalid();
         } else {
            return Map.copyOf(out);
         }
      } else {
         throw invalid();
      }
   }

   private static Integer secondaryColor(JsonObject row) {
      // Prefer the canonical field. An explicit null or invalid value is a solid role,
      // not permission to fabricate a secondary color or override it with an alias.
      for (String key : new String[]{"rankColor2", "color2", "secondaryColor"}) {
         if (row.has(key)) {
            String ink = string(row, key);
            return ink != null && COLOR.matcher(ink).matches() ? Integer.parseInt(ink.substring(1), 16) : null;
         }
      }
      return null;
   }

   private static String string(JsonObject row, String key) {
      JsonElement v = row.get(key);
      return v != null && v.isJsonPrimitive() && v.getAsJsonPrimitive().isString() ? v.getAsString() : null;
   }

   void persist(Path file) throws IOException {
      GuildRankFeed.Snapshot snapshot = this.current;
      if (snapshot != null) {
         JsonObject saved = new JsonObject();
         saved.addProperty("confirmedAt", snapshot.confirmedAt());
         JsonArray rows = new JsonArray();

         for (GuildRankFeed.Role role : snapshot.roles().values()) {
            JsonObject row = new JsonObject();
            row.addProperty("name", role.name());
            row.addProperty("title", role.title());
            row.addProperty("rankColor", String.format(Locale.ROOT, "#%06x", role.color()));
            if (role.color2() != null) {
               row.addProperty("rankColor2", String.format(Locale.ROOT, "#%06x", role.color2()));
            }
            rows.add(row);
         }

         saved.add("roster", rows);
         AtomicFiles.write(file, w -> w.write(saved.toString()));
      }
   }

   void restore(Path file) throws IOException {
      try (InputStream in = Files.newInputStream(file)) {
         JsonObject saved = object(bounded(in));
         JsonElement at = saved.get("confirmedAt");
         if (at == null || !at.isJsonPrimitive() || !at.getAsJsonPrimitive().isNumber()) {
            throw invalid();
         }

         long confirmed;
         try {
            confirmed = at.getAsBigDecimal().longValueExact();
         } catch (RuntimeException var9) {
            throw invalid();
         }

         if (this.fresh(confirmed)) {
            this.current = new GuildRankFeed.Snapshot(confirmed, parseRows(saved));
         }
      }
   }

   private static IOException invalid() {
      return new IOException("Invalid rank roster");
   }

   static record Role(String name, String title, int color, Integer color2) {
   }

   private static record Snapshot(long confirmedAt, Map<String, GuildRankFeed.Role> roles) {
   }
}
