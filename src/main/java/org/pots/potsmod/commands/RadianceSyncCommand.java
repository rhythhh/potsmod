package org.pots.potsmod.commands;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.Locale;
import lombok.Generated;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.features.RadianceSyncFeature;
import org.pots.potsmod.managers.FeatureManager;
import org.pots.potsmod.overlays.RadianceOverlaySync;

public final class RadianceSyncCommand {
   public static LiteralArgumentBuilder<FabricClientCommandSource> command() {
      return (LiteralArgumentBuilder<FabricClientCommandSource>)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommandManager.literal(
                           "radiancesync"
                        )
                        .executes(ctx -> openConfig((FabricClientCommandSource)ctx.getSource())))
                     .then(ClientCommandManager.literal("connect").executes(ctx -> setManualConnectRequested((FabricClientCommandSource)ctx.getSource(), true))))
                  .then(
                     ClientCommandManager.literal("disconnect").executes(ctx -> setManualConnectRequested((FabricClientCommandSource)ctx.getSource(), false))
                  ))
               .then(
                  ((LiteralArgumentBuilder)ClientCommandManager.literal("aspect").executes(ctx -> cycleAspectTier((FabricClientCommandSource)ctx.getSource())))
                     .then(
                        ClientCommandManager.argument("tier", StringArgumentType.word())
                           .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(new String[]{"none", "t1", "t2", "t3"}, builder))
                           .executes(ctx -> setAspectTier((FabricClientCommandSource)ctx.getSource(), StringArgumentType.getString(ctx, "tier")))
                     )
               ))
            .then(
               ClientCommandManager.literal("requirewar")
                  .then(
                     ClientCommandManager.argument("value", StringArgumentType.word())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(new String[]{"on", "off"}, builder))
                        .executes(ctx -> setRequireWar((FabricClientCommandSource)ctx.getSource(), StringArgumentType.getString(ctx, "value")))
                  )
            ))
         .then(
            ClientCommandManager.literal("key")
               .then(
                  ClientCommandManager.argument("value", StringArgumentType.greedyString())
                     .executes(ctx -> setGroupKey((FabricClientCommandSource)ctx.getSource(), StringArgumentType.getString(ctx, "value")))
               )
         );
   }

   private static int openConfig(FabricClientCommandSource source) {
      Minecraft client = Minecraft.getInstance();
      client.submit(() -> client.setScreen(PotsmodConfig.getConfigScreen(client.screen)));
      return 1;
   }

   private static int cycleAspectTier(FabricClientCommandSource source) {
      RadianceOverlaySync sync = getSync(source);
      if (sync == null) {
         return 0;
      } else {
         int next = (sync.getSelfAspectTier() + 1) % 4;
         sync.setSelfAspectTier(next);
         sendFeedback(source, "Your Radiance Tier = " + next);
         return 1;
      }
   }

   private static int setAspectTier(FabricClientCommandSource source, String rawTier) {
      RadianceOverlaySync sync = getSync(source);
      if (sync == null) {
         return 0;
      } else {
         Integer tier = parseAspectTier(rawTier);
         if (tier == null) {
            sendError(source, "tier expects none/t1/t2/t3.");
            return 0;
         } else {
            sync.setSelfAspectTier(tier);
            sendFeedback(source, "Your Radiance Tier = " + tier);
            return 1;
         }
      }
   }

   private static int setGroupKey(FabricClientCommandSource source, String rawKey) {
      RadianceOverlaySync sync = getSync(source);
      if (sync == null) {
         return 0;
      } else {
         String key = rawKey == null ? "" : rawKey.trim();
         if (key.isBlank()) {
            sendError(source, "key expects a non-empty value.");
            return 0;
         } else if (key.length() > 64) {
            sendError(source, "key must be 64 characters or fewer.");
            return 0;
         } else {
            sync.setGroupKey(key);
            sendFeedback(source, "Radiance sync group key updated.");
            return 1;
         }
      }
   }

   private static int setRequireWar(FabricClientCommandSource source, String rawValue) {
      RadianceOverlaySync sync = getSync(source);
      if (sync == null) {
         return 0;
      } else {
         String normalised = rawValue.trim().toLowerCase(Locale.ROOT);
         boolean next;
         switch (normalised) {
            case "on":
               next = true;
               break;
            case "off":
               next = false;
               break;
            default:
               sendError(source, "requirewar expects on/off.");
               return 0;
         }

         sync.setRequireWar(next);
         sendFeedback(source, "Overlay requires being in war: " + next);
         return 1;
      }
   }

   private static RadianceOverlaySync getSync(FabricClientCommandSource source) {
      RadianceOverlaySync sync = getSyncOrNull();
      if (sync == null) {
         sendError(source, "Radiance overlay not initialized.");
      }

      return sync;
   }

   private static int setManualConnectRequested(FabricClientCommandSource source, boolean enabled) {
      RadianceOverlaySync sync = getSync(source);
      if (sync == null) {
         return 0;
      } else if (enabled && sync.getGroupKey().isBlank()) {
         sendError(source, "Set a Group Key before forcing a connection.");
         return 0;
      } else if (sync.isManualConnectRequested() == enabled) {
         sendFeedback(source, enabled ? "Manual connection is already enabled." : "Manual sync connection is already disabled.");
         return 1;
      } else {
         sync.setManualConnectRequested(enabled);
         sendFeedback(
            source, enabled ? "Manual sync connection enabled. Use /radiancesync disconnect to stop testing outside war." : "Manual sync connection disabled."
         );
         return 1;
      }
   }

   private static RadianceOverlaySync getSyncOrNull() {
      RadianceSyncFeature feature = FeatureManager.getRadianceSyncFeature();
      return feature != null && feature.getOverlay() != null ? feature.getOverlay() : null;
   }

   private static Integer parseAspectTier(String rawValue) {
      String normalised = rawValue.trim().toLowerCase(Locale.ROOT);

      return switch (normalised) {
         case "none" -> 0;
         case "t1" -> 1;
         case "t2" -> 2;
         case "t3" -> 3;
         default -> null;
      };
   }

   private static void sendFeedback(FabricClientCommandSource source, String message) {
      source.sendFeedback(Component.literal(message));
   }

   private static void sendError(FabricClientCommandSource source, String message) {
      source.sendError(Component.literal(message));
   }

   @Generated
   private RadianceSyncCommand() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
