package org.pots.potsmod.features;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterInit;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterRender;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents.AllowKeyPress;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.AllowMouseClick;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.util.CalcParser;

public class InventoryCalculatorFeature extends Feature {
   private static final int BOX_HEIGHT = 20;

   @Override
   public void init() {
      ScreenEvents.AFTER_INIT.register((AfterInit)(client, screen, scaledWidth, scaledHeight) -> {
         if (PotsmodConfig.getData().isInventoryCalculatorEnabled()) {
            if (screen instanceof AbstractContainerScreen<?> containerScreen) {
               int boxWidth = Math.max(1, Math.min(PotsmodConfig.getData().getCalculatorWidth(), scaledWidth - 8));
               int boxX = Math.max(0, (scaledWidth - boxWidth) / 2);
               int boxY = Math.max(0, Math.min(scaledHeight - 20, scaledHeight - PotsmodConfig.getData().getCalculatorBottomGap()));
               EditBox calcBox = new EditBox(client.font, boxX, boxY, boxWidth, 20, Component.literal("Calculator"));
               calcBox.setHint(Component.literal("Calculator: 2*3+1"));
               calcBox.setMaxLength(256);
               calcBox.setFocused(false);
               calcBox.setResponder(val -> {
               });
               ScreenKeyboardEvents.allowKeyPress(containerScreen).register((AllowKeyPress)(scr, event) -> {
                  if (!calcBox.isFocused()) {
                     return true;
                  } else {
                     int key = event.key();
                     if (key == 256) {
                        calcBox.setFocused(false);
                        containerScreen.setFocused(null);
                        return false;
                     } else if (key != 257 && key != 335) {
                        calcBox.keyPressed(event);
                        return false;
                     } else {
                        Double result = CalcParser.parse(calcBox.getValue());
                        if (result != null && PotsmodConfig.getData().isCalculatorCopyOnEnter()) {
                           Minecraft.getInstance().keyboardHandler.setClipboard(CalcParser.formatRaw(result));
                        }

                        return false;
                     }
                  }
               });
               ScreenMouseEvents.allowMouseClick(containerScreen).register((AllowMouseClick)(scr, event) -> {
                  double mx = event.x();
                  double my = event.y();
                  if (mx >= (double)boxX && mx < (double)(boxX + boxWidth) && my >= (double)boxY && my < (double)(boxY + 20)) {
                     calcBox.setFocused(true);
                     containerScreen.setFocused(calcBox);
                     calcBox.mouseClicked(event, false);
                     return false;
                  } else {
                     if (calcBox.isFocused()) {
                        calcBox.setFocused(false);
                        if (containerScreen.getFocused() == calcBox) {
                           containerScreen.setFocused(null);
                        }
                     }

                     return true;
                  }
               });
               ScreenEvents.afterRender(containerScreen).register((AfterRender)(scr, guiGraphics, mouseX, mouseY, tickDelta) -> {
                  if (PotsmodConfig.getData().isInventoryCalculatorEnabled()) {
                     calcBox.render(guiGraphics, mouseX, mouseY, tickDelta);
                     if (PotsmodConfig.getData().isCalculatorShowResult()) {
                        this.drawResult(guiGraphics, calcBox, boxX, boxY, scaledWidth);
                     }
                  }
               });
            }
         }
      });
   }

   private void drawResult(GuiGraphics guiGraphics, EditBox calcBox, int boxX, int boxY, int screenW) {
      String expr = calcBox.getValue();
      Minecraft mc = Minecraft.getInstance();
      String resultText;
      int color;
      if (expr != null && !expr.isBlank()) {
         try {
            Double result = CalcParser.preview(expr);
            if (result == null) {
               resultText = "= ?";
               color = 0xFF000000 | PotsmodConfig.getData().getCalculatorErrorColor();
            } else {
               resultText = "= " + CalcParser.format(result);
               color = 0xFF000000 | PotsmodConfig.getData().getCalculatorResultColor();
            }
         } catch (Exception var14) {
            resultText = "= ?";
            color = 0xFF000000 | PotsmodConfig.getData().getCalculatorErrorColor();
         }
      } else {
         resultText = "= ?";
         color = 0xFF000000 | PotsmodConfig.getData().getCalculatorErrorColor();
      }

      int textWidth = mc.font.width(resultText);
      int textY = boxY + (20 - 9) / 2;
      int outsideX = boxX + calcBox.getWidth() + 4;
      if (outsideX + textWidth <= screenW - 4) {
         guiGraphics.drawString(mc.font, resultText, outsideX, textY, color, true);
      } else {
         int textX = boxX + calcBox.getWidth() - textWidth - 4;
         guiGraphics.drawString(mc.font, resultText, textX, textY, color, true);
      }
   }
}
