package org.pots.potsmod.util;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.imageio.ImageIO;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.HoverEvent.ShowText;

public final class ItemTooltipRenderer {
   private ItemTooltipRenderer() {
   }

   public static Component extractItemHover(Component message) {
      if (message == null) {
         return null;
      } else {
         boolean[] afterColon = new boolean[]{false};
         Component[] found = new Component[]{null};
         message.visit((style, text) -> {
            if (found[0] != null) {
               return Optional.of(true);
            } else if (!afterColon[0]) {
               if (text != null && text.contains(":")) {
                  afterColon[0] = true;
               }

               return Optional.empty();
            } else if (style.getHoverEvent() instanceof ShowText showText) {
               found[0] = showText.value();
               return Optional.of(true);
            } else {
               return Optional.empty();
            }
         }, Style.EMPTY);
         return found[0];
      }
   }

   public static byte[] renderTooltipPng(Component tooltip) {
      if (tooltip == null) {
         return null;
      } else {
         List<List<ItemTooltipRenderer.Segment>> lines = new ArrayList<>();
         lines.add(new ArrayList<>());
         tooltip.visit((style, text) -> {
            if (text != null && !text.isEmpty()) {
               TextColor tc = style.getColor();
               int rgb = tc != null ? tc.getValue() : 11184810;
               String[] parts = text.split("\n", -1);

               for (int i = 0; i < parts.length; i++) {
                  if (!parts[i].isEmpty()) {
                     lines.get(lines.size() - 1).add(new ItemTooltipRenderer.Segment(parts[i], rgb, style.isBold()));
                  }

                  if (i < parts.length - 1) {
                     lines.add(new ArrayList<>());
                  }
               }

               return Optional.empty();
            } else {
               return Optional.empty();
            }
         }, Style.EMPTY);

         while (!lines.isEmpty() && lines.get(lines.size() - 1).isEmpty()) {
            lines.remove(lines.size() - 1);
         }

         if (lines.isEmpty()) {
            return null;
         } else {
            Font baseFont = new Font("Monospaced", 0, 16);
            Font boldFont = new Font("Monospaced", 1, 16);
            BufferedImage dummy = new BufferedImage(1, 1, 2);
            Graphics2D dg = dummy.createGraphics();
            FontMetrics fm = dg.getFontMetrics(baseFont);
            int lineHeight = fm.getHeight() + 2;
            int maxWidth = 0;

            for (List<ItemTooltipRenderer.Segment> line : lines) {
               int w = 0;

               for (ItemTooltipRenderer.Segment seg : line) {
                  dg.setFont(seg.bold() ? boldFont : baseFont);
                  w += dg.getFontMetrics().stringWidth(seg.text());
               }

               if (w > maxWidth) {
                  maxWidth = w;
               }
            }

            dg.dispose();
            int padX = 12;
            int padY = 10;
            int width = Math.max(40, maxWidth + padX * 2);
            int height = Math.max(24, lines.size() * lineHeight + padY * 2);
            BufferedImage img = new BufferedImage(width, height, 2);
            Graphics2D g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(new Color(16, 0, 16, 240));
            g.fillRect(0, 0, width, height);
            g.setColor(new Color(80, 0, 255, 160));
            g.drawRect(1, 1, width - 3, height - 3);
            int y = padY + fm.getAscent();

            for (List<ItemTooltipRenderer.Segment> line : lines) {
               int x = padX;

               for (ItemTooltipRenderer.Segment seg : line) {
                  g.setFont(seg.bold() ? boldFont : baseFont);
                  g.setColor(new Color(seg.rgb() >> 16 & 0xFF, seg.rgb() >> 8 & 0xFF, seg.rgb() & 0xFF));
                  g.drawString(seg.text(), x, y);
                  x += g.getFontMetrics().stringWidth(seg.text());
               }

               y += lineHeight;
            }

            g.dispose();

            try {
               byte[] var30;
               try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
                  ImageIO.write(img, "png", baos);
                  var30 = baos.toByteArray();
               }

               return var30;
            } catch (Exception var23) {
               return null;
            }
         }
      }
   }

   private static record Segment(String text, int rgb, boolean bold) {
   }
}
