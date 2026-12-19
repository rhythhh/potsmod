package org.pots.potsmod.features.economysandbox;

import com.wynntils.core.components.Models;
import com.wynntils.models.territories.TerritoryInfo;
import com.wynntils.models.territories.type.GuildResource;
import com.wynntils.models.territories.type.TerritoryUpgrade;
import com.wynntils.screens.maps.AbstractMapScreen;
import com.wynntils.screens.maps.widgets.MapButton;
import com.wynntils.utils.colors.CustomColor;
import com.wynntils.utils.render.MapRenderer;
import com.wynntils.utils.render.RenderUtils;
import com.wynntils.utils.render.Texture;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;
import org.pots.potsmod.PotsmodClient;
import org.pots.potsmod.gui.GuiStyle;
import org.pots.potsmod.gui.render.UiRect;
import org.pots.potsmod.managers.TerritoryBaseManager;
import org.pots.potsmod.models.defense.TowerLinks;
import org.pots.potsmod.models.records.TerritoryBase;
import org.pots.potsmod.models.records.TerritoryCombatStats;
import org.pots.potsmod.render.Render2D;
import org.pots.potsmod.util.TerritoryUtils;

public class EconomySandboxScreen extends AbstractMapScreen {
   private static final int BG_COLOR = -16777216;
   private static final int BORDER_COLOR = -13948113;
   private static final int TEXT_COLOR = -1;
   private static final int TEXT_MUTED = -5592406;
   private static final Identifier RES_ORE = Identifier.fromNamespaceAndPath("potsmod", "textures/resources/ore.png");
   private static final Identifier RES_WOOD = Identifier.fromNamespaceAndPath("potsmod", "textures/resources/wood.png");
   private static final Identifier RES_FISH = Identifier.fromNamespaceAndPath("potsmod", "textures/resources/fish.png");
   private static final Identifier RES_CROPS = Identifier.fromNamespaceAndPath("potsmod", "textures/resources/crops.png");
   private final EconomySandboxState sandboxState;
   private EditBox searchBox;
   private String searchQuery = "";
   private final List<String> autocompleteMatches = new ArrayList<>();
   private boolean upgradeOverlayOpen = false;
   private List<Component> hoveredSlotTooltip = null;
   private MapButton treasuryButton;
   private double mouseDownX;
   private double mouseDownY;
   private boolean isMapDragging = false;
   private float targetZoomLevel = -1.0F;
   private float targetMapCenterX = Float.NaN;
   private float targetMapCenterZ = Float.NaN;
   private EconomySandboxScreen.ModalMode modal = EconomySandboxScreen.ModalMode.NONE;
   private int selectedLoadoutSlotIndex = -1;
   private int activeBulkLoadoutIndex = -1;
   private int hoveredLoadoutSlotIndex = -1;
   private boolean isSelectingTerritoryForSlot = false;
   private int selectedSaveSlotIndex = -1;
   private final Map<GuildResource, EditBox> tributeInputBoxes = new EnumMap<>(GuildResource.class);
   private List<String> loadoutNames = new ArrayList<>();
   private String selectedLoadoutName = null;
   private EditBox newLoadoutNameBox;
   private double loadoutScroll = 0.0;
   private EditBox shareStringBox;
   private String shareStringFeedback = "";
   private boolean shareStringSuccess = false;
   private String promptTitle = "";
   private String promptMessage = "";
   private EditBox promptInputBox;
   private Consumer<String> promptAction = null;
   private static float lastMapCenterX = Float.NaN;
   private static float lastMapCenterZ = Float.NaN;
   private static float lastZoomLevel = Float.NaN;
   private int colorMode = 1;
   private MapButton colorModeButton;
   private static final List<EconomySandboxScreen.UpgradeSlotDef> UPGRADE_SLOTS = List.of(
      new EconomySandboxScreen.UpgradeSlotDef(0, 0, EconomySandboxData.SandboxUpgrade.DAMAGE, "damage.png", 11),
      new EconomySandboxScreen.UpgradeSlotDef(1, 0, EconomySandboxData.SandboxUpgrade.ATTACK, "attack.png", 11),
      new EconomySandboxScreen.UpgradeSlotDef(2, 0, EconomySandboxData.SandboxUpgrade.HEALTH, "health.png", 11),
      new EconomySandboxScreen.UpgradeSlotDef(3, 0, EconomySandboxData.SandboxUpgrade.DEFENCE, "defence.png", 11),
      new EconomySandboxScreen.UpgradeSlotDef(0, 1, EconomySandboxData.SandboxUpgrade.STRONGER_MINIONS, "minions.png", 4),
      new EconomySandboxScreen.UpgradeSlotDef(1, 1, EconomySandboxData.SandboxUpgrade.TOWER_MULTI_ATTACKS, "multi.png", 1),
      new EconomySandboxScreen.UpgradeSlotDef(2, 1, EconomySandboxData.SandboxUpgrade.TOWER_AURA, "aura.png", 3),
      new EconomySandboxScreen.UpgradeSlotDef(3, 1, EconomySandboxData.SandboxUpgrade.TOWER_VOLLEY, "volley.png", 3),
      new EconomySandboxScreen.UpgradeSlotDef(0, 2, EconomySandboxData.SandboxUpgrade.GATHERING_EXPERIENCE, "gathering_xp.png", 8),
      new EconomySandboxScreen.UpgradeSlotDef(1, 2, EconomySandboxData.SandboxUpgrade.MOB_EXPERIENCE, "mob_xp.png", 8),
      new EconomySandboxScreen.UpgradeSlotDef(2, 2, EconomySandboxData.SandboxUpgrade.MOB_DAMAGE, "mob_damage.png", 8),
      new EconomySandboxScreen.UpgradeSlotDef(3, 2, EconomySandboxData.SandboxUpgrade.PVP_DAMAGE, "pvp_damage.png", 8),
      new EconomySandboxScreen.UpgradeSlotDef(4, 2, EconomySandboxData.SandboxUpgrade.XP_SEEKING, "xp_seeking.png", 9),
      new EconomySandboxScreen.UpgradeSlotDef(5, 2, EconomySandboxData.SandboxUpgrade.TOME_SEEKING, "tome_seeking.png", 3),
      new EconomySandboxScreen.UpgradeSlotDef(6, 2, EconomySandboxData.SandboxUpgrade.EMERALD_SEEKING, "emerald_seeking.png", 5),
      new EconomySandboxScreen.UpgradeSlotDef(0, 3, EconomySandboxData.SandboxUpgrade.RESOURCE_STORAGE, "resource_storage.png", 6),
      new EconomySandboxScreen.UpgradeSlotDef(1, 3, EconomySandboxData.SandboxUpgrade.EMERALD_STORAGE, "emerald_storage.png", 6),
      new EconomySandboxScreen.UpgradeSlotDef(2, 3, EconomySandboxData.SandboxUpgrade.EFFICIENT_RESOURCES, "efficient_resources.png", 6),
      new EconomySandboxScreen.UpgradeSlotDef(3, 3, EconomySandboxData.SandboxUpgrade.EFFICIENT_EMERALDS, "efficient_emeralds.png", 3),
      new EconomySandboxScreen.UpgradeSlotDef(4, 3, EconomySandboxData.SandboxUpgrade.RESOURCE_RATE, "resource_rate.png", 3),
      new EconomySandboxScreen.UpgradeSlotDef(5, 3, EconomySandboxData.SandboxUpgrade.EMERALD_RATE, "emerald_rate.png", 3)
   );

   public EconomySandboxScreen() {
      this.sandboxState = EconomySandboxStorage.loadCurrentState();
      this.shouldCenterMap = Float.isNaN(lastMapCenterX);
   }

   public EconomySandboxScreen(int initialSaveSlot) {
      this.sandboxState = EconomySandboxStorage.loadCurrentState();
      this.modal = EconomySandboxScreen.ModalMode.SAVES;
      this.selectedSaveSlotIndex = initialSaveSlot;
      this.shouldCenterMap = Float.isNaN(lastMapCenterX);
   }

   protected void doInit() {
      super.doInit();
      if (!Float.isNaN(lastMapCenterX) && !Float.isNaN(lastMapCenterZ) && !Float.isNaN(lastZoomLevel)) {
         this.updateMapCenter(lastMapCenterX, lastMapCenterZ);
         this.setZoomLevel(lastZoomLevel);
      } else if (this.sandboxState.getHqTerritory() != null) {
         TerritoryInfo hqProfile = Models.Territory.getApiTerritoryInfo(this.sandboxState.getHqTerritory());
         if (hqProfile != null) {
            this.updateMapCenter((float)(hqProfile.getStartX() + hqProfile.getEndX()) / 2.0F, (float)(hqProfile.getStartZ() + hqProfile.getEndZ()) / 2.0F);
         } else {
            this.updateMapCenter(-360.0F, -3000.0F);
         }
      } else {
         this.updateMapCenter(-360.0F, -3000.0F);
      }

      this.searchBox = new EditBox(this.font, 130, 14, 110, 16, GuiStyle.styled("Add territory"));
      this.searchBox.setBordered(false);
      this.searchBox.setTextColor(-1);
      this.searchBox.setCanLoseFocus(true);
      GuiStyle.applyFont(this.searchBox, "Add territory...");
      this.searchBox.setResponder(val -> {
         this.searchQuery = val;
         this.updateAutocomplete();
      });
      this.searchBox.setValue(this.searchQuery);
      this.initTributeInputs();
      this.initShareStringInputs();
      this.initPromptInputs();
      this.initMapButtons();
   }

   private void initMapButtons() {
      this.mapButtons.clear();
      this.addMapButton(
         new MapButton(
            Texture.ARROW_LEFT_ICON,
            button -> this.onClose(),
            List.of(Component.literal("[>] ").withStyle(ChatFormatting.GRAY).append(Component.translatable("gui.back")))
         )
      );
      this.treasuryButton = new MapButton(Texture.TREASURY, button -> {
         EconomySandboxData.TreasuryTier next = button == 1 ? this.sandboxState.getDefaultTreasury().prev() : this.sandboxState.getDefaultTreasury().next();
         this.sandboxState.setDefaultTreasury(next);
         if (this.treasuryButton != null) {
            this.treasuryButton.setTooltip(this.getTreasuryButtonTooltip());
         }

         this.persist();
      }, this.getTreasuryButtonTooltip());
      this.addMapButton(this.treasuryButton);
      this.addMapButton(
         new MapButton(
            Texture.TERRITORY_LOADOUT,
            button -> this.modal = EconomySandboxScreen.ModalMode.SAVES,
            List.of(
               Component.literal("Eco Loadouts").withStyle(ChatFormatting.GOLD),
               Component.literal("Manage, share & bulk-load eco setups across 27 slots").withStyle(ChatFormatting.GRAY)
            )
         )
      );
      this.addMapButton(
         new MapButton(
            Texture.GUILD_HEADQUARTERS,
            button -> AutoTerritorySyncHandler.start(this.sandboxState),
            List.of(
               Component.literal("Load Current Territories").withStyle(new ChatFormatting[]{ChatFormatting.GOLD, ChatFormatting.BOLD}),
               Component.literal("Reads your guild’s territories, upgrades and headquarters").withStyle(ChatFormatting.GRAY),
               Component.literal("Waits for the complete list before replacing practice territories").withStyle(ChatFormatting.DARK_GRAY)
            )
         )
      );
      this.colorModeButton = new MapButton(Texture.DEFENSE_FILTER_ICON, button -> {
         this.colorMode = (this.colorMode + 1) % 3;
         this.updateColorModeButtonTooltip();
      }, this.getColorModeButtonTooltip());
      this.addMapButton(this.colorModeButton);
   }

   private List<Component> getColorModeButtonTooltip() {
      String modeName = switch (this.colorMode) {
         case 0 -> "Default";
         case 2 -> "Production Upgrades";
         default -> "Defense Tier";
      };

      String desc = switch (this.colorMode) {
         case 0 -> "Boxes colored standard. Click for Defense Tier.";
         case 2 -> "Boxes colored by Production Upgrades (yellow=resources, green=emeralds). Click for Default.";
         default -> "Boxes colored by Defense Tier. Click for Production Upgrades.";
      };
      return List.of(
         Component.literal("Territory Color Mode: " + modeName).withStyle(new ChatFormatting[]{ChatFormatting.GOLD, ChatFormatting.BOLD}),
         Component.literal(desc).withStyle(ChatFormatting.GRAY)
      );
   }

   private void updateColorModeButtonTooltip() {
      if (this.colorModeButton != null) {
         this.colorModeButton.setTooltip(this.getColorModeButtonTooltip());
      }
   }

   public List<CustomColor> getProductionColorsForTerritory(String name) {
      int emRate = 0;
      int effEm = 0;
      int resRate = 0;
      int effRes = 0;
      EconomyTerritoryState terrState = this.sandboxState.getTerritory(name);
      if (terrState != null) {
         emRate = terrState.getUpgradeLevel(EconomySandboxData.SandboxUpgrade.EMERALD_RATE);
         effEm = terrState.getUpgradeLevel(EconomySandboxData.SandboxUpgrade.EFFICIENT_EMERALDS);
         resRate = terrState.getUpgradeLevel(EconomySandboxData.SandboxUpgrade.RESOURCE_RATE);
         effRes = terrState.getUpgradeLevel(EconomySandboxData.SandboxUpgrade.EFFICIENT_RESOURCES);
      }

      if (terrState == null) {
         LiveTerritoryDataManager.CachedTerritory cached = LiveTerritoryDataManager.getCached(name);
         if (cached != null && cached.upgrades != null) {
            emRate = cached.upgrades.getOrDefault("EMERALD_RATE", 0);
            effEm = cached.upgrades.getOrDefault("EFFICIENT_EMERALDS", 0);
            resRate = cached.upgrades.getOrDefault("RESOURCE_RATE", 0);
            effRes = cached.upgrades.getOrDefault("EFFICIENT_RESOURCES", 0);
         }
      }

      int emeraldLevels = emRate + effEm;
      int resourceLevels = resRate + effRes;
      List<CustomColor> colors = new ArrayList<>();
      if (emeraldLevels > 0) {
         colors.add(CustomColor.fromHSV(0.33333334F, 0.8F, 0.9F, 1.0F));
      }

      if (resourceLevels > 6) {
         colors.add(CustomColor.fromHSV(0.1F, 0.9F, 0.9F, 1.0F));
      } else if (resourceLevels == 6) {
         colors.add(CustomColor.fromHSV(0.16666667F, 0.8F, 0.9F, 1.0F));
      } else if (resourceLevels > 0) {
         colors.add(CustomColor.fromHSV(0.16666667F, 0.5F, 0.8F, 1.0F));
      }

      if (colors.isEmpty()) {
         colors.add(CustomColor.fromHSV(0.0F, 0.0F, 0.6F, 1.0F));
      }

      return colors;
   }

   private List<Component> getTreasuryButtonTooltip() {
      EconomySandboxData.TreasuryTier tier = this.sandboxState.getDefaultTreasury();
      int pct = (int)Math.round(tier.getRate() * 100.0);
      return List.of(
         Component.literal("Global Treasury: " + tier.getDisplayName()).withStyle(new ChatFormatting[]{ChatFormatting.GOLD, ChatFormatting.BOLD}),
         Component.literal("Production Bonus: +" + pct + "%").withStyle(ChatFormatting.GREEN),
         Component.empty(),
         Component.literal("Left-click: Next tier (up to Very High)").withStyle(ChatFormatting.GRAY),
         Component.literal("Right-click: Previous tier (down to Very Low)").withStyle(ChatFormatting.GRAY)
      );
   }

   private void initTributeInputs() {
      this.tributeInputBoxes.clear();

      for (GuildResource res : GuildResource.values()) {
         EditBox box = new EditBox(this.font, 0, 0, 70, 14, GuiStyle.styled(res.getName()));
         box.setBordered(false);
         box.setTextColor(-1);
         box.setValue(String.valueOf(this.sandboxState.getTributes().getOrDefault(res, 0)));
         this.tributeInputBoxes.put(res, box);
      }
   }

   private void initLoadoutInputs() {
      this.newLoadoutNameBox = new EditBox(this.font, 0, 0, 130, 14, GuiStyle.styled("Loadout Name"));
      this.newLoadoutNameBox.setBordered(false);
      this.newLoadoutNameBox.setTextColor(-1);
      GuiStyle.applyFont(this.newLoadoutNameBox, "New loadout name...");
      this.refreshLoadoutsList();
   }

   private void initShareStringInputs() {
      this.shareStringBox = new EditBox(this.font, 0, 0, 260, 16, GuiStyle.styled("Share String"));
      this.shareStringBox.setMaxLength(32767);
      this.shareStringBox.setBordered(false);
      this.shareStringBox.setTextColor(-1);
      GuiStyle.applyFont(this.shareStringBox, "Paste share string here...");
   }

   private void initPromptInputs() {
      this.promptInputBox = new EditBox(this.font, 0, 0, 240, 16, GuiStyle.styled("Input"));
      this.promptInputBox.setBordered(false);
      this.promptInputBox.setTextColor(-1);
   }

   private void refreshLoadoutsList() {
      this.loadoutNames = new ArrayList<>(EconomySandboxStorage.listLoadouts());
      if (this.selectedLoadoutName != null && !this.loadoutNames.contains(this.selectedLoadoutName)) {
         this.selectedLoadoutName = this.loadoutNames.isEmpty() ? null : this.loadoutNames.getFirst();
      } else if (this.selectedLoadoutName == null && !this.loadoutNames.isEmpty()) {
         this.selectedLoadoutName = this.loadoutNames.getFirst();
      }
   }

   private void updateAutocomplete() {
      this.autocompleteMatches.clear();
      if (!this.searchQuery.trim().isEmpty()) {
         String q = this.searchQuery.trim().toLowerCase(Locale.ROOT);
         Map<String, TerritoryBase> catalog = TerritoryBaseManager.getTerritories();
         if (catalog != null) {
            for (String name : catalog.keySet()) {
               if (name.toLowerCase(Locale.ROOT).contains(q)) {
                  this.autocompleteMatches.add(name);
                  if (this.autocompleteMatches.size() >= 8) {
                     break;
                  }
               }
            }
         }
      }
   }

   private void persist() {
      EconomySandboxStorage.saveCurrentState(this.sandboxState);
   }

   public void doRender(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      if (this.targetZoomLevel >= 0.0F) {
         if (this.isPanning) {
            this.targetZoomLevel = -1.0F;
         } else {
            float zoomDiff = this.targetZoomLevel - this.zoomLevel;
            float cxDiff = this.targetMapCenterX - this.mapCenterX;
            float czDiff = this.targetMapCenterZ - this.mapCenterZ;
            if (!(Math.abs(zoomDiff) > 0.05F) && !(Math.abs(cxDiff) > 0.5F) && !(Math.abs(czDiff) > 0.5F)) {
               this.setZoomLevel(this.targetZoomLevel);
               this.mapCenterX = this.targetMapCenterX;
               this.mapCenterZ = this.targetMapCenterZ;
               this.targetZoomLevel = -1.0F;
            } else {
               float factor = 0.35F;
               this.setZoomLevel(this.zoomLevel + zoomDiff * factor);
               this.mapCenterX += cxDiff * factor;
               this.mapCenterZ += czDiff * factor;
            }
         }
      }

      this.renderMap(g);
      RenderUtils.enableScissor(
         g, (int)(this.renderX + this.renderedBorderXOffset), (int)(this.renderY + this.renderedBorderYOffset), (int)this.mapWidth, (int)this.mapHeight
      );
      this.renderConnections(g);
      String hoveredTerr = this.renderTerritoryBoxes(g, mouseX, mouseY);
      RenderUtils.disableScissor(g);
      this.renderMapBorder(g);
      this.renderCoordinates(g, mouseX, mouseY);
      this.renderMapButtons(g, mouseX, mouseY, partialTick);
      this.renderZoomWidgets(g, mouseX, mouseY, partialTick);
      this.renderGuildOutputWidget(g);
      if (this.upgradeOverlayOpen && !this.sandboxState.getSelectedTerritories().isEmpty()) {
         this.renderUpgradeOverlay(g, mouseX, mouseY);
      }

      if (this.modal == EconomySandboxScreen.ModalMode.NONE && hoveredTerr != null && !this.isMouseOverUI(mouseX, mouseY)) {
         try {
            this.renderTerritoryTooltip(g, hoveredTerr, mouseX, mouseY);
         } catch (Throwable var9) {
            PotsmodClient.LOGGER.error("Error rendering sandbox tooltip", var9);
         }
      }

      if (this.activeBulkLoadoutIndex != -1 && this.modal == EconomySandboxScreen.ModalMode.NONE) {
         this.renderBulkApplyBanner(g, mouseX, mouseY);
      }

      if (this.modal != EconomySandboxScreen.ModalMode.NONE) {
         this.renderModal(g, mouseX, mouseY, partialTick);
      }

      if (this.hoveredSlotTooltip != null) {
         RenderUtils.renderTooltip(g, this.hoveredSlotTooltip, mouseX + 12, mouseY);
      }

      if (this.modal == EconomySandboxScreen.ModalMode.NONE && this.hoveredSlotTooltip == null) {
         super.renderTooltip(g, mouseX, mouseY);
      }
   }

   private void renderConnections(GuiGraphics g) {
      Map<String, TerritoryBase> catalog = TerritoryBaseManager.getTerritories();
      if (catalog != null) {
         Set<String> drawn = new HashSet<>();

         for (Entry<String, TerritoryBase> entry : catalog.entrySet()) {
            String terrName = entry.getKey();
            TerritoryBase base = entry.getValue();
            if (base != null && base.connections() != null) {
               TerritoryInfo p1 = Models.Territory.getApiTerritoryInfo(terrName);
               if (p1 != null) {
                  float x1 = MapRenderer.getRenderX((p1.getStartX() + p1.getEndX()) / 2, this.mapCenterX, this.centerX, this.zoomRenderScale);
                  float z1 = MapRenderer.getRenderZ((p1.getStartZ() + p1.getEndZ()) / 2, this.mapCenterZ, this.centerZ, this.zoomRenderScale);

                  for (String connName : base.connections()) {
                     String pairKey = terrName.compareTo(connName) < 0 ? terrName + "<->" + connName : connName + "<->" + terrName;
                     if (drawn.add(pairKey)) {
                        TerritoryInfo p2 = Models.Territory.getApiTerritoryInfo(connName);
                        if (p2 != null) {
                           float x2 = MapRenderer.getRenderX((p2.getStartX() + p2.getEndX()) / 2, this.mapCenterX, this.centerX, this.zoomRenderScale);
                           float z2 = MapRenderer.getRenderZ((p2.getStartZ() + p2.getEndZ()) / 2, this.mapCenterZ, this.centerZ, this.zoomRenderScale);
                           boolean bothAdded = this.sandboxState.isAdded(terrName) && this.sandboxState.isAdded(connName);
                           boolean connectedToHq = bothAdded
                              && this.sandboxState.getHqDistance(terrName) >= 0
                              && this.sandboxState.getHqDistance(connName) >= 0;
                           int lineColor;
                           float lineWidth;
                           if (connectedToHq) {
                              lineColor = -14774017;
                              lineWidth = 2.0F;
                           } else if (bothAdded) {
                              lineColor = -1331;
                              lineWidth = 1.8F;
                           } else {
                              lineColor = -586544630;
                              lineWidth = 1.5F;
                           }

                           RenderUtils.drawLine(g, CustomColor.fromARGBInt(lineColor), x1, z1, x2, z2, lineWidth);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private String renderTerritoryBoxes(GuiGraphics g, int mouseX, int mouseY) {
      Map<String, TerritoryBase> catalog = TerritoryBaseManager.getTerritories();
      if (catalog == null) {
         return null;
      } else {
         String hoveredTerritory = null;

         for (String name : catalog.keySet()) {
            TerritoryInfo profile = Models.Territory.getApiTerritoryInfo(name);
            if (profile != null) {
               float x1 = MapRenderer.getRenderX(profile.getStartX(), this.mapCenterX, this.centerX, this.zoomRenderScale);
               float x2 = MapRenderer.getRenderX(profile.getEndX(), this.mapCenterX, this.centerX, this.zoomRenderScale);
               float z1 = MapRenderer.getRenderZ(profile.getStartZ(), this.mapCenterZ, this.centerZ, this.zoomRenderScale);
               float z2 = MapRenderer.getRenderZ(profile.getEndZ(), this.mapCenterZ, this.centerZ, this.zoomRenderScale);
               float rx = Math.min(x1, x2);
               float rz = Math.min(z1, z2);
               float rw = Math.abs(x2 - x1);
               float rh = Math.abs(z2 - z1);
               if (!(rx + rw < this.renderX) && !(rx > this.renderX + this.mapWidth) && !(rz + rh < this.renderY) && !(rz > this.renderY + this.mapHeight)) {
                  boolean isHovered = (float)mouseX >= rx && (float)mouseX <= rx + rw && (float)mouseY >= rz && (float)mouseY <= rz + rh;
                  if (isHovered && hoveredTerritory == null) {
                     hoveredTerritory = name;
                  }

                  boolean isAdded = this.sandboxState.isAdded(name);
                  boolean isSelected = this.sandboxState.getSelectedTerritories().contains(name);
                  boolean isHq = name.equals(this.sandboxState.getHqTerritory());
                  int defColor;
                  if (isAdded) {
                     EconomyTerritoryState state = this.sandboxState.getTerritory(name);
                     defColor = state != null ? state.getDefenseDifficultyColor() : -16733696;
                  } else {
                     defColor = -16733696;
                  }

                  TerritoryBase base = catalog.get(name);
                  List<Identifier> prodIcons = new ArrayList<>();
                  if (base != null) {
                     addResourceIcons(prodIcons, RES_ORE, base.getProduction(GuildResource.ORE));
                     addResourceIcons(prodIcons, RES_WOOD, base.getProduction(GuildResource.WOOD));
                     addResourceIcons(prodIcons, RES_FISH, base.getProduction(GuildResource.FISH));
                     addResourceIcons(prodIcons, RES_CROPS, base.getProduction(GuildResource.CROP));
                  }

                  boolean isCutOff = isAdded
                     && this.sandboxState.getHqTerritory() != null
                     && !name.equals(this.sandboxState.getHqTerritory())
                     && this.sandboxState.getHqDistance(name) < 0;
                  boolean hasMultihit = false;
                  if (isAdded) {
                     EconomyTerritoryState terrState = this.sandboxState.getTerritory(name);
                     hasMultihit = terrState != null && terrState.getUpgradeLevel(EconomySandboxData.SandboxUpgrade.TOWER_MULTI_ATTACKS) > 0;
                  }

                  if (this.colorMode == 2) {
                     List<CustomColor> pColors = this.getProductionColorsForTerritory(name);
                     int fillAlpha = isHovered ? 125 : (isSelected ? 110 : 80);
                     if (pColors.size() > 1) {
                        List<CustomColor> alphaColors = pColors.stream().map(c -> c.withAlpha(fillAlpha)).toList();
                        RenderUtils.drawMulticoloredRect(g, alphaColors, rx, rz, rw, rh);
                        if (isCutOff) {
                           int var10000 = -52429;
                        } else if (isSelected) {
                           int var66 = -16711800;
                        } else {
                           int var67 = isHq ? -10496 : -7798955;
                        }

                        RenderUtils.drawMulticoloredRectBorders(g, pColors, rx, rz, rw, rh, 1.5F, 0.5F);
                     } else {
                        int pCol = pColors.get(0).asInt() & 16777215;
                        int fillColor = fillAlpha << 24 | pCol;
                        g.fill((int)rx, (int)rz, (int)(rx + rw), (int)(rz + rh), fillColor);
                        int borderColor = isCutOff ? -52429 : (isSelected ? -16711800 : (isHq ? -10496 : 0xFF000000 | pCol));
                        RenderUtils.drawRectBorders(g, CustomColor.fromARGBInt(borderColor), rx, rz, rx + rw, rz + rh, 1.5F);
                     }
                  } else if (isAdded) {
                     int fillAlpha = isHovered ? 125 : (isSelected ? 110 : 80);
                     if (this.colorMode == 0) {
                        int fillColor = fillAlpha << 24 | 11184810;
                        g.fill((int)rx, (int)rz, (int)(rx + rw), (int)(rz + rh), fillColor);
                     } else if (hasMultihit) {
                        int aquaFill = fillAlpha << 24 | 5636095;
                        int defFill = fillAlpha << 24 | defColor & 16777215;
                        g.fill((int)rx, (int)rz, (int)(rx + rw), (int)(rz + rh), defFill);
                        int iRx = (int)rx;
                        int iRz = (int)rz;
                        int iRw = (int)rw;
                        int iRh = (int)rh;

                        for (int row = 0; row < iRh; row++) {
                           int aquaEndX = iRx + iRw - (int)Math.round((double)row / (double)iRh * (double)iRw);
                           if (aquaEndX > iRx) {
                              g.fill(iRx, iRz + row, Math.min(aquaEndX, iRx + iRw), iRz + row + 1, aquaFill);
                           }
                        }
                     } else {
                        int fillColor = fillAlpha << 24 | defColor & 16777215;
                        g.fill((int)rx, (int)rz, (int)(rx + rw), (int)(rz + rh), fillColor);
                     }

                     int borderColor;
                     if (isCutOff) {
                        borderColor = -52429;
                     } else if (isSelected) {
                        borderColor = -16711800;
                     } else if (isHq) {
                        borderColor = -10496;
                     } else if (this.colorMode == 0) {
                        borderColor = -5592406;
                     } else {
                        borderColor = 0xFF000000 | defColor & 16777215;
                     }

                     RenderUtils.drawRectBorders(g, CustomColor.fromARGBInt(borderColor), rx, rz, rx + rw, rz + rh, 1.5F);
                  } else {
                     int fillAlphax = 26;
                     int fillColor = fillAlphax << 24 | 16777215;
                     g.fill((int)rx, (int)rz, (int)(rx + rw), (int)(rz + rh), fillColor);
                     int borderAlpha = isHovered ? 180 : 70;
                     int borderColor = borderAlpha << 24 | 43520;
                     RenderUtils.drawRectBorders(g, CustomColor.fromARGBInt(borderColor), rx, rz, rx + rw, rz + rh, 1.2F);
                  }

                  String initials = this.getInitials(name);
                  int tw = this.font.width(initials);
                  int labelCol = isAdded ? (isSelected ? -16711800 : (isHq ? -10496 : 0xFF000000 | defColor & 16777215)) : (isHovered ? -11141291 : -16733696);
                  if (!prodIcons.isEmpty() && rw >= 14.0F && rh >= 16.0F) {
                     int iconCount = prodIcons.size();
                     int maxIconH = Math.min(12, Math.max(8, (int)(rh - 9.0F - 2.0F)));
                     int iconSize = Math.min(maxIconH, Math.max(8, (int)(rw / (float)iconCount - 1.0F)));
                     if (iconSize >= 8 && rh >= (float)(iconSize + 9)) {
                        int totalIconsW = iconCount * iconSize + (iconCount - 1) * 2;
                        float iconsX = rx + (rw - (float)totalIconsW) / 2.0F;
                        float iconsY = rz + Math.max(2.0F, (rh - (float)(iconSize + 9)) / 2.0F);

                        for (int i = 0; i < iconCount; i++) {
                           RenderUtils.drawScalingTexturedRect(
                              g, prodIcons.get(i), iconsX + (float)(i * (iconSize + 2)), iconsY, (float)iconSize, (float)iconSize, 16, 16
                           );
                        }

                        int tx = (int)(rx + (rw - (float)tw) / 2.0F);
                        int ty = (int)(iconsY + (float)iconSize + 1.0F);
                        g.drawString(this.font, initials, tx, ty, labelCol, true);
                     } else {
                        int tx = (int)(rx + (rw - (float)tw) / 2.0F);
                        int ty = (int)(rz + (rh - 9.0F) / 2.0F);
                        g.drawString(this.font, initials, tx, ty, labelCol, true);
                     }
                  } else {
                     int tx = (int)(rx + (rw - (float)tw) / 2.0F);
                     int ty = (int)(rz + (rh - 9.0F) / 2.0F);
                     g.drawString(this.font, initials, tx, ty, labelCol, true);
                  }

                  if (isAdded) {
                     if (isHq && rw >= 20.0F && rh >= 16.0F) {
                        RenderUtils.drawTexturedRect(g, Texture.GUILD_HEADQUARTERS, (float)((int)rx + 2), (float)((int)rz + 2));
                     } else if (isHq && rw >= 12.0F) {
                        g.drawString(this.font, "♛", (int)rx + 2, (int)rz + 2, -10496, true);
                     }

                     if (isSelected && rw >= 20.0F && rh >= 16.0F) {
                        RenderUtils.drawTexturedRect(g, Texture.CHECKMARK_GREEN, (float)((int)(rx + rw - 18.0F)), (float)((int)rz + 2));
                     } else if (isSelected && rw >= 12.0F) {
                        g.drawString(this.font, "✓", (int)(rx + rw - 8.0F), (int)rz + 2, -16711800, true);
                     }
                  }
               }
            }
         }

         return hoveredTerritory;
      }
   }

   private String getInitials(String name) {
      String[] parts = name.split(" ");
      StringBuilder sb = new StringBuilder();

      for (String p : parts) {
         if (!p.isEmpty()) {
            sb.append(p.charAt(0));
         }
      }

      return sb.toString();
   }

   private void renderGuildOutputWidget(GuiGraphics g) {
      int x = 10;
      int y = 42;
      int emeraldProduction = this.sandboxState.getOverallProduction(GuildResource.EMERALD);
      int oreProduction = this.sandboxState.getOverallProduction(GuildResource.ORE);
      int woodProduction = this.sandboxState.getOverallProduction(GuildResource.WOOD);
      int fishProduction = this.sandboxState.getOverallProduction(GuildResource.FISH);
      int cropsProduction = this.sandboxState.getOverallProduction(GuildResource.CROP);
      int emeraldStorage = this.sandboxState.getOverallStorageMax(GuildResource.EMERALD);
      int oreStorage = this.sandboxState.getOverallStorageMax(GuildResource.ORE);
      int woodStorage = this.sandboxState.getOverallStorageMax(GuildResource.WOOD);
      int fishStorage = this.sandboxState.getOverallStorageMax(GuildResource.FISH);
      int cropsStorage = this.sandboxState.getOverallStorageMax(GuildResource.CROP);
      long emeraldUsage = this.sandboxState.getOverallUsage(GuildResource.EMERALD);
      long oreUsage = this.sandboxState.getOverallUsage(GuildResource.ORE);
      long woodUsage = this.sandboxState.getOverallUsage(GuildResource.WOOD);
      long fishUsage = this.sandboxState.getOverallUsage(GuildResource.FISH);
      long cropsUsage = this.sandboxState.getOverallUsage(GuildResource.CROP);
      List<Component> lines = new ArrayList<>();
      lines.add(Component.literal("Guild Output").withStyle(new ChatFormatting[]{ChatFormatting.WHITE, ChatFormatting.BOLD}));
      lines.add(Component.literal(""));
      lines.add(Component.literal("Total resource output").withStyle(ChatFormatting.GRAY));
      lines.add(Component.literal(""));
      lines.add(Component.literal("+%d Emeralds per Hour".formatted(emeraldProduction)).withStyle(ChatFormatting.GREEN));
      lines.add(Component.literal("0/%d in storage".formatted(emeraldStorage)).withStyle(ChatFormatting.GREEN));
      lines.add(Component.literal("Ⓑ +%d Ore per Hour".formatted(oreProduction)).withStyle(ChatFormatting.WHITE));
      lines.add(Component.literal("Ⓑ 0/%d in storage".formatted(oreStorage)).withStyle(ChatFormatting.WHITE));
      lines.add(Component.literal("Ⓒ +%d Wood per Hour".formatted(woodProduction)).withStyle(ChatFormatting.GOLD));
      lines.add(Component.literal("Ⓒ 0/%d in storage".formatted(woodStorage)).withStyle(ChatFormatting.GOLD));
      lines.add(Component.literal("Ⓚ +%d Fish per Hour".formatted(fishProduction)).withStyle(ChatFormatting.AQUA));
      lines.add(Component.literal("Ⓚ 0/%d in storage".formatted(fishStorage)).withStyle(ChatFormatting.AQUA));
      lines.add(Component.literal("Ⓙ +%d Crops per Hour".formatted(cropsProduction)).withStyle(ChatFormatting.YELLOW));
      lines.add(Component.literal("Ⓙ 0/%d in storage".formatted(cropsStorage)).withStyle(ChatFormatting.YELLOW));
      lines.add(Component.literal(""));
      long emeraldDelta = (long)emeraldProduction - emeraldUsage;
      long oreDelta = (long)oreProduction - oreUsage;
      long woodDelta = (long)woodProduction - woodUsage;
      long fishDelta = (long)fishProduction - fishUsage;
      long cropDelta = (long)cropsProduction - cropsUsage;
      lines.add(Component.literal("Overall Cost (per hour):").withStyle(ChatFormatting.GRAY));
      lines.add(
         Component.literal(
               "%.1fk Emeralds (%.1f%%)"
                  .formatted((double)emeraldUsage / 1000.0, emeraldProduction > 0 ? (double)emeraldUsage / (double)emeraldProduction * 100.0 : 0.0)
            )
            .withStyle(ChatFormatting.GREEN)
            .append(
               Component.literal(" [%s%.1fk]".formatted(emeraldDelta >= 0L ? "+" : "", (double)emeraldDelta / 1000.0))
                  .withStyle(emeraldDelta >= 0L ? ChatFormatting.BLUE : ChatFormatting.RED)
            )
      );
      lines.add(
         Component.literal(
               "Ⓑ %.1fk Ore (%.1f%%)".formatted((double)oreUsage / 1000.0, oreProduction > 0 ? (double)oreUsage / (double)oreProduction * 100.0 : 0.0)
            )
            .withStyle(ChatFormatting.WHITE)
            .append(
               Component.literal(" [%s%.1fk]".formatted(oreDelta >= 0L ? "+" : "", (double)oreDelta / 1000.0))
                  .withStyle(oreDelta >= 0L ? ChatFormatting.BLUE : ChatFormatting.RED)
            )
      );
      lines.add(
         Component.literal(
               "Ⓒ %.1fk Wood (%.1f%%)".formatted((double)woodUsage / 1000.0, woodProduction > 0 ? (double)woodUsage / (double)woodProduction * 100.0 : 0.0)
            )
            .withStyle(ChatFormatting.GOLD)
            .append(
               Component.literal(" [%s%.1fk]".formatted(woodDelta >= 0L ? "+" : "", (double)woodDelta / 1000.0))
                  .withStyle(woodDelta >= 0L ? ChatFormatting.BLUE : ChatFormatting.RED)
            )
      );
      lines.add(
         Component.literal(
               "Ⓚ %.1fk Fish (%.1f%%)".formatted((double)fishUsage / 1000.0, fishProduction > 0 ? (double)fishUsage / (double)fishProduction * 100.0 : 0.0)
            )
            .withStyle(ChatFormatting.AQUA)
            .append(
               Component.literal(" [%s%.1fk]".formatted(fishDelta >= 0L ? "+" : "", (double)fishDelta / 1000.0))
                  .withStyle(fishDelta >= 0L ? ChatFormatting.BLUE : ChatFormatting.RED)
            )
      );
      lines.add(
         Component.literal(
               "Ⓙ %.1fk Crops (%.1f%%)"
                  .formatted((double)cropsUsage / 1000.0, cropsProduction > 0 ? (double)cropsUsage / (double)cropsProduction * 100.0 : 0.0)
            )
            .withStyle(ChatFormatting.YELLOW)
            .append(
               Component.literal(" [%s%.1fk]".formatted(cropDelta >= 0L ? "+" : "", (double)cropDelta / 1000.0))
                  .withStyle(cropDelta >= 0L ? ChatFormatting.BLUE : ChatFormatting.RED)
            )
      );
      RenderUtils.renderTooltip(g, lines, x, y);
   }

   private String formatShort(long num) {
      return Math.abs(num) >= 1000L ? String.format(Locale.ROOT, "%.1fk", (double)num / 1000.0) : String.valueOf(num);
   }

   private static void addResourceIcons(List<Identifier> list, Identifier icon, int amount) {
      if (amount > 0) {
         int count = amount > 3600 ? 2 : 1;

         for (int i = 0; i < count; i++) {
            list.add(icon);
         }
      }
   }

   private int getEffectiveUpgradeLevel(EconomySandboxData.SandboxUpgrade upgrade) {
      int minLevel = Integer.MAX_VALUE;

      for (String tName : this.sandboxState.getSelectedTerritories()) {
         EconomyTerritoryState s = this.sandboxState.getTerritory(tName);
         if (s != null) {
            minLevel = Math.min(minLevel, s.getUpgradeLevel(upgrade));
         }
      }

      return minLevel == Integer.MAX_VALUE ? 0 : minLevel;
   }

   private void renderUpgradeOverlay(GuiGraphics g, int mouseX, int mouseY) {
      this.hoveredSlotTooltip = null;
      if (this.upgradeOverlayOpen && !this.sandboxState.getSelectedTerritories().isEmpty()) {
         int slotSize = 24;
         int slotSpacing = 6;
         int rowHeight = slotSize + 6;
         int padX = 14;
         int padTop = 30;
         int padBottom = 110;
         int maxCols = 7;
         int panelW = padX * 2 + maxCols * slotSize + (maxCols - 1) * slotSpacing;
         int panelH = padTop + 4 * rowHeight + padBottom;
         int px = this.width - panelW - 12;
         int py = (int)(this.renderY + this.renderedBorderYOffset) + 4;
         Render2D.surface(g, new UiRect(px, py, panelW, panelH), -16777216, -13948113);
         Render2D.surface(g, new UiRect(px, py, panelW, 22), -15724525, -13948113);
         String primaryName = this.sandboxState.getSelectedTerritories().iterator().next();
         String title = this.sandboxState.getSelectedTerritories().size() == 1
            ? primaryName
            : "Selected (" + this.sandboxState.getSelectedTerritories().size() + ")";
         String fullTitle = title + " - Upgrades";
         int maxTitleW = panelW - 32;
         if (this.font.width(fullTitle) > maxTitleW) {
            fullTitle = this.font.plainSubstrByWidth(fullTitle, maxTitleW - 10) + "...";
         }

         g.drawString(this.font, fullTitle, px + 8, py + 7, -1, false);
         int closeX = px + panelW - 16;
         int closeY = py + 5;
         boolean hoverClose = mouseX >= closeX && mouseX <= closeX + 12 && mouseY >= closeY && mouseY <= closeY + 12;
         g.drawString(this.font, "✕", closeX, closeY + 1, hoverClose ? -43691 : -5592406, false);

         for (EconomySandboxScreen.UpgradeSlotDef slot : UPGRADE_SLOTS) {
            int sx = px + padX + slot.col * (slotSize + slotSpacing);
            int sy = py + padTop + slot.row * rowHeight;
            boolean hovered = mouseX >= sx && mouseX < sx + slotSize && mouseY >= sy && mouseY < sy + slotSize;
            int slotBg = hovered ? -13948113 : -15724525;
            int slotBorder = hovered ? -12961218 : -13948113;
            Render2D.surface(g, new UiRect(sx, sy, slotSize, slotSize), slotBg, slotBorder);
            RenderUtils.drawScalingTexturedRect(g, slot.iconTexture, (float)(sx + 2), (float)(sy + 2), (float)(slotSize - 4), (float)(slotSize - 4), 16, 16);
            int curLevel = this.getEffectiveUpgradeLevel(slot.upgrade);
            String lvlText = String.valueOf(curLevel);
            int tw = this.font.width(lvlText);
            g.drawString(this.font, lvlText, sx + slotSize - tw - 1, sy + slotSize - 9, curLevel > 0 ? -171 : -5592406, true);
            if (hovered) {
               this.hoveredSlotTooltip = this.buildUpgradeTooltip(slot, curLevel);
            }
         }

         int bottomSectionY = py + padTop + 4 * rowHeight + 6;
         g.fill(px + 8, bottomSectionY, px + panelW - 8, bottomSectionY + 1, -13948113);
         bottomSectionY += 7;
         int btnH = 16;
         int bx = px + padX;
         boolean isSingleSelected = this.sandboxState.getSelectedTerritories().size() == 1;
         boolean selectedIsHq = isSingleSelected && this.sandboxState.getSelectedTerritories().iterator().next().equals(this.sandboxState.getHqTerritory());
         String hqBtnLabel = selectedIsHq ? "Unset HQ" : "Set HQ";
         int hqBtnW = this.font.width(hqBtnLabel) + 14;
         boolean hoverHQ = mouseX >= bx && mouseX <= bx + hqBtnW && mouseY >= bottomSectionY && mouseY <= bottomSectionY + btnH;
         Render2D.surface(g, new UiRect(bx, bottomSectionY, hqBtnW, btnH), hoverHQ ? -13948113 : -15724525, hoverHQ ? -10496 : -13948113);
         g.drawString(
            this.font, hqBtnLabel, bx + (hqBtnW - this.font.width(hqBtnLabel)) / 2, bottomSectionY + (btnH - 9) / 2 + 1, hoverHQ ? -10496 : -3355444, false
         );
         bx += hqBtnW + 8;
         String selTreasStr = this.getSelectedTreasuryLabel();
         String selTreasLabel = "Treasury: " + selTreasStr;
         int selTreasW = this.font.width(selTreasLabel) + 12;
         boolean hoverSelTreas = mouseX >= bx && mouseX <= bx + selTreasW && mouseY >= bottomSectionY && mouseY <= bottomSectionY + btnH;
         Render2D.surface(g, new UiRect(bx, bottomSectionY, selTreasW, btnH), hoverSelTreas ? -13948113 : -15724525, hoverSelTreas ? -12961218 : -13948113);
         g.drawString(this.font, selTreasLabel, bx + (selTreasW - this.font.width(selTreasLabel)) / 2, bottomSectionY + (btnH - 9) / 2 + 1, -5570646, false);
         bottomSectionY += btnH + 6;
         bx = px + padX;
         int[] actionWidths = new int[]{28, 34, 46, 38, 40};
         String[] actionLabels = new String[]{"All", "None", "Remove", "Reset", "Clear"};

         for (int i = 0; i < actionLabels.length; i++) {
            String lbl = actionLabels[i];
            int bw = actionWidths[i];
            boolean hov = mouseX >= bx && mouseX <= bx + bw && mouseY >= bottomSectionY && mouseY <= bottomSectionY + btnH;
            int fill = hov ? -13948113 : -15724525;
            int border = hov ? -12961218 : -13948113;
            Render2D.surface(g, new UiRect(bx, bottomSectionY, bw, btnH), fill, border);
            g.drawString(this.font, lbl, bx + (bw - this.font.width(lbl)) / 2, bottomSectionY + (btnH - 9) / 2 + 1, hov ? -1 : -3355444, false);
            bx += bw + 5;
         }

         bottomSectionY += btnH + 8;
         g.drawString(this.font, "L-Click: +1 | R-Click: -1 | Shift: ±5 (upgrades)", px + 10, bottomSectionY, -5592406, false);
         g.drawString(this.font, "ESC or '✕' to close", px + 10, bottomSectionY + 10, -10066330, false);
      }
   }

   private String getSelectedTreasuryLabel() {
      if (this.sandboxState.getSelectedTerritories().isEmpty()) {
         return "—";
      } else {
         EconomySandboxData.TreasuryTier first = null;
         boolean mixed = false;

         for (String tName : this.sandboxState.getSelectedTerritories()) {
            EconomyTerritoryState s = this.sandboxState.getTerritory(tName);
            EconomySandboxData.TreasuryTier t = s != null ? s.getTreasury() : null;
            if (t == null) {
               t = this.sandboxState.getDefaultTreasury();
            }

            if (first == null) {
               first = t;
            } else if (first != t) {
               mixed = true;
               break;
            }
         }

         if (mixed) {
            return "Mixed";
         } else {
            return first != null ? first.getDisplayName() : "—";
         }
      }
   }

   private List<Component> buildUpgradeTooltip(EconomySandboxScreen.UpgradeSlotDef slot, int curLevel) {
      EconomySandboxData.SandboxUpgrade upgrade = slot.upgrade;
      List<Component> tip = new ArrayList<>();
      tip.add(
         Component.literal(upgrade.getDisplayName() + " [Lv. %d/%d]".formatted(curLevel, slot.maxLevel))
            .withStyle(new ChatFormatting[]{ChatFormatting.GOLD, ChatFormatting.BOLD})
      );
      tip.add(Component.literal(upgrade.getDescription()).withStyle(ChatFormatting.GRAY));
      tip.add(Component.literal(""));
      tip.add(Component.literal("Current: " + upgrade.formatBonus(curLevel)).withStyle(ChatFormatting.GREEN));
      if (curLevel < slot.maxLevel) {
         long nextCost = upgrade.getCost(curLevel + 1);
         tip.add(
            Component.literal(
                  "Next Lv: "
                     + upgrade.formatBonus(curLevel + 1)
                     + " (Cost: %s %s/h)".formatted(this.formatShort(nextCost), upgrade.getCostResource().getName())
               )
               .withStyle(ChatFormatting.AQUA)
         );
      } else {
         tip.add(Component.literal("★ Maximum Level Reached").withStyle(ChatFormatting.YELLOW));
      }

      long curCost = upgrade.getCost(curLevel);
      if (curCost > 0L) {
         tip.add(Component.literal("Upkeep: %s %s/h".formatted(this.formatShort(curCost), upgrade.getCostResource().getName())).withStyle(ChatFormatting.RED));
      }

      tip.add(Component.literal(""));
      tip.add(Component.literal("Left-Click: +1 | Right-Click: -1").withStyle(ChatFormatting.YELLOW));
      tip.add(Component.literal("Shift + Click: ±5").withStyle(ChatFormatting.YELLOW));
      if (this.sandboxState.getSelectedTerritories().size() > 1) {
         tip.add(
            Component.literal("(Applies to all %d selected territories)".formatted(this.sandboxState.getSelectedTerritories().size()))
               .withStyle(ChatFormatting.LIGHT_PURPLE)
         );
      }

      return tip;
   }

   private boolean handleUpgradeOverlayClick(int mx, int my, int button) {
      if (this.upgradeOverlayOpen && !this.sandboxState.getSelectedTerritories().isEmpty()) {
         int slotSize = 24;
         int slotSpacing = 6;
         int rowHeight = slotSize + 6;
         int padX = 14;
         int padTop = 30;
         int padBottom = 110;
         int maxCols = 7;
         int panelW = padX * 2 + maxCols * slotSize + (maxCols - 1) * slotSpacing;
         int panelH = padTop + 4 * rowHeight + padBottom;
         int px = this.width - panelW - 12;
         int py = (int)(this.renderY + this.renderedBorderYOffset) + 4;
         if (mx >= px && mx <= px + panelW && my >= py && my <= py + panelH) {
            int closeX = px + panelW - 16;
            int closeY = py + 5;
            if (mx >= closeX && mx <= closeX + 12 && my >= closeY && my <= closeY + 12) {
               this.upgradeOverlayOpen = false;
               return true;
            } else {
               boolean shift = GLFW.glfwGetKey(Minecraft.getInstance().getWindow().handle(), 340) == 1
                  || GLFW.glfwGetKey(Minecraft.getInstance().getWindow().handle(), 344) == 1;

               for (EconomySandboxScreen.UpgradeSlotDef slot : UPGRADE_SLOTS) {
                  int sx = px + padX + slot.col * (slotSize + slotSpacing);
                  int sy = py + padTop + slot.row * rowHeight;
                  if (mx >= sx && mx < sx + slotSize && my >= sy && my < sy + slotSize) {
                     int curLvl = this.getEffectiveUpgradeLevel(slot.upgrade);
                     int step = shift ? 5 : 1;
                     int newLvl = curLvl;
                     if (button == 0) {
                        newLvl = Math.min(slot.maxLevel, curLvl + step);
                     } else if (button == 1) {
                        newLvl = Math.max(0, curLvl - step);
                     }

                     if (newLvl != curLvl) {
                        for (String tName : this.sandboxState.getSelectedTerritories()) {
                           EconomyTerritoryState s = this.sandboxState.getTerritory(tName);
                           if (s != null) {
                              s.setUpgradeLevel(slot.upgrade, newLvl);
                           }
                        }

                        this.sandboxState.invalidateDistanceCache();
                        this.persist();
                     }

                     return true;
                  }
               }

               int bottomSectionY = py + padTop + 4 * rowHeight + 6 + 7;
               int btnH = 16;
               int bx = px + padX;
               boolean isSingleSelected = this.sandboxState.getSelectedTerritories().size() == 1;
               boolean selectedIsHq = isSingleSelected
                  && this.sandboxState.getSelectedTerritories().iterator().next().equals(this.sandboxState.getHqTerritory());
               String hqBtnLabel = selectedIsHq ? "Unset HQ" : "Set HQ";
               int hqBtnW = this.font.width(hqBtnLabel) + 14;
               if (mx >= bx && mx <= bx + hqBtnW && my >= bottomSectionY && my <= bottomSectionY + btnH) {
                  if (isSingleSelected) {
                     String sel = this.sandboxState.getSelectedTerritories().iterator().next();
                     this.sandboxState.toggleHq(sel);
                     this.sandboxState.invalidateDistanceCache();
                     this.persist();
                  }

                  return true;
               } else {
                  bx += hqBtnW + 8;
                  String selTreasStr = this.getSelectedTreasuryLabel();
                  String selTreasLabel = "Treasury: " + selTreasStr;
                  int selTreasW = this.font.width(selTreasLabel) + 12;
                  if (mx >= bx && mx <= bx + selTreasW && my >= bottomSectionY && my <= bottomSectionY + btnH) {
                     for (String tNamex : this.sandboxState.getSelectedTerritories()) {
                        EconomyTerritoryState s = this.sandboxState.getTerritory(tNamex);
                        if (s != null) {
                           EconomySandboxData.TreasuryTier cur = s.getTreasury() != null ? s.getTreasury() : this.sandboxState.getDefaultTreasury();
                           EconomySandboxData.TreasuryTier nextT = button == 1 ? cur.prev() : cur.next();
                           s.setTreasury(nextT);
                        }
                     }

                     this.persist();
                     return true;
                  } else {
                     bottomSectionY += btnH + 6;
                     bx = px + padX;
                     int[] actionWidths = new int[]{28, 34, 46, 38, 40};
                     String[] actionLabels = new String[]{"All", "None", "Remove", "Reset", "Clear"};

                     for (int i = 0; i < actionLabels.length; i++) {
                        int bw = actionWidths[i];
                        if (mx >= bx && mx <= bx + bw && my >= bottomSectionY && my <= bottomSectionY + btnH) {
                           String nextT = actionLabels[i];
                           switch (nextT) {
                              case "All":
                                 this.sandboxState.selectAll();
                                 this.persist();
                                 break;
                              case "None":
                                 this.sandboxState.selectNone();
                                 this.persist();
                                 break;
                              case "Remove":
                                 this.sandboxState.removeSelected();
                                 this.upgradeOverlayOpen = false;
                                 this.persist();
                                 break;
                              case "Reset":
                                 this.sandboxState.resetSelected();
                                 this.persist();
                                 break;
                              case "Clear":
                                 this.modal = EconomySandboxScreen.ModalMode.CLEAR_CONFIRM;
                           }

                           return true;
                        }

                        bx += bw + 5;
                     }

                     return true;
                  }
               }
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private void renderTopBar(GuiGraphics g, int mouseX, int mouseY) {
   }

   private int drawTopButton(GuiGraphics g, int mouseX, int mouseY, int x, int y, int w, int h, String text) {
      return this.drawTopButton(g, mouseX, mouseY, x, y, w, h, text, null);
   }

   private int drawTopButton(GuiGraphics g, int mouseX, int mouseY, int x, int y, int w, int h, String text, Texture icon) {
      boolean hovered = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
      int fill = hovered ? -13948113 : -15724525;
      int border = hovered ? -12961218 : -13948113;
      int textCol = hovered ? -1 : -3355444;
      Render2D.surface(g, new UiRect(x, y, w, h), fill, border);
      int textX = x;
      int availableW = w;
      if (icon != null) {
         RenderUtils.drawTexturedRect(g, icon, (float)(x + 3), (float)(y + (h - icon.height()) / 2));
         textX = x + icon.width() + 4;
         availableW = w - (icon.width() + 4);
      }

      int tw = this.font.width(text);
      g.drawString(this.font, text, textX + (availableW - tw) / 2, y + (h - 9) / 2 + 1, textCol, false);
      return x + w + 5;
   }

   private void renderAutocompleteDropdown(GuiGraphics g, int mouseX, int mouseY) {
      int x = 125;
      int y = 37;
      int w = 180;
      int itemH = 16;
      int h = this.autocompleteMatches.size() * itemH + 4;
      Render2D.surface(g, new UiRect(x, y, w, h), -267119073, -13288884);

      for (int i = 0; i < this.autocompleteMatches.size(); i++) {
         String name = this.autocompleteMatches.get(i);
         int iy = y + 2 + i * itemH;
         boolean hovered = mouseX >= x && mouseX <= x + w && mouseY >= iy && mouseY <= iy + itemH;
         if (hovered) {
            g.fill(x + 2, iy, x + w - 2, iy + itemH, 1157627903);
         }

         boolean added = this.sandboxState.isAdded(name);
         String label = (added ? "✓ " : "+ ") + name;
         g.drawString(this.font, label, x + 6, iy + 4, added ? -16711800 : -1, false);
      }
   }

   private void renderTerritoryTooltip(GuiGraphics g, String terrName, int mouseX, int mouseY) {
      List<Component> lines = new ArrayList<>();
      boolean isAdded = this.sandboxState.isAdded(terrName);
      boolean isHq = terrName.equals(this.sandboxState.getHqTerritory());
      lines.add(Component.literal(terrName).withStyle(new ChatFormatting[]{ChatFormatting.WHITE, ChatFormatting.BOLD}));
      if (isAdded) {
         if (isHq) {
            lines.add(Component.literal("★ Guild Headquarters").withStyle(new ChatFormatting[]{ChatFormatting.GOLD, ChatFormatting.BOLD}));
         }

         int hops = this.sandboxState.getHqDistance(terrName);
         if (this.sandboxState.getHqTerritory() != null) {
            if (hops >= 0) {
               lines.add(Component.literal("HQ Distance: %d hops".formatted(hops)).withStyle(ChatFormatting.GRAY));
            } else {
               lines.add(Component.literal("⚠ Cut off / Disconnected from HQ").withStyle(ChatFormatting.RED));
            }
         }

         EconomyTerritoryState terrState = this.sandboxState.getTerritory(terrName);
         double bonus = this.sandboxState.getTreasuryBonus(terrName);
         EconomySandboxData.TreasuryTier treasury = terrState != null && terrState.getTreasury() != null
            ? terrState.getTreasury()
            : this.sandboxState.getDefaultTreasury();
         lines.add(Component.literal("Treasury: %s (+%.1f%%)".formatted(treasury.getDisplayName(), bonus * 100.0)).withStyle(ChatFormatting.YELLOW));
         lines.add(Component.literal(""));
         lines.add(Component.literal("Production:").withStyle(ChatFormatting.GRAY));

         for (GuildResource res : GuildResource.values()) {
            int prod = this.sandboxState.getTerritoryProduction(terrName, res);
            int cap = this.sandboxState.getTerritoryStorageCap(terrName, res);
            if (prod > 0 || cap > 0) {
               lines.add(
                  Component.literal("%s %s: +%d/h (0/%d)".formatted(res.getPrettySymbol().trim(), res.getName(), prod, cap)).withStyle(ChatFormatting.WHITE)
               );
            }
         }

         lines.add(Component.literal(""));
         lines.add(Component.literal("Total Upkeep:").withStyle(ChatFormatting.GRAY));

         for (GuildResource resx : GuildResource.values()) {
            long usage = this.sandboxState.getTerritoryUsage(terrName, resx);
            if (usage > 0L) {
               lines.add(
                  Component.literal("%s %s: %s/h".formatted(resx.getPrettySymbol().trim(), resx.getName(), this.formatShort(usage)))
                     .withStyle(ChatFormatting.RED)
               );
            }
         }

         if (terrState != null) {
            try {
               Map<TerritoryUpgrade, Integer> upgradeMap = new EnumMap<>(TerritoryUpgrade.class);
               upgradeMap.put(TerritoryUpgrade.DAMAGE, terrState.getUpgradeLevel(EconomySandboxData.SandboxUpgrade.DAMAGE));
               upgradeMap.put(TerritoryUpgrade.ATTACK, terrState.getUpgradeLevel(EconomySandboxData.SandboxUpgrade.ATTACK));
               upgradeMap.put(TerritoryUpgrade.HEALTH, terrState.getUpgradeLevel(EconomySandboxData.SandboxUpgrade.HEALTH));
               upgradeMap.put(TerritoryUpgrade.DEFENCE, terrState.getUpgradeLevel(EconomySandboxData.SandboxUpgrade.DEFENCE));
               TowerLinks links = TowerLinks.count(terrName, isHq, name -> {
                  TerritoryBase basex = TerritoryBaseManager.getTerritory(name);
                  return basex == null ? null : basex.connections();
               }, this.sandboxState::isAdded);
               TerritoryCombatStats stats = TerritoryUtils.estimateStats(upgradeMap, links);
               String diffName = terrState.getDefenseDifficultyName();
               lines.add(Component.literal(""));
               lines.add(Component.literal("Total Stats (%s):".formatted(diffName)).withStyle(ChatFormatting.GOLD));
               lines.add(Component.literal(links.label() + " · " + links.effect()).withStyle(ChatFormatting.GRAY));
               String dmgLine = "Damage: %s - %s (%.1f)".formatted(formatStatNum(stats.minDamage()), formatStatNum(stats.maxDamage()), stats.attackSpeed());
               lines.add(Component.literal("Ⓑ ").withStyle(ChatFormatting.WHITE).append(Component.literal(dmgLine).withStyle(ChatFormatting.WHITE)));
               lines.add(
                  Component.literal("Ⓑ ")
                     .withStyle(ChatFormatting.WHITE)
                     .append(Component.literal("Damage per Second: %s".formatted(formatStatNum(stats.averageDps()))).withStyle(ChatFormatting.WHITE))
               );
               String healthLine = "Health: %s (%.1f%%)".formatted(formatStatNum(stats.health()), stats.defence() * 100.0);
               lines.add(Component.literal("Ⓒ ").withStyle(ChatFormatting.GOLD).append(Component.literal(healthLine).withStyle(ChatFormatting.GOLD)));
               String ehpStr = Double.isInfinite(stats.ehp()) ? "∞" : formatStatNum(stats.ehp());
               lines.add(
                  Component.literal("Ⓚ ")
                     .withStyle(ChatFormatting.AQUA)
                     .append(Component.literal("Effective Health: %s".formatted(ehpStr)).withStyle(ChatFormatting.AQUA))
               );
            } catch (Exception var20) {
            }
         }

         lines.add(Component.literal(""));
         lines.add(Component.literal("R-Click to open upgrade menu").withStyle(ChatFormatting.DARK_GRAY));
      } else {
         lines.add(Component.literal("Not added to sandbox").withStyle(ChatFormatting.DARK_GRAY));
         TerritoryBase base = TerritoryBaseManager.getTerritory(terrName);
         if (base != null) {
            for (GuildResource resxx : GuildResource.values()) {
               int p = base.getProduction(resxx);
               if (p > 0) {
                  lines.add(Component.literal("Base %s: %d/h".formatted(resxx.getName(), p)).withStyle(ChatFormatting.GRAY));
               }
            }
         }

         lines.add(Component.literal(""));
         lines.add(Component.literal("[+] Click on map to add to Sandbox").withStyle(ChatFormatting.GREEN));
      }

      RenderUtils.renderTooltip(g, lines, mouseX + 12, mouseY);
   }

   private static String formatStatNum(double val) {
      if (val >= 1000000.0) {
         return String.format(Locale.ROOT, "%.1fM", val / 1000000.0);
      } else {
         return val >= 1000.0 ? String.format(Locale.ROOT, "%,.0f", val) : String.format(Locale.ROOT, "%.0f", val);
      }
   }

   private void renderModal(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      g.fill(0, 0, this.width, this.height, -2013265920);
      switch (this.modal) {
         case TRIBUTES:
            this.renderTributesModal(g, mouseX, mouseY);
         case LOADOUTS:
         default:
            break;
         case SAVES:
            this.renderSavesModal(g, mouseX, mouseY);
            break;
         case CLEAR_CONFIRM:
            this.renderClearConfirmModal(g, mouseX, mouseY);
            break;
         case SHARE_STRING:
            this.renderShareStringModal(g, mouseX, mouseY);
            break;
         case PROMPT_INPUT:
            this.renderPromptModal(g, mouseX, mouseY);
      }
   }

   private void renderTributesModal(GuiGraphics g, int mouseX, int mouseY) {
      int w = 260;
      int h = 180;
      int x = (this.width - w) / 2;
      int y = (this.height - h) / 2;
      Render2D.surface(g, new UiRect(x, y, w, h), -16777216, -13948113);
      g.drawString(this.font, "Guild Tributes", x + 12, y + 10, -1, false);
      g.drawString(this.font, "Positive = received (+), Negative = sent (-)", x + 12, y + 22, -5592406, false);
      int curY = y + 36;

      for (GuildResource res : GuildResource.values()) {
         g.drawString(this.font, res.getPrettySymbol() + " " + res.getName() + ":", x + 16, curY + 3, -1, false);
         EditBox box = this.tributeInputBoxes.get(res);
         if (box != null) {
            int boxX = x + 160;
            Render2D.surface(g, new UiRect(boxX, curY, 80, 14), -15658735, box.isFocused() ? -1 : 1728053247);
            GuiStyle.layoutBorderlessEditBox(box, this.font, boxX + 4, curY + 1, 72, 14);
            box.render(g, mouseX, mouseY, 0.0F);
         }

         curY += 18;
      }

      int btnY = y + h - 24;
      this.drawTopButton(g, mouseX, mouseY, x + 12, btnY, 65, 16, "Apply");
      this.drawTopButton(g, mouseX, mouseY, x + 85, btnY, 80, 16, "Reset to 0");
      this.drawTopButton(g, mouseX, mouseY, x + 175, btnY, 65, 16, "Cancel");
   }

   private void renderChestLoadoutsModal(GuiGraphics g, int mouseX, int mouseY) {
      int slotSize = 20;
      int slotSpacing = 2;
      int cols = 9;
      int rows = 3;
      int gridW = cols * slotSize + (cols - 1) * slotSpacing;
      int gridH = rows * slotSize + (rows - 1) * slotSpacing;
      int w = 240;
      int h = 145;
      int x = (this.width - w) / 2;
      int y = (this.height - h) / 2;
      Render2D.surface(g, new UiRect(x, y, w, h), -16777216, -13948113);
      g.drawString(this.font, "Territory Defenses Loadouts", x + 12, y + 10, -1, false);
      g.drawString(this.font, "Chest slots: Click to save or bulk-apply", x + 12, y + 22, -5592406, false);
      int startX = x + (w - gridW) / 2;
      int startY = y + 36;

      for (int i = 0; i < 27; i++) {
         int r = i / cols;
         int c = i % cols;
         int sx = startX + c * (slotSize + slotSpacing);
         int sy = startY + r * (slotSize + slotSpacing);
         boolean isHovered = mouseX >= sx && mouseX <= sx + slotSize && mouseY >= sy && mouseY <= sy + slotSize;
         boolean isSel = this.selectedLoadoutSlotIndex == i;
         int bg = isSel ? -13939669 : (isHovered ? -13421773 : -15461356);
         int border = isSel ? -16711800 : (isHovered ? -1 : -12303292);
         Render2D.surface(g, new UiRect(sx, sy, slotSize, slotSize), bg, border);
         TerritoryLoadoutManager.TerritoryLoadoutSlot slot = TerritoryLoadoutManager.getSlot(i);
         if (slot != null && slot.isConfigured()) {
            g.renderItem(new ItemStack(Items.IRON_CHESTPLATE), sx + 2, sy + 2);
         }

         if (isHovered) {
            if (slot != null && slot.isConfigured()) {
               List<Component> lines = new ArrayList<>();
               lines.add(Component.literal(slot.name).withStyle(new ChatFormatting[]{ChatFormatting.BOLD, ChatFormatting.GREEN}));
               lines.add(Component.literal("(left click to select territories & apply with [ENTER])").withStyle(ChatFormatting.YELLOW));
               lines.add(Component.literal("(right click to rename, shift+right click to clear)").withStyle(ChatFormatting.AQUA));
               if (slot.treasury != null) {
                  lines.add(Component.literal("Treasury: " + slot.treasury.getDisplayName()).withStyle(ChatFormatting.GOLD));
               }

               lines.add(Component.empty());
               lines.add(Component.literal("Defenses:").withStyle(ChatFormatting.GRAY));
               boolean any = false;

               for (EconomySandboxData.SandboxUpgrade u : EconomySandboxData.SandboxUpgrade.values()) {
                  int lvl = slot.upgrades.getOrDefault(u, 0);
                  if (lvl > 0) {
                     any = true;
                     lines.add(Component.literal(" • " + u.getDisplayName() + ": " + lvl).withStyle(ChatFormatting.WHITE));
                  }
               }

               if (!any) {
                  lines.add(Component.literal(" • (None)").withStyle(ChatFormatting.DARK_GRAY));
               }

               this.hoveredSlotTooltip = lines;
            } else {
               this.hoveredSlotTooltip = List.of(
                  Component.literal("Empty loadout").withStyle(new ChatFormatting[]{ChatFormatting.BOLD, ChatFormatting.WHITE}),
                  Component.literal("(left click)").withStyle(ChatFormatting.GRAY),
                  Component.empty(),
                  Component.literal("click to sellect a pre-configured").withStyle(ChatFormatting.GRAY),
                  Component.literal("territory and save it's current").withStyle(ChatFormatting.GRAY),
                  Component.literal("defenses").withStyle(ChatFormatting.GRAY)
               );
            }
         }
      }

      int btnY = startY + gridH + 10;
      boolean hasSelSlot = this.selectedLoadoutSlotIndex >= 0
         && this.selectedLoadoutSlotIndex < 27
         && TerritoryLoadoutManager.getSlot(this.selectedLoadoutSlotIndex) != null
         && TerritoryLoadoutManager.getSlot(this.selectedLoadoutSlotIndex).isConfigured();
      if (hasSelSlot) {
         this.drawTopButton(g, mouseX, mouseY, x + 12, btnY, 95, 16, "Apply to Sel.");
         this.drawTopButton(g, mouseX, mouseY, x + 112, btnY, 55, 16, "Rename");
         this.drawTopButton(g, mouseX, mouseY, x + 172, btnY, 56, 16, "Close");
      } else {
         this.drawTopButton(g, mouseX, mouseY, x + w - 66, btnY, 54, 16, "Close");
      }
   }

   private void renderSavesModal(GuiGraphics g, int mouseX, int mouseY) {
      int slotSize = 20;
      int slotSpacing = 2;
      int cols = 9;
      int rows = 3;
      int gridW = cols * slotSize + (cols - 1) * slotSpacing;
      int gridH = rows * slotSize + (rows - 1) * slotSpacing;
      int w = 250;
      int h = 190;
      int x = (this.width - w) / 2;
      int y = (this.height - h) / 2;
      Render2D.surface(g, new UiRect(x, y, w, h), -16777216, -13948113);
      g.drawString(this.font, "Eco Loadouts", x + 12, y + 10, -1, false);
      g.drawString(this.font, "L: Load | R: Delete | Shift+L: Share | Shift+R: Rename", x + 12, y + 22, -5592406, false);
      int startX = x + (w - gridW) / 2;
      int startY = y + 36;

      for (int i = 0; i < 27; i++) {
         int r = i / cols;
         int c = i % cols;
         int sx = startX + c * (slotSize + slotSpacing);
         int sy = startY + r * (slotSize + slotSpacing);
         boolean isHovered = mouseX >= sx && mouseX <= sx + slotSize && mouseY >= sy && mouseY <= sy + slotSize;
         boolean isSel = this.selectedSaveSlotIndex == i;
         int bg = isSel ? -14931124 : (isHovered ? -13948113 : -15724525);
         int border = isSel ? -16711800 : (isHovered ? -1 : -13948113);
         Render2D.surface(g, new UiRect(sx, sy, slotSize, slotSize), bg, border);
         EcoSaveManager.EcoSaveSlot slot = EcoSaveManager.getSlot(i);
         if (slot != null && slot.isConfigured()) {
            g.renderItem(new ItemStack(Items.WRITABLE_BOOK), sx + 2, sy + 2);
         }

         if (isHovered) {
            if (slot != null && slot.isConfigured()) {
               List<Component> lines = new ArrayList<>();
               lines.add(Component.literal(slot.name).withStyle(new ChatFormatting[]{ChatFormatting.BOLD, ChatFormatting.AQUA}));
               lines.add(Component.literal("Left Click: Load").withStyle(ChatFormatting.GREEN));
               lines.add(Component.literal("Right Click: Delete").withStyle(ChatFormatting.RED));
               lines.add(Component.literal("Shift + Left Click: Copy Share Code").withStyle(ChatFormatting.GOLD));
               lines.add(Component.literal("Shift + Right Click: Rename").withStyle(ChatFormatting.YELLOW));
               lines.add(Component.empty());
               lines.add(Component.literal("Territories: " + slot.territories.size()).withStyle(ChatFormatting.WHITE));
               if (slot.defaultTreasury != null) {
                  lines.add(Component.literal("Treasury: " + slot.defaultTreasury).withStyle(ChatFormatting.GRAY));
               }

               this.hoveredSlotTooltip = lines;
            } else {
               this.hoveredSlotTooltip = List.of(
                  Component.literal("Empty Slot " + (i + 1)).withStyle(new ChatFormatting[]{ChatFormatting.BOLD, ChatFormatting.WHITE}),
                  Component.literal("Left Click: Save current setup here").withStyle(ChatFormatting.GREEN)
               );
            }
         }
      }

      int btnY1 = startY + gridH + 8;
      boolean hasSelSlot = this.selectedSaveSlotIndex >= 0
         && this.selectedSaveSlotIndex < 27
         && EcoSaveManager.getSlot(this.selectedSaveSlotIndex) != null
         && EcoSaveManager.getSlot(this.selectedSaveSlotIndex).isConfigured();
      if (hasSelSlot) {
         this.drawTopButton(g, mouseX, mouseY, x + 12, btnY1, 52, 15, "Load");
         this.drawTopButton(g, mouseX, mouseY, x + 68, btnY1, 52, 15, "Share");
         this.drawTopButton(g, mouseX, mouseY, x + 124, btnY1, 54, 15, "Rename");
         this.drawTopButton(g, mouseX, mouseY, x + 182, btnY1, 56, 15, "Delete");
      }

      int btnY2 = btnY1 + 20;
      this.drawTopButton(g, mouseX, mouseY, x + 12, btnY2, 68, 15, "Import Code");
      this.drawTopButton(g, mouseX, mouseY, x + 84, btnY2, 66, 15, "Share Code");
      this.drawTopButton(g, mouseX, mouseY, x + 154, btnY2, 44, 15, "JSON");
      this.drawTopButton(g, mouseX, mouseY, x + w - 46, btnY2, 34, 15, "Close");
   }

   private void renderClearConfirmModal(GuiGraphics g, int mouseX, int mouseY) {
      int w = 250;
      int h = 95;
      int x = (this.width - w) / 2;
      int y = (this.height - h) / 2;
      Render2D.surface(g, new UiRect(x, y, w, h), -16777216, -43691);
      g.drawString(this.font, "Clear Sandbox Confirmation", x + 12, y + 12, -43691, false);
      g.drawString(this.font, "Are you sure you want to reset?", x + 12, y + 26, -1, false);
      g.drawString(this.font, "All territories & edits will be cleared.", x + 12, y + 38, -5592406, false);
      int btnY = y + 60;
      this.drawTopButton(g, mouseX, mouseY, x + 16, btnY, 100, 18, "Yes, Clear");
      this.drawTopButton(g, mouseX, mouseY, x + 134, btnY, 100, 18, "Cancel");
   }

   private void renderShareStringModal(GuiGraphics g, int mouseX, int mouseY) {
      int w = 300;
      int h = 130;
      int x = (this.width - w) / 2;
      int y = (this.height - h) / 2;
      Render2D.surface(g, new UiRect(x, y, w, h), -16777216, -13948113);
      g.drawString(this.font, "Share String Import / Export", x + 12, y + 10, -1, false);
      g.drawString(this.font, "Copy a local code or import an existing one.", x + 12, y + 22, -5592406, false);
      int inputX = x + 12;
      int inputY = y + 38;
      int inputW = w - 24;
      Render2D.surface(g, new UiRect(inputX, inputY, inputW, 18), -15658735, this.shareStringBox.isFocused() ? -1 : 1728053247);
      GuiStyle.layoutBorderlessEditBox(this.shareStringBox, this.font, inputX + 4, inputY + 1, inputW - 8, 18);
      this.shareStringBox.render(g, mouseX, mouseY, 0.0F);
      if (!this.shareStringFeedback.isEmpty()) {
         int col = this.shareStringSuccess ? -16711800 : -43691;
         g.drawString(this.font, this.shareStringFeedback, x + 12, y + 62, col, false);
      }

      int btnY = y + h - 28;
      this.drawTopButton(g, mouseX, mouseY, x + 12, btnY, 100, 18, "Copy to Clipboard");
      this.drawTopButton(g, mouseX, mouseY, x + 120, btnY, 95, 18, "Import / Apply");
      this.drawTopButton(g, mouseX, mouseY, x + 225, btnY, 63, 18, "Close");
   }

   private void renderPromptModal(GuiGraphics g, int mouseX, int mouseY) {
      int w = 280;
      int h = 110;
      int x = (this.width - w) / 2;
      int y = (this.height - h) / 2;
      Render2D.surface(g, new UiRect(x, y, w, h), -16777216, -13948113);
      g.drawString(this.font, this.promptTitle, x + 12, y + 10, -1, false);
      g.drawString(this.font, this.promptMessage, x + 12, y + 22, -5592406, false);
      int inputX = x + 12;
      int inputY = y + 42;
      int inputW = w - 24;
      Render2D.surface(g, new UiRect(inputX, inputY, inputW, 18), -15658735, this.promptInputBox.isFocused() ? -1 : 1728053247);
      GuiStyle.layoutBorderlessEditBox(this.promptInputBox, this.font, inputX + 4, inputY + 1, inputW - 8, 18);
      this.promptInputBox.render(g, mouseX, mouseY, 0.0F);
      int btnY = y + h - 28;
      this.drawTopButton(g, mouseX, mouseY, x + 12, btnY, 110, 18, "Confirm");
      this.drawTopButton(g, mouseX, mouseY, x + 158, btnY, 110, 18, "Cancel");
   }

   private boolean isMouseOverUI(int mouseX, int mouseY) {
      if (this.activeBulkLoadoutIndex != -1 && this.modal == EconomySandboxScreen.ModalMode.NONE) {
         int bw = 460;
         int bh = 34;
         int bx = (this.width - bw) / 2;
         int by = 12;
         if (mouseX >= bx && mouseX <= bx + bw && mouseY >= by && mouseY <= by + bh) {
            return true;
         }
      }

      if (mouseX <= 195 && mouseY >= 40 && mouseY <= 330) {
         return true;
      } else {
         for (MapButton button : this.mapButtons) {
            if (button.isMouseOver((double)mouseX, (double)mouseY)) {
               return true;
            }
         }

         int buttonBgY = (int)(this.renderHeight - this.renderedBorderYOffset - (float)Texture.MAP_BUTTONS_BACKGROUND_MIDDLE.height());
         if (mouseY >= buttonBgY - 2 && mouseY <= buttonBgY + Texture.MAP_BUTTONS_BACKGROUND_MIDDLE.height() + 2) {
            int totalW = this.mapButtons.size() * Texture.MAP_BUTTONS_BACKGROUND_MIDDLE.width() + 10;
            if ((float)mouseX >= this.centerX - (float)totalW / 2.0F && (float)mouseX <= this.centerX + (float)totalW / 2.0F) {
               return true;
            }
         }

         if (this.upgradeOverlayOpen && !this.sandboxState.getSelectedTerritories().isEmpty()) {
            int slotSize = 24;
            int slotSpacing = 6;
            int rowHeight = slotSize + 6;
            int padX = 14;
            int padTop = 30;
            int padBottom = 110;
            int maxCols = 7;
            int panelW = padX * 2 + maxCols * slotSize + (maxCols - 1) * slotSpacing;
            int panelH = padTop + 4 * rowHeight + padBottom;
            int px = this.width - panelW - 12;
            int py = (int)(this.renderY + this.renderedBorderYOffset) + 4;
            if (mouseX >= px && mouseX <= px + panelW && mouseY >= py && mouseY <= py + panelH) {
               return true;
            }
         }

         return false;
      }
   }

   public boolean doMouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
      int mx = (int)event.x();
      int my = (int)event.y();
      int button = event.button();
      if (this.modal != EconomySandboxScreen.ModalMode.NONE) {
         this.handleModalClick(mx, my, button);
         return true;
      } else {
         if (this.activeBulkLoadoutIndex != -1 && this.modal == EconomySandboxScreen.ModalMode.NONE) {
            int bw = 460;
            int bh = 34;
            int bx = (this.width - bw) / 2;
            int by = 12;
            int btnY = by + 6;
            if (this.isInside(mx, my, bx + bw - 150, btnY, 78, 20)) {
               this.applyActiveBulkLoadout();
               return true;
            }

            if (this.isInside(mx, my, bx + bw - 68, btnY, 58, 20)) {
               this.activeBulkLoadoutIndex = -1;
               return true;
            }

            if (this.isInside(mx, my, bx, by, bw, bh)) {
               return true;
            }
         }

         if (this.upgradeOverlayOpen && !this.sandboxState.getSelectedTerritories().isEmpty() && this.handleUpgradeOverlayClick(mx, my, button)) {
            return true;
         } else if (mx >= 10 && mx <= 195 && my >= 42 && my <= 330) {
            return true;
         } else {
            for (MapButton mapButton : this.mapButtons) {
               if (mapButton.isMouseOver((double)mx, (double)my)) {
                  return mapButton.mouseClicked(event, isDoubleClick);
               }
            }

            if (this.isMouseOverUI(mx, my)) {
               return true;
            } else {
               this.mouseDownX = (double)mx;
               this.mouseDownY = (double)my;
               this.isMapDragging = false;
               String clickedTerritory = this.findTerritoryAt(mx, my);
               if (clickedTerritory != null) {
                  if (this.activeBulkLoadoutIndex != -1) {
                     if (!this.sandboxState.isAdded(clickedTerritory)) {
                        this.sandboxState.addTerritory(clickedTerritory);
                        this.sandboxState.getSelectedTerritories().add(clickedTerritory);
                     } else if (this.sandboxState.getSelectedTerritories().contains(clickedTerritory)) {
                        this.sandboxState.getSelectedTerritories().remove(clickedTerritory);
                     } else {
                        this.sandboxState.getSelectedTerritories().add(clickedTerritory);
                     }

                     this.persist();
                     return true;
                  }

                  if (button == 1) {
                     if (!this.sandboxState.isAdded(clickedTerritory)) {
                        this.sandboxState.addTerritory(clickedTerritory);
                     }

                     if (!this.sandboxState.getSelectedTerritories().contains(clickedTerritory)) {
                        this.sandboxState.getSelectedTerritories().clear();
                        this.sandboxState.getSelectedTerritories().add(clickedTerritory);
                     }

                     this.upgradeOverlayOpen = true;
                     this.persist();
                     return true;
                  }

                  if (button == 0) {
                     if (!this.sandboxState.isAdded(clickedTerritory)) {
                        this.sandboxState.addTerritory(clickedTerritory);
                        this.sandboxState.getSelectedTerritories().add(clickedTerritory);
                     } else if (this.sandboxState.getSelectedTerritories().contains(clickedTerritory)) {
                        this.sandboxState.getSelectedTerritories().remove(clickedTerritory);
                        if (this.sandboxState.getSelectedTerritories().isEmpty()) {
                           this.upgradeOverlayOpen = false;
                        }
                     } else {
                        this.sandboxState.getSelectedTerritories().add(clickedTerritory);
                     }

                     this.persist();
                     return true;
                  }
               }

               return super.doMouseClicked(event, isDoubleClick);
            }
         }
      }
   }

   private boolean handleTopBarClick(int mx, int my, int button) {
      return false;
   }

   private void handleModalClick(int mx, int my, int button) {
      switch (this.modal) {
         case TRIBUTES:
            int wxxx = 260;
            int hxxx = 180;
            int xxxx = (this.width - wxxx) / 2;
            int yxxx = (this.height - hxxx) / 2;
            int btnYx = yxxx + hxxx - 24;

            for (EditBox b : this.tributeInputBoxes.values()) {
               b.setFocused(false);
            }

            int curY = yxxx + 36;

            for (GuildResource res : GuildResource.values()) {
               EditBox box = this.tributeInputBoxes.get(res);
               if (box != null && this.isInside(mx, my, xxxx + 160, curY, 80, 14)) {
                  box.setFocused(true);
               }

               curY += 18;
            }

            if (this.isInside(mx, my, xxxx + 12, btnYx, 65, 16)) {
               for (Entry<GuildResource, EditBox> entry : this.tributeInputBoxes.entrySet()) {
                  try {
                     int val = Integer.parseInt(entry.getValue().getValue().trim());
                     this.sandboxState.getTributes().put(entry.getKey(), val);
                  } catch (NumberFormatException var16) {
                  }
               }

               this.persist();
               this.modal = EconomySandboxScreen.ModalMode.NONE;
            } else if (this.isInside(mx, my, xxxx + 85, btnYx, 80, 16)) {
               for (Entry<GuildResource, EditBox> entry : this.tributeInputBoxes.entrySet()) {
                  entry.getValue().setValue("0");
                  this.sandboxState.getTributes().put(entry.getKey(), 0);
               }

               this.persist();
            } else if (this.isInside(mx, my, xxxx + 175, btnYx, 65, 16)) {
               this.modal = EconomySandboxScreen.ModalMode.NONE;
            }
            break;
         case LOADOUTS:
            this.handleChestLoadoutClick(mx, my, button);
            break;
         case SAVES:
            this.handleSavesModalClick(mx, my, button);
            break;
         case CLEAR_CONFIRM:
            int wxx = 250;
            int hxx = 95;
            int xxx = (this.width - wxx) / 2;
            int yxx = (this.height - hxx) / 2;
            int btnY = yxx + 60;
            if (this.isInside(mx, my, xxx + 16, btnY, 100, 18)) {
               this.sandboxState.clearAll();
               this.persist();
               this.modal = EconomySandboxScreen.ModalMode.NONE;
            } else if (this.isInside(mx, my, xxx + 134, btnY, 100, 18)) {
               this.modal = EconomySandboxScreen.ModalMode.NONE;
            }
            break;
         case SHARE_STRING:
            int wx = 300;
            int hx = 130;
            int xx = (this.width - wx) / 2;
            int yx = (this.height - hx) / 2;
            int inputXx = xx + 12;
            int inputYx = yx + 38;
            int inputWx = wx - 24;
            if (this.isInside(mx, my, inputXx, inputYx, inputWx, 18)) {
               this.shareStringBox.setFocused(true);
            } else {
               this.shareStringBox.setFocused(false);
            }

            int btnYShare = yx + hx - 28;
            if (this.isInside(mx, my, xx + 12, btnYShare, 100, 18)) {
               String str = this.shareStringBox.getValue();
               if (!str.isEmpty()) {
                  Minecraft.getInstance().keyboardHandler.setClipboard(str);
                  this.shareStringFeedback = "Local code copied to clipboard!";
                  this.shareStringSuccess = true;
               }
            } else if (this.isInside(mx, my, xx + 120, btnYShare, 95, 18)) {
               String str = this.shareStringBox.getValue().trim();

               try {
                  EconomySandboxState imported = EconomySandboxStorage.importFromShareString(str);
                  int targetSlot = EcoSaveManager.importIntoEmptySlot(imported);
                  this.copyState(imported, this.sandboxState);
                  this.selectedSaveSlotIndex = targetSlot;
                  this.persist();
                  this.shareStringFeedback = "Successfully imported!";
                  this.shareStringSuccess = true;
                  this.modal = EconomySandboxScreen.ModalMode.SAVES;
                  if (Minecraft.getInstance().player != null) {
                     Minecraft.getInstance().player.displayClientMessage(Component.literal("§a[RMod] Successfully imported Eco Loadout!"), false);
                  }
               } catch (Exception var15) {
                  this.shareStringFeedback = "Error: " + var15.getMessage();
                  this.shareStringSuccess = false;
               }
            } else if (this.isInside(mx, my, xx + 225, btnYShare, 63, 18)) {
               this.modal = EconomySandboxScreen.ModalMode.SAVES;
            }
            break;
         case PROMPT_INPUT:
            int w = 280;
            int h = 110;
            int x = (this.width - w) / 2;
            int y = (this.height - h) / 2;
            int inputX = x + 12;
            int inputY = y + 42;
            int inputW = w - 24;
            if (this.isInside(mx, my, inputX, inputY, inputW, 18)) {
               this.promptInputBox.setFocused(true);
            } else {
               this.promptInputBox.setFocused(false);
            }

            int btnYPrompt = y + h - 28;
            if (this.isInside(mx, my, x + 12, btnYPrompt, 110, 18)) {
               if (this.promptAction != null) {
                  this.promptAction.accept(this.promptInputBox.getValue().trim());
               }

               this.modal = EconomySandboxScreen.ModalMode.NONE;
            } else if (this.isInside(mx, my, x + 158, btnYPrompt, 110, 18)) {
               this.modal = EconomySandboxScreen.ModalMode.NONE;
            }
      }
   }

   private void handleChestLoadoutClick(int mx, int my, int button) {
      int slotSize = 20;
      int slotSpacing = 2;
      int cols = 9;
      int gridW = cols * slotSize + (cols - 1) * slotSpacing;
      int gridH = 3 * slotSize + 2 * slotSpacing;
      int w = 240;
      int h = 145;
      int x = (this.width - w) / 2;
      int y = (this.height - h) / 2;
      int startX = x + (w - gridW) / 2;
      int startY = y + 36;

      for (int i = 0; i < 27; i++) {
         int r = i / cols;
         int c = i % cols;
         int sx = startX + c * (slotSize + slotSpacing);
         int sy = startY + r * (slotSize + slotSpacing);
         if (mx >= sx && mx <= sx + slotSize && my >= sy && my <= sy + slotSize) {
            TerritoryLoadoutManager.TerritoryLoadoutSlot slot = TerritoryLoadoutManager.getSlot(i);
            if (slot == null) {
               return;
            }

            if (!slot.isConfigured()) {
               if (!this.sandboxState.getSelectedTerritories().isEmpty()) {
                  String terrName = this.sandboxState.getSelectedTerritories().iterator().next();
                  EconomyTerritoryState terrState = this.sandboxState.getTerritory(terrName);
                  if (terrState != null) {
                     this.promptTitle = "Name Loadout";
                     this.promptMessage = "Enter name for saved defenses:";
                     this.promptInputBox.setValue(terrName);
                     int slotIdx = i;
                     this.promptAction = name -> TerritoryLoadoutManager.saveSlotFromTerritory(slotIdx, name, terrState);
                     this.modal = EconomySandboxScreen.ModalMode.PROMPT_INPUT;
                     return;
                  }

                  return;
               }

               this.promptTitle = "Save Loadout";
               this.promptMessage = "Select a territory on map first!";
               this.promptInputBox.setValue("");
               this.promptAction = name -> {
               };
               this.modal = EconomySandboxScreen.ModalMode.PROMPT_INPUT;
               return;
            }

            this.selectedLoadoutSlotIndex = i;
            boolean shift = GLFW.glfwGetKey(Minecraft.getInstance().getWindow().handle(), 340) == 1
               || GLFW.glfwGetKey(Minecraft.getInstance().getWindow().handle(), 344) == 1;
            if (button == 1 && shift) {
               slot.clear();
               TerritoryLoadoutManager.save();
               return;
            }

            if (button == 1) {
               this.promptTitle = "Rename Loadout";
               this.promptMessage = "Enter new name:";
               this.promptInputBox.setValue(slot.name);
               this.promptAction = name -> {
                  slot.name = name;
                  TerritoryLoadoutManager.save();
               };
               this.modal = EconomySandboxScreen.ModalMode.PROMPT_INPUT;
               return;
            }

            this.activeBulkLoadoutIndex = i;
            this.modal = EconomySandboxScreen.ModalMode.NONE;
            this.upgradeOverlayOpen = false;
            return;
         }
      }

      int btnY = startY + gridH + 10;
      boolean hasSelSlot = this.selectedLoadoutSlotIndex >= 0
         && this.selectedLoadoutSlotIndex < 27
         && TerritoryLoadoutManager.getSlot(this.selectedLoadoutSlotIndex) != null
         && TerritoryLoadoutManager.getSlot(this.selectedLoadoutSlotIndex).isConfigured();
      if (hasSelSlot) {
         if (this.isInside(mx, my, x + 12, btnY, 95, 16)) {
            this.activeBulkLoadoutIndex = this.selectedLoadoutSlotIndex;
            this.modal = EconomySandboxScreen.ModalMode.NONE;
            this.upgradeOverlayOpen = false;
            return;
         }

         if (this.isInside(mx, my, x + 112, btnY, 55, 16)) {
            TerritoryLoadoutManager.TerritoryLoadoutSlot slotx = TerritoryLoadoutManager.getSlot(this.selectedLoadoutSlotIndex);
            if (slotx != null && slotx.isConfigured()) {
               this.promptTitle = "Rename Loadout";
               this.promptMessage = "Enter new name:";
               this.promptInputBox.setValue(slotx.name);
               this.promptAction = name -> {
                  slotx.name = name;
                  TerritoryLoadoutManager.save();
               };
               this.modal = EconomySandboxScreen.ModalMode.PROMPT_INPUT;
            }
         } else if (this.isInside(mx, my, x + 172, btnY, 56, 16)) {
            this.modal = EconomySandboxScreen.ModalMode.NONE;
         }
      } else if (this.isInside(mx, my, x + w - 66, btnY, 54, 16)) {
         this.modal = EconomySandboxScreen.ModalMode.NONE;
      }
   }

   private void handleSavesModalClick(int mx, int my, int button) {
      int slotSize = 20;
      int slotSpacing = 2;
      int cols = 9;
      int gridW = cols * slotSize + (cols - 1) * slotSpacing;
      int gridH = 3 * slotSize + 2 * slotSpacing;
      int w = 250;
      int h = 190;
      int x = (this.width - w) / 2;
      int y = (this.height - h) / 2;
      int startX = x + (w - gridW) / 2;
      int startY = y + 36;

      for (int i = 0; i < 27; i++) {
         int r = i / cols;
         int c = i % cols;
         int sx = startX + c * (slotSize + slotSpacing);
         int sy = startY + r * (slotSize + slotSpacing);
         if (mx >= sx && mx <= sx + slotSize && my >= sy && my <= sy + slotSize) {
            EcoSaveManager.EcoSaveSlot slot = EcoSaveManager.getSlot(i);
            if (slot == null) {
               return;
            }

            boolean shift = GLFW.glfwGetKey(Minecraft.getInstance().getWindow().handle(), 340) == 1
               || GLFW.glfwGetKey(Minecraft.getInstance().getWindow().handle(), 344) == 1;
            if (!slot.isConfigured()) {
               if (button == 0) {
                  int idx = i;
                  this.promptTitle = "Save Eco Loadout";
                  this.promptMessage = "Enter name for this eco loadout:";
                  this.promptInputBox.setValue("Loadout " + (i + 1));
                  this.promptAction = name -> EcoSaveManager.saveSlotFromState(idx, name, this.sandboxState);
                  this.modal = EconomySandboxScreen.ModalMode.PROMPT_INPUT;
               }

               return;
            }

            this.selectedSaveSlotIndex = i;
            if (shift && button == 0) {
               EconomySandboxState tempState = EcoSaveManager.slotToState(slot);
               String shareCode = EconomySandboxStorage.exportToShareString(tempState);
               Minecraft.getInstance().keyboardHandler.setClipboard(shareCode);
               if (Minecraft.getInstance().player != null) {
                  Minecraft.getInstance()
                     .player
                     .displayClientMessage(Component.literal("§a[RMod] Copied local share code for '" + slot.name + "' to clipboard!"), false);
               }

               return;
            }

            if (shift && button == 1) {
               this.promptTitle = "Rename Eco Loadout";
               this.promptMessage = "Enter new name:";
               this.promptInputBox.setValue(slot.name);
               this.promptAction = name -> {
                  slot.name = name;
                  EcoSaveManager.save();
               };
               this.modal = EconomySandboxScreen.ModalMode.PROMPT_INPUT;
               return;
            }

            if (button == 1) {
               slot.clear();
               EcoSaveManager.save();
               if (this.selectedSaveSlotIndex == i) {
                  this.selectedSaveSlotIndex = -1;
               }

               if (Minecraft.getInstance().player != null) {
                  Minecraft.getInstance().player.displayClientMessage(Component.literal("§c[RMod] Deleted eco loadout slot " + (i + 1) + "!"), false);
               }

               return;
            }

            if (button == 0) {
               EcoSaveManager.applySlotToState(i, this.sandboxState);
               this.persist();
               this.modal = EconomySandboxScreen.ModalMode.NONE;
               if (Minecraft.getInstance().player != null) {
                  Minecraft.getInstance().player.displayClientMessage(Component.literal("§a[RMod] Loaded eco loadout '" + slot.name + "'!"), false);
               }

               return;
            }

            return;
         }
      }

      int btnY1 = startY + gridH + 8;
      int btnY2 = btnY1 + 20;
      boolean hasSelSlot = this.selectedSaveSlotIndex >= 0
         && this.selectedSaveSlotIndex < 27
         && EcoSaveManager.getSlot(this.selectedSaveSlotIndex) != null
         && EcoSaveManager.getSlot(this.selectedSaveSlotIndex).isConfigured();
      if (hasSelSlot) {
         if (this.isInside(mx, my, x + 12, btnY1, 52, 15)) {
            EcoSaveManager.applySlotToState(this.selectedSaveSlotIndex, this.sandboxState);
            this.persist();
            this.modal = EconomySandboxScreen.ModalMode.NONE;
            return;
         }

         if (this.isInside(mx, my, x + 68, btnY1, 52, 15)) {
            EcoSaveManager.EcoSaveSlot slotx = EcoSaveManager.getSlot(this.selectedSaveSlotIndex);
            EconomySandboxState tempState = EcoSaveManager.slotToState(slotx);
            String shareCode = EconomySandboxStorage.exportToShareString(tempState);
            Minecraft.getInstance().keyboardHandler.setClipboard(shareCode);
            if (Minecraft.getInstance().player != null) {
               Minecraft.getInstance()
                  .player
                  .displayClientMessage(Component.literal("§a[RMod] Copied local share code for '" + slotx.name + "' to clipboard!"), false);
            }

            return;
         }

         if (this.isInside(mx, my, x + 124, btnY1, 54, 15)) {
            EcoSaveManager.EcoSaveSlot slotx = EcoSaveManager.getSlot(this.selectedSaveSlotIndex);
            this.promptTitle = "Rename Eco Loadout";
            this.promptMessage = "Enter new name:";
            this.promptInputBox.setValue(slotx.name);
            this.promptAction = name -> {
               slotx.name = name;
               EcoSaveManager.save();
            };
            this.modal = EconomySandboxScreen.ModalMode.PROMPT_INPUT;
            return;
         }

         if (this.isInside(mx, my, x + 182, btnY1, 56, 15)) {
            EcoSaveManager.EcoSaveSlot slotx = EcoSaveManager.getSlot(this.selectedSaveSlotIndex);
            if (slotx != null) {
               slotx.clear();
               EcoSaveManager.save();
               this.selectedSaveSlotIndex = -1;
            }

            return;
         }
      }

      if (this.isInside(mx, my, x + 12, btnY2, 68, 15)) {
         String clip = Minecraft.getInstance().keyboardHandler.getClipboard();
         this.shareStringBox.setValue(clip != null ? clip.trim() : "");
         this.shareStringFeedback = clip != null && clip.startsWith("rmod:") ? "Clipboard code detected! Click Import." : "Paste share code & click Import";
         this.shareStringSuccess = true;
         this.modal = EconomySandboxScreen.ModalMode.SHARE_STRING;
      } else if (this.isInside(mx, my, x + 84, btnY2, 66, 15)) {
         EconomySandboxState st = hasSelSlot ? EcoSaveManager.slotToState(EcoSaveManager.getSlot(this.selectedSaveSlotIndex)) : this.sandboxState;
         String code = EconomySandboxStorage.exportToShareString(st);
         this.shareStringBox.setValue(code);
         Minecraft.getInstance().keyboardHandler.setClipboard(code);
         this.shareStringFeedback = "Local code copied to clipboard!";
         this.shareStringSuccess = true;
         this.modal = EconomySandboxScreen.ModalMode.SHARE_STRING;
      } else if (this.isInside(mx, my, x + 154, btnY2, 44, 15)) {
         if (hasSelSlot) {
            int idx = this.selectedSaveSlotIndex;
            this.promptTitle = "Export Eco Loadout to JSON";
            this.promptMessage = "Enter filename (saves to config/):";
            this.promptInputBox.setValue(EcoSaveManager.getSlot(idx).name.replaceAll("[^a-zA-Z0-9_]", "_") + ".json");
            this.promptAction = fname -> {
               try {
                  Path p = Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve(fname.endsWith(".json") ? fname : fname + ".json");
                  EcoSaveManager.exportSlotToFile(idx, p);
               } catch (Exception var4x) {
                  this.shareStringFeedback = "Export error: " + var4x.getMessage();
                  this.shareStringSuccess = false;
               }
            };
            this.modal = EconomySandboxScreen.ModalMode.PROMPT_INPUT;
         } else {
            this.promptTitle = "Import Eco Loadout from JSON";
            this.promptMessage = "Enter full path to JSON file:";
            this.promptInputBox.setValue("");
            this.promptAction = fname -> {
               try {
                  EcoSaveManager.EcoSaveSlot imported = EcoSaveManager.importSlotFromFile(Path.of(fname));

                  for (int ix = 0; ix < 27; ix++) {
                     EcoSaveManager.EcoSaveSlot s = EcoSaveManager.getSlot(ix);
                     if (s != null && !s.isConfigured()) {
                        EcoSaveManager.getSlots().set(ix, imported);
                        EcoSaveManager.save();
                        this.selectedSaveSlotIndex = ix;
                        return;
                     }
                  }
               } catch (Exception var5x) {
                  this.shareStringFeedback = "Import error: " + var5x.getMessage();
                  this.shareStringSuccess = false;
               }
            };
            this.modal = EconomySandboxScreen.ModalMode.PROMPT_INPUT;
         }
      } else {
         if (this.isInside(mx, my, x + w - 46, btnY2, 34, 15)) {
            this.modal = EconomySandboxScreen.ModalMode.NONE;
         }
      }
   }

   protected void renderTooltip(GuiGraphics g, int mouseX, int mouseY) {
      if (this.modal == EconomySandboxScreen.ModalMode.NONE) {
         super.renderTooltip(g, mouseX, mouseY);
      }
   }

   private void renderBulkApplyBanner(GuiGraphics g, int mouseX, int mouseY) {
      TerritoryLoadoutManager.TerritoryLoadoutSlot slot = TerritoryLoadoutManager.getSlot(this.activeBulkLoadoutIndex);
      if (slot != null && slot.isConfigured()) {
         int bw = 460;
         int bh = 34;
         int bx = (this.width - bw) / 2;
         int by = 12;
         Render2D.surface(g, new UiRect(bx, by, bw, bh), -301261813, -16711800);
         int count = this.sandboxState.getSelectedTerritories().size();
         g.drawString(this.font, "Loadout Mode: " + slot.name + " (" + count + " selected)", bx + 10, by + 6, -16711800, false);
         g.drawString(this.font, "Click territories to select/deselect. Press [ENTER] to apply.", bx + 10, by + 18, -5592406, false);
         int btnY = by + 7;
         this.drawTopButton(g, mouseX, mouseY, bx + bw - 150, btnY, 78, 19, "Apply [ENTER]");
         this.drawTopButton(g, mouseX, mouseY, bx + bw - 68, btnY, 58, 19, "Cancel [ESC]");
      } else {
         this.activeBulkLoadoutIndex = -1;
      }
   }

   private void applyActiveBulkLoadout() {
      if (this.activeBulkLoadoutIndex != -1) {
         TerritoryLoadoutManager.TerritoryLoadoutSlot slot = TerritoryLoadoutManager.getSlot(this.activeBulkLoadoutIndex);
         if (slot != null && slot.isConfigured()) {
            for (String targetTerr : this.sandboxState.getSelectedTerritories()) {
               EconomyTerritoryState targetState = this.sandboxState.getTerritory(targetTerr);
               if (targetState != null) {
                  TerritoryLoadoutManager.applySlotToTerritory(this.activeBulkLoadoutIndex, targetState);
               }
            }

            this.sandboxState.invalidateDistanceCache();
            this.persist();
         }

         this.activeBulkLoadoutIndex = -1;
      }
   }

   private void copyState(EconomySandboxState src, EconomySandboxState dest) {
      dest.clearAll();
      dest.setDefaultTreasury(src.getDefaultTreasury());
      dest.getTributes().putAll(src.getTributes());

      for (EconomyTerritoryState terr : src.getAddedTerritories().values()) {
         EconomyTerritoryState copy = dest.addTerritory(terr.getName());
         copy.setTreasury(terr.getTreasury());
         copy.setHq(terr.isHq());

         for (EconomySandboxData.SandboxUpgrade u : EconomySandboxData.SandboxUpgrade.values()) {
            copy.setUpgradeLevel(u, terr.getUpgradeLevel(u));
         }
      }

      dest.setHqTerritory(src.getHqTerritory());
      dest.invalidateDistanceCache();
   }

   private boolean isInside(int mx, int my, int x, int y, int w, int h) {
      return mx >= x && mx <= x + w && my >= y && my <= y + h;
   }

   private String findTerritoryAt(int mouseX, int mouseY) {
      Map<String, TerritoryBase> catalog = TerritoryBaseManager.getTerritories();
      if (catalog == null) {
         return null;
      } else {
         for (String name : catalog.keySet()) {
            TerritoryInfo profile = Models.Territory.getApiTerritoryInfo(name);
            if (profile != null) {
               float x1 = MapRenderer.getRenderX(profile.getStartX(), this.mapCenterX, this.centerX, this.zoomRenderScale);
               float x2 = MapRenderer.getRenderX(profile.getEndX(), this.mapCenterX, this.centerX, this.zoomRenderScale);
               float z1 = MapRenderer.getRenderZ(profile.getStartZ(), this.mapCenterZ, this.centerZ, this.zoomRenderScale);
               float z2 = MapRenderer.getRenderZ(profile.getEndZ(), this.mapCenterZ, this.centerZ, this.zoomRenderScale);
               float rx = Math.min(x1, x2);
               float rz = Math.min(z1, z2);
               float rw = Math.abs(x2 - x1);
               float rh = Math.abs(z2 - z1);
               if ((float)mouseX >= rx && (float)mouseX <= rx + rw && (float)mouseY >= rz && (float)mouseY <= rz + rh) {
                  return name;
               }
            }
         }

         return null;
      }
   }

   private void centerOnTerritory(String name) {
      TerritoryInfo p = Models.Territory.getApiTerritoryInfo(name);
      if (p != null) {
         this.updateMapCenter((float)(p.getStartX() + p.getEndX()) / 2.0F, (float)(p.getStartZ() + p.getEndZ()) / 2.0F);
      }
   }

   public boolean mouseReleased(MouseButtonEvent event) {
      if (!this.isMapDragging) {
         double dx = Math.abs(event.x() - this.mouseDownX);
         double dy = Math.abs(event.y() - this.mouseDownY);
         if (dx < 4.0 && dy < 4.0 && !this.isMouseOverUI((int)event.x(), (int)event.y())) {
            String clicked = this.findTerritoryAt((int)event.x(), (int)event.y());
            if (clicked == null && this.activeBulkLoadoutIndex == -1) {
               this.sandboxState.selectNone();
               this.persist();
            }
         }
      }

      this.isMapDragging = false;
      return super.mouseReleased(event);
   }

   public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
      if (this.modal != EconomySandboxScreen.ModalMode.NONE) {
         return false;
      } else {
         double dx = Math.abs(event.x() - this.mouseDownX);
         double dy = Math.abs(event.y() - this.mouseDownY);
         if (dx > 3.0 || dy > 3.0) {
            this.isMapDragging = true;
         }

         return super.mouseDragged(event, dragX, dragY);
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
      if (this.modal == EconomySandboxScreen.ModalMode.LOADOUTS) {
         this.loadoutScroll = Math.clamp(this.loadoutScroll + scrollY * 16.0, (double)(-Math.max(0, this.loadoutNames.size() * 16 - 130)), 0.0);
         return true;
      } else {
         if (this.upgradeOverlayOpen && !this.sandboxState.getSelectedTerritories().isEmpty() && scrollY != 0.0) {
            int slotSize = 24;
            int slotSpacing = 6;
            int rowHeight = slotSize + 6;
            int padX = 14;
            int padTop = 30;
            int padBottom = 110;
            int maxCols = 7;
            int panelW = padX * 2 + maxCols * slotSize + (maxCols - 1) * slotSpacing;
            int px = this.width - panelW - 12;
            int py = (int)(this.renderY + this.renderedBorderYOffset) + 4;
            boolean shift = GLFW.glfwGetKey(Minecraft.getInstance().getWindow().handle(), 340) == 1
               || GLFW.glfwGetKey(Minecraft.getInstance().getWindow().handle(), 344) == 1;
            int step = shift ? 5 : 1;

            for (EconomySandboxScreen.UpgradeSlotDef slot : UPGRADE_SLOTS) {
               int sx = px + padX + slot.col * (slotSize + slotSpacing);
               int sy = py + padTop + slot.row * rowHeight;
               if (mouseX >= (double)sx && mouseX < (double)(sx + slotSize) && mouseY >= (double)sy && mouseY < (double)(sy + slotSize)) {
                  int curLvl = this.getEffectiveUpgradeLevel(slot.upgrade);
                  int newLvl = scrollY > 0.0 ? Math.min(slot.maxLevel, curLvl + step) : Math.max(0, curLvl - step);
                  if (newLvl != curLvl) {
                     for (String tName : this.sandboxState.getSelectedTerritories()) {
                        EconomyTerritoryState s = this.sandboxState.getTerritory(tName);
                        if (s != null) {
                           s.setUpgradeLevel(slot.upgrade, newLvl);
                        }
                     }

                     this.sandboxState.invalidateDistanceCache();
                     this.persist();
                  }

                  return true;
               }
            }
         }

         if (scrollY != 0.0) {
            if (this.targetZoomLevel < 0.0F) {
               this.targetZoomLevel = this.zoomLevel;
               this.targetMapCenterX = this.mapCenterX;
               this.targetMapCenterZ = this.mapCenterZ;
            }

            float curScale = MapRenderer.getZoomRenderScaleFromLevel(this.targetZoomLevel);
            float worldX = this.targetMapCenterX + (float)(mouseX - (double)this.centerX) / curScale;
            float worldZ = this.targetMapCenterZ + (float)(mouseY - (double)this.centerZ) / curScale;
            float delta = (float)scrollY * 2.5F;
            this.targetZoomLevel = Math.max(1.0F, Math.min(100.0F, this.targetZoomLevel + delta));
            float futureScale = MapRenderer.getZoomRenderScaleFromLevel(this.targetZoomLevel);
            this.targetMapCenterX = worldX - (float)(mouseX - (double)this.centerX) / futureScale;
            this.targetMapCenterZ = worldZ - (float)(mouseY - (double)this.centerZ) / futureScale;
            return true;
         } else {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
         }
      }
   }

   public boolean keyPressed(KeyEvent event) {
      if (this.activeBulkLoadoutIndex != -1 && this.modal == EconomySandboxScreen.ModalMode.NONE) {
         if (event.key() == 257 || event.key() == 335) {
            this.applyActiveBulkLoadout();
            return true;
         }

         if (event.key() == 256) {
            this.activeBulkLoadoutIndex = -1;
            return true;
         }
      }

      if (this.modal != EconomySandboxScreen.ModalMode.NONE) {
         if (event.key() == 256) {
            this.modal = EconomySandboxScreen.ModalMode.NONE;
            return true;
         } else {
            if (this.modal == EconomySandboxScreen.ModalMode.TRIBUTES) {
               for (EditBox b : this.tributeInputBoxes.values()) {
                  if (b.isFocused()) {
                     return b.keyPressed(event);
                  }
               }
            } else if (this.modal == EconomySandboxScreen.ModalMode.LOADOUTS) {
               if (this.newLoadoutNameBox.isFocused()) {
                  return this.newLoadoutNameBox.keyPressed(event);
               }
            } else if (this.modal == EconomySandboxScreen.ModalMode.SHARE_STRING) {
               if (this.shareStringBox.isFocused()) {
                  return this.shareStringBox.keyPressed(event);
               }
            } else if (this.modal == EconomySandboxScreen.ModalMode.PROMPT_INPUT && this.promptInputBox.isFocused()) {
               return this.promptInputBox.keyPressed(event);
            }

            return true;
         }
      } else if (this.upgradeOverlayOpen && event.key() == 256) {
         this.upgradeOverlayOpen = false;
         return true;
      } else if (event.key() == 72 && (this.searchBox == null || !this.searchBox.isFocused())) {
         this.focusCameraOnHq();
         return true;
      } else if (event.key() == 65
         && (GLFW.glfwGetKey(Minecraft.getInstance().getWindow().handle(), 341) == 1 || GLFW.glfwGetKey(Minecraft.getInstance().getWindow().handle(), 345) == 1)
         )
       {
         this.sandboxState.selectAll();
         this.persist();
         return true;
      } else if ((event.key() == 261 || event.key() == 259) && !this.sandboxState.getSelectedTerritories().isEmpty()) {
         this.sandboxState.removeSelected();
         this.persist();
         return true;
      } else {
         return super.keyPressed(event);
      }
   }

   public boolean charTyped(CharacterEvent event) {
      if (this.modal == EconomySandboxScreen.ModalMode.NONE) {
         return this.searchBox != null && this.searchBox.isFocused() ? this.searchBox.charTyped(event) : super.charTyped(event);
      } else {
         if (this.modal == EconomySandboxScreen.ModalMode.TRIBUTES) {
            for (EditBox b : this.tributeInputBoxes.values()) {
               if (b.isFocused()) {
                  return b.charTyped(event);
               }
            }
         } else if (this.modal == EconomySandboxScreen.ModalMode.LOADOUTS) {
            if (this.newLoadoutNameBox.isFocused()) {
               return this.newLoadoutNameBox.charTyped(event);
            }
         } else if (this.modal == EconomySandboxScreen.ModalMode.SHARE_STRING) {
            if (this.shareStringBox.isFocused()) {
               return this.shareStringBox.charTyped(event);
            }
         } else if (this.modal == EconomySandboxScreen.ModalMode.PROMPT_INPUT && this.promptInputBox.isFocused()) {
            return this.promptInputBox.charTyped(event);
         }

         return false;
      }
   }

   private void focusCameraOnHq() {
      String hqName = this.sandboxState.getHqTerritory();
      if (hqName != null) {
         TerritoryInfo hqProfile = Models.Territory.getApiTerritoryInfo(hqName);
         if (hqProfile != null) {
            this.targetMapCenterX = (float)(hqProfile.getStartX() + hqProfile.getEndX()) / 2.0F;
            this.targetMapCenterZ = (float)(hqProfile.getStartZ() + hqProfile.getEndZ()) / 2.0F;
            if (this.targetZoomLevel < 0.0F) {
               this.targetZoomLevel = this.zoomLevel;
            }

            return;
         }
      }

      this.targetMapCenterX = -360.0F;
      this.targetMapCenterZ = -3000.0F;
      if (this.targetZoomLevel < 0.0F) {
         this.targetZoomLevel = this.zoomLevel;
      }
   }

   public void onClose() {
      lastMapCenterX = this.mapCenterX;
      lastMapCenterZ = this.mapCenterZ;
      lastZoomLevel = this.zoomLevel;
      this.persist();
      super.onClose();
   }

   private static enum ModalMode {
      NONE,
      TRIBUTES,
      LOADOUTS,
      SAVES,
      CLEAR_CONFIRM,
      SHARE_STRING,
      PROMPT_INPUT;
   }

   private static class UpgradeSlotDef {
      final int col;
      final int row;
      final EconomySandboxData.SandboxUpgrade upgrade;
      final Identifier iconTexture;
      final int maxLevel;

      UpgradeSlotDef(int col, int row, EconomySandboxData.SandboxUpgrade upgrade, String textureFile, int maxLevel) {
         this.col = col;
         this.row = row;
         this.upgrade = upgrade;
         this.iconTexture = Identifier.fromNamespaceAndPath("potsmod", "textures/upgrades/" + textureFile);
         this.maxLevel = maxLevel;
      }
   }
}
