package org.pots.potsmod.chat;

import java.util.Optional;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent.ShowText;
import net.minecraft.network.chat.Style;

/** Privacy classification at the raw packet boundary, before any normalization or rendering.
 * No keys, message history, decoding or network calls are involved. */
public final class GuildChatPrivacy {
   public static final String PUBLIC_RAW_ORIGIN = "potsmod:raw-public-v1";
   public static final String LOCAL_PRIVATE_HOVER = "This message was encoded with potsmod";
   private static final String MARK = "\uDB8D\uDE37";
   private static final Pattern STRIPPED_START = Pattern.compile("£[\\s\\p{Cf}\\uFFFD]*-");
   private static final Pattern STRIPPED_END = Pattern.compile("-[\\s\\p{Cf}\\uFFFD]*\\$");
   // A raw body fragment may arrive without either delimiter. A long run in the
   // payload's two reserved planes is not ordinary text, a guild shield or an emoji.
   private static final Pattern OPAQUE_RUN = Pattern.compile("[\\x{F0000}-\\x{10FFFF}]{8,}");

   private GuildChatPrivacy() {}

   public static boolean hasPrivateWireText(String text) {
      if (text == null) return false;
      if (text.contains(MARK) || OPAQUE_RUN.matcher(text).find()) return true;
      if (text.indexOf('£') < 0 || text.indexOf('$') < 0) return false;
      var start = STRIPPED_START.matcher(text);
      return start.find() && STRIPPED_END.matcher(text).region(start.end(), text.length()).find();
   }

   public static boolean isPrivateComponent(Component component) {
      if (component == null) return true;
      if (hasPrivateWireText(component.getString())) return true;
      // The local decoder intentionally removes the wire envelope for display. Check
      // inherited styles as well as root styles so a rendered echo cannot be re-relayed.
      return component.<Boolean>visit((style, part) ->
         style.getHoverEvent() instanceof ShowText hover &&
         LOCAL_PRIVATE_HOVER.equals(hover.value().getString()) ? Optional.of(true) : Optional.empty(),
         Style.EMPTY).orElse(false);
   }
}
