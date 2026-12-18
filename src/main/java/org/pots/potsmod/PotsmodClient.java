package org.pots.potsmod;

import com.mojang.logging.LogUtils;
import java.util.Optional;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.ClientStarted;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.ModifyGame;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.pots.potsmod.chat.CapturedMessage;
import org.pots.potsmod.chat.GuildChatParser;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.features.ConsuTextFeature;
import org.pots.potsmod.features.IgnoreFeature;
import org.pots.potsmod.features.WarTimersFeature;
import org.pots.potsmod.features.WorldMapHudFeature;
import org.pots.potsmod.features.economysandbox.AutoTerritorySyncHandler;
import org.pots.potsmod.features.territorymap.MapOwnership;
import org.pots.potsmod.gui.screen.FarmTitleScreen;
import org.pots.potsmod.managers.BackendManager;
import org.pots.potsmod.managers.CommandManager;
import org.pots.potsmod.managers.FeatureManager;
import org.pots.potsmod.managers.FunctionManager;
import org.pots.potsmod.managers.KeybindManager;
import org.pots.potsmod.managers.OverlayManager;
import org.pots.potsmod.managers.QueuerTracker;
import org.pots.potsmod.managers.RankManager;
import org.pots.potsmod.managers.SchedulerManager;
import org.pots.potsmod.managers.TerritoryBaseManager;
import org.slf4j.Logger;

public class PotsmodClient implements ClientModInitializer {
   public static final Logger LOGGER = LogUtils.getLogger();

   public void onInitializeClient() {
      try {
         Class.forName("org.pots.potsmod.render.Render2D");
         Class.forName("org.pots.potsmod.gui.theme.ThemeTokens");
         Class.forName("org.pots.potsmod.gui.screen.ConfigScreen");
      } catch (Throwable var2) {
      }

      KeybindManager.init();
      IgnoreFeature.registerKeys();
      WarTimersFeature.registerKeys();
      PotsmodConfig.init();
      ConsuTextFeature.registerResourceReloaders();
      WorldMapHudFeature.registerEarly();
      FarmTitleScreen.register();
      org.pots.potsmod.features.ClassSelectionMenuFeature.init();
      SchedulerManager.init();
      TerritoryBaseManager.init();
      BackendManager.init();
      RankManager.init();
      AutoTerritorySyncHandler.init();
      ClientLifecycleEvents.CLIENT_STARTED.register((ClientStarted)client -> {
         OverlayManager.init();
         FeatureManager.init();
         CommandManager.init();
         QueuerTracker.init();
         FunctionManager.init();
      });
      MapOwnership.registerSessionReset();
      ClientReceiveMessageEvents.MODIFY_GAME
         .register(
            (ModifyGame)(message, overlay) -> {
               if (!overlay
                  && PotsmodConfig.getData().isCustomGuildChatRoleEnabled()
                  && !BackendManager.isDiscordMessage(message)
                  && GuildChatParser.looksLikeGuildChat(message)) {
                  Optional<CapturedMessage> parsed = GuildChatParser.parse(message);
                  if (parsed.isEmpty()) {
                     return message;
                  } else {
                     CapturedMessage captured = parsed.get();
                     RankManager.RankInfo rank = RankManager.getByUsername(captured.username());
                     String customRole = PotsmodConfig.getData().getCustomGuildChatRoleText();
                     if (customRole != null
                        && !customRole.isBlank()
                        && Minecraft.getInstance().getUser() != null
                        && captured.username().equalsIgnoreCase(Minecraft.getInstance().getUser().getName())) {
                        rank = rank == null
                           ? new RankManager.RankInfo(captured.username(), customRole.trim(), 0x8B7C63, 0xECD6B6)
                           : new RankManager.RankInfo(rank.username(), customRole.trim(), rank.color1(), rank.color2());
                     }

                     if (rank == null) {
                        return message;
                     } else {
                        MutableComponent out = Component.empty();
                        if (!message.getSiblings().isEmpty()) {
                           Component prefix = (Component)message.getSiblings().get(0);
                           out.append(prefix);
                           String prefixStr = prefix.getString();
                           if (prefixStr != null && !prefixStr.endsWith(" ")) {
                              out.append(Component.literal(" "));
                           }
                        }

                        out.append(RankManager.buildPillComponent(rank)).append(Component.literal(" "));
                        if (captured.nickname() != null && !captured.nickname().isEmpty() && !captured.username().equalsIgnoreCase(captured.nickname())) {
                           out.append(RankManager.buildColoredTextComponent(captured.username() + "/", rank, false))
                              .append(RankManager.buildColoredTextComponent(captured.nickname(), rank, true));
                        } else {
                           out.append(RankManager.buildColoredTextComponent(captured.username(), rank, false));
                        }

                        Optional<Component> body = GuildChatParser.extractMessageBody(message);
                        return body.isPresent()
                           ? out.append(body.get())
                           : out.append(Component.literal(": " + captured.message()).withStyle(ChatFormatting.AQUA));
                     }
                  }
               } else {
                  return message;
               }
            }
         );
   }

   public static void beforeWynntilsInitFeatures() {
      FunctionManager.init();
   }
}
