package org.pots.potsmod.gui.screen;

import org.pots.potsmod.gui.render.UiRect;

record BindsManagerLayout(int panelX, int panelY, int panelW, int panelH) {
   public static final int PANEL_RADIUS = 12;
   public static final int HEADER_HEIGHT = 54;
   public static final int ROW_HEIGHT = 56;
   public static final int ROW_GAP = 8;
   public static final int SCROLLBAR_WIDTH = 2;
   public static final int SCROLLBAR_HIT_WIDTH = 10;
   private static final int PANEL_MAX_WIDTH = 620;
   private static final int PANEL_MAX_HEIGHT = 440;
   private static final int PANEL_MARGIN = 20;

   public static BindsManagerLayout fromScreen(int screenWidth, int screenHeight) {
      int marginX = Math.min(20, Math.max(6, (screenWidth - 360) / 4));
      int marginY = Math.min(20, Math.max(5, (screenHeight - 250) / 4));
      int availableWidth = Math.max(1, screenWidth - marginX * 2);
      int availableHeight = Math.max(1, screenHeight - marginY * 2);
      int panelWidth = Math.min(620, availableWidth);
      int panelHeight = Math.min(440, availableHeight);
      return new BindsManagerLayout((screenWidth - panelWidth) / 2, (screenHeight - panelHeight) / 2, panelWidth, panelHeight);
   }

   public UiRect panelBounds() {
      return new UiRect(this.panelX, this.panelY, this.panelW, this.panelH);
   }

   public UiRect headerBounds() {
      return new UiRect(this.panelX, this.panelY, this.panelW, 54);
   }

   public UiRect listBounds() {
      return new UiRect(this.panelX + 14, this.listTop(), this.panelW - 28, this.listHeight());
   }

   public UiRect backButton() {
      int btnW = 58;
      int btnH = 22;
      return new UiRect(this.panelX + 16, this.panelY + 29, btnW, btnH);
   }

   public UiRect addBindButton() {
      int btnW = 90;
      int btnH = 22;
      return new UiRect(this.panelX + 16 + 58 + 8, this.panelY + 29, btnW, btnH);
   }

   public UiRect rowBounds(int index, double scroll) {
      UiRect list = this.listBounds();
      int y = (int)Math.round((double)list.y() + scroll + (double)(index * 64));
      return new UiRect(list.x(), y, list.width(), 56);
   }

   public UiRect scrollTrack() {
      return new UiRect(this.panelX + this.panelW - 10, this.listTop(), 10, this.listHeight());
   }

   public UiRect scrollThumb(int maxScroll, double scroll) {
      UiRect track = this.scrollTrack();
      int height = this.thumbHeight(maxScroll);
      int y = track.y() + Math.round((float)(track.height() - height) * (float)(-scroll / (double)maxScroll));
      return new UiRect(track.x(), y, track.width(), height);
   }

   public int thumbHeight(int maxScroll) {
      int listHeight = this.listHeight();
      return Math.max(22, Math.round((float)listHeight * (float)listHeight / (float)(listHeight + maxScroll)));
   }

   public int maxScroll(int count) {
      int contentHeight = count == 0 ? 0 : count * 56 + (count - 1) * 8;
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
      return this.panelY + this.panelH - 12;
   }

   public int listHeight() {
      return this.panelH - 54 - 22;
   }
}
