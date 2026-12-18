package org.pots.potsmod.util;

import net.minecraft.network.chat.Component;
import org.pots.potsmod.managers.RankManager;

public final class GuildRankTagHelper {
   private GuildRankTagHelper() {
   }

   public static Component formatNameTag(String username, Component original) {
      if (username != null && !username.isBlank()) {
         RankManager.RankInfo rank = RankManager.getByUsername(username);
         return (Component)(rank == null
            ? original
            : Component.empty()
               .append(RankManager.buildPillComponent(rank))
               .append(Component.literal(" "))
               .append(RankManager.buildColoredTextComponent(username, rank, false)));
      } else {
         return original;
      }
   }
}
