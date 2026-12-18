package org.pots.potsmod.chat;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

public final class GuildRelayParser {
   private static final String SHIELD = "\udaff\udffc\ue006\udaff\udfff\ue002\udaff\udffe";
   private static final Pattern LEADING_SHIELD = Pattern.compile(
      "^[\\h\\u200B\\u200C\\uFEFF]*(" + Pattern.quote("\udaff\udffc\ue006\udaff\udfff\ue002\udaff\udffe") + ")[\\h\\u200B\\u200C]*"
   );
   private static final String RANK_PILL = "\\uE060(?:\\x{CFFFF}[\\uE030-\\uE049]){1,16}\\x{CFFFF}\\uE062(?:[\\x{CFF80}-\\x{CFFFF}][\\uE000-\\uE019]{1,16}\\x{D0002})?";
   private static final Pattern SENDER = Pattern.compile(
      "(?:(?:OWNER|CHIEF|STRATEGIST|CAPTAIN|RECRUITER|RECRUIT)\\h+|★{1,5}\\h*|\\uE060(?:\\x{CFFFF}[\\uE030-\\uE049]){1,16}\\x{CFFFF}\\uE062(?:[\\x{CFF80}-\\x{CFFFF}][\\uE000-\\uE019]{1,16}\\x{D0002})?\\h+)?(?:<\\d{1,4}>\\h*)?(?:([a-zA-Z0-9_]{3,16})/)?([a-zA-Z0-9_][a-zA-Z0-9_ ]{0,31})\\h*"
   );
   private static final int MAX_HEADER = 128;

   private GuildRelayParser() {
   }

   public static Optional<CapturedMessage> parse(Component message) {
      if (message == null) {
         return Optional.empty();
      } else {
         String raw = message.getString();
         int colon = raw.indexOf(58);
         if (colon >= 0 && colon <= 128) {
            Matcher shield = LEADING_SHIELD.matcher(raw);
            if (shield.find() && shield.end() < colon) {
               Matcher sender = SENDER.matcher(raw).region(shield.end(), colon);
               if (!sender.matches()) {
                  return Optional.empty();
               } else {
                  String explicitName = sender.group(1);
                  String displayed = sender.group(2).stripTrailing();
                  int senderStart = explicitName == null ? sender.start(2) : sender.start(1);
                  int senderEnd = sender.start(2) + displayed.length();
                  GuildRelayParser.Header header = new GuildRelayParser.Header(shield.start(1), senderStart, senderEnd);
                  message.visit(header::read, Style.EMPTY);
                  String real = header.resolve(explicitName, displayed);
                  if (real == null) {
                     return Optional.empty();
                  } else {
                     String body = ChatText.unwrapWynncraftSoftWraps(raw.substring(colon + 1));
                     if (body.indexOf(10) < 0 && body.indexOf(13) < 0) {
                        body = ChatText.normalizeWhitespace(body);
                        return body.isEmpty() ? Optional.empty() : Optional.of(new CapturedMessage(real, displayed, body));
                     } else {
                        return Optional.empty();
                     }
                  }
               }
            } else {
               return Optional.empty();
            }
         } else {
            return Optional.empty();
         }
      }
   }

   private static final class Header {
      private final int shieldStart;
      private final int senderStart;
      private final int senderEnd;
      private int offset;
      private boolean aquaShield;
      private boolean conflict;
      private boolean italic;
      private String hoverName;
      private String insertionName;

      Header(int shieldStart, int senderStart, int senderEnd) {
         this.shieldStart = shieldStart;
         this.senderStart = senderStart;
         this.senderEnd = senderEnd;
      }

      Optional<Boolean> read(Style style, String text) {
         int start = this.offset;
         this.offset = this.offset + text.length();
         if (start <= this.shieldStart && this.shieldStart < this.offset) {
            this.aquaShield = style.getColor() != null && style.getColor().getValue() == 5636095;
         }

         if (this.offset > this.senderStart && start < this.senderEnd && !text.isBlank()) {
            this.italic = this.italic | style.isItalic();
            String hover = ChatText.hoverRealName(style);
            String insertion = style.getInsertion();
            if (hover != null) {
               this.conflict = this.conflict | (this.hoverName != null && !this.hoverName.equalsIgnoreCase(hover));
               this.hoverName = hover;
            }

            if (insertion != null && ChatText.IGN.matcher(insertion).matches()) {
               this.conflict = this.conflict | (this.insertionName != null && !this.insertionName.equalsIgnoreCase(insertion));
               this.insertionName = insertion;
            }
         }

         return this.offset >= this.senderEnd ? Optional.of(true) : Optional.empty();
      }

      String resolve(String explicitName, String displayed) {
         if (this.aquaShield && !this.conflict) {
            String name = explicitName != null ? explicitName : this.hoverName;
            if (name != null && this.hoverName != null && !name.equalsIgnoreCase(this.hoverName)) {
               return null;
            } else if (name != null
               && this.insertionName != null
               && !this.insertionName.equalsIgnoreCase(name)
               && !this.insertionName.equalsIgnoreCase(displayed)) {
               return null;
            } else {
               if (name == null) {
                  name = this.insertionName;
               }

               if (name == null && !this.italic) {
                  name = displayed;
               }

               return name != null && ChatText.IGN.matcher(name).matches() ? name : null;
            }
         } else {
            return null;
         }
      }
   }
}
