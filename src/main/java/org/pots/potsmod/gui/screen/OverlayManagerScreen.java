package org.pots.potsmod.gui.screen;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.gui.GuiStyle;
import org.pots.potsmod.gui.theme.FarmGui;
import org.pots.potsmod.gui.theme.GuiTheme;
import org.pots.potsmod.models.render.HudAlignment;
import org.pots.potsmod.models.render.TextOverlay;
import org.pots.potsmod.overlays.RadianceOverlaySync;
import org.pots.potsmod.overlays.ResourceTickOverlay;
import org.pots.potsmod.render.Render2D;

public class OverlayManagerScreen extends Screen {
   private static final float MIN_SCALE = 0.5F;
   private static final float MAX_SCALE = 3.0F;
   private static final int MIN_OFFSET = -2000;
   private static final int MAX_OFFSET = 2000;
   private static final float SCALE_STEP = 0.05F;
   private final Screen parent;
   private final List<TextOverlay> overlays;
   private final Map<TextOverlay, OverlayState> originalStates = new HashMap<>();
   private TextOverlay draggingOverlay;
   private TextOverlay selectedOverlay;
   private TextOverlay pointedOverlay;
   private int drawerStart;
   private boolean snapToGrid = false;
   private boolean showDrawer = true;
   private double dragOffsetX;
   private double dragOffsetY;
   private boolean closeHandled;
   private boolean resizingMode;

   public OverlayManagerScreen(Screen parent, List<TextOverlay> overlays) {
      super(Component.literal("Overlay Manager"));
      this.parent = parent;
      this.overlays = overlays;

      for (TextOverlay overlay : overlays) {
         this.originalStates
            .put(overlay, new OverlayState(overlay.getXOffset(), overlay.getYOffset(), overlay.getScale(), overlay.isEnabled(), overlay.getAlignment()));
      }
   }

   private static int clamp(int value, int min, int max) {
      return Math.clamp((long)value, min, max);
   }

   private static float clamp(float value, float min, float max) {
      return Math.clamp(value, min, max);
   }

   protected void init() {
      int buttonWidth = Math.max(50, Math.min(98, (this.width - 20) / 3));
      int x = (this.width - (3 * buttonWidth + 8)) / 2;
      int y = this.height - 26;
      this.addRenderableWidget(
         FarmWidgets.chip(this.font, new FarmLayout.Rect(x, y, buttonWidth, 20), "Done", this::commitAndClose).help("Save your HUD positions and return.")
      );
      this.addRenderableWidget(FarmWidgets.chip(this.font, new FarmLayout.Rect(x + buttonWidth + 4, y, buttonWidth, 20), "Reset All", () -> {
         for (TextOverlay overlay : this.overlays) {
            overlay.setScale(1.0F);
            overlay.setXOffset(0);
            overlay.setYOffset(0);
            overlay.setEnabled(true);
         }
      }).help("Return positions and scales to their defaults. Cancel undoes this."));
      this.addRenderableWidget(FarmWidgets.chip(this.font, new FarmLayout.Rect(x + 2 * buttonWidth + 8, y, buttonWidth, 20), "Cancel", () -> {
         this.restoreOriginalValues();
         this.closeHandled = true;
         this.onClose();
      }).help("Leave without saving these changes."));
   }

   public void onClose() {
      if (!this.closeHandled) {
         this.restoreOriginalValues();
      }

      this.draggingOverlay = null;
      this.minecraft.setScreen(this.parent);
   }

   public void render(@NotNull GuiGraphics context, int mouseX, int mouseY, float delta) {
      GuiTheme theme = this.theme();
      if (this.draggingOverlay != null) {
         int cx = this.width / 2;
         int cy = this.height / 2;
         context.fill(cx, 0, cx + 1, this.height, 1157627903);
         context.fill(0, cy, this.width, cy + 1, 1157627903);
      }

      for (TextOverlay overlay : this.overlays) {
         this.renderPreview(context, overlay, mouseX, mouseY);
      }

      FarmLayout.Rect list = this.drawer();
      this.pointedOverlay = this.activeAt((double)mouseX, (double)mouseY, list);
      TextOverlay active = this.target();
      FarmGui.inset(context, 4, 3, this.width - 8, 24, -14272722, -7966630);
      FarmGui.sprite(context, FarmGui.Icon.HUD, 9, 7, 16);
      FarmGui.text(context, this.font, "HUD workbench", 30, 11, 92, -4916);
      if (active != null) {
         String detail = String.format(
            Locale.ROOT,
            "%d, %d  ·  %.2f×  ·  %s  ·  grid %s",
            active.getXOffset(),
            active.getYOffset(),
            active.getScale(),
            active.getAlignment().label(),
            this.snapToGrid ? "on" : "off"
         );
         FarmGui.text(context, this.font, detail, 126, 11, this.width - 137, -3095628);
      }

      if (this.showDrawer && !this.overlays.isEmpty()) {
         FarmGui.toolFrame(context, this.font, list.x(), list.y(), list.w(), list.h(), "Overlays");
         this.drawerStart = Math.clamp((long)this.drawerStart, 0, Math.max(0, this.overlays.size() - this.drawerRows()));

         for (int j = 0; j < this.drawerRows() && this.drawerStart + j < this.overlays.size(); j++) {
            TextOverlay ov = this.overlays.get(this.drawerStart + j);
            int y = list.y() + 28 + j * 16;
            if (ov == active) {
               context.fill(list.x() + 5, y, list.right() - 5, y + 15, -12500169);
               FarmGui.leafTag(context, list.x() + 5, y + 2, 10);
            }

            FarmGui.text(context, this.font, this.overlayName(ov), list.x() + 12, y + 4, list.w() - 43, ov.isEnabled() ? -4916 : -4870748);
            FarmGui.text(context, this.font, ov.isEnabled() ? "On" : "Off", list.right() - 26, y + 4, 23, ov.isEnabled() ? -4534119 : -3095628);
         }
      }

      FarmGui.inset(context, 4, this.height - 55, this.width - 8, 24, -14934494, -11975350);
      FarmGui.centered(context, this.font, "Drag: move  ·  Scroll: size  ·  H: show/hide  ·  G: grid", 9, this.height - 53, this.width - 18, 10, -4916);
      FarmGui.centered(
         context, this.font, "Arrows: nudge  ·  Shift + arrows: 4 px  ·  R: reset  ·  Tab: list", 9, this.height - 43, this.width - 18, 10, -3095628
      );
      super.render(context, mouseX, mouseY, delta);
   }

   private int drawerRows() {
      return Math.max(1, Math.min(this.overlays.size(), (this.height - 121) / 16));
   }

   private FarmLayout.Rect drawer() {
      return new FarmLayout.Rect(6, 32, Math.clamp((long)(this.width / 4), 96, 142), 32 + this.drawerRows() * 16);
   }

   private TextOverlay activeAt(double mx, double my, FarmLayout.Rect list) {
      if (!(my < 27.0) && !(my >= (double)(this.height - 55)) && (!this.showDrawer || this.overlays.isEmpty() || !list.contains(mx, my))) {
         for (int i = this.overlays.size() - 1; i >= 0; i--) {
            OverlayPreviewBounds bounds = this.getPreviewBounds(this.overlays.get(i));
            if (bounds.contains(mx, my) || bounds.containsCorner(mx, my)) {
               return this.overlays.get(i);
            }
         }

         return null;
      } else {
         return null;
      }
   }

   private TextOverlay target() {
      if (this.draggingOverlay != null) {
         return this.draggingOverlay;
      } else if (this.pointedOverlay != null) {
         return this.pointedOverlay;
      } else if (this.selectedOverlay != null) {
         return this.selectedOverlay;
      } else {
         return this.overlays.isEmpty() ? null : this.overlays.getFirst();
      }
   }

   public boolean mouseClicked(@NotNull MouseButtonEvent click, boolean doubleClick) {
      if (super.mouseClicked(click, doubleClick)) {
         return true;
      } else {
         int button = click.input();
         if (button != 0 && button != 2) {
            return false;
         } else {
            double mouseX = click.x();
            double mouseY = click.y();
            FarmLayout.Rect list = this.drawer();
            if (this.showDrawer && !this.overlays.isEmpty() && list.contains(mouseX, mouseY)) {
               int relativeY = (int)Math.floor(mouseY - (double)list.y() - 28.0);
               if (relativeY >= 0 && relativeY < this.drawerRows() * 16) {
                  int index = this.drawerStart + relativeY / 16;
                  if (index < this.overlays.size()) {
                     this.selectedOverlay = this.overlays.get(index);
                     this.pointedOverlay = null;
                     if (button == 2 || mouseX >= (double)(list.right() - 29)) {
                        this.selectedOverlay.setEnabled(!this.selectedOverlay.isEnabled());
                     }
                  }
               }

               return true;
            } else if (!(mouseY < 27.0) && !(mouseY >= (double)(this.height - 55))) {
               for (int i = this.overlays.size() - 1; i >= 0; i--) {
                  TextOverlay overlay = this.overlays.get(i);
                  OverlayPreviewBounds bounds = this.getPreviewBounds(overlay);
                  if (button == 2) {
                     if (bounds.contains(mouseX, mouseY)) {
                        this.selectedOverlay = overlay;
                        overlay.setEnabled(!overlay.isEnabled());
                        return true;
                     }
                  } else {
                     if (bounds.containsCorner(mouseX, mouseY)) {
                        this.selectedOverlay = this.draggingOverlay = overlay;
                        this.resizingMode = true;
                        this.dragOffsetX = mouseX;
                        this.dragOffsetY = mouseY;
                        return true;
                     }

                     if (bounds.contains(mouseX, mouseY)) {
                        this.selectedOverlay = this.draggingOverlay = overlay;
                        this.resizingMode = false;
                        this.dragOffsetX = mouseX - (double)this.getAnchorScreenX(overlay);
                        this.dragOffsetY = mouseY - (double)this.getAnchorScreenY(overlay);
                        return true;
                     }
                  }
               }

               return false;
            } else {
               return true;
            }
         }
      }
   }

   public boolean mouseDragged(@NotNull MouseButtonEvent click, double deltaX, double deltaY) {
      if (this.draggingOverlay == null || click.input() != 0) {
         return super.mouseDragged(click, deltaX, deltaY);
      } else if (this.resizingMode) {
         double delta = this.dragOffsetX - click.x();
         double deltaVertical = this.dragOffsetY - click.y();
         float scaleDelta = (float)((delta + deltaVertical) / 100.0);
         this.adjustScale(this.draggingOverlay, scaleDelta);
         this.dragOffsetX = click.x();
         this.dragOffsetY = click.y();
         return true;
      } else {
         double targetAnchorX = click.x() - this.dragOffsetX;
         double targetAnchorY = click.y() - this.dragOffsetY;
         int offsetX = (int)Math.round(targetAnchorX - (double)this.width / 2.0);
         int offsetY = (int)Math.round(targetAnchorY - (double)this.height / 2.0);
         if (this.snapToGrid) {
            offsetX = Math.round((float)offsetX / 4.0F) * 4;
            offsetY = Math.round((float)offsetY / 4.0F) * 4;
         }

         this.draggingOverlay.setXOffset(clamp(offsetX, -2000, 2000));
         this.draggingOverlay.setYOffset(clamp(offsetY, -2000, 2000));
         return true;
      }
   }

   public boolean mouseReleased(MouseButtonEvent click) {
      if (click.input() == 0) {
         this.draggingOverlay = null;
         this.resizingMode = false;
      }

      return super.mouseReleased(click);
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      if (this.showDrawer && !this.overlays.isEmpty() && this.drawer().contains(mouseX, mouseY)) {
         if (verticalAmount != 0.0) {
            this.drawerStart = Math.clamp((long)(this.drawerStart + (verticalAmount > 0.0 ? -1 : 1)), 0, Math.max(0, this.overlays.size() - this.drawerRows()));
         }

         return true;
      } else if (!(mouseY < 27.0) && !(mouseY >= (double)(this.height - 55))) {
         if (verticalAmount != 0.0) {
            for (int i = this.overlays.size() - 1; i >= 0; i--) {
               TextOverlay overlay = this.overlays.get(i);
               OverlayPreviewBounds bounds = this.getPreviewBounds(overlay);
               if (bounds.contains(mouseX, mouseY)) {
                  this.adjustScale(overlay, (float)(verticalAmount * 0.05F));
                  return true;
               }
            }
         }

         return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
      } else {
         return false;
      }
   }

   private void renderPreview(GuiGraphics context, TextOverlay overlay, int mouseX, int mouseY) {
      GuiTheme theme = this.theme();
      OverlayPreviewBounds bounds = this.getPreviewBounds(overlay);
      boolean hoveredCorner = bounds.containsCorner((double)mouseX, (double)mouseY);
      boolean hovered = hoveredCorner || bounds.contains((double)mouseX, (double)mouseY) || this.draggingOverlay == overlay;
      int outlineColor;
      int textColor;
      if (overlay.isEnabled()) {
         outlineColor = hovered ? Render2D.withAlpha(theme.accentColor(), 150) : Render2D.withAlpha(theme.textColor(), 100);
         textColor = theme.textColor();
      } else {
         outlineColor = hovered ? Render2D.withAlpha(theme.trinaryText(), 150) : Render2D.withAlpha(theme.trinaryText(), 100);
         textColor = theme.trinaryText();
      }

      this.drawOutline(context, bounds, outlineColor);
      int cornerColor = hoveredCorner
         ? (overlay.isEnabled() ? theme.accentColor() : theme.trinaryText())
         : (overlay.isEnabled() ? Render2D.withAlpha(theme.accentColor(), 150) : Render2D.withAlpha(theme.trinaryText(), 150));
      context.fill(bounds.left() - 2, bounds.top() - 2, bounds.left() + 4, bounds.top() + 4, cornerColor);
      float scale = clamp(overlay.getScale(), 0.5F, 3.0F);
      int centreX = this.width / 2;
      int centreY = this.height / 2;
      String text = this.previewText(overlay);
      context.pose().pushMatrix();
      context.pose().translate((float)centreX, (float)centreY);
      context.pose().translate((float)overlay.getXOffset(), (float)overlay.getYOffset());
      context.pose().scale(scale, scale);
      overlay.drawAlignedText(context, this.minecraft, text, 0, 0, textColor);
      context.pose().popMatrix();
   }

   private OverlayPreviewBounds getPreviewBounds(TextOverlay overlay) {
      float scale = clamp(overlay.getScale(), 0.5F, 3.0F);
      String text = this.previewText(overlay);
      int textWidth = this.font.width(GuiStyle.styled(text));

      double visualLeft = switch (overlay.getAlignment()) {
         case LEFT -> 0.0;
         case CENTER -> (double)(-(textWidth / 2)) * (double)scale;
         case RIGHT -> (double)(-textWidth) * (double)scale;
      };
      double halfHeight = (double)(9.0F * scale) / 2.0;
      int anchorX = this.getAnchorScreenX(overlay);
      int anchorY = this.getAnchorScreenY(overlay);
      int left = (int)Math.floor((double)anchorX + visualLeft) - 6;
      int top = (int)Math.floor((double)anchorY - halfHeight) - 4;
      int right = (int)Math.ceil((double)anchorX + visualLeft + (double)((float)textWidth * scale)) + 6;
      int bottom = (int)Math.ceil((double)anchorY + halfHeight) + 4;
      return new OverlayPreviewBounds(left, top, right, bottom);
   }

   private int getAnchorScreenX(TextOverlay overlay) {
      return (int)Math.round((double)this.width / 2.0 + (double)overlay.getXOffset());
   }

   private int getAnchorScreenY(TextOverlay overlay) {
      return (int)Math.round((double)this.height / 2.0 + (double)overlay.getYOffset());
   }

   private GuiTheme theme() {
      return FarmGui.PALETTE;
   }

   private String overlayName(TextOverlay overlay) {
      if (overlay instanceof ResourceTickOverlay) {
         return "Resource timer";
      } else {
         return overlay instanceof RadianceOverlaySync ? "Radiance timer" : this.previewText(overlay);
      }
   }

   private String previewText(TextOverlay overlay) {
      if (overlay instanceof ResourceTickOverlay) {
         return "42s";
      } else {
         String text = overlay.defaultValue();
         return text != null && !text.isEmpty() ? text : "Overlay";
      }
   }

   private void commitAndClose() {
      for (TextOverlay overlay : this.overlays) {
         overlay.setScale(clamp(overlay.getScale(), 0.5F, 3.0F));
         overlay.setXOffset(clamp(overlay.getXOffset(), -2000, 2000));
         overlay.setYOffset(clamp(overlay.getYOffset(), -2000, 2000));
      }

      PotsmodConfig.save();
      this.closeHandled = true;
      this.onClose();
   }

   private void restoreOriginalValues() {
      for (Entry<TextOverlay, OverlayState> entry : this.originalStates.entrySet()) {
         TextOverlay overlay = entry.getKey();
         OverlayState state = entry.getValue();
         overlay.setXOffset(state.offsetX());
         overlay.setYOffset(state.offsetY());
         overlay.setScale(state.scale());
         overlay.setEnabled(state.enabled());
         overlay.setAlignment(state.alignment());
      }
   }

   public boolean keyPressed(KeyEvent input) {
      TextOverlay target = this.target();
      if (target != null) {
         int key = input.key();
         if (input.hasControlDown() && (key == 263 || key == 262)) {
            int delta = key == 262 ? 1 : -1;
            target.setAlignment(target.getAlignment().step(delta));
            return true;
         }

         int dx = (key == 262 ? 1 : 0) - (key == 263 ? 1 : 0);
         int dy = (key == 264 ? 1 : 0) - (key == 265 ? 1 : 0);
         if ((dx != 0 || dy != 0) && !input.hasControlDown()) {
            int step = !input.hasShiftDown() && !this.snapToGrid ? 1 : 4;
            target.setXOffset(clamp(target.getXOffset() + dx * step, -2000, 2000));
            target.setYOffset(clamp(target.getYOffset() + dy * step, -2000, 2000));
            return true;
         }

         if (key == 72) {
            target.setEnabled(!target.isEnabled());
            return true;
         }

         if (key == 71) {
            this.snapToGrid = !this.snapToGrid;
            return true;
         }

         if (key == 258) {
            this.showDrawer = !this.showDrawer;
            return true;
         }

         if (key == 82) {
            target.setXOffset(0);
            target.setYOffset(0);
            target.setScale(1.0F);
            target.setEnabled(true);
            target.setAlignment(HudAlignment.CENTER);
            return true;
         }
      }

      return super.keyPressed(input);
   }

   private void adjustScale(TextOverlay overlay, float delta) {
      overlay.setScale(clamp(overlay.getScale() + delta, 0.5F, 3.0F));
   }

   private void drawOutline(GuiGraphics context, OverlayPreviewBounds bounds, int color) {
      context.fill(bounds.left(), bounds.top(), bounds.right(), bounds.top() + 1, color);
      context.fill(bounds.left(), bounds.bottom() - 1, bounds.right(), bounds.bottom(), color);
      context.fill(bounds.left(), bounds.top(), bounds.left() + 1, bounds.bottom(), color);
      context.fill(bounds.right() - 1, bounds.top(), bounds.right(), bounds.bottom(), color);
   }
}
