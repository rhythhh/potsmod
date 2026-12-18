package org.pots.potsmod.features.economysandbox;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.wynntils.models.territories.type.GuildResource;
import java.io.IOException;
import java.io.Reader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import org.pots.potsmod.PotsmodClient;
import org.pots.potsmod.util.AtomicFiles;

public final class EcoSaveManager {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   public static final int SLOT_COUNT = 27;
   private static final List<EcoSaveManager.EcoSaveSlot> SLOTS = new ArrayList<>(27);

   public static List<EcoSaveManager.EcoSaveSlot> getSlots() {
      return SLOTS;
   }

   public static EcoSaveManager.EcoSaveSlot getSlot(int index) {
      return index >= 0 && index < SLOTS.size() ? SLOTS.get(index) : null;
   }

   public static EcoSaveManager.EcoSaveSlot createSlotFromState(String slotName, EconomySandboxState state) {
      if (state == null) {
         return null;
      } else {
         EcoSaveManager.EcoSaveSlot slot = new EcoSaveManager.EcoSaveSlot();
         slot.name = slotName != null && !slotName.isBlank() ? slotName : "Eco Setup";
         slot.configured = true;
         if (state.getDefaultTreasury() != null) {
            slot.defaultTreasury = state.getDefaultTreasury().name();
         }

         state.getTributes().forEach((res, val) -> slot.tributes.put(res.name(), val));

         for (EconomyTerritoryState terr : state.getAddedTerritories().values()) {
            EcoSaveManager.EcoSaveSlot.SavedTerritory st = new EcoSaveManager.EcoSaveSlot.SavedTerritory();
            st.name = terr.getName();
            if (terr.getTreasury() != null) {
               st.treasury = terr.getTreasury().name();
            }

            st.isHq = terr.isHq();

            for (EconomySandboxData.SandboxUpgrade u : EconomySandboxData.SandboxUpgrade.values()) {
               int lvl = terr.getUpgradeLevel(u);
               if (lvl != 0) {
                  st.upgrades.put(u.name(), lvl);
               }
            }

            slot.territories.add(st);
         }

         return slot;
      }
   }

   public static EconomySandboxState slotToState(EcoSaveManager.EcoSaveSlot slot) {
      if (slot != null && slot.isConfigured()) {
         EconomySandboxState state = new EconomySandboxState();
         restoreSlot(slot, state);
         return state;
      } else {
         return new EconomySandboxState();
      }
   }

   public static void saveSlotFromState(int index, String slotName, EconomySandboxState state) {
      if (index >= 0 && index < SLOTS.size() && state != null) {
         SLOTS.set(index, createSlotFromState(slotName, state));
         save();
      }
   }

   public static int importIntoEmptySlot(EconomySandboxState state) throws IOException {
      for (int i = 0; i < SLOTS.size(); i++) {
         EcoSaveManager.EcoSaveSlot old = SLOTS.get(i);
         if (old == null || !old.isConfigured()) {
            SLOTS.set(i, createSlotFromState("Imported " + (i + 1), state));

            try {
               writeSlots();
               return i;
            } catch (IOException | RuntimeException var4) {
               SLOTS.set(i, old);
               throw var4;
            }
         }
      }

      throw new IOException("All 27 Eco slots are full. Free a slot first; nothing was replaced.");
   }

   public static void applySlotToState(int index, EconomySandboxState state) {
      if (index >= 0 && index < SLOTS.size() && state != null) {
         EcoSaveManager.EcoSaveSlot slot = SLOTS.get(index);
         if (slot != null && slot.isConfigured()) {
            restoreSlot(slot, state);
         }
      }
   }

   private static void restoreSlot(EcoSaveManager.EcoSaveSlot slot, EconomySandboxState state) {
      state.clearAll();
      if (slot.defaultTreasury != null) {
         try {
            state.setDefaultTreasury(EconomySandboxData.TreasuryTier.valueOf(slot.defaultTreasury));
         } catch (Exception var7) {
         }
      }

      slot.tributes.forEach((resName, val) -> {
         try {
            GuildResource res = GuildResource.valueOf(resName);
            state.getTributes().put(res, val);
         } catch (Exception var4x) {
         }
      });

      for (EcoSaveManager.EcoSaveSlot.SavedTerritory st : slot.territories) {
         EconomyTerritoryState terr = state.addTerritory(st.name);
         if (st.treasury != null) {
            try {
               terr.setTreasury(EconomySandboxData.TreasuryTier.valueOf(st.treasury));
            } catch (Exception var6) {
            }
         }

         if (st.isHq) {
            state.setHqTerritory(st.name);
         }

         st.upgrades.forEach((uName, lvl) -> {
            try {
               terr.setUpgradeLevel(EconomySandboxData.SandboxUpgrade.valueOf(uName), lvl);
            } catch (Exception var4x) {
            }
         });
      }

      state.invalidateDistanceCache();
   }

   public static void exportSlotToFile(int index, Path file) throws Exception {
      EcoSaveManager.EcoSaveSlot slot = getSlot(index);
      if (slot != null && slot.isConfigured()) {
         AtomicFiles.write(file, w -> GSON.toJson(slot, w));
      } else {
         throw new Exception("Slot empty");
      }
   }

   public static EcoSaveManager.EcoSaveSlot importSlotFromFile(Path file) throws Exception {
      EcoSaveManager.EcoSaveSlot var2;
      try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
         var2 = (EcoSaveManager.EcoSaveSlot)GSON.fromJson(r, EcoSaveManager.EcoSaveSlot.class);
      }

      return var2;
   }

   public static Path getFilePath() {
      return Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve("eco_saves.json");
   }

   public static void save() {
      try {
         writeSlots();
      } catch (Exception var1) {
         PotsmodClient.LOGGER.error("Failed to save eco saves", var1);
      }
   }

   private static void writeSlots() throws IOException {
      AtomicFiles.write(getFilePath(), w -> GSON.toJson(SLOTS, w));
   }

   public static void load() {
      try {
         Path file = getFilePath();
         if (!Files.exists(file)) {
            return;
         }

         try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            Type type = (new TypeToken<List<EcoSaveManager.EcoSaveSlot>>() {
            }).getType();
            List<EcoSaveManager.EcoSaveSlot> loaded = (List<EcoSaveManager.EcoSaveSlot>)GSON.fromJson(r, type);
            if (loaded != null) {
               for (int i = 0; i < 27 && i < loaded.size(); i++) {
                  SLOTS.set(i, loaded.get(i));
               }
            }
         }
      } catch (Exception var7) {
         PotsmodClient.LOGGER.error("Failed to load eco saves", var7);
      }
   }

   static {
      for (int i = 0; i < 27; i++) {
         SLOTS.add(new EcoSaveManager.EcoSaveSlot());
      }

      load();
   }

   public static class EcoSaveSlot {
      public String name = "Empty";
      public boolean configured = false;
      public String defaultTreasury = null;
      public Map<String, Integer> tributes = new HashMap<>();
      public List<EcoSaveManager.EcoSaveSlot.SavedTerritory> territories = new ArrayList<>();

      public boolean isConfigured() {
         return this.configured;
      }

      public void clear() {
         this.name = "Empty";
         this.configured = false;
         this.defaultTreasury = null;
         this.tributes.clear();
         this.territories.clear();
      }

      public static class SavedTerritory {
         public String name;
         public String treasury;
         public boolean isHq;
         public Map<String, Integer> upgrades = new HashMap<>();
      }
   }
}
