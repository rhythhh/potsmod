package org.pots.potsmod.gui.component;

import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import org.pots.potsmod.gui.theme.GuiTheme;

public interface ConfigComponent {
   default List<EditBox> createEditBoxes(Font font, GuiTheme theme) {
      return List.of();
   }

   void setPosition(int var1, int var2, int var3);

   void updateLabelLayout(Font var1, int var2);

   int getHeight();

   void render(GuiGraphics var1, Font var2, int var3, int var4, GuiTheme var5, int var6);

   default void updateClipVisibility(int clipTop, int clipBottom) {
   }

   default void hide() {
   }

   default boolean mouseClicked(double mouseX, double mouseY, int button) {
      return false;
   }

   default boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
      return false;
   }

   default boolean mouseReleased(double mouseX, double mouseY, int button) {
      return false;
   }

   default boolean keyPressed(KeyEvent event) {
      return false;
   }
}
