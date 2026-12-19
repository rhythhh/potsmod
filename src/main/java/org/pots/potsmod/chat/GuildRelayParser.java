package org.pots.potsmod.chat;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.network.chat.Style;

public final class GuildRelayParser {
   public static final String PUBLIC_PLAYER_ORIGIN = "potsmod:raw-public-player-v2";
   public record VerifiedMessage(CapturedMessage message, String identity) {}
   private static final Pattern LEADING_SHIELD = Pattern.compile(
      "^[\\h\\u200B\\u200C\\uFEFF]*(" + Pattern.quote("\udaff\udffc\ue006\udaff\udfff\ue002\udaff\udffe") + ")[\\h\\u200B\\u200C]*"
   );
   private static final Pattern SENDER = Pattern.compile(
      "(?:(?:OWNER|CHIEF|STRATEGIST|CAPTAIN|RECRUITER|RECRUIT)\\h+|★{1,5}\\h*|\\uE060(?:\\x{CFFFF}[\\uE030-\\uE049]){1,16}\\x{CFFFF}\\uE062(?:[\\x{CFF80}-\\x{CFFFF}][\\uE000-\\uE019]{1,16}\\x{D0002})?\\h+)?(?:<\\d{1,4}>\\h*)?(?:([a-zA-Z0-9_]{3,16})/)?([a-zA-Z0-9_][a-zA-Z0-9_ ]{0,31})\\h*"
   );
   private static final int MAX_HEADER = 128;
   private static final Pattern SENDER_COMMAND = Pattern.compile("(?i)/(?:msg|tell|w|message|whisper)\\h+([a-z0-9_]{3,16})\\h*");

   private GuildRelayParser() {
   }

   public static boolean hasGuildHeader(String raw) {
      return raw != null && LEADING_SHIELD.matcher(raw).find();
   }

   public static Optional<VerifiedMessage> parse(Component message) {
      if (message == null) {
         return Optional.empty();
      } else {
         String raw = message.getString();
         int colon = raw.indexOf(58);
         if (colon >= 0 && colon <= MAX_HEADER) {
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
                  String real = header.resolve(explicitName);
                  if (real == null) {
                     return Optional.empty();
                  } else {
                     String body = ChatText.unwrapWynncraftSoftWraps(raw.substring(colon + 1));
                     if (body.indexOf(10) < 0 && body.indexOf(13) < 0) {
                        body = ChatText.normalizeWhitespace(body);
                        return body.isEmpty() ? Optional.empty() : Optional.of(new VerifiedMessage(new CapturedMessage(real, displayed, body), header.identity()));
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
      private String hoverName;
      private String insertionName;
      private String commandName;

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
            String hover = ChatText.hoverRealName(style);
            if (style.getHoverEvent() instanceof HoverEvent.ShowEntity shown) {
               if (shown.entity().type != EntityType.PLAYER) this.conflict = true;
               else hover = shown.entity().name.map(Component::getString).filter(n -> ChatText.IGN.matcher(n).matches()).orElse(null);
            }
            String insertion = style.getInsertion();
            String command = style.getClickEvent() instanceof ClickEvent.SuggestCommand suggest ? suggest.command()
               : style.getClickEvent() instanceof ClickEvent.RunCommand run ? run.command() : null;
            if (command != null) {
               Matcher target = SENDER_COMMAND.matcher(command.strip());
               if (target.matches()) {
                  String player = target.group(1);
                  this.conflict |= this.commandName != null && !this.commandName.equalsIgnoreCase(player);
                  this.commandName = player;
               }
            }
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

      String identity() {
         return this.hoverName != null ? "sender-hover" : this.insertionName != null ? "sender-insertion" : "sender-command";
      }

      String resolve(String explicitName) {
         if (!this.aquaShield || this.conflict) return null;
         // Only structured metadata on the actual sender header can identify a player.
         // A visible label is not evidence that the game attached a player identity.
         String name = this.hoverName != null ? this.hoverName : this.insertionName != null ? this.insertionName : this.commandName;
         if (name == null || !ChatText.IGN.matcher(name).matches()) return null;
         if (explicitName != null && !name.equalsIgnoreCase(explicitName)
            || this.insertionName != null && !name.equalsIgnoreCase(this.insertionName)
            || this.commandName != null && !name.equalsIgnoreCase(this.commandName)) return null;
         return name;
      }
   }
}
