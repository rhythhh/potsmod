package org.pots.potsmod.gui;

import lombok.Generated;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.FontDescription.Resource;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.config.PotsmodConfigData;
import org.pots.potsmod.gui.theme.FontOption;
import org.pots.potsmod.gui.theme.GuiTheme;
import org.pots.potsmod.gui.theme.ThemeOption;
import org.pots.potsmod.mixin.EditBoxAccessor;

public final class GuiStyle {
   public static Component styled(String text) {
      return Component.literal(text).withStyle(currentFontStyle());
   }

   public static int styledWidth(Font font, String text) {
      return font.width(styled(text));
   }

   public static void applyFont(EditBox editBox, String hintText) {
      editBox.addFormatter((text, cursor) -> styled(text).getVisualOrderText());
      if (hintText != null) {
         editBox.setHint(styled(hintText));
      }
   }

   public static void layoutBorderlessEditBox(EditBox editBox, Font font, int x, int y, int width, int height) {
      editBox.setX(x);
      editBox.setY(y);
      editBox.setWidth(width);
      editBox.setHeight(height);
      if (editBox instanceof EditBoxAccessor accessor) {
         accessor.rmod$setTextY(y + Math.max(0, (height - 9) / 2));
      }
   }

   public static GuiTheme configuredTheme() {
      return configuredTheme(1.0);
   }

   public static GuiTheme configuredTheme(double opacityMultiplier) {
      GuiTheme base = baseTheme();
      if (opacityMultiplier >= 1.0) {
         return base;
      } else {
         int bg = base.background();
         int alpha = (int)((double)(bg >> 24 & 0xFF) * opacityMultiplier);
         return GuiTheme.builder()
            .background(alpha << 24 | bg & 16777215)
            .secondary(base.secondary())
            .textColor(base.textColor())
            .secondaryText(base.secondaryText())
            .trinaryText(base.trinaryText())
            .overlay(base.overlay())
            .accentColor(base.accentColor())
            .shadowColor(base.shadowColor())
            .sliderTrack(base.sliderTrack())
            .scrollbarColor(base.scrollbarColor())
            .build();
      }
   }

   private static GuiTheme baseTheme() {
      try {
         ThemeOption opt = PotsmodConfig.getClickGuiThemeOption();
         if (opt == ThemeOption.CUSTOM) {
            PotsmodConfigData data = PotsmodConfig.getData();
            int bg = 0xFF000000 | data.getCustomGuiBackground() & 16777215;
            int sec = 0xFF000000 | data.getCustomGuiSecondary() & 16777215;
            int acc = 0xFF000000 | data.getCustomGuiAccent() & 16777215;
            return GuiTheme.builder()
               .background(bg)
               .secondary(sec)
               .textColor(-1)
               .secondaryText(-7035976)
               .trinaryText(-10193781)
               .overlay(-1879048192)
               .accentColor(acc)
               .shadowColor(1879048192)
               .sliderTrack(-14473676)
               .scrollbarColor(acc)
               .build();
         }

         if (opt != null && opt.getTheme() != null) {
            return opt.getTheme();
         }
      } catch (Exception var5) {
      }

      return GuiTheme.defaultTheme();
   }

   private static Style currentFontStyle() {
      try {
         FontOption option = PotsmodConfig.getClickGuiFontOption();
         return Style.EMPTY.withFont(new Resource(option.fontDescriptionId()));
      } catch (Exception var1) {
         return Style.EMPTY;
      }
   }

   @Generated
   private GuiStyle() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
