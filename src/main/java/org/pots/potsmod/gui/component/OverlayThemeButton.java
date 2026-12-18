package org.pots.potsmod.gui.component;

import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.pots.potsmod.gui.GuiStyle;
import org.pots.potsmod.gui.theme.GuiTheme;
import org.pots.potsmod.render.Render2D;

public class OverlayThemeButton extends AbstractButton {
   private final Consumer<InputWithModifiers> action;

   public OverlayThemeButton(int x, int y, int width, int height, Component message, Consumer<InputWithModifiers> action) {
      super(x, y, width, height, message);
      this.action = action;
   }

   public void onPress(@NotNull InputWithModifiers input) {
      this.action.accept(input);
   }

   public void renderContents(@NotNull GuiGraphics context, int mouseX, int mouseY, float partialTick) {
      GuiTheme theme = GuiStyle.configuredTheme();
      boolean hovered = this.isHoveredOrFocused();
      int fill = hovered ? Render2D.withAlpha(theme.secondary(), 242) : Render2D.withAlpha(theme.secondary(), 224);
      int border = hovered ? Render2D.withAlpha(16777215, 56) : Render2D.withAlpha(16777215, 26);
      Render2D.shaderRoundedSurface(context, this.getX(), this.getY(), this.getWidth(), this.getHeight(), 7, fill, border);
      Font font = Minecraft.getInstance().font;
      int textColor = hovered ? theme.accentColor() : theme.textColor();
      Component styledMessage = GuiStyle.styled(this.getMessage().getString());
      int textWidth = font.width(styledMessage);
      int textX = this.getX() + (this.getWidth() - textWidth) / 2;
      int textY = this.getY() + (this.getHeight() - 9) / 2;
      context.drawString(font, styledMessage, textX, textY, textColor, false);
   }

   public void updateWidgetNarration(@NotNull NarrationElementOutput narrationElementOutput) {
      this.defaultButtonNarrationText(narrationElementOutput);
   }
}
