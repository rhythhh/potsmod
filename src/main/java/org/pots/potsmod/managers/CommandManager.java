package org.pots.potsmod.managers;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import lombok.Generated;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import org.pots.potsmod.commands.BombsCommand;
import org.pots.potsmod.commands.PotsmodCommand;
import org.pots.potsmod.commands.ProfessionBombShareCommand;
import org.pots.potsmod.commands.RadianceSyncCommand;

public final class CommandManager {
   private static boolean registered;

   public static void init() {
      if (!registered) {
         registered = true;
         ClientCommandRegistrationCallback.EVENT.register((ClientCommandRegistrationCallback)(dispatcher, registryAccess) -> {
            dispatcher.register(RadianceSyncCommand.command());
            dispatcher.register(ProfessionBombShareCommand.command());
            dispatcher.register(BombsCommand.command());
            dispatcher.register(PotsmodCommand.command());
            dispatcher.register((LiteralArgumentBuilder)ClientCommandManager.literal("pm").redirect(dispatcher.getRoot().getChild("potsmod")));
         });
      }
   }

   @Generated
   private CommandManager() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
