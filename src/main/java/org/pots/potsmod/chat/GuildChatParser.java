package org.pots.potsmod.chat;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.HoverEvent.ShowText;
import org.pots.potsmod.features.GuildWebhookFeature;
import org.pots.potsmod.utils.PlayerResolver;

public final class GuildChatParser {
   public static final int GUILD_CHAT_COLOR = 5636095;
   public static final int GUILD_CHAT_COLOR_DARK = 43690;
   private static final String GUILD_BADGE_1 = "\udaff\udffc\ue006\udaff\udfff\ue002\udaff\udffe";
   private static final String GUILD_BADGE_2 = "\udaff\udffc\ue001\udb00\udc06";
   private static final Pattern CHAT_PATTERN = Pattern.compile(
      "^(?:<\\d+>\\s*)?([a-zA-Z0-9_]{3,16}(?:/[a-zA-Z0-9_ ]{1,32})?|[a-zA-Z0-9_][a-zA-Z0-9_ ]*[a-zA-Z0-9_]|[a-zA-Z0-9_]{1,16})\\s*:\\s*(.*)$", 32
   );
   private static final Pattern HOVER_NICK_PATTERN = Pattern.compile("([a-zA-Z0-9_]{3,16})'s nickname is", 2);
   private static final Pattern HOVER_REAL_NAME_PATTERN = Pattern.compile("(?:'(?:s)? real (?:user)?name is\\s+|Real Username:\\s*)([a-zA-Z0-9_]{3,16})", 2);
   private static final Pattern IGN = Pattern.compile("[a-zA-Z0-9_]{3,16}");

   private GuildChatParser() {
   }

   public static boolean looksLikeGuildChat(Component message) {
      if (!hasLeadingGuildChatColor(message)) {
         return false;
      } else {
         String raw = message.getString();
         return raw.contains("\udaff\udffc\ue006\udaff\udfff\ue002\udaff\udffe") || raw.contains("\udaff\udffc\ue001\udb00\udc06");
      }
   }

   public static Optional<Component> extractMessageBody(Component message) {
      if (message == null) {
         return Optional.empty();
      } else {
         MutableComponent body = Component.empty();
         boolean[] foundColon = new boolean[]{false};
         message.visit((style, text) -> {
            if (text != null && !text.isEmpty()) {
               if (!foundColon[0]) {
                  int idx = text.indexOf(58);
                  if (idx >= 0) {
                     foundColon[0] = true;
                     String rest = text.substring(idx);
                     if (!rest.isEmpty()) {
                        body.append(Component.literal(rest).setStyle(style));
                     }
                  }
               } else {
                  body.append(Component.literal(text).setStyle(style));
               }

               return Optional.empty();
            } else {
               return Optional.empty();
            }
         }, Style.EMPTY);
         return foundColon[0] ? Optional.of(body) : Optional.empty();
      }
   }

   public static Optional<CapturedMessage> parse(Component message) {
      Optional<CapturedMessage> captured = parseSender(message);
      return captured.filter(line -> !line.message().isEmpty());
   }

   public static Optional<CapturedMessage> parseSender(Component message) {
      if (!hasLeadingGuildChatColor(message)) {
         return Optional.empty();
      } else {
         List<GuildChatParser.Segment> segments = collect(message);
         String cleaned = ChatText.normalizeWhitespace(concat(segments));
         String normalized = GuildWebhookFeature.normalize(cleaned);
         String target = (normalized.isEmpty() ? cleaned : normalized)
            .replaceFirst("^[^a-zA-Z0-9_<]*(?:(?:OWNER|CHIEF|STRATEGIST|CAPTAIN|RECRUITER|RECRUIT)\\s+)?", "");
         Matcher matcher = CHAT_PATTERN.matcher(target);
         if (!matcher.find()) {
            return Optional.empty();
         } else {
            String displayed = matcher.group(1).trim();
            String content = matcher.group(2).trim();
            if (displayed.contains("/")) {
               String[] parts = displayed.split("/", 2);
               if (parts.length == 2 && IGN.matcher(parts[0].trim()).matches()) {
                  String realIgn = parts[0].trim();
                  String nick = parts[1].trim();
                  PlayerResolver.learnFromComponent(message);
                  return Optional.of(new CapturedMessage(realIgn, nick, content));
               }
            }

            String real = findRealUsername(segments, displayed);
            if (real == null) {
               real = PlayerResolver.resolveRealName(message, displayed);
            }

            String username = resolveAvatarUsername(displayed, real);
            if (username == null || username.isBlank()) {
               username = displayed;
            }

            String nickname = username.equalsIgnoreCase(displayed) ? username : displayed;
            return Optional.of(new CapturedMessage(username, nickname, content));
         }
      }
   }

   private static String findRealUsername(List<GuildChatParser.Segment> segments, String displayed) {
      LinkedHashSet<String> candidates = new LinkedHashSet<>();

      for (GuildChatParser.Segment seg : segments) {
         String fromHover = hoverUsername(seg.hover());
         if (fromHover != null) {
            candidates.add(fromHover);
         }
      }

      for (GuildChatParser.Segment segx : segments) {
         String insertion = segx.style().getInsertion();
         if (insertion != null && IGN.matcher(insertion).matches()) {
            candidates.add(insertion);
         }
      }

      if (candidates.isEmpty()) {
         return null;
      } else if (displayed != null && !displayed.isBlank()) {
         String displayedLower = displayed.trim().toLowerCase(Locale.ROOT);
         String bestPrefix = null;

         for (String candidate : candidates) {
            String lower = candidate.toLowerCase(Locale.ROOT);
            if (!lower.equals(displayedLower)
               && lower.startsWith(displayedLower)
               && candidate.length() > displayed.trim().length()
               && (bestPrefix == null || candidate.length() > bestPrefix.length())) {
               bestPrefix = candidate;
            }
         }

         if (bestPrefix != null) {
            return bestPrefix;
         } else {
            for (String candidatex : candidates) {
               if (!candidatex.equalsIgnoreCase(displayed.trim())) {
                  return candidatex;
               }
            }

            return candidates.iterator().next();
         }
      } else {
         return candidates.iterator().next();
      }
   }

   private static String hoverUsername(String hover) {
      if (hover != null && !hover.isBlank()) {
         String text = hover.replace('’', '\'').replace('‘', '\'');
         Matcher nickMatcher = HOVER_NICK_PATTERN.matcher(text);
         if (nickMatcher.find()) {
            return nickMatcher.group(1);
         } else {
            Matcher matcher = HOVER_REAL_NAME_PATTERN.matcher(text);
            return matcher.find() ? matcher.group(1) : null;
         }
      } else {
         return null;
      }
   }

   private static String resolveAvatarUsername(String displayed, String real) {
      if (real != null && IGN.matcher(real).matches()) {
         return real;
      } else if (displayed != null && IGN.matcher(displayed).matches()) {
         return displayed;
      } else {
         String normalized = displayed == null ? "" : displayed.replaceAll("[^a-zA-Z0-9_]", "");
         return IGN.matcher(normalized).matches() ? normalized : displayed;
      }
   }

   private static List<GuildChatParser.Segment> collect(Component message) {
      ArrayList<GuildChatParser.Segment> segments = new ArrayList<>();
      message.visit((style, text) -> {
         if (!text.isEmpty()) {
            segments.add(new GuildChatParser.Segment(text, style, hoverText(style)));
         }

         return Optional.empty();
      }, Style.EMPTY);
      return segments;
   }

   private static String hoverText(Style style) {
      if (style == null) {
         return null;
      } else {
         return style.getHoverEvent() instanceof ShowText showText ? showText.value().getString() : null;
      }
   }

   public static boolean isGuildChatColor(int color) {
      return color == 5636095 || color == 43690;
   }

   public static boolean hasLeadingGuildChatColor(Component message) {
      if (message == null) {
         return false;
      } else {
         TextColor rootColor = message.getStyle().getColor();
         if (rootColor != null && isGuildChatColor(rootColor.getValue())) {
            return true;
         } else {
            boolean[] hasAqua = new boolean[]{false};
            message.visit((style, text) -> {
               if (text != null && !text.isBlank()) {
                  TextColor color = style.getColor();
                  if (color != null && isGuildChatColor(color.getValue())) {
                     hasAqua[0] = true;
                     return Optional.of(true);
                  }
               }

               return Optional.empty();
            }, Style.EMPTY);
            return hasAqua[0];
         }
      }
   }

   private static String concat(List<GuildChatParser.Segment> segments) {
      StringBuilder builder = new StringBuilder();

      for (GuildChatParser.Segment segment : segments) {
         builder.append(segment.text());
      }

      return ChatText.unwrapWynncraftSoftWraps(builder.toString());
   }

   private static record Segment(String text, Style style, String hover) {
   }
}
