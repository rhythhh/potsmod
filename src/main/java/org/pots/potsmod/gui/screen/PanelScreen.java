package org.pots.potsmod.gui.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.pots.potsmod.gui.GuiStyle;
import org.pots.potsmod.gui.theme.GuiTheme;

/**
 * Reusable base screen for centered modal/panel-style screens in potsmod.
 */
public abstract class PanelScreen extends Screen {
    protected final Screen parent;
    protected int panelWidth = 360;
    protected int panelHeight = 240;

    protected PanelScreen(Screen parent, Component title) {
        super(title);
        this.parent = parent;
    }

    protected int panelLeft() {
        return (width - panelWidth) / 2;
    }

    protected int panelTop() {
        return (height - panelHeight) / 2;
    }

    protected void drawPanelBackground(GuiGraphics g, GuiTheme theme) {
        int left = panelLeft();
        int top = panelTop();
        int right = left + panelWidth;
        int bottom = top + panelHeight;
        g.fill(0, 0, width, height, 0x88000000);
        g.fill(left - 1, top - 1, right + 1, bottom + 1, theme.accentColor());
        g.fill(left, top, right, bottom, theme.background());
        g.fill(left, top, right, top + 24, theme.secondary());
        g.drawCenteredString(font, GuiStyle.styled(title.getString()), width / 2, top + 8, theme.textColor());
    }

    @Override
    public void render(@NotNull GuiGraphics g, int mouseX, int mouseY, float delta) {
        GuiTheme theme = GuiStyle.configuredTheme(1.0);
        drawPanelBackground(g, theme);
        renderPanelContent(g, theme, mouseX, mouseY, delta);
        super.render(g, mouseX, mouseY, delta);
    }

    protected abstract void renderPanelContent(GuiGraphics g, GuiTheme theme, int mouseX, int mouseY, float delta);

    @Override
    public void onClose() {
        if (minecraft != null) {
            minecraft.setScreen(parent);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
