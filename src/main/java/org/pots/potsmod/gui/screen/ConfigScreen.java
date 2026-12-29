package org.pots.potsmod.gui.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.config.PotsmodConfigData;
import org.pots.potsmod.config.choices.SettingCategory;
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
import org.pots.potsmod.gui.component.KeybindChip;
import org.pots.potsmod.gui.theme.FarmGui;
import org.pots.potsmod.managers.FeatureManager;
import org.pots.potsmod.managers.OverlayManager;
import org.pots.potsmod.util.KeyUtil;
import org.pots.potsmod.util.ModSounds;

public class ConfigScreen extends Screen {
   private static final String DEFENSE = "defense_color_overlay";
   private static final List<String> FIRST = List.of("custom_territory_map", "defense_color_overlay", "custom_guild_chat_role", "inventory_calculator");
   private static final List<String> TIER_IDS = List.of("color_very_low", "color_low", "color_medium", "color_high", "color_very_high");
   private static final List<String> TIER_LABELS = List.of("Very low", "Low", "Medium", "High", "Very high");
   private static ConfigScreen.Page savedActivePage = ConfigScreen.Page.ALL;
   private static ConfigScreen.Page savedOriginPage = ConfigScreen.Page.ALL;
   private static int savedOriginIndex = 0;
   private static int savedPage = 0;
   private static String savedDetailId = null;
   private static String savedRawSearch = "";
   private static String savedQuery = "";
   private final Screen parent;
   private final List<ConfigScreen.Entry> catalog = new ArrayList<>();
   private final List<ConfigScreen.RowText> detailText = new ArrayList<>();
   private final List<FarmWidgets.Range> ranges = new ArrayList<>();
   private final long opened = System.nanoTime();
   private final BarnBackdrop backdrop = new BarnBackdrop();
   private final BarnCompanion barn = new BarnCompanion();
   private final LinkedDiscordBadge linkedDiscordBadge = new LinkedDiscordBadge();
   private FarmLayout layout;
   private FarmWidgets.Input searchBox;
   private String rawSearch = "";
   private String query = "";
   private ConfigScreen.Page activePage = ConfigScreen.Page.ALL;
   private ConfigScreen.Page originPage = ConfigScreen.Page.ALL;
   private int originIndex;
   private int page;
   private int pages;
   private SettingSection detail;
   private KeybindSetting binding;
   private String bindingLabel;
   private ConfigScreen.DefenseDisplay defenseDisplay;
   private boolean refresh;
   private boolean retainSearchFocus;
   private boolean eatSearchSlash;
   private final List<ConfigScreen.NumberReadout> values = new ArrayList<>();
   private int mouseX;
   private int mouseY;

   public ConfigScreen(Screen parent) {
      super(Component.literal("Potsmod"));
      this.parent = parent;

      for (SettingCategory category : SettingCategory.values()) {
         for (SettingSection section : PotsmodConfig.getSections(category)) {
            String title = title(section);
            String subtitle = subtitle(section);
            StringBuilder terms = new StringBuilder(title)
               .append(' ')
               .append(subtitle)
               .append(' ')
               .append(section.title())
               .append(' ')
               .append(section.description());

            for (ConfigSetting<?> setting : section.settings()) {
               terms.append(' ').append(setting.getTitle()).append(' ').append(setting.getDescription());
            }

            this.catalog.add(new ConfigScreen.Entry(section, title, subtitle, terms.toString().toLowerCase(Locale.ROOT)));
         }
      }

      this.catalog.sort(Comparator.comparingInt(e -> {
         int order = FIRST.indexOf(e.section().id());
         return order < 0 ? FIRST.size() : order;
      }));

      // Restore PotsGUI session state (selected tab/page, detail section, and search query)
      this.activePage = savedActivePage != null ? savedActivePage : ConfigScreen.Page.ALL;
      this.originPage = savedOriginPage != null ? savedOriginPage : ConfigScreen.Page.ALL;
      this.originIndex = Math.max(0, savedOriginIndex);
      this.page = Math.max(0, savedPage);
      this.rawSearch = savedRawSearch != null ? savedRawSearch : "";
      this.query = savedQuery != null ? savedQuery : "";
      if (savedDetailId != null) {
         for (ConfigScreen.Entry entry : this.catalog) {
            if (savedDetailId.equals(entry.section().id())) {
               this.detail = entry.section();
               break;
            }
         }
      }
   }

   private void saveUiState() {
      savedActivePage = this.activePage;
      savedOriginPage = this.originPage;
      savedOriginIndex = this.originIndex;
      savedPage = this.page;
      savedDetailId = this.detail != null ? this.detail.id() : null;
      savedRawSearch = this.rawSearch;
      savedQuery = this.query;
   }

   protected void init() {
      this.rebuild(this.retainSearchFocus || this.searchBox != null && this.searchBox.isFocused());
   }

   private void rebuild(boolean keepFocus) {
      int searchCursor = keepFocus && this.searchBox != null ? this.searchBox.getCursorPosition() : this.rawSearch.length();
      this.finishDrags();
      this.setDragging(false);
      this.clearFocus();
      this.clearWidgets();
      this.detailText.clear();
      this.values.clear();
      this.ranges.clear();
      this.defenseDisplay = null;
      this.layout = FarmLayout.fit(this.width, this.height, this.detail == null && this.activePage == ConfigScreen.Page.ALL && this.query.isEmpty());
      this.buildSidebar();
      this.buildHeader();
      if (this.detail == null) {
         this.buildOverview();
      } else {
         this.buildDetail();
      }

      if (keepFocus) {
         this.setFocused(this.searchBox);
         this.searchBox.moveCursorTo(Math.min(searchCursor, this.rawSearch.length()), false);
      }

      this.refresh = false;
      this.retainSearchFocus = false;
      this.saveUiState();
   }

   private void requestRefresh() {
      this.refresh = true;
   }

   private void buildSidebar() {
      FarmLayout.Rect b = this.layout.sidebar();
      int mark = this.layout.labelledSidebar() ? (b.w() < 104 ? 26 : 32) : 22;
      int markX = this.layout.labelledSidebar() ? b.x() + 10 : b.x() + (b.w() - mark) / 2;
      int markY = b.y() + Math.max(2, (this.layout.logoHeight() - mark) / 2);
      this.addRenderableWidget(new FarmWidgets.Action(new FarmLayout.Rect(markX, markY, mark, mark), "Potsmod logo", ModSounds::playMeow, (g, a) -> {
         if (a.isHoveredOrFocused()) {
            FarmGui.inset(g, markX, markY, mark, mark, -12500169, -1655433);
         }

         FarmGui.sprite(g, FarmGui.Icon.POTATO, markX, markY, mark);
      }).help("Meow!"));

      for (ConfigScreen.Page item : ConfigScreen.Page.values()) {
         FarmLayout.Rect r = this.layout.nav(item.ordinal());
         this.addRenderableWidget(new FarmWidgets.Action(r, item.label, () -> this.openPage(item), (g, a) -> {
            boolean selected = item == this.activePage;
            boolean focus = a.isHoveredOrFocused();
            if (selected || focus) {
               FarmGui.inset(g, r.x(), r.y(), r.w(), r.h(), -12500169, focus ? -1655433 : -7966630);
            }

            if (selected) {
               FarmGui.leafTag(g, r.x(), r.y(), r.h());
            }

            int size = Math.min(20, Math.min(r.h() - 3, r.w() - 3));
            int ix = this.layout.labelledSidebar() ? r.x() + 6 : r.x() + (r.w() - size) / 2;
            FarmGui.sprite(g, item.icon, ix, r.cy() - size / 2, size);
            if (this.layout.labelledSidebar()) {
               int tx = ix + size + 8;
               FarmGui.text(g, this.font, item.label, tx, r.cy() - 9 / 2 + 1, r.right() - tx - 3, !selected && !focus ? -4916 : -1655433);
            }
         }).help(this.layout.labelledSidebar() ? null : item.label));
      }

      int fy = this.layout.footer().cy() - 9;
      int inset = this.layout.labelledSidebar() ? 5 : 2;
      this.addRenderableWidget(
         FarmWidgets.chip(
               this.font,
               new FarmLayout.Rect(b.x() + inset, fy, b.w() - 2 * inset, 18),
               this.layout.labelledSidebar() ? (this.detail == null ? "ESC · Close" : "ESC · Back") : "Esc",
               this::back
            )
            .help(this.detail == null ? "Close Potsmod" : "Back to the settings list")
      );
   }

   private void buildHeader() {
      FarmLayout.Rect h = this.layout.header();
      if (this.detail != null) {
         this.addRenderableWidget(FarmWidgets.icon(new FarmLayout.Rect(h.x() + 8, h.cy() - 9, 20, 18), FarmGui.Icon.PREV, "Back to settings", this::back));
      }

      this.searchBox = (FarmWidgets.Input)this.addRenderableWidget(
         new FarmWidgets.Input(this.font, this.layout.search(), "Find a setting", "Find a setting", true)
      );
      this.searchBox.setMaxLength(100);
      this.searchBox.setValue(this.rawSearch);
      this.searchBox.setResponder(value -> {
         this.rawSearch = value;
         String cleaned = value.strip().toLowerCase(Locale.ROOT);
         if (!cleaned.equals(this.query)) {
            this.query = cleaned;
            if (!cleaned.isEmpty()) {
               this.detail = null;
               this.activePage = ConfigScreen.Page.ALL;
            }

            this.page = 0;
            this.retainSearchFocus = true;
            this.requestRefresh();
         }
      });
   }

   private static String title(SettingSection section) {
      String var1 = section.id();

      return switch (var1) {
         case "custom_territory_map" -> "Custom territory map";
         case "defense_color_overlay" -> "Defense color overlay";
         case "custom_guild_chat_role" -> "Guild chat roles";
         case "inventory_calculator" -> "Inventory calculator";
         default -> section.title();
      };
   }

   private static String subtitle(SettingSection section) {
      String var1 = section.id();

      return switch (var1) {
         case "custom_territory_map" -> "Use the Potsmod map.";
         case "defense_color_overlay" -> "Style defense tiers and links.";
         case "custom_guild_chat_role" -> "Show guild chat ranks.";
         case "inventory_calculator" -> "Calculate inside your inventory.";
         default -> section.description();
      };
   }

   private void buildOverview() {
      FarmLayout.Rect b = this.layout.body();
      List<ConfigScreen.Entry> visible = this.catalog
         .stream()
         .filter(e -> this.activePage.category == null || e.section().category() == this.activePage.category)
         .filter(e -> this.query.isEmpty() || e.searchText().contains(this.query))
         .toList();
      int rowHeight = b.h() >= 155 ? 37 : 29;
      int perPage = FarmLayout.perPage(b.h(), rowHeight);
      if (this.query.isEmpty() && this.activePage == ConfigScreen.Page.ALL && this.layout.banner().h() > 0) {
         perPage = Math.min(perPage, FIRST.size());
      }

      this.pages = FarmLayout.pages(visible.size(), perPage);
      this.page = Math.clamp((long)this.page, 0, this.pages - 1);
      int start = this.page * perPage;
      int count = Math.min(perPage, visible.size() - start);
      if (this.activePage == ConfigScreen.Page.ALL && this.query.isEmpty() && this.layout.banner().h() > 0 && count > 0) {
         rowHeight = Math.min(50, Math.max(rowHeight, b.h() / perPage));
      }

      for (int i = 0; i < count; i++) {
         ConfigScreen.Entry item = visible.get(i + start);
         SettingSection section = item.section();
         FarmLayout.Rect row = new FarmLayout.Rect(b.x() + 1, b.y() + i * rowHeight, b.w() - 2, rowHeight);
         boolean drillDown = !section.settings().isEmpty();
         boolean hasToggle = section.hasToggle() || "custom_territory_map".equals(section.id());
         boolean remoteLocked = "remote_control".equals(section.id()) && !org.pots.potsmod.managers.BackendManager.isRemoteControlAllowed();
         boolean potsOnlyLocked = remoteLocked || ("guild_webhooks".equals(section.id()) && !org.pots.potsmod.managers.BackendManager.isGuildMember());
         String lockedSubtitle = remoteLocked ? "Owner approval required" : "PotatoSigmas [pots] members only";
         int titleRight = drillDown ? row.right() - 28 : row.right() - 8;
         int toggleX = titleRight - 49;
         int hitRight = hasToggle ? toggleX - 2 : row.right();
         FarmLayout.Rect label = new FarmLayout.Rect(row.x(), row.y(), hitRight - row.x(), row.h());
         FarmWidgets.Action var10001 = new FarmWidgets.Action(label, item.title(), () -> {
            if (potsOnlyLocked) {
               return;
            }
            if (drillDown) {
               this.openDetail(section);
            } else if (hasToggle) {
               this.toggleSection(section);
            }
         }, (g, a) -> {
            boolean hi = !potsOnlyLocked && (a.isHoveredOrFocused() || drillDown && row.contains((double)this.mouseX, (double)this.mouseY) && this.mouseX >= titleRight);
            this.paintRow(g, row, hi);
            int left = row.x() + 12;
            if (row.w() >= 310) {
               int number = this.catalog.indexOf(item) + 1;
               String code = number < 10 ? "0" + number : Integer.toString(number);
               FarmGui.text(g, this.font, code, left, row.cy() - 3, 21, -4870748);
               g.fill(left + 17, row.cy() - 6, left + 18, row.cy() + 7, -11975350);
               left += 25;
            }

            int y = row.cy() - 10;
            int titleColor = potsOnlyLocked ? -8355712 : (hi ? -1655433 : -4916);
            int subColor = potsOnlyLocked ? -10066330 : -3095628;
            FarmGui.heading(g, this.font, item.title(), left, y, label.right() - 6 - left, 1.14F, titleColor);
            FarmGui.text(g, this.font, potsOnlyLocked ? lockedSubtitle : item.subtitle(), left, y + 13, label.right() - 6 - left, subColor);
         });
         String sectionId = section.id();

         this.addRenderableWidget(var10001.help(switch (sectionId) {
            case "custom_territory_map" -> "Choose between the Potsmod and Wynntils territory maps.";
            case "defense_color_overlay" -> "Show defense tiers and supply links on the guild map.";
            default -> item.subtitle();
         }));
         if (drillDown) {
            FarmLayout.Rect arrow = new FarmLayout.Rect(titleRight, row.y(), row.right() - titleRight, row.h());
            this.addRenderableWidget(new FarmWidgets.Action(arrow, "Open " + item.title(), () -> { if (!potsOnlyLocked) this.openDetail(section); }, (g, a) -> {
               if (a.isFocused()) {
                  FarmGui.inset(g, arrow.x() + 4, arrow.cy() - 9, 18, 18, -12500169, -1655433);
               }

               FarmGui.sprite(g, FarmGui.Icon.NEXT, arrow.x() + 5, arrow.cy() - 7, 14);
            }));
         }

         if (hasToggle) {
            this.toggle(
               new FarmLayout.Rect(toggleX, row.cy() - 10, 42, 20),
               item.title(),
               () -> !potsOnlyLocked && this.sectionOn(section),
               () -> {
                  if (!potsOnlyLocked) {
                     this.toggleSection(section);
                  }
               },
               potsOnlyLocked ? lockedSubtitle : item.subtitle()
            );
         }
      }

      if (count == 0) {
         this.detailText.add(new ConfigScreen.RowText("No settings match", "Try a shorter search or another category.", b));
      }

      this.buildPageButtons();
   }

   private void paintRow(GuiGraphics g, FarmLayout.Rect r, boolean hover) {
      if (hover) {
         g.fill(r.x(), r.y(), r.right(), r.bottom(), -13354961);
         g.fill(r.x(), r.y() + 2, r.x() + 2, r.bottom() - 2, -1655433);
      }

      FarmGui.divider(g, r.x() + 12, r.bottom() - 1, r.w() - 24);
   }

   private void openPage(ConfigScreen.Page target) {
      switch (target) {
         case HUD:
            OverlayManager.openConfig();
            break;
         case IGNORE:
            this.minecraft.setScreen(new IgnoreManagerScreen(this, FeatureManager.getIgnoreFeature()));
            break;
         case BINDS:
            this.minecraft.setScreen(new BindsManagerScreen(this));
            break;
         default:
            this.activePage = target;
            this.detail = null;
            this.page = 0;
            this.rawSearch = this.query = "";
            this.requestRefresh();
      }
   }

   private void openDetail(SettingSection section) {
      if ("remote_control".equals(section.id()) && !org.pots.potsmod.managers.BackendManager.isRemoteControlAllowed()) return;
      this.originPage = this.activePage;
      this.originIndex = this.page;
      this.activePage = ConfigScreen.Page.forCategory(section.category());
      this.detail = section;
      this.page = 0;
      this.requestRefresh();
   }

   private static BooleanSetting mapToggle(SettingSection section) {
      for (ConfigSetting<?> setting : section.settings()) {
         if ("enabled".equals(setting.getId()) && setting instanceof BooleanSetting) {
            return (BooleanSetting)setting;
         }
      }

      return null;
   }

   private boolean sectionOn(SettingSection section) {
      if (section.hasToggle()) {
         return section.isEnabled();
      } else {
         BooleanSetting map = mapToggle(section);
         return map != null && Boolean.TRUE.equals(map.get());
      }
   }

   private void toggleSection(SettingSection section) {
      if ("remote_control".equals(section.id()) && !org.pots.potsmod.managers.BackendManager.isRemoteControlAllowed()) return;
      if (section.hasToggle()) {
         section.setEnabled(!section.isEnabled());
         PotsmodConfig.applyFeatureStates();
         PotsmodConfig.save();
      } else {
         BooleanSetting map = mapToggle(section);
         if (map != null) {
            map.set(Boolean.valueOf(!Boolean.TRUE.equals(map.get())));
         }
      }
   }

   private void toggle(FarmLayout.Rect r, String title, BooleanSupplier on, Runnable set, String help) {
      this.addRenderableWidget(new FarmWidgets.Action(r, title + ": " + (on.getAsBoolean() ? "on" : "off"), set, (g, a) -> {
         boolean state = on.getAsBoolean();
         String current = a.getMessage().getString();
         boolean describedAsOn = current.endsWith(": on");
         if (state != describedAsOn) {
            a.setMessage(Component.literal(title + ": " + (state ? "on" : "off")));
         }

         FarmGui.toggle(g, r.x() + (r.w() - 35) / 2, r.cy() - 7, state, a.isHoveredOrFocused());
      }).help(help));
   }

   private void buildDetail() {
      FarmLayout.Rect b = this.layout.body();
      boolean structuredDefense = "defense_color_overlay".equals(this.detail.id()) && this.detail.settings().size() == 9 && this.layout.wideDefense();
      int introH = Math.clamp((long)(b.h() / 5), 28, 57);
      if (this.detail.hasToggle()) {
         this.toggle(
            new FarmLayout.Rect(b.right() - 53, b.y() + (introH - 20) / 2, 42, 20),
            title(this.detail),
            () -> this.detail != null && this.detail.isEnabled(),
            () -> this.toggleSection(this.detail),
            subtitle(this.detail)
         );
      }

      if (structuredDefense) {
         this.buildDefense(b, introH);
      } else {
         int rh = b.h() >= 230 ? 34 : 29;
         int perPage = FarmLayout.perPage(b.h() - introH, rh);
         List<ConfigSetting<?>> all = this.detail.settings();
         this.pages = FarmLayout.pages(all.size(), perPage);
         this.page = Math.clamp((long)this.page, 0, this.pages - 1);
         int start = this.page * perPage;
         int end = Math.min(start + perPage, all.size());

         for (int i = start; i < end; i++) {
            ConfigSetting<?> setting = all.get(i);
            FarmLayout.Rect row = new FarmLayout.Rect(b.x() + 10, b.y() + introH + (i - start) * rh, b.w() - 20, rh);
            this.buildRow(row, setting);
         }
      }

      this.buildPageButtons();
   }

   private void buildRow(FarmLayout.Rect row, ConfigSetting<?> setting) {
      int right = row.right() - 1;
      int cy = row.cy();
      int controlW = Math.min(127, Math.max(72, row.w() * 2 / 5));
      String title = setting.getTitle();
      String help = setting.getDescription();
      int l = right - controlW;
      int labelRoom = l - row.x() - 7;
      if (setting instanceof BooleanSetting bool) {
         this.toggle(
            new FarmLayout.Rect(right - 43, cy - 10, 42, 20),
            title,
            () -> Boolean.TRUE.equals(bool.get()),
            () -> bool.set(Boolean.valueOf(!Boolean.TRUE.equals(bool.get()))),
            help
         );
         labelRoom = row.w() - 51;
      } else {
         label51: {
            if (setting instanceof ChoiceSetting own && "chibi_self".equals(own.getId()) && !"legacy".equals(own.get())) {
               this.toggle(
                  new FarmLayout.Rect(right - 43, cy - 10, 42, 20),
                  title,
                  () -> "shared".equals(own.get()),
                  () -> own.set("shared".equals(own.get()) ? "off" : "shared"),
                  help
               );
               labelRoom = row.w() - 51;
               break label51;
            }

            if (setting instanceof FloatSetting f) {
               this.addRange(l, right, cy, f);
            } else if (setting instanceof IntSetting integer) {
               if (integer.getMax() - integer.getMin() <= 10) {
                  this.addStepper(l, right, cy, integer);
               } else {
                  this.addRange(l, right, cy, integer);
               }
            } else if (setting instanceof ColorSetting c) {
               this.addColor(new FarmLayout.Rect(right - 38, cy - 10, 38, 20), c, title);
               labelRoom = row.w() - 45;
            } else if (setting instanceof StringSetting input) {
               FarmWidgets.Input field = (FarmWidgets.Input)this.addRenderableWidget(
                  new FarmWidgets.Input(this.font, new FarmLayout.Rect(l, cy - 10, controlW, 20), title, title, false)
               );
               field.setMaxLength(input.getMaxLength());
               field.setValue(input.format());
               field.setResponder(input::tryParseAndSet);
               if (help != null && !help.isBlank()) {
                  field.setTooltip(Tooltip.create(Component.literal(help)));
               }
            } else if (setting instanceof ChoiceSetting choice) {
               FarmLayout.Rect r = new FarmLayout.Rect(l, cy - 10, controlW, 20);
               this.addRenderableWidget(
                  new FarmWidgets.Action(r, title + ": " + choice.format(), () -> this.minecraft.setScreen(new FarmValueScreen(this, choice)), (g, a) -> {
                     this.chipFill(g, r, a.isHoveredOrFocused());
                     FarmGui.text(g, this.font, choice.format(), r.x() + 6, r.cy() - 9 / 2 + 1, r.w() - 24, -4916);
                     FarmGui.sprite(g, FarmGui.Icon.NEXT, r.right() - 18, r.cy() - 8, 16);
                  }).help(help)
               );
            } else if (setting instanceof ButtonSetting go) {
               if (go.getAction() != null) {
                  this.addRenderableWidget(
                     FarmWidgets.chip(
                           this.font, new FarmLayout.Rect(l, cy - 10, controlW, 20), go.getButtonText() == null ? "Open" : go.getButtonText(), go.getAction()
                        )
                        .help(help)
                  );
               }
            } else if (setting instanceof KeybindSetting key) {
               FarmLayout.Rect r = new FarmLayout.Rect(l, cy - 10, controlW, 20);
               this.addRenderableWidget(new FarmWidgets.Action(r, title + ": " + KeyUtil.getDisplayName(key.get()), () -> {
                  this.binding = key;
                  this.bindingLabel = title;
               }, (g, a) -> {
                  boolean listening = this.binding == key;
                  String value = listening ? "Press a key" : KeyUtil.getDisplayName(key.get());
                  String narrated = title + ": " + value;
                  if (!narrated.equals(a.getMessage().getString())) {
                     a.setMessage(Component.literal(narrated));
                  }

                  this.chipFill(g, r, listening || a.isHoveredOrFocused());
                  FarmGui.centered(g, this.font, value, r.x() + 4, r.y(), r.w() - 8, r.h(), -4916);
               }).help(help + " Backspace or right-click clears the keybind. Esc cancels."));
            }
         }
      }

      this.detailText.add(new ConfigScreen.RowText(title, help, new FarmLayout.Rect(row.x() + 4, row.y(), labelRoom, row.h())));
   }

   private void chipFill(GuiGraphics g, FarmLayout.Rect r, boolean hi) {
      FarmGui.inset(g, r.x(), r.y(), r.w(), r.h(), hi ? -12500169 : -14934494, hi ? -1655433 : -7966630);
   }

   private void addColor(FarmLayout.Rect r, ColorSetting c, String label) {
      this.addRenderableWidget(
         new FarmWidgets.Action(
               r,
               "Edit " + label,
               () -> this.minecraft.setScreen(new FarmValueScreen(this, c)),
               (g, a) -> FarmGui.swatch(g, r.x(), r.y(), r.w(), r.h(), c.get(), a.isHoveredOrFocused())
            )
            .help(c.getDescription())
      );
   }

   private void addRange(int left, int right, int cy, ConfigSetting<?> setting) {
      FarmLayout.Rect number = new FarmLayout.Rect(right - 42, cy - 9, 42, 18);
      FarmLayout.Rect track = new FarmLayout.Rect(left, cy - 9, right - left - 48, 18);
      FarmWidgets.Range range = setting instanceof FloatSetting f
         ? new FarmWidgets.Range(this.font, track, number, f)
         : new FarmWidgets.Range(this.font, track, number, (IntSetting)setting);
      this.ranges.add((FarmWidgets.Range)this.addRenderableWidget(range));
   }

   private void addStepper(int left, int right, int cy, IntSetting integer) {
      int x = Math.max(left, right - 95);
      String unit = "border_thickness".equals(integer.getId()) ? " px" : "";
      this.addRenderableWidget(
         FarmWidgets.chip(this.font, new FarmLayout.Rect(x, cy - 10, 20, 20), "−", () -> step(integer, -1)).help("Decrease " + integer.getTitle())
      );
      this.addRenderableWidget(
         FarmWidgets.chip(this.font, new FarmLayout.Rect(right - 20, cy - 10, 20, 20), "+", () -> step(integer, 1)).help("Increase " + integer.getTitle())
      );
      this.values.add(new ConfigScreen.NumberReadout(x + 21, cy - 9, right - x - 42, integer::get, unit));
   }

   private static void step(IntSetting integer, int by) {
      int now = integer.get();
      int next = Math.clamp((long)(now + by), integer.getMin(), integer.getMax());
      if (now != next) {
         integer.set(Integer.valueOf(next));
      }
   }

   private void buildDefense(FarmLayout.Rect b, int intro) {
      this.pages = 1;
      this.page = 0;
      FloatSetting opacity = this.setting("overlay_opacity", FloatSetting.class);
      IntSetting border = this.setting("border_thickness", IntSetting.class);
      int right = b.right() - 13;
      int left = b.x() + 14;
      int controlsX = b.x() + Math.max(108, b.w() * 43 / 100);
      int trackRow = Math.clamp((long)(b.h() / 8), 24, 37);
      int opacityY = b.y() + intro + trackRow / 2;
      int borderY = opacityY + trackRow;
      this.addRange(controlsX, right, opacityY, opacity);
      this.addStepper(controlsX, right, borderY, border);
      int tierY = borderY + trackRow / 2 + 11;
      int swY = tierY + 15;
      int sh = Math.clamp((long)(b.h() / 10), 15, 25);
      int gap = 4;
      int sw = (right - left - 4 * gap) / 5;

      for (int i = 0; i < TIER_IDS.size(); i++) {
         ColorSetting c = this.setting(TIER_IDS.get(i), ColorSetting.class);
         String label = TIER_LABELS.get(i);
         FarmLayout.Rect r = new FarmLayout.Rect(left + i * (sw + gap), swY, sw, sh + 14);
         this.addRenderableWidget(
            new FarmWidgets.Action(r, "Edit " + label + " defense color", () -> this.minecraft.setScreen(new FarmValueScreen(this, c)), (g, a) -> {
               FarmGui.swatch(g, r.x(), r.y(), r.w(), sh, c.get(), a.isHoveredOrFocused());
               FarmGui.centered(g, this.font, label, r.x(), r.y() + sh + 2, r.w(), 12, a.isHoveredOrFocused() ? -1655433 : -4916);
            }).help(c.getDescription())
         );
      }

      int highlightsY = b.bottom() - Math.clamp((long)(b.h() / 12), 12, 24);
      int centerX = b.x() + b.w() / 2;
      int midGap = Math.max(66, (right - centerX) / 2);
      List<ConfigScreen.Swatch> highlights = List.of(
         new ConfigScreen.Swatch(this.setting("color_conns", ColorSetting.class), "Connections", centerX - 10, highlightsY),
         new ConfigScreen.Swatch(this.setting("color_externals", ColorSetting.class), "Externals", centerX + midGap, highlightsY)
      );

      for (int i = 0; i < highlights.size(); i++) {
         ConfigScreen.Swatch s = highlights.get(i);
         int end = i + 1 < highlights.size() ? highlights.get(i + 1).x() - 5 : right;
         FarmLayout.Rect r = new FarmLayout.Rect(s.x(), s.cy() - 10, end - s.x(), 20);
         this.addRenderableWidget(
            new FarmWidgets.Action(r, "Edit " + s.label() + " color", () -> this.minecraft.setScreen(new FarmValueScreen(this, s.setting())), (g, a) -> {
               FarmGui.swatch(g, r.x(), r.y(), 20, r.h(), s.setting().get(), a.isHoveredOrFocused());
               FarmGui.text(g, this.font, s.label(), r.x() + 25, r.cy() - 9 / 2 + 1, r.w() - 26, a.isHoveredOrFocused() ? -1655433 : -4916);
            }).help(s.setting().getDescription())
         );
      }

      this.defenseDisplay = new ConfigScreen.DefenseDisplay(tierY, highlightsY, highlights.getFirst().x() - 7, opacityY, borderY);
   }

   private <T extends ConfigSetting<?>> T setting(String id, Class<T> type) {
      return this.detail
         .settings()
         .stream()
         .filter(c -> id.equals(c.getId()))
         .filter(type::isInstance)
         .map(type::cast)
         .findFirst()
         .orElseThrow(() -> new IllegalStateException("Missing setting " + id));
   }

   private void resetDefenseColors() {
      SettingSection local = this.detail;
      this.minecraft.setScreen(new ConfirmScreen(approved -> {
         if (approved && this.detail == local && "defense_color_overlay".equals(local.id())) {
            PotsmodConfigData d = PotsmodConfig.getData();
            PotsmodConfigData defaults = new PotsmodConfigData();
            d.setDefenseColorVeryLow(defaults.getDefenseColorVeryLow());
            d.setDefenseColorLow(defaults.getDefenseColorLow());
            d.setDefenseColorMedium(defaults.getDefenseColorMedium());
            d.setDefenseColorHigh(defaults.getDefenseColorHigh());
            d.setDefenseColorVeryHigh(defaults.getDefenseColorVeryHigh());
            d.setHighlightColorConns(defaults.getHighlightColorConns());
            d.setHighlightColorExternals(defaults.getHighlightColorExternals());
            PotsmodConfig.save();
         }

         this.minecraft.setScreen(this);
      }, Component.literal("Reset defense colors?"), Component.literal("This resets only the defense tier and map highlight colors.")));
   }

   private void buildPageButtons() {
      FarmLayout.Rect f = this.layout.footer();
      int y = f.cy() - 10;
      if (this.pages > 1) {
         FarmWidgets.Action a = (FarmWidgets.Action)this.addRenderableWidget(
            FarmWidgets.icon(new FarmLayout.Rect(f.right() - 53, y, 20, 20), FarmGui.Icon.PREV, "Previous page", () -> this.changePage(-1))
         );
         FarmWidgets.Action b = (FarmWidgets.Action)this.addRenderableWidget(
            FarmWidgets.icon(new FarmLayout.Rect(f.right() - 28, y, 20, 20), FarmGui.Icon.NEXT, "Next page", () -> this.changePage(1))
         );
         a.active = this.page > 0;
         b.active = this.page + 1 < this.pages;
      }

      if (this.detail != null && "defense_color_overlay".equals(this.detail.id())) {
         int x = this.pages > 1 ? f.right() - 179 : f.right() - 102;
         this.addRenderableWidget(FarmWidgets.chip(this.font, new FarmLayout.Rect(x, y, 94, 20), "Reset colors", this::resetDefenseColors));
      }
   }

   public void render(GuiGraphics g, int mx, int my, float delta) {
      if (this.refresh) {
         this.rebuild(this.retainSearchFocus);
      }

      this.mouseX = mx;
      this.mouseY = my;
      FarmLayout.Rect f = this.layout.window();
      FarmLayout.Rect rail = this.layout.sidebar();
      FarmLayout.Rect art = this.layout.banner();
      FarmLayout.Rect h = this.layout.header();
      FarmLayout.Rect b = this.layout.body();
      FarmLayout.Rect footer = this.layout.footer();
      float elapsed = (float)(System.nanoTime() - this.opened) / 1000000.0F;
      int dim = (int)(182.0F * Math.clamp(elapsed / (float)Math.max(100, PotsmodConfig.getData().getAnimationTime()), 0.0F, 1.0F));
      g.fill(0, 0, this.width, this.height, dim << 24 | 1183507);
      int alpha = Math.round(215.0F + 40.0F * Math.clamp(PotsmodConfig.getData().getGuiOpacity(), 0.0F, 1.0F));
      FarmGui.frame(g, f.x(), f.y(), f.w(), f.h(), alpha << 24 | 2434089);
      g.fill(rail.x(), rail.y(), rail.right(), rail.bottom(), -14272722);
      FarmGui.binding(g, rail.right() - 2, rail.y(), rail.h());
      int coverSpace = this.layout.footer().y() - this.layout.nav(ConfigScreen.Page.BINDS.ordinal()).bottom();
      if (coverSpace >= 22) {
         this.linkedDiscordBadge.render(g, this.font, rail.x()+4, this.layout.footer().y()-21, rail.w()-8);
      }

      FarmGui.divider(g, rail.x() + 9, rail.y() + this.layout.logoHeight(), rail.w() - 18);
      if (this.layout.labelledSidebar()) {
         int brandX = rail.x() + (rail.w() < 104 ? 38 : 48);
         int brandY = rail.y() + Math.max(6, this.layout.logoHeight() / 2 - 9);
         FarmGui.heading(g, this.font, "Potsmod", brandX, brandY, rail.right() - brandX - 4, rail.w() >= 104 ? 1.26F : 1.0F, -4916);
         if (rail.w() >= 99) {
            FarmGui.heading(g, this.font, "FIELD NOTES", brandX, brandY + 13, rail.right() - brandX - 4, 0.72F, -1655433);
         }

         if (this.layout.toolsGap() >= 18) {
            int toolsY = this.layout.nav(ConfigScreen.Page.HUD.ordinal()).y() - this.layout.toolsGap() + 5;
            FarmGui.text(g, this.font, "Tools", rail.x() + 12, toolsY, 34, -4870748);
            FarmGui.divider(g, rail.x() + 46, toolsY + 4, rail.w() - 57);
         }
      }

      FarmGui.divider(g, rail.x() + 9, footer.y(), rail.w() - 18);
      if (art.h() > 0) {
         PotsmodConfigData farm = PotsmodConfig.getData();
         BarnClimate.Sky sky = this.backdrop.render(g, art, farm.isBarnDayNight(), farm.isBarnWeather(), farm.isBarnChibiReducedMotion());
         this.barn
            .render(
               g, this.font, art, farm.isBarnChibiEnabled(), farm.isBarnChibiReducedMotion(), farm.isBarnChibiSpeech(), farm.isBarnProps(), sky.landColor()
            );
         this.backdrop.rain(g, art, sky);
         FarmGui.divider(g, art.x(), art.bottom() - 2, art.w());
      }

      g.fill(h.x(), h.y(), h.right(), h.bottom(), -13553353);
      FarmGui.divider(g, h.x(), h.bottom() - 1, h.w());
      int tx = h.x() + (this.detail == null ? 13 : 35);
      int titleWidth = this.layout.search().x() - tx - 6;
      String heading = this.detail == null ? (this.query.isEmpty() ? this.activePage.label : "Search results") : this.activePage.label + " settings";
      if (h.h() >= 36 && titleWidth >= 105) {
         FarmGui.heading(g, this.font, "POTATO SIGMAS  /  FIELD GUIDE", tx, h.y() + 5, titleWidth, 0.78F, -1655433);
         FarmGui.heading(g, this.font, heading, tx, h.y() + 18, titleWidth, 1.32F, -4916);
      } else {
         FarmGui.heading(g, this.font, heading, tx, h.cy() - 5, titleWidth, 1.06F, -4916);
      }

      if (this.detail != null) {
         this.drawDetail(g);
      }

      for (ConfigScreen.RowText row : this.detailText) {
         FarmLayout.Rect r = row.bounds();
         int y = r.cy() - 10;
         FarmGui.text(g, this.font, row.title(), r.x(), y, r.w(), -4916);
         FarmGui.text(g, this.font, row.subtitle(), r.x(), y + 12, r.w(), -3095628);
      }

      for (ConfigScreen.NumberReadout v : this.values) {
         FarmGui.centered(g, this.font, v.current().getAsInt() + v.units(), v.x(), v.y(), v.w(), 18, -4916);
      }

      FarmGui.divider(g, footer.x(), footer.y(), footer.w());
      int footerRoom = footer.w() - (this.pages > 1 ? 83 : 12) - (this.detail != null && "defense_color_overlay".equals(this.detail.id()) ? 102 : 12);
      String status = this.binding != null
         ? "Press a key for " + this.bindingLabel
         : (this.detail == null ? "Choose a setting to open its page." : "Changes apply as you play.");
      FarmGui.sprite(g, FarmGui.Icon.DIAMOND, footer.x() + 10, footer.cy() - 7, 14);
      FarmGui.text(g, this.font, status, footer.x() + 27, footer.cy() - 9 / 2 + 1, footerRoom - 20, -3095628);
      if (this.pages > 1) {
         FarmGui.centered(g, this.font, this.page + 1 + " / " + this.pages, footer.right() - 88, footer.cy() - 9, 29, 18, -3095628);
      }

      if (PotsmodConfig.getData().isFieldGuideRopes()) {
         FieldbookSuspension.draw(g, f);
      }

      super.render(g, mx, my, delta);
   }

   private void drawDetail(GuiGraphics g) {
      FarmLayout.Rect b = this.layout.body();
      int introH = Math.clamp((long)(b.h() / 5), 28, 57);
      int left = b.x() + 14;
      int icon = Math.min(24, introH - 5);
      int center = b.y() + introH / 2;
      FarmGui.sprite(g, this.activePage.icon, left, center - icon / 2, icon);
      int textX = left + icon + 9;
      int textW = b.right() - textX - (this.detail.hasToggle() ? 57 : 10);
      FarmGui.heading(g, this.font, title(this.detail), textX, center - 10, textW, 1.22F, -4916);
      FarmGui.text(g, this.font, subtitle(this.detail), textX, center + 4, textW, -3095628);
      FarmGui.divider(g, b.x() + 11, b.y() + introH - 1, b.w() - 22);
      if (this.defenseDisplay != null) {
         ConfigScreen.DefenseDisplay d = this.defenseDisplay;
         FarmGui.heading(g, this.font, "Overlay opacity", left, d.opacityY() - 4, 99, 1.05F, -4916);
         FarmGui.heading(g, this.font, "Border thickness", left, d.borderY() - 4, 99, 1.05F, -4916);
         FarmGui.divider(g, left, d.tierY() - 7, b.w() - 28);
         FarmGui.heading(g, this.font, "Defense tiers", left, d.tierY(), 94, 1.08F, -4916);
         if (b.w() >= 330) {
            int right = b.right() - 13;
            FarmGui.centered(g, this.font, "Select a color to edit", right - 112, d.tierY() - 6, 112, 18, -3095628);
         }

         FarmGui.divider(g, left, d.highlightsY() - 13, b.w() - 28);
         FarmGui.text(g, this.font, "Map highlights", left, d.highlightsY() - 4, d.highlightsLabelEnd() - left, -4916);
      }
   }

   public boolean mouseScrolled(double x, double y, double h, double v) {
      return this.binding == null && !this.isDragging() && v != 0.0 && (this.layout.body().contains(x, y) || this.layout.footer().contains(x, y))
         ? this.changePage(v < 0.0 ? 1 : -1)
         : super.mouseScrolled(x, y, h, v);
   }

   private boolean changePage(int by) {
      int now = Math.clamp((long)(this.page + by), 0, this.pages - 1);
      if (now == this.page) {
         return false;
      } else {
         this.page = now;
         this.requestRefresh();
         return true;
      }
   }

   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      if (this.binding != null) {
         if (event.button() == 1) {
            this.binding.set("");
            this.binding = null;
         } else if (event.button() > 1) {
            this.binding.set(Type.MOUSE.getOrCreate(event.button()).getName());
            this.binding = null;
         }

         return true;
      } else {
         PotsmodConfigData farm = PotsmodConfig.getData();
         return event.button() == 0
               && this.barn
                  .click(
                     this.layout.banner(),
                     event.x(),
                     event.y(),
                     farm.isBarnChibiEnabled(),
                     farm.isBarnChibiReducedMotion(),
                     farm.isBarnChibiDraggable(),
                     farm.isBarnProps()
                  )
            ? true
            : super.mouseClicked(event, doubleClick);
      }
   }

   public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
      return event.button() == 0 && this.barn.drag(this.layout.banner(), event.x(), event.y()) ? true : super.mouseDragged(event, dx, dy);
   }

   public boolean mouseReleased(MouseButtonEvent event) {
      return event.button() == 0 && this.barn.release(this.layout.banner(), event.x(), event.y()) ? true : super.mouseReleased(event);
   }

   public boolean keyPressed(KeyEvent event) {
      int key = event.key();
      this.eatSearchSlash = false;
      if (this.binding == null) {
         if (key == 256) {
            if (this.searchBox.isFocused()) {
               this.clearFocus();
               if (!this.rawSearch.isEmpty() && this.detail == null) {
                  this.searchBox.setValue("");
               }

               return true;
            } else {
               this.back();
               return true;
            }
         } else if (key == 47 && event.modifiers() == 0 && !(this.getFocused() instanceof EditBox)) {
            this.setFocused(this.searchBox);
            this.eatSearchSlash = true;
            return true;
         } else {
            if (!(this.getFocused() instanceof EditBox)) {
               if (key == 266 && this.changePage(-1)) {
                  return true;
               }

               if (key == 267 && this.changePage(1)) {
                  return true;
               }
            }

            return super.keyPressed(event);
         }
      } else {
         if (key == 259 || key == 261) {
            this.binding.set("");
         } else if (key != 256) {
            Key k = InputConstants.getKey(event);
            if (k != InputConstants.UNKNOWN) {
               this.binding.set(k.getName());
            }
         }

         this.binding = null;
         return true;
      }
   }

   public boolean charTyped(CharacterEvent e) {
      if (this.eatSearchSlash) {
         this.eatSearchSlash = false;
         if (e.codepoint() == 47) {
            return true;
         }
      }

      return super.charTyped(e);
   }

   private void back() {
      if (this.detail != null) {
         this.detail = null;
         this.activePage = this.originPage;
         this.page = this.originIndex;
         this.requestRefresh();
      } else {
         this.onClose();
      }
   }

   private void finishDrags() {
      this.barn.cancelDrag();
      this.ranges.forEach(FarmWidgets.Range::finishDrag);
   }

   public void removed() {
      this.saveUiState();
      this.finishDrags();
      this.binding = null;
      if (this.minecraft != null) this.linkedDiscordBadge.clear(this.minecraft);
      super.removed();
   }

   public boolean shouldPreparePortalSnapshot() {
      return false;
   }

   public void preparePortalSnapshotOffscreen() {
   }

   public void renderPortalTransition(GuiGraphics g) {
   }

   public void onClose() {
      this.finishDrags();
      this.binding = null;
      KeybindChip.clearActiveCapturing();
      PotsmodConfig.save();
      if (this.minecraft != null) {
         this.minecraft.setScreen(this.parent);
      }
   }

   public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
   }

   public boolean isPauseScreen() {
      return false;
   }

   private static record DefenseDisplay(int tierY, int highlightsY, int highlightsLabelEnd, int opacityY, int borderY) {
   }

   private static record Entry(SettingSection section, String title, String subtitle, String searchText) {
   }

   private static record NumberReadout(int x, int y, int w, IntSupplier current, String units) {
   }

   private static enum Page {
      ALL("All settings", FarmGui.Icon.GRID, null),
      GENERAL("General", FarmGui.Icon.SLIDERS, SettingCategory.GENERAL),
      WAR("War", FarmGui.Icon.SHIELD, SettingCategory.WAR),
      SOCIAL("Social", FarmGui.Icon.CHAT, SettingCategory.SOCIAL),
      HUD("HUD editor", FarmGui.Icon.HUD, null),
      IGNORE("Ignore list", FarmGui.Icon.IGNORE, null),
      BINDS("Keybinds", FarmGui.Icon.KEYS, null);

      final String label;
      final FarmGui.Icon icon;
      final SettingCategory category;

      private Page(String label, FarmGui.Icon icon, SettingCategory category) {
         this.label = label;
         this.icon = icon;
         this.category = category;
      }

      static ConfigScreen.Page forCategory(SettingCategory category) {
         return switch (category) {
            case GENERAL -> GENERAL;
            case WAR -> WAR;
            case SOCIAL -> SOCIAL;
         };
      }
   }

   private static record RowText(String title, String subtitle, FarmLayout.Rect bounds) {
   }

   private static record Swatch(ColorSetting setting, String label, int x, int cy) {
   }
}
