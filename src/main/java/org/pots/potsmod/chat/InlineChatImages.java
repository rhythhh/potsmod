package org.pots.potsmod.chat;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.ClickEvent.OpenUrl;
import net.minecraft.network.chat.FontDescription.Resource;
import net.minecraft.network.chat.HoverEvent.ShowText;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import org.pots.potsmod.config.PotsmodConfig;

public final class InlineChatImages {
   static final int ROW_BASE = 63488;
   static final int ROWS = 8;
   static final int ROW_WIDTH = 72;
   private static final FontDescription FONT = new Resource(Identifier.fromNamespaceAndPath("potsmod", "chat_images"));
   private static final Pattern URL_PATTERN = Pattern.compile("https?://\\S+");

   private InlineChatImages() {
   }

   public static String extractFirstImageUrl(String text) {
      if (PotsmodConfig.getData().isInlineImagePreviews() && text != null && !text.isEmpty()) {
         Matcher m = URL_PATTERN.matcher(text);

         while (m.find()) {
            String candidate = m.group().replaceAll("[),.;!?]+$", "");
            if (ImagePreviewManager.isPreviewable(candidate)) {
               return candidate;
            }
         }

         return null;
      } else {
         return null;
      }
   }

   public static List<Component> rowsForUrl(String url) {
      if (PotsmodConfig.getData().isInlineImagePreviews() && url != null && !url.isEmpty()) {
         try {
            List<Component> rows = new ArrayList<>(8);
            Style baseStyle = Style.EMPTY
               .withShadowColor(0)
               .withFont(FONT)
               .withClickEvent(new OpenUrl(URI.create(url)))
               .withHoverEvent(new ShowText(Component.literal("[POTS_IMG]:" + url)));

            for (int row = 0; row < 8; row++) {
               rows.add(Component.literal(Character.toString(63488 + row)).setStyle(baseStyle));
            }

            return rows;
         } catch (Exception var4) {
            return List.of();
         }
      } else {
         return List.of();
      }
   }

   public static void renderRow(GuiGraphics graphics, int textY, float opacity, FormattedCharSequence line) {
      if (PotsmodConfig.getData().isInlineImagePreviews()) {
         int[] row = new int[]{-1};
         String[] url = new String[]{null};
         line.accept((index, style, codepoint) -> {
            if (codepoint >= 63488 && codepoint < 63496 && FONT.equals(style.getFont()) && style.getClickEvent() instanceof OpenUrl open) {
               row[0] = codepoint - 63488;
               url[0] = open.uri().toString();
               return false;
            } else {
               return true;
            }
         });
         if (url[0] != null) {
            Minecraft mc = Minecraft.getInstance();
            double spacing = (Double)mc.options.chatLineSpacing().get();
            int lineHeight = (int)(9.0 * (spacing + 1.0));
            int top = textY + (int)Math.round(8.0 * (spacing + 1.0) - 4.0 * spacing) - lineHeight;
            int x = Math.max(0, mc.font.width(line) - 72);
            int chatWidth = (int)((Double)mc.options.chatWidth().get() * 280.0 + 40.0);
            ImagePreviewManager.renderSlice(graphics, url[0], row[0], 8, x, top, lineHeight, Math.max(40, chatWidth - x), opacity);
         }
      }
   }
}
