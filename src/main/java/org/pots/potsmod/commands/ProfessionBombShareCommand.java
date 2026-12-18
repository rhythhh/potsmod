package org.pots.potsmod.commands;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.wynntils.models.worlds.type.BombInfo;
import com.wynntils.models.worlds.type.BombType;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import lombok.Generated;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;

public final class ProfessionBombShareCommand {
   private static final Set<BombType> PROFESSION_BOMBS = EnumSet.of(BombType.PROFESSION_SPEED, BombType.PROFESSION_XP);

   public static LiteralArgumentBuilder<FabricClientCommandSource> command() {
      return (LiteralArgumentBuilder<FabricClientCommandSource>)ClientCommandManager.literal("activeprofs")
         .executes(ctx -> share((FabricClientCommandSource)ctx.getSource()));
   }

   private static int share(FabricClientCommandSource source) {
      List<BombInfo> bombs = BombsCommand.bombs(PROFESSION_BOMBS);
      if (bombs.isEmpty()) {
         source.sendError(Component.literal("No active profession speed/xp bombs currently tracked"));
         return 0;
      } else {
         ClientPacketListener connection = Minecraft.getInstance().getConnection();
         BombsCommand.guildMessages(bombs).forEach(message -> connection.sendCommand("g " + message));
         return 1;
      }
   }

   @Generated
   private ProfessionBombShareCommand() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
