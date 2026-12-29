package org.pots.potsmod.config;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import lombok.Generated;
import org.pots.potsmod.config.choices.MapHighlightMode;
import org.pots.potsmod.config.choices.RadianceOverlayMode;
import org.pots.potsmod.config.choices.ServerRegionChoice;
import org.pots.potsmod.config.choices.ShoutReplacement;
import org.pots.potsmod.features.ConsuTextFeature;
import org.pots.potsmod.gui.theme.FontOption;
import org.pots.potsmod.gui.theme.ThemeOption;
import org.pots.potsmod.models.bind.CustomBindEntry;
import org.pots.potsmod.util.KeyUtil;

public class PotsmodConfigData {
   private static final String DEFAULT_RADIANCE_SYNC_WORKER_URL = "https://radiancesync.wavelink.workers.dev";
   private String apiBase = "https://api.wynncraft.com/v3/";
   private String lastNotifiedVersion = "";
   private String clickGuiTheme = ThemeOption.DEFAULT.getKey();
   private String clickGuiFont = FontOption.MINECRAFT_DEFAULT.getKey();
   private int animationTime = 1000;
   private float guiOpacity = 0.9F;
   private int customGuiBackground = 1514017;
   private int customGuiSecondary = 1119259;
   private int customGuiAccent = 4691197;
   private int guiWidth = 500;
   private int guiHeight = 350;
   private boolean pillowfarmTitle = true;
   private boolean fieldGuideRopes = true;
   private boolean classAtlasEnabled = false;
   private boolean classAtlasPlaytimeOrder = true;
   private boolean classAtlasMotion = true;
   private boolean classAtlasParticles = true;
   private boolean classAtlasHoverGrowth = true;
   private boolean barnChibiEnabled = true;
   private boolean barnChibiReducedMotion = false;
   private boolean barnChibiSpeech = true;
   private boolean barnChibiDraggable = true;
   private boolean barnDayNight = true;
   private boolean barnWeather = true;
   private boolean barnProps = true;
   private boolean mapLinkHighlights = true;
   private MapHighlightMode revampedMapClickHighlight = MapHighlightMode.TERRITORY_ONLY;
   private boolean revampedMapRetainHighlightMode;
   private int revampedMapHighlightOpacity = 50;
   private boolean mapHoverDefenseLevel = true;
   private boolean customBindsEnabled = true;
   private boolean ignoreChatTracking = true;
   private boolean ignoreBulkActions = true;
   private boolean economyShareLinks = true;
   private volatile boolean updateNotices = true;
   // Honor explicit outbound opt-outs from pre-.24 configs; no new Bridge menu switches.
   private volatile boolean guildChatOutbound = true;
   private volatile boolean inlineImagePreviews = true;
   private volatile boolean animatedChatImages = true;
   private volatile boolean relayItemImages = true;
   private int calculatorWidth = 220;
   private int calculatorBottomGap = 40;
   private boolean calculatorCopyOnEnter = true;
   private boolean calculatorShowResult = true;
   private int calculatorResultColor = 16777215;
   private int calculatorErrorColor = 16729156;
   private boolean towerShowBaseHp = false;
   private boolean towerShowDefensePercent = false;
   private int streamRetryIntervalMs = 1000;
   private boolean resourceTickOverlayEnabled = false;
   private boolean chatEncryptionFeatureEnabled = true;
   private boolean warTimersFeatureEnabled = true;
   private boolean warTowerEhpFeatureEnabled = false;
   private boolean consuTextFeatureEnabled = true;
   private boolean shoutFilterFeatureEnabled = false;
   private boolean viewModelFeatureEnabled = false;
   private boolean tacticalViewmodelEnabled = false;
   private boolean radianceSyncEnabled = false;
   private boolean territoryRouteFlowFeatureEnabled = true;
   private boolean defenseColorOverlayFeatureEnabled = true;
   private boolean customTerritoryMapEnabled = false;
   private boolean wynntilsMapResourceIcons = true;
   private float wynntilsMapResourceIconScale = 0.8F;
   private boolean customEconomyMenuEnabled = false;
   private int territoryColorMode = 0;
   private boolean worldMapHudFeatureEnabled = true;
   private boolean inventoryCalculatorEnabled = true;
   private boolean playerSizeEnabled = true;
   private boolean playerSizeFirstPersonEnabled = false;
   private float playerSize = 1.0F;
   private boolean chibiSelf = false;
   private volatile Map<String, Boolean> sharedChibiByAccount = Map.of();
   private boolean customGuildChatRoleEnabled = true;
   private String customGuildChatRoleText = "";
   private volatile boolean guildWebhooksFeatureEnabled = true;
   private volatile boolean guildBankWebhookEnabled = true;
   private boolean warLogWebhookEnabled = false;
   private String warLogWebhookUrl = "";
   private boolean warLogIncludeTeam = true;
   private String guildBankWebhookUrl = "";
   private volatile boolean economyWebhookEnabled = true;
   private String economyWebhookUrl = "";
   private String economySandboxKey = "";
   private boolean newestWorldSwitchEnabled = false;
   private ServerRegionChoice newestWorldRegion = ServerRegionChoice.ALL;
   private String newestWorldSwitchKey = "";
   private List<CustomBindEntry> customBinds = new ArrayList<>();
   private String worldMapHudToggleKey = "key.keyboard.semicolon";
   private String worldMapHudZoomInKey = "key.keyboard.equal";
   private String worldMapHudZoomOutKey = "key.keyboard.minus";
   private int worldMapHudHoldThresholdMs = 250;
   private float pointerOpacity = 1.0F;
   private float defenseOverlayOpacity = 0.4F;
   private int defenseOverlayBorderThickness = 2;
   private int defenseColorVeryLow = 43520;
   private int defenseColorLow = 5635925;
   private int defenseColorMedium = 16777045;
   private int defenseColorHigh = 16733525;
   private int defenseColorVeryHigh = 11141120;
   private int highlightColorConns = 65535;
   private int highlightColorExternals = 16711935;
   private float terrainOpacity = 0.25F;
   private float territoryOpacity = 0.6F;
   private boolean hudTerritoriesVisible = true;
   private float borderOpacity = 0.6F;
   private boolean showBorder = true;
   private float defenseTintAlpha = 0.35F;
   private Set<String> defenseOverlayEnabledGuilds = new HashSet<>();
   private boolean hqToTerritoryRouteEnabled = true;
   private int hqToTerritoryLineColor = 1668863;
   private boolean territoryToHqRouteEnabled = true;
   private int territoryToHqLineColor = 16726843;
   private float territoryRouteLineWidth = 1.5F;
   private float territoryRouteGlowStrength = 0.46F;
   private float territoryRouteLightLength = 10.0F;
   private float territoryRouteLightSpacing = 24.0F;
   private float territoryRouteLightSpeed = 28.0F;
   private ShoutReplacement shoutFilterMode = ShoutReplacement.COLLAPSE;
   private String encryptionPrefix = "@";
   private String encryptionKey = "six seven";
   private int color = 16711680;
   private int colorInside = 16777215;
   private int notQColor = 16777215;
   private int notQInsideColor = 16777215;
   private int maximumDistance = 1000;
   private int maximumTerritories = 10;
   private int territoryWarningCount = 0;
   private int maxTimeTerr = 10;
   private int warnTime = 30;
   private float idScale = 0.7F;
   private int idXOffset = 1;
   private int idYOffset = 1;
   private String consumableTextureCategory = "no_change";
   private int streamCooldown = 5000;
   private int xOffset = 0;
   private int yOffset = 0;
   private int zOffset = 0;
   private int xRotation = 0;
   private int yRotation = 0;
   private int zRotation = 0;
   private float itemScale = 1.0F;
   private boolean disableHeldBobbing = true;
   private List<String> favouritePlayers = new ArrayList<>();
   private List<String> avoidedPlayers = new ArrayList<>();
   private List<String> ignoredPlayers = new ArrayList<>();
   private boolean radianceSyncRequireWar = true;
   private int radianceSyncSelfTier = 0;
   private float radianceSyncCastPromptSeconds = 2.0F;
   private RadianceOverlayMode radianceSyncOverlayMode = RadianceOverlayMode.CAST;
   private String radianceSyncWorkerUrl = "https://radiancesync.wavelink.workers.dev";
   private boolean radianceSyncPingEnabled = false;
   private float radianceSyncPingVolume = 1.0F;
   private float radianceSyncPingPitch = 1.0F;
   private float radianceSyncOverlayScale = 1.0F;
   private int radianceSyncOverlayOffsetX = 0;
   private int radianceSyncOverlayOffsetY = -10;
   private String radianceSyncGroupKey = "";
   private int resTickOverlayOffsetX = 0;
   private int resTickOverlayOffsetY = 0;
   private float resTickOverlayScale = 1.0F;

   public String chibiMode(UUID account) {
      Boolean choice = account != null && this.sharedChibiByAccount != null ? this.sharedChibiByAccount.get(account.toString()) : null;
      return choice != null ? (choice ? "shared" : "off") : (this.chibiSelf ? "legacy" : "off");
   }

   public void chooseChibi(UUID account, String mode) {
      if (account != null && ("shared".equals(mode) || "off".equals(mode))) {
         HashMap<String, Boolean> copy = new HashMap<>(this.sharedChibiByAccount == null ? Map.of() : this.sharedChibiByAccount);
         copy.values().removeIf(Objects::isNull);
         copy.put(account.toString(), "shared".equals(mode));
         this.sharedChibiByAccount = Map.copyOf(copy);
      }
   }

   public void setWarLogWebhookUrl(String url) {
      this.warLogWebhookUrl = url == null ? "" : url.trim();
   }

   public boolean permitsLocalRelay(String type) {
      if (this.guildWebhooksFeatureEnabled && type != null) {
         return switch (type) {
            case "guild_chat" -> this.guildChatOutbound;
            case "bank_deposit", "bank_withdraw", "bank_reward" -> this.guildBankWebhookEnabled;
            case "eco" -> this.economyWebhookEnabled;
            default -> false;
         };
      } else {
         return false;
      }
   }

   public void setEncryptionPrefix(String encryptionPrefix) {
      this.encryptionPrefix = encryptionPrefix != null && !encryptionPrefix.isBlank() ? encryptionPrefix : "@";
   }

   public void setPlayerSize(float playerSize) {
      this.playerSize = Float.isFinite(playerSize) ? Math.clamp(playerSize, 0.25F, 2.0F) : 1.0F;
   }

   public void normalise() {
      this.setPlayerSize(this.playerSize);
      if (this.apiBase == null || this.apiBase.isBlank()) {
         this.apiBase = "https://api.wynncraft.com/v3/";
      }

      if (this.favouritePlayers == null) {
         this.favouritePlayers = new ArrayList<>();
      }

      if (this.avoidedPlayers == null) {
         this.avoidedPlayers = new ArrayList<>();
      }

      if (this.ignoredPlayers == null) {
         this.ignoredPlayers = new ArrayList<>();
      }

      this.clickGuiTheme = ThemeOption.resolve(this.clickGuiTheme).getKey();
      this.clickGuiFont = FontOption.resolve(this.clickGuiFont).getKey();
      if (this.shoutFilterMode == null) {
         this.shoutFilterMode = ShoutReplacement.COLLAPSE;
      }

      if (!Float.isFinite(this.defenseOverlayOpacity) || this.defenseOverlayOpacity <= 0.0F || this.defenseOverlayOpacity > 1.0F) {
         this.defenseOverlayOpacity = 0.4F;
      }

      if (this.defenseOverlayBorderThickness < 1 || this.defenseOverlayBorderThickness > 10) {
         this.defenseOverlayBorderThickness = 2;
      }

      this.defenseColorVeryLow &= 16777215;
      this.defenseColorLow &= 16777215;
      this.defenseColorMedium &= 16777215;
      this.defenseColorHigh &= 16777215;
      this.defenseColorVeryHigh &= 16777215;
      this.highlightColorConns &= 16777215;
      this.highlightColorExternals &= 16777215;
      this.calculatorWidth = this.clamp(this.calculatorWidth, 80, 320);
      this.calculatorBottomGap = this.clamp(this.calculatorBottomGap, 20, 200);
      this.calculatorResultColor &= 16777215;
      this.calculatorErrorColor &= 16777215;
      this.streamRetryIntervalMs = this.clamp(this.streamRetryIntervalMs, 1000, 10000);
      this.wynntilsMapResourceIconScale = this.clamp(this.wynntilsMapResourceIconScale, 0.5F, 2.5F);
      this.economySandboxKey = KeyUtil.normalizeKey(this.economySandboxKey, "");
      if (this.encryptionPrefix == null || this.encryptionPrefix.isBlank()) {
         this.encryptionPrefix = "@";
      }

      if (this.encryptionKey == null) {
         this.encryptionKey = "";
      }

      if (this.guildBankWebhookUrl == null) {
         this.guildBankWebhookUrl = "";
      }

      if (this.economyWebhookUrl == null) {
         this.economyWebhookUrl = "";
      }

      this.animationTime = this.clamp(this.animationTime, 100, 2000);
      this.guiOpacity = this.clamp(this.guiOpacity, 0.1F, 1.0F);
      this.customGuiBackground &= 16777215;
      this.customGuiSecondary &= 16777215;
      this.customGuiAccent &= 16777215;
      this.guiWidth = this.clamp(this.guiWidth, 320, 1000);
      this.guiHeight = this.clamp(this.guiHeight, 260, 800);
      this.color &= 16777215;
      this.colorInside &= 16777215;
      this.notQColor &= 16777215;
      this.notQInsideColor &= 16777215;
      this.maximumDistance = this.clamp(this.maximumDistance, 50, 5000);
      this.maximumTerritories = this.clamp(this.maximumTerritories, 1, 30);
      this.territoryWarningCount = this.clamp(this.territoryWarningCount, 0, 10);
      this.maxTimeTerr = this.clamp(this.maxTimeTerr, 1, 10);
      this.warnTime = this.clamp(this.warnTime, 10, 120);
      this.hqToTerritoryLineColor &= 16777215;
      this.territoryToHqLineColor &= 16777215;
      this.territoryRouteLineWidth = this.clamp(this.territoryRouteLineWidth, 0.5F, 4.0F);
      this.territoryRouteGlowStrength = this.clamp(this.territoryRouteGlowStrength, 0.0F, 1.0F);
      this.territoryRouteLightLength = this.clamp(this.territoryRouteLightLength, 1.0F, 32.0F);
      this.territoryRouteLightSpacing = this.clamp(this.territoryRouteLightSpacing, 8.0F, 80.0F);
      this.territoryRouteLightSpeed = this.clamp(this.territoryRouteLightSpeed, 0.0F, 100.0F);
      this.idScale = this.clamp(this.idScale, 0.25F, 2.5F);
      this.idXOffset = this.clamp(this.idXOffset, -16, 16);
      this.idYOffset = this.clamp(this.idYOffset, -16, 16);
      this.consumableTextureCategory = ConsuTextFeature.resolveTextureCategory(this.consumableTextureCategory);
      this.streamCooldown = this.clamp(this.streamCooldown, 100, 10000);
      this.xOffset = this.clamp(this.xOffset, -150, 150);
      this.yOffset = this.clamp(this.yOffset, -150, 150);
      this.zOffset = this.clamp(this.zOffset, -150, 50);
      this.xRotation = this.clamp(this.xRotation, -180, 180);
      this.yRotation = this.clamp(this.yRotation, -180, 180);
      this.zRotation = this.clamp(this.zRotation, -180, 180);
      this.itemScale = this.clamp(this.itemScale, 0.1F, 3.0F);
      if (this.radianceSyncOverlayMode == null) {
         this.radianceSyncOverlayMode = RadianceOverlayMode.CAST;
      }

      this.radianceSyncSelfTier = this.clamp(this.radianceSyncSelfTier, 0, 3);
      this.radianceSyncCastPromptSeconds = this.clamp(this.radianceSyncCastPromptSeconds, 0.5F, 10.0F);
      this.radianceSyncPingVolume = this.clamp(this.radianceSyncPingVolume, 0.1F, 2.0F);
      this.radianceSyncPingPitch = this.clamp(this.radianceSyncPingPitch, 0.5F, 2.0F);
      this.radianceSyncOverlayScale = this.clamp(this.radianceSyncOverlayScale, 0.5F, 3.0F);
      this.radianceSyncOverlayOffsetX = this.clamp(this.radianceSyncOverlayOffsetX, -2000, 2000);
      this.radianceSyncOverlayOffsetY = this.clamp(this.radianceSyncOverlayOffsetY, -2000, 2000);
      if (this.radianceSyncGroupKey == null) {
         this.radianceSyncGroupKey = "";
      }

      this.radianceSyncWorkerUrl = this.normaliseRadianceWorkerUrl(this.radianceSyncWorkerUrl);
      this.resTickOverlayScale = this.clamp(this.resTickOverlayScale, 0.5F, 3.0F);
      this.resTickOverlayOffsetX = this.clamp(this.resTickOverlayOffsetX, -2000, 2000);
      this.resTickOverlayOffsetY = this.clamp(this.resTickOverlayOffsetY, -2000, 2000);
      this.newestWorldSwitchKey = KeyUtil.normalizeKey(this.newestWorldSwitchKey, "");
      if (this.newestWorldRegion == null) {
         this.newestWorldRegion = ServerRegionChoice.ALL;
      }

      this.worldMapHudToggleKey = KeyUtil.normalizeKey(this.worldMapHudToggleKey, "key.keyboard.semicolon");
      this.worldMapHudZoomInKey = KeyUtil.normalizeKey(this.worldMapHudZoomInKey, "key.keyboard.equal");
      this.worldMapHudZoomOutKey = KeyUtil.normalizeKey(this.worldMapHudZoomOutKey, "key.keyboard.minus");
      this.worldMapHudHoldThresholdMs = this.clamp(this.worldMapHudHoldThresholdMs, 50, 2000);
      this.pointerOpacity = this.clamp(this.pointerOpacity, 0.05F, 1.0F);
      this.terrainOpacity = this.clamp(this.terrainOpacity, 0.05F, 1.0F);
      this.territoryOpacity = this.clamp(this.territoryOpacity, 0.05F, 1.0F);
      this.borderOpacity = this.clamp(this.borderOpacity, 0.05F, 1.0F);
      this.defenseTintAlpha = this.clamp(this.defenseTintAlpha, 0.05F, 1.0F);
      if (this.defenseOverlayEnabledGuilds == null) {
         this.defenseOverlayEnabledGuilds = new HashSet<>();
      }

      if (this.customBinds == null) {
         this.customBinds = new ArrayList<>();
      }

      this.customBinds = new ArrayList<>(this.customBinds);
      this.customBinds.removeIf(Objects::isNull);

      for (CustomBindEntry bind : this.customBinds) {
         if (bind.getId() == null || bind.getId().isBlank()) {
            bind.setId(UUID.randomUUID().toString());
         }

         if (bind.getName() == null) {
            bind.setName("Custom Bind");
         }

         if (bind.getCommand() == null) {
            bind.setCommand("");
         }

         bind.setKey(KeyUtil.normalizeKey(bind.getKey(), ""));
      }

      if (this.customBinds.size() > 50) {
         this.customBinds = new ArrayList<>(this.customBinds.subList(0, 50));
      }
   }

   public Set<String> getDefenseOverlayEnabledGuilds() {
      if (this.defenseOverlayEnabledGuilds == null) {
         this.defenseOverlayEnabledGuilds = new HashSet<>();
      }

      return this.defenseOverlayEnabledGuilds;
   }

   public List<CustomBindEntry> getCustomBinds() {
      if (this.customBinds == null) {
         this.customBinds = new ArrayList<>();
      }

      return this.customBinds;
   }

   private int clamp(int value, int min, int max) {
      return Math.clamp((long)value, min, max);
   }

   private float clamp(float value, float min, float max) {
      return !Float.isFinite(value) ? min : Math.clamp(value, min, max);
   }

   private String normaliseRadianceWorkerUrl(String workerUrl) {
      if (workerUrl != null && !workerUrl.isBlank()) {
         try {
            String trimmed = workerUrl.trim();
            URI uri = URI.create(trimmed);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (host != null && ("https".equalsIgnoreCase(scheme) || "wss".equalsIgnoreCase(scheme))) {
               return trimmed;
            }
         } catch (Exception var6) {
         }

         return "https://radiancesync.wavelink.workers.dev";
      } else {
         return "https://radiancesync.wavelink.workers.dev";
      }
   }

   @Generated
   public String getApiBase() {
      return this.apiBase;
   }

   @Generated
   public String getLastNotifiedVersion() {
      return this.lastNotifiedVersion;
   }

   @Generated
   public String getClickGuiTheme() {
      return this.clickGuiTheme;
   }

   @Generated
   public String getClickGuiFont() {
      return this.clickGuiFont;
   }

   @Generated
   public int getAnimationTime() {
      return this.animationTime;
   }

   @Generated
   public float getGuiOpacity() {
      return this.guiOpacity;
   }

   @Generated
   public int getCustomGuiBackground() {
      return this.customGuiBackground;
   }

   @Generated
   public int getCustomGuiSecondary() {
      return this.customGuiSecondary;
   }

   @Generated
   public int getCustomGuiAccent() {
      return this.customGuiAccent;
   }

   @Generated
   public int getGuiWidth() {
      return this.guiWidth;
   }

   @Generated
   public int getGuiHeight() {
      return this.guiHeight;
   }

   @Generated
   public boolean isPillowfarmTitle() {
      return this.pillowfarmTitle;
   }

   @Generated
   public boolean isFieldGuideRopes() {
      return this.fieldGuideRopes;
   }

   public boolean isClassAtlasEnabled() { return this.classAtlasEnabled; }
   public boolean isClassAtlasPlaytimeOrder() { return this.classAtlasPlaytimeOrder; }
   public boolean isClassAtlasMotion() { return this.classAtlasMotion; }
   public boolean isClassAtlasParticles() { return this.classAtlasParticles; }
   public boolean isClassAtlasHoverGrowth() { return this.classAtlasHoverGrowth; }

   public void setClassAtlasEnabled(boolean value) { this.classAtlasEnabled = value; }
   public void setClassAtlasPlaytimeOrder(boolean value) { this.classAtlasPlaytimeOrder = value; }
   public void setClassAtlasMotion(boolean value) { this.classAtlasMotion = value; }
   public void setClassAtlasParticles(boolean value) { this.classAtlasParticles = value; }
   public void setClassAtlasHoverGrowth(boolean value) { this.classAtlasHoverGrowth = value; }

   @Generated
   public boolean isBarnChibiEnabled() {
      return this.barnChibiEnabled;
   }

   @Generated
   public boolean isBarnChibiReducedMotion() {
      return this.barnChibiReducedMotion;
   }

   @Generated
   public boolean isBarnChibiSpeech() {
      return this.barnChibiSpeech;
   }

   @Generated
   public boolean isBarnChibiDraggable() {
      return this.barnChibiDraggable;
   }

   @Generated
   public boolean isBarnDayNight() {
      return this.barnDayNight;
   }

   @Generated
   public boolean isBarnWeather() {
      return this.barnWeather;
   }

   @Generated
   public boolean isBarnProps() {
      return this.barnProps;
   }

   @Generated
   public boolean isMapLinkHighlights() {
      return this.mapLinkHighlights;
   }

   @Generated
   public boolean isMapHoverDefenseLevel() {
      return this.mapHoverDefenseLevel;
   }

   @Generated
   public boolean isCustomBindsEnabled() {
      return this.customBindsEnabled;
   }

   @Generated
   public boolean isIgnoreChatTracking() {
      return this.ignoreChatTracking;
   }

   @Generated
   public boolean isIgnoreBulkActions() {
      return this.ignoreBulkActions;
   }

   @Generated
   public boolean isEconomyShareLinks() {
      return this.economyShareLinks;
   }

   @Generated
   public boolean isUpdateNotices() {
      return this.updateNotices;
   }

   @Generated
   public boolean isGuildChatOutbound() {
      return this.guildChatOutbound;
   }

   @Generated
   public boolean isInlineImagePreviews() {
      return this.inlineImagePreviews;
   }

   @Generated
   public boolean isAnimatedChatImages() {
      return this.animatedChatImages;
   }

   @Generated
   public boolean isRelayItemImages() {
      return this.relayItemImages;
   }

   @Generated
   public int getCalculatorWidth() {
      return this.calculatorWidth;
   }

   @Generated
   public int getCalculatorBottomGap() {
      return this.calculatorBottomGap;
   }

   @Generated
   public boolean isCalculatorCopyOnEnter() {
      return this.calculatorCopyOnEnter;
   }

   @Generated
   public boolean isCalculatorShowResult() {
      return this.calculatorShowResult;
   }

   @Generated
   public int getCalculatorResultColor() {
      return this.calculatorResultColor;
   }

   @Generated
   public int getCalculatorErrorColor() {
      return this.calculatorErrorColor;
   }

   @Generated
   public boolean isTowerShowBaseHp() {
      return this.towerShowBaseHp;
   }

   @Generated
   public boolean isTowerShowDefensePercent() {
      return this.towerShowDefensePercent;
   }

   @Generated
   public int getStreamRetryIntervalMs() {
      return this.streamRetryIntervalMs;
   }

   @Generated
   public boolean isResourceTickOverlayEnabled() {
      return this.resourceTickOverlayEnabled;
   }

   @Generated
   public boolean isChatEncryptionFeatureEnabled() {
      return this.chatEncryptionFeatureEnabled;
   }

   @Generated
   public boolean isWarTimersFeatureEnabled() {
      return this.warTimersFeatureEnabled;
   }

   @Generated
   public boolean isWarTowerEhpFeatureEnabled() {
      return this.warTowerEhpFeatureEnabled;
   }

   @Generated
   public boolean isConsuTextFeatureEnabled() {
      return this.consuTextFeatureEnabled;
   }

   @Generated
   public boolean isShoutFilterFeatureEnabled() {
      return this.shoutFilterFeatureEnabled;
   }

   @Generated
   public boolean isViewModelFeatureEnabled() {
      return this.viewModelFeatureEnabled;
   }

   @Generated
   public boolean isRadianceSyncEnabled() {
      return this.radianceSyncEnabled;
   }

   @Generated
   public boolean isTerritoryRouteFlowFeatureEnabled() {
      return this.territoryRouteFlowFeatureEnabled;
   }

   @Generated
   public boolean isDefenseColorOverlayFeatureEnabled() {
      return this.defenseColorOverlayFeatureEnabled;
   }

   @Generated
   public MapHighlightMode getRevampedMapClickHighlight() {
      return this.revampedMapClickHighlight == null ? MapHighlightMode.TERRITORY_ONLY : this.revampedMapClickHighlight;
   }

   public void setRevampedMapClickHighlight(MapHighlightMode value) { this.revampedMapClickHighlight = value; }
   public boolean isRevampedMapRetainHighlightMode() { return this.revampedMapRetainHighlightMode; }
   public void setRevampedMapRetainHighlightMode(boolean value) { this.revampedMapRetainHighlightMode = value; }
   public int getRevampedMapHighlightOpacity() { return Math.clamp(this.revampedMapHighlightOpacity, 0, 100); }
   public void setRevampedMapHighlightOpacity(int value) { this.revampedMapHighlightOpacity = Math.clamp(value, 0, 100); }

   public boolean isCustomTerritoryMapEnabled() {
      return this.customTerritoryMapEnabled;
   }

   @Generated
   public boolean isWynntilsMapResourceIcons() {
      return this.wynntilsMapResourceIcons;
   }

   @Generated
   public float getWynntilsMapResourceIconScale() {
      return this.wynntilsMapResourceIconScale;
   }

   @Generated
   public boolean isCustomEconomyMenuEnabled() {
      return this.customEconomyMenuEnabled;
   }

   @Generated
   public int getTerritoryColorMode() {
      return this.territoryColorMode;
   }

   @Generated
   public boolean isWorldMapHudFeatureEnabled() {
      return this.worldMapHudFeatureEnabled;
   }

   @Generated
   public boolean isInventoryCalculatorEnabled() {
      return this.inventoryCalculatorEnabled;
   }

   @Generated
   public boolean isPlayerSizeEnabled() {
      return this.playerSizeEnabled;
   }

   @Generated
   public boolean isPlayerSizeFirstPersonEnabled() {
      return this.playerSizeFirstPersonEnabled;
   }

   @Generated
   public float getPlayerSize() {
      return this.playerSize;
   }

   @Generated
   public boolean isChibiSelf() {
      return this.chibiSelf;
   }

   @Generated
   public Map<String, Boolean> getSharedChibiByAccount() {
      return this.sharedChibiByAccount;
   }

   @Generated
   public boolean isCustomGuildChatRoleEnabled() {
      return this.customGuildChatRoleEnabled;
   }

   @Generated
   public String getCustomGuildChatRoleText() {
      return this.customGuildChatRoleText;
   }

   @Generated
   public boolean isGuildWebhooksFeatureEnabled() {
      return this.guildWebhooksFeatureEnabled;
   }

   @Generated
   public boolean isGuildBankWebhookEnabled() {
      return this.guildBankWebhookEnabled;
   }

   @Generated
   public boolean isWarLogWebhookEnabled() {
      return this.warLogWebhookEnabled;
   }

   @Generated
   public String getWarLogWebhookUrl() {
      return this.warLogWebhookUrl;
   }

   @Generated
   public boolean isWarLogIncludeTeam() {
      return this.warLogIncludeTeam;
   }

   @Generated
   public String getGuildBankWebhookUrl() {
      return this.guildBankWebhookUrl;
   }

   @Generated
   public boolean isEconomyWebhookEnabled() {
      return this.economyWebhookEnabled;
   }

   @Generated
   public String getEconomyWebhookUrl() {
      return this.economyWebhookUrl;
   }

   @Generated
   public String getEconomySandboxKey() {
      return this.economySandboxKey;
   }

   @Generated
   public boolean isNewestWorldSwitchEnabled() {
      return this.newestWorldSwitchEnabled;
   }

   @Generated
   public ServerRegionChoice getNewestWorldRegion() {
      return this.newestWorldRegion;
   }

   @Generated
   public String getNewestWorldSwitchKey() {
      return this.newestWorldSwitchKey;
   }

   @Generated
   public String getWorldMapHudToggleKey() {
      return this.worldMapHudToggleKey;
   }

   @Generated
   public String getWorldMapHudZoomInKey() {
      return this.worldMapHudZoomInKey;
   }

   @Generated
   public String getWorldMapHudZoomOutKey() {
      return this.worldMapHudZoomOutKey;
   }

   @Generated
   public int getWorldMapHudHoldThresholdMs() {
      return this.worldMapHudHoldThresholdMs;
   }

   @Generated
   public float getPointerOpacity() {
      return this.pointerOpacity;
   }

   @Generated
   public float getDefenseOverlayOpacity() {
      return this.defenseOverlayOpacity;
   }

   @Generated
   public int getDefenseOverlayBorderThickness() {
      return this.defenseOverlayBorderThickness;
   }

   @Generated
   public int getDefenseColorVeryLow() {
      return this.defenseColorVeryLow;
   }

   @Generated
   public int getDefenseColorLow() {
      return this.defenseColorLow;
   }

   @Generated
   public int getDefenseColorMedium() {
      return this.defenseColorMedium;
   }

   @Generated
   public int getDefenseColorHigh() {
      return this.defenseColorHigh;
   }

   @Generated
   public int getDefenseColorVeryHigh() {
      return this.defenseColorVeryHigh;
   }

   @Generated
   public int getHighlightColorConns() {
      return this.highlightColorConns;
   }

   @Generated
   public int getHighlightColorExternals() {
      return this.highlightColorExternals;
   }

   @Generated
   public float getTerrainOpacity() {
      return this.terrainOpacity;
   }

   @Generated
   public float getTerritoryOpacity() {
      return this.territoryOpacity;
   }

   @Generated
   public boolean isHudTerritoriesVisible() {
      return this.hudTerritoriesVisible;
   }

   @Generated
   public float getBorderOpacity() {
      return this.borderOpacity;
   }

   @Generated
   public boolean isShowBorder() {
      return this.showBorder;
   }

   @Generated
   public float getDefenseTintAlpha() {
      return this.defenseTintAlpha;
   }

   @Generated
   public boolean isHqToTerritoryRouteEnabled() {
      return this.hqToTerritoryRouteEnabled;
   }

   @Generated
   public int getHqToTerritoryLineColor() {
      return this.hqToTerritoryLineColor;
   }

   @Generated
   public boolean isTerritoryToHqRouteEnabled() {
      return this.territoryToHqRouteEnabled;
   }

   @Generated
   public int getTerritoryToHqLineColor() {
      return this.territoryToHqLineColor;
   }

   @Generated
   public float getTerritoryRouteLineWidth() {
      return this.territoryRouteLineWidth;
   }

   @Generated
   public float getTerritoryRouteGlowStrength() {
      return this.territoryRouteGlowStrength;
   }

   @Generated
   public float getTerritoryRouteLightLength() {
      return this.territoryRouteLightLength;
   }

   @Generated
   public float getTerritoryRouteLightSpacing() {
      return this.territoryRouteLightSpacing;
   }

   @Generated
   public float getTerritoryRouteLightSpeed() {
      return this.territoryRouteLightSpeed;
   }

   @Generated
   public ShoutReplacement getShoutFilterMode() {
      return this.shoutFilterMode;
   }

   @Generated
   public String getEncryptionPrefix() {
      return this.encryptionPrefix;
   }

   @Generated
   public String getEncryptionKey() {
      return this.encryptionKey;
   }

   @Generated
   public int getColor() {
      return this.color;
   }

   @Generated
   public int getColorInside() {
      return this.colorInside;
   }

   @Generated
   public int getNotQColor() {
      return this.notQColor;
   }

   @Generated
   public int getNotQInsideColor() {
      return this.notQInsideColor;
   }

   @Generated
   public int getMaximumDistance() {
      return this.maximumDistance;
   }

   @Generated
   public int getMaximumTerritories() {
      return this.maximumTerritories;
   }

   @Generated
   public int getTerritoryWarningCount() {
      return this.territoryWarningCount;
   }

   @Generated
   public int getMaxTimeTerr() {
      return this.maxTimeTerr;
   }

   @Generated
   public int getWarnTime() {
      return this.warnTime;
   }

   @Generated
   public float getIdScale() {
      return this.idScale;
   }

   @Generated
   public int getIdXOffset() {
      return this.idXOffset;
   }

   @Generated
   public int getIdYOffset() {
      return this.idYOffset;
   }

   @Generated
   public String getConsumableTextureCategory() {
      return this.consumableTextureCategory;
   }

   @Generated
   public int getStreamCooldown() {
      return this.streamCooldown;
   }

   @Generated
   public int getXOffset() {
      return this.xOffset;
   }

   @Generated
   public int getYOffset() {
      return this.yOffset;
   }

   @Generated
   public int getZOffset() {
      return this.zOffset;
   }

   @Generated
   public int getXRotation() {
      return this.xRotation;
   }

   @Generated
   public int getYRotation() {
      return this.yRotation;
   }

   @Generated
   public int getZRotation() {
      return this.zRotation;
   }

   @Generated
   public float getItemScale() {
      return this.itemScale;
   }

   @Generated
   public boolean isDisableHeldBobbing() {
      return this.disableHeldBobbing;
   }

   @Generated
   public List<String> getFavouritePlayers() {
      return this.favouritePlayers;
   }

   @Generated
   public List<String> getAvoidedPlayers() {
      return this.avoidedPlayers;
   }

   @Generated
   public List<String> getIgnoredPlayers() {
      return this.ignoredPlayers;
   }

   @Generated
   public boolean isRadianceSyncRequireWar() {
      return this.radianceSyncRequireWar;
   }

   @Generated
   public int getRadianceSyncSelfTier() {
      return this.radianceSyncSelfTier;
   }

   @Generated
   public float getRadianceSyncCastPromptSeconds() {
      return this.radianceSyncCastPromptSeconds;
   }

   @Generated
   public RadianceOverlayMode getRadianceSyncOverlayMode() {
      return this.radianceSyncOverlayMode;
   }

   @Generated
   public String getRadianceSyncWorkerUrl() {
      return this.radianceSyncWorkerUrl;
   }

   @Generated
   public boolean isRadianceSyncPingEnabled() {
      return this.radianceSyncPingEnabled;
   }

   @Generated
   public float getRadianceSyncPingVolume() {
      return this.radianceSyncPingVolume;
   }

   @Generated
   public float getRadianceSyncPingPitch() {
      return this.radianceSyncPingPitch;
   }

   @Generated
   public float getRadianceSyncOverlayScale() {
      return this.radianceSyncOverlayScale;
   }

   @Generated
   public int getRadianceSyncOverlayOffsetX() {
      return this.radianceSyncOverlayOffsetX;
   }

   @Generated
   public int getRadianceSyncOverlayOffsetY() {
      return this.radianceSyncOverlayOffsetY;
   }

   @Generated
   public String getRadianceSyncGroupKey() {
      return this.radianceSyncGroupKey;
   }

   @Generated
   public int getResTickOverlayOffsetX() {
      return this.resTickOverlayOffsetX;
   }

   @Generated
   public int getResTickOverlayOffsetY() {
      return this.resTickOverlayOffsetY;
   }

   @Generated
   public float getResTickOverlayScale() {
      return this.resTickOverlayScale;
   }

   @Generated
   public void setApiBase(String apiBase) {
      this.apiBase = apiBase;
   }

   @Generated
   public void setLastNotifiedVersion(String lastNotifiedVersion) {
      this.lastNotifiedVersion = lastNotifiedVersion;
   }

   @Generated
   public void setClickGuiTheme(String clickGuiTheme) {
      this.clickGuiTheme = clickGuiTheme;
   }

   @Generated
   public void setClickGuiFont(String clickGuiFont) {
      this.clickGuiFont = clickGuiFont;
   }

   @Generated
   public void setAnimationTime(int animationTime) {
      this.animationTime = animationTime;
   }

   @Generated
   public void setGuiOpacity(float guiOpacity) {
      this.guiOpacity = guiOpacity;
   }

   @Generated
   public void setCustomGuiBackground(int customGuiBackground) {
      this.customGuiBackground = customGuiBackground;
   }

   @Generated
   public void setCustomGuiSecondary(int customGuiSecondary) {
      this.customGuiSecondary = customGuiSecondary;
   }

   @Generated
   public void setCustomGuiAccent(int customGuiAccent) {
      this.customGuiAccent = customGuiAccent;
   }

   @Generated
   public void setGuiWidth(int guiWidth) {
      this.guiWidth = guiWidth;
   }

   @Generated
   public void setGuiHeight(int guiHeight) {
      this.guiHeight = guiHeight;
   }

   @Generated
   public void setPillowfarmTitle(boolean pillowfarmTitle) {
      this.pillowfarmTitle = pillowfarmTitle;
   }

   @Generated
   public void setFieldGuideRopes(boolean fieldGuideRopes) {
      this.fieldGuideRopes = fieldGuideRopes;
   }

   @Generated
   public void setBarnChibiEnabled(boolean barnChibiEnabled) {
      this.barnChibiEnabled = barnChibiEnabled;
   }

   @Generated
   public void setBarnChibiReducedMotion(boolean barnChibiReducedMotion) {
      this.barnChibiReducedMotion = barnChibiReducedMotion;
   }

   @Generated
   public void setBarnChibiSpeech(boolean barnChibiSpeech) {
      this.barnChibiSpeech = barnChibiSpeech;
   }

   @Generated
   public void setBarnChibiDraggable(boolean barnChibiDraggable) {
      this.barnChibiDraggable = barnChibiDraggable;
   }

   @Generated
   public void setBarnDayNight(boolean barnDayNight) {
      this.barnDayNight = barnDayNight;
   }

   @Generated
   public void setBarnWeather(boolean barnWeather) {
      this.barnWeather = barnWeather;
   }

   @Generated
   public void setBarnProps(boolean barnProps) {
      this.barnProps = barnProps;
   }

   @Generated
   public void setMapLinkHighlights(boolean mapLinkHighlights) {
      this.mapLinkHighlights = mapLinkHighlights;
   }

   @Generated
   public void setMapHoverDefenseLevel(boolean mapHoverDefenseLevel) {
      this.mapHoverDefenseLevel = mapHoverDefenseLevel;
   }

   @Generated
   public void setCustomBindsEnabled(boolean customBindsEnabled) {
      this.customBindsEnabled = customBindsEnabled;
   }

   @Generated
   public void setIgnoreChatTracking(boolean ignoreChatTracking) {
      this.ignoreChatTracking = ignoreChatTracking;
   }

   @Generated
   public void setIgnoreBulkActions(boolean ignoreBulkActions) {
      this.ignoreBulkActions = ignoreBulkActions;
   }

   @Generated
   public void setEconomyShareLinks(boolean economyShareLinks) {
      this.economyShareLinks = economyShareLinks;
   }

   @Generated
   public void setUpdateNotices(boolean updateNotices) {
      this.updateNotices = updateNotices;
   }

   @Generated
   public void setGuildChatOutbound(boolean guildChatOutbound) {
      this.guildChatOutbound = guildChatOutbound;
   }

   @Generated
   public void setInlineImagePreviews(boolean inlineImagePreviews) {
      this.inlineImagePreviews = inlineImagePreviews;
   }

   @Generated
   public void setAnimatedChatImages(boolean animatedChatImages) {
      this.animatedChatImages = animatedChatImages;
   }

   @Generated
   public void setRelayItemImages(boolean relayItemImages) {
      this.relayItemImages = relayItemImages;
   }

   @Generated
   public void setCalculatorWidth(int calculatorWidth) {
      this.calculatorWidth = calculatorWidth;
   }

   @Generated
   public void setCalculatorBottomGap(int calculatorBottomGap) {
      this.calculatorBottomGap = calculatorBottomGap;
   }

   @Generated
   public void setCalculatorCopyOnEnter(boolean calculatorCopyOnEnter) {
      this.calculatorCopyOnEnter = calculatorCopyOnEnter;
   }

   @Generated
   public void setCalculatorShowResult(boolean calculatorShowResult) {
      this.calculatorShowResult = calculatorShowResult;
   }

   @Generated
   public void setCalculatorResultColor(int calculatorResultColor) {
      this.calculatorResultColor = calculatorResultColor;
   }

   @Generated
   public void setCalculatorErrorColor(int calculatorErrorColor) {
      this.calculatorErrorColor = calculatorErrorColor;
   }

   @Generated
   public void setTowerShowBaseHp(boolean towerShowBaseHp) {
      this.towerShowBaseHp = towerShowBaseHp;
   }

   @Generated
   public void setTowerShowDefensePercent(boolean towerShowDefensePercent) {
      this.towerShowDefensePercent = towerShowDefensePercent;
   }

   @Generated
   public void setStreamRetryIntervalMs(int streamRetryIntervalMs) {
      this.streamRetryIntervalMs = streamRetryIntervalMs;
   }

   @Generated
   public void setResourceTickOverlayEnabled(boolean resourceTickOverlayEnabled) {
      this.resourceTickOverlayEnabled = resourceTickOverlayEnabled;
   }

   @Generated
   public void setChatEncryptionFeatureEnabled(boolean chatEncryptionFeatureEnabled) {
      this.chatEncryptionFeatureEnabled = chatEncryptionFeatureEnabled;
   }

   @Generated
   public void setWarTimersFeatureEnabled(boolean warTimersFeatureEnabled) {
      this.warTimersFeatureEnabled = warTimersFeatureEnabled;
   }

   @Generated
   public void setWarTowerEhpFeatureEnabled(boolean warTowerEhpFeatureEnabled) {
      this.warTowerEhpFeatureEnabled = warTowerEhpFeatureEnabled;
   }

   @Generated
   public void setConsuTextFeatureEnabled(boolean consuTextFeatureEnabled) {
      this.consuTextFeatureEnabled = consuTextFeatureEnabled;
   }

   @Generated
   public void setShoutFilterFeatureEnabled(boolean shoutFilterFeatureEnabled) {
      this.shoutFilterFeatureEnabled = shoutFilterFeatureEnabled;
   }

   @Generated
   public void setViewModelFeatureEnabled(boolean viewModelFeatureEnabled) {
      this.viewModelFeatureEnabled = viewModelFeatureEnabled;
   }

   @Generated
   public void setRadianceSyncEnabled(boolean radianceSyncEnabled) {
      this.radianceSyncEnabled = radianceSyncEnabled;
   }

   @Generated
   public void setTerritoryRouteFlowFeatureEnabled(boolean territoryRouteFlowFeatureEnabled) {
      this.territoryRouteFlowFeatureEnabled = territoryRouteFlowFeatureEnabled;
   }

   @Generated
   public void setDefenseColorOverlayFeatureEnabled(boolean defenseColorOverlayFeatureEnabled) {
      this.defenseColorOverlayFeatureEnabled = defenseColorOverlayFeatureEnabled;
   }

   @Generated
   public void setCustomTerritoryMapEnabled(boolean customTerritoryMapEnabled) {
      this.customTerritoryMapEnabled = customTerritoryMapEnabled;
   }

   @Generated
   public void setWynntilsMapResourceIcons(boolean wynntilsMapResourceIcons) {
      this.wynntilsMapResourceIcons = wynntilsMapResourceIcons;
   }

   @Generated
   public void setWynntilsMapResourceIconScale(float wynntilsMapResourceIconScale) {
      this.wynntilsMapResourceIconScale = wynntilsMapResourceIconScale;
   }

   @Generated
   public void setCustomEconomyMenuEnabled(boolean customEconomyMenuEnabled) {
      this.customEconomyMenuEnabled = customEconomyMenuEnabled;
   }

   @Generated
   public void setTerritoryColorMode(int territoryColorMode) {
      this.territoryColorMode = territoryColorMode;
   }

   @Generated
   public void setWorldMapHudFeatureEnabled(boolean worldMapHudFeatureEnabled) {
      this.worldMapHudFeatureEnabled = worldMapHudFeatureEnabled;
   }

   @Generated
   public void setInventoryCalculatorEnabled(boolean inventoryCalculatorEnabled) {
      this.inventoryCalculatorEnabled = inventoryCalculatorEnabled;
   }

   @Generated
   public void setPlayerSizeEnabled(boolean playerSizeEnabled) {
      this.playerSizeEnabled = playerSizeEnabled;
   }

   @Generated
   public void setPlayerSizeFirstPersonEnabled(boolean playerSizeFirstPersonEnabled) {
      this.playerSizeFirstPersonEnabled = playerSizeFirstPersonEnabled;
   }

   @Generated
   public void setChibiSelf(boolean chibiSelf) {
      this.chibiSelf = chibiSelf;
   }

   @Generated
   public void setSharedChibiByAccount(Map<String, Boolean> sharedChibiByAccount) {
      this.sharedChibiByAccount = sharedChibiByAccount;
   }

   @Generated
   public void setCustomGuildChatRoleEnabled(boolean customGuildChatRoleEnabled) {
      this.customGuildChatRoleEnabled = customGuildChatRoleEnabled;
   }

   @Generated
   public void setCustomGuildChatRoleText(String customGuildChatRoleText) {
      this.customGuildChatRoleText = customGuildChatRoleText;
   }

   @Generated
   public void setGuildWebhooksFeatureEnabled(boolean guildWebhooksFeatureEnabled) {
      this.guildWebhooksFeatureEnabled = guildWebhooksFeatureEnabled;
   }

   @Generated
   public void setGuildBankWebhookEnabled(boolean guildBankWebhookEnabled) {
      this.guildBankWebhookEnabled = guildBankWebhookEnabled;
   }

   @Generated
   public void setWarLogWebhookEnabled(boolean warLogWebhookEnabled) {
      this.warLogWebhookEnabled = warLogWebhookEnabled;
   }

   @Generated
   public void setWarLogIncludeTeam(boolean warLogIncludeTeam) {
      this.warLogIncludeTeam = warLogIncludeTeam;
   }

   @Generated
   public void setGuildBankWebhookUrl(String guildBankWebhookUrl) {
      this.guildBankWebhookUrl = guildBankWebhookUrl;
   }

   @Generated
   public void setEconomyWebhookEnabled(boolean economyWebhookEnabled) {
      this.economyWebhookEnabled = economyWebhookEnabled;
   }

   @Generated
   public void setEconomyWebhookUrl(String economyWebhookUrl) {
      this.economyWebhookUrl = economyWebhookUrl;
   }

   @Generated
   public void setEconomySandboxKey(String economySandboxKey) {
      this.economySandboxKey = economySandboxKey;
   }

   @Generated
   public void setNewestWorldSwitchEnabled(boolean newestWorldSwitchEnabled) {
      this.newestWorldSwitchEnabled = newestWorldSwitchEnabled;
   }

   @Generated
   public void setNewestWorldRegion(ServerRegionChoice newestWorldRegion) {
      this.newestWorldRegion = newestWorldRegion;
   }

   @Generated
   public void setNewestWorldSwitchKey(String newestWorldSwitchKey) {
      this.newestWorldSwitchKey = newestWorldSwitchKey;
   }

   @Generated
   public void setCustomBinds(List<CustomBindEntry> customBinds) {
      this.customBinds = customBinds;
   }

   @Generated
   public void setWorldMapHudToggleKey(String worldMapHudToggleKey) {
      this.worldMapHudToggleKey = worldMapHudToggleKey;
   }

   @Generated
   public void setWorldMapHudZoomInKey(String worldMapHudZoomInKey) {
      this.worldMapHudZoomInKey = worldMapHudZoomInKey;
   }

   @Generated
   public void setWorldMapHudZoomOutKey(String worldMapHudZoomOutKey) {
      this.worldMapHudZoomOutKey = worldMapHudZoomOutKey;
   }

   @Generated
   public void setWorldMapHudHoldThresholdMs(int worldMapHudHoldThresholdMs) {
      this.worldMapHudHoldThresholdMs = worldMapHudHoldThresholdMs;
   }

   @Generated
   public void setPointerOpacity(float pointerOpacity) {
      this.pointerOpacity = pointerOpacity;
   }

   @Generated
   public void setDefenseOverlayOpacity(float defenseOverlayOpacity) {
      this.defenseOverlayOpacity = defenseOverlayOpacity;
   }

   @Generated
   public void setDefenseOverlayBorderThickness(int defenseOverlayBorderThickness) {
      this.defenseOverlayBorderThickness = defenseOverlayBorderThickness;
   }

   @Generated
   public void setDefenseColorVeryLow(int defenseColorVeryLow) {
      this.defenseColorVeryLow = defenseColorVeryLow;
   }

   @Generated
   public void setDefenseColorLow(int defenseColorLow) {
      this.defenseColorLow = defenseColorLow;
   }

   @Generated
   public void setDefenseColorMedium(int defenseColorMedium) {
      this.defenseColorMedium = defenseColorMedium;
   }

   @Generated
   public void setDefenseColorHigh(int defenseColorHigh) {
      this.defenseColorHigh = defenseColorHigh;
   }

   @Generated
   public void setDefenseColorVeryHigh(int defenseColorVeryHigh) {
      this.defenseColorVeryHigh = defenseColorVeryHigh;
   }

   @Generated
   public void setHighlightColorConns(int highlightColorConns) {
      this.highlightColorConns = highlightColorConns;
   }

   @Generated
   public void setHighlightColorExternals(int highlightColorExternals) {
      this.highlightColorExternals = highlightColorExternals;
   }

   @Generated
   public void setTerrainOpacity(float terrainOpacity) {
      this.terrainOpacity = terrainOpacity;
   }

   @Generated
   public void setTerritoryOpacity(float territoryOpacity) {
      this.territoryOpacity = territoryOpacity;
   }

   @Generated
   public void setHudTerritoriesVisible(boolean hudTerritoriesVisible) {
      this.hudTerritoriesVisible = hudTerritoriesVisible;
   }

   @Generated
   public void setBorderOpacity(float borderOpacity) {
      this.borderOpacity = borderOpacity;
   }

   @Generated
   public void setShowBorder(boolean showBorder) {
      this.showBorder = showBorder;
   }

   @Generated
   public void setDefenseTintAlpha(float defenseTintAlpha) {
      this.defenseTintAlpha = defenseTintAlpha;
   }

   @Generated
   public void setDefenseOverlayEnabledGuilds(Set<String> defenseOverlayEnabledGuilds) {
      this.defenseOverlayEnabledGuilds = defenseOverlayEnabledGuilds;
   }

   @Generated
   public void setHqToTerritoryRouteEnabled(boolean hqToTerritoryRouteEnabled) {
      this.hqToTerritoryRouteEnabled = hqToTerritoryRouteEnabled;
   }

   @Generated
   public void setHqToTerritoryLineColor(int hqToTerritoryLineColor) {
      this.hqToTerritoryLineColor = hqToTerritoryLineColor;
   }

   @Generated
   public void setTerritoryToHqRouteEnabled(boolean territoryToHqRouteEnabled) {
      this.territoryToHqRouteEnabled = territoryToHqRouteEnabled;
   }

   @Generated
   public void setTerritoryToHqLineColor(int territoryToHqLineColor) {
      this.territoryToHqLineColor = territoryToHqLineColor;
   }

   @Generated
   public void setTerritoryRouteLineWidth(float territoryRouteLineWidth) {
      this.territoryRouteLineWidth = territoryRouteLineWidth;
   }

   @Generated
   public void setTerritoryRouteGlowStrength(float territoryRouteGlowStrength) {
      this.territoryRouteGlowStrength = territoryRouteGlowStrength;
   }

   @Generated
   public void setTerritoryRouteLightLength(float territoryRouteLightLength) {
      this.territoryRouteLightLength = territoryRouteLightLength;
   }

   @Generated
   public void setTerritoryRouteLightSpacing(float territoryRouteLightSpacing) {
      this.territoryRouteLightSpacing = territoryRouteLightSpacing;
   }

   @Generated
   public void setTerritoryRouteLightSpeed(float territoryRouteLightSpeed) {
      this.territoryRouteLightSpeed = territoryRouteLightSpeed;
   }

   @Generated
   public void setShoutFilterMode(ShoutReplacement shoutFilterMode) {
      this.shoutFilterMode = shoutFilterMode;
   }

   @Generated
   public void setEncryptionKey(String encryptionKey) {
      this.encryptionKey = encryptionKey;
   }

   @Generated
   public void setColor(int color) {
      this.color = color;
   }

   @Generated
   public void setColorInside(int colorInside) {
      this.colorInside = colorInside;
   }

   @Generated
   public void setNotQColor(int notQColor) {
      this.notQColor = notQColor;
   }

   @Generated
   public void setNotQInsideColor(int notQInsideColor) {
      this.notQInsideColor = notQInsideColor;
   }

   @Generated
   public void setMaximumDistance(int maximumDistance) {
      this.maximumDistance = maximumDistance;
   }

   @Generated
   public void setMaximumTerritories(int maximumTerritories) {
      this.maximumTerritories = maximumTerritories;
   }

   @Generated
   public void setTerritoryWarningCount(int territoryWarningCount) {
      this.territoryWarningCount = territoryWarningCount;
   }

   @Generated
   public void setMaxTimeTerr(int maxTimeTerr) {
      this.maxTimeTerr = maxTimeTerr;
   }

   @Generated
   public void setWarnTime(int warnTime) {
      this.warnTime = warnTime;
   }

   @Generated
   public void setIdScale(float idScale) {
      this.idScale = idScale;
   }

   @Generated
   public void setIdXOffset(int idXOffset) {
      this.idXOffset = idXOffset;
   }

   @Generated
   public void setIdYOffset(int idYOffset) {
      this.idYOffset = idYOffset;
   }

   @Generated
   public void setConsumableTextureCategory(String consumableTextureCategory) {
      this.consumableTextureCategory = consumableTextureCategory;
   }

   @Generated
   public void setStreamCooldown(int streamCooldown) {
      this.streamCooldown = streamCooldown;
   }

   @Generated
   public void setXOffset(int xOffset) {
      this.xOffset = xOffset;
   }

   @Generated
   public void setYOffset(int yOffset) {
      this.yOffset = yOffset;
   }

   @Generated
   public void setZOffset(int zOffset) {
      this.zOffset = zOffset;
   }

   @Generated
   public void setXRotation(int xRotation) {
      this.xRotation = xRotation;
   }

   @Generated
   public void setYRotation(int yRotation) {
      this.yRotation = yRotation;
   }

   @Generated
   public void setZRotation(int zRotation) {
      this.zRotation = zRotation;
   }

   @Generated
   public void setItemScale(float itemScale) {
      this.itemScale = itemScale;
   }

   @Generated
   public void setDisableHeldBobbing(boolean disableHeldBobbing) {
      this.disableHeldBobbing = disableHeldBobbing;
   }

   @Generated
   public void setFavouritePlayers(List<String> favouritePlayers) {
      this.favouritePlayers = favouritePlayers;
   }

   @Generated
   public void setAvoidedPlayers(List<String> avoidedPlayers) {
      this.avoidedPlayers = avoidedPlayers;
   }

   @Generated
   public void setIgnoredPlayers(List<String> ignoredPlayers) {
      this.ignoredPlayers = ignoredPlayers;
   }

   @Generated
   public void setRadianceSyncRequireWar(boolean radianceSyncRequireWar) {
      this.radianceSyncRequireWar = radianceSyncRequireWar;
   }

   @Generated
   public void setRadianceSyncSelfTier(int radianceSyncSelfTier) {
      this.radianceSyncSelfTier = radianceSyncSelfTier;
   }

   @Generated
   public void setRadianceSyncCastPromptSeconds(float radianceSyncCastPromptSeconds) {
      this.radianceSyncCastPromptSeconds = radianceSyncCastPromptSeconds;
   }

   @Generated
   public void setRadianceSyncOverlayMode(RadianceOverlayMode radianceSyncOverlayMode) {
      this.radianceSyncOverlayMode = radianceSyncOverlayMode;
   }

   @Generated
   public void setRadianceSyncWorkerUrl(String radianceSyncWorkerUrl) {
      this.radianceSyncWorkerUrl = radianceSyncWorkerUrl;
   }

   @Generated
   public void setRadianceSyncPingEnabled(boolean radianceSyncPingEnabled) {
      this.radianceSyncPingEnabled = radianceSyncPingEnabled;
   }

   @Generated
   public void setRadianceSyncPingVolume(float radianceSyncPingVolume) {
      this.radianceSyncPingVolume = radianceSyncPingVolume;
   }

   @Generated
   public void setRadianceSyncPingPitch(float radianceSyncPingPitch) {
      this.radianceSyncPingPitch = radianceSyncPingPitch;
   }

   @Generated
   public void setRadianceSyncOverlayScale(float radianceSyncOverlayScale) {
      this.radianceSyncOverlayScale = radianceSyncOverlayScale;
   }

   @Generated
   public void setRadianceSyncOverlayOffsetX(int radianceSyncOverlayOffsetX) {
      this.radianceSyncOverlayOffsetX = radianceSyncOverlayOffsetX;
   }

   @Generated
   public void setRadianceSyncOverlayOffsetY(int radianceSyncOverlayOffsetY) {
      this.radianceSyncOverlayOffsetY = radianceSyncOverlayOffsetY;
   }

   @Generated
   public void setRadianceSyncGroupKey(String radianceSyncGroupKey) {
      this.radianceSyncGroupKey = radianceSyncGroupKey;
   }

   @Generated
   public void setResTickOverlayOffsetX(int resTickOverlayOffsetX) {
      this.resTickOverlayOffsetX = resTickOverlayOffsetX;
   }

   @Generated
   public void setResTickOverlayOffsetY(int resTickOverlayOffsetY) {
      this.resTickOverlayOffsetY = resTickOverlayOffsetY;
   }

   @Generated
   public void setResTickOverlayScale(float resTickOverlayScale) {
      this.resTickOverlayScale = resTickOverlayScale;
   }
   public boolean isTacticalViewmodelEnabled() { return tacticalViewmodelEnabled; }
   public void setTacticalViewmodelEnabled(boolean value) { tacticalViewmodelEnabled = value; }
}
