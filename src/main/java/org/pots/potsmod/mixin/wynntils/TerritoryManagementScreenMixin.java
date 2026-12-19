package org.pots.potsmod.mixin.wynntils;

import com.wynntils.core.components.Models;
import com.wynntils.models.items.items.gui.TerritoryItem;
import com.wynntils.models.territories.TerritoryInfo;
import com.wynntils.screens.territorymanagement.TerritoryManagementHolder;
import com.wynntils.screens.territorymanagement.TerritoryManagementScreen;
import com.wynntils.utils.colors.CustomColor;
import com.wynntils.utils.render.MapRenderer;
import com.wynntils.utils.render.RenderUtils;
import com.wynntils.utils.type.Pair;
import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.managers.TerritoryBaseManager;
import org.pots.potsmod.models.records.TerritoryBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   value = {TerritoryManagementScreen.class},
   remap = false
)
public abstract class TerritoryManagementScreenMixin {
   @Shadow
   private boolean mapMode;
   @Shadow
   private TerritoryManagementHolder holder;
   @Unique
   private float rmodTargetZoom = -1.0F;
   @Unique
   private float rmodTargetCenterX = Float.NaN;
   @Unique
   private float rmodTargetCenterZ = Float.NaN;

   @Inject(
      method = {"mouseScrolled"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = true
   )
   private void onMouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount, CallbackInfoReturnable<Boolean> cir) {
      if (PotsmodConfig.isCustomEconomyMenuEnabled()) {
         if (this.mapMode && verticalAmount != 0.0) {
            AbstractMapScreenAccessor accessor = (AbstractMapScreenAccessor)this;
            float currentZoom = accessor.getZoomLevel();
            float currentCenterX = accessor.getMapCenterX();
            float currentCenterZ = accessor.getMapCenterZ();
            float screenCenterX = accessor.getCenterX();
            float screenCenterZ = accessor.getCenterZ();
            if (this.rmodTargetZoom < 0.0F) {
               this.rmodTargetZoom = currentZoom;
               this.rmodTargetCenterX = currentCenterX;
               this.rmodTargetCenterZ = currentCenterZ;
            }

            float curScale = MapRenderer.getZoomRenderScaleFromLevel(this.rmodTargetZoom);
            float worldX = this.rmodTargetCenterX + (float)(mouseX - (double)screenCenterX) / curScale;
            float worldZ = this.rmodTargetCenterZ + (float)(mouseY - (double)screenCenterZ) / curScale;
            float delta = (float)verticalAmount * 2.5F;
            this.rmodTargetZoom = Math.max(1.0F, Math.min(100.0F, this.rmodTargetZoom + delta));
            float futureScale = MapRenderer.getZoomRenderScaleFromLevel(this.rmodTargetZoom);
            this.rmodTargetCenterX = worldX - (float)(mouseX - (double)screenCenterX) / futureScale;
            this.rmodTargetCenterZ = worldZ - (float)(mouseY - (double)screenCenterZ) / futureScale;
            cir.setReturnValue(true);
         }
      }
   }

   @Inject(
      method = {"doRender"},
      at = {@At("HEAD")},
      remap = true
   )
   private void onDoRender(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
      if (PotsmodConfig.isCustomEconomyMenuEnabled()) {
         if (this.mapMode) {
            AbstractMapScreenAccessor accessor = (AbstractMapScreenAccessor)this;
            if (this.rmodTargetZoom >= 0.0F) {
               float curZoom = accessor.getZoomLevel();
               float curCx = accessor.getMapCenterX();
               float curCz = accessor.getMapCenterZ();
               float zoomDiff = this.rmodTargetZoom - curZoom;
               float cxDiff = this.rmodTargetCenterX - curCx;
               float czDiff = this.rmodTargetCenterZ - curCz;
               if (!(Math.abs(zoomDiff) > 0.05F) && !(Math.abs(cxDiff) > 0.5F) && !(Math.abs(czDiff) > 0.5F)) {
                  accessor.callSetZoomLevel(this.rmodTargetZoom);
                  accessor.setMapCenterX(this.rmodTargetCenterX);
                  accessor.setMapCenterZ(this.rmodTargetCenterZ);
                  this.rmodTargetZoom = -1.0F;
               } else {
                  float factor = 0.35F;
                  accessor.callSetZoomLevel(curZoom + zoomDiff * factor);
                  accessor.setMapCenterX(curCx + cxDiff * factor);
                  accessor.setMapCenterZ(curCz + czDiff * factor);
               }
            }
         }
      }
   }

   @Inject(
      method = {"renderMapScreen"},
      at = {@At(
         value = "INVOKE",
         target = "Lcom/wynntils/screens/territorymanagement/TerritoryManagementScreen;renderPois(Lnet/minecraft/client/gui/GuiGraphics;II)V"
      )},
      remap = true
   )
   private void onRenderMapScreenPois(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
      if (PotsmodConfig.isCustomEconomyMenuEnabled()) {
         AbstractMapScreenAccessor accessor = (AbstractMapScreenAccessor)this;
         float mapCenterX = accessor.getMapCenterX();
         float mapCenterZ = accessor.getMapCenterZ();
         float centerX = accessor.getCenterX();
         float centerZ = accessor.getCenterZ();
         float zoomRenderScale = accessor.getZoomRenderScale();
         if (zoomRenderScale >= 0.08F && this.holder != null) {
            var ownedItems = this.holder.territoryItems();
            if (ownedItems != null && !ownedItems.isEmpty()) {
               this.renderOwnedConnections(g, mapCenterX, mapCenterZ, centerX, centerZ, zoomRenderScale, ownedItems);
               this.renderOwnedHqTriangles(g, mapCenterX, mapCenterZ, centerX, centerZ, zoomRenderScale, ownedItems);
            }
         }
      }
   }

   @Unique
   private void renderOwnedConnections(GuiGraphics g, float mapCenterX, float mapCenterZ, float centerX, float centerZ, float zoomRenderScale, Collection<Pair<ItemStack, TerritoryItem>> ownedItems) {
      if (!(zoomRenderScale < 0.08F)) {
         Set<String> owned = new HashSet<>();
         String hqName = null;

         for (Pair<ItemStack, TerritoryItem> pair : ownedItems) {
            if (pair != null && pair.b() != null) {
               String name = ((TerritoryItem)pair.b()).getName();
               owned.add(name);
               if (((TerritoryItem)pair.b()).isHeadquarters()) {
                  hqName = name;
               }
            }
         }

         if (!owned.isEmpty()) {
            Map<String, TerritoryBase> catalog = TerritoryBaseManager.getTerritories();
            if (catalog != null) {
               float fade = Math.min(1.0F, (zoomRenderScale - 0.08F) / 0.12F);
               float lineWidth = Math.max(1.1F, Math.min(2.2F, 1.5F * zoomRenderScale * 2.2F));
               Set<String> drawn = new HashSet<>();

               for (String terrName : owned) {
                  TerritoryBase base = catalog.get(terrName);
                  if (base != null && base.connections() != null) {
                     TerritoryInfo p1 = Models.Territory.getApiTerritoryInfo(terrName);
                     if (p1 != null) {
                        float x1 = MapRenderer.getRenderX((p1.getStartX() + p1.getEndX()) / 2, mapCenterX, centerX, zoomRenderScale);
                        float z1 = MapRenderer.getRenderZ((p1.getStartZ() + p1.getEndZ()) / 2, mapCenterZ, centerZ, zoomRenderScale);
                        boolean isHq1 = terrName.equalsIgnoreCase(hqName);

                        for (String connName : base.connections()) {
                           if (owned.contains(connName)) {
                              String pairKey = terrName.compareTo(connName) < 0 ? terrName + "<->" + connName : connName + "<->" + terrName;
                              if (drawn.add(pairKey)) {
                                 TerritoryInfo p2 = Models.Territory.getApiTerritoryInfo(connName);
                                 if (p2 != null) {
                                    float x2 = MapRenderer.getRenderX((p2.getStartX() + p2.getEndX()) / 2, mapCenterX, centerX, zoomRenderScale);
                                    float z2 = MapRenderer.getRenderZ((p2.getStartZ() + p2.getEndZ()) / 2, mapCenterZ, centerZ, zoomRenderScale);
                                    boolean isHq2 = connName.equalsIgnoreCase(hqName);
                                    boolean connectedToHq = isHq1 || isHq2;
                                    int baseColor = connectedToHq ? 2003199 : 16775885;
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
   }

   @Unique
   private void renderOwnedHqTriangles(GuiGraphics g, float mapCenterX, float mapCenterZ, float centerX, float centerZ, float zoomRenderScale, Collection<Pair<ItemStack, TerritoryItem>> ownedItems) {
      if (!(zoomRenderScale < 0.25F)) {
         String hqName = null;
         Set<String> owned = new HashSet<>();

         for (Pair<ItemStack, TerritoryItem> pair : ownedItems) {
            if (pair != null && pair.b() != null) {
               String name = ((TerritoryItem)pair.b()).getName();
               owned.add(name);
               if (((TerritoryItem)pair.b()).isHeadquarters()) {
                  hqName = name;
               }
            }
         }

         if (hqName != null) {
            TerritoryBase base = TerritoryBaseManager.getTerritory(hqName);
            if (base != null && base.connections() != null) {
               TerritoryInfo hqProf = Models.Territory.getApiTerritoryInfo(hqName);
               if (hqProf != null) {
                  float alphaFactor = Math.min(1.0F, (zoomRenderScale - 0.25F) / 0.25F);
                  int alpha = (int)(255.0F * alphaFactor);
                  int triColor = alpha << 24 | 16766720;
                  float hqMinX = MapRenderer.getRenderX(Math.min(hqProf.getStartX(), hqProf.getEndX()), mapCenterX, centerX, zoomRenderScale);
                  float hqMaxX = MapRenderer.getRenderX(Math.max(hqProf.getStartX(), hqProf.getEndX()), mapCenterX, centerX, zoomRenderScale);
                  float hqMinZ = MapRenderer.getRenderZ(Math.min(hqProf.getStartZ(), hqProf.getEndZ()), mapCenterZ, centerZ, zoomRenderScale);
                  float hqMaxZ = MapRenderer.getRenderZ(Math.max(hqProf.getStartZ(), hqProf.getEndZ()), mapCenterZ, centerZ, zoomRenderScale);
                  float cx1 = (hqMinX + hqMaxX) / 2.0F;
                  float cz1 = (hqMinZ + hqMaxZ) / 2.0F;

                  for (String connName : base.connections()) {
                     if (owned.contains(connName)) {
                        TerritoryInfo p2 = Models.Territory.getApiTerritoryInfo(connName);
                        if (p2 != null) {
                           float cx2 = MapRenderer.getRenderX((p2.getStartX() + p2.getEndX()) / 2, mapCenterX, centerX, zoomRenderScale);
                           float cz2 = MapRenderer.getRenderZ((p2.getStartZ() + p2.getEndZ()) / 2, mapCenterZ, centerZ, zoomRenderScale);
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

   @Unique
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
}
