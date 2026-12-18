package org.pots.potsmod.gui.screen;

import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.pots.potsmod.config.setting.ChoiceSetting;
import org.pots.potsmod.config.setting.ColorSetting;
import org.pots.potsmod.gui.theme.FarmGui;

final class FarmValueScreen extends Screen {
   private static final List<Integer> FARM_COLORS = List.of(
      16761960, 15628373, 10173511, 4556387, 9813840, 7456461, 6128820, 12487106, 16773324, 13220258, 7626322, 2498333
   );
   private final Screen parent;
   private final ChoiceSetting choice;
   private final ColorSetting color;
   private FarmWidgets.Input hex;
   private FarmWidgets.Action apply;
   private FarmLayout.Rect panel;
   private Integer draftColor;
   private String draftHex;
   private int page;
   private int pages;
   private boolean refresh;

   FarmValueScreen(Screen parent, ChoiceSetting choice) {
      super(Component.literal(choice.getTitle()));
      this.parent = parent;
      this.choice = choice;
      this.color = null;
   }

   FarmValueScreen(Screen parent, ColorSetting color) {
      super(Component.literal(color.getTitle()));
      this.parent = parent;
      this.choice = null;
      this.color = color;
      this.draftHex = format(color.get());
      this.draftColor = color.get();
   }

   protected void init() {
      this.clearWidgets();
      this.clearFocus();
      if (this.choice != null) {
         this.buildChoices();
      } else {
         this.buildColors();
      }

      this.refresh = false;
   }

   private void buildChoices() {
      List<String> options = this.choice.getOptions();
      int perPage = Math.max(1, (this.height - 110) / 25);
      perPage = Math.min(7, perPage);
      this.pages = FarmLayout.pages(options.size(), perPage);
      this.page = Math.clamp((long)this.page, 0, this.pages - 1);
      int start = this.page * perPage;
      int end = Math.min(options.size(), start + perPage);
      this.panel = this.centered(Math.min(this.width - 16, 288), Math.max(120, (end - start) * 25 + 69));

      for (int i = start; i < end; i++) {
         String option = options.get(i);
         String label = this.choice.displayValue(option);
         boolean selected = option.equals(this.choice.get());
         FarmLayout.Rect bounds = new FarmLayout.Rect(this.panel.x() + 13, this.panel.y() + 34 + (i - start) * 25, this.panel.w() - 26, 22);
         this.addRenderableWidget(new FarmWidgets.Action(bounds, selected ? label + " (selected)" : label, () -> {
            if (!selected) {
               this.choice.set(option);
            }

            this.onClose();
         }, (g, bx) -> {
            boolean highlighted = selected || bx.isHoveredOrFocused();
            FarmGui.inset(g, bounds.x(), bounds.y(), bounds.w(), bounds.h(), highlighted ? -12500169 : -14934494, highlighted ? -1655433 : -7966630);
            FarmGui.centered(g, this.font, label, bounds.x() + 18, bounds.y(), bounds.w() - 36, bounds.h(), -4916);
            if (selected) {
               FarmGui.sprite(g, FarmGui.Icon.CHECK, bounds.x() + 5, bounds.cy() - 8, 16);
            }
         }).help(label));
      }

      int y = this.panel.bottom() - 28;
      this.addRenderableWidget(FarmWidgets.chip(this.font, new FarmLayout.Rect(this.panel.x() + 13, y, 62, 18), "Back", this::onClose));
      if (this.pages > 1) {
         FarmWidgets.Action a = (FarmWidgets.Action)this.addRenderableWidget(
            FarmWidgets.icon(new FarmLayout.Rect(this.panel.right() - 56, y, 18, 18), FarmGui.Icon.PREV, "Previous page", () -> this.changePage(-1))
         );
         FarmWidgets.Action b = (FarmWidgets.Action)this.addRenderableWidget(
            FarmWidgets.icon(new FarmLayout.Rect(this.panel.right() - 34, y, 18, 18), FarmGui.Icon.NEXT, "Next page", () -> this.changePage(1))
         );
         a.active = this.page > 0;
         b.active = this.page + 1 < this.pages;
      }
   }

   private void buildColors() {
      this.panel = this.centered(Math.min(this.width - 16, 300), Math.min(184, this.height - 12));
      int left = this.panel.x() + 15;
      int y = this.panel.y() + 35;
      this.hex = (FarmWidgets.Input)this.addRenderableWidget(
         new FarmWidgets.Input(this.font, new FarmLayout.Rect(left, y, this.panel.w() - 81, 24), "Hex color", "#RRGGBB", false)
      );
      this.hex.setMaxLength(7);
      this.hex.setFilter(s -> s.matches("#?[0-9a-fA-F]{0,6}"));
      this.hex.setValue(this.draftHex);
      this.hex.setResponder(this::draft);
      int rowGap = 2;
      int top = Math.min(y + 44, this.panel.bottom() - 76);
      int cell = (this.panel.w() - 30 + rowGap) / 6;

      for (int i = 0; i < FARM_COLORS.size(); i++) {
         int value = FARM_COLORS.get(i);
         String label = format(value);
         FarmLayout.Rect r = new FarmLayout.Rect(left + cell * (i % 6), top + 23 * (i / 6), cell - rowGap, 20);
         this.addRenderableWidget(
            new FarmWidgets.Action(
                  r,
                  label,
                  () -> this.hex.setValue(label),
                  (g, b) -> FarmGui.swatch(g, r.x(), r.y(), r.w(), r.h(), value, b.isHoveredOrFocused() || this.draftColor != null && this.draftColor == value)
               )
               .help(label)
         );
      }

      int footer = this.panel.bottom() - 30;
      this.addRenderableWidget(FarmWidgets.chip(this.font, new FarmLayout.Rect(left, footer, 64, 21), "Cancel", this::onClose));
      this.apply = (FarmWidgets.Action)this.addRenderableWidget(
         FarmWidgets.chip(this.font, new FarmLayout.Rect(this.panel.right() - 80, footer, 64, 21), "Apply", this::applyColor)
      );
      this.apply.active = this.draftColor != null;
   }

   private void draft(String value) {
      this.draftHex = value;
      String digits = value.startsWith("#") ? value.substring(1) : value;
      this.draftColor = digits.length() == 6 ? Integer.parseInt(digits, 16) : null;
      if (this.apply != null) {
         this.apply.active = this.draftColor != null;
      }
   }

   private void applyColor() {
      if (this.draftColor != null) {
         if ((this.color.get() & 16777215) != this.draftColor) {
            this.color.set(this.draftColor);
         }

         this.onClose();
      }
   }

   private static String format(int rgb) {
      return String.format(Locale.ROOT, "#%06X", rgb & 16777215);
   }

   private FarmLayout.Rect centered(int w, int h) {
      return new FarmLayout.Rect((this.width - w) / 2, (this.height - h) / 2, w, h);
   }

   private boolean changePage(int by) {
      int now = Math.clamp((long)(this.page + by), 0, this.pages - 1);
      if (now == this.page) {
         return false;
      } else {
         this.page = now;
         this.refresh = true;
         return true;
      }
   }

   public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
      return this.choice != null && vertical != 0.0 && this.panel.contains(x, y) && this.changePage(vertical < 0.0 ? 1 : -1);
   }

   public boolean keyPressed(KeyEvent event) {
      if (this.color == null || this.getFocused() != this.hex || event.key() != 257 && event.key() != 335) {
         return super.keyPressed(event);
      } else {
         this.applyColor();
         return true;
      }
   }

   public void render(GuiGraphics g, int mx, int my, float delta) {
      if (this.refresh) {
         this.init();
      }

      g.fill(0, 0, this.width, this.height, -1189998829);
      FarmGui.frame(g, this.panel.x(), this.panel.y(), this.panel.w(), this.panel.h(), -14343127);
      FarmGui.heading(g, this.font, this.getTitle().getString(), this.panel.x() + 13, this.panel.y() + 13, this.panel.w() - 26, 1.15F, -4916);
      FarmGui.divider(g, this.panel.x() + 10, this.panel.y() + 29, this.panel.w() - 20);
      if (this.color != null) {
         FarmGui.swatch(g, this.panel.right() - 52, this.panel.y() + 35, 37, 24, this.draftColor == null ? this.color.get() : this.draftColor, false);
         if (this.panel.h() >= 154) {
            FarmGui.text(g, this.font, "Farm palette", this.panel.x() + 15, this.panel.y() + 65, this.panel.w() - 30, -3095628);
         }
      } else if (this.choice.getOptions().isEmpty()) {
         FarmGui.text(g, this.font, "No choices available.", this.panel.x() + 13, this.panel.y() + 42, this.panel.w() - 26, -3095628);
      } else if (this.pages > 1) {
         FarmGui.centered(g, this.font, this.page + 1 + " / " + this.pages, this.panel.right() - 110, this.panel.bottom() - 28, 46, 18, -4870748);
      }

      super.render(g, mx, my, delta);
   }

   public void onClose() {
      if (this.minecraft != null) {
         this.minecraft.setScreen(this.parent);
      }
   }

   public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
   }

   public boolean isPauseScreen() {
      return false;
   }
}
