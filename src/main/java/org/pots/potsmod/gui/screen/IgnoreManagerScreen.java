package org.pots.potsmod.gui.screen;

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
import org.pots.potsmod.features.IgnoreFeature;
import org.pots.potsmod.gui.GuiStyle;
import org.pots.potsmod.gui.render.UiRect;
import org.pots.potsmod.gui.theme.FarmGui;
import org.pots.potsmod.gui.theme.GuiTheme;
import org.pots.potsmod.models.ignore.IgnorePlayerEntry;
import org.pots.potsmod.models.ignore.IgnorePlayerMode;
import org.pots.potsmod.render.Render2D;
import org.pots.potsmod.util.ModSounds;

public class IgnoreManagerScreen extends Screen {
   private static final int FAVOURITE_COLOR = -11930;
   private static final int AVOID_COLOR = -38037;
   private static final int IGNORE_ON_COLOR = -34182;
   private static final int IGNORE_OFF_COLOR = -10366060;
   private static String savedSearchQuery = "";
   private static double savedScroll = 0.0;
   private static double savedScrollTarget = 0.0;
   private final Screen parent;
   private final IgnoreFeature feature;
   private final List<IgnorePlayerEntry> players = new ArrayList<>();
   private EditBox searchBox;
   private IgnoreManagerLayout layout;
   private String searchQuery = "";
   private double scroll;
   private double scrollTarget;
   private boolean draggingScrollbar;
   private double scrollbarDragOffset;
   private int featureRevision = -1;

   public IgnoreManagerScreen(Screen parent, IgnoreFeature feature) {
      super(Component.literal("Ignore Manager"));
      this.parent = parent;
      this.feature = feature;
      this.searchQuery = savedSearchQuery != null ? savedSearchQuery : "";
      this.scroll = savedScroll;
      this.scrollTarget = savedScrollTarget;
   }

   protected void init() {
      this.layout = IgnoreManagerLayout.fromScreen(this.width, this.height);
      this.searchBox = new EditBox(this.font, 0, 0, 170, 22, GuiStyle.styled("Search"));
      this.searchBox.setBordered(false);
      this.searchBox.setHeight(22);
      this.searchBox.setTextColor(-1);
      this.searchBox.setTextColorUneditable(-2097152001);
      this.searchBox.setCanLoseFocus(true);
      GuiStyle.applyFont(this.searchBox, "Search...");
      this.searchBox.setValue(this.searchQuery);
      this.searchBox.setResponder(value -> {
         this.searchQuery = value;
         this.scroll = this.scrollTarget = 0.0;
         this.reloadPlayers();
      });
      this.searchBox.setFocused(false);
      this.addRenderableWidget(this.searchBox);
      this.setFocused(null);
      this.reloadPlayers();
      this.clampScroll();
   }

   public void render(@NotNull GuiGraphics g, int mouseX, int mouseY, float delta) {
      GuiTheme theme = FarmGui.PALETTE;
      this.reloadIfNeeded();
      this.updateScroll();
      FarmGui.toolFrame(
         g,
         this.font,
         this.layout.panelX(),
         this.layout.panelY(),
         this.layout.panelW(),
         this.layout.panelH(),
         "Player ledger   /   " + this.players.size() + " shown"
      );
      FarmGui.divider(g, this.layout.panelX() + 8, this.layout.listTop() - 3, this.layout.panelW() - 16);
      g.nextStratum();
      this.drawTopBar(g, mouseX, mouseY, theme);
      this.drawPlayers(g, mouseX, mouseY, theme);
      this.drawScrollbar(g, theme);
      super.render(g, mouseX, mouseY, delta);
      this.drawStarTooltip(g, mouseX, mouseY, theme);
   }

   private void drawTopBar(GuiGraphics g, int mouseX, int mouseY, GuiTheme theme) {
      this.drawBackButton(g, mouseX, mouseY, theme);
      this.drawUnignoreAll(g, mouseX, mouseY, theme);
      this.drawSearch(g, mouseX, mouseY, theme);
   }

   private void drawBackButton(GuiGraphics g, int mouseX, int mouseY, GuiTheme theme) {
      UiRect button = this.layout.backBounds();
      boolean hovered = this.inside(button, (double)mouseX, (double)mouseY);
      int fill = hovered ? Render2D.withAlpha(theme.secondary(), 250) : Render2D.withAlpha(theme.secondary(), 200);
      int border = hovered ? -1 : 1090519039;
      FarmGui.edge(g, button.x(), button.y(), button.width(), button.height(), 6, fill, border);
      String label = "← Back";
      int labelW = this.font.width(GuiStyle.styled(label));
      int labelY = button.y() + (button.height() - 9) / 2 + 1;
      g.drawString(this.font, GuiStyle.styled(label), button.x() + (button.width() - labelW) / 2, labelY, hovered ? -1 : theme.textColor(), false);
   }

   private void drawUnignoreAll(GuiGraphics g, int mouseX, int mouseY, GuiTheme theme) {
      UiRect button = this.unignoreBounds();
      boolean active = this.feature.hasIgnoredPlayers();
      boolean hovered = active && this.inside(button, (double)mouseX, (double)mouseY);
      int stateColor = active ? -34182 : theme.trinaryText();
      int fill = hovered ? Render2D.withAlpha(stateColor, 44) : Render2D.withAlpha(theme.secondary(), active ? 196 : 150);
      int border = Render2D.withAlpha(stateColor, active ? (hovered ? 140 : 82) : 42);
      int textColor = active ? stateColor : Render2D.withAlpha(theme.trinaryText(), 150);
      FarmGui.edge(g, button.x(), button.y(), button.width(), button.height(), 6, fill, border);
      String label = "Unignore All";
      int labelW = this.font.width(GuiStyle.styled(label));
      int labelY = button.y() + (button.height() - 9) / 2 + 1;
      g.drawString(this.font, GuiStyle.styled(label), button.x() + (button.width() - labelW) / 2, labelY, textColor, false);
   }

   private void drawSearch(GuiGraphics g, int mouseX, int mouseY, GuiTheme theme) {
      UiRect search = this.searchBounds();
      boolean hovered = this.inside(search, (double)mouseX, (double)mouseY);
      int fill = this.searchBox.isFocused()
         ? Render2D.withAlpha(theme.secondary(), 245)
         : (hovered ? Render2D.withAlpha(theme.secondary(), 228) : Render2D.withAlpha(theme.secondary(), 214));
      int border = this.searchBox.isFocused() ? Render2D.withAlpha(theme.accentColor(), 105) : 553648127;
      FarmGui.edge(g, search.x(), search.y(), search.width(), search.height(), 7, fill, border);
      Render2D.circle(
         g, search.x() + 11, search.y() + search.height() / 2, 4, this.searchBox.isFocused() ? Render2D.withAlpha(theme.accentColor(), 220) : 1728053247
      );
      GuiStyle.layoutBorderlessEditBox(this.searchBox, this.font, search.x() + 21, search.y() + 1, search.width() - 28, search.height());
      this.searchBox.visible = true;
      this.searchBox.active = true;
      this.searchBox.setEditable(true);
   }

   private void drawPlayers(GuiGraphics g, int mouseX, int mouseY, GuiTheme theme) {
      int top = this.listTop();
      int bottom = this.layout.listBottom();
      UiRect list = this.layout.listBounds();
      if (this.players.isEmpty()) {
         FarmGui.emptyPage(
            g,
            this.font,
            list.x(),
            top,
            list.width(),
            bottom - top,
            FarmGui.Icon.IGNORE,
            this.searchQuery.isBlank() ? "Your player ledger is empty" : "No matching players",
            this.searchQuery.isBlank() ? "Tracked names will appear here." : "Try a different spelling."
         );
      } else {
         g.enableScissor(list.x(), top, list.right(), bottom);
         double rowY = (double)top + this.scroll;

         for (IgnorePlayerEntry player : this.players) {
            UiRect bounds = new UiRect(list.x(), (int)Math.round(rowY), list.width(), 32);
            if (bounds.bottom() >= top && bounds.y() < bottom) {
               this.drawPlayer(g, player, bounds, mouseX, mouseY, theme);
            }

            rowY += 37.0;
         }

         g.disableScissor();
      }
   }

   private void drawPlayer(GuiGraphics g, IgnorePlayerEntry player, UiRect bounds, int mouseX, int mouseY, GuiTheme theme) {
      boolean hovered = this.inside(bounds, (double)mouseX, (double)mouseY);
      int modeColor = this.starColor(player.mode(), theme);
      int rowFill = hovered ? Render2D.withAlpha(theme.overlay(), 185) : theme.overlay();
      int rowBorder = Render2D.withAlpha(16777215, hovered ? 34 : 16);
      FarmGui.edge(g, bounds.x(), bounds.y(), bounds.width(), bounds.height(), 7, rowFill, rowBorder);
      UiRect star = this.starBounds(bounds);
      int starFill = Render2D.withAlpha(modeColor, player.mode() == IgnorePlayerMode.NONE ? 20 : 38);
      int starBorder = Render2D.withAlpha(modeColor, player.mode() == IgnorePlayerMode.NONE ? 46 : 90);
      UiRect starButton = new UiRect(star.x() + 8, star.y() + 6, 20, 20);
      FarmGui.edge(g, starButton.x(), starButton.y(), starButton.width(), starButton.height(), 6, starFill, starBorder);
      Component starText = GuiStyle.styled("★");
      int starWidth = this.font.width(starText);
      float starTextX = (float)starButton.x() + (float)starButton.width() / 2.0F - (float)starWidth / 2.0F + 0.5F;
      float starTextY = (float)starButton.y() + (float)starButton.height() / 2.0F - 9.0F / 2.0F + 0.5F;
      this.drawStringAt(g, starText, starTextX, starTextY, modeColor);
      int nameX = bounds.x() + 38 + 6;
      int nameMaxW = bounds.width() - 38 - 96 - 22;
      String displayName = this.fit(player.playerName(), nameMaxW);
      g.drawString(this.font, GuiStyle.styled(displayName), nameX, bounds.y() + 11, theme.textColor(), false);
      UiRect ignore = this.ignoreBounds(bounds);
      boolean ignored = player.ignored();
      boolean buttonHovered = this.inside(ignore, (double)mouseX, (double)mouseY);
      int stateColor = ignored ? -34182 : -10366060;
      int buttonFill = buttonHovered ? Render2D.withAlpha(stateColor, 44) : Render2D.withAlpha(theme.secondary(), 196);
      int buttonBorder = Render2D.withAlpha(stateColor, buttonHovered ? 150 : 92);
      FarmGui.edge(g, ignore.x(), ignore.y(), ignore.width(), ignore.height(), 6, buttonFill, buttonBorder);
      String label = ignored ? "Ignored" : "Ignore";
      int labelW = this.font.width(GuiStyle.styled(label));
      int labelY = ignore.y() + (ignore.height() - 9) / 2 + 1;
      g.drawString(this.font, GuiStyle.styled(label), ignore.x() + (ignore.width() - labelW) / 2, labelY, stateColor, false);
   }

   private void drawScrollbar(GuiGraphics g, GuiTheme theme) {
      int maxScroll = this.maxScroll();
      if (maxScroll > 0) {
         UiRect track = this.scrollTrack();
         UiRect thumb = this.scrollThumb(maxScroll);
         int thumbX = track.x() + (track.width() - 1) / 2;
         g.fill(thumbX, thumb.y(), thumbX + 1, thumb.bottom(), theme.scrollbarColor());
      }
   }

   private void drawStarTooltip(GuiGraphics g, int mouseX, int mouseY, GuiTheme theme) {
      if (mouseY >= this.listTop() && mouseY <= this.layout.listBottom()) {
         for (int i = 0; i < this.players.size(); i++) {
            IgnorePlayerEntry player = this.players.get(i);
            UiRect bounds = this.playerBounds(i);
            if (this.inside(this.starBounds(bounds), (double)mouseX, (double)mouseY)) {
               String[] lines = player.modeEditable()
                  ? new String[]{"Left click: Favourite", "Middle click: Reset", "Right click: Avoid"}
                  : new String[]{"Left click: Favourite", "Middle click: Reset", "Right click: Avoid", "Locked: chat-detected"};
               this.drawTooltip(g, lines, mouseX - 5, mouseY - 12, theme);
               return;
            }
         }
      }
   }

   private void drawTooltip(GuiGraphics g, String[] lines, int mouseX, int mouseY, GuiTheme theme) {
      int textWidth = 0;

      for (String line : lines) {
         textWidth = Math.max(textWidth, this.font.width(GuiStyle.styled(line)));
      }

      int lineGap = 2;
      int tooltipW = textWidth + 12;
      int tooltipH = lines.length * 9 + Math.max(0, lines.length - 1) * lineGap + 8;
      int x = Math.min(mouseX + 12, this.width - tooltipW - 4);
      int y = Math.min(mouseY + 12, this.height - tooltipH - 4);
      x = Math.max(4, x);
      y = Math.max(4, y);
      Render2D.dropShadow(g, new UiRect(x, y, tooltipW, tooltipH), 5, theme.shadowColor(), 6);
      FarmGui.edge(g, x, y, tooltipW, tooltipH, 6, Render2D.withAlpha(theme.secondary(), 245), Render2D.withAlpha(16777215, 42));

      for (int i = 0; i < lines.length; i++) {
         int lineY = y + 5 + i * (9 + lineGap);
         g.drawString(this.font, GuiStyle.styled(lines[i]), x + 6, lineY, -419430401, false);
      }
   }

   public boolean mouseClicked(@NotNull MouseButtonEvent click, boolean doubleClick) {
      double mouseX = click.x();
      double mouseY = click.y();
      int button = click.input();
      boolean clickedSearch = this.inside(this.searchBounds(), mouseX, mouseY);
      if (!clickedSearch) {
         this.blurSearch();
      }

      if (button == 0 && this.inside(this.layout.backBounds(), mouseX, mouseY)) {
         ModSounds.playClick();
         this.onClose();
         return true;
      } else if (button == 0 && this.grabScrollbar(mouseX, mouseY)) {
         return true;
      } else if (button == 0 && this.inside(this.unignoreBounds(), mouseX, mouseY)) {
         if (this.feature.hasIgnoredPlayers()) {
            this.feature.unignoreEveryone();
            this.reloadPlayers();
         }

         return true;
      } else {
         for (int i = 0; this.inside(this.layout.listBounds(), mouseX, mouseY) && i < this.players.size(); i++) {
            IgnorePlayerEntry player = this.players.get(i);
            UiRect bounds = this.playerBounds(i);
            if (this.inside(bounds, mouseX, mouseY)) {
               if (this.inside(this.starBounds(bounds), mouseX, mouseY)) {
                  if (!player.modeEditable()) {
                     return true;
                  }

                  if (button == 0) {
                     this.feature.setMode(player.playerName(), IgnorePlayerMode.FAVOURITE);
                  } else if (button == 1) {
                     this.feature.setMode(player.playerName(), IgnorePlayerMode.AVOID);
                  } else if (button == 2) {
                     this.feature.setMode(player.playerName(), IgnorePlayerMode.NONE);
                  }

                  this.reloadPlayers();
                  return true;
               }

               if (button == 0 && this.inside(this.ignoreBounds(bounds), mouseX, mouseY)) {
                  this.feature.toggleIgnored(player.playerName());
                  this.reloadPlayers();
                  return true;
               }
            }
         }

         if (clickedSearch) {
            this.focusSearch();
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
      if (event.key() == 256) {
         if (this.searchBox != null && this.searchBox.isFocused() && !this.searchQuery.isEmpty()) {
            this.searchBox.setValue("");
            return true;
         } else {
            this.onClose();
            return true;
         }
      } else if (this.shouldFocusSearchForEditKey(event)) {
         this.focusSearch();
         return this.searchBox.keyPressed(event);
      } else {
         return super.keyPressed(event);
      }
   }

   public boolean charTyped(@NotNull CharacterEvent event) {
      if (this.searchBox == null) {
         return false;
      } else if (!this.searchBox.isFocused()) {
         if (!event.isAllowedChatCharacter()) {
            return false;
         } else {
            this.focusSearch();
            return this.searchBox.charTyped(event);
         }
      } else {
         return super.charTyped(event);
      }
   }

   public void removed() {
      savedSearchQuery = this.searchQuery;
      savedScroll = this.scroll;
      savedScrollTarget = this.scrollTarget;
      super.removed();
   }

   public void onClose() {
      this.draggingScrollbar = false;
      this.minecraft.setScreen(this.parent);
   }

   public boolean isPauseScreen() {
      return false;
   }

   private void reloadPlayers() {
      this.players.clear();
      this.players.addAll(this.feature.getVisiblePlayers(this.searchQuery));
      this.featureRevision = this.feature.getRevision();
      if (this.maxScroll() <= 0) {
         this.draggingScrollbar = false;
      }

      this.clampScroll();
   }

   private void reloadIfNeeded() {
      if (this.featureRevision != this.feature.getRevision()) {
         this.reloadPlayers();
      }
   }

   private UiRect playerBounds(int index) {
      return this.layout.playerBounds(index, this.scroll);
   }

   private UiRect searchBounds() {
      return this.layout.searchBounds();
   }

   private UiRect unignoreBounds() {
      return this.layout.unignoreBounds();
   }

   private UiRect starBounds(UiRect row) {
      return this.layout.starBounds(row);
   }

   private UiRect ignoreBounds(UiRect row) {
      return this.layout.ignoreBounds(row);
   }

   private UiRect scrollTrack() {
      return this.layout.scrollTrack();
   }

   private UiRect scrollThumb(int maxScroll) {
      return this.layout.scrollThumb(maxScroll, this.scroll);
   }

   private int thumbHeight(int maxScroll) {
      return this.layout.thumbHeight(maxScroll);
   }

   private boolean grabScrollbar(double mouseX, double mouseY) {
      int maxScroll = this.maxScroll();
      if (maxScroll > 0 && this.inside(this.scrollTrack(), mouseX, mouseY)) {
         UiRect thumb = this.scrollThumb(maxScroll);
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
         UiRect track = this.scrollTrack();
         int height = this.thumbHeight(maxScroll);
         double travel = Math.max(1.0, (double)(track.height() - height));
         double thumbTop = mouseY - thumbOffset;
         double progress = (thumbTop - (double)track.y()) / travel;
         progress = Math.clamp(progress, 0.0, 1.0);
         this.scroll = this.scrollTarget = (double)(-maxScroll) * progress;
      }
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

   private int starColor(IgnorePlayerMode mode, GuiTheme theme) {
      return switch (mode) {
         case FAVOURITE -> -11930;
         case AVOID -> -38037;
         case NONE -> theme.trinaryText();
      };
   }

   private void drawBig(GuiGraphics g, Component text, int x, int y, float scale, int color) {
      g.pose().pushMatrix();
      g.pose().translate((float)x, (float)y);
      g.pose().scale(scale, scale);
      g.drawString(this.font, text, 0, 0, color, false);
      g.pose().popMatrix();
   }

   private void drawStringAt(GuiGraphics g, Component text, float x, float y, int color) {
      g.pose().pushMatrix();
      g.pose().translate(x, y);
      g.drawString(this.font, text, 0, 0, color, false);
      g.pose().popMatrix();
   }

   private void focusSearch() {
      if (this.searchBox != null && !this.searchBox.isFocused()) {
         this.searchBox.setFocused(true);
         this.setFocused(this.searchBox);
      }
   }

   private boolean shouldFocusSearchForEditKey(KeyEvent event) {
      return this.searchBox != null && !this.searchBox.isFocused() && (event.isSelectAll() || event.key() == 259);
   }

   private void blurSearch() {
      if (this.searchBox != null && this.searchBox.isFocused()) {
         this.searchBox.setFocused(false);
         this.setFocused(null);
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
      return this.layout.maxScroll(this.players.size());
   }

   private int listTop() {
      return this.layout.listTop();
   }
}
