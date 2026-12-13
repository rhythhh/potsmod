package org.pots.potsmod.models.render;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

public interface TextOverlay {

    String defaultValue();

    void onHudRender(GuiGraphics drawContext, DeltaTracker tickCounter);

    default void drawCenteredText(GuiGraphics drawContext, Minecraft client, String text, int x, int y, int color) {
        drawAlignedText(drawContext, client, text, x, y, color);
    }

    default void drawAlignedText(GuiGraphics drawContext, Minecraft client, String text, int x, int y, int color) {
        int textWidth = client.font.width(text);
        int drawX = switch (getAlignment()) {
            case LEFT -> x;
            case CENTER -> x - textWidth / 2;
            case RIGHT -> x - textWidth;
        };
        drawContext.drawString(client.font, text, drawX, y - client.font.lineHeight / 2, color, true);
    }

    default int getXOffset() {
        return 0;
    }

    default void setXOffset(int xOffset) {
    }

    default int getYOffset() {
        return 0;
    }

    default void setYOffset(int yOffset) {
    }

    default float getScale() {
        return 1.0f;
    }

    default void setScale(float scale) {
    }

    default boolean isEnabled() {
        return true;
    }

    default void setEnabled(boolean enabled) {
    }

    default HudAlignment getAlignment() {
        return HudAlignment.CENTER;
    }

    default void setAlignment(HudAlignment alignment) {
    }
}
