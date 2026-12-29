package org.pots.potsmod.config;

import com.wynntils.core.components.Models;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import lombok.Generated;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.pots.potsmod.config.choices.MapHighlightMode;
import org.pots.potsmod.config.choices.RadianceOverlayMode;
import org.pots.potsmod.config.choices.ServerRegionChoice;
import org.pots.potsmod.config.choices.SettingCategory;
import org.pots.potsmod.config.choices.ShoutReplacement;
import org.pots.potsmod.config.setting.BooleanSetting;
import org.pots.potsmod.config.setting.ButtonSetting;
import org.pots.potsmod.config.setting.ChoiceSetting;
import org.pots.potsmod.config.setting.ColorSetting;
import org.pots.potsmod.config.setting.ConfigSetting;
import org.pots.potsmod.config.setting.FloatSetting;
import org.pots.potsmod.config.setting.IntSetting;
import org.pots.potsmod.config.setting.KeybindSetting;
import org.pots.potsmod.config.setting.SettingSection;
import org.pots.potsmod.config.setting.StringSetting;
import org.pots.potsmod.features.AutoStreamFeature;
import org.pots.potsmod.features.ConsuTextFeature;
import org.pots.potsmod.features.economysandbox.EconomySandboxScreen;
import org.pots.potsmod.gui.theme.FontOption;
import org.pots.potsmod.gui.theme.GuiTheme;
import org.pots.potsmod.gui.theme.ThemeOption;
import org.pots.potsmod.managers.BackendManager;
import org.pots.potsmod.managers.RemoteGamePreview;
import org.pots.potsmod.managers.FeatureManager;
import org.pots.potsmod.managers.OverlayManager;

final class PotsmodConfigSections {
   private static final Map<ConfigSetting<?>, BiConsumer<PotsmodConfigData, PotsmodConfigData>> DEFAULTS = new IdentityHashMap<>();

   private static <S extends ConfigSetting<?>, T> S bound(S control, Function<PotsmodConfigData, T> getter, BiConsumer<PotsmodConfigData, T> setter) {
      DEFAULTS.put(control, (target, defaults) -> setter.accept(target, getter.apply(defaults)));
      return control;
   }

   private static SettingSection withReset(SettingSection section) {
      if (!Set.of("client", "social_tools", "player_size", "chat_encryption", "defense_color_overlay", "custom_guild_chat_role", "auto_stream")
            .contains(section.id())
         && !section.settings().stream().noneMatch(DEFAULTS::containsKey)) {
         ArrayList<ConfigSetting<?>> rows = new ArrayList<>(section.settings());
         rows.add(
            button(
               "restore_preferences",
               "Restore page defaults",
               "Reset this page's controls only. Saved text, keys used for authentication and player lists are kept.",
               () -> {
                  Minecraft mc = Minecraft.getInstance();
                  Screen parent = mc.screen;
                  mc.setScreen(
                     new ConfirmScreen(
                        yes -> {
                           if (yes) {
                              restorePage(section);
                           }

                           mc.setScreen(parent);
                        },
                        Component.literal("Restore " + section.title() + " defaults?"),
                        Component.literal("Only this page changes. Other settings, personal text and player lists stay intact.")
                     )
                  );
               },
               "Reset"
            )
         );
         return new SettingSection(
            section.id(), section.title(), section.description(), section.category(), section.enabledGetter(), section.enabledSetter(), List.copyOf(rows)
         );
      } else {
         return section;
      }
   }

   static void restorePage(SettingSection section) {
      applyPageDefaults(section, config());
      PotsmodConfig.save();
   }

   static void applyPageDefaults(SettingSection section, PotsmodConfigData target) {
      PotsmodConfigData defaults = new PotsmodConfigData();
      section.settings().forEach(control -> {
         BiConsumer<PotsmodConfigData, PotsmodConfigData> reset = DEFAULTS.get(control);
         if (reset != null) {
            reset.accept(target, defaults);
         }
      });
   }

   static List<SettingSection> createSections() {
      List<SettingSection> sections = new ArrayList<>();
      sections.addAll(generalSections());
      sections.addAll(warSections());
      sections.addAll(socialSections());
      return sections.stream().map(PotsmodConfigSections::withReset).toList();
   }

   private static List<SettingSection> generalSections() {
      return categorySections(
         SettingCategory.GENERAL,
         PotsmodConfigSections::clientSection,
         PotsmodConfigSections::guiSection,
         PotsmodConfigSections::classAtlasSection,
         PotsmodConfigSections::viewModelSection,
         PotsmodConfigSections::inventoryCalculatorSection,
         PotsmodConfigSections::remoteControlSection
      );
   }

   private static SettingSection remoteControlSection(SettingCategory category) {
      return SettingSection.standard(
         "remote_control",
         "Remote Control",
         "Off by default. Pair your private website viewer and explicitly enable Minecraft-only preview. Sharing has a visible HUD notice.",
         category,
         BackendManager::isRemoteControlEnabled,
         BackendManager::setRemoteControlEnabled,
         List.of(
            button("remote_dashboard", "Private dashboard", "Open your approved account’s dashboard to generate a one-time pairing code.", BackendManager::openRemoteControlDashboard, "Open"),
            new StringSetting("remote_preview_code", "Pairing code", "Paste the one-time website code here; it is never saved. Then enable Remote Control and confirm in-game.", RemoteGamePreview::getPairCode, RemoteGamePreview::setPairCode, 32)
         )
      );
   }

   private static SettingSection classAtlasSection(SettingCategory category) {
      return featureSection(
         "class_atlas",
         "Character Atlas",
         "Off by default. Enable to use the custom /class menu and adjust its behavior below.",
         category,
         PotsmodConfigData::isClassAtlasEnabled,
         PotsmodConfigData::setClassAtlasEnabled,
         List.of(
            bool("class_atlas_playtime_order", "Playtime order", "Put your most-played characters first. Off uses the server's slot order.",
                  PotsmodConfigData::isClassAtlasPlaytimeOrder, PotsmodConfigData::setClassAtlasPlaytimeOrder),
            bool("class_atlas_motion", "Island motion", "Gently float islands and animate your active character's wave.",
                  PotsmodConfigData::isClassAtlasMotion, PotsmodConfigData::setClassAtlasMotion),
            bool("class_atlas_particles", "Falling particles", "Show tiny seeds and stardust below floating islands when motion is enabled.",
                  PotsmodConfigData::isClassAtlasParticles, PotsmodConfigData::setClassAtlasParticles),
            bool("class_atlas_hover_growth", "Hover growth", "Let an island grow while the pointer is over it.",
                  PotsmodConfigData::isClassAtlasHoverGrowth, PotsmodConfigData::setClassAtlasHoverGrowth)
         )
      );
   }

   private static List<SettingSection> warSections() {
      return categorySections(
         SettingCategory.WAR,
         PotsmodConfigSections::customTerritoryMapSection,
         PotsmodConfigSections::defenseColorOverlaySection,
         PotsmodConfigSections::economySandboxSection,
         PotsmodConfigSections::newestWorldSwitchSection,
         PotsmodConfigSections::worldMapHudSection,
         PotsmodConfigSections::resourceTickSection,
         PotsmodConfigSections::territoryRouteFlowSection,
         PotsmodConfigSections::territoryBoxesSection,
         PotsmodConfigSections::consumableLabelsSection,
         PotsmodConfigSections::towerEhpSection,
         PotsmodConfigSections::radianceSyncSection
      );
   }

   private static List<SettingSection> socialSections() {
      return categorySections(
         SettingCategory.SOCIAL,
         PotsmodConfigSections::chatEncryptionSection,
         PotsmodConfigSections::socialToolsSection,
         PotsmodConfigSections::autoStreamSection,
         PotsmodConfigSections::shoutFilterSection,
         PotsmodConfigSections::customGuildChatRoleSection,
         PotsmodConfigSections::playerSizeSection
      );
   }

   private static List<SettingSection> categorySections(SettingCategory category, PotsmodConfigSections.SectionFactory... factories) {
      return Arrays.stream(factories).map(factory -> factory.create(category)).toList();
   }

   private static SettingSection customGuildChatRoleSection(SettingCategory category) {
      return SettingSection.standard(
         "custom_guild_chat_role",
         "Guild Chat Custom Role",
         "Toggle and customize your role tag in guild chat.",
         category,
         () -> config().isCustomGuildChatRoleEnabled(),
         value -> config().setCustomGuildChatRoleEnabled(value),
         List.of(
            string(
               "custom_guild_chat_role_text",
               "Custom Role Text",
               "Custom role tag shown for your name in guild chat (leave blank for default).",
               PotsmodConfigData::getCustomGuildChatRoleText,
               PotsmodConfigData::setCustomGuildChatRoleText
            )
         )
      );
   }

   private static SettingSection playerSizeSection(SettingCategory category) {
      return SettingSection.standard(
         "player_size",
         "Player Size",
         "Set your character size (0.25x - 2.0x), synced with other Potsmod users.",
         category,
         () -> config().isPlayerSizeEnabled(),
         value -> {
            config().setPlayerSizeEnabled(value);
            BackendManager.syncPlayerSize();
         },
         List.of(
            floating(
               "player_size_value",
               "Character Size",
               "Scale your player model (0.25x to 2.0x). Default is 1.0x.",
               0.25F,
               2.0F,
               PotsmodConfigData::getPlayerSize,
               (cfg, value) -> {
                  cfg.setPlayerSize(value);
                  BackendManager.syncPlayerSize();
               }
            ),
            bool(
               "player_size_first_person",
               "First-Person View Size",
               "Scale your first-person view/hand size based on your Character Size.",
               PotsmodConfigData::isPlayerSizeFirstPersonEnabled,
               PotsmodConfigData::setPlayerSizeFirstPersonEnabled
            ),
            choice(
               "chibi_self",
               "My chibi appearance",
               "On shares your look with other Potsmod players.",
               cfg -> cfg.chibiMode(BackendManager.appearanceOwner()),
               (cfg, mode) -> cfg.chooseChibi(BackendManager.appearanceOwner(), mode),
               () -> "legacy".equals(config().chibiMode(BackendManager.appearanceOwner())) ? List.of("off", "legacy", "shared") : List.of("off", "shared"),
               mode -> {
                  return switch (mode) {
                     case "shared" -> "On";
                     case "legacy" -> "Private (old)";
                     default -> "Off";
                  };
               }
            )
         )
      );
   }

   private static SettingSection socialToolsSection(SettingCategory category) {
      return SettingSection.standard(
         "social_tools",
         "Commands and ignores",
         "Personal controls for command binds and the ignore list.",
         category,
         null,
         null,
         List.of(
            bool(
               "custom_binds",
               "Run custom keybinds",
               "Pause saved command binds without losing edits.",
               PotsmodConfigData::isCustomBindsEnabled,
               PotsmodConfigData::setCustomBindsEnabled
            ),
            bool(
               "ignore_sync",
               "Track ignore notices",
               "Update the local list from Wynncraft's ignore confirmations.",
               PotsmodConfigData::isIgnoreChatTracking,
               PotsmodConfigData::setIgnoreChatTracking
            ),
            bool(
               "bulk_ignores",
               "Allow bulk ignore actions",
               "Permit favourite/group actions. Individual ignore controls still work.",
               PotsmodConfigData::isIgnoreBulkActions,
               PotsmodConfigData::setIgnoreBulkActions
            )
         )
      );
   }

   private static SettingSection clientSection(SettingCategory category) {
      return SettingSection.standard(
         "client",
         "Client",
         "Core Wynncraft data and shared client preferences.",
         category,
         null,
         null,
         List.of(
            bool(
               "updates",
               "Update notices",
               "Show version and update reminders on login. Manual update is unchanged.",
               PotsmodConfigData::isUpdateNotices,
               PotsmodConfigData::setUpdateNotices
            ),
            string("api_base", "API URL", "Base Wynncraft API URL.", PotsmodConfigData::getApiBase, PotsmodConfigData::setApiBase)
         )
      );
   }

   private static SettingSection customTerritoryMapSection(SettingCategory category) {
      return SettingSection.standard(
         "custom_territory_map",
         "Custom Territory Map",
         "Visual revamped territory map screen replacing Wynntils default map.",
         category,
         null,
         null,
         List.of(
            bool(
               "enabled",
               "Enable Custom Territory Map",
               "Use custom revamped territory map instead of Wynntils default map.",
               PotsmodConfigData::isCustomTerritoryMapEnabled,
               PotsmodConfigData::setCustomTerritoryMapEnabled
            ),
            bool(
               "links",
               "Allow connection highlights",
               "Enable connection and external overlays. On the revamped map, the top-left Highlights button cycles overlays.",
               PotsmodConfigData::isMapLinkHighlights,
               PotsmodConfigData::setMapLinkHighlights
            ),
            choice(
               "revamped_map_click_highlight", "On territory click",
               "Revamped map only. Territory only is the default; use the top-left Highlights button for linked tiles.",
               PotsmodConfigData::getRevampedMapClickHighlight, PotsmodConfigData::setRevampedMapClickHighlight, MapHighlightMode.class
            ),
            bool(
               "revamped_map_retain_highlight", "Keep highlight mode on selection",
               "Keep the mode chosen with the map button when selecting a different territory.",
               PotsmodConfigData::isRevampedMapRetainHighlightMode, PotsmodConfigData::setRevampedMapRetainHighlightMode
            ),
            integer(
               "revamped_map_highlight_opacity", "Linked tile fill opacity",
               "Revamped map only. Set to 0 for outlines with no colored fill.",
               0, 100, PotsmodConfigData::getRevampedMapHighlightOpacity, PotsmodConfigData::setRevampedMapHighlightOpacity
            ),
            bool(
               "hover_level",
               "Hover defense level",
               "Show an available defense level before resource details.",
               PotsmodConfigData::isMapHoverDefenseLevel,
               PotsmodConfigData::setMapHoverDefenseLevel
            ),
            bool(
               "custom_economy_menu",
               "Custom Economy Menu",
               "Adds custom animations and visual tweaks to the economy menu.",
               PotsmodConfigData::isCustomEconomyMenuEnabled,
               PotsmodConfigData::setCustomEconomyMenuEnabled
            ),
            bool(
               "wynntils_resource_icons",
               "Wynntils Map Resource Icons",
               "Show produced resource icons at the bottom middle of territory tiles on Wynntils' Guild Map.",
               PotsmodConfigData::isWynntilsMapResourceIcons,
               PotsmodConfigData::setWynntilsMapResourceIcons
            ),
            floating(
               "wynntils_resource_icon_scale",
               "Resource Icon Size",
               "Scale multiplier for territory resource icons on Wynntils' Guild Map.",
               0.5F,
               2.5F,
               PotsmodConfigData::getWynntilsMapResourceIconScale,
               PotsmodConfigData::setWynntilsMapResourceIconScale
            )
         )
      );
   }

   private static SettingSection economySandboxSection(SettingCategory category) {
      return SettingSection.standard(
         "economy_sandbox",
         "Practice Eco",
         "Somewhere you can practice eco...",
         category,
         null,
         null,
         List.of(
            bool(
               "share_links",
               "Clickable practice codes",
               "Turn shared practice economy codes into clickable chat links.",
               PotsmodConfigData::isEconomyShareLinks,
               PotsmodConfigData::setEconomyShareLinks
            ),
            keybind(
               "economy_sandbox",
               "Set keybind",
               "Key to open the Economy Sandbox.",
               PotsmodConfigData::getEconomySandboxKey,
               PotsmodConfigData::setEconomySandboxKey
            ),
            button("open_economy_sandbox", "Open", "Open the Economy Sandbox screen directly.", () -> {
               Minecraft mc = Minecraft.getInstance();
               mc.setScreen(new EconomySandboxScreen());
            }, "Open")
         )
      );
   }

   private static SettingSection newestWorldSwitchSection(SettingCategory category) {
      return SettingSection.standard(
         "newest_world_switch",
         "Newest World Switch",
         "Instantly switch to the newest active world (/switch <world>). HERO+ rank is required for /switch.",
         category,
         null,
         null,
         List.of(
            bool(
               "enabled",
               "Enable Newest World Switch",
               "Allow pressing keybind to switch to newest world. HERO+ rank is required.",
               PotsmodConfigData::isNewestWorldSwitchEnabled,
               PotsmodConfigData::setNewestWorldSwitchEnabled
            ),
            choice(
               "region",
               "Region",
               "Select server region (NA, EU, AS, or ALL).",
               PotsmodConfigData::getNewestWorldRegion,
               PotsmodConfigData::setNewestWorldRegion,
               ServerRegionChoice.class
            ),
            keybind(
               "keybind",
               "Switch Keybind",
               "Key to switch to newest world.",
               PotsmodConfigData::getNewestWorldSwitchKey,
               PotsmodConfigData::setNewestWorldSwitchKey
            )
         )
      );
   }

   private static SettingSection guiSection(SettingCategory category) {
      return SettingSection.standard(
         "gui",
         "GUI Settings",
         "Visual customizations for the Click GUI.",
         category,
         null,
         null,
         List.of(
            bool(
               "pillowfarm_title",
               "Pillowfarm main menu",
               "Use the farm at startup. Turn off to restore the normal Minecraft title screen.",
               PotsmodConfigData::isPillowfarmTitle,
               PotsmodConfigData::setPillowfarmTitle
            ),
            bool(
               "ropes",
               "Worn rope hangers",
               "Hang the field guide on two weathered ropes.",
               PotsmodConfigData::isFieldGuideRopes,
               PotsmodConfigData::setFieldGuideRopes
            ),
            bool(
               "barn_chibi",
               "Barn companion",
               "Show your own Minecraft skin as a little farmhand.",
               PotsmodConfigData::isBarnChibiEnabled,
               PotsmodConfigData::setBarnChibiEnabled
            ),
            bool(
               "barn_motion",
               "Reduce barn motion",
               "Still farmhand, original sunset, and no moving weather.",
               PotsmodConfigData::isBarnChibiReducedMotion,
               PotsmodConfigData::setBarnChibiReducedMotion
            ),
            bool(
               "barn_speech",
               "Companion speech",
               "Let the farmhand speak in small speech bubbles.",
               PotsmodConfigData::isBarnChibiSpeech,
               PotsmodConfigData::setBarnChibiSpeech
            ),
            bool(
               "barn_sky",
               "Barn day and night",
               "Watch the sun and moon cross the field in one minute.",
               PotsmodConfigData::isBarnDayNight,
               PotsmodConfigData::setBarnDayNight
            ),
            bool(
               "barn_weather",
               "Barn weather",
               "Let a shower pass over the field between clear spells.",
               PotsmodConfigData::isBarnWeather,
               PotsmodConfigData::setBarnWeather
            ),
            bool(
               "barn_props",
               "Farmhand errands",
               "Click the scarecrow, either crate pile or the barn door to send your farmer.",
               PotsmodConfigData::isBarnProps,
               PotsmodConfigData::setBarnProps
            ),
            bool(
               "barn_drag",
               "Drag the companion",
               "Let mouse movement pick up and move the farmhand.",
               PotsmodConfigData::isBarnChibiDraggable,
               PotsmodConfigData::setBarnChibiDraggable
            ),
            choice(
               "click_gui_font",
               "GUI Font",
               "Font used in the Click GUI.",
               PotsmodConfigData::getClickGuiFont,
               PotsmodConfigData::setClickGuiFont,
               FontOption.keys(),
               FontOption::labelFor
            ),
            integer(
               "animation_time",
               "Animation Time",
               "Time for config animation.",
               100,
               2000,
               PotsmodConfigData::getAnimationTime,
               PotsmodConfigData::setAnimationTime
            ),
            floating(
               "gui_opacity", "GUI Opacity", "Overall background transparency.", 0.1F, 1.0F, PotsmodConfigData::getGuiOpacity, PotsmodConfigData::setGuiOpacity
            )
         )
      );
   }

   private static SettingSection chatEncryptionSection(SettingCategory category) {
      return featureSection(
         "chat_encryption",
         "Chat Encryption",
         "Encrypt and decode guild messages with a shared key.",
         category,
         PotsmodConfigData::isChatEncryptionFeatureEnabled,
         PotsmodConfigData::setChatEncryptionFeatureEnabled,
         List.of(
            string(
               "encryption_prefix",
               "Encryption Prefix",
               "Messages starting with this prefix are encrypted.",
               PotsmodConfigData::getEncryptionPrefix,
               PotsmodConfigData::setEncryptionPrefix
            ),
            string("encryption_key", "Encryption Key", "Shared AES key material.", PotsmodConfigData::getEncryptionKey, PotsmodConfigData::setEncryptionKey)
         )
      );
   }

   private static SettingSection autoStreamSection(SettingCategory category) {
      return SettingSection.standard(
         "auto_stream",
         "Auto Stream",
         "Automatically stream when you change worlds",
         category,
         null,
         null,
         List.of(
            button("toggle_session", "Toggle for this session", "Start or stop auto-stream for this game session, exactly like the command.", () -> {
               AutoStreamFeature f = FeatureManager.getAutoStreamFeature();
               Minecraft mc = Minecraft.getInstance();
               if (f != null && mc.player != null && mc.getConnection() != null && Models.WorldState.onWorld()) {
                  f.toggle();
               }
            }, "Toggle"),
            integer(
               "retry",
               "Retry interval (ms)",
               "Minimum delay between retry commands. At least one second.",
               1000,
               10000,
               PotsmodConfigData::getStreamRetryIntervalMs,
               PotsmodConfigData::setStreamRetryIntervalMs
            ),
            integer(
               "timeout",
               "Timeout",
               "Time to wait between stream boss bars before attempting to re-stream",
               100,
               10000,
               PotsmodConfigData::getStreamCooldown,
               PotsmodConfigData::setStreamCooldown
            )
         )
      );
   }

   private static SettingSection viewModelSection(SettingCategory category) {
      return featureSection(
         "view_model",
         "View Model",
         "Hand offsets, rotations",
         category,
         PotsmodConfigData::isViewModelFeatureEnabled,
         PotsmodConfigData::setViewModelFeatureEnabled,
         List.of(
            integer("x_offset", "X Offset", "Horizontal offset in hundredths.", -150, 150, PotsmodConfigData::getXOffset, PotsmodConfigData::setXOffset),
            integer("y_offset", "Y Offset", "Vertical offset in hundredths.", -150, 150, PotsmodConfigData::getYOffset, PotsmodConfigData::setYOffset),
            integer("z_offset", "Z Offset", "Depth offset in hundredths.", -150, 50, PotsmodConfigData::getZOffset, PotsmodConfigData::setZOffset),
            integer("x_rotation", "X Rotation", "Pitch rotation.", -180, 180, PotsmodConfigData::getXRotation, PotsmodConfigData::setXRotation),
            integer("y_rotation", "Y Rotation", "Yaw rotation.", -180, 180, PotsmodConfigData::getYRotation, PotsmodConfigData::setYRotation),
            integer("z_rotation", "Z Rotation", "Roll rotation.", -180, 180, PotsmodConfigData::getZRotation, PotsmodConfigData::setZRotation),
            floating("item_scale", "Item Scale", "Held item scale multiplier.", 0.1F, 3.0F, PotsmodConfigData::getItemScale, PotsmodConfigData::setItemScale),
            bool(
               "disable_held_bobbing",
               "Disable Bobbing",
               "Renders hands without vanilla bobbing.",
               PotsmodConfigData::isDisableHeldBobbing,
               PotsmodConfigData::setDisableHeldBobbing
            )
         )
      );
   }

   private static SettingSection inventoryCalculatorSection(SettingCategory category) {
      return featureSection(
         "inventory_calculator",
         "Inventory Calculator",
         "Math expression calculator shown in the inventory screen.",
         category,
         PotsmodConfigData::isInventoryCalculatorEnabled,
         PotsmodConfigData::setInventoryCalculatorEnabled,
         List.of(
            integer(
               "width",
               "Input width",
               "Width of the calculator in GUI pixels. Small windows fit automatically.",
               80,
               320,
               PotsmodConfigData::getCalculatorWidth,
               PotsmodConfigData::setCalculatorWidth
            ),
            integer(
               "bottom",
               "Distance from bottom",
               "Distance of the top of the calculator from the bottom in GUI pixels.",
               20,
               200,
               PotsmodConfigData::getCalculatorBottomGap,
               PotsmodConfigData::setCalculatorBottomGap
            ),
            bool(
               "copy",
               "Copy on Enter",
               "Copy a valid result to the clipboard when Enter is pressed.",
               PotsmodConfigData::isCalculatorCopyOnEnter,
               PotsmodConfigData::setCalculatorCopyOnEnter
            ),
            bool(
               "preview",
               "Live result",
               "Display a result as you type without changing copy-on-Enter.",
               PotsmodConfigData::isCalculatorShowResult,
               PotsmodConfigData::setCalculatorShowResult
            ),
            color(
               "result_color",
               "Result color",
               "Text color of a valid live result.",
               PotsmodConfigData::getCalculatorResultColor,
               PotsmodConfigData::setCalculatorResultColor
            ),
            color(
               "error_color",
               "Incomplete color",
               "Text color for an incomplete or invalid expression.",
               PotsmodConfigData::getCalculatorErrorColor,
               PotsmodConfigData::setCalculatorErrorColor
            )
         )
      );
   }

   private static SettingSection resourceTickSection(SettingCategory category) {
      return SettingSection.standard(
         "resource_tick",
         "Resource Tick",
         "Tracks the current guild resource tick from territory data.",
         category,
         null,
         null,
         List.of(
            bool(
               "enable_overlay",
               "Enable Overlay",
               "Enable the resource tick overlay.",
               PotsmodConfigData::isResourceTickOverlayEnabled,
               PotsmodConfigData::setResourceTickOverlayEnabled
            ),
            floating(
               "hud_scale",
               "HUD scale",
               "Size of this overlay relative to its default.",
               0.5F,
               3.0F,
               PotsmodConfigData::getResTickOverlayScale,
               PotsmodConfigData::setResTickOverlayScale
            ),
            integer(
               "hud_x",
               "HUD horizontal offset",
               "Position relative to this overlay's anchor.",
               -2000,
               2000,
               PotsmodConfigData::getResTickOverlayOffsetX,
               PotsmodConfigData::setResTickOverlayOffsetX
            ),
            integer(
               "hud_y",
               "HUD vertical offset",
               "Position relative to this overlay's anchor.",
               -2000,
               2000,
               PotsmodConfigData::getResTickOverlayOffsetY,
               PotsmodConfigData::setResTickOverlayOffsetY
            ),
            button(
               "res_overlay",
               "Move Overlay",
               "Move the resource tick overlay",
               () -> OverlayManager.openConfig(List.of(FeatureManager.getResTickFeature().getResTickOverlay())),
               "Open Editor"
            )
         )
      );
   }

   private static SettingSection territoryBoxesSection(SettingCategory category) {
      return featureSection(
         "territory_boxes",
         "Territory Boxes",
         "Draws upcoming attack territories directly in-world.",
         category,
         PotsmodConfigData::isWarTimersFeatureEnabled,
         PotsmodConfigData::setWarTimersFeatureEnabled,
         List.of(
            color("territory_color", "Box Color", "Color used for queued territory outlines.", PotsmodConfigData::getColor, PotsmodConfigData::setColor),
            color(
               "territory_color_inside",
               "Inside Box Color",
               "Color used for queued territory outlines that you are inside.",
               PotsmodConfigData::getColorInside,
               PotsmodConfigData::setColorInside
            ),
            color(
               "unqueued_territory_color",
               "Unqueued Box Color",
               "Color used for unqueued territory outlines.",
               PotsmodConfigData::getNotQColor,
               PotsmodConfigData::setNotQColor
            ),
            color(
               "unqueued_territory_inside_color",
               "Inside Unqueued Box Color",
               "Color used for unqueued territory outlines that you are inside.",
               PotsmodConfigData::getNotQInsideColor,
               PotsmodConfigData::setNotQInsideColor
            ),
            integer(
               "maximum_territories",
               "Max Territories",
               "Maximum queued territories to render.",
               1,
               30,
               PotsmodConfigData::getMaximumTerritories,
               PotsmodConfigData::setMaximumTerritories
            ),
            integer(
               "maximum_distance",
               "Max Distance",
               "Max squared-distance filter input.",
               50,
               5000,
               PotsmodConfigData::getMaximumDistance,
               PotsmodConfigData::setMaximumDistance
            ),
            integer(
               "maximum_terr_warn",
               "Max Territory Warning",
               "How many upcoming attack timers to warn you about (set 0 to disable)",
               0,
               10,
               PotsmodConfigData::getTerritoryWarningCount,
               PotsmodConfigData::setTerritoryWarningCount
            ),
            integer(
               "max_time_warn",
               "Max Queue Time",
               "Maximum time of an attack timer to be included (min)",
               1,
               10,
               PotsmodConfigData::getMaxTimeTerr,
               PotsmodConfigData::setMaxTimeTerr
            ),
            integer("often_warn", "Warn Speed", "How many seconds between warns", 10, 120, PotsmodConfigData::getWarnTime, PotsmodConfigData::setWarnTime)
         )
      );
   }

   private static SettingSection defenseColorOverlaySection(SettingCategory category) {
      return featureSection(
         "defense_color_overlay",
         "Defense Color Overlay",
         "Territory defense tier overlays and connection highlights on the guild territory map.",
         category,
         PotsmodConfigData::isDefenseColorOverlayFeatureEnabled,
         PotsmodConfigData::setDefenseColorOverlayFeatureEnabled,
         List.of(
            floating(
               "overlay_opacity",
               "Overlay Opacity",
               "Transparency of the territory defense boxes.",
               0.1F,
               1.0F,
               PotsmodConfigData::getDefenseOverlayOpacity,
               PotsmodConfigData::setDefenseOverlayOpacity
            ),
            integer(
               "border_thickness",
               "Border Thickness",
               "Thickness of territory box borders.",
               1,
               8,
               PotsmodConfigData::getDefenseOverlayBorderThickness,
               PotsmodConfigData::setDefenseOverlayBorderThickness
            ),
            color(
               "color_very_low",
               "Very Low Defense Color",
               "Color for Very Low defense territories.",
               PotsmodConfigData::getDefenseColorVeryLow,
               PotsmodConfigData::setDefenseColorVeryLow
            ),
            color(
               "color_low",
               "Low Defense Color",
               "Color for Low defense territories.",
               PotsmodConfigData::getDefenseColorLow,
               PotsmodConfigData::setDefenseColorLow
            ),
            color(
               "color_medium",
               "Medium Defense Color",
               "Color for Medium defense territories.",
               PotsmodConfigData::getDefenseColorMedium,
               PotsmodConfigData::setDefenseColorMedium
            ),
            color(
               "color_high",
               "High Defense Color",
               "Color for High defense territories.",
               PotsmodConfigData::getDefenseColorHigh,
               PotsmodConfigData::setDefenseColorHigh
            ),
            color(
               "color_very_high",
               "Very High Defense Color",
               "Color for Very High defense territories.",
               PotsmodConfigData::getDefenseColorVeryHigh,
               PotsmodConfigData::setDefenseColorVeryHigh
            ),
            color(
               "color_conns",
               "Connections Color",
               "Color for CONNS highlights.",
               PotsmodConfigData::getHighlightColorConns,
               PotsmodConfigData::setHighlightColorConns
            ),
            color(
               "color_externals",
               "Externals Color",
               "Color for EXTERNALS highlights.",
               PotsmodConfigData::getHighlightColorExternals,
               PotsmodConfigData::setHighlightColorExternals
            )
         )
      );
   }

   private static SettingSection worldMapHudSection(SettingCategory category) {
      return featureSection(
         "world_map_hud",
         "World Map HUD",
         "Keybind-toggled real-time Wynntils map overlay on your HUD.",
         category,
         PotsmodConfigData::isWorldMapHudFeatureEnabled,
         PotsmodConfigData::setWorldMapHudFeatureEnabled,
         List.of(
            keybind(
               "toggle_key",
               "Toggle Key",
               "Key to toggle or peek the map overlay.",
               PotsmodConfigData::getWorldMapHudToggleKey,
               PotsmodConfigSections::setWorldMapHudToggleKey
            ),
            keybind(
               "zoom_in_key",
               "Zoom In Key",
               "Key to zoom in the map overlay.",
               PotsmodConfigData::getWorldMapHudZoomInKey,
               PotsmodConfigSections::setWorldMapHudZoomInKey
            ),
            keybind(
               "zoom_out_key",
               "Zoom Out Key",
               "Key to zoom out the map overlay.",
               PotsmodConfigData::getWorldMapHudZoomOutKey,
               PotsmodConfigSections::setWorldMapHudZoomOutKey
            ),
            integer(
               "hold_threshold",
               "Hold Threshold",
               "Milliseconds to hold toggle key before peek mode activates.",
               50,
               1000,
               PotsmodConfigData::getWorldMapHudHoldThresholdMs,
               PotsmodConfigData::setWorldMapHudHoldThresholdMs
            ),
            floating(
               "pointer_opacity",
               "Pointer Opacity",
               "Transparency of the player pointer on the map overlay.",
               0.05F,
               1.0F,
               PotsmodConfigData::getPointerOpacity,
               PotsmodConfigData::setPointerOpacity
            ),
            floating(
               "terrain_opacity",
               "Terrain Opacity",
               "Transparency of terrain map tiles.",
               0.05F,
               1.0F,
               PotsmodConfigData::getTerrainOpacity,
               PotsmodConfigData::setTerrainOpacity
            ),
            bool(
               "territory_layer",
               "Show territory layer",
               "Draw territory tiles on the small world-map HUD without changing the full territory map.",
               PotsmodConfigData::isHudTerritoriesVisible,
               PotsmodConfigData::setHudTerritoriesVisible
            ),
            floating(
               "border_opacity",
               "Border Opacity",
               "Transparency of the map border frame.",
               0.05F,
               1.0F,
               PotsmodConfigData::getBorderOpacity,
               PotsmodConfigData::setBorderOpacity
            ),
            bool(
               "show_border",
               "Show Border",
               "Whether to render the Wynntils map border frame.",
               PotsmodConfigData::isShowBorder,
               PotsmodConfigData::setShowBorder
            ),
            floating(
               "defense_tint_alpha",
               "Defense Tint Alpha",
               "Transparency of the defense color overlay on the HUD map.",
               0.05F,
               1.0F,
               PotsmodConfigData::getDefenseTintAlpha,
               PotsmodConfigData::setDefenseTintAlpha
            )
         )
      );
   }

   private static void setWorldMapHudToggleKey(PotsmodConfigData data, String keyStr) {
      data.setWorldMapHudToggleKey(keyStr);
      if (FeatureManager.getWorldMapHudFeature() != null) {
         FeatureManager.getWorldMapHudFeature().updateKeys();
      }
   }

   private static void setWorldMapHudZoomInKey(PotsmodConfigData data, String keyStr) {
      data.setWorldMapHudZoomInKey(keyStr);
      if (FeatureManager.getWorldMapHudFeature() != null) {
         FeatureManager.getWorldMapHudFeature().updateKeys();
      }
   }

   private static void setWorldMapHudZoomOutKey(PotsmodConfigData data, String keyStr) {
      data.setWorldMapHudZoomOutKey(keyStr);
      if (FeatureManager.getWorldMapHudFeature() != null) {
         FeatureManager.getWorldMapHudFeature().updateKeys();
      }
   }

   private static SettingSection territoryRouteFlowSection(SettingCategory category) {
      return featureSection(
         "territory_route_flow",
         "Territory Route Flow",
         "Shows animated resource flow on the guild map.",
         category,
         PotsmodConfigData::isTerritoryRouteFlowFeatureEnabled,
         PotsmodConfigData::setTerritoryRouteFlowFeatureEnabled,
         List.of(
            bool(
               "hq_to_territory_enabled",
               "HQ to Territory",
               "Render the route flowing from the headquarters to the hovered territory.",
               PotsmodConfigData::isHqToTerritoryRouteEnabled,
               PotsmodConfigData::setHqToTerritoryRouteEnabled
            ),
            bool(
               "territory_to_hq_enabled",
               "Territory to HQ",
               "Render the route flowing from the hovered territory back to the headquarters.",
               PotsmodConfigData::isTerritoryToHqRouteEnabled,
               PotsmodConfigData::setTerritoryToHqRouteEnabled
            ),
            color(
               "hq_to_territory_color",
               "HQ to Territory Color",
               "Color of the HQ-to-territory route.",
               PotsmodConfigData::getHqToTerritoryLineColor,
               PotsmodConfigData::setHqToTerritoryLineColor
            ),
            color(
               "territory_to_hq_color",
               "Territory to HQ Color",
               "Color of the territory-to-HQ route.",
               PotsmodConfigData::getTerritoryToHqLineColor,
               PotsmodConfigData::setTerritoryToHqLineColor
            ),
            floating(
               "route_width",
               "Line Width",
               "Thickness shared by both routes.",
               0.5F,
               4.0F,
               PotsmodConfigData::getTerritoryRouteLineWidth,
               PotsmodConfigData::setTerritoryRouteLineWidth
            ),
            floating(
               "route_glow",
               "Glow",
               "Bloom strength shared by both routes.",
               0.0F,
               1.0F,
               PotsmodConfigData::getTerritoryRouteGlowStrength,
               PotsmodConfigData::setTerritoryRouteGlowStrength
            ),
            floating(
               "light_length",
               "Light Length",
               "Length of the travelling light streaks.",
               1.0F,
               32.0F,
               PotsmodConfigData::getTerritoryRouteLightLength,
               PotsmodConfigData::setTerritoryRouteLightLength
            ),
            floating(
               "light_spacing",
               "Light Spacing",
               "Distance between travelling light streaks.",
               8.0F,
               80.0F,
               PotsmodConfigData::getTerritoryRouteLightSpacing,
               PotsmodConfigData::setTerritoryRouteLightSpacing
            ),
            floating(
               "light_speed",
               "Light Speed",
               "Travel speed of the resource-flow lights.",
               0.0F,
               100.0F,
               PotsmodConfigData::getTerritoryRouteLightSpeed,
               PotsmodConfigData::setTerritoryRouteLightSpeed
            )
         )
      );
   }

   private static SettingSection consumableLabelsSection(SettingCategory category) {
      return featureSection(
         "consumable_labels",
         "Consumable Labels",
         "Compact crafted-consumable identifiers in inventories.",
         category,
         PotsmodConfigData::isConsuTextFeatureEnabled,
         PotsmodConfigSections::setConsuTextFeatureEnabled,
         List.of(
            choice(
               "texture_category",
               "Texture Category",
               "Model texture pack for consumable item icons.",
               PotsmodConfigData::getConsumableTextureCategory,
               PotsmodConfigSections::setConsumableTextureCategory,
               ConsuTextFeature::textureCategoryOptions,
               ConsuTextFeature::textureCategoryLabel
            ),
            floating("label_scale", "Label Scale", "Overlay text scale.", 0.25F, 2.5F, PotsmodConfigData::getIdScale, PotsmodConfigData::setIdScale),
            integer("label_x_offset", "Label X Offset", "Horizontal label offset.", -16, 16, PotsmodConfigData::getIdXOffset, PotsmodConfigData::setIdXOffset),
            integer("label_y_offset", "Label Y Offset", "Vertical label offset.", -16, 16, PotsmodConfigData::getIdYOffset, PotsmodConfigData::setIdYOffset)
         )
      );
   }

   private static SettingSection warLogWebhookSection(SettingCategory category) {
      return featureSection(
         "war_log_webhook",
         "War Log Webhook",
         "Automatically relay Wynntils tower stats and war team to a Discord webhook.",
         category,
         PotsmodConfigData::isWarLogWebhookEnabled,
         PotsmodConfigData::setWarLogWebhookEnabled,
         List.of(
            string(
               "war_log_webhook_url",
               "Discord Webhook URL",
               "https://discord.com/api/webhooks/... (stored locally only).",
               PotsmodConfigData::getWarLogWebhookUrl,
               PotsmodConfigData::setWarLogWebhookUrl
            ),
            bool(
               "war_log_include_team",
               "Include War Team",
               "Read the war scoreboard to include the team list.",
               PotsmodConfigData::isWarLogIncludeTeam,
               PotsmodConfigData::setWarLogIncludeTeam
            )
         )
      );
   }

   private static SettingSection towerEhpSection(SettingCategory category) {
      return featureSection(
         "tower_ehp",
         "Tower EHP",
         "Replaces tower boss-bar HP with effective HP.",
         category,
         PotsmodConfigData::isWarTowerEhpFeatureEnabled,
         PotsmodConfigData::setWarTowerEhpFeatureEnabled,
         List.of(
            bool(
               "base_hp",
               "Show base HP too",
               "Keep the reported HP next to effective HP.",
               PotsmodConfigData::isTowerShowBaseHp,
               PotsmodConfigData::setTowerShowBaseHp
            ),
            bool(
               "defense",
               "Show defense percent",
               "Keep the original tower defense percentage on the boss bar.",
               PotsmodConfigData::isTowerShowDefensePercent,
               PotsmodConfigData::setTowerShowDefensePercent
            )
         )
      );
   }

   private static SettingSection shoutFilterSection(SettingCategory category) {
      return featureSection(
         "shout_filter",
         "Shout Filter",
         "Modify shouts to be less obstructive.",
         category,
         PotsmodConfigData::isShoutFilterFeatureEnabled,
         PotsmodConfigData::setShoutFilterFeatureEnabled,
         List.of(
            choice(
               "filter_mode",
               "Shout Filter Mode",
               "What to replace shouts with",
               PotsmodConfigData::getShoutFilterMode,
               PotsmodConfigData::setShoutFilterMode,
               ShoutReplacement.class
            )
         )
      );
   }

   private static SettingSection radianceSyncSection(SettingCategory category) {
      return featureSection(
         "radiance_sync",
         "Radiance Sync",
         "Tracks Radiance with Guard Partners in War",
         category,
         PotsmodConfigData::isRadianceSyncEnabled,
         PotsmodConfigData::setRadianceSyncEnabled,
         List.of(
            string(
               "group_key",
               "Group Key",
               "Shared sync group key (shared with party members).",
               PotsmodConfigData::getRadianceSyncGroupKey,
               PotsmodConfigData::setRadianceSyncGroupKey
            ),
            integer(
               "self_aspect_tier",
               "Self Aspect Tier",
               "Your Radiance aspect tier (0 = none, 1-3).",
               0,
               3,
               PotsmodConfigData::getRadianceSyncSelfTier,
               PotsmodConfigData::setRadianceSyncSelfTier
            ),
            bool(
               "require_war",
               "Require War",
               "Only show overlay while in war.",
               PotsmodConfigData::isRadianceSyncRequireWar,
               PotsmodConfigData::setRadianceSyncRequireWar
            ),
            choice(
               "overlay_mode",
               "Overlay Mode",
               "cast = cast prompt mode; status = radiance remaining.",
               PotsmodConfigData::getRadianceSyncOverlayMode,
               PotsmodConfigData::setRadianceSyncOverlayMode,
               RadianceOverlayMode.class
            ),
            string(
               "worker_url",
               "Worker URL",
               "WebSocket worker URL for Radiance sync.",
               PotsmodConfigData::getRadianceSyncWorkerUrl,
               PotsmodConfigData::setRadianceSyncWorkerUrl
            ),
            floating(
               "cast_prompt_seconds",
               "Cast Prompt Seconds",
               "How long the cast prompt stays visible.",
               0.5F,
               10.0F,
               PotsmodConfigData::getRadianceSyncCastPromptSeconds,
               PotsmodConfigData::setRadianceSyncCastPromptSeconds
            ),
            bool(
               "ping_sound",
               "Ping Sound",
               "Play a sound when Radiance is ready.",
               PotsmodConfigData::isRadianceSyncPingEnabled,
               PotsmodConfigData::setRadianceSyncPingEnabled
            ),
            floating(
               "ping_volume",
               "Ping Volume",
               "Volume of the ping sound.",
               0.1F,
               2.0F,
               PotsmodConfigData::getRadianceSyncPingVolume,
               PotsmodConfigData::setRadianceSyncPingVolume
            ),
            floating(
               "ping_pitch",
               "Ping Pitch",
               "Pitch of the ping sound.",
               0.5F,
               2.0F,
               PotsmodConfigData::getRadianceSyncPingPitch,
               PotsmodConfigData::setRadianceSyncPingPitch
            ),
            floating(
               "hud_scale",
               "HUD scale",
               "Size of this overlay relative to its default.",
               0.5F,
               3.0F,
               PotsmodConfigData::getRadianceSyncOverlayScale,
               PotsmodConfigData::setRadianceSyncOverlayScale
            ),
            integer(
               "hud_x",
               "HUD horizontal offset",
               "Position relative to this overlay's anchor.",
               -2000,
               2000,
               PotsmodConfigData::getRadianceSyncOverlayOffsetX,
               PotsmodConfigData::setRadianceSyncOverlayOffsetX
            ),
            integer(
               "hud_y",
               "HUD vertical offset",
               "Position relative to this overlay's anchor.",
               -2000,
               2000,
               PotsmodConfigData::getRadianceSyncOverlayOffsetY,
               PotsmodConfigData::setRadianceSyncOverlayOffsetY
            ),
            button(
               "move_overlay",
               "Move Overlay",
               "Move the sync overlay",
               () -> OverlayManager.openConfig(List.of(FeatureManager.getRadianceSyncFeature().getOverlay())),
               "Open Editor"
            )
         )
      );
   }

   private static SettingSection featureSection(
      String id,
      String title,
      String description,
      SettingCategory category,
      Function<PotsmodConfigData, Boolean> enabledGetter,
      BiConsumer<PotsmodConfigData, Boolean> enabledSetter,
      List<ConfigSetting<?>> settings
   ) {
      return SettingSection.standard(id, title, description, category, enabled(enabledGetter), sectionToggle(enabledSetter), settings);
   }

   private static PotsmodConfigData config() {
      return PotsmodConfig.getData();
   }

   private static Supplier<Boolean> enabled(Function<PotsmodConfigData, Boolean> getter) {
      return () -> getter.apply(config());
   }

   private static Consumer<Boolean> sectionToggle(BiConsumer<PotsmodConfigData, Boolean> setter) {
      return value -> {
         setter.accept(config(), value);
         PotsmodConfig.applyFeatureStates();
      };
   }

   private static StringSetting string(
      String id, String title, String description, Function<PotsmodConfigData, String> getter, BiConsumer<PotsmodConfigData, String> setter
   ) {
      return new StringSetting(id, title, description, () -> getter.apply(config()), persist(setter));
   }

   private static KeybindSetting keybind(
      String id, String title, String description, Function<PotsmodConfigData, String> getter, BiConsumer<PotsmodConfigData, String> setter
   ) {
      return bound(new KeybindSetting(id, title, description, () -> getter.apply(config()), persist(setter)), getter, setter);
   }

   private static IntSetting integer(
      String id, String title, String description, int min, int max, Function<PotsmodConfigData, Integer> getter, BiConsumer<PotsmodConfigData, Integer> setter
   ) {
      return bound(new IntSetting(id, title, description, min, max, () -> getter.apply(config()), persist(setter)), getter, setter);
   }

   private static FloatSetting floating(
      String id, String title, String description, float min, float max, Function<PotsmodConfigData, Float> getter, BiConsumer<PotsmodConfigData, Float> setter
   ) {
      return bound(new FloatSetting(id, title, description, min, max, () -> getter.apply(config()), persist(setter)), getter, setter);
   }

   private static BooleanSetting bool(
      String id, String title, String description, Function<PotsmodConfigData, Boolean> getter, BiConsumer<PotsmodConfigData, Boolean> setter
   ) {
      return bound(new BooleanSetting(id, title, description, () -> getter.apply(config()), persist(setter)), getter, setter);
   }

   private static ColorSetting color(
      String id, String title, String description, Function<PotsmodConfigData, Integer> getter, BiConsumer<PotsmodConfigData, Integer> setter
   ) {
      return bound(new ColorSetting(id, title, description, () -> getter.apply(config()), persist(setter)), getter, setter);
   }

   private static ButtonSetting button(String id, String title, String description, Runnable action, String buttonText) {
      return new ButtonSetting(id, title, description, action, buttonText);
   }

   private static <T extends Enum<T>> ChoiceSetting choice(
      String id, String title, String description, Function<PotsmodConfigData, T> getter, BiConsumer<PotsmodConfigData, T> setter, Class<T> type
   ) {
      Function<String, String> labelResolver = raw -> {
         String lower = raw.toLowerCase(Locale.ROOT).replace('_', ' ');
         return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
      };
      return bound(
         new ChoiceSetting(id, title, description, () -> {
            T value = getter.apply(config());
            return value == null ? ((Enum[])type.getEnumConstants())[0].name() : value.name();
         }, value -> persist(setter).accept(Enum.valueOf(type, value)), Arrays.<Enum>stream(type.getEnumConstants()).map(Enum::name).toList(), labelResolver),
         getter,
         setter
      );
   }

   private static ChoiceSetting choice(
      String id,
      String title,
      String description,
      Function<PotsmodConfigData, String> getter,
      BiConsumer<PotsmodConfigData, String> setter,
      List<String> options,
      Function<String, String> labelResolver
   ) {
      return bound(new ChoiceSetting(id, title, description, () -> getter.apply(config()), persist(setter), options, labelResolver), getter, setter);
   }

   private static ChoiceSetting choice(
      String id,
      String title,
      String description,
      Function<PotsmodConfigData, String> getter,
      BiConsumer<PotsmodConfigData, String> setter,
      Supplier<List<String>> options,
      Function<String, String> labelResolver
   ) {
      return bound(new ChoiceSetting(id, title, description, () -> getter.apply(config()), persist(setter), options, labelResolver), getter, setter);
   }

   private static <T> Consumer<T> persist(BiConsumer<PotsmodConfigData, T> setter) {
      return value -> {
         setter.accept(config(), value);
         PotsmodConfig.save();
      };
   }

   private static void setClickGuiTheme(PotsmodConfigData data, String value) {
      ThemeOption nextTheme = ThemeOption.resolve(value);
      keepCustomTheme(data);
      data.setClickGuiTheme(nextTheme.getKey());
   }

   private static void setConsumableTextureCategory(PotsmodConfigData data, String value) {
      data.setConsumableTextureCategory(ConsuTextFeature.resolveTextureCategory(value));
      ConsuTextFeature.refreshLoadedItemModels();
   }

   private static void setConsuTextFeatureEnabled(PotsmodConfigData data, Boolean value) {
      data.setConsuTextFeatureEnabled(value);
      ConsuTextFeature.refreshLoadedItemModels();
   }

   private static void setCustomGuiBackground(PotsmodConfigData data, Integer value) {
      updateCustomThemeColor(data, PotsmodConfigSections::getVisibleCustomGuiBackground, PotsmodConfigData::setCustomGuiBackground, value);
   }

   private static void setCustomGuiSecondary(PotsmodConfigData data, Integer value) {
      updateCustomThemeColor(data, PotsmodConfigSections::getVisibleCustomGuiSecondary, PotsmodConfigData::setCustomGuiSecondary, value);
   }

   private static void setCustomGuiAccent(PotsmodConfigData data, Integer value) {
      updateCustomThemeColor(data, PotsmodConfigSections::getVisibleCustomGuiAccent, PotsmodConfigData::setCustomGuiAccent, value);
   }

   private static void updateCustomThemeColor(
      PotsmodConfigData data, Function<PotsmodConfigData, Integer> visibleGetter, BiConsumer<PotsmodConfigData, Integer> setter, int value
   ) {
      int normalisedValue = value & 16777215;
      int previousVisibleValue = visibleGetter.apply(data) & 16777215;
      if (PotsmodConfig.getClickGuiThemeOption() != ThemeOption.CUSTOM && normalisedValue != previousVisibleValue) {
         copyThemeToCustom(data, PotsmodConfig.getClickGuiThemeOption().getTheme());
         data.setClickGuiTheme(ThemeOption.CUSTOM.getKey());
      }

      setter.accept(data, normalisedValue);
   }

   private static int getVisibleCustomGuiBackground(PotsmodConfigData data) {
      return PotsmodConfig.getClickGuiThemeOption() == ThemeOption.CUSTOM
         ? data.getCustomGuiBackground() & 16777215
         : PotsmodConfig.getClickGuiThemeOption().getTheme().background() & 16777215;
   }

   private static int getVisibleCustomGuiSecondary(PotsmodConfigData data) {
      return PotsmodConfig.getClickGuiThemeOption() == ThemeOption.CUSTOM
         ? data.getCustomGuiSecondary() & 16777215
         : PotsmodConfig.getClickGuiThemeOption().getTheme().secondary() & 16777215;
   }

   private static int getVisibleCustomGuiAccent(PotsmodConfigData data) {
      return PotsmodConfig.getClickGuiThemeOption() == ThemeOption.CUSTOM
         ? data.getCustomGuiAccent() & 16777215
         : PotsmodConfig.getClickGuiThemeOption().getTheme().accentColor() & 16777215;
   }

   private static void keepCustomTheme(PotsmodConfigData data) {
      data.setCustomGuiBackground(data.getCustomGuiBackground() & 16777215);
      data.setCustomGuiSecondary(data.getCustomGuiSecondary() & 16777215);
      data.setCustomGuiAccent(data.getCustomGuiAccent() & 16777215);
   }

   private static void copyThemeToCustom(PotsmodConfigData data, GuiTheme theme) {
      data.setCustomGuiBackground(theme.background() & 16777215);
      data.setCustomGuiSecondary(theme.secondary() & 16777215);
      data.setCustomGuiAccent(theme.accentColor() & 16777215);
   }

   @Generated
   private PotsmodConfigSections() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }

   @FunctionalInterface
   private interface SectionFactory {
      SettingSection create(SettingCategory var1);
   }
}
