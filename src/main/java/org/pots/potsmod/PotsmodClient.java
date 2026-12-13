package org.pots.potsmod;

import com.mojang.logging.LogUtils;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.pots.potsmod.chat.GuildChatParser;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.managers.*;
import org.slf4j.Logger;

public class PotsmodClient implements ClientModInitializer {
    public static final Logger LOGGER = LogUtils.getLogger();

    @Override
    public void onInitializeClient() {
        // Eagerly pre-load critical rendering classes into memory to prevent ZipException
        // if mod files are replaced or accessed after long gaming sessions
        try {
            Class.forName("org.pots.potsmod.render.Render2D");
            Class.forName("org.pots.potsmod.gui.theme.ThemeTokens");
            Class.forName("org.pots.potsmod.gui.screen.ConfigScreen");
        } catch (Throwable ignored) {}

        KeybindManager.init();
        PotsmodConfig.init();
        org.pots.potsmod.features.ConsuTextFeature.registerResourceReloaders();
        org.pots.potsmod.features.WorldMapHudFeature.registerEarly();
        SchedulerManager.init();
        TerritoryBaseManager.init();
        BackendManager.init();
        RankManager.init();
        org.pots.potsmod.features.economysandbox.AutoTerritorySyncHandler.init();

        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            OverlayManager.init();
            FeatureManager.init();
            CommandManager.init();
            QueuerTracker.init();
            FunctionManager.init();
        });

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            org.pots.potsmod.features.territorymap.RevampedTerritoryMapScreen.onGameMessage(message);
            org.pots.potsmod.features.GuildWebhookFeature.onGameChat(message, overlay);
        });

        ClientReceiveMessageEvents.MODIFY_GAME.register((message, overlay) -> {
            if (overlay || !org.pots.potsmod.config.PotsmodConfig.getData().isCustomGuildChatRoleEnabled()
                    || BackendManager.isDiscordMessage(message) || !GuildChatParser.looksLikeGuildChat(message)) {
                return message;
            }
            var parsed = GuildChatParser.parse(message);
            if (parsed.isEmpty()) {
                return message;
            }
            var captured = parsed.get();
            RankManager.RankInfo rank = RankManager.getByUsername(captured.username());
            if (rank == null) {
                rank = RankManager.defaultPots(captured.username());
            }
            String customRole = org.pots.potsmod.config.PotsmodConfig.getData().getCustomGuildChatRoleText();
            if (customRole != null && !customRole.isBlank()
                    && net.minecraft.client.Minecraft.getInstance().getUser() != null
                    && captured.username().equalsIgnoreCase(net.minecraft.client.Minecraft.getInstance().getUser().getName())) {
                rank = new RankManager.RankInfo(rank.username(), customRole.trim(), rank.color1(), rank.color2());
            }
            var out = Component.empty();
            if (!message.getSiblings().isEmpty()) {
                Component prefix = message.getSiblings().get(0);
                out.append(prefix);
                String prefixStr = prefix.getString();
                if (prefixStr != null && !prefixStr.endsWith(" ")) {
                    out.append(Component.literal(" "));
                }
            }
            out
                    .append(RankManager.buildPillComponent(rank))
                    .append(Component.literal(" "));
            if (captured.nickname() != null && !captured.nickname().isEmpty()
                    && !captured.username().equalsIgnoreCase(captured.nickname())) {
                out.append(RankManager.buildColoredTextComponent(captured.username() + "/", rank, false))
                   .append(RankManager.buildColoredTextComponent(captured.nickname(), rank, true));
            } else {
                out.append(RankManager.buildColoredTextComponent(captured.username(), rank, false));
            }
            var body = GuildChatParser.extractMessageBody(message);
            if (body.isPresent()) {
                return out.append(body.get());
            }
            return out.append(Component.literal(": " + captured.message()).withStyle(ChatFormatting.AQUA));
        });
    }

    public static void beforeWynntilsInitFeatures() {
        FunctionManager.init();
    }
}
