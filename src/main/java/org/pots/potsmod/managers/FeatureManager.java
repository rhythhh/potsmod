package org.pots.potsmod.managers;

import java.util.List;
import lombok.Generated;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.features.AutoStreamFeature;
import org.pots.potsmod.features.ChatEncryptionFeature;
import org.pots.potsmod.features.ConsuTextFeature;
import org.pots.potsmod.features.CustomBindsFeature;
import org.pots.potsmod.features.DefenseColorOverlayFeature;
import org.pots.potsmod.features.DefenseEstimatesFeature;
import org.pots.potsmod.features.Feature;
import org.pots.potsmod.features.GuildWebhookFeature;
import org.pots.potsmod.features.IgnoreFeature;
import org.pots.potsmod.features.InventoryCalculatorFeature;
import org.pots.potsmod.features.NewestWorldSwitchFeature;
import org.pots.potsmod.features.RadianceSyncFeature;
import org.pots.potsmod.features.ResourceTickFeature;
import org.pots.potsmod.features.ShoutFilterFeature;
import org.pots.potsmod.features.TerritoryApiFeature;
import org.pots.potsmod.features.TerritoryRouteFlowFeature;
import org.pots.potsmod.features.ViewModelTransformationFeature;
import org.pots.potsmod.features.WarLogWebhookFeature;
import org.pots.potsmod.features.WarTimersFeature;
import org.pots.potsmod.features.WarTowerEHPFeature;
import org.pots.potsmod.features.WorldMapHudFeature;
import org.pots.potsmod.features.economysandbox.EconomySandboxFeature;

public final class FeatureManager {
   private static ResourceTickFeature resTickFeature;
   private static ChatEncryptionFeature chatEncryptionFeature;
   private static WarTimersFeature warTimersFeature;
   private static WarTowerEHPFeature warTowerEHPFeature;
   private static ConsuTextFeature consuTextFeature;
   private static ShoutFilterFeature shoutFilterFeature;
   private static ViewModelTransformationFeature viewModelTransformationFeature;
   private static RadianceSyncFeature radianceSyncFeature;
   private static AutoStreamFeature autoStreamFeature;
   private static IgnoreFeature ignoreFeature;
   private static DefenseEstimatesFeature defenseEstimatesFeature;
   private static TerritoryRouteFlowFeature territoryRouteFlowFeature;
   private static TerritoryApiFeature territoryApiFeature;
   private static DefenseColorOverlayFeature defenseColorOverlayFeature;
   private static WorldMapHudFeature worldMapHudFeature;
   private static InventoryCalculatorFeature inventoryCalculatorFeature;
   private static EconomySandboxFeature economySandboxFeature;
   private static GuildWebhookFeature guildWebhookFeature;
   private static WarLogWebhookFeature warLogWebhookFeature;
   private static NewestWorldSwitchFeature newestWorldSwitchFeature;
   private static CustomBindsFeature customBindsFeature;

   public static WarLogWebhookFeature getWarLogWebhookFeature() {
      return warLogWebhookFeature;
   }

   public static void init() {
      resTickFeature = new ResourceTickFeature();
      chatEncryptionFeature = new ChatEncryptionFeature();
      warTimersFeature = new WarTimersFeature();
      warTowerEHPFeature = new WarTowerEHPFeature();
      consuTextFeature = new ConsuTextFeature();
      shoutFilterFeature = new ShoutFilterFeature();
      viewModelTransformationFeature = new ViewModelTransformationFeature();
      radianceSyncFeature = new RadianceSyncFeature();
      autoStreamFeature = new AutoStreamFeature();
      ignoreFeature = new IgnoreFeature();
      defenseEstimatesFeature = new DefenseEstimatesFeature();
      territoryRouteFlowFeature = new TerritoryRouteFlowFeature();
      territoryApiFeature = new TerritoryApiFeature();
      defenseColorOverlayFeature = new DefenseColorOverlayFeature();
      worldMapHudFeature = new WorldMapHudFeature();
      inventoryCalculatorFeature = new InventoryCalculatorFeature();
      economySandboxFeature = new EconomySandboxFeature();
      guildWebhookFeature = new GuildWebhookFeature();
      newestWorldSwitchFeature = new NewestWorldSwitchFeature();
      customBindsFeature = new CustomBindsFeature();

      for (Feature feature : List.of(
         resTickFeature,
         chatEncryptionFeature,
         warTimersFeature,
         warTowerEHPFeature,
         consuTextFeature,
         shoutFilterFeature,
         viewModelTransformationFeature,
         radianceSyncFeature,
         autoStreamFeature,
         ignoreFeature,
         defenseEstimatesFeature,
         territoryRouteFlowFeature,
         territoryApiFeature,
         defenseColorOverlayFeature,
         worldMapHudFeature,
         inventoryCalculatorFeature,
         economySandboxFeature,
         guildWebhookFeature,
         newestWorldSwitchFeature,
         customBindsFeature
      )) {
         feature.runSafe("init", feature::init);
      }

      PotsmodConfig.onFeaturesInitialized();
   }

   @Generated
   private FeatureManager() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }

   @Generated
   public static ResourceTickFeature getResTickFeature() {
      return resTickFeature;
   }

   @Generated
   public static ChatEncryptionFeature getChatEncryptionFeature() {
      return chatEncryptionFeature;
   }

   @Generated
   public static WarTimersFeature getWarTimersFeature() {
      return warTimersFeature;
   }

   @Generated
   public static WarTowerEHPFeature getWarTowerEHPFeature() {
      return warTowerEHPFeature;
   }

   @Generated
   public static ConsuTextFeature getConsuTextFeature() {
      return consuTextFeature;
   }

   @Generated
   public static ShoutFilterFeature getShoutFilterFeature() {
      return shoutFilterFeature;
   }

   @Generated
   public static ViewModelTransformationFeature getViewModelTransformationFeature() {
      return viewModelTransformationFeature;
   }

   @Generated
   public static RadianceSyncFeature getRadianceSyncFeature() {
      return radianceSyncFeature;
   }

   @Generated
   public static AutoStreamFeature getAutoStreamFeature() {
      return autoStreamFeature;
   }

   @Generated
   public static IgnoreFeature getIgnoreFeature() {
      return ignoreFeature;
   }

   @Generated
   public static DefenseEstimatesFeature getDefenseEstimatesFeature() {
      return defenseEstimatesFeature;
   }

   @Generated
   public static TerritoryRouteFlowFeature getTerritoryRouteFlowFeature() {
      return territoryRouteFlowFeature;
   }

   @Generated
   public static TerritoryApiFeature getTerritoryApiFeature() {
      return territoryApiFeature;
   }

   @Generated
   public static DefenseColorOverlayFeature getDefenseColorOverlayFeature() {
      return defenseColorOverlayFeature;
   }

   @Generated
   public static WorldMapHudFeature getWorldMapHudFeature() {
      return worldMapHudFeature;
   }

   @Generated
   public static InventoryCalculatorFeature getInventoryCalculatorFeature() {
      return inventoryCalculatorFeature;
   }

   @Generated
   public static EconomySandboxFeature getEconomySandboxFeature() {
      return economySandboxFeature;
   }

   @Generated
   public static GuildWebhookFeature getGuildWebhookFeature() {
      return guildWebhookFeature;
   }

   @Generated
   public static NewestWorldSwitchFeature getNewestWorldSwitchFeature() {
      return newestWorldSwitchFeature;
   }

   @Generated
   public static CustomBindsFeature getCustomBindsFeature() {
      return customBindsFeature;
   }
}
