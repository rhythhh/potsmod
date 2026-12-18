package org.pots.potsmod.gui.component;

import java.util.ArrayList;
import java.util.List;
import lombok.Generated;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.util.FormattedCharSequence;
import org.pots.potsmod.config.PotsmodConfig;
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
import org.pots.potsmod.gui.GuiStyle;
import org.pots.potsmod.gui.animation.Animation;
import org.pots.potsmod.gui.animation.Easing;
import org.pots.potsmod.render.Render2D;
import org.pots.potsmod.util.FeatureHelpManager;
import org.pots.potsmod.util.ModSounds;

public class SettingCard {
   private final String id;
   private final String title;
   private final String description;
   private final String sectionHeader;
   private final SettingSection section;
   private final ConfigSetting<?> setting;
   private final List<SettingCard> subCards = new ArrayList<>();
   private boolean subExpanded;
   private final Animation toggleAnim = new Animation(Easing.EASE_OUT_EXPO, 120L);
   private DropdownControl dropdown;
   private KeybindChip keybind;
   private NumberStepper stepper;
   private SliderControl slider;
   private EditBox editBox;
   private int x;
   private int y;
   private int width;
   private int height = 34;
   private int headerHeight = 34;

   public static SettingCard ofSection(SettingSection sec, String sectionLabel) {
      return new SettingCard(sec, sectionLabel);
   }

   public static SettingCard ofSetting(ConfigSetting<?> set, String sectionLabel) {
      return new SettingCard(set, sectionLabel);
   }

   private SettingCard(SettingSection sec, String sectionLabel) {
      this.section = sec;
      this.setting = null;
      this.id = sec.id();
      this.title = sec.title();
      this.description = sec.description();
      this.sectionHeader = sectionLabel;
      this.toggleAnim.setValue(sec.hasToggle() && sec.isEnabled() ? 1.0 : 0.0);

      for (ConfigSetting<?> sub : sec.settings()) {
         this.subCards.add(ofSetting(sub, null));
      }
   }

   private SettingCard(ConfigSetting<?> set, String sectionLabel) {
      this.section = null;
      this.setting = set;
      this.id = set.getId();
      this.title = set.getTitle();
      this.description = set.getDescription();
      this.sectionHeader = sectionLabel;
      if (set instanceof BooleanSetting bool) {
         this.toggleAnim.setValue(Boolean.TRUE.equals(bool.get()) ? 1.0 : 0.0);
      } else if (set instanceof ChoiceSetting choice) {
         this.dropdown = new DropdownControl(choice);
      } else if (set instanceof KeybindSetting kb) {
         this.keybind = new KeybindChip(kb);
      } else if (set instanceof IntSetting || set instanceof FloatSetting) {
         if (set instanceof IntSetting is && is.getMax() - is.getMin() <= 10) {
            this.stepper = new NumberStepper(set);
            return;
         }

         this.slider = new SliderControl(set);
      }
   }

   public void initEditBoxes(Font font, List<EditBox> container) {
      if (this.setting instanceof StringSetting str) {
         int h = Math.max(14, 9 + 3);
         this.editBox = new EditBox(font, 0, 0, 70, h, GuiStyle.styled(this.title));
         this.editBox.setMaxLength(512);
         this.editBox.setBordered(false);
         this.editBox.setHeight(h);
         this.editBox.setTextColor(-1);
         GuiStyle.applyFont(this.editBox, this.title);
         this.editBox.setValue(str.format());
         this.editBox.setResponder(str::tryParseAndSet);
         container.add(this.editBox);
      }

      for (SettingCard sub : this.subCards) {
         sub.initEditBoxes(font, container);
      }
   }

   public int calculateHeight(Font font, int cardWidth) {
      this.width = cardWidth;
      int controlW = this.computeControlWidth(font);
      int maxTextW = Math.max(50, cardWidth - controlW - 20 - 10);
      List<FormattedCharSequence> titleLines = this.title != null && !this.title.isBlank() ? WrappedText.lines(font, this.title, maxTextW) : List.of();
      int titleH = titleLines.isEmpty() ? 9 : titleLines.size() * 9;
      List<FormattedCharSequence> descLines = this.description != null && !this.description.isBlank()
         ? WrappedText.lines(font, this.description, maxTextW)
         : List.of();
      int textH = titleH;
      if (!descLines.isEmpty()) {
         textH = titleH + 2 + descLines.size() * (9 - 1);
      }

      int baseH = Math.max(34, textH + 16);
      this.headerHeight = baseH;
      if (this.subExpanded && !this.subCards.isEmpty()) {
         int subTotal = 6;

         for (SettingCard sub : this.subCards) {
            subTotal += sub.calculateHeight(font, cardWidth - 12) + 5;
         }

         baseH += subTotal;
      }

      this.height = baseH;
      return baseH;
   }

   private int computeControlWidth(Font font) {
      int w = 24;
      if (this.section != null) {
         if (this.section.hasToggle()) {
            w += 32;
         }

         return Math.max(46, w);
      } else if (this.setting instanceof BooleanSetting) {
         return 48;
      } else if (this.dropdown != null) {
         return 104;
      } else if (this.keybind != null) {
         return this.keybind.getWidth(font) + 24;
      } else if (this.stepper != null) {
         return 84;
      } else if (this.slider != null) {
         return 104;
      } else if (this.editBox != null) {
         return 124;
      } else if (this.setting instanceof ButtonSetting btn) {
         String txt = btn.getButtonText() != null ? btn.getButtonText() : "Action";
         return Math.max(50, font.width(GuiStyle.styled(txt)) + 12) + 24;
      } else {
         return this.setting instanceof ColorSetting ? 54 : 64;
      }
   }

   public void setPosition(int x, int y, int width) {
      this.x = x;
      this.y = y;
      this.width = width;
   }

   public void render(GuiGraphics g, Font font, int mouseX, int mouseY) {
      boolean hovered = mouseX >= this.x && mouseX <= this.x + this.width && mouseY >= this.y && mouseY <= this.y + this.height;
      int bg = hovered ? -13688296 : -14411245;
      int border = hovered ? 1441114187 : 634690373;
      Render2D.shaderRoundedSurface(g, this.x, this.y, this.width, this.height, 6, bg, border);
      g.fill(this.x + 2, this.y + 1, this.x + this.width - 2, this.y + 2, 419430399);
      g.fill(this.x + 2, this.y + this.height - 2, this.x + this.width - 2, this.y + this.height - 1, 805306368);
      if (hovered) {
         g.fill(this.x + 1, this.y + 4, this.x + 3, this.y + this.height - 4, GuiStyle.configuredTheme(1.0).accentColor());
      }

      int controlW = this.computeControlWidth(font);
      int maxTextW = Math.max(50, this.width - controlW - 20 - 10);
      int textX = this.x + 10;
      int textY = this.y + 8;

      for (FormattedCharSequence line : WrappedText.lines(font, this.title, maxTextW)) {
         g.drawString(font, line, textX, textY, -2588, false);
         textY += 9;
      }

      textY += 2;
      if (this.description != null && !this.description.isBlank()) {
         for (FormattedCharSequence line : WrappedText.lines(font, this.description, maxTextW)) {
            g.drawString(font, line, textX, textY, -5928075, false);
            textY += 9 - 1;
         }
      }

      int controlRight = this.x + this.width - 10;
      int centerY = this.y + this.headerHeight / 2;
      this.renderControl(g, font, controlRight, centerY, mouseX, mouseY);
      if (this.subExpanded && !this.subCards.isEmpty()) {
         int subY = this.y + this.headerHeight + 2;
         Render2D.horizontalLine(g, this.x + 8, subY - 4, this.width - 16, 579557677);

         for (SettingCard sub : this.subCards) {
            sub.setPosition(this.x + 6, subY, this.width - 12);
            sub.render(g, font, mouseX, mouseY);
            subY += sub.getHeight() + 5;
         }
      }
   }

   public String getHoveredExplanation(int mx, int my) {
      if (this.subExpanded) {
         for (SettingCard sub : this.subCards) {
            String subExp = sub.getHoveredExplanation(mx, my);
            if (subExp != null) {
               return subExp;
            }
         }
      }

      int activeH = this.subExpanded ? this.headerHeight : this.height;
      if (mx >= this.x && mx <= this.x + this.width && my >= this.y && my <= this.y + activeH) {
         int infoX = this.x + this.width - 10 - 10;
         int infoY = this.y + this.headerHeight / 2;
         int distSq = (mx - infoX) * (mx - infoX) + (my - infoY) * (my - infoY);
         return distSq <= 64 ? FeatureHelpManager.getExplanation(this.id, this.title, this.description) : null;
      } else {
         return null;
      }
   }

   private void renderControl(GuiGraphics g, Font font, int rightX, int centerY, int mx, int my) {
      int infoX = rightX - 6;
      boolean infoHovered = (mx - infoX) * (mx - infoX) + (my - centerY) * (my - centerY) <= 64;
      int circleBg = infoHovered ? -13294568 : -14937074;
      int circleBorder = infoHovered ? -674491 : 1441114187;
      Render2D.shaderRoundedSurface(g, infoX - 6, centerY - 6, 12, 12, 6, circleBg, circleBorder);
      String infoChar = "i";
      int iw = font.width(infoChar);
      int infoColor = infoHovered ? -2588 : -5928075;
      g.drawString(font, infoChar, infoX - iw / 2, centerY - 9 / 2 + 1, infoColor, false);
      rightX -= 16;
      if (this.section != null) {
         if (this.section.hasToggle()) {
            this.toggleAnim.run(this.section.isEnabled() ? 1.0 : 0.0);
            ToggleSwitch.render(g, rightX - 24, centerY - 6, (float)this.toggleAnim.getValue());
         }
      } else if (this.setting instanceof BooleanSetting bool) {
         this.toggleAnim.run(Boolean.TRUE.equals(bool.get()) ? 1.0 : 0.0);
         ToggleSwitch.render(g, rightX - 24, centerY - 6, (float)this.toggleAnim.getValue());
      } else if (this.dropdown != null) {
         int dw = 80;
         this.dropdown.setPosition(rightX - dw, centerY - 9, dw);
         this.dropdown.renderButton(g, font, mx, my);
      } else if (this.keybind != null) {
         int kw = this.keybind.getWidth(font);
         this.keybind.setPosition(rightX - kw, centerY - 8, kw);
         this.keybind.render(g, font, mx, my);
      } else if (this.stepper != null) {
         int sw = 60;
         this.stepper.setPosition(rightX - sw, centerY - 7, sw);
         this.stepper.render(g, font, mx, my);
      } else if (this.slider != null) {
         int slw = 80;
         this.slider.setPosition(rightX - slw, centerY - 8, slw);
         this.slider.render(g, font, mx, my);
      } else if (this.editBox != null) {
         int ew = Math.min(130, Math.max(70, this.width - 20 - 90));
         int eh = this.editBox.getHeight();
         int ey = centerY - eh / 2;
         int ex = rightX - ew;
         Render2D.shaderRoundedSurface(g, ex, ey, ew, eh, 4, -14937074, this.editBox.isFocused() ? -1726389 : 901085762);
         GuiStyle.layoutBorderlessEditBox(this.editBox, font, ex + 4, ey, ew - 8, eh);
         this.editBox.setVisible(true);
         this.editBox.render(g, mx, my, 0.0F);
      } else if (this.setting instanceof ButtonSetting btn) {
         String txt = btn.getButtonText() != null ? btn.getButtonText() : "Action";
         int tw = Minecraft.getInstance().font.width(GuiStyle.styled(txt));
         int bw = Math.max(50, tw + 12);
         int bh = 16;
         int bx = rightX - bw;
         int by = centerY - bh / 2;
         boolean bhov = mx >= bx && mx <= bx + bw && my >= by && my <= by + bh;
         Render2D.shaderRoundedSurface(g, bx, by, bw, bh, 4, bhov ? -14279660 : -14937074, bhov ? 1441114187 : 901085762);
         g.drawString(font, GuiStyle.styled(txt), bx + (bw - tw) / 2, by + (bh - 9) / 2 + 1, -2588, false);
      } else {
         if (this.setting instanceof ColorSetting col) {
            int cw = 28;
            int ch = 14;
            int cx = rightX - cw;
            int cy = centerY - ch / 2;
            Render2D.shaderRoundedSurface(g, cx, cy, cw, ch, 4, col.get() | 0xFF000000, 901085762);
         }
      }
   }

   public boolean mouseClicked(double mx, double my, int button) {
      if (this.subExpanded) {
         for (SettingCard sub : this.subCards) {
            if (sub.mouseClicked(mx, my, button)) {
               return true;
            }
         }
      }

      int activeH = this.subExpanded ? this.headerHeight : this.height;
      if (mx < (double)this.x || mx > (double)(this.x + this.width) || my < (double)this.y || my > (double)(this.y + activeH)) {
         return false;
      } else if (this.dropdown != null && this.dropdown.mouseClicked(mx, my, button)) {
         return true;
      } else if (this.keybind != null && this.keybind.mouseClicked(mx, my, button)) {
         return true;
      } else if (this.stepper != null && this.stepper.mouseClicked(mx, my, button)) {
         return true;
      } else if (this.slider != null && this.slider.mouseClicked(mx, my, button)) {
         return true;
      } else {
         int controlRight = this.x + this.width - 10;
         int centerY = this.y + this.headerHeight / 2;
         int infoX = controlRight - 6;
         if ((mx - (double)infoX) * (mx - (double)infoX) + (my - (double)centerY) * (my - (double)centerY) <= 64.0) {
            ModSounds.playClick();
            return true;
         } else {
            controlRight -= 16;
            if (this.section != null) {
               if (this.section.hasToggle()) {
                  int swX = controlRight - 24;
                  int swY = centerY - 6;
                  if (mx >= (double)(swX - 4) && mx <= (double)(swX + 24 + 4) && my >= (double)(swY - 4) && my <= (double)(swY + 12 + 4)) {
                     this.section.setEnabled(!this.section.isEnabled());
                     PotsmodConfig.save();
                     PotsmodConfig.applyFeatureStates();
                     return true;
                  }
               }

               if (!this.subCards.isEmpty()) {
                  this.subExpanded = !this.subExpanded;
                  return true;
               } else if (this.section.hasToggle()) {
                  this.section.setEnabled(!this.section.isEnabled());
                  PotsmodConfig.save();
                  PotsmodConfig.applyFeatureStates();
                  return true;
               } else {
                  return false;
               }
            } else if (this.setting instanceof BooleanSetting bool) {
               bool.set(Boolean.valueOf(!Boolean.TRUE.equals(bool.get())));
               return true;
            } else {
               if (this.setting instanceof ButtonSetting btn) {
                  String txt = btn.getButtonText() != null ? btn.getButtonText() : "Action";
                  int tw = Minecraft.getInstance().font.width(GuiStyle.styled(txt));
                  int bw = Math.max(50, tw + 12);
                  int bh = 16;
                  int bx = controlRight - bw;
                  int by = centerY - bh / 2;
                  if (mx >= (double)bx && mx <= (double)(bx + bw) && my >= (double)by && my <= (double)(by + bh)) {
                     if (btn.getAction() != null) {
                        btn.getAction().run();
                     }

                     return true;
                  }
               }

               return false;
            }
         }
      }
   }

   public boolean mouseReleased(double mx, double my, int button) {
      if (this.slider != null && this.slider.mouseReleased(mx, my, button)) {
         return true;
      } else {
         if (this.subExpanded) {
            for (SettingCard sub : this.subCards) {
               if (sub.mouseReleased(mx, my, button)) {
                  return true;
               }
            }
         }

         return false;
      }
   }

   public void mouseDragged(double mx, double my, int button) {
      if (this.slider != null) {
         this.slider.mouseDragged(mx, my, button);
      }

      if (this.subExpanded) {
         for (SettingCard sub : this.subCards) {
            sub.mouseDragged(mx, my, button);
         }
      }
   }

   public boolean keyPressed(KeyEvent event) {
      if (this.keybind != null && this.keybind.keyPressed(event)) {
         return true;
      } else {
         if (this.subExpanded) {
            for (SettingCard sub : this.subCards) {
               if (sub.keyPressed(event)) {
                  return true;
               }
            }
         }

         return false;
      }
   }

   public DropdownControl getOpenDropdown() {
      if (this.dropdown != null && this.dropdown.isOpen()) {
         return this.dropdown;
      } else {
         if (this.subExpanded) {
            for (SettingCard sub : this.subCards) {
               DropdownControl dd = sub.getOpenDropdown();
               if (dd != null) {
                  return dd;
               }
            }
         }

         return null;
      }
   }

   @Generated
   public String getId() {
      return this.id;
   }

   @Generated
   public String getTitle() {
      return this.title;
   }

   @Generated
   public String getDescription() {
      return this.description;
   }

   @Generated
   public String getSectionHeader() {
      return this.sectionHeader;
   }

   @Generated
   public List<SettingCard> getSubCards() {
      return this.subCards;
   }

   @Generated
   public boolean isSubExpanded() {
      return this.subExpanded;
   }

   @Generated
   public int getHeight() {
      return this.height;
   }
}
