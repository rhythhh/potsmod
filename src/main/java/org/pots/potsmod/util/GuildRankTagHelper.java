package org.pots.potsmod.util;

import net.minecraft.network.chat.Component;
import org.pots.potsmod.managers.RankManager;

/**
 * Formats player name tags using backend Discord/guild ranks from {@link RankManager}.
 */
public final class GuildRankTagHelper {
    private GuildRankTagHelper() {
    }

    public static Component formatNameTag(String username, Component original) {
        if (username == null || username.isBlank()) {
            return original;
        }
        RankManager.RankInfo rank = RankManager.getByUsername(username);
        if (rank == null) {
            return original;
        }
        return Component.empty()
                .append(RankManager.buildPillComponent(rank))
                .append(Component.literal(" "))
                .append(RankManager.buildColoredTextComponent(username, rank, false));
    }
}
