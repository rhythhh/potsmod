package org.pots.potsmod.features.economysandbox;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import org.pots.potsmod.PotsmodClient;

public final class TerritoryLoadoutManager {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final int SLOT_COUNT = 27;
   private static final List<TerritoryLoadoutManager.TerritoryLoadoutSlot> SLOTS = new ArrayList<>(27);

   public static List<TerritoryLoadoutManager.TerritoryLoadoutSlot> getSlots() {
      return SLOTS;
   }

   public static TerritoryLoadoutManager.TerritoryLoadoutSlot getSlot(int index) {
      return index >= 0 && index < SLOTS.size() ? SLOTS.get(index) : null;
   }

   public static void saveSlotFromTerritory(int index, String loadoutName, EconomyTerritoryState territory) {
      if (index >= 0 && index < SLOTS.size() && territory != null) {
         TerritoryLoadoutManager.TerritoryLoadoutSlot slot = new TerritoryLoadoutManager.TerritoryLoadoutSlot(
            loadoutName != null && !loadoutName.isBlank() ? loadoutName : territory.getName(), "", territory.getTreasury(), territory.getUpgrades()
         );
         SLOTS.set(index, slot);
         save();
      }
   }

   public static void applySlotToTerritory(int index, EconomyTerritoryState territory) {
      if (index >= 0 && index < SLOTS.size() && territory != null) {
         TerritoryLoadoutManager.TerritoryLoadoutSlot slot = SLOTS.get(index);
         if (slot != null && slot.isConfigured()) {
            if (slot.treasury != null) {
               territory.setTreasury(slot.treasury);
            }

            for (EconomySandboxData.SandboxUpgrade u : EconomySandboxData.SandboxUpgrade.values()) {
               territory.setUpgradeLevel(u, slot.upgrades.getOrDefault(u, 0));
            }
         }
      }
   }

   public static Path getFilePath() {
      Minecraft mc = Minecraft.getInstance();
      return mc.gameDirectory.toPath().resolve("config").resolve("territory_loadouts.json");
   }

   public static void save() {
      try {
         Path file = getFilePath();
         Files.createDirectories(file.getParent());

         try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            GSON.toJson(SLOTS, writer);
         }
      } catch (Exception var6) {
         PotsmodClient.LOGGER.error("Failed to save territory loadouts", var6);
      }
   }

   public static void load() {
      try {
         Path file = getFilePath();
         if (!Files.exists(file)) {
            return;
         }

         try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            Type type = (new TypeToken<List<TerritoryLoadoutManager.TerritoryLoadoutSlot>>() {
            }).getType();
            List<TerritoryLoadoutManager.TerritoryLoadoutSlot> loaded = (List<TerritoryLoadoutManager.TerritoryLoadoutSlot>)GSON.fromJson(reader, type);
            if (loaded != null) {
               for (int i = 0; i < 27 && i < loaded.size(); i++) {
                  SLOTS.set(i, loaded.get(i));
               }
            }
         }
      } catch (Exception var7) {
         PotsmodClient.LOGGER.error("Failed to load territory loadouts", var7);
      }
   }

   static {
      for (int i = 0; i < 27; i++) {
         SLOTS.add(new TerritoryLoadoutManager.TerritoryLoadoutSlot());
      }

      load();
   }

   public static class TerritoryLoadoutSlot {
      public String name = "Empty";
      public String lore = "";
      public EconomySandboxData.TreasuryTier treasury = null;
      public Map<EconomySandboxData.SandboxUpgrade, Integer> upgrades = new EnumMap<>(EconomySandboxData.SandboxUpgrade.class);
      public boolean configured = false;

      public TerritoryLoadoutSlot() {
      }

      public TerritoryLoadoutSlot(String name, String lore, EconomySandboxData.TreasuryTier treasury, Map<EconomySandboxData.SandboxUpgrade, Integer> upgrades) {
         this.name = name;
         this.lore = lore != null ? lore : "";
         this.treasury = treasury;
         if (upgrades != null) {
            this.upgrades.putAll(upgrades);
         }

         this.configured = true;
      }

      public boolean isConfigured() {
         return this.configured;
      }

      public void clear() {
         this.name = "Empty";
         this.lore = "";
         this.treasury = null;
         this.upgrades.clear();
         this.configured = false;
      }
   }
}
