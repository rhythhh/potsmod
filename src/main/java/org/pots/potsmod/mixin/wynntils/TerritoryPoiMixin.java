package org.pots.potsmod.mixin.wynntils;

import com.wynntils.models.territories.TerritoryInfo;
import com.wynntils.models.territories.type.GuildResource;
import com.wynntils.screens.maps.GuildMapScreen;
import com.wynntils.services.map.pois.TerritoryPoi;
import com.wynntils.utils.colors.CustomColor;
import com.wynntils.utils.render.RenderUtils;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Mixin(TerritoryPoi.class)
public abstract class TerritoryPoiMixin {

    @Unique private static final Identifier TEX_EMERALD = Identifier.fromNamespaceAndPath("potsmod", "textures/res/emerald.png");
    @Unique private static final Identifier TEX_ORE = Identifier.fromNamespaceAndPath("potsmod", "textures/res/ore.png");
    @Unique private static final Identifier TEX_WOOD = Identifier.fromNamespaceAndPath("potsmod", "textures/res/wood.png");
    @Unique private static final Identifier TEX_FISH = Identifier.fromNamespaceAndPath("potsmod", "textures/res/fish.png");
    @Unique private static final Identifier TEX_CROP = Identifier.fromNamespaceAndPath("potsmod", "textures/res/crop.png");

    @Shadow
    public abstract TerritoryInfo getTerritoryInfo();

    @ModifyVariable(
            method = "renderAt",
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
            method = "renderAt",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/wynntils/utils/render/RenderUtils;drawMulticoloredRectBorders(Lnet/minecraft/client/gui/GuiGraphics;Ljava/util/List;FFFFFF)V"
            )
    )
    private void potsmod$renderBorderAndResourceIcons(
            GuiGraphics graphics,
            List<CustomColor> colors,
            float x,
            float y,
            float width,
            float height,
            float borderWidth,
            float borderOffset
    ) {
        RenderUtils.drawMulticoloredRectBorders(graphics, colors, x, y, width, height, borderWidth, borderOffset);
        potsmod$renderBottomResourceIcons(graphics, x, y, width, height);
    }

    @Unique
    private void potsmod$renderBottomResourceIcons(GuiGraphics graphics, float x, float y, float width, float height) {
        if (!PotsmodConfig.getData().isWynntilsMapResourceIcons()) return;
        if (graphics == null || width < 12f || height < 12f) return;
        if (!(Minecraft.getInstance().screen instanceof GuildMapScreen)) return;

        String name = ((TerritoryPoi) (Object) this).getName();
        TerritoryBase base = name != null ? TerritoryBaseManager.getTerritory(name) : null;
        Map<GuildResource, Integer> generators = base != null ? base.productions() : null;
        if (generators == null || generators.isEmpty()) {
            TerritoryInfo info = getTerritoryInfo();
            if (info == null) return;
            generators = info.getGenerators();
        }
        if (generators == null || generators.isEmpty()) return;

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
        if (icons.isEmpty()) return;

        float cfgScale = Math.max(0.5f, Math.min(2.5f, PotsmodConfig.getData().getWynntilsMapResourceIconScale()));
        int cols = icons.size() >= 4 ? 2 : icons.size();
        int rows = (icons.size() + cols - 1) / cols;
        float baseSize = 10f * cfgScale;
        int iconSize = Math.max(4, Math.round(baseSize));
        int spacing = Math.max(1, Math.round(iconSize * 0.15f));

        // Clamp iconSize so the grid never overflows the territory tile width or height
        float availW = Math.max(8f, width - 4f);
        float availH = Math.max(8f, height - 4f);
        if (cols * iconSize + (cols - 1) * spacing > availW) {
            iconSize = Math.max(4, (int) Math.floor((availW - (cols - 1) * spacing) / cols));
        }
        if (rows * iconSize + (rows - 1) * spacing > availH) {
            iconSize = Math.max(4, (int) Math.floor((availH - (rows - 1) * spacing) / rows));
        }
        spacing = Math.max(1, Math.round(iconSize * 0.15f));

        int totalW = cols * iconSize + (cols - 1) * spacing;
        int totalH = rows * iconSize + (rows - 1) * spacing;
        int startX = Math.round(x + (width - totalW) * 0.5f);
        int startY = Math.round(y + height - totalH - Math.max(1.5f, height * 0.04f));

        for (int i = 0; i < icons.size(); i++) {
            int col = i % cols;
            int row = i / cols;
            int drawX = startX + col * (iconSize + spacing);
            int drawY = startY + row * (iconSize + spacing);
            graphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    icons.get(i),
                    drawX, drawY,
                    0.0f, 0.0f,
                    iconSize, iconSize,
                    iconSize, iconSize
            );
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
        };
    }
}
