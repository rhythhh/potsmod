package org.pots.potsmod.gui.screen;

import java.time.Duration;
import java.util.Locale;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import org.pots.potsmod.config.setting.FloatSetting;
import org.pots.potsmod.config.setting.IntSetting;
import org.pots.potsmod.gui.GuiStyle;
import org.pots.potsmod.gui.theme.FarmGui;
import org.pots.potsmod.util.ModSounds;

final class FarmWidgets {
   private FarmWidgets() {
   }

   static FarmWidgets.Action chip(Font font, FarmLayout.Rect bounds, String label, Runnable action) {
      return new FarmWidgets.Action(bounds, label, action, (g, b) -> {
         boolean lit = b.active && b.isHoveredOrFocused();
         FarmGui.inset(g, b.getX(), b.getY(), b.getWidth(), b.getHeight(), lit ? -12500169 : -14934494, lit ? -1655433 : -7966630);
         FarmGui.centered(g, font, b.getMessage().getString(), b.getX() + 3, b.getY(), b.getWidth() - 6, b.getHeight(), b.active ? -4916 : -4870748);
      });
   }

   static FarmWidgets.Action icon(FarmLayout.Rect bounds, FarmGui.Icon icon, String label, Runnable action) {
      return new FarmWidgets.Action(bounds, label, action, (g, b) -> {
         boolean lit = b.active && b.isHoveredOrFocused();
         FarmGui.inset(g, b.getX(), b.getY(), b.getWidth(), b.getHeight(), lit ? -12500169 : -14934494, lit ? -1655433 : -7966630);
         int size = Math.min(16, Math.min(b.getWidth(), b.getHeight()) - 2);
         FarmGui.sprite(g, icon, b.getX() + (b.getWidth() - size) / 2, b.getY() + (b.getHeight() - size) / 2, size);
         if (!b.active) {
            FarmGui.pixelBox(g, b.getX() + 1, b.getY() + 1, b.getWidth() - 2, b.getHeight() - 2, 2099256090, 1);
         }
      }).help(label);
   }

   static final class Action extends AbstractButton {
      private final Runnable action;
      private final FarmWidgets.Paint paint;

      Action(FarmLayout.Rect bounds, String label, Runnable action, FarmWidgets.Paint paint) {
         super(bounds.x(), bounds.y(), bounds.w(), bounds.h(), Component.literal(label));
         this.action = action;
         this.paint = paint;
      }

      FarmWidgets.Action help(String text) {
         if (text != null && !text.isBlank()) {
            this.setTooltip(Tooltip.create(Component.literal(text)));
            this.setTooltipDelay(Duration.ofMillis(650L));
         }

         return this;
      }

      public void onPress(InputWithModifiers input) {
         this.action.run();
      }

      public void playDownSound(SoundManager manager) {
         ModSounds.playClick();
      }

      public void renderContents(GuiGraphics g, int mouseX, int mouseY, float delta) {
         this.paint.draw(g, this);
      }

      public void updateWidgetNarration(NarrationElementOutput output) {
         this.defaultButtonNarrationText(output);
      }
   }

   static final class Input extends EditBox {
      private final FarmLayout.Rect background;
      private final boolean search;

      Input(Font font, FarmLayout.Rect b, String label, String hint, boolean search) {
         super(font, b.x() + (search ? 23 : 6), b.cy() - 9 / 2 + 1, Math.max(12, b.w() - (search ? 44 : 12)), 9 + 1, Component.literal(label));
         this.background = b;
         this.search = search;
         this.setBordered(false);
         this.setTextShadow(false);
         this.setTextColor(-4916);
         String displayedHint = search && font.width(GuiStyle.styled(hint)) > this.getWidth() ? "Search" : hint;
         GuiStyle.applyFont(this, displayedHint);
      }

      public boolean isMouseOver(double x, double y) {
         return this.visible && this.active && this.background.contains(x, y);
      }

      public void renderWidget(GuiGraphics g, int mx, int my, float delta) {
         FarmGui.inset(g, this.background.x(), this.background.y(), this.background.w(), this.background.h(), -14934494, this.isFocused() ? -1655433 : -7966630);
         if (this.search) {
            Font font = Minecraft.getInstance().font;
            FarmGui.sprite(g, FarmGui.Icon.SEARCH, this.background.x() + 4, this.background.cy() - 8, 16);
            FarmGui.inset(g, this.background.right() - 19, this.background.cy() - 8, 15, 16, -12500169, -7966630);
            FarmGui.centered(g, font, "/", this.background.right() - 19, this.background.cy() - 8, 15, 16, -3095628);
         }

         g.enableScissor(this.getX(), this.background.y() + 1, this.getRight() + 1, this.background.bottom() - 1);
         super.renderWidget(g, mx, my, delta);
         g.disableScissor();
      }
   }

   @FunctionalInterface
   interface Paint {
      void draw(GuiGraphics var1, FarmWidgets.Action var2);
   }

   static final class Range extends AbstractSliderButton {
      private final Font font;
      private final FarmLayout.Rect numberBox;
      private final double min;
      private final double max;
      private final String label;
      private final DoubleSupplier get;
      private final DoubleConsumer put;
      private final boolean integer;
      private final boolean percent;
      private boolean dragging;
      private String pretty;

      Range(Font font, FarmLayout.Rect track, FarmLayout.Rect numberBox, IntSetting setting) {
         this(
            font,
            track,
            numberBox,
            setting.getTitle(),
            setting.getDescription(),
            (double)setting.getMin(),
            (double)setting.getMax(),
            () -> (double)setting.get().intValue(),
            v -> setting.set(Integer.valueOf((int)v)),
            true,
            false
         );
      }

      Range(Font font, FarmLayout.Rect track, FarmLayout.Rect numberBox, FloatSetting setting) {
         this(
            font,
            track,
            numberBox,
            setting.getTitle(),
            setting.getDescription(),
            (double)setting.getMin(),
            (double)setting.getMax(),
            () -> (double)setting.get().floatValue(),
            v -> setting.set(Float.valueOf((float)v)),
            false,
            setting.getId().endsWith("opacity")
         );
      }

      private Range(
         Font font,
         FarmLayout.Rect r,
         FarmLayout.Rect numberBox,
         String label,
         String help,
         double min,
         double max,
         DoubleSupplier get,
         DoubleConsumer put,
         boolean integer,
         boolean percent
      ) {
         super(r.x(), r.y(), r.w(), r.h(), Component.literal(label), progress(get.getAsDouble(), min, max));
         this.font = font;
         this.numberBox = numberBox;
         this.min = min;
         this.max = max;
         this.label = label;
         this.get = get;
         this.put = put;
         this.integer = integer;
         this.percent = percent;
         if (help != null && !help.isBlank()) {
            this.setTooltip(Tooltip.create(Component.literal(help)));
         }

         this.updateMessage();
      }

      private static double progress(double current, double min, double max) {
         return Double.isFinite(current) && max > min ? Math.clamp((current - min) / (max - min), 0.0, 1.0) : 0.0;
      }

      private double selected() {
         double next = this.min + this.value * (this.max - this.min);
         return this.integer ? (double)Math.round(next) : (double)((float)next);
      }

      protected void updateMessage() {
         double number = this.selected();
         this.pretty = this.integer
            ? Integer.toString((int)number)
            : (this.percent ? Math.round(number * 100.0) + "%" : String.format(Locale.ROOT, "%.2f", number));
         this.setMessage(Component.literal(this.label + ": " + this.pretty));
      }

      protected void applyValue() {
         if (!this.dragging) {
            this.commit();
         }
      }

      private void commit() {
         double next = this.selected();
         if (Double.compare(this.get.getAsDouble(), next) != 0) {
            this.put.accept(next);
         }
      }

      void finishDrag() {
         if (this.dragging) {
            this.dragging = false;
            this.commit();
         }
      }

      public void onClick(MouseButtonEvent event, boolean doubleClick) {
         this.dragging = true;
         super.onClick(event, doubleClick);
      }

      public void onRelease(MouseButtonEvent event) {
         this.finishDrag();
         super.onRelease(event);
      }

      public void setFocused(boolean value) {
         if (!value) {
            this.finishDrag();
         }

         super.setFocused(value);
      }

      public void renderWidget(GuiGraphics g, int mx, int my, float delta) {
         int left = this.getX() + 4;
         int right = this.getRight() - 4;
         int cy = this.getY() + this.getHeight() / 2;
         int knob = left + (int)Math.round((double)(right - left) * this.value);
         int edge = this.isHoveredOrFocused() ? -1655433 : -11975350;
         FarmGui.inset(g, left - 1, cy - 3, right - left + 2, 6, -15263461, edge);
         if (knob > left) {
            g.fill(left, cy - 1, knob, cy + 2, -3895988);
         }

         FarmGui.inset(g, knob - 4, cy - 6, 8, 12, -1258871, -15263461);
         g.fill(knob - 3, cy - 5, knob + 3, cy - 4, -4916);
         FarmGui.inset(g, this.numberBox.x(), this.numberBox.y(), this.numberBox.w(), this.numberBox.h(), -14934494, -11975350);
         FarmGui.centered(g, this.font, this.pretty, this.numberBox.x() + 2, this.numberBox.y(), this.numberBox.w() - 4, this.numberBox.h(), -4916);
      }
   }
}
