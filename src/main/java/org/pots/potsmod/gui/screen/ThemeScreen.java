package org.pots.potsmod.gui.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.gui.theme.ThemeOption;
import org.pots.potsmod.gui.theme.GuiTheme;

/**
 * Live theme preview and selector screen with Keep/Discard snapshot rollback.
 */
public class ThemeScreen extends PanelScreen {
    private final ThemeOption originalTheme;
    private boolean discarded;

    public ThemeScreen(Screen parent) {
        super(parent, Component.literal("Theme Editor"));
        this.panelWidth = 380;
        this.panelHeight = 250;
        this.originalTheme = PotsmodConfig.getClickGuiThemeOption();
    }

    @Override
    protected void init() {
        super.init();
        int left = panelLeft();
        int top = panelTop();

        addRenderableWidget(Button.builder(Component.literal("Cycle Theme: " + PotsmodConfig.getClickGuiThemeOption().name()), btn -> {
            ThemeOption[] values = ThemeOption.values();
            ThemeOption next = values[(PotsmodConfig.getClickGuiThemeOption().ordinal() + 1) % values.length];
            PotsmodConfig.getData().setClickGuiTheme(next.name());
            btn.setMessage(Component.literal("Cycle Theme: " + next.name()));
        }).bounds(left + 20, top + 36, panelWidth - 40, 20).build());

        int btnY = top + panelHeight - 30;
        addRenderableWidget(Button.builder(Component.literal("Keep"), btn -> {
            PotsmodConfig.save();
            onClose();
        }).bounds(left + 20, btnY, 100, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Discard"), btn -> {
            PotsmodConfig.getData().setClickGuiTheme(originalTheme.name());
            discarded = true;
            onClose();
        }).bounds(left + panelWidth - 120, btnY, 100, 20).build());
    }

    @Override
    protected void renderPanelContent(GuiGraphics g, GuiTheme theme, int mouseX, int mouseY, float delta) {
        int left = panelLeft() + 20;
        int y = panelTop() + 70;
        int[] colors = {
            theme.background(),
            theme.secondary(),
            theme.accentColor(),
            theme.textColor(),
            theme.secondaryText(),
            theme.overlay()
        };
        String[] labels = {"Background", "Secondary", "Accent", "Text", "Subtext", "Overlay"};
        for (int i = 0; i < colors.length; i++) {
            int rowY = y + i * 22;
            g.fill(left, rowY, left + 18, rowY + 14, colors[i]);
            g.drawString(font, labels[i], left + 26, rowY + 3, theme.textColor(), false);
        }
    }

    @Override
    public void onClose() {
        if (!discarded) {
            PotsmodConfig.save();
        }
        super.onClose();
    }
}
