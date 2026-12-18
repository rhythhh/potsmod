package org.pots.potsmod.gui.component;

import java.util.ArrayList;
import java.util.List;
import lombok.Generated;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.util.FormattedCharSequence;
import org.pots.potsmod.config.setting.BooleanSetting;
import org.pots.potsmod.config.setting.ButtonSetting;
import org.pots.potsmod.config.setting.ChoiceSetting;
import org.pots.potsmod.config.setting.ColorSetting;
import org.pots.potsmod.config.setting.ConfigSetting;
import org.pots.potsmod.config.setting.KeybindSetting;
import org.pots.potsmod.config.setting.SettingSection;
import org.pots.potsmod.config.setting.StringSetting;
import org.pots.potsmod.gui.animation.Animation;
import org.pots.potsmod.gui.animation.Easing;
import org.pots.potsmod.gui.theme.GuiTheme;
import org.pots.potsmod.render.Render2D;

public class SectionComponent {
   private static final int MIN_HEADER_HEIGHT = 38;
   private static final int SETTING_START_X_OFFSET = 6;
   private static final int CONTENT_TOP_PADDING = 6;
   private static final int CONTENT_BOTTOM_PADDING = 6;
   private static final int CHILD_VERTICAL_GAP = 4;
   private static final int HEADER_TEXT_X = 6;
   private static final int HEADER_SWITCH_RIGHT_PADDING = 8;
   private static final int HEADER_SWITCH_TEXT_GAP = 8;
   private static final int HEADER_TOP_PADDING = 8;
   private static final int HEADER_TITLE_DESC_GAP = 7;
   private static final int HEADER_LINE_GAP = 2;
   private static final int HEADER_BOTTOM_PADDING = 6;
   private final SettingSection section;
   private final List<ConfigComponent> children = new ArrayList<>();
   private final Animation opening = new Animation(Easing.EASE_OUT_EXPO, 200L);
   private final Animation settingOpacity = new Animation(Easing.LINEAR, 100L);
   private final Animation hoverAnimation = new Animation(Easing.LINEAR, 50L);
   private float headerToggleAnim = -1.0F;
   private boolean expanded;
   private int x;
   private int y;
   private int width;
   private int viewportClipTop = Integer.MIN_VALUE;
   private int viewportClipBottom = Integer.MAX_VALUE;
   private int headerHeight = 38;
   private boolean mouseDown;

   public SectionComponent(SettingSection section) {
      this.section = section;
      this.opening.setValue(38.0);
      this.settingOpacity.setValue(0.0);

      for (ConfigSetting<?> setting : section.settings()) {
         this.children.add(this.createChild(setting));
      }
   }

   private ConfigComponent createChild(ConfigSetting<?> setting) {
      return (ConfigComponent)(switch (setting.getKind()) {
         case BOOLEAN -> new BooleanComponent((BooleanSetting)setting);
         case INTEGER, FLOAT -> new SliderComponent(setting);
         case CHOICE -> new ChoiceComponent((ChoiceSetting)setting);
         case COLOR -> new ColorPickerComponent((ColorSetting)setting);
         case STRING -> new StringInputComponent((StringSetting)setting);
         case BUTTON -> new ButtonComponent((ButtonSetting)setting);
         case KEYBIND -> new KeybindComponent((KeybindSetting)setting);
      });
   }

   public List<EditBox> createEditBoxes(Font font, GuiTheme theme) {
      List<EditBox> boxes = new ArrayList<>();

      for (ConfigComponent child : this.children) {
         boxes.addAll(child.createEditBoxes(font, theme));
      }

      return boxes;
   }

   public void setPosition(int x, int y, int width) {
      this.x = x;
      this.y = y;
      this.width = width;
   }

   public int getHeight() {
      return Math.max(this.headerHeight, (int)Math.round(this.opening.getValue()));
   }

   public void setViewportClip(int top, int bottom) {
      this.viewportClipTop = top;
      this.viewportClipBottom = bottom;
   }

   public void syncStateImmediately() {
      this.opening.setValue(this.expanded ? (double)this.calculateExpandedHeight() : (double)this.headerHeight);
      this.settingOpacity.setValue(this.expanded ? 255.0 : 0.0);
      this.hoverAnimation.setValue(0.0);
      this.headerToggleAnim = this.section.hasToggle() && this.section.isEnabled() ? 1.0F : 0.0F;
   }

   public void render(GuiGraphics g, Font font, int mouseX, int mouseY, GuiTheme theme) {
      this.headerHeight = this.calculateHeaderHeight(font);
      this.updateChildLayouts(font);
      float expandedHeight = this.calculateExpandedHeight();
      this.opening.setDuration(Math.min((long)expandedHeight * 3L, 450L));
      this.opening.setEasing(Easing.EASE_OUT_EXPO);
      this.opening.run(this.expanded ? (double)expandedHeight : (double)this.headerHeight);
      this.settingOpacity.setDuration(this.expanded ? this.opening.getDuration() / 2L : this.opening.getDuration() / 3L);
      this.settingOpacity.run(this.expanded ? 255.0 : 0.0);
      int totalHeight = this.getHeight();
      boolean hovered = mouseX >= this.x && mouseX <= this.x + this.width && mouseY >= this.y && mouseY <= this.y + totalHeight;
      boolean enabled = !this.section.hasToggle() || this.section.isEnabled();
      int cardBg = theme.secondary();
      int cardBorder = enabled && this.section.hasToggle() ? Render2D.withAlpha(theme.accentColor(), hovered ? 140 : 90) : (hovered ? -13289140 : -14473675);
      Render2D.shaderRoundedSurface(g, this.x, this.y, this.width, totalHeight, 8, cardBg, cardBorder);
      this.renderHeaderText(g, font, theme);
      if (this.section.hasToggle()) {
         this.headerToggleAnim = this.animateHeaderToggle(enabled);
         BooleanComponent.renderToggle(g, theme, this.headerSwitchX(), this.headerSwitchY(), this.headerToggleAnim, 255);
      }

      int clipTop = this.y + this.headerHeight;
      int clipBottom = this.y + totalHeight;
      if (totalHeight > this.headerHeight + 1) {
         Render2D.horizontalLine(g, this.x + 8, this.y + this.headerHeight, this.width - 16, -14539469);
         int opacity = (int)this.settingOpacity.getValue();
         g.enableScissor(this.x, clipTop, this.x + this.width, clipBottom);
         float childYOffset = (float)(this.headerHeight + 6);

         for (ConfigComponent child : this.children) {
            int childX = this.x + 6;
            int childY = this.y + Math.round(childYOffset);
            int childW = this.width - 12;
            child.setPosition(childX, childY, childW);
            child.render(g, font, mouseX, mouseY, theme, opacity);
            this.updateChildClipVisibility(child, clipTop, clipBottom);
            childYOffset += (float)(child.getHeight() + 4);
         }

         g.disableScissor();
      } else {
         this.hideAllChildren();
      }
   }

   private void renderHeaderText(GuiGraphics g, Font font, GuiTheme theme) {
      int textX = this.x + 6;
      int textWidth = this.headerTextWidth();
      int textY = this.y + 8;
      List<FormattedCharSequence> titleLines = this.wrappedText(font, this.section.title(), textWidth);

      for (FormattedCharSequence line : titleLines) {
         g.drawString(font, line, textX, textY, theme.textColor(), false);
         textY += 9 + 2;
      }

      List<FormattedCharSequence> descriptionLines = this.wrappedText(font, this.section.description(), textWidth);
      if (!titleLines.isEmpty() && !descriptionLines.isEmpty()) {
         textY += 5;
      }

      for (FormattedCharSequence line : descriptionLines) {
         g.drawString(font, line, textX, textY, theme.secondaryText(), false);
         textY += 9 + 2;
      }
   }

   private int calculateHeaderHeight(Font font) {
      int textWidth = this.headerTextWidth();
      int titleHeight = this.textHeight(font, this.wrappedText(font, this.section.title(), textWidth).size());
      int descriptionHeight = this.textHeight(font, this.wrappedText(font, this.section.description(), textWidth).size());
      int titleDescriptionGap = titleHeight > 0 && descriptionHeight > 0 ? 7 : 0;
      int textHeight = titleHeight + titleDescriptionGap + descriptionHeight;
      return Math.max(38, 8 + textHeight + 6);
   }

   private int textHeight(Font font, int lineCount) {
      return lineCount <= 0 ? 0 : lineCount * 9 + (lineCount - 1) * 2;
   }

   private List<FormattedCharSequence> wrappedText(Font font, String text, int maxWidth) {
      return WrappedText.lines(font, text, maxWidth);
   }

   private int headerTextWidth() {
      int textX = this.x + 6;
      int textRight = this.section.hasToggle() ? this.headerSwitchX() - 8 : this.x + this.width - 6;
      return Math.max(1, textRight - textX);
   }

   private float calculateExpandedHeight() {
      if (this.children.isEmpty()) {
         return (float)this.headerHeight;
      } else {
         float totalChildHeight = (float)(this.headerHeight + 6 + 6);

         for (int i = 0; i < this.children.size(); i++) {
            totalChildHeight += (float)this.children.get(i).getHeight();
            if (i < this.children.size() - 1) {
               totalChildHeight += 4.0F;
            }
         }

         return totalChildHeight;
      }
   }

   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (mouseX >= (double)this.x && mouseX <= (double)(this.x + this.width) && mouseY >= (double)this.y && mouseY <= (double)(this.y + this.headerHeight)) {
         this.mouseDown = true;
         if (button == 0 && this.section.hasToggle() && BooleanComponent.isOverSwitch(mouseX, mouseY, this.headerSwitchX(), this.headerSwitchY())) {
            this.section.setEnabled(!this.section.isEnabled());
            return true;
         } else {
            if (!this.children.isEmpty()) {
               this.expanded = !this.expanded;
            }

            return true;
         }
      } else {
         if (this.expanded) {
            for (ConfigComponent child : this.children) {
               if (child.mouseClicked(mouseX, mouseY, button)) {
                  return true;
               }
            }
         }

         return false;
      }
   }

   public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
      for (ConfigComponent child : this.children) {
         if (child.mouseDragged(mouseX, mouseY, button, deltaX, deltaY)) {
            return true;
         }
      }

      return false;
   }

   public boolean mouseReleased(double mouseX, double mouseY, int button) {
      this.mouseDown = false;
      if (this.expanded) {
         for (ConfigComponent child : this.children) {
            if (child.mouseReleased(mouseX, mouseY, button)) {
               return true;
            }
         }
      }

      return false;
   }

   public boolean keyPressed(KeyEvent event) {
      if (this.expanded) {
         for (ConfigComponent child : this.children) {
            if (child.keyPressed(event)) {
               return true;
            }
         }
      }

      return false;
   }

   private void hideAllChildren() {
      for (ConfigComponent child : this.children) {
         child.hide();
      }
   }

   private void updateChildClipVisibility(ConfigComponent child, int clipTop, int clipBottom) {
      int effectiveClipTop = Math.max(clipTop, this.viewportClipTop);
      int effectiveClipBottom = Math.min(clipBottom, this.viewportClipBottom);
      child.updateClipVisibility(effectiveClipTop, effectiveClipBottom);
   }

   private void updateChildLayouts(Font font) {
      int childW = Math.max(1, this.width - 12);

      for (ConfigComponent child : this.children) {
         child.updateLabelLayout(font, childW);
      }
   }

   private int headerSwitchX() {
      return this.x + this.width - BooleanComponent.switchWidth() - 8;
   }

   private int headerSwitchY() {
      return this.y + Math.round((float)this.headerHeight / 2.0F) - BooleanComponent.switchHeight() / 2;
   }

   private float animateHeaderToggle(boolean enabled) {
      if (this.headerToggleAnim < 0.0F) {
         this.headerToggleAnim = enabled ? 1.0F : 0.0F;
      }

      this.headerToggleAnim = (this.headerToggleAnim * 4.0F + (enabled ? 1.0F : 0.0F)) / 5.0F;
      return this.headerToggleAnim;
   }

   @Generated
   public SettingSection getSection() {
      return this.section;
   }

   @Generated
   public void setExpanded(boolean expanded) {
      this.expanded = expanded;
   }

   @Generated
   public boolean isExpanded() {
      return this.expanded;
   }
}
