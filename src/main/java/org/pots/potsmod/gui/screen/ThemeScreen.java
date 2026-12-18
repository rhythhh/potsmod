package org.pots.potsmod.gui.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.gui.theme.FarmGui;
import org.pots.potsmod.gui.theme.GuiTheme;
import org.pots.potsmod.gui.theme.ThemeOption;

public class ThemeScreen extends PanelScreen {
   private final ThemeOption originalTheme;
   private boolean discarded;

   public ThemeScreen(Screen parent) {
      super(parent, Component.literal("Theme Editor"));
      this.panelWidth = 380;
      this.panelHeight = 250;
      this.originalTheme = PotsmodConfig.getClickGuiThemeOption();
   }

   protected void init() {
      this.panelWidth = Math.min(380, this.width - 12);
      this.panelHeight = Math.min(250, this.height - 12);
      super.init();
      int left = this.panelLeft();
      int top = this.panelTop();
      this.addRenderableWidget(Button.builder(Component.literal("Cycle Theme: " + PotsmodConfig.getClickGuiThemeOption().name()), btn -> {
         ThemeOption[] values = ThemeOption.values();
         ThemeOption next = values[(PotsmodConfig.getClickGuiThemeOption().ordinal() + 1) % values.length];
         PotsmodConfig.getData().setClickGuiTheme(next.name());
         btn.setMessage(Component.literal("Cycle Theme: " + next.name()));
      }).bounds(left + 20, top + 36, this.panelWidth - 40, 20).build());
      int btnY = top + this.panelHeight - 30;
      this.addRenderableWidget(Button.builder(Component.literal("Keep"), btn -> {
         PotsmodConfig.save();
         this.onClose();
      }).bounds(left + 20, btnY, 100, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("Discard"), btn -> {
         PotsmodConfig.getData().setClickGuiTheme(this.originalTheme.name());
         this.discarded = true;
         this.onClose();
      }).bounds(left + this.panelWidth - 120, btnY, 100, 20).build());
   }

   @Override
   protected void drawPanelBackground(GuiGraphics g, GuiTheme theme) {
      FarmGui.toolFrame(g, this.font, this.panelLeft(), this.panelTop(), this.panelWidth, this.panelHeight, this.getTitle().getString());
   }

   @Override
   protected void renderPanelContent(GuiGraphics g, GuiTheme theme, int mouseX, int mouseY, float delta) {
      int left = this.panelLeft() + 15;
      int y = this.panelTop() + 64;
      int[] colors = new int[]{theme.background(), theme.secondary(), theme.accentColor(), theme.textColor(), theme.secondaryText(), theme.overlay()};
      String[] labels = new String[]{"Background", "Secondary", "Accent", "Text", "Subtext", "Overlay"};

      for (int i = 0; i < colors.length; i++) {
         int col = i / 3;
         int rowY = y + i % 3 * Math.max(15, Math.min(25, (this.panelHeight - 101) / 3));
         int chipX = left + col * ((this.panelWidth - 26) / 2);
         FarmGui.swatch(g, chipX, rowY, 20, 14, colors[i], false);
         FarmGui.text(g, this.font, labels[i], chipX + 24, rowY + 3, (this.panelWidth - 26) / 2 - 25, -4916);
      }
   }

   @Override
   public void onClose() {
      if (!this.discarded) {
         PotsmodConfig.save();
      }

      super.onClose();
   }
}
