package org.pots.potsmod.chat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class InlineChatImages {
    static final int ROW_BASE = 63488; // \uF800
    static final int ROWS = 8;
    static final int ROW_WIDTH = 72;
    private static final FontDescription FONT = new FontDescription.Resource(Identifier.fromNamespaceAndPath("potsmod", "chat_images"));
    private static final Pattern URL_PATTERN = Pattern.compile("https?://\\S+");

    private InlineChatImages() {}

    public static String extractFirstImageUrl(String text) {
        if (text == null || text.isEmpty()) return null;
        Matcher m = URL_PATTERN.matcher(text);
        while (m.find()) {
            String candidate = m.group().replaceAll("[),.;!?]+$", "");
            if (ImagePreviewManager.isPreviewable(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    public static List<Component> rowsForUrl(String url) {
        if (url == null || url.isEmpty()) return List.of();
        try {
            List<Component> rows = new ArrayList<>(ROWS);
            Style baseStyle = Style.EMPTY
                    .withShadowColor(0)
                    .withFont(FONT)
                    .withClickEvent(new ClickEvent.OpenUrl(URI.create(url)))
                    .withHoverEvent(new HoverEvent.ShowText(Component.literal(ImagePreviewManager.HOVER_MARKER + ":" + url)));
            for (int row = 0; row < ROWS; row++) {
                rows.add(Component.literal(Character.toString(ROW_BASE + row)).setStyle(baseStyle));
            }
            return rows;
        } catch (Exception e) {
            return List.of();
        }
    }

    public static void renderRow(GuiGraphics graphics, int textY, float opacity, FormattedCharSequence line) {
        int[] row = new int[]{-1};
        String[] url = new String[]{null};
        line.accept((index, style, codepoint) -> {
            if (codepoint >= ROW_BASE && codepoint < ROW_BASE + ROWS
                    && FONT.equals(style.getFont())
                    && style.getClickEvent() instanceof ClickEvent.OpenUrl open) {
                row[0] = codepoint - ROW_BASE;
                url[0] = open.uri().toString();
                return false;
            }
            return true;
        });

        if (url[0] != null) {
            Minecraft mc = Minecraft.getInstance();
            double spacing = mc.options.chatLineSpacing().get();
            int lineHeight = (int) (9.0 * (spacing + 1.0));
            int top = textY + (int) Math.round(8.0 * (spacing + 1.0) - 4.0 * spacing) - lineHeight;
            int x = Math.max(0, mc.font.width(line) - ROW_WIDTH);
            int chatWidth = (int) (mc.options.chatWidth().get() * 280.0 + 40.0);
            ImagePreviewManager.renderSlice(graphics, url[0], row[0], ROWS, x, top, lineHeight, Math.max(40, chatWidth - x), opacity);
        }
    }
}
