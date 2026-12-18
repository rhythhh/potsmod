package org.pots.potsmod.gui.screen;

record FarmLayout(
   FarmLayout.Rect window,
   FarmLayout.Rect sidebar,
   FarmLayout.Rect banner,
   FarmLayout.Rect header,
   FarmLayout.Rect body,
   FarmLayout.Rect footer,
   boolean labelledSidebar,
   int logoHeight,
   int navRowHeight,
   int toolsGap
) {
   static FarmLayout fit(int screenWidth, int screenHeight, boolean showBanner) {
      int panelW = screenWidth >= 500 ? Math.min(780, Math.max(490, screenWidth * 79 / 100)) : screenWidth - 10;
      int panelH = screenHeight >= 350 ? Math.min(480, Math.max(340, screenHeight * 86 / 100)) : screenHeight - 10;
      FarmLayout.Rect window = new FarmLayout.Rect((screenWidth - panelW) / 2, (screenHeight - panelH) / 2, panelW, panelH);
      FarmLayout.Rect interior = window.inset(4);
      boolean labels = interior.w >= 410;
      int railWidth = labels ? Math.min(136, interior.w * 22 / 100) : 32;
      FarmLayout.Rect sidebar = new FarmLayout.Rect(interior.x, interior.y, railWidth, interior.h);
      int x = sidebar.right() + 1;
      int w = interior.right() - x;
      int headH = interior.h >= 320 ? 39 : 30;
      int footH = interior.h >= 320 ? 32 : 26;
      int bannerH = 0;
      if (showBanner && interior.h >= 165) {
         int target = Math.min(154, w * 375 / 1200);
         int bodyReserve = interior.h < 240 ? 96 : 120;
         bannerH = Math.clamp((long)target, 0, Math.max(0, interior.h - headH - footH - bodyReserve));
      }

      FarmLayout.Rect banner = new FarmLayout.Rect(x, interior.y, w, bannerH);
      FarmLayout.Rect header = new FarmLayout.Rect(x, banner.bottom(), w, headH);
      FarmLayout.Rect footer = new FarmLayout.Rect(x, interior.bottom() - footH, w, footH);
      FarmLayout.Rect body = new FarmLayout.Rect(x, header.bottom(), w, footer.y - header.bottom());
      int logoH = Math.clamp((long)(interior.h / 6), 25, 62);
      int gap = interior.h >= 270 ? 22 : 6;
      int navH = Math.clamp((long)((interior.h - logoH - gap - footH - 14) / 7), 11, 34);
      return new FarmLayout(window, sidebar, banner, header, body, footer, labels, logoH, navH, gap);
   }

   FarmLayout.Rect nav(int index) {
      int y = this.sidebar.y + this.logoHeight + 4 + this.navRowHeight * index + (index >= 4 ? this.toolsGap : 0);
      return new FarmLayout.Rect(this.sidebar.x + 5, y, this.sidebar.w - 10, this.navRowHeight - 2);
   }

   FarmLayout.Rect search() {
      int w = Math.clamp((long)(this.header.w * 39 / 100), 70, 175);
      int h = Math.min(26, this.header.h - 6);
      return new FarmLayout.Rect(this.header.right() - w - 9, this.header.y + (this.header.h - h) / 2, w, h);
   }

   boolean wideDefense() {
      return this.body.w >= 274 && this.body.h >= 176;
   }

   static int perPage(int room, int rowHeight) {
      return Math.max(1, room / rowHeight);
   }

   static int pages(int n, int perPage) {
      return Math.max(1, (n + perPage - 1) / perPage);
   }

   static record Rect(int x, int y, int w, int h) {
      int right() {
         return this.x + this.w;
      }

      int bottom() {
         return this.y + this.h;
      }

      int cy() {
         return this.y + this.h / 2;
      }

      boolean contains(double mx, double my) {
         return mx >= (double)this.x && mx < (double)this.right() && my >= (double)this.y && my < (double)this.bottom();
      }

      FarmLayout.Rect inset(int i) {
         return new FarmLayout.Rect(this.x + i, this.y + i, this.w - i * 2, this.h - i * 2);
      }
   }
}
