package org.pots.potsmod.features;

import com.mojang.blaze3d.platform.InputConstants.Key;
import com.wynntils.core.components.Managers;
import com.wynntils.core.components.Models;
import com.wynntils.core.components.Services;
import com.wynntils.features.map.GuildMapFeature;
import com.wynntils.screens.maps.GuildMapScreen;
import com.wynntils.services.map.MapTexture;
import com.wynntils.services.map.pois.TerritoryPoi;
import com.wynntils.utils.colors.CommonColors;
import com.wynntils.utils.colors.CustomColor;
import com.wynntils.utils.render.MapRenderer;
import com.wynntils.utils.render.RenderUtils;
import com.wynntils.utils.render.Texture;
import com.wynntils.utils.render.type.PointerType;
import com.wynntils.utils.type.BoundingBox;
import java.util.Collection;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterInit;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents.AllowKeyPress;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import org.pots.potsmod.PotsmodClient;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.config.PotsmodConfigData;
import org.pots.potsmod.managers.FeatureManager;
import org.pots.potsmod.mixin.wynntils.AbstractMapScreenAccessor;
import org.pots.potsmod.util.KeyUtil;

public class WorldMapHudFeature extends Feature {
   private static final float SCREEN_SIDE_OFFSET = 10.0F;
   private static final float BORDER_OFFSET = 6.0F;
   private static final float ZOOM_STEP = 0.5F;
   private float zoomLevel = 60.0F;
   private static final Identifier HUD_ID = Identifier.fromNamespaceAndPath("potsmod", "world_map_hud");
   private static final Identifier KEY_CAT = Identifier.fromNamespaceAndPath("potsmod", "hud");
   private boolean overlayEnabled = false;
   private boolean pendingToggleLog = false;
   private boolean wasKeyDown = false;
   private long pressStartMs = 0L;
   private boolean peek = false;
   private boolean ignoreRelease = false;
   private boolean wasZoomInDown = false;
   private boolean wasZoomOutDown = false;
   private static KeyMapping toggleKey;
   private static KeyMapping zoomInKey;
   private static KeyMapping zoomOutKey;
   private static boolean earlyRegistered = false;

   public static void registerEarly() {
      if (!earlyRegistered) {
         earlyRegistered = true;
         Category category = Category.register(KEY_CAT);
         PotsmodConfigData config = PotsmodConfig.getData();
         Key initialToggle = KeyUtil.parse(config.getWorldMapHudToggleKey());
         Key initialZoomIn = KeyUtil.parse(config.getWorldMapHudZoomInKey());
         Key initialZoomOut = KeyUtil.parse(config.getWorldMapHudZoomOutKey());
         toggleKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.rmod.world_map_hud", initialToggle.getType(), initialToggle.getValue(), category));
         zoomInKey = KeyBindingHelper.registerKeyBinding(
            new KeyMapping("key.rmod.world_map_hud_zoom_in", initialZoomIn.getType(), initialZoomIn.getValue(), category)
         );
         zoomOutKey = KeyBindingHelper.registerKeyBinding(
            new KeyMapping("key.rmod.world_map_hud_zoom_out", initialZoomOut.getType(), initialZoomOut.getValue(), category)
         );
         HudElementRegistry.addLast(HUD_ID, (graphics, tickCounter) -> {
            WorldMapHudFeature feature = FeatureManager.getWorldMapHudFeature();
            if (feature != null) {
               feature.renderHud(graphics, tickCounter);
            }
         });
      }
   }

   @Override
   public void init() {
      registerEarly();
      ScreenEvents.AFTER_INIT.register((AfterInit)(client, screen, scaledWidth, scaledHeight) -> {
         if (screen instanceof GuildMapScreen guildMapScreen) {
            ScreenKeyboardEvents.allowKeyPress(guildMapScreen).register((AllowKeyPress)(scr, event) -> {
               PotsmodConfigData cfg = PotsmodConfig.getData();
               if (KeyUtil.matches(cfg.getWorldMapHudToggleKey(), event) || toggleKey != null && toggleKey.matches(event)) {
                  if ((Object)guildMapScreen instanceof AbstractMapScreenAccessor accessor) {
                     this.zoomLevel = accessor.getZoomLevel();
                  }

                  this.overlayEnabled = true;
                  this.pendingToggleLog = true;
                  this.peek = false;
                  this.ignoreRelease = true;
                  this.wasKeyDown = true;
                  client.setScreen(null);
                  return false;
               } else {
                  return true;
               }
            });
         }
      });
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> {
         if (client.player == null || client.level == null) {
            this.resetTrackingState();
            this.overlayEnabled = false;
         } else if (client.screen != null) {
            this.resetTrackingState();
         } else {
            this.pollKeys();
         }
      });
   }

   private void pollKeys() {
      PotsmodConfigData config = PotsmodConfig.getData();
      boolean isDown = KeyUtil.isDown(config.getWorldMapHudToggleKey());
      if (isDown && !this.wasKeyDown) {
         if (!this.overlayEnabled) {
            this.overlayEnabled = true;
            this.pressStartMs = System.currentTimeMillis();
            this.peek = true;
            this.ignoreRelease = false;
            this.pendingToggleLog = true;
         } else {
            this.overlayEnabled = false;
            this.peek = false;
            this.ignoreRelease = true;
            PotsmodClient.LOGGER.info("[WorldMapHud] overlay toggle OFF");
         }
      } else if (!isDown && this.wasKeyDown) {
         if (!this.ignoreRelease && this.peek) {
            long heldMs = System.currentTimeMillis() - this.pressStartMs;
            int threshold = config.getWorldMapHudHoldThresholdMs();
            if (heldMs >= (long)threshold) {
               this.overlayEnabled = false;
               PotsmodClient.LOGGER.info("[WorldMapHud] overlay peek released after {}ms (hidden)", heldMs);
            } else {
               PotsmodClient.LOGGER.info("[WorldMapHud] overlay tap detected ({}ms < {}ms), left ON", heldMs, threshold);
            }
         }

         this.peek = false;
         this.ignoreRelease = false;
      }

      this.wasKeyDown = isDown;
      boolean isZoomIn = KeyUtil.isDown(config.getWorldMapHudZoomInKey());
      if (isZoomIn && !this.wasZoomInDown) {
         this.setZoomLevel(this.zoomLevel + 0.5F);
      }

      this.wasZoomInDown = isZoomIn;
      boolean isZoomOut = KeyUtil.isDown(config.getWorldMapHudZoomOutKey());
      if (isZoomOut && !this.wasZoomOutDown) {
         this.setZoomLevel(this.zoomLevel - 0.5F);
      }

      this.wasZoomOutDown = isZoomOut;
   }

   private void resetTrackingState() {
      this.wasKeyDown = false;
      this.pressStartMs = 0L;
      this.peek = false;
      this.ignoreRelease = false;
      this.wasZoomInDown = false;
      this.wasZoomOutDown = false;
   }

   public void updateKeys() {
      PotsmodConfigData config = PotsmodConfig.getData();
      if (toggleKey != null) {
         Key key = KeyUtil.parse(config.getWorldMapHudToggleKey());
         toggleKey.setKey(key);
      }

      if (zoomInKey != null) {
         Key key = KeyUtil.parse(config.getWorldMapHudZoomInKey());
         zoomInKey.setKey(key);
      }

      if (zoomOutKey != null) {
         Key key = KeyUtil.parse(config.getWorldMapHudZoomOutKey());
         zoomOutKey.setKey(key);
      }

      KeyMapping.resetMapping();
   }

   private void setZoomLevel(float newLevel) {
      this.zoomLevel = Math.max(1.0F, Math.min(100.0F, newLevel));
   }

   private void renderHud(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
      if (this.overlayEnabled && !this.isDisabled()) {
         Minecraft client = Minecraft.getInstance();
         if (client.player != null && client.level != null) {
            if (client.screen == null) {
               PotsmodConfigData config = PotsmodConfig.getData();
               float screenW = (float)guiGraphics.guiWidth();
               float screenH = (float)guiGraphics.guiHeight();
               float renderX = 10.0F;
               float renderY = 10.0F;
               float renderWidth = screenW - 20.0F;
               float renderHeight = screenH - 20.0F;
               float borderScaleX = screenW / (float)Texture.FULLSCREEN_MAP_BORDER.width();
               float borderScaleY = screenH / (float)Texture.FULLSCREEN_MAP_BORDER.height();
               float renderedBorderXOffset = 6.0F * borderScaleX;
               float renderedBorderYOffset = 6.0F * borderScaleY;
               float innerX = renderX + renderedBorderXOffset;
               float innerY = renderY + renderedBorderYOffset;
               float innerWidth = renderWidth - 2.0F * renderedBorderXOffset;
               float innerHeight = renderHeight - 2.0F * renderedBorderYOffset;
               float centerX = innerX + innerWidth / 2.0F;
               float centerZ = innerY + innerHeight / 2.0F;
               float playerX = (float)client.player.getX();
               float playerZ = (float)client.player.getZ();
               float zoomRenderScale = MapRenderer.getZoomRenderScaleFromLevel(this.zoomLevel);
               BoundingBox viewBox = BoundingBox.centered(playerX, playerZ, innerWidth / zoomRenderScale, innerHeight / zoomRenderScale);
               float terrainOpacity = config.getTerrainOpacity();
               int bgAlpha = Math.clamp((long)Math.round(terrainOpacity * 255.0F), 0, 255);
               int drawn = 0;
               RenderUtils.enableScissor(guiGraphics, (int)innerX, (int)innerY, (int)innerWidth, (int)innerHeight);

               try {
                  guiGraphics.fill((int)innerX, (int)innerY, (int)(innerX + innerWidth), (int)(innerY + innerHeight), bgAlpha << 24);
                  List<MapTexture> tiles = Services.Map.getMapsForBoundingBox(viewBox);
                  if (tiles != null) {
                     for (MapTexture tile : tiles) {
                        this.renderMapTileAlpha(guiGraphics, tile, playerX, playerZ, centerX, centerZ, zoomRenderScale, viewBox, terrainOpacity);
                     }
                  }

                  Collection<TerritoryPoi> pois = Models.Territory.getTerritoryPois();
                  if (config.isHudTerritoriesVisible() && pois != null) {
                     for (TerritoryPoi poi : pois) {
                        if (poi.getLocation() != null && poi.isVisible(zoomRenderScale, this.zoomLevel)) {
                           float renderX_poi = MapRenderer.getRenderX(poi, playerX, centerX, zoomRenderScale);
                           float renderZ_poi = MapRenderer.getRenderZ(poi, playerZ, centerZ, zoomRenderScale);
                           if (!(renderX_poi < innerX - 200.0F)
                              && !(renderX_poi > innerX + innerWidth + 200.0F)
                              && !(renderZ_poi < innerY - 200.0F)
                              && !(renderZ_poi > innerY + innerHeight + 200.0F)) {
                              poi.renderAt(guiGraphics, renderX_poi, renderZ_poi, false, 1.0F, zoomRenderScale, this.zoomLevel, true);
                              drawn++;
                           }
                        }
                     }
                  }

                  DefenseColorOverlayFeature defenseFeature = FeatureManager.getDefenseColorOverlayFeature();
                  if (defenseFeature != null && !defenseFeature.isDisabled()) {
                     defenseFeature.renderDefenseTints(guiGraphics, playerX, playerZ, centerX, centerZ, zoomRenderScale, config.getDefenseTintAlpha());
                  }

                  PointerType pointerType = PointerType.ARROW;
                  CustomColor pointerColor = CommonColors.WHITE;

                  try {
                     GuildMapFeature guildMapFeature = (GuildMapFeature)Managers.Feature.getFeatureInstance(GuildMapFeature.class);
                     if (guildMapFeature != null) {
                        pointerType = (PointerType)guildMapFeature.pointerType.get();
                        pointerColor = (CustomColor)guildMapFeature.pointerColor.get();
                     }
                  } catch (Throwable var37) {
                  }

                  MapRenderer.renderCursor(guiGraphics, centerX, centerZ, 1.5F, pointerColor.withAlpha(config.getPointerOpacity()), pointerType, false);
               } finally {
                  RenderUtils.disableScissor(guiGraphics);
               }

               if (config.isShowBorder()) {
                  RenderUtils.drawTexturedRect(
                     guiGraphics,
                     Texture.FULLSCREEN_MAP_BORDER.identifier(),
                     CommonColors.WHITE.withAlpha(config.getBorderOpacity()),
                     renderX,
                     renderY,
                     renderWidth,
                     renderHeight,
                     Texture.FULLSCREEN_MAP_BORDER.width(),
                     Texture.FULLSCREEN_MAP_BORDER.height()
                  );
               }

               if (this.pendingToggleLog) {
                  this.pendingToggleLog = false;
                  PotsmodClient.LOGGER
                     .info(
                        "[WorldMapHud] overlay toggle ON: zoomLevel={} rect={}x{} territoriesDrawn={}",
                        new Object[]{this.zoomLevel, (int)innerWidth, (int)innerHeight, drawn}
                     );
               }
            }
         }
      }
   }

   private void renderMapTileAlpha(
      GuiGraphics guiGraphics,
      MapTexture tile,
      float mapCenterX,
      float mapCenterZ,
      float centerX,
      float centerZ,
      float zoomRenderScale,
      BoundingBox viewBox,
      float alpha
   ) {
      float tileX1 = (float)tile.getX1();
      float tileZ1 = (float)tile.getZ1();
      float tileX2 = (float)tile.getX2() + 1.0F;
      float tileZ2 = (float)tile.getZ2() + 1.0F;
      float clampX1 = Math.max(viewBox.x1(), tileX1);
      float clampZ1 = Math.max(viewBox.z1(), tileZ1);
      float clampX2 = Math.min(viewBox.x2(), tileX2);
      float clampZ2 = Math.min(viewBox.z2(), tileZ2);
      if (!(clampX1 >= clampX2) && !(clampZ1 >= clampZ2)) {
         float renderX1 = centerX + (clampX1 - mapCenterX) * zoomRenderScale;
         float renderZ1 = centerZ + (clampZ1 - mapCenterZ) * zoomRenderScale;
         float renderX2 = centerX + (clampX2 - mapCenterX) * zoomRenderScale;
         float renderZ2 = centerZ + (clampZ2 - mapCenterZ) * zoomRenderScale;
         float u1 = clampX1 - tileX1;
         float v1 = clampZ1 - tileZ1;
         float u2 = clampX2 - tileX1;
         float v2 = clampZ2 - tileZ1;
         RenderUtils.drawTexturedRect(
            guiGraphics,
            tile.identifier(),
            CommonColors.WHITE.withAlpha(alpha),
            renderX1,
            renderZ1,
            renderX2 - renderX1,
            renderZ2 - renderZ1,
            u1,
            v1,
            u2 - u1,
            v2 - v1,
            tile.getTextureWidth(),
            tile.getTextureHeight()
         );
      }
   }
}
