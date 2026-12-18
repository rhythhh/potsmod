package org.pots.potsmod.gui.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.gui.GuiStyle;
import org.pots.potsmod.gui.render.UiRect;
import org.pots.potsmod.gui.theme.FarmGui;
import org.pots.potsmod.gui.theme.GuiTheme;
import org.pots.potsmod.models.bind.CustomBindEntry;
import org.pots.potsmod.render.Render2D;
import org.pots.potsmod.util.KeyUtil;
import org.pots.potsmod.util.ModSounds;

public class BindsManagerScreen extends Screen {
   public static final int MAX_BINDS = 50;
   private static final int COLOR_ACCENT = -2847952;
   private static final int COLOR_ACCENT_BRIGHT = -674491;
   private static final int COLOR_REMOVE = -38037;
   private static final int COLOR_EDIT = -10443270;
   private static final int COLOR_KEYBIND = -680437;
   private static double savedScroll = 0.0;
   private static double savedScrollTarget = 0.0;
   private final Screen parent;
   private final List<CustomBindEntry> binds = new ArrayList<>();
   private final List<EditBox> activeInputBoxes = new ArrayList<>();
   private BindsManagerLayout layout;
   private double scroll;
   private double scrollTarget;
   private boolean draggingScrollbar;
   private double scrollbarDragOffset;
   private String editingBindId = null;
   private EditBox titleEditBox = null;
   private String capturingBindId = null;

   public BindsManagerScreen(Screen parent) {
      super(Component.literal("Binds"));
      this.parent = parent;
      this.scroll = savedScroll;
      this.scrollTarget = savedScrollTarget;
   }

   protected void init() {
      this.layout = BindsManagerLayout.fromScreen(this.width, this.height);
      this.reloadBinds();
      this.rebuildInputs();
   }

   private void reloadBinds() {
      this.binds.clear();
      this.binds.addAll(PotsmodConfig.getData().getCustomBinds());
      this.clampScroll();
   }

   private void rebuildInputs() {
      for (EditBox box : this.activeInputBoxes) {
         this.removeWidget(box);
      }

      this.activeInputBoxes.clear();
      if (this.titleEditBox != null) {
         this.removeWidget(this.titleEditBox);
         this.titleEditBox = null;
      }

      if (this.editingBindId != null) {
         CustomBindEntry editing = this.getBindById(this.editingBindId);
         if (editing != null) {
            this.titleEditBox = new EditBox(this.font, 0, 0, 150, 16, GuiStyle.styled("Bind Name"));
            this.titleEditBox.setBordered(false);
            this.titleEditBox.setHeight(16);
            this.titleEditBox.setTextColor(-1);
            this.titleEditBox.setMaxLength(32);
            this.titleEditBox.setValue(editing.getName());
            this.titleEditBox.setResponder(val -> {
               editing.setName(val);
               PotsmodConfig.save();
            });
            this.addRenderableWidget(this.titleEditBox);
            this.titleEditBox.setFocused(true);
            this.setFocused(this.titleEditBox);
         } else {
            this.editingBindId = null;
         }
      }

      for (int i = 0; i < this.binds.size(); i++) {
         CustomBindEntry bind = this.binds.get(i);
         EditBox cmdBox = new EditBox(this.font, 0, 0, 100, 16, GuiStyle.styled("Command"));
         cmdBox.setBordered(false);
         cmdBox.setHeight(16);
         cmdBox.setTextColor(-1906448);
         cmdBox.setTextColorUneditable(-2097152001);
         cmdBox.setMaxLength(256);
         GuiStyle.applyFont(cmdBox, "Type command (without /)...");
         cmdBox.setValue(bind.getCommand());
         cmdBox.setResponder(val -> {
            String clean = val;

            while (clean.startsWith("/")) {
               clean = clean.substring(1);
            }

            bind.setCommand(clean);
            PotsmodConfig.save();
         });
         this.activeInputBoxes.add(cmdBox);
         this.addRenderableWidget(cmdBox);
      }
   }

   private CustomBindEntry getBindById(String id) {
      if (id == null) {
         return null;
      } else {
         for (CustomBindEntry b : this.binds) {
            if (id.equals(b.getId())) {
               return b;
            }
         }

         return null;
      }
   }

   public void render(@NotNull GuiGraphics g, int mouseX, int mouseY, float delta) {
      GuiTheme theme = FarmGui.PALETTE;
      this.updateScroll();
      FarmGui.toolFrame(
         g,
         this.font,
         this.layout.panelX(),
         this.layout.panelY(),
         this.layout.panelW(),
         this.layout.panelH(),
         "Command binds   /   " + this.binds.size() + "/50"
      );
      FarmGui.divider(g, this.layout.panelX() + 8, this.layout.listTop() - 3, this.layout.panelW() - 16);
      g.nextStratum();
      this.drawTopBar(g, mouseX, mouseY, theme);
      this.drawBinds(g, mouseX, mouseY, theme);
      this.drawScrollbar(g, theme);
      super.render(g, mouseX, mouseY, delta);
   }

   private void drawTopBar(GuiGraphics g, int mouseX, int mouseY, GuiTheme theme) {
      UiRect backBtn = this.layout.backButton();
      boolean backHovered = this.inside(backBtn, (double)mouseX, (double)mouseY);
      int backFill = backHovered ? Render2D.withAlpha(theme.secondary(), 250) : Render2D.withAlpha(theme.secondary(), 200);
      int backBorder = backHovered ? -1 : 1090519039;
      FarmGui.edge(g, backBtn.x(), backBtn.y(), backBtn.width(), backBtn.height(), 6, backFill, backBorder);
      String backLabel = "← Back";
      int blw = this.font.width(GuiStyle.styled(backLabel));
      int bly = backBtn.y() + (backBtn.height() - 9) / 2 + 1;
      g.drawString(this.font, GuiStyle.styled(backLabel), backBtn.x() + (backBtn.width() - blw) / 2, bly, backHovered ? -1 : theme.textColor(), false);
      UiRect addBtn = this.layout.addBindButton();
      boolean canAdd = this.binds.size() < 50;
      boolean addHovered = canAdd && this.inside(addBtn, (double)mouseX, (double)mouseY);
      int btnFill = !canAdd
         ? Render2D.withAlpha(theme.secondary(), 120)
         : (addHovered ? Render2D.withAlpha(-2847952, 60) : Render2D.withAlpha(theme.secondary(), 220));
      int btnBorder = !canAdd ? 587202559 : (addHovered ? -674491 : Render2D.withAlpha(-2847952, 140));
      int textColor = !canAdd ? Render2D.withAlpha(theme.trinaryText(), 120) : (addHovered ? -1 : -674491);
      FarmGui.edge(g, addBtn.x(), addBtn.y(), addBtn.width(), addBtn.height(), 6, btnFill, btnBorder);
      String label = "+ Add Bind";
      int labelW = this.font.width(GuiStyle.styled(label));
      int labelY = addBtn.y() + (addBtn.height() - 9) / 2 + 1;
      g.drawString(this.font, GuiStyle.styled(label), addBtn.x() + (addBtn.width() - labelW) / 2, labelY, textColor, false);
   }

   private void drawBinds(GuiGraphics g, int mouseX, int mouseY, GuiTheme theme) {
      int top = this.layout.listTop();
      int bottom = this.layout.listBottom();
      UiRect list = this.layout.listBounds();
      if (this.binds.isEmpty()) {
         FarmGui.emptyPage(
            g, this.font, list.x(), top, list.width(), bottom - top, FarmGui.Icon.KEYS, "No command binds yet", "Add a bind to pair a key with a command."
         );
      } else {
         g.enableScissor(list.x(), top, list.right(), bottom);

         for (int i = 0; i < this.binds.size(); i++) {
            CustomBindEntry bind = this.binds.get(i);
            UiRect row = this.layout.rowBounds(i, this.scroll);
            boolean visible = row.bottom() >= top && row.y() <= bottom;
            this.drawBindRow(g, bind, row, i, mouseX, mouseY, theme, visible);
         }

         g.disableScissor();
      }
   }

   private void drawBindRow(GuiGraphics g, CustomBindEntry bind, UiRect row, int index, int mouseX, int mouseY, GuiTheme theme, boolean visible) {
      boolean hovered = this.inside(row, (double)mouseX, (double)mouseY);
      int rowFill = hovered ? Render2D.withAlpha(theme.overlay(), 185) : theme.overlay();
      int rowBorder = Render2D.withAlpha(16777215, hovered ? 36 : 18);
      FarmGui.edge(g, row.x(), row.y(), row.width(), row.height(), 7, rowFill, rowBorder);
      int leftX = row.x() + 10;
      int firstRowY = row.y() + 6;
      int secondRowY = row.y() + 29;
      int rightMargin = row.right() - 8;
      int btnH = 16;
      boolean isCapturing = bind.getId().equals(this.capturingBindId);
      String keyDisplay = isCapturing ? "> Press Key <" : KeyUtil.getDisplayName(bind.getKey());
      int keyBtnW = Math.max(70, this.font.width(GuiStyle.styled(keyDisplay)) + 12);
      int keyBtnX = rightMargin - keyBtnW;
      UiRect keyRect = new UiRect(keyBtnX, firstRowY, keyBtnW, btnH);
      int removeW = this.font.width(GuiStyle.styled("Remove")) + 10;
      int removeX = keyBtnX - removeW - 5;
      UiRect removeRect = new UiRect(removeX, firstRowY, removeW, btnH);
      boolean isEditingName = bind.getId().equals(this.editingBindId);
      String editLabel = isEditingName ? "Done" : "Edit";
      int editW = this.font.width(GuiStyle.styled(editLabel)) + 10;
      int editX = removeX - editW - 5;
      UiRect editRect = new UiRect(editX, firstRowY, editW, btnH);
      int maxTitleW = editX - leftX - 10;
      if (isEditingName && this.titleEditBox != null) {
         this.titleEditBox.visible = visible && firstRowY >= this.layout.listTop() && firstRowY + 16 <= this.layout.listBottom();
         this.titleEditBox.active = this.titleEditBox.visible;
         this.titleEditBox.setX(leftX);
         this.titleEditBox.setY(firstRowY);
         this.titleEditBox.setWidth(Math.max(1, maxTitleW));
         FarmGui.edge(g, leftX - 3, firstRowY - 2, maxTitleW + 6, btnH + 4, 4, -15461090, -2847952);
      } else {
         String nameText = this.fit(bind.getName(), maxTitleW);
         g.drawString(this.font, GuiStyle.styled(nameText), leftX, firstRowY + 3, theme.textColor(), false);
      }

      boolean editHovered = this.inside(editRect, (double)mouseX, (double)mouseY);
      int editBg = editHovered ? Render2D.withAlpha(-10443270, 50) : Render2D.withAlpha(theme.secondary(), 200);
      int editBorder = Render2D.withAlpha(-10443270, editHovered ? 180 : 80);
      int editTextColor = isEditingName ? -674491 : (editHovered ? -1 : -10443270);
      FarmGui.edge(g, editRect.x(), editRect.y(), editRect.width(), editRect.height(), 4, editBg, editBorder);
      int ew = this.font.width(GuiStyle.styled(editLabel));
      g.drawString(this.font, GuiStyle.styled(editLabel), editRect.x() + (editRect.width() - ew) / 2, editRect.y() + 4, editTextColor, false);
      boolean removeHovered = this.inside(removeRect, (double)mouseX, (double)mouseY);
      int removeBg = removeHovered ? Render2D.withAlpha(-38037, 50) : Render2D.withAlpha(theme.secondary(), 200);
      int removeBorder = Render2D.withAlpha(-38037, removeHovered ? 180 : 80);
      int removeTextColor = removeHovered ? -1 : -38037;
      FarmGui.edge(g, removeRect.x(), removeRect.y(), removeRect.width(), removeRect.height(), 4, removeBg, removeBorder);
      int rw = this.font.width(GuiStyle.styled("Remove"));
      g.drawString(this.font, GuiStyle.styled("Remove"), removeRect.x() + (removeRect.width() - rw) / 2, removeRect.y() + 4, removeTextColor, false);
      boolean keyHovered = this.inside(keyRect, (double)mouseX, (double)mouseY);
      int keyBg = isCapturing
         ? Render2D.withAlpha(-680437, 60)
         : (keyHovered ? Render2D.withAlpha(theme.secondary(), 240) : Render2D.withAlpha(theme.secondary(), 200));
      int keyBorder = isCapturing ? -680437 : (keyHovered ? -1 : Render2D.withAlpha(16777215, 40));
      int keyTextColor = isCapturing ? -680437 : (keyHovered ? -1 : theme.textColor());
      FarmGui.edge(g, keyRect.x(), keyRect.y(), keyRect.width(), keyRect.height(), 4, keyBg, keyBorder);
      int kw = this.font.width(GuiStyle.styled(keyDisplay));
      g.drawString(this.font, GuiStyle.styled(keyDisplay), keyRect.x() + (keyRect.width() - kw) / 2, keyRect.y() + 4, keyTextColor, false);
      int slashW = this.font.width(GuiStyle.styled("/"));
      g.drawString(this.font, GuiStyle.styled("/"), leftX, secondRowY + 4, -674491, false);
      int inputX = leftX + slashW + 5;
      int inputW = row.width() - (inputX - row.x()) - 10;
      if (index < this.activeInputBoxes.size()) {
         EditBox cmdBox = this.activeInputBoxes.get(index);
         boolean boxFocused = cmdBox.isFocused();
         int boxFill = boxFocused ? -15461090 : -15131610;
         int boxBorder = boxFocused ? -2847952 : 637534207;
         FarmGui.edge(g, inputX - 4, secondRowY, inputW + 4, 18, 4, boxFill, boxBorder);
         cmdBox.visible = visible && secondRowY + 2 >= this.layout.listTop() && secondRowY + 17 <= this.layout.listBottom();
         cmdBox.active = cmdBox.visible;
         GuiStyle.layoutBorderlessEditBox(cmdBox, this.font, inputX, secondRowY + 2, inputW - 4, 14);
      }
   }

   private void drawScrollbar(GuiGraphics g, GuiTheme theme) {
      int maxScroll = this.maxScroll();
      if (maxScroll > 0) {
         UiRect track = this.layout.scrollTrack();
         UiRect thumb = this.layout.scrollThumb(maxScroll, this.scroll);
         int thumbX = track.x() + (track.width() - 2) / 2;
         g.fill(thumbX, thumb.y(), thumbX + 2, thumb.bottom(), theme.scrollbarColor());
      }
   }

   public boolean mouseClicked(@NotNull MouseButtonEvent click, boolean doubleClick) {
      double mouseX = click.x();
      double mouseY = click.y();
      int button = click.input();
      if (this.capturingBindId != null) {
         CustomBindEntry capturing = this.getBindById(this.capturingBindId);
         if (capturing != null) {
            if (button == 1) {
               capturing.setKey("");
               PotsmodConfig.save();
               this.capturingBindId = null;
               return true;
            }

            if (button >= 2) {
               Key mouseKey = Type.MOUSE.getOrCreate(button);
               capturing.setKey(mouseKey.getName());
               PotsmodConfig.save();
               this.capturingBindId = null;
               return true;
            }
         }

         this.capturingBindId = null;
         return true;
      } else if (button == 0 && this.inside(this.layout.backButton(), mouseX, mouseY)) {
         ModSounds.playClick();
         this.onClose();
         return true;
      } else if (button == 0 && this.inside(this.layout.addBindButton(), mouseX, mouseY)) {
         if (this.binds.size() < 50) {
            CustomBindEntry newBind = CustomBindEntry.createDefault(this.binds.size() + 1);
            PotsmodConfig.getData().getCustomBinds().add(newBind);
            PotsmodConfig.save();
            this.reloadBinds();
            this.rebuildInputs();
            this.scrollTarget = (double)(-this.maxScroll());
         }

         return true;
      } else if (button == 0 && this.grabScrollbar(mouseX, mouseY)) {
         return true;
      } else {
         if (button == 0 && mouseY >= (double)this.layout.listTop() && mouseY < (double)this.layout.listBottom()) {
            for (int i = 0; i < this.binds.size(); i++) {
               CustomBindEntry bind = this.binds.get(i);
               UiRect row = this.layout.rowBounds(i, this.scroll);
               if (this.inside(row, mouseX, mouseY)) {
                  int firstRowY = row.y() + 6;
                  int btnH = 16;
                  int rightMargin = row.right() - 8;
                  String keyDisplay = bind.getId().equals(this.capturingBindId) ? "> Press Key <" : KeyUtil.getDisplayName(bind.getKey());
                  int keyBtnW = Math.max(70, this.font.width(GuiStyle.styled(keyDisplay)) + 12);
                  int keyBtnX = rightMargin - keyBtnW;
                  UiRect keyRect = new UiRect(keyBtnX, firstRowY, keyBtnW, btnH);
                  int removeW = this.font.width(GuiStyle.styled("Remove")) + 10;
                  int removeX = keyBtnX - removeW - 5;
                  UiRect removeRect = new UiRect(removeX, firstRowY, removeW, btnH);
                  String editLabel = bind.getId().equals(this.editingBindId) ? "Done" : "Edit";
                  int editW = this.font.width(GuiStyle.styled(editLabel)) + 10;
                  int editX = removeX - editW - 5;
                  UiRect editRect = new UiRect(editX, firstRowY, editW, btnH);
                  if (this.inside(editRect, mouseX, mouseY)) {
                     if (bind.getId().equals(this.editingBindId)) {
                        this.editingBindId = null;
                     } else {
                        this.editingBindId = bind.getId();
                     }

                     this.rebuildInputs();
                     return true;
                  }

                  if (this.inside(removeRect, mouseX, mouseY)) {
                     PotsmodConfig.getData().getCustomBinds().removeIf(b -> b.getId().equals(bind.getId()));
                     PotsmodConfig.save();
                     if (bind.getId().equals(this.editingBindId)) {
                        this.editingBindId = null;
                     }

                     if (bind.getId().equals(this.capturingBindId)) {
                        this.capturingBindId = null;
                     }

                     this.reloadBinds();
                     this.rebuildInputs();
                     return true;
                  }

                  if (this.inside(keyRect, mouseX, mouseY)) {
                     this.capturingBindId = bind.getId();
                     return true;
                  }
               }
            }
         }

         return super.mouseClicked(click, doubleClick);
      }
   }

   public boolean mouseDragged(@NotNull MouseButtonEvent event, double deltaX, double deltaY) {
      if (this.draggingScrollbar) {
         this.dragScrollbarTo(event.y(), this.scrollbarDragOffset);
         return true;
      } else {
         return super.mouseDragged(event, deltaX, deltaY);
      }
   }

   public boolean mouseReleased(@NotNull MouseButtonEvent event) {
      if (this.draggingScrollbar) {
         this.draggingScrollbar = false;
         return true;
      } else {
         return super.mouseReleased(event);
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      if (this.layout.containsPanel(mouseX, mouseY)) {
         this.scrollTarget += verticalAmount * 28.0;
         this.clampScroll();
         return true;
      } else {
         return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
      }
   }

   public boolean keyPressed(@NotNull KeyEvent event) {
      if (this.capturingBindId == null) {
         if (event.key() == 256) {
            if (this.editingBindId != null) {
               this.editingBindId = null;
               this.rebuildInputs();
               return true;
            } else {
               this.onClose();
               return true;
            }
         } else if (event.key() == 257 && this.editingBindId != null) {
            this.editingBindId = null;
            this.rebuildInputs();
            return true;
         } else {
            return super.keyPressed(event);
         }
      } else {
         CustomBindEntry capturing = this.getBindById(this.capturingBindId);
         if (capturing != null) {
            if (event.key() == 256) {
               this.capturingBindId = null;
               return true;
            }

            if (event.key() != 259 && event.key() != 261) {
               Key key = InputConstants.getKey(event);
               capturing.setKey(key.getName());
            } else {
               capturing.setKey("");
            }

            PotsmodConfig.save();
         }

         this.capturingBindId = null;
         return true;
      }
   }

   public boolean charTyped(@NotNull CharacterEvent event) {
      return this.capturingBindId != null ? true : super.charTyped(event);
   }

   public void removed() {
      savedScroll = this.scroll;
      savedScrollTarget = this.scrollTarget;
      super.removed();
   }

   public void onClose() {
      this.draggingScrollbar = false;
      this.capturingBindId = null;
      this.editingBindId = null;
      PotsmodConfig.save();
      this.minecraft.setScreen(this.parent);
   }

   public boolean isPauseScreen() {
      return false;
   }

   private boolean grabScrollbar(double mouseX, double mouseY) {
      int maxScroll = this.maxScroll();
      if (maxScroll > 0 && this.inside(this.layout.scrollTrack(), mouseX, mouseY)) {
         UiRect thumb = this.layout.scrollThumb(maxScroll, this.scroll);
         this.draggingScrollbar = true;
         this.scrollbarDragOffset = this.inside(thumb, mouseX, mouseY) ? mouseY - (double)thumb.y() : (double)thumb.height() / 2.0;
         this.dragScrollbarTo(mouseY, this.scrollbarDragOffset);
         return true;
      } else {
         return false;
      }
   }

   private void dragScrollbarTo(double mouseY, double thumbOffset) {
      int maxScroll = this.maxScroll();
      if (maxScroll <= 0) {
         this.scroll = this.scrollTarget = 0.0;
         this.draggingScrollbar = false;
      } else {
         UiRect track = this.layout.scrollTrack();
         int height = this.layout.thumbHeight(maxScroll);
         double travel = Math.max(1.0, (double)(track.height() - height));
         double thumbTop = mouseY - thumbOffset;
         double progress = (thumbTop - (double)track.y()) / travel;
         progress = Math.clamp(progress, 0.0, 1.0);
         this.scroll = this.scrollTarget = (double)(-maxScroll) * progress;
      }
   }

   private void updateScroll() {
      this.scroll = this.scroll + (this.scrollTarget - this.scroll) * 0.35;
      if (Math.abs(this.scrollTarget - this.scroll) < 0.2) {
         this.scroll = this.scrollTarget;
      }

      this.clampScroll();
   }

   private void clampScroll() {
      int maxScroll = this.maxScroll();
      this.scrollTarget = Math.clamp(this.scrollTarget, (double)(-maxScroll), 0.0);
      this.scroll = Math.clamp(this.scroll, (double)(-maxScroll), 0.0);
   }

   private int maxScroll() {
      return this.layout.maxScroll(this.binds.size());
   }

   private boolean inside(UiRect rect, double mouseX, double mouseY) {
      return mouseX >= (double)rect.x() && mouseX <= (double)rect.right() && mouseY >= (double)rect.y() && mouseY <= (double)rect.bottom();
   }

   private String fit(String text, int maxWidth) {
      if (this.font.width(GuiStyle.styled(text)) <= maxWidth) {
         return text;
      } else {
         String trimmed = text;

         while (!trimmed.isEmpty() && this.font.width(GuiStyle.styled(trimmed + "...")) > maxWidth) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
         }

         return trimmed + "...";
      }
   }

   private void drawBig(GuiGraphics g, Component text, int x, int y, float scale, int color) {
      g.pose().pushMatrix();
      g.pose().translate((float)x, (float)y);
      g.pose().scale(scale, scale);
      g.drawString(this.font, text, 0, 0, color, false);
      g.pose().popMatrix();
   }
}
