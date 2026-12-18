package org.pots.potsmod.mixin.wynntils;

import com.wynntils.models.territories.TerritoryInfo;
import com.wynntils.models.territories.type.GuildResource;
import com.wynntils.screens.maps.GuildMapScreen;
import com.wynntils.services.map.pois.TerritoryPoi;
import com.wynntils.utils.colors.CustomColor;
import com.wynntils.utils.render.RenderUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.managers.TerritoryBaseManager;
import org.pots.potsmod.models.records.TerritoryBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin({TerritoryPoi.class})
public abstract class TerritoryPoiMixin {
   @Unique
   private static final Identifier TEX_EMERALD = Identifier.fromNamespaceAndPath("potsmod", "textures/res/emerald.png");
   @Unique
   private static final Identifier TEX_ORE = Identifier.fromNamespaceAndPath("potsmod", "textures/res/ore.png");
   @Unique
   private static final Identifier TEX_WOOD = Identifier.fromNamespaceAndPath("potsmod", "textures/res/wood.png");
   @Unique
   private static final Identifier TEX_FISH = Identifier.fromNamespaceAndPath("potsmod", "textures/res/fish.png");
   @Unique
   private static final Identifier TEX_CROP = Identifier.fromNamespaceAndPath("potsmod", "textures/res/crop.png");

   @Shadow
   public abstract TerritoryInfo getTerritoryInfo();

   @ModifyVariable(
      method = {"renderAt"},
      at = @At(
         value = "INVOKE",
         target = "Ljava/util/List;stream()Ljava/util/stream/Stream;"
      ),
      ordinal = 0
   )
   private List<CustomColor> modifyBoxColors(List<CustomColor> colors) {
      return colors;
   }

   @Redirect(
      method = {"renderAt"},
      at = @At(
         value = "INVOKE",
         target = "Lcom/wynntils/utils/render/RenderUtils;drawMulticoloredRectBorders(Lnet/minecraft/client/gui/GuiGraphics;Ljava/util/List;FFFFFF)V"
      )
   )
   private void potsmod$renderBorderAndResourceIcons(
      GuiGraphics graphics, List<CustomColor> colors, float x, float y, float width, float height, float borderWidth, float borderOffset
   ) {
      RenderUtils.drawMulticoloredRectBorders(graphics, colors, x, y, width, height, borderWidth, borderOffset);
      this.potsmod$renderBottomResourceIcons(graphics, x, y, width, height);
   }

   @Unique
   private void potsmod$renderBottomResourceIcons(GuiGraphics graphics, float x, float y, float width, float height) {
      if (PotsmodConfig.getData().isWynntilsMapResourceIcons()) {
         if (graphics != null && !(width < 12.0F) && !(height < 12.0F)) {
            if (Minecraft.getInstance().screen instanceof GuildMapScreen) {
               String name = ((TerritoryPoi)(Object)this).getName();
               TerritoryBase base = name != null ? TerritoryBaseManager.getTerritory(name) : null;
               Map<GuildResource, Integer> generators = base != null ? base.productions() : null;
               if (generators == null || generators.isEmpty()) {
                  TerritoryInfo info = this.getTerritoryInfo();
                  if (info == null) {
                     return;
                  }

                  generators = info.getGenerators();
               }

               if (generators != null && !generators.isEmpty()) {
                  List<Identifier> icons = new ArrayList<>(5);
                  Integer em = generators.get(GuildResource.EMERALD);
                  if (em != null && em >= 18000) {
                     icons.add(TEX_EMERALD);
                  }

                  for (GuildResource res : new GuildResource[]{GuildResource.ORE, GuildResource.WOOD, GuildResource.FISH, GuildResource.CROP}) {
                     Integer amt = generators.get(res);
                     if (amt != null && amt > 0) {
                        icons.add(potsmod$textureFor(res));
                        if (amt >= 7200) {
                           icons.add(potsmod$textureFor(res));
                        }
                     }
                  }

                  if (icons.isEmpty() && em != null && em > 0) {
                     icons.add(TEX_EMERALD);
                  }

                  if (!icons.isEmpty()) {
                     float cfgScale = Math.max(0.5F, Math.min(2.5F, PotsmodConfig.getData().getWynntilsMapResourceIconScale()));
                     int cols = icons.size() >= 4 ? 2 : icons.size();
                     int rows = (icons.size() + cols - 1) / cols;
                     float baseSize = 10.0F * cfgScale;
                     int iconSize = Math.max(4, Math.round(baseSize));
                     int spacing = Math.max(1, Math.round((float)iconSize * 0.15F));
                     float availW = Math.max(8.0F, width - 4.0F);
                     float availH = Math.max(8.0F, height - 4.0F);
                     if ((float)(cols * iconSize + (cols - 1) * spacing) > availW) {
                        iconSize = Math.max(4, (int)Math.floor((double)((availW - (float)((cols - 1) * spacing)) / (float)cols)));
                     }

                     if ((float)(rows * iconSize + (rows - 1) * spacing) > availH) {
                        iconSize = Math.max(4, (int)Math.floor((double)((availH - (float)((rows - 1) * spacing)) / (float)rows)));
                     }

                     spacing = Math.max(1, Math.round((float)iconSize * 0.15F));
                     int totalW = cols * iconSize + (cols - 1) * spacing;
                     int totalH = rows * iconSize + (rows - 1) * spacing;
                     int startX = Math.round(x + (width - (float)totalW) * 0.5F);
                     int startY = Math.round(y + height - (float)totalH - Math.max(1.5F, height * 0.04F));

                     for (int i = 0; i < icons.size(); i++) {
                        int col = i % cols;
                        int row = i / cols;
                        int drawX = startX + col * (iconSize + spacing);
                        int drawY = startY + row * (iconSize + spacing);
                        graphics.blit(RenderPipelines.GUI_TEXTURED, icons.get(i), drawX, drawY, 0.0F, 0.0F, iconSize, iconSize, iconSize, iconSize);
                     }
                  }
               }
            }
         }
      }
   }

   @Unique
   private static Identifier potsmod$textureFor(GuildResource res) {
      return switch (res) {
         case EMERALD -> TEX_EMERALD;
         case ORE -> TEX_ORE;
         case WOOD -> TEX_WOOD;
         case FISH -> TEX_FISH;
         case CROP -> TEX_CROP;
         default -> throw new MatchException(null, null);
      };
   }
}
