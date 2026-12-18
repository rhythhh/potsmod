package org.pots.potsmod.chat;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.HoverEvent.ShowText;

public final class ChatText {
   public static final Pattern IGN = Pattern.compile("[a-zA-Z0-9_]{3,16}");
   private static final String WYNN_SOFT_WRAP = "\udaff\udffc\ue001\udb00\udc06";
   private static final Pattern URL_PREFIX = Pattern.compile("https?://[^\\s]*", 2);
   private static final Pattern HOVER_REAL_NAME = Pattern.compile("(?:'(?:s)? real (?:user)?name is\\s+|Real Username:\\s*)([a-zA-Z0-9_]{3,16})", 2);
   private static final Pattern NICK_HOVER = Pattern.compile("([a-zA-Z0-9_]{3,16})'s nickname is", 2);
   private static final Pattern NICK_PAREN = Pattern.compile("^([a-zA-Z0-9_]{3,16})\\s*\\(.+\\)$");

   private ChatText() {
   }

   public static String resolveRealName(Component message, String displayed) {
      if (displayed == null) {
         return null;
      } else {
         String stripped = stripNickDecoration(displayed);
         if (message == null) {
            return IGN.matcher(stripped).matches() ? stripped : null;
         } else {
            String resolved = resolveRealNameAnywhere(message, stripped);
            return resolved != null ? resolved : stripped;
         }
      }
   }

   public static String resolveRealNameAnywhere(Component message, String displayed) {
      if (message == null) {
         return null;
      } else {
         LinkedHashSet<String> candidates = new LinkedHashSet<>();
         message.visit((style, fragment) -> {
            String hover = hoverRealName(style);
            if (hover != null) {
               candidates.add(hover);
            }

            String insertion = style.getInsertion();
            if (insertion != null && IGN.matcher(insertion).matches()) {
               candidates.add(insertion);
            }

            return Optional.empty();
         }, Style.EMPTY);
         if (candidates.isEmpty()) {
            return null;
         } else {
            String nick = displayed == null ? "" : displayed.trim();
            if (nick.isEmpty()) {
               return candidates.iterator().next();
            } else {
               String nickLower = nick.toLowerCase(Locale.ROOT);
               String bestPrefix = null;

               for (String candidate : candidates) {
                  String lower = candidate.toLowerCase(Locale.ROOT);
                  if (!lower.equals(nickLower) && lower.startsWith(nickLower) && (bestPrefix == null || candidate.length() > bestPrefix.length())) {
                     bestPrefix = candidate;
                  }
               }

               if (bestPrefix != null) {
                  return bestPrefix;
               } else {
                  for (String candidatex : candidates) {
                     if (!candidatex.equalsIgnoreCase(nick)) {
                        return candidatex;
                     }
                  }

                  return candidates.iterator().next();
               }
            }
         }
      }
   }

   private static List<ChatText.MetaChar> flatten(Component message) {
      if (message == null) {
         return List.of();
      } else {
         ArrayList<ChatText.MetaChar> out = new ArrayList<>();
         message.visit((style, fragment) -> {
            String hover = hoverRealName(style);
            String insertion = style.getInsertion();
            boolean previousWasSpace = !out.isEmpty() && out.get(out.size() - 1).value() == ' ';
            int index = 0;

            while (index < fragment.length()) {
               int codePoint = fragment.codePointAt(index);
               index += Character.charCount(codePoint);
               if (!Character.isWhitespace(codePoint) && !isIgnorable(codePoint)) {
                  for (char ch : Character.toChars(codePoint)) {
                     out.add(new ChatText.MetaChar(ch, hover, insertion));
                  }

                  previousWasSpace = false;
               } else if (!previousWasSpace) {
                  out.add(new ChatText.MetaChar(' ', hover, insertion));
                  previousWasSpace = true;
               }
            }

            return Optional.empty();
         }, Style.EMPTY);
         return out;
      }
   }

   private static String text(List<ChatText.MetaChar> chars) {
      StringBuilder builder = new StringBuilder(chars.size());

      for (ChatText.MetaChar mc : chars) {
         builder.append(mc.value());
      }

      return builder.toString();
   }

   public static String hoverRealName(Style style) {
      if (style == null) {
         return null;
      } else {
         if (style.getHoverEvent() instanceof ShowText showText) {
            String text = showText.value().getString().replace('’', '\'').replace('‘', '\'');
            Matcher matcher = HOVER_REAL_NAME.matcher(text);
            if (matcher.find()) {
               return matcher.group(1);
            }

            Matcher nick = NICK_HOVER.matcher(text);
            if (nick.find()) {
               return nick.group(1);
            }
         }

         return null;
      }
   }

   public static String resolveClickTargetName(Component message, String displayed) {
      String base = stripNickDecoration(displayed);
      String resolved = resolveRealNameAnywhere(message, base);
      return resolved != null ? resolved : base;
   }

   private static String stripNickDecoration(String displayed) {
      String name = displayed == null ? "" : displayed.trim();
      int slash = name.indexOf(47);
      if (slash > 0) {
         return name.substring(0, slash).trim();
      } else {
         Matcher paren = NICK_PAREN.matcher(name);
         return paren.matches() ? paren.group(1).trim() : name;
      }
   }

   public static String normalize(String raw) {
      return normalizeWhitespace(raw).replaceAll("\\s+([,.:;!?])", "$1");
   }

   public static String unwrapWynncraftSoftWraps(String raw) {
      if (raw != null && raw.indexOf("\udaff\udffc\ue001\udb00\udc06") >= 0) {
         StringBuilder out = new StringBuilder(raw.length());
         int cursor = 0;

         while (true) {
            int marker = raw.indexOf("\udaff\udffc\ue001\udb00\udc06", cursor);
            if (marker < 0) {
               out.append(raw, cursor, raw.length());
               return out.toString();
            }

            int before = marker;
            if (marker > cursor && raw.charAt(marker - 1) == '\n') {
               before = marker - 1;
            }

            out.append(raw, cursor, before);
            int continuation = marker + "\udaff\udffc\ue001\udb00\udc06".length();
            if (continuation < raw.length() && raw.charAt(continuation) == ' ') {
               continuation++;
            }

            if (!continuesUrl(out, raw, continuation)) {
               out.append(' ');
            }

            cursor = continuation;
         }
      } else {
         return raw;
      }
   }

   public static String normalizeWhitespace(String raw) {
      if (raw != null && !raw.isBlank()) {
         StringBuilder out = new StringBuilder(raw.length());
         boolean previousWasSpace = false;
         int index = 0;

         while (index < raw.length()) {
            int codePoint = raw.codePointAt(index);
            index += Character.charCount(codePoint);
            if (!Character.isWhitespace(codePoint) && !isIgnorable(codePoint)) {
               out.appendCodePoint(codePoint);
               previousWasSpace = false;
            } else if (!previousWasSpace) {
               out.append(' ');
               previousWasSpace = true;
            }
         }

         return out.toString().trim();
      } else {
         return "";
      }
   }

   private static boolean continuesUrl(StringBuilder prefix, String raw, int continuation) {
      int tokenStart = prefix.length();

      while (tokenStart > 0 && !Character.isWhitespace(prefix.charAt(tokenStart - 1))) {
         tokenStart--;
      }

      if (URL_PREFIX.matcher(prefix.substring(tokenStart)).matches() && continuation < raw.length()) {
         char first = raw.charAt(continuation);
         return !Character.isWhitespace(first) && first != '<' && first != '>';
      } else {
         return false;
      }
   }

   public static boolean isIgnorable(int codePoint) {
      return switch (Character.getType(codePoint)) {
         case 0, 15, 16, 18, 19 -> true;
         default -> false;
      };
   }

   private static record MetaChar(char value, String hover, String insertion) {
   }
}
