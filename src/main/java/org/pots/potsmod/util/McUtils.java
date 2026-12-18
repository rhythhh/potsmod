package org.pots.potsmod.util;

import lombok.Generated;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

public final class McUtils {
   public static void sendMessageToClient(String message) {
      com.wynntils.utils.mc.McUtils.sendMessageToClient(Component.literal(message));
   }

   public static void logMessageToClient(String message) {
      com.wynntils.utils.mc.McUtils.sendMessageToClient(Component.literal("[r] ").withStyle(ChatFormatting.LIGHT_PURPLE).append(Component.literal(message)));
   }

   @Generated
   private McUtils() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
