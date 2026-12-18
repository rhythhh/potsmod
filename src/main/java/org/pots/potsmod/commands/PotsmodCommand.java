package org.pots.potsmod.commands;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import lombok.Generated;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.features.IgnoreFeature;
import org.pots.potsmod.features.economysandbox.EcoSaveManager;
import org.pots.potsmod.features.economysandbox.EconomySandboxScreen;
import org.pots.potsmod.features.economysandbox.EconomySandboxState;
import org.pots.potsmod.features.economysandbox.EconomySandboxStorage;
import org.pots.potsmod.managers.BackendManager;
import org.pots.potsmod.managers.FeatureManager;
import org.pots.potsmod.managers.OverlayManager;

public final class PotsmodCommand {
   public static LiteralArgumentBuilder<FabricClientCommandSource> command() {
      return (LiteralArgumentBuilder<FabricClientCommandSource>)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommandManager.literal(
                                          "potsmod"
                                       )
                                       .then(ClientCommandManager.literal("config").executes(ctx -> openConfig())))
                                    .then(ClientCommandManager.literal("ignoremanager").executes(ctx -> openIgnore((FabricClientCommandSource)ctx.getSource()))))
                                 .then(ClientCommandManager.literal("ignore").executes(ctx -> openIgnore((FabricClientCommandSource)ctx.getSource()))))
                              .then(ClientCommandManager.literal("overlays").executes(ctx -> openOverlays())))
                           .then(ClientCommandManager.literal("overlaymanager").executes(ctx -> openOverlays())))
                        .then(ClientCommandManager.literal("as").executes(ctx -> autoStream())))
                     .then(ClientCommandManager.literal("autostream").executes(ctx -> autoStream())))
                  .then(ClientCommandManager.literal("sandbox").executes(ctx -> openSandbox())))
               .then(ClientCommandManager.literal("ecosandbox").executes(ctx -> openSandbox())))
            .then(ClientCommandManager.literal("update").executes(ctx -> checkUpdate((FabricClientCommandSource)ctx.getSource()))))
         .then(
            ((LiteralArgumentBuilder)ClientCommandManager.literal("import").executes(ctx -> importEco((FabricClientCommandSource)ctx.getSource(), null)))
               .then(
                  ClientCommandManager.argument("code", StringArgumentType.greedyString())
                     .executes(ctx -> importEco((FabricClientCommandSource)ctx.getSource(), StringArgumentType.getString(ctx, "code")))
               )
         );
   }

   private static int importEco(FabricClientCommandSource source, String inputCode) {
      String code = inputCode;
      if (inputCode == null || inputCode.trim().isEmpty()) {
         code = Minecraft.getInstance().keyboardHandler.getClipboard();
      }

      if (code != null && !code.trim().isEmpty()) {
         try {
            EconomySandboxState state = EconomySandboxStorage.importFromShareString(code);
            int slotIdx = EcoSaveManager.importIntoEmptySlot(state);
            String loadoutName = "Imported " + (slotIdx + 1);
            EconomySandboxStorage.saveCurrentState(state);
            Minecraft client = Minecraft.getInstance();
            client.submit(() -> client.setScreen(new EconomySandboxScreen(slotIdx)));
            source.sendFeedback(Component.literal("§a[r] Successfully imported Eco Loadout into Slot " + (slotIdx + 1) + " ('" + loadoutName + "')!"));
            return 1;
         } catch (Exception var7) {
            source.sendError(Component.literal("§c[r] Failed to import Eco Loadout: " + var7.getMessage()));
            return 0;
         }
      } else {
         source.sendError(Component.literal("§c[r] No share code provided or found in clipboard."));
         return 0;
      }
   }

   private static int checkUpdate(FabricClientCommandSource source) {
      source.sendFeedback(Component.literal("§7[potsmod] Checking for updates..."));
      BackendManager.checkUpdateCommand(source);
      return 1;
   }

   private static int openSandbox() {
      Minecraft client = Minecraft.getInstance();
      client.submit(() -> client.setScreen(new EconomySandboxScreen()));
      return 1;
   }

   private static int openConfig() {
      Minecraft client = Minecraft.getInstance();
      client.submit(() -> client.setScreen(PotsmodConfig.getConfigScreen(client.screen)));
      return 1;
   }

   private static int openIgnore(FabricClientCommandSource source) {
      IgnoreFeature ignoreFeature = FeatureManager.getIgnoreFeature();
      if (ignoreFeature == null) {
         source.sendError(Component.literal("Ignore manager is not initialized."));
         return 0;
      } else {
         Minecraft.getInstance().submit(ignoreFeature::openScreen);
         return 1;
      }
   }

   private static int openOverlays() {
      Minecraft.getInstance().submit(() -> OverlayManager.openConfig());
      return 1;
   }

   private static int autoStream() {
      Minecraft.getInstance().submit(() -> FeatureManager.getAutoStreamFeature().toggle());
      return 1;
   }

   @Generated
   private PotsmodCommand() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
