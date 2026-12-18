package org.pots.potsmod.features.territorymap;

import com.wynntils.core.components.Models;
import com.wynntils.models.territories.TerritoryAttackTimer;
import com.wynntils.models.territories.TerritoryInfo;
import com.wynntils.models.territories.type.GuildResource;
import com.wynntils.models.territories.type.GuildResourceValues;
import com.wynntils.models.territories.type.TerritoryUpgrade;
import com.wynntils.screens.maps.AbstractMapScreen;
import com.wynntils.screens.maps.widgets.MapButton;
import com.wynntils.services.map.pois.TerritoryPoi;
import com.wynntils.utils.colors.CommonColors;
import com.wynntils.utils.colors.CustomColor;
import com.wynntils.utils.mc.KeyboardUtils;
import com.wynntils.utils.render.MapRenderer;
import com.wynntils.utils.render.RenderUtils;
import com.wynntils.utils.render.Texture;
import com.wynntils.utils.render.type.PointerType;
import com.wynntils.utils.type.CappedValue;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import org.pots.potsmod.PotsmodClient;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.config.PotsmodConfigData;
import org.pots.potsmod.features.DefenseColorOverlayFeature;
import org.pots.potsmod.features.DefenseEstimatesFeature;
import org.pots.potsmod.managers.FeatureManager;
import org.pots.potsmod.managers.TerritoryBaseManager;
import org.pots.potsmod.mixin.wynntils.TerritoryModelAccessor;
import org.pots.potsmod.models.defense.DefenseEstimate;
import org.pots.potsmod.models.records.TerritoryBase;
import org.pots.potsmod.util.DefenseEstimateUtils;
import org.pots.potsmod.util.TerritoryUtils;

public class RevampedTerritoryMapScreen extends AbstractMapScreen {
   private String hoveredTile;
   private final Map<String, MapOwnership.Owner> frameOwners = new HashMap<>();
   private String selectedTerritory;
   private DefenseColorOverlayFeature.ConnectionMode connectionMode = DefenseColorOverlayFeature.ConnectionMode.OFF;
   private String pendingSelection;
   private double pressX;
   private double pressY;
   private static final Identifier RES_EMERALDS = Identifier.fromNamespaceAndPath("potsmod", "textures/resources/emeralds.png");
   private static final Identifier RES_ORE = Identifier.fromNamespaceAndPath("potsmod", "textures/resources/ore.png");
   private static final Identifier RES_WOOD = Identifier.fromNamespaceAndPath("potsmod", "textures/resources/wood.png");
   private static final Identifier RES_FISH = Identifier.fromNamespaceAndPath("potsmod", "textures/resources/fish.png");
   private static final Identifier RES_CROPS = Identifier.fromNamespaceAndPath("potsmod", "textures/resources/crops.png");
   private boolean showResourceColors = false;
   private boolean showTerritoryAbbreviation = false;
   private GuildResourceValues defenseFilter = null;
   private GuildResourceValues treasuryFilter = null;
   private MapButton resourceColorButton;
   private MapButton territoryNamesButton;
   private MapButton defenseColorModeButton;
   private MapButton defenseFilterButton;
   private MapButton treasuryFilterButton;
   private static float lastMapCenterX = Float.NaN;
   private static float lastMapCenterZ = Float.NaN;
   private static float lastZoomLevel = Float.NaN;
   private float targetZoomLevel = -1.0F;
   private float targetMapCenterX = Float.NaN;
   private float targetMapCenterZ = Float.NaN;

   private boolean linksEnabled() {
      PotsmodConfigData config = PotsmodConfig.getData();
      return config.isDefenseColorOverlayFeatureEnabled() && config.isMapLinkHighlights();
   }

   private int getColorMode() {
      return WynntilsMapState.getColorMode();
   }

   public RevampedTerritoryMapScreen() {
      this.firstInit = true;
      this.shouldCenterMap = Float.isNaN(lastMapCenterX);
   }

   protected void doInit() {
      super.doInit();
      if (this.isPlayerInsideMainArea()) {
         this.centerMapAroundPlayer();
         if (!Float.isNaN(lastZoomLevel)) {
            this.setZoomLevel(lastZoomLevel);
         }
      } else if (!Float.isNaN(lastMapCenterX) && !Float.isNaN(lastMapCenterZ) && !Float.isNaN(lastZoomLevel)) {
         this.updateMapCenter(lastMapCenterX, lastMapCenterZ);
         this.setZoomLevel(lastZoomLevel);
      } else {
         this.centerMapOnWorld();
      }

      this.resourceColorButton = new MapButton(
         Texture.ADD_ICON,
         button -> this.showResourceColors = !this.showResourceColors,
         List.of(
            Component.literal("Toggle Resource Colors").withStyle(new ChatFormatting[]{ChatFormatting.GOLD, ChatFormatting.BOLD}),
            Component.literal("Switch between guild owner colors and resource production colors").withStyle(ChatFormatting.GRAY)
         )
      );
      this.addMapButton(this.resourceColorButton);
      this.territoryNamesButton = new MapButton(
         Texture.SIGN_ICON,
         button -> this.showTerritoryAbbreviation = !this.showTerritoryAbbreviation,
         List.of(
            Component.literal("Toggle Territory Names").withStyle(new ChatFormatting[]{ChatFormatting.GOLD, ChatFormatting.BOLD}),
            Component.literal("Switch between owning guild tag and territory name abbreviation").withStyle(ChatFormatting.GRAY)
         )
      );
      this.addMapButton(this.territoryNamesButton);
      this.defenseColorModeButton = new MapButton(Texture.DEFENSE_FILTER_ICON, button -> {
         WynntilsMapState.setColorMode((this.getColorMode() + 1) % 2);
         this.updateButtonTooltips();
      }, this.getDefenseColorModeTooltip());
      this.addMapButton(this.defenseColorModeButton);
      this.defenseFilterButton = new MapButton(Texture.DEFENSE_FILTER_ICON, button -> {
         this.cycleDefenseFilter();
         this.updateButtonTooltips();
      }, this.getDefenseFilterTooltip());
      this.addMapButton(this.defenseFilterButton);
      this.treasuryFilterButton = new MapButton(Texture.TREASURY, button -> {
         this.cycleTreasuryFilter();
         this.updateButtonTooltips();
      }, this.getTreasuryFilterTooltip());
      this.addMapButton(this.treasuryFilterButton);
      this.addMapButton(
         new MapButton(
            Texture.ARROW_LEFT_ICON,
            button -> this.onClose(),
            List.of(
               Component.literal("Close Territory Map").withStyle(new ChatFormatting[]{ChatFormatting.GOLD, ChatFormatting.BOLD}),
               Component.literal("Return to game / main map").withStyle(ChatFormatting.GRAY)
            )
         )
      );
   }

   private void cycleDefenseFilter() {
      if (this.defenseFilter == null) {
         this.defenseFilter = GuildResourceValues.VERY_LOW;
      } else if (this.defenseFilter == GuildResourceValues.VERY_LOW) {
         this.defenseFilter = GuildResourceValues.LOW;
      } else if (this.defenseFilter == GuildResourceValues.LOW) {
         this.defenseFilter = GuildResourceValues.MEDIUM;
      } else if (this.defenseFilter == GuildResourceValues.MEDIUM) {
         this.defenseFilter = GuildResourceValues.HIGH;
      } else if (this.defenseFilter == GuildResourceValues.HIGH) {
         this.defenseFilter = GuildResourceValues.VERY_HIGH;
      } else {
         this.defenseFilter = null;
      }
   }

   private void cycleTreasuryFilter() {
      if (this.treasuryFilter == null) {
         this.treasuryFilter = GuildResourceValues.VERY_LOW;
      } else if (this.treasuryFilter == GuildResourceValues.VERY_LOW) {
         this.treasuryFilter = GuildResourceValues.LOW;
      } else if (this.treasuryFilter == GuildResourceValues.LOW) {
         this.treasuryFilter = GuildResourceValues.MEDIUM;
      } else if (this.treasuryFilter == GuildResourceValues.MEDIUM) {
         this.treasuryFilter = GuildResourceValues.HIGH;
      } else if (this.treasuryFilter == GuildResourceValues.HIGH) {
         this.treasuryFilter = GuildResourceValues.VERY_HIGH;
      } else {
         this.treasuryFilter = null;
      }
   }

   private List<Component> getDefenseColorModeTooltip() {
      int cm = this.getColorMode();
      return List.of(
         Component.literal("Territory Color Mode: " + (cm == 1 ? "Defense Tier" : "Guild Color"))
            .withStyle(new ChatFormatting[]{ChatFormatting.GOLD, ChatFormatting.BOLD}),
         Component.literal(
               cm == 1
                  ? "Territory boxes colored by Defense tier. Click for Guild Color mode."
                  : "Territory boxes colored by Owning Guild. Click for Defense Tier mode."
            )
            .withStyle(ChatFormatting.GRAY)
      );
   }

   private List<Component> getDefenseFilterTooltip() {
      String filterName = this.defenseFilter != null ? this.defenseFilter.getAsString() : "All";
      return List.of(
         Component.literal("Defense Filter: " + filterName).withStyle(new ChatFormatting[]{ChatFormatting.GOLD, ChatFormatting.BOLD}),
         Component.literal("Click to cycle filter (All > Very Low > Low > Medium > High > Very High)").withStyle(ChatFormatting.GRAY)
      );
   }

   private List<Component> getTreasuryFilterTooltip() {
      String filterName = this.treasuryFilter != null ? this.treasuryFilter.getAsString() : "All";
      return List.of(
         Component.literal("Treasury Filter: " + filterName).withStyle(new ChatFormatting[]{ChatFormatting.GOLD, ChatFormatting.BOLD}),
         Component.literal("Click to cycle filter (All > Very Low > Low > Medium > High > Very High)").withStyle(ChatFormatting.GRAY)
      );
   }

   private void updateButtonTooltips() {
      if (this.defenseColorModeButton != null) {
         this.defenseColorModeButton.setTooltip(this.getDefenseColorModeTooltip());
      }

      if (this.defenseFilterButton != null) {
         this.defenseFilterButton.setTooltip(this.getDefenseFilterTooltip());
      }

      if (this.treasuryFilterButton != null) {
         this.treasuryFilterButton.setTooltip(this.getTreasuryFilterTooltip());
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      if (verticalAmount == 0.0) {
         return false;
      } else {
         if (this.targetZoomLevel < 0.0F) {
            this.targetZoomLevel = this.zoomLevel;
            this.targetMapCenterX = this.mapCenterX;
            this.targetMapCenterZ = this.mapCenterZ;
         }

         float curScale = MapRenderer.getZoomRenderScaleFromLevel(this.targetZoomLevel);
         float worldX = this.targetMapCenterX + (float)(mouseX - (double)this.centerX) / curScale;
         float worldZ = this.targetMapCenterZ + (float)(mouseY - (double)this.centerZ) / curScale;
         float delta = (float)verticalAmount * 2.5F;
         this.targetZoomLevel = Math.max(1.0F, Math.min(100.0F, this.targetZoomLevel + delta));
         float futureScale = MapRenderer.getZoomRenderScaleFromLevel(this.targetZoomLevel);
         this.targetMapCenterX = worldX - (float)(mouseX - (double)this.centerX) / futureScale;
         this.targetMapCenterZ = worldZ - (float)(mouseY - (double)this.centerZ) / futureScale;
         return true;
      }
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
      this.frameOwners.clear();
      Collection<TerritoryPoi> framePois = Models.Territory.getTerritoryPois();
      if (framePois != null) {
         for (TerritoryPoi poi : framePois) {
            String n = poi.getName();
            this.frameOwners.put(n, MapOwnership.resolve(n, poi.getTerritoryInfo(), Models.Territory.getApiTerritoryInfo(n)));
         }
      }

      this.renderConnections(g);
      this.renderHqOutboundTriangles(g);
      String hoveredTerr = this.renderTerritoryBoxes(g, mouseX, mouseY, framePois);
      this.renderCursor(g, 1.5F, CommonColors.WHITE, PointerType.ARROW);
      RenderUtils.disableScissor(g);
      this.renderMapBorder(g);
      this.renderCoordinates(g, mouseX, mouseY);
      this.renderMapButtons(g, mouseX, mouseY, partialTick);
      this.renderZoomWidgets(g, mouseX, mouseY, partialTick);
      boolean hoveredButton = false;
      if (this.mapButtons != null) {
         for (MapButton btn : this.mapButtons) {
            if (btn.isMouseOver((double)mouseX, (double)mouseY)) {
               hoveredButton = true;
               break;
            }
         }
      }

      boolean overControl = hoveredButton
         || this.isMouseOverZoomHandle((double)mouseX, (double)mouseY)
         || (float)mouseX < this.renderX + this.renderedBorderXOffset
         || (float)mouseY < this.renderY + this.renderedBorderYOffset
         || (float)mouseX >= this.renderX + this.renderedBorderXOffset + this.mapWidth
         || (float)mouseY >= this.renderY + this.renderedBorderYOffset + this.mapHeight;
      this.hoveredTile = overControl ? null : hoveredTerr;
      if (hoveredButton) {
         this.renderTooltip(g, mouseX, mouseY);
      } else if (this.hoveredTile != null) {
         try {
            this.renderTerritoryTooltip(g, hoveredTerr, mouseX, mouseY);
         } catch (Throwable var10) {
            PotsmodClient.LOGGER.error("Error rendering territory tooltip for {}", hoveredTerr, var10);
         }
      }
   }

   public boolean doMouseClicked(MouseButtonEvent event, boolean doubleClick) {
      this.pendingSelection = null;
      if (!KeyboardUtils.isShiftDown()
         && !this.isMouseOverZoomHandle(event.x(), event.y())
         && this.mapButtons.stream().noneMatch(button -> button.isMouseOver(event.x(), event.y()))
         && event.button() == 0
         && this.linksEnabled()
         && this.hoveredTile != null) {
         this.pendingSelection = this.hoveredTile;
         this.pressX = event.x();
         this.pressY = event.y();
      }

      return super.doMouseClicked(event, doubleClick);
   }

   public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
      if (Math.hypot(event.x() - this.pressX, event.y() - this.pressY) > 3.0) {
         this.pendingSelection = null;
      }

      return super.mouseDragged(event, deltaX, deltaY);
   }

   public boolean mouseReleased(MouseButtonEvent event) {
      if (event.button() == 0 && this.pendingSelection != null && this.linksEnabled() && Math.hypot(event.x() - this.pressX, event.y() - this.pressY) <= 3.0) {
         this.connectionMode = this.pendingSelection.equals(this.selectedTerritory)
            ? this.connectionMode.next()
            : DefenseColorOverlayFeature.ConnectionMode.CONNS;
         this.selectedTerritory = this.connectionMode == DefenseColorOverlayFeature.ConnectionMode.OFF ? null : this.pendingSelection;
      }

      this.pendingSelection = null;
      return super.mouseReleased(event);
   }

   private void renderHqOutboundTriangles(GuiGraphics g) {
      if (!(this.zoomRenderScale < 0.25F)) {
         Map<String, TerritoryBase> catalog = TerritoryBaseManager.getTerritories();
         if (catalog != null) {
            float alphaFactor = Math.min(1.0F, (this.zoomRenderScale - 0.25F) / 0.25F);
            int alpha = (int)(255.0F * alphaFactor);
            int triColor = alpha << 24 | 16766720;

            for (Entry<String, TerritoryBase> entry : catalog.entrySet()) {
               String terrName = entry.getKey();
               TerritoryBase base = entry.getValue();
               if (base != null && base.connections() != null) {
                  TerritoryInfo info = MapOwnership.matchingDetails(terrName, this.ownerOf(terrName), getTerritoryInfo(terrName));
                  if (info != null && info.isHeadquarters()) {
                     TerritoryInfo hqProf = Models.Territory.getApiTerritoryInfo(terrName);
                     if (hqProf != null) {
                        float hqMinX = MapRenderer.getRenderX(
                           Math.min(hqProf.getStartX(), hqProf.getEndX()), this.mapCenterX, this.centerX, this.zoomRenderScale
                        );
                        float hqMaxX = MapRenderer.getRenderX(
                           Math.max(hqProf.getStartX(), hqProf.getEndX()), this.mapCenterX, this.centerX, this.zoomRenderScale
                        );
                        float hqMinZ = MapRenderer.getRenderZ(
                           Math.min(hqProf.getStartZ(), hqProf.getEndZ()), this.mapCenterZ, this.centerZ, this.zoomRenderScale
                        );
                        float hqMaxZ = MapRenderer.getRenderZ(
                           Math.max(hqProf.getStartZ(), hqProf.getEndZ()), this.mapCenterZ, this.centerZ, this.zoomRenderScale
                        );
                        float cx1 = (hqMinX + hqMaxX) / 2.0F;
                        float cz1 = (hqMinZ + hqMaxZ) / 2.0F;

                        for (String connName : base.connections()) {
                           TerritoryInfo p2 = Models.Territory.getApiTerritoryInfo(connName);
                           if (p2 != null) {
                              float cx2 = MapRenderer.getRenderX((p2.getStartX() + p2.getEndX()) / 2, this.mapCenterX, this.centerX, this.zoomRenderScale);
                              float cz2 = MapRenderer.getRenderZ((p2.getStartZ() + p2.getEndZ()) / 2, this.mapCenterZ, this.centerZ, this.zoomRenderScale);
                              float dx = cx2 - cx1;
                              float dz = cz2 - cz1;
                              float len = (float)Math.hypot((double)dx, (double)dz);
                              if (!(len < 1.0F)) {
                                 float ndx = dx / len;
                                 float ndz = dz / len;
                                 float hw = (hqMaxX - hqMinX) / 2.0F;
                                 float hh = (hqMaxZ - hqMinZ) / 2.0F;
                                 if (!(hw <= 0.0F) && !(hh <= 0.0F)) {
                                    float scaleX = Math.abs(ndx) > 1.0E-5F ? hw / Math.abs(ndx) : Float.MAX_VALUE;
                                    float scaleZ = Math.abs(ndz) > 1.0E-5F ? hh / Math.abs(ndz) : Float.MAX_VALUE;
                                    float t = Math.min(scaleX, scaleZ);
                                    float borderX = cx1 + ndx * t;
                                    float borderZ = cz1 + ndz * t;
                                    this.drawOutboundTriangle(g, borderX, borderZ, ndx, ndz, 5.0F, triColor);
                                 }
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private void drawOutboundTriangle(GuiGraphics g, float tipX, float tipZ, float dirX, float dirZ, float size, int argb) {
      float perpX = -dirZ;
      float baseCenterX = tipX - dirX * size;
      float baseCenterZ = tipZ - dirZ * size;
      float halfBase = size * 0.7F;
      float leftX = baseCenterX + perpX * halfBase;
      float leftZ = baseCenterZ + dirX * halfBase;
      float rightX = baseCenterX - perpX * halfBase;
      float rightZ = baseCenterZ - dirX * halfBase;
      CustomColor col = CustomColor.fromInt(argb);
      RenderUtils.drawLine(g, col, tipX, tipZ, leftX, leftZ, 1.5F);
      RenderUtils.drawLine(g, col, tipX, tipZ, rightX, rightZ, 1.5F);
      RenderUtils.drawLine(g, col, leftX, leftZ, rightX, rightZ, 1.5F);
      RenderUtils.drawLine(g, col, tipX, tipZ, (leftX + rightX) / 2.0F, (leftZ + rightZ) / 2.0F, 1.5F);
   }

   private void renderConnections(GuiGraphics g) {
      if (!(this.zoomRenderScale < 0.08F)) {
         Map<String, TerritoryBase> catalog = TerritoryBaseManager.getTerritories();
         if (catalog != null) {
            boolean isZoomedOut = this.zoomRenderScale < 0.25F;
            float fade = Math.min(1.0F, (this.zoomRenderScale - 0.08F) / 0.12F);
            float lineWidth = Math.max(1.1F, Math.min(2.2F, 1.5F * this.zoomRenderScale * 2.2F));
            Set<String> drawn = new HashSet<>();

            for (Entry<String, TerritoryBase> entry : catalog.entrySet()) {
               String terrName = entry.getKey();
               TerritoryBase base = entry.getValue();
               if (base != null && base.connections() != null) {
                  TerritoryInfo p1 = Models.Territory.getApiTerritoryInfo(terrName);
                  if (p1 != null) {
                     float x1 = MapRenderer.getRenderX((p1.getStartX() + p1.getEndX()) / 2, this.mapCenterX, this.centerX, this.zoomRenderScale);
                     float z1 = MapRenderer.getRenderZ((p1.getStartZ() + p1.getEndZ()) / 2, this.mapCenterZ, this.centerZ, this.zoomRenderScale);
                     String g1 = this.ownerOf(terrName).name();
                     TerritoryInfo info1 = MapOwnership.matchingDetails(terrName, this.ownerOf(terrName), getTerritoryInfo(terrName));
                     boolean isHq1 = info1 != null && info1.isHeadquarters();

                     for (String connName : base.connections()) {
                        String pairKey = terrName.compareTo(connName) < 0 ? terrName + "<->" + connName : connName + "<->" + terrName;
                        if (drawn.add(pairKey)) {
                           String g2 = this.ownerOf(connName).name();
                           boolean sameGuild = g1 != null && !g1.isBlank() && g1.equals(g2);
                           TerritoryInfo info2 = MapOwnership.matchingDetails(connName, this.ownerOf(connName), getTerritoryInfo(connName));
                           boolean isHq2 = info2 != null && info2.isHeadquarters();
                           boolean connectedToHq = sameGuild && (isHq1 || isHq2);
                           if (!isZoomedOut || sameGuild) {
                              TerritoryInfo p2 = Models.Territory.getApiTerritoryInfo(connName);
                              if (p2 != null) {
                                 float x2 = MapRenderer.getRenderX((p2.getStartX() + p2.getEndX()) / 2, this.mapCenterX, this.centerX, this.zoomRenderScale);
                                 float z2 = MapRenderer.getRenderZ((p2.getStartZ() + p2.getEndZ()) / 2, this.mapCenterZ, this.centerZ, this.zoomRenderScale);
                                 int baseColor;
                                 if (connectedToHq) {
                                    baseColor = 2003199;
                                 } else if (sameGuild) {
                                    baseColor = 16775885;
                                 } else {
                                    baseColor = 1118481;
                                 }

                                 int lineAlpha = (int)(221.0F * fade);
                                 int lineColor = lineAlpha << 24 | baseColor;
                                 RenderUtils.drawLine(g, CustomColor.fromInt(lineColor), x1, z1, x2, z2, lineWidth);
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private String renderTerritoryBoxes(GuiGraphics g, int mouseX, int mouseY, Collection<TerritoryPoi> pois) {
      String hoveredTerritory = null;
      if (pois == null) {
         return null;
      } else {
         boolean isZoomedOut75 = this.zoomRenderScale < 0.28F;
         Set<String> highlights = this.linksEnabled() && this.selectedTerritory != null
            ? TerritoryUtils.reach(this.selectedTerritory, this.connectionMode == DefenseColorOverlayFeature.ConnectionMode.CONNS ? 1 : 3)
            : Set.of();
         Iterator var8 = pois.iterator();

         while (true) {
            String name;
            TerritoryInfo profile;
            MapOwnership.Owner owner;
            TerritoryInfo info;
            GuildResourceValues treas;
            do {
               while (true) {
                  if (!var8.hasNext()) {
                     return hoveredTerritory;
                  }

                  TerritoryPoi poi = (TerritoryPoi)var8.next();
                  name = poi.getName();
                  profile = TerritoryUtils.bounds(name, poi.getTerritoryInfo());
                  if (profile != null) {
                     owner = this.ownerOf(name);
                     TerritoryInfo raw = getTerritoryInfo(name);
                     info = MapOwnership.matchingDetails(name, owner, raw == null ? poi.getTerritoryInfo() : raw);
                     if (this.defenseFilter == null) {
                        break;
                     }

                     treas = info != null ? info.getDefences() : null;
                     if (treas == this.defenseFilter) {
                        break;
                     }
                  }
               }

               if (this.treasuryFilter == null) {
                  break;
               }

               treas = info != null ? info.getTreasury() : null;
            } while (treas != this.treasuryFilter);

            int minX = Math.min(profile.getStartX(), profile.getEndX());
            int maxX = Math.max(profile.getStartX(), profile.getEndX());
            int minZ = Math.min(profile.getStartZ(), profile.getEndZ());
            int maxZ = Math.max(profile.getStartZ(), profile.getEndZ());
            float rx = MapRenderer.getRenderX(minX, this.mapCenterX, this.centerX, this.zoomRenderScale);
            float rz = MapRenderer.getRenderZ(minZ, this.mapCenterZ, this.centerZ, this.zoomRenderScale);
            float rx2 = MapRenderer.getRenderX(maxX, this.mapCenterX, this.centerX, this.zoomRenderScale);
            float rz2 = MapRenderer.getRenderZ(maxZ, this.mapCenterZ, this.centerZ, this.zoomRenderScale);
            float rw = Math.abs(rx2 - rx);
            float rh = Math.abs(rz2 - rz);
            if (!(rx + rw < this.renderX + this.renderedBorderXOffset)
               && !(rx > this.renderX + this.renderedBorderXOffset + this.mapWidth)
               && !(rz + rh < this.renderY + this.renderedBorderYOffset)
               && !(rz > this.renderY + this.renderedBorderYOffset + this.mapHeight)) {
               boolean isHovered = (float)mouseX >= rx && (float)mouseX <= rx + rw && (float)mouseY >= rz && (float)mouseY <= rz + rh;
               if (isHovered && hoveredTerritory == null) {
                  hoveredTerritory = name;
               }

               boolean isHq = info != null && info.isHeadquarters();
               int guildRgb = owner.color().asInt() & 16777215;
               long heldMs = owner.acquired() == null ? -1L : System.currentTimeMillis() - owner.acquired().toEpochMilli();
               boolean inAttackCooldown = heldMs >= 0L && heldMs < 600000L;
               boolean isGuildColorMode = this.getColorMode() == 0 && (!this.showResourceColors || info == null || info.getResourceColors().isEmpty());
               int baseRgb;
               if (this.getColorMode() == 1) {
                  GuildResourceValues def = info != null ? info.getDefences() : GuildResourceValues.VERY_LOW;
                  baseRgb = getDefenseTierColorHex(def) & 16777215;
               } else if (this.showResourceColors && info != null && !info.getResourceColors().isEmpty()) {
                  baseRgb = ((CustomColor)info.getResourceColors().get(0)).asInt() & 16777215;
               } else {
                  baseRgb = guildRgb;
               }

               if (inAttackCooldown && isGuildColorMode) {
                  int r = baseRgb >> 16 & 0xFF;
                  int gC = baseRgb >> 8 & 0xFF;
                  int b = baseRgb & 0xFF;
                  r = Math.min(255, (r + 255) / 2);
                  gC = (gC + 85) / 3;
                  b = (b + 85) / 3;
                  baseRgb = r << 16 | gC << 8 | b;
               }

               int fillAlpha = isHovered ? 88 : (inAttackCooldown && isGuildColorMode ? 72 : 54);
               int fillColor = fillAlpha << 24 | baseRgb;
               g.fill((int)rx, (int)rz, (int)(rx + rw), (int)(rz + rh), fillColor);
               int borderCol = inAttackCooldown ? -56798 : (isHq ? -10496 : (isHovered ? 255 : 192) << 24 | baseRgb);
               g.renderOutline((int)rx, (int)rz, (int)rw, (int)rh, borderCol);
               if (isHq && rw >= 4.0F && rh >= 4.0F && !inAttackCooldown) {
                  g.renderOutline((int)rx + 1, (int)rz + 1, (int)rw - 2, (int)rh - 2, -10496);
               }

               if (!highlights.isEmpty() && highlights.contains(name)) {
                  PotsmodConfigData config = PotsmodConfig.getData();
                  int rgb = (
                        this.connectionMode == DefenseColorOverlayFeature.ConnectionMode.CONNS
                           ? config.getHighlightColorConns()
                           : config.getHighlightColorExternals()
                     )
                     & 16777215;
                  g.fill((int)rx, (int)rz, (int)rx2, (int)rz2, -2147483648 | rgb);
                  g.renderOutline((int)rx, (int)rz, (int)rw, (int)rh, 0xFF000000 | rgb);
               }

               if (this.linksEnabled() && name.equals(this.selectedTerritory)) {
                  g.renderOutline((int)rx, (int)rz, (int)rw, (int)rh, -1);
               }

               String friendlyName = profile != null ? profile.getFriendlyName() : name;
               Optional<TerritoryAttackTimer> attackTimerCheck = Models.GuildAttackTimer.getAttackTimerForTerritory(friendlyName);
               if (!attackTimerCheck.isPresent() && !friendlyName.equals(name)) {
                  attackTimerCheck = Models.GuildAttackTimer.getAttackTimerForTerritory(name);
               }

               if (attackTimerCheck.isPresent()) {
                  long nowPulse = System.currentTimeMillis();
                  float boxPulse = (float)Math.sin((double)nowPulse / 200.0) * 0.5F + 0.5F;
                  int boxPulseAlpha = (int)(160.0F + boxPulse * 95.0F);
                  int pulseRed = boxPulseAlpha << 24 | 16720418;
                  g.renderOutline((int)rx, (int)rz, (int)rw, (int)rh, pulseRed);
                  if (rw >= 4.0F && rh >= 4.0F) {
                     g.renderOutline((int)rx + 1, (int)rz + 1, (int)rw - 2, (int)rh - 2, pulseRed);
                  }

                  if (rw >= 6.0F && rh >= 6.0F) {
                     g.renderOutline((int)rx - 1, (int)rz - 1, (int)rw + 2, (int)rh + 2, boxPulseAlpha / 2 << 24 | 0xFF0000);
                  }
               }

               if (isHq && rw >= 14.0F && rh >= 14.0F) {
                  RenderUtils.drawTexturedRect(g, Texture.GUILD_HEADQUARTERS, (float)((int)rx + 2), (float)((int)rz + 2));
               }

               String tag = this.showTerritoryAbbreviation ? getTerritoryAbbreviation(name) : owner.tag();
               if (tag == null || tag.isEmpty()) {
                  tag = getTerritoryAbbreviation(name);
               }

               int tagColor = 0xFF000000 | guildRgb;
               if (rw >= 10.0F && rh >= 8.0F) {
                  int tw = this.font.width(tag);
                  float tagScale = (float)tw > rw - 2.0F ? Math.max(0.55F, (rw - 2.0F) / (float)tw) : 1.0F;
                  g.pose().pushMatrix();
                  float tx = rx + rw / 2.0F;
                  float ty = rz + Math.max(3.0F, rh * 0.22F);
                  g.pose().translate(tx, ty);
                  if (tagScale < 1.0F) {
                     g.pose().scale(tagScale, tagScale);
                  }

                  g.drawString(this.font, tag, -tw / 2, -4, tagColor, true);
                  g.pose().popMatrix();
                  String friendly = profile != null ? profile.getFriendlyName() : name;
                  Optional<TerritoryAttackTimer> attackTimerOpt = Models.GuildAttackTimer.getAttackTimerForTerritory(friendly);
                  if (!attackTimerOpt.isPresent() && !friendly.equals(name)) {
                     attackTimerOpt = Models.GuildAttackTimer.getAttackTimerForTerritory(name);
                  }

                  if (attackTimerOpt.isPresent()) {
                     TerritoryAttackTimer attackTimer = attackTimerOpt.get();
                     String warStr = "⚔ " + attackTimer.timerString();
                     int warW = this.font.width(warStr);
                     float centerX = rx + rw / 2.0F;
                     float centerY = rz + rh / 2.0F;
                     float warScale = rw < (float)(warW + 4) ? Math.max(0.7F, (rw - 2.0F) / (float)warW) : 1.0F;
                     long timeMs = System.currentTimeMillis();
                     float pulse = (float)Math.sin((double)timeMs / 250.0) * 0.5F + 0.5F;
                     int bgAlpha = 208;
                     int badgeBg = bgAlpha << 24 | 2228224;
                     int borderAlpha = (int)(180.0F + pulse * 75.0F);
                     int badgeBorder = borderAlpha << 24 | 16720418;
                     int padX = 3;
                     int padY = 2;
                     int bw = (int)((float)(warW + padX * 2) * warScale);
                     int bh = (int)((float)(9 + padY * 2) * warScale);
                     int bx1 = (int)(centerX - (float)bw / 2.0F);
                     int by1 = (int)(centerY - (float)bh / 2.0F);
                     int bx2 = bx1 + bw;
                     int by2 = by1 + bh;
                     g.fill(bx1, by1, bx2, by2, badgeBg);
                     g.renderOutline(bx1, by1, bw, bh, badgeBorder);
                     g.pose().pushMatrix();
                     g.pose().translate(centerX, centerY);
                     if (warScale < 1.0F) {
                        g.pose().scale(warScale, warScale);
                     }

                     g.drawString(this.font, warStr, -warW / 2, -9 / 2, -48060, true);
                     g.pose().popMatrix();
                  } else if (!isZoomedOut75 && rw >= 14.0F && rh >= 12.0F) {
                     String timerStr = formatHeldTimer(owner.acquired());
                     if (timerStr != null && !timerStr.isEmpty()) {
                        GuildResourceValues treasx = info != null ? info.getTreasury() : GuildResourceValues.VERY_LOW;
                        int timerColor = getTreasuryColorHex(treasx);
                        int timW = this.font.width(timerStr);
                        float timScale = (float)timW > rw - 2.0F ? Math.max(0.5F, (rw - 2.0F) / (float)timW) : 1.0F;
                        g.pose().pushMatrix();
                        float timCenterX = rx + rw / 2.0F;
                        float timCenterY = rz + rh / 2.0F;
                        g.pose().translate(timCenterX, timCenterY);
                        if (timScale < 1.0F) {
                           g.pose().scale(timScale, timScale);
                        }

                        g.drawString(this.font, timerStr, -timW / 2, -4, timerColor, true);
                        g.pose().popMatrix();
                     }
                  }
               }

               if (!isZoomedOut75 && rw >= 12.0F && rh >= 14.0F) {
                  TerritoryBase base = TerritoryBaseManager.getTerritory(name);
                  List<Identifier> prodIcons = new ArrayList<>();
                  collectResourceIcons(prodIcons, base, info);
                  if (!prodIcons.isEmpty()) {
                     int iconCount = prodIcons.size();
                     int iconSize = Math.max(8, Math.min(13, (int)Math.min((rw - 2.0F) / (float)iconCount, rh * 0.35F)));
                     int totalIconsW = iconCount * iconSize + (iconCount - 1) * 2;
                     float iconsX = rx + (rw - (float)totalIconsW) / 2.0F;
                     float iconsY = rz + rh - (float)iconSize - 2.0F;

                     for (int i = 0; i < iconCount; i++) {
                        RenderUtils.drawScalingTexturedRect(
                           g, prodIcons.get(i), iconsX + (float)(i * (iconSize + 2)), iconsY, (float)iconSize, (float)iconSize, 16, 16
                        );
                     }
                  }
               }
            }
         }
      }
   }

   private static void collectResourceIcons(List<Identifier> list, TerritoryBase base, TerritoryInfo info) {
      if (base != null) {
         if (base.getProduction(GuildResource.EMERALD) >= 18000) {
            list.add(RES_EMERALDS);
         }

         addMaterialIcon(list, RES_ORE, base.getProduction(GuildResource.ORE));
         addMaterialIcon(list, RES_WOOD, base.getProduction(GuildResource.WOOD));
         addMaterialIcon(list, RES_FISH, base.getProduction(GuildResource.FISH));
         addMaterialIcon(list, RES_CROPS, base.getProduction(GuildResource.CROP));
      } else if (info != null && info.getGenerators() != null) {
         int em = info.getGenerators().getOrDefault(GuildResource.EMERALD, 0);
         if (em >= 18000) {
            list.add(RES_EMERALDS);
         }

         addMaterialIcon(list, RES_ORE, info.getGenerators().getOrDefault(GuildResource.ORE, 0));
         addMaterialIcon(list, RES_WOOD, info.getGenerators().getOrDefault(GuildResource.WOOD, 0));
         addMaterialIcon(list, RES_FISH, info.getGenerators().getOrDefault(GuildResource.FISH, 0));
         addMaterialIcon(list, RES_CROPS, info.getGenerators().getOrDefault(GuildResource.CROP, 0));
      }
   }

   private static void addMaterialIcon(List<Identifier> list, Identifier icon, int amount) {
      if (icon != null && amount > 0) {
         if (amount >= 7200) {
            list.add(icon);
            list.add(icon);
         } else {
            list.add(icon);
         }
      }
   }

   private static Identifier getResourceIcon(GuildResource res) {
      if (res == null) {
         return null;
      } else {
         return switch (res) {
            case EMERALD -> RES_EMERALDS;
            case ORE -> RES_ORE;
            case WOOD -> RES_WOOD;
            case FISH -> RES_FISH;
            case CROP -> RES_CROPS;
            default -> throw new MatchException(null, null);
         };
      }
   }

   private static int getTreasuryColorHex(GuildResourceValues treas) {
      if (treas == null) {
         return -16733696;
      } else {
         return switch (treas) {
            case VERY_HIGH -> -5636096;
            case HIGH -> -43691;
            case MEDIUM -> -171;
            case LOW -> -11141291;
            case VERY_LOW, NONE -> -16733696;
            default -> throw new MatchException(null, null);
         };
      }
   }

   private static int getDefenseTierColorHex(GuildResourceValues def) {
      if (def == null) {
         return -16733696;
      } else {
         return switch (def) {
            case VERY_HIGH -> -5636096;
            case HIGH -> -43691;
            case MEDIUM -> -171;
            case LOW -> -11141291;
            case VERY_LOW, NONE -> -16733696;
            default -> throw new MatchException(null, null);
         };
      }
   }

   public static List<CustomColor> getProductionColors(TerritoryInfo info) {
      if (info == null) {
         return List.of(CustomColor.fromHSV(0.0F, 0.0F, 0.6F, 1.0F));
      } else {
         Map<TerritoryUpgrade, Integer> defs = null;

         try {
            DefenseEstimate estimate = DefenseEstimateUtils.estimate("", info);
            if (estimate != null && estimate != DefenseEstimate.EMPTY) {
               defs = estimate.defenses();
            }
         } catch (Throwable var5) {
         }

         if (defs == null) {
            return List.of(CustomColor.fromHSV(0.0F, 0.0F, 0.6F, 1.0F));
         } else {
            int emeraldLevels = defs.getOrDefault(TerritoryUpgrade.EMERALD_RATE, 0) + defs.getOrDefault(TerritoryUpgrade.EFFICIENT_EMERALDS, 0);
            int resourceLevels = defs.getOrDefault(TerritoryUpgrade.RESOURCE_RATE, 0) + defs.getOrDefault(TerritoryUpgrade.EFFICIENT_RESOURCES, 0);
            List<CustomColor> colors = new ArrayList<>();
            if (emeraldLevels >= 6) {
               colors.add(CustomColor.fromHSV(0.33333334F, 0.8F, 0.9F, 1.0F));
            }

            if (resourceLevels >= 6) {
               colors.add(CustomColor.fromHSV(0.16666667F, 0.8F, 0.9F, 1.0F));
            } else if (resourceLevels > 0 && colors.isEmpty()) {
               colors.add(CustomColor.fromHSV(0.16666667F, 0.5F, 0.8F, 1.0F));
            }

            if (colors.isEmpty()) {
               colors.add(CustomColor.fromHSV(0.0F, 0.0F, 0.6F, 1.0F));
            }

            return colors;
         }
      }
   }

   private void renderTerritoryTooltip(GuiGraphics g, String terrName, int mouseX, int mouseY) {
      List<Component> lines = new ArrayList<>();
      TerritoryInfo info = TerritoryUtils.territoryInfo(terrName);
      DefenseEstimatesFeature defenseFeature = FeatureManager.getDefenseEstimatesFeature();
      if (defenseFeature != null) {
         info = defenseFeature.sourceFor(terrName, info);
      }

      MapOwnership.Owner owner = this.ownerOf(terrName);
      info = MapOwnership.matchingDetails(terrName, owner, info);
      boolean isHq = info != null && info.isHeadquarters();
      ChatFormatting nameStyle = isHq ? ChatFormatting.GOLD : ChatFormatting.WHITE;
      lines.add(Component.literal(terrName).withStyle(new ChatFormatting[]{nameStyle, ChatFormatting.BOLD}));
      String guildName = owner.name();
      String guildPrefix = owner.tag();
      if (guildName != null && !guildName.isBlank() || guildPrefix != null && !guildPrefix.isBlank()) {
         MutableComponent guildComp = Component.literal(guildName == null ? "" : guildName).withStyle(ChatFormatting.GOLD);
         if (guildPrefix != null && !guildPrefix.isBlank()) {
            guildComp.append(Component.literal((guildName != null && !guildName.isBlank() ? " [" : "[") + guildPrefix + "]").withStyle(ChatFormatting.GRAY));
         }

         lines.add(guildComp);
      }

      lines.add(Component.literal(""));
      String heldTimeStr = formatHeldTimer(owner.acquired());
      if (heldTimeStr != null && !heldTimeStr.isEmpty()) {
         GuildResourceValues treasVal = info != null ? info.getTreasury() : GuildResourceValues.VERY_LOW;

         ChatFormatting heldColor = switch (treasVal != null ? treasVal : GuildResourceValues.VERY_LOW) {
            case VERY_HIGH -> ChatFormatting.DARK_RED;
            case HIGH -> ChatFormatting.RED;
            case MEDIUM -> ChatFormatting.YELLOW;
            case LOW -> ChatFormatting.GREEN;
            case VERY_LOW, NONE -> ChatFormatting.DARK_GREEN;
            default -> throw new MatchException(null, null);
         };
         lines.add(Component.literal("Held for: ").withStyle(ChatFormatting.GRAY).append(Component.literal(heldTimeStr).withStyle(heldColor)));
      }

      if (info == null) {
         lines.add(Component.literal("Waiting for current territory data").withStyle(ChatFormatting.GRAY));
         RenderUtils.renderTooltip(g, lines, mouseX + 12, mouseY);
      } else {
         GuildResourceValues treasury = info != null ? info.getTreasury() : GuildResourceValues.VERY_LOW;
         double bonus = TerritoryUtils.getTreasuryBonus(terrName);
         String treasStr = treasury != null ? treasury.getAsString() : "Very Low";
         lines.add(Component.literal("Treasury: %s (+%.1f%%)".formatted(treasStr, bonus * 100.0)).withStyle(ChatFormatting.YELLOW));
         GuildResourceValues defense = info != null ? info.getDefences() : null;
         DefenseEstimate estimate = TerritoryHoverStats.estimate(terrName, info);
         String defStr = (defense != null && defense != GuildResourceValues.NONE ? defense.getAsString() : "Unknown")
            + TerritoryHoverStats.levelSuffix(estimate);

         ChatFormatting defColor = switch (defense != null ? defense : GuildResourceValues.VERY_LOW) {
            case VERY_HIGH -> ChatFormatting.DARK_RED;
            case HIGH -> ChatFormatting.RED;
            case MEDIUM -> ChatFormatting.YELLOW;
            case LOW -> ChatFormatting.GREEN;
            case VERY_LOW, NONE -> ChatFormatting.DARK_GREEN;
            default -> throw new MatchException(null, null);
         };
         lines.add(Component.literal("Defense: ").withStyle(ChatFormatting.GRAY).append(Component.literal(defStr).withStyle(defColor)));
         lines.add(Component.literal(""));
         lines.add(Component.literal("Production:").withStyle(ChatFormatting.GRAY));
         TerritoryBase base = TerritoryBaseManager.getTerritory(terrName);

         for (GuildResource res : GuildResource.values()) {
            int prod = info != null ? info.getGeneration(res) : (base != null ? base.getProduction(res) : 0);
            int held = 0;
            int cap = 0;
            if (info != null) {
               CappedValue st = info.getStorage(res);
               if (st != null) {
                  held = st.current();
                  cap = st.max();
               }
            }

            if (prod > 0 || cap > 0) {
               lines.add(
                  Component.literal(
                        "%s %s: +%d/h (%s/%s)"
                           .formatted(res.getPrettySymbol().trim(), res.getName(), prod, formatStatNum((double)held), formatStatNum((double)cap))
                     )
                     .withStyle(ChatFormatting.WHITE)
               );
            }
         }

         lines.add(Component.literal(""));

         for (TerritoryHoverStats.Row row : TerritoryHoverStats.rows(info, estimate)) {
            lines.add(row.component());
         }

         int queueTime = TerritoryUtils.getQueueTime(terrName);
         lines.add(Component.literal(""));
         String qStr = queueTime >= 0 ? "Fastest Queue: " + queueTime + "m" : "Fastest Queue: None";
         lines.add(Component.literal(qStr).withStyle(ChatFormatting.GOLD));
         int tipX = mouseX + 12;
         RenderUtils.renderTooltip(g, lines, tipX, mouseY);
      }
   }

   private static String formatStatNum(double val) {
      if (val >= 1000000.0) {
         return String.format(Locale.ROOT, "%.1fM", val / 1000000.0);
      } else {
         return val >= 1000.0 ? String.format(Locale.ROOT, "%,.0f", val) : String.format(Locale.ROOT, "%.0f", val);
      }
   }

   private static TerritoryInfo getTerritoryInfo(String name) {
      TerritoryPoi poi = ((TerritoryModelAccessor)(Object)Models.Territory).getTerritoryPoiMap().get(name);
      return poi == null ? null : poi.getTerritoryInfo();
   }

   private MapOwnership.Owner ownerOf(String name) {
      return this.frameOwners.computeIfAbsent(name, n -> MapOwnership.resolve(n, getTerritoryInfo(n), Models.Territory.getApiTerritoryInfo(n)));
   }

   private static String getTerritoryAbbreviation(String name) {
      if (name != null && !name.isEmpty()) {
         String[] parts = name.split(" ");
         StringBuilder sb = new StringBuilder();

         for (String p : parts) {
            if (!p.isEmpty()) {
               sb.append(p.charAt(0));
            }
         }

         return sb.toString();
      } else {
         return "";
      }
   }

   private static void addResourceIcons(List<Identifier> list, Identifier icon, int amount) {
      if (icon != null && amount > 0) {
         int count = amount > 3600 ? 2 : 1;

         for (int i = 0; i < count; i++) {
            list.add(icon);
         }
      }
   }

   public static String formatHeldTimer(TerritoryInfo profile) {
      if (profile == null) {
         return null;
      } else {
         Instant acquired = profile.getAcquired();
         return acquired == null ? profile.getReadableRelativeTimeAcquired() : formatHeldTimer(acquired);
      }
   }

   private static String formatHeldTimer(Instant acquired) {
      if (acquired == null) {
         return null;
      } else {
         long diffMs = Math.max(0L, System.currentTimeMillis() - acquired.toEpochMilli());
         long totalSeconds = diffMs / 1000L;
         long days = totalSeconds / 86400L;
         long hours = totalSeconds % 86400L / 3600L;
         long minutes = totalSeconds % 3600L / 60L;
         long seconds = totalSeconds % 60L;
         if (days > 0L) {
            return days + "d " + hours + "h";
         } else if (hours > 0L) {
            return hours + "h " + minutes + "m";
         } else {
            return minutes > 0L ? minutes + "m " + seconds + "s" : seconds + "s";
         }
      }
   }

   public void onClose() {
      lastMapCenterX = this.mapCenterX;
      lastMapCenterZ = this.mapCenterZ;
      lastZoomLevel = this.zoomLevel;
      super.onClose();
   }

   public boolean keyPressed(KeyEvent event) {
      if (event.key() == 256) {
         this.onClose();
         return true;
      } else {
         return super.keyPressed(event);
      }
   }
}
