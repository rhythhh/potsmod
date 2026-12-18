package org.pots.potsmod.features.economysandbox;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.wynntils.models.territories.type.GuildResource;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.Reader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Map.Entry;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.HoverEvent.ShowText;
import org.pots.potsmod.PotsmodClient;
import org.pots.potsmod.managers.TerritoryBaseManager;
import org.pots.potsmod.models.events.ExecuteRunnableClickEvent;
import org.pots.potsmod.util.AtomicFiles;

public final class EconomySandboxStorage {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final int CURRENT_VERSION = 1;
   private static final byte MAGIC_BINARY = -20;
   private static final byte BINARY_VERSION = 2;
   private static final int MAX_SHARE_BYTES = 2097152;
   private static final Pattern SHARE_PATTERN = Pattern.compile("rmod:[A-Za-z0-9_-]+");

   private EconomySandboxStorage() {
   }

   public static Path getConfigDir() {
      Minecraft mc = Minecraft.getInstance();
      return mc.gameDirectory.toPath().resolve("config");
   }

   public static Path getSandboxFile() {
      return getConfigDir().resolve("economy_sandbox.json");
   }

   public static Path getLoadoutsDir() {
      return getConfigDir().resolve("loadouts");
   }

   public static void saveCurrentState(EconomySandboxState state) {
      try {
         writeCurrentState(state);
      } catch (Exception var2) {
         PotsmodClient.LOGGER.error("Failed to save economy sandbox state", var2);
      }
   }

   static void writeCurrentState(EconomySandboxState state) throws IOException {
      JsonObject json = serializeState(state, "autosave");
      AtomicFiles.write(getSandboxFile(), writer -> GSON.toJson(json, writer));
   }

   public static EconomySandboxState loadCurrentState() {
      Path file = getSandboxFile();
      if (!Files.exists(file)) {
         return new EconomySandboxState();
      } else {
         try {
            EconomySandboxState var3;
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
               JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
               var3 = deserializeState(json, true);
            }

            return var3;
         } catch (Exception var6) {
            PotsmodClient.LOGGER.error("Failed to load economy sandbox state, starting empty", var6);
            return new EconomySandboxState();
         }
      }
   }

   public static List<String> listLoadouts() {
      Path dir = getLoadoutsDir();
      if (!Files.exists(dir)) {
         return Collections.emptyList();
      } else {
         try {
            List var2;
            try (Stream<Path> stream = Files.list(dir)) {
               var2 = stream.filter(p -> p.toString().endsWith(".json")).map(p -> {
                  String filename = p.getFileName().toString();
                  return filename.substring(0, filename.length() - 5);
               }).sorted(String.CASE_INSENSITIVE_ORDER).toList();
            }

            return var2;
         } catch (IOException var6) {
            PotsmodClient.LOGGER.error("Failed to list economy loadouts", var6);
            return Collections.emptyList();
         }
      }
   }

   public static void saveLoadout(String name, EconomySandboxState state) throws IOException {
      String sanitized = sanitizeFileName(name);
      if (sanitized.isEmpty()) {
         throw new IllegalArgumentException("Invalid loadout name");
      } else {
         Path dir = getLoadoutsDir();
         Files.createDirectories(dir);
         Path file = dir.resolve(sanitized + ".json");
         JsonObject json = serializeState(state, name);
         AtomicFiles.write(file, writer -> GSON.toJson(json, writer));
      }
   }

   public static EconomySandboxState loadLoadout(String name) throws IOException {
      String sanitized = sanitizeFileName(name);
      Path file = getLoadoutsDir().resolve(sanitized + ".json");
      if (!Files.exists(file)) {
         throw new IOException("Loadout not found: " + name);
      } else {
         EconomySandboxState var5;
         try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            var5 = deserializeState(json);
         }

         return var5;
      }
   }

   public static boolean deleteLoadout(String name) {
      try {
         String sanitized = sanitizeFileName(name);
         Path file = getLoadoutsDir().resolve(sanitized + ".json");
         return Files.deleteIfExists(file);
      } catch (IOException var3) {
         PotsmodClient.LOGGER.error("Failed to delete loadout: " + name, var3);
         return false;
      }
   }

   public static void renameLoadout(String oldName, String newName) throws IOException {
      String oldSanitized = sanitizeFileName(oldName);
      String newSanitized = sanitizeFileName(newName);
      if (newSanitized.isEmpty()) {
         throw new IllegalArgumentException("Invalid new loadout name");
      } else {
         Path oldFile = getLoadoutsDir().resolve(oldSanitized + ".json");
         Path newFile = getLoadoutsDir().resolve(newSanitized + ".json");
         if (!Files.exists(oldFile)) {
            throw new IOException("Original loadout does not exist: " + oldName);
         } else if (Files.exists(newFile) && !oldFile.equals(newFile)) {
            throw new IOException("A loadout with that name already exists: " + newName);
         } else {
            Files.move(oldFile, newFile);
         }
      }
   }

   public static void exportToFile(Path targetFile, EconomySandboxState state) throws IOException {
      JsonObject json = serializeState(state, "Export");
      AtomicFiles.write(targetFile, writer -> GSON.toJson(json, writer));
   }

   public static EconomySandboxState importFromFile(Path sourceFile) throws IOException {
      if (!Files.exists(sourceFile)) {
         throw new IOException("File does not exist: " + sourceFile);
      } else {
         EconomySandboxState var3;
         try (Reader reader = Files.newBufferedReader(sourceFile, StandardCharsets.UTF_8)) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            var3 = deserializeState(json);
         }

         return var3;
      }
   }

   public static Component makeShareCodeClickable(Component original) {
      if (original == null) {
         return null;
      } else {
         String raw = original.getString();
         if (!raw.contains("rmod:")) {
            return original;
         } else {
            MutableComponent root = Component.empty();
            original.visit(
               (style, text) -> {
                  Matcher matcher = SHARE_PATTERN.matcher(text);

                  int lastEnd;
                  for (lastEnd = 0; matcher.find(); lastEnd = matcher.end()) {
                     if (matcher.start() > lastEnd) {
                        root.append(Component.literal(text.substring(lastEnd, matcher.start())).withStyle(style));
                     }

                     String code = matcher.group();
                     MutableComponent tag = Component.literal("[Eco Loadout: Click to Import]")
                        .withStyle(
                           Style.EMPTY
                              .withColor(TextColor.fromRgb(65416))
                              .withBold(true)
                              .withUnderlined(true)
                              .withHoverEvent(
                                 new ShowText(Component.literal("§eClick to instantly import this Eco Loadout!\n§7Adds directly to your Eco Loadouts menu."))
                              )
                              .withClickEvent(
                                 ExecuteRunnableClickEvent.of(
                                    () -> {
                                       Minecraft client = Minecraft.getInstance();

                                       try {
                                          EconomySandboxState state = importFromShareString(code);
                                          int slotIdx = EcoSaveManager.importIntoEmptySlot(state);
                                          saveCurrentState(state);
                                          client.submit(() -> client.setScreen(new EconomySandboxScreen(slotIdx)));
                                          if (client.player != null) {
                                             client.player
                                                .displayClientMessage(
                                                   Component.literal("§a[RMod] Successfully imported Eco Loadout into Slot " + (slotIdx + 1) + "!"), false
                                                );
                                          }
                                       } catch (Exception var4x) {
                                          if (client.player != null) {
                                             client.player
                                                .displayClientMessage(Component.literal("§c[RMod] Failed to import Eco Loadout: " + var4x.getMessage()), false);
                                          }
                                       }
                                    }
                                 )
                              )
                        );
                     root.append(tag);
                  }

                  if (lastEnd < text.length()) {
                     root.append(Component.literal(text.substring(lastEnd)).withStyle(style));
                  }

                  return Optional.empty();
               },
               Style.EMPTY
            );
            return root;
         }
      }
   }

   public static String exportToShareString(EconomySandboxState state) {
      JsonObject json = serializeState(state, "Share");
      String jsonStr = GSON.toJson(json);

      try {
         HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3L)).build();
         HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create("https://api.pastes.dev/post"))
            .timeout(Duration.ofSeconds(4L))
            .header("Content-Type", "text/json")
            .header("User-Agent", "RMod-Minecraft")
            .POST(BodyPublishers.ofString(jsonStr))
            .build();
         HttpResponse<String> res = client.send(req, BodyHandlers.ofString());
         if (res.statusCode() == 201 || res.statusCode() == 200) {
            JsonObject respObj = JsonParser.parseString(res.body()).getAsJsonObject();
            if (respObj.has("key")) {
               return "rmod:" + respObj.get("key").getAsString();
            }
         }
      } catch (Exception var7) {
         PotsmodClient.LOGGER.warn("Cloud share upload failed, falling back to local string", var7);
      }

      return exportLocalShareString(state);
   }

   public static String exportLocalShareString(EconomySandboxState state) {
      try {
         ByteArrayOutputStream rawBaos = new ByteArrayOutputStream();
         rawBaos.write(-20);
         rawBaos.write(2);
         rawBaos.write(state.getDefaultTreasury().ordinal());

         for (GuildResource res : GuildResource.values()) {
            int trib = state.getTributes().getOrDefault(res, 0);
            rawBaos.write(trib >> 8 & 0xFF);
            rawBaos.write(trib & 0xFF);
         }

         Collection<EconomyTerritoryState> terrs = state.getAddedTerritories().values();
         rawBaos.write(terrs.size() >> 8 & 0xFF);
         rawBaos.write(terrs.size() & 0xFF);

         for (EconomyTerritoryState terr : terrs) {
            byte[] nameBytes = terr.getName().getBytes(StandardCharsets.UTF_8);
            if (nameBytes.length > 255) {
               throw new IllegalArgumentException("Name needs JSON encoding");
            }

            rawBaos.write(255);
            rawBaos.write(255);
            rawBaos.write(nameBytes.length);
            rawBaos.write(nameBytes);
            int treas = terr.getTreasury() != null ? terr.getTreasury().ordinal() : 7;
            rawBaos.write((treas & 7) << 1 | (terr.isHq() ? 1 : 0));
            List<int[]> upgList = new ArrayList<>();

            for (EconomySandboxData.SandboxUpgrade u : EconomySandboxData.SandboxUpgrade.values()) {
               int lvl = terr.getUpgradeLevel(u);
               if (lvl > 0) {
                  upgList.add(new int[]{u.ordinal(), lvl});
               }
            }

            rawBaos.write(upgList.size());

            for (int[] ux : upgList) {
               int value = ux[0] * 12 + ux[1];
               if (ux[1] >= 12 || value > 255) {
                  throw new IllegalArgumentException("Upgrade needs JSON encoding");
               }

               rawBaos.write(value);
            }
         }

         byte[] uncompressed = rawBaos.toByteArray();
         ByteArrayOutputStream compBaos = new ByteArrayOutputStream();

         try (DeflaterOutputStream dos = new DeflaterOutputStream(compBaos, new Deflater(9))) {
            dos.write(uncompressed);
         }

         return "rmod:" + Base64.getUrlEncoder().withoutPadding().encodeToString(compBaos.toByteArray());
      } catch (Exception var15) {
         return "rmod:" + Base64.getUrlEncoder().withoutPadding().encodeToString(GSON.toJson(serializeState(state, "Share")).getBytes(StandardCharsets.UTF_8));
      }
   }

   public static EconomySandboxState importFromShareString(String shareString) {
      if (shareString != null && !shareString.trim().isEmpty()) {
         String cleaned = shareString.trim();
         if (cleaned.length() > 2097152) {
            throw new IllegalArgumentException("Share code is too large.");
         } else {
            if (cleaned.startsWith("rmod:")) {
               cleaned = cleaned.substring(5);
            } else if (cleaned.startsWith("eco:")) {
               cleaned = cleaned.substring(4);
            }

            if (cleaned.length() <= 16 && cleaned.matches("^[A-Za-z0-9_-]+$")) {
               try {
                  HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3L)).build();
                  HttpRequest req = HttpRequest.newBuilder()
                     .uri(URI.create("https://api.pastes.dev/" + cleaned))
                     .timeout(Duration.ofSeconds(4L))
                     .header("User-Agent", "RMod-Minecraft")
                     .GET()
                     .build();
                  HttpResponse<String> res = client.send(req, BodyHandlers.ofString());
                  if (res.statusCode() == 200) {
                     JsonElement elem = JsonParser.parseString(res.body());
                     if (elem.isJsonObject()) {
                        return deserializeState(elem.getAsJsonObject());
                     }
                  }
               } catch (Exception var33) {
                  PotsmodClient.LOGGER.warn("Failed to fetch cloud share code: " + cleaned, var33);
               }
            }

            byte[] bytes;
            try {
               bytes = Base64.getUrlDecoder().decode(cleaned);
            } catch (Exception var32) {
               try {
                  bytes = Base64.getDecoder().decode(cleaned);
               } catch (Exception var31) {
                  bytes = cleaned.getBytes(StandardCharsets.UTF_8);
               }
            }

            byte[] data;
            try (
               ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
               InflaterInputStream iis = new InflaterInputStream(bais);
            ) {
               data = iis.readNBytes(2097153);
            } catch (Exception var30) {
               data = bytes;
            }

            if (data.length > 2097152) {
               throw new IllegalArgumentException("Share code is too large.");
            } else if (data.length >= 2 && data[0] == -20 && data[1] == 2) {
               ByteBuffer buf = ByteBuffer.wrap(data);
               buf.get();
               buf.get();
               int treasuryOrdinal = buf.get() & 255;
               EconomySandboxData.TreasuryTier defaultTreasury = treasuryOrdinal >= 0 && treasuryOrdinal < EconomySandboxData.TreasuryTier.values().length
                  ? EconomySandboxData.TreasuryTier.values()[treasuryOrdinal]
                  : EconomySandboxData.TreasuryTier.VERY_LOW;
               Map<GuildResource, Integer> tributes = new EnumMap<>(GuildResource.class);

               for (GuildResource res : GuildResource.values()) {
                  int hi = buf.get() & 255;
                  int lo = buf.get() & 255;
                  tributes.put(res, hi << 8 | lo);
               }

               int terrCount = (buf.get() & 255) << 8 | buf.get() & 255;
               EconomySandboxState state = new EconomySandboxState();
               state.setDefaultTreasury(defaultTreasury);
               state.getTributes().clear();
               state.getTributes().putAll(tributes);
               List<String> sortedTerrs = new ArrayList<>(TerritoryBaseManager.getTerritories().keySet());
               Collections.sort(sortedTerrs);
               Map<Integer, String> idxToName = new HashMap<>();

               for (int i = 0; i < sortedTerrs.size(); i++) {
                  idxToName.put(i, sortedTerrs.get(i));
               }

               for (int i = 0; i < terrCount; i++) {
                  int hi = buf.get() & 255;
                  int lo = buf.get() & 255;
                  int idx = hi << 8 | lo;
                  String terrName;
                  if (idx == 65535) {
                     int nameLen = buf.get() & 255;
                     byte[] nameBytes = new byte[nameLen];
                     buf.get(nameBytes);
                     terrName = new String(nameBytes, StandardCharsets.UTF_8);
                  } else {
                     terrName = idxToName.get(idx);
                     if (terrName == null) {
                        throw new IllegalArgumentException("Unknown territory index in legacy share.");
                     }
                  }

                  EconomyTerritoryState terrState = state.addTerritory(terrName);
                  int flagByte = buf.get() & 255;
                  boolean hqFlag = (flagByte & 1) != 0;
                  int treasIdx = flagByte >> 1 & 7;
                  if (treasIdx >= 0 && treasIdx < EconomySandboxData.TreasuryTier.values().length) {
                     terrState.setTreasury(EconomySandboxData.TreasuryTier.values()[treasIdx]);
                  }

                  if (hqFlag) {
                     state.setHqTerritory(terrName);
                  }

                  int upgCount = buf.get() & 255;

                  for (int u = 0; u < upgCount; u++) {
                     int packed = buf.get() & 255;
                     int upgradeIdx = packed / 12;
                     int level = packed % 12;
                     if (upgradeIdx >= 0 && upgradeIdx < EconomySandboxData.SandboxUpgrade.values().length) {
                        terrState.setUpgradeLevel(EconomySandboxData.SandboxUpgrade.values()[upgradeIdx], level);
                     }
                  }
               }

               return state;
            } else {
               String jsonStr = new String(data, StandardCharsets.UTF_8);
               JsonObject obj = JsonParser.parseString(jsonStr).getAsJsonObject();
               return deserializeState(obj);
            }
         }
      } else {
         throw new IllegalArgumentException("Share string cannot be empty.");
      }
   }

   private static JsonObject serializeState(EconomySandboxState state, String name) {
      JsonObject root = new JsonObject();
      root.addProperty("version", 1);
      if (name != null) {
         root.addProperty("name", name);
      }

      if (state.getHqTerritory() != null) {
         root.addProperty("hq", state.getHqTerritory());
      }

      root.addProperty("defaultTreasury", state.getDefaultTreasury().name());
      JsonObject tributesObj = new JsonObject();

      for (Entry<GuildResource, Integer> entry : state.getTributes().entrySet()) {
         tributesObj.addProperty(entry.getKey().name(), entry.getValue());
      }

      root.add("tributes", tributesObj);
      JsonObject terrsObj = new JsonObject();

      for (EconomyTerritoryState terr : state.getAddedTerritories().values()) {
         JsonObject terrObj = new JsonObject();
         if (terr.getTreasury() != null) {
            terrObj.addProperty("treasury", terr.getTreasury().name());
         }

         if (terr.isHq()) {
            terrObj.addProperty("isHq", true);
         }

         JsonObject upgObj = new JsonObject();

         for (EconomySandboxData.SandboxUpgrade upgrade : EconomySandboxData.SandboxUpgrade.values()) {
            int lvl = terr.getUpgradeLevel(upgrade);
            if (lvl > 0) {
               upgObj.addProperty(upgrade.name(), lvl);
            }
         }

         terrObj.add("upgrades", upgObj);
         terrsObj.add(terr.getName(), terrObj);
      }

      root.add("territories", terrsObj);
      return root;
   }

   private static EconomySandboxState deserializeState(JsonObject root) {
      return deserializeState(root, false);
   }

   private static EconomySandboxState deserializeState(JsonObject root, boolean localPractice) {
      if (root.has("territories") && root.get("territories").isJsonObject()) {
         EconomySandboxState state = new EconomySandboxState();
         if (root.has("defaultTreasury") && root.get("defaultTreasury").isJsonPrimitive()) {
            try {
               state.setDefaultTreasury(EconomySandboxData.TreasuryTier.valueOf(root.get("defaultTreasury").getAsString()));
            } catch (Exception var18) {
               state.setDefaultTreasury(EconomySandboxData.TreasuryTier.VERY_LOW);
            }
         }

         if (root.has("tributes") && root.get("tributes").isJsonObject()) {
            JsonObject tributesObj = root.getAsJsonObject("tributes");

            for (Entry<String, JsonElement> entry : tributesObj.entrySet()) {
               try {
                  GuildResource res = GuildResource.valueOf(entry.getKey());
                  state.getTributes().put(res, entry.getValue().getAsInt());
               } catch (Exception var17) {
               }
            }
         }

         JsonObject terrsObj = root.getAsJsonObject("territories");
         Map<String, ?> catalog = TerritoryBaseManager.getTerritories();

         for (Entry<String, JsonElement> entry : terrsObj.entrySet()) {
            String terrName = entry.getKey();
            if (!terrName.isBlank() && terrName.length() <= 96 && !terrName.chars().anyMatch(Character::isISOControl)) {
               if (!localPractice && catalog != null && !catalog.isEmpty() && !catalog.containsKey(terrName)) {
                  PotsmodClient.LOGGER.warn("Skipping unknown territory from sandbox data: {}", terrName);
               } else if (entry.getValue().isJsonObject()) {
                  JsonObject terrObj = entry.getValue().getAsJsonObject();
                  EconomyTerritoryState terrState = state.addTerritory(terrName);
                  if (terrObj.has("treasury") && terrObj.get("treasury").isJsonPrimitive()) {
                     try {
                        terrState.setTreasury(EconomySandboxData.TreasuryTier.valueOf(terrObj.get("treasury").getAsString()));
                     } catch (Exception var16) {
                     }
                  }

                  if (terrObj.has("isHq") && terrObj.get("isHq").getAsBoolean()) {
                     terrState.setHq(true);
                     state.setHqTerritory(terrName);
                  }

                  if (terrObj.has("upgrades") && terrObj.get("upgrades").isJsonObject()) {
                     JsonObject upgObj = terrObj.getAsJsonObject("upgrades");

                     for (Entry<String, JsonElement> upgEntry : upgObj.entrySet()) {
                        try {
                           EconomySandboxData.SandboxUpgrade upgrade = EconomySandboxData.SandboxUpgrade.valueOf(upgEntry.getKey());
                           int lvl = upgEntry.getValue().getAsInt();
                           terrState.setUpgradeLevel(upgrade, lvl);
                        } catch (Exception var15) {
                        }
                     }
                  }
               }
            }
         }

         if (root.has("hq") && root.get("hq").isJsonPrimitive()) {
            String hqName = root.get("hq").getAsString();
            if (state.getAddedTerritories().containsKey(hqName)) {
               state.setHqTerritory(hqName);
            }
         }

         state.invalidateDistanceCache();
         return state;
      } else {
         throw new IllegalArgumentException("Missing or invalid 'territories' object in sandbox data.");
      }
   }

   private static String sanitizeFileName(String name) {
      return name == null ? "" : name.replaceAll("[^a-zA-Z0-9._ -]", "").trim();
   }
}
