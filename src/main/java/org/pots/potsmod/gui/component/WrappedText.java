package org.pots.potsmod.gui.component;

import java.util.List;
import lombok.Generated;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FormattedCharSequence;
import org.pots.potsmod.gui.GuiStyle;

public final class WrappedText {
   public static final int LINE_GAP = 2;
   public static final int VERTICAL_PADDING = 4;

   public static List<FormattedCharSequence> lines(Font font, String text, int maxWidth) {
      return text != null && !text.isBlank() ? font.split(GuiStyle.styled(text), Math.max(1, maxWidth)) : List.of();
   }

   public static int height(Font font, List<FormattedCharSequence> lines) {
      return lines.isEmpty() ? 0 : lines.size() * 9 + (lines.size() - 1) * 2;
   }

   public static int rowHeight(Font font, List<FormattedCharSequence> lines, int minimumHeight) {
      int textHeight = height(font, lines);
      return textHeight == 0 ? minimumHeight : Math.max(minimumHeight, textHeight + 8);
   }

   public static int centeredY(int y, int rowHeight, int textHeight) {
      return y + Math.max(0, (rowHeight - textHeight) / 2);
   }

   public static void draw(GuiGraphics g, Font font, List<FormattedCharSequence> lines, int x, int y, int color) {
      int lineY = y;

      for (FormattedCharSequence line : lines) {
         g.drawString(font, line, x, lineY, color, false);
         lineY += 9 + 2;
      }
   }

   @Generated
   private WrappedText() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
