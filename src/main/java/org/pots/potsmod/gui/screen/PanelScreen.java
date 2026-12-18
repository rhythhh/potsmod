package org.pots.potsmod.gui.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.pots.potsmod.gui.GuiStyle;
import org.pots.potsmod.gui.theme.GuiTheme;

public abstract class PanelScreen extends Screen {
   protected final Screen parent;
   protected int panelWidth = 360;
   protected int panelHeight = 240;

   protected PanelScreen(Screen parent, Component title) {
      super(title);
      this.parent = parent;
   }

   protected int panelLeft() {
      return (this.width - this.panelWidth) / 2;
   }

   protected int panelTop() {
      return (this.height - this.panelHeight) / 2;
   }

   protected void drawPanelBackground(GuiGraphics g, GuiTheme theme) {
      int left = this.panelLeft();
      int top = this.panelTop();
      int right = left + this.panelWidth;
      int bottom = top + this.panelHeight;
      g.fill(0, 0, this.width, this.height, -2013265920);
      g.fill(left - 1, top - 1, right + 1, bottom + 1, theme.accentColor());
      g.fill(left, top, right, bottom, theme.background());
      g.fill(left, top, right, top + 24, theme.secondary());
      g.drawCenteredString(this.font, GuiStyle.styled(this.title.getString()), this.width / 2, top + 8, theme.textColor());
   }

   public void render(@NotNull GuiGraphics g, int mouseX, int mouseY, float delta) {
      GuiTheme theme = GuiStyle.configuredTheme(1.0);
      this.drawPanelBackground(g, theme);
      this.renderPanelContent(g, theme, mouseX, mouseY, delta);
      super.render(g, mouseX, mouseY, delta);
   }

   protected abstract void renderPanelContent(GuiGraphics var1, GuiTheme var2, int var3, int var4, float var5);

   public void onClose() {
      if (this.minecraft != null) {
         this.minecraft.setScreen(this.parent);
      }
   }

   public boolean isPauseScreen() {
      return false;
   }
}
