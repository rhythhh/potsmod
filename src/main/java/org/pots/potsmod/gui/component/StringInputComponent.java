package org.pots.potsmod.gui.component;

import java.util.List;
import lombok.Generated;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.util.FormattedCharSequence;
import org.pots.potsmod.config.setting.StringSetting;
import org.pots.potsmod.gui.GuiStyle;
import org.pots.potsmod.gui.theme.GuiTheme;
import org.pots.potsmod.render.Render2D;

public class StringInputComponent implements ConfigComponent {
   public static final int HEIGHT = 24;
   private static final int MIN_FIELD_WIDTH = 96;
   private static final int ROW_SIDE_PADDING = 4;
   private static final int LABEL_GAP = 10;
   private final StringSetting setting;
   private EditBox editBox;
   private int x;
   private int y;
   private int width;
   private int height = 24;

   public EditBox createEditBox(Font font, GuiTheme theme) {
      int inputHeight = Math.max(14, 9 + 3);
      this.editBox = new EditBox(font, 0, 0, 230, inputHeight, GuiStyle.styled(this.setting.getTitle()));
      this.editBox.setMaxLength(this.setting.getMaxLength());
      this.editBox.setBordered(false);
      this.editBox.setHeight(inputHeight);
      this.editBox.setTextColor(-1);
      this.editBox.setTextColorUneditable(-1);
      GuiStyle.applyFont(this.editBox, this.setting.getTitle());
      this.editBox.setValue(this.setting.format());
      this.editBox.setResponder(this.setting::tryParseAndSet);
      return this.editBox;
   }

   @Override
   public List<EditBox> createEditBoxes(Font font, GuiTheme theme) {
      return List.of(this.createEditBox(font, theme));
   }

   @Override
   public void setPosition(int x, int y, int width) {
      this.x = x;
      this.y = y;
      this.width = width;
   }

   @Override
   public int getHeight() {
      int fieldHeight = this.editBox != null ? this.editBox.getHeight() : 14;
      return Math.max(this.height, fieldHeight + 8);
   }

   @Override
   public void updateLabelLayout(Font font, int width) {
      this.width = width;
      int fieldHeight = this.editBox != null ? this.editBox.getHeight() : Math.max(14, 9 + 3);
      List<FormattedCharSequence> lines = WrappedText.lines(font, this.setting.getTitle(), this.labelMaxWidth(width));
      this.height = Math.max(WrappedText.rowHeight(font, lines, 24), fieldHeight + 8);
   }

   @Override
   public void render(GuiGraphics g, Font font, int mouseX, int mouseY, GuiTheme theme, int opacity) {
      this.updateLabelLayout(font, this.width);
      int textColor = -1;
      int rowHeight = this.getHeight();
      int centerY = this.y + rowHeight / 2;
      int fieldX = this.x + (int)((float)this.width * 0.45F);
      int fieldWidth = Math.max(96, this.x + this.width - 4 - fieldX);
      List<FormattedCharSequence> lines = WrappedText.lines(font, this.setting.getTitle(), this.labelMaxWidth(this.width));
      WrappedText.draw(g, font, lines, this.x + 1, WrappedText.centeredY(this.y, rowHeight, WrappedText.height(font, lines)), textColor);
      if (this.editBox != null) {
         int fieldHeight = this.editBox.getHeight();
         int fieldY = this.y + Math.max(0, (rowHeight - fieldHeight) / 2);
         int border = this.editBox.isFocused() ? theme.accentColor() : -14144708;
         Render2D.shaderRoundedSurface(g, fieldX, fieldY, fieldWidth, fieldHeight, 5, -15461090, border);
         boolean active = opacity > 10;
         this.editBox.visible = active;
         this.editBox.active = active;
         this.editBox.setEditable(active);
         if (!active && this.editBox.isFocused()) {
            this.editBox.setFocused(false);
         }

         if (!this.editBox.isFocused()) {
            this.editBox.setValue(this.setting.format());
            this.editBox.moveCursorToStart(false);
         }

         GuiStyle.layoutBorderlessEditBox(this.editBox, font, fieldX + 6, fieldY, fieldWidth - 12, fieldHeight);
      }
   }

   @Override
   public void updateClipVisibility(int clipTop, int clipBottom) {
      if (this.editBox != null) {
         int editY = this.y + Math.max(0, (this.getHeight() - this.editBox.getHeight()) / 2);
         int editBottom = editY + this.editBox.getHeight();
         boolean visible = editY >= clipTop && editBottom <= clipBottom;
         if (!visible) {
            this.hide();
         }
      }
   }

   @Override
   public void hide() {
      if (this.editBox != null) {
         this.editBox.setX(-300);
         this.editBox.setY(-300);
         this.editBox.setFocused(false);
         this.editBox.visible = false;
         this.editBox.active = false;
         this.editBox.setEditable(false);
      }
   }

   private int labelMaxWidth(int width) {
      return Math.max(1, (int)((float)width * 0.45F) - 10 - 1);
   }

   @Generated
   public StringInputComponent(StringSetting setting) {
      this.setting = setting;
   }

   @Generated
   public EditBox getEditBox() {
      return this.editBox;
   }
}
