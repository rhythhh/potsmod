package org.pots.potsmod.gui.screen;

import org.pots.potsmod.gui.render.UiRect;

record IgnoreManagerLayout(int panelX, int panelY, int panelW, int panelH) {
   public static final int PANEL_RADIUS = 12;
   public static final int HEADER_HEIGHT = 54;
   public static final int ROW_HEIGHT = 32;
   public static final int ROW_GAP = 5;
   public static final int STAR_WIDTH = 38;
   public static final int IGNORE_WIDTH = 96;
   public static final int SEARCH_WIDTH = 170;
   public static final int SEARCH_HEIGHT = 22;
   public static final int SCROLLBAR_WIDTH = 1;
   private static final int PANEL_MAX_WIDTH = 620;
   private static final int PANEL_MAX_HEIGHT = 430;
   private static final int PANEL_MARGIN = 24;
   private static final int UNIGNORE_WIDTH = 96;
   private static final int SCROLLBAR_HIT_WIDTH = 10;

   public static IgnoreManagerLayout fromScreen(int screenWidth, int screenHeight) {
      int marginX = Math.min(24, Math.max(6, (screenWidth - 360) / 4));
      int marginY = Math.min(24, Math.max(5, (screenHeight - 250) / 4));
      int availableWidth = Math.max(1, screenWidth - marginX * 2);
      int availableHeight = Math.max(1, screenHeight - marginY * 2);
      int panelWidth = Math.min(620, availableWidth);
      int panelHeight = Math.min(430, availableHeight);
      return new IgnoreManagerLayout((screenWidth - panelWidth) / 2, (screenHeight - panelHeight) / 2, panelWidth, panelHeight);
   }

   public UiRect panelBounds() {
      return new UiRect(this.panelX, this.panelY, this.panelW, this.panelH);
   }

   public UiRect headerBounds() {
      return new UiRect(this.panelX, this.panelY, this.panelW, 54);
   }

   public UiRect listBounds() {
      return new UiRect(this.panelX + 12, this.listTop(), this.panelW - 24, this.listHeight());
   }

   public UiRect playerBounds(int index, double scroll) {
      UiRect list = this.listBounds();
      int y = (int)Math.round((double)list.y() + scroll + (double)(index * 37));
      return new UiRect(list.x(), y, list.width(), 32);
   }

   public UiRect backBounds() {
      int width = 56;
      return new UiRect(this.panelX + 14, this.panelY + 29, width, 22);
   }

   public UiRect searchBounds() {
      int width = Math.max(26, Math.min(170, this.unignoreBounds().x() - (this.panelX + 78) - 7));
      return new UiRect(this.panelX + 14 + 56 + 8, this.panelY + 29, width, 22);
   }

   public UiRect unignoreBounds() {
      return new UiRect(this.panelX + this.panelW - 96 - 18, this.panelY + 29, 96, 22);
   }

   public UiRect starBounds(UiRect row) {
      return new UiRect(row.x(), row.y(), 38, row.height());
   }

   public UiRect ignoreBounds(UiRect row) {
      return new UiRect(row.right() - 96 - 6, row.y() + 5, 96, row.height() - 10);
   }

   public UiRect scrollTrack() {
      return new UiRect(this.panelX + this.panelW - 11, this.listTop(), 10, this.listHeight());
   }

   public UiRect scrollThumb(int maxScroll, double scroll) {
      UiRect track = this.scrollTrack();
      int height = this.thumbHeight(maxScroll);
      int y = track.y() + Math.round((float)(track.height() - height) * (float)(-scroll / (double)maxScroll));
      return new UiRect(track.x(), y, track.width(), height);
   }

   public int thumbHeight(int maxScroll) {
      int listHeight = this.listHeight();
      return Math.max(18, Math.round((float)listHeight * (float)listHeight / (float)(listHeight + maxScroll)));
   }

   public int maxScroll(int playerCount) {
      int contentHeight = playerCount == 0 ? 0 : playerCount * 32 + (playerCount - 1) * 5;
      return Math.max(0, contentHeight - this.listHeight());
   }

   public boolean containsPanel(double mouseX, double mouseY) {
      return mouseX >= (double)this.panelX
         && mouseX <= (double)(this.panelX + this.panelW)
         && mouseY >= (double)this.panelY
         && mouseY <= (double)(this.panelY + this.panelH);
   }

   public int listTop() {
      return this.panelY + 54 + 10;
   }

   public int listBottom() {
      return this.panelY + this.panelH - 10;
   }

   public int listHeight() {
      return this.panelH - 54 - 20;
   }
}
