package org.pots.potsmod.config;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.Generated;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.pots.potsmod.PotsmodClient;
import org.pots.potsmod.config.choices.SettingCategory;
import org.pots.potsmod.config.setting.SettingSection;
import org.pots.potsmod.features.Feature;
import org.pots.potsmod.gui.screen.ConfigScreen;
import org.pots.potsmod.gui.theme.FontOption;
import org.pots.potsmod.gui.theme.ThemeOption;
import org.pots.potsmod.managers.FeatureManager;
import org.pots.potsmod.managers.KeybindManager;
import org.pots.potsmod.util.AtomicFiles;

public final class PotsmodConfig {
   private static final Gson GSON = new Gson();
   private static final List<SettingSection> SECTIONS = List.copyOf(PotsmodConfigSections.createSections());
   private static PotsmodConfigData data = new PotsmodConfigData();
   private static boolean preserveFailed;

   public static void init() {
      loadConfig();
      KeybindManager.registerKeybinding("Open Potsmod Click GUI", 344, () -> minecraft().setScreen(getConfigScreen()));
      org.pots.potsmod.features.tactical.TacticalViewmodel.registerKey();
   }

   public static void onFeaturesInitialized() {
      applyFeatureStates();
   }

   public static void reset() {
      data = new PotsmodConfigData();
      data.normalise();
      save();
      applyFeatureStates();
   }

   public static Screen getConfigScreen() {
      return getConfigScreen(minecraft().screen);
   }

   public static Screen getConfigScreen(Screen currentScreen) {
      return new ConfigScreen(currentScreen);
   }

   public static boolean isCustomTerritoryMapEnabled() {
      return data.isCustomTerritoryMapEnabled();
   }

   public static boolean isCustomEconomyMenuEnabled() {
      return data.isCustomEconomyMenuEnabled();
   }

   public static int getTerritoryColorMode() {
      return data.getTerritoryColorMode();
   }

   public static void setTerritoryColorMode(int mode) {
      data.setTerritoryColorMode(mode);
      save();
   }

   public static List<SettingSection> getSections(SettingCategory category) {
      return SECTIONS.stream().filter(section -> section.category() == category).toList();
   }

   public static ThemeOption getClickGuiThemeOption() {
      return ThemeOption.resolve(getData().getClickGuiTheme());
   }

   public static FontOption getClickGuiFontOption() {
      return FontOption.resolve(getData().getClickGuiFont());
   }

   public static void save() {
      if (!preserveFailed) {
         try {
            AtomicFiles.write(configFile(), writer -> GSON.toJson(data, writer));
         } catch (IOException var1) {
            PotsmodClient.LOGGER.error("Failed to save config", var1);
         }
      }
   }

   public static void applyFeatureStates() {
      PotsmodConfigData config = getData();
      applyEnabledState(FeatureManager.getChatEncryptionFeature(), config.isChatEncryptionFeatureEnabled());
      applyEnabledState(FeatureManager.getWarTimersFeature(), config.isWarTimersFeatureEnabled());
      applyEnabledState(FeatureManager.getWarTowerEHPFeature(), config.isWarTowerEhpFeatureEnabled());
      applyEnabledState(FeatureManager.getConsuTextFeature(), config.isConsuTextFeatureEnabled());
      applyEnabledState(FeatureManager.getShoutFilterFeature(), config.isShoutFilterFeatureEnabled());
      applyEnabledState(FeatureManager.getViewModelTransformationFeature(), config.isViewModelFeatureEnabled());
      applyEnabledState(FeatureManager.getRadianceSyncFeature(), config.isRadianceSyncEnabled());
      applyEnabledState(FeatureManager.getTerritoryRouteFlowFeature(), config.isTerritoryRouteFlowFeatureEnabled());
      applyEnabledState(FeatureManager.getDefenseColorOverlayFeature(), config.isDefenseColorOverlayFeatureEnabled());
      applyEnabledState(FeatureManager.getWorldMapHudFeature(), config.isWorldMapHudFeatureEnabled());
      applyEnabledState(FeatureManager.getInventoryCalculatorFeature(), config.isInventoryCalculatorEnabled());
      applyEnabledState(FeatureManager.getGuildWebhookFeature(), true);
   }

   private static void applyEnabledState(Feature feature, boolean enabled) {
      if (feature != null) {
         feature.setEnabled(enabled);
      }
   }

   private static void loadConfig() {
      if (!Files.exists(configFile())) {
         Path legacyRmod = configDir().resolve("rmod.json");
         Path legacyNyah = configDir().resolve("nyah-mod.json");
         Path source = Files.exists(legacyRmod) ? legacyRmod : (Files.exists(legacyNyah) ? legacyNyah : null);
         if (source != null) {
            try (Reader reader = Files.newBufferedReader(source)) {
               data = (PotsmodConfigData)GSON.fromJson(reader, PotsmodConfigData.class);
            } catch (Exception var10) {
            }
         }

         if (data == null) {
            data = new PotsmodConfigData();
         }

         data.normalise();
         save();
      } else {
         try (Reader reader = Files.newBufferedReader(configFile())) {
            data = (PotsmodConfigData)GSON.fromJson(reader, PotsmodConfigData.class);
         } catch (IOException | JsonParseException var12) {
            try {
               Path backup = AtomicFiles.preserveDamaged(configFile());
               PotsmodClient.LOGGER.warn("Could not load configuration; original preserved at {}", backup.getFileName());
            } catch (IOException var7) {
               preserveFailed = true;
               PotsmodClient.LOGGER.error("Could not preserve unreadable configuration; skipping saves this run.", var7);
            }

            data = new PotsmodConfigData();
         }

         if (data == null) {
            data = new PotsmodConfigData();
         }

         data.normalise();
      }
   }

   private static Minecraft minecraft() {
      return Minecraft.getInstance();
   }

   private static Path configDir() {
      return minecraft().gameDirectory.toPath().resolve("config");
   }

   private static Path configFile() {
      return configDir().resolve("potsmod.json");
   }

   @Generated
   private PotsmodConfig() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }

   @Generated
   public static PotsmodConfigData getData() {
      return data;
   }
}
