package org.pots.potsmod.features;

import com.wynntils.core.components.Models;
import com.wynntils.models.territories.TerritoryInfo;
import com.wynntils.models.territories.type.GuildResourceValues;
import com.wynntils.screens.maps.GuildMapScreen;
import com.wynntils.screens.maps.widgets.MapButton;
import com.wynntils.services.map.pois.TerritoryPoi;
import com.wynntils.utils.render.MapRenderer;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterInit;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterRender;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.AllowMouseClick;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.BeforeMouseClick;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import org.pots.potsmod.PotsmodClient;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.config.PotsmodConfigData;
import org.pots.potsmod.features.territorymap.WynntilsMapState;
import org.pots.potsmod.mixin.wynntils.AbstractMapScreenAccessor;
import org.pots.potsmod.util.TerritoryUtils;

public class DefenseColorOverlayFeature extends Feature {
   private static final long DOUBLE_CLICK_WINDOW_MS = 500L;
   private static final int BTN_X = 10;
   private static final int BTN_Y = 30;
   private static final int BTN_W = 96;
   private static final int BTN_H = 18;
   private final Set<String> selectedGuilds = new HashSet<>();
   private String selectedTerritory = null;
   private DefenseColorOverlayFeature.ConnectionMode connectionMode = DefenseColorOverlayFeature.ConnectionMode.OFF;
   private boolean modeChosen;
   private long lastClickTime;
   private int lastClickButton = -1;
   private String lastClickGuild;
   private long lastLogTime;

   @Override
   public void init() {
      this.selectedGuilds.clear();
      this.selectedGuilds.addAll(PotsmodConfig.getData().getDefenseOverlayEnabledGuilds());
      ScreenEvents.AFTER_INIT.register((AfterInit)(client, screen, scaledWidth, scaledHeight) -> {
         if (screen instanceof GuildMapScreen guildMapScreen) {
            this.selectedTerritory = null;
            this.connectionMode = DefenseColorOverlayFeature.ConnectionMode.OFF;
            this.modeChosen = false;
            this.resetClickTracking();
            ScreenEvents.afterRender(guildMapScreen).register((AfterRender)(scr, gfx, mouseX, mouseY, tickDelta) -> {
               if (!this.isDisabled() && PotsmodConfig.getData().isMapLinkHighlights()) {
                  this.renderButton(gfx, mouseX, mouseY);
               }
            });
            ScreenMouseEvents.allowMouseClick(guildMapScreen).register((AllowMouseClick)(scr, event) -> {
               if (this.isDisabled()) {
                  return true;
               } else if (PotsmodConfig.getData().isMapLinkHighlights() && event.button() == 0 && this.isOverButton(event.x(), event.y())) {
                  this.modeChosen = true;
                  this.connectionMode = this.connectionMode.next();
                  this.logHighlightChange();
                  return false;
               } else {
                  return true;
               }
            });
            ScreenMouseEvents.beforeMouseClick(guildMapScreen).register((BeforeMouseClick)(scr, event) -> {
               if (!this.isDisabled()) {
                  if (!PotsmodConfig.getData().isMapLinkHighlights() || !this.isOverButton(event.x(), event.y())) {
                     this.onMouseClick(scr, event);
                  }
               }
            });
         }
      });
   }

   private boolean isOverButton(double mouseX, double mouseY) {
      return mouseX >= 10.0 && mouseX <= 106.0 && mouseY >= 30.0 && mouseY <= 48.0;
   }

   private void resetClickTracking() {
      this.lastClickTime = 0L;
      this.lastClickButton = -1;
      this.lastClickGuild = null;
   }

   private void onMouseClick(Screen screen, MouseButtonEvent event) {
      if (screen instanceof AbstractMapScreenAccessor accessor) {
         if (!accessor.potsmodOverZoomHandle(event.x(), event.y())) {
            List<MapButton> buttons = accessor.potsmodMapButtons();
            if (buttons == null || !buttons.stream().anyMatch(btn -> btn.isMouseOver(event.x(), event.y()))) {
               int button = event.button();
               if (button == 0 || button == 1) {
                  if (accessor.getHovered() instanceof TerritoryPoi poi) {
                     TerritoryInfo info = poi.getTerritoryInfo();
                     String guildName = info != null ? info.getGuildInfo().name() : null;
                     if (button == 0 && PotsmodConfig.getData().isMapLinkHighlights()) {
                        String name = poi.getName();
                        if (name != null) {
                           this.selectedTerritory = name;
                           if (!this.modeChosen && this.connectionMode == DefenseColorOverlayFeature.ConnectionMode.OFF) {
                              this.connectionMode = DefenseColorOverlayFeature.ConnectionMode.CONNS;
                           }

                           this.logHighlightChange();
                        }
                     }

                     if (guildName != null && !guildName.equalsIgnoreCase("None")) {
                        long now = System.currentTimeMillis();
                        if (now - this.lastClickTime <= 500L && button == this.lastClickButton && Objects.equals(guildName, this.lastClickGuild)) {
                           if (button == 0) {
                              if (this.selectedGuilds.contains(guildName)) {
                                 this.selectedGuilds.remove(guildName);
                              } else {
                                 this.selectedGuilds.add(guildName);
                              }
                           } else if (button == 1) {
                              this.selectedGuilds.remove(guildName);
                           }

                           PotsmodConfig.getData().setDefenseOverlayEnabledGuilds(new HashSet<>(this.selectedGuilds));
                           PotsmodConfig.save();
                           this.resetClickTracking();
                        } else {
                           this.lastClickTime = now;
                           this.lastClickButton = button;
                           this.lastClickGuild = guildName;
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private void logHighlightChange() {
      PotsmodClient.LOGGER.info("Highlight change: sel='{}' mode={}", this.selectedTerritory, this.connectionMode);
   }

   public void renderDefenseTints(
      GuiGraphics guiGraphics, float mapCenterX, float mapCenterZ, float centerX, float centerZ, float zoomRenderScale, float opacity
   ) {
      if (!this.isDisabled()) {
         boolean allTerritoriesMode = WynntilsMapState.getColorMode() == 1;
         if (allTerritoriesMode || !this.selectedGuilds.isEmpty()) {
            Collection<TerritoryPoi> pois = Models.Territory.getTerritoryPois();
            if (pois != null && !pois.isEmpty()) {
               PotsmodConfigData config = PotsmodConfig.getData();
               int alpha = Math.clamp((long)Math.round(opacity * 255.0F), 0, 255);
               int borderThickness = config.getDefenseOverlayBorderThickness();

               for (TerritoryPoi poi : pois) {
                  TerritoryInfo profile = poi.getTerritoryInfo();
                  if (profile != null && profile.getLocation() != null) {
                     TerritoryInfo info = poi.getTerritoryInfo();
                     String guildName = info != null ? info.getGuildInfo().name() : null;
                     if (allTerritoriesMode || guildName != null && this.selectedGuilds.contains(guildName)) {
                        GuildResourceValues defences = info != null ? info.getDefences() : null;
                        if (defences == null || defences == GuildResourceValues.NONE) {
                           defences = GuildResourceValues.VERY_LOW;
                        }

                        float renderX = MapRenderer.getRenderX(poi, mapCenterX, centerX, zoomRenderScale);
                        float renderZ = MapRenderer.getRenderZ(poi, mapCenterZ, centerZ, zoomRenderScale);
                        int startX = profile.getStartX();
                        int startZ = profile.getStartZ();
                        int endX = profile.getEndX();
                        int endZ = profile.getEndZ();
                        float halfW = (float)Math.abs(endX - startX) * zoomRenderScale / 2.0F;
                        float halfH = (float)Math.abs(endZ - startZ) * zoomRenderScale / 2.0F;
                        int x1 = Math.round(renderX - halfW);
                        int z1 = Math.round(renderZ - halfH);
                        int x2 = Math.round(renderX + halfW);
                        int z2 = Math.round(renderZ + halfH);
                        if (x2 >= 0 && z2 >= 0 && x1 <= guiGraphics.guiWidth() && z1 <= guiGraphics.guiHeight()) {
                           int rgb = defenseRgb(config, defences);
                           int fillColor = alpha << 24 | rgb & 16777215;
                           int borderColor = 0xFF000000 | rgb & 16777215;
                           this.drawBox(guiGraphics, x1, z1, x2, z2, fillColor, borderColor, borderThickness);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   public void renderGuildMapLayer(Screen screen, GuiGraphics guiGraphics) {
      if (!this.isDisabled()) {
         if (screen instanceof AbstractMapScreenAccessor accessor) {
            Collection<TerritoryPoi> pois = Models.Territory.getTerritoryPois();
            if (pois != null && !pois.isEmpty()) {
               long now = System.currentTimeMillis();
               if (now - this.lastLogTime >= 1000L) {
                  this.lastLogTime = now;
                  long withInfoCount = pois.stream().filter(p -> p.getTerritoryInfo() != null).count();
                  PotsmodClient.LOGGER.info("overlay render: selected={} withInfo={}/{}", new Object[]{this.selectedGuilds, withInfoCount, pois.size()});
               }

               PotsmodConfigData config = PotsmodConfig.getData();
               float mapCenterX = accessor.getMapCenterX();
               float mapCenterZ = accessor.getMapCenterZ();
               float centerX = accessor.getCenterX();
               float centerZ = accessor.getCenterZ();
               float zoomRenderScale = accessor.getZoomRenderScale();
               this.renderDefenseTints(guiGraphics, mapCenterX, mapCenterZ, centerX, centerZ, zoomRenderScale, config.getDefenseOverlayOpacity());
               if (config.isMapLinkHighlights()) {
                  this.renderConnectionHighlights(guiGraphics, pois, mapCenterX, mapCenterZ, centerX, centerZ, zoomRenderScale, config);
               }
            }
         }
      }
   }

   private void renderConnectionHighlights(
      GuiGraphics guiGraphics,
      Collection<TerritoryPoi> pois,
      float mapCenterX,
      float mapCenterZ,
      float centerX,
      float centerZ,
      float zoomRenderScale,
      PotsmodConfigData config
   ) {
      if (this.selectedTerritory != null && this.connectionMode != DefenseColorOverlayFeature.ConnectionMode.OFF) {
         Set<String> connectedTerritories = Collections.emptySet();
         if (this.connectionMode == DefenseColorOverlayFeature.ConnectionMode.CONNS) {
            connectedTerritories = TerritoryUtils.reach(this.selectedTerritory, 1);
         } else if (this.connectionMode == DefenseColorOverlayFeature.ConnectionMode.EXTERNALS) {
            connectedTerritories = TerritoryUtils.reach(this.selectedTerritory, 3);
         }

         int activeColor = this.connectionMode == DefenseColorOverlayFeature.ConnectionMode.CONNS
            ? config.getHighlightColorConns()
            : config.getHighlightColorExternals();
         int connFillColor = -2147483648 | activeColor & 16777215;
         int connBorderColor = 0xFF000000 | activeColor & 16777215;
         int borderThickness = config.getDefenseOverlayBorderThickness();

         for (TerritoryPoi poi : pois) {
            TerritoryInfo profile = TerritoryUtils.bounds(poi.getName(), poi.getTerritoryInfo());
            if (profile != null) {
               String territoryName = poi.getName();
               boolean isConnected = connectedTerritories.contains(territoryName);
               boolean isSelected = Objects.equals(territoryName, this.selectedTerritory);
               if (isConnected || isSelected) {
                  float renderX = MapRenderer.getRenderX(poi, mapCenterX, centerX, zoomRenderScale);
                  float renderZ = MapRenderer.getRenderZ(poi, mapCenterZ, centerZ, zoomRenderScale);
                  int startX = profile.getStartX();
                  int startZ = profile.getStartZ();
                  int endX = profile.getEndX();
                  int endZ = profile.getEndZ();
                  float halfW = (float)Math.abs(endX - startX) * zoomRenderScale / 2.0F;
                  float halfH = (float)Math.abs(endZ - startZ) * zoomRenderScale / 2.0F;
                  int x1 = Math.round(renderX - halfW);
                  int z1 = Math.round(renderZ - halfH);
                  int x2 = Math.round(renderX + halfW);
                  int z2 = Math.round(renderZ + halfH);
                  if (x2 >= 0 && z2 >= 0 && x1 <= guiGraphics.guiWidth() && z1 <= guiGraphics.guiHeight()) {
                     if (isConnected) {
                        this.drawBox(guiGraphics, x1, z1, x2, z2, connFillColor, connBorderColor, Math.max(1, borderThickness));
                     }

                     if (isSelected) {
                        this.drawOutline(guiGraphics, x1, z1, x2, z2, -1, Math.max(2, borderThickness));
                     }
                  }
               }
            }
         }
      }
   }

   private void renderButton(GuiGraphics guiGraphics, int mouseX, int mouseY) {
      boolean hovered = this.isOverButton((double)mouseX, (double)mouseY);
      int bgColor = hovered ? -584965598 : -1442840576;
      int borderColor = hovered ? -1 : -8947849;
      guiGraphics.fill(10, 30, 106, 48, bgColor);
      guiGraphics.fill(10, 30, 106, 31, borderColor);
      guiGraphics.fill(10, 47, 106, 48, borderColor);
      guiGraphics.fill(10, 30, 11, 48, borderColor);
      guiGraphics.fill(105, 30, 106, 48, borderColor);
      Font font = Minecraft.getInstance().font;
      String text = "Highlight: " + this.connectionMode.name();
      PotsmodConfigData config = PotsmodConfig.getData();
      int activeColor = this.connectionMode == DefenseColorOverlayFeature.ConnectionMode.CONNS
         ? config.getHighlightColorConns()
         : config.getHighlightColorExternals();
      int textColor = this.connectionMode == DefenseColorOverlayFeature.ConnectionMode.OFF ? -5592406 : 0xFF000000 | activeColor & 16777215;
      int textX = 10 + (96 - font.width(text)) / 2;
      int textY = 35;
      guiGraphics.drawString(font, text, textX, textY, textColor, false);
   }

   private void drawBox(GuiGraphics g, int x1, int z1, int x2, int z2, int fillColor, int borderColor, int borderWidth) {
      g.fill(x1, z1, x2, z2, fillColor);
      if (borderWidth > 0) {
         this.drawOutline(g, x1, z1, x2, z2, borderColor, borderWidth);
      }
   }

   private void drawOutline(GuiGraphics g, int x1, int z1, int x2, int z2, int color, int thickness) {
      int t = Math.min(thickness, Math.min((x2 - x1) / 2, (z2 - z1) / 2));
      if (t > 0) {
         g.fill(x1, z1, x2, z1 + t, color);
         g.fill(x1, z2 - t, x2, z2, color);
         g.fill(x1, z1 + t, x1 + t, z2 - t, color);
         g.fill(x2 - t, z1 + t, x2, z2 - t, color);
      }
   }

   private static int defenseRgb(PotsmodConfigData config, GuildResourceValues defences) {
      if (defences == null) {
         return 0;
      } else if (defences == GuildResourceValues.VERY_LOW) {
         return config.getDefenseColorVeryLow();
      } else if (defences == GuildResourceValues.LOW) {
         return config.getDefenseColorLow();
      } else if (defences == GuildResourceValues.MEDIUM) {
         return config.getDefenseColorMedium();
      } else if (defences == GuildResourceValues.HIGH) {
         return config.getDefenseColorHigh();
      } else {
         return defences == GuildResourceValues.VERY_HIGH ? config.getDefenseColorVeryHigh() : 0;
      }
   }

   public static enum ConnectionMode {
      OFF,
      CONNS,
      EXTERNALS;

      public DefenseColorOverlayFeature.ConnectionMode next() {
         return values()[(this.ordinal() + 1) % values().length];
      }
   }
}
