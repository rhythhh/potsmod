package org.pots.potsmod.gui.screen;

record OverlayPreviewBounds(int left, int top, int right, int bottom) {
   public boolean contains(double x, double y) {
      return x >= (double)(this.left - 6) && x <= (double)(this.right + 6) && y >= (double)(this.top - 6) && y <= (double)(this.bottom + 6);
   }

   public boolean containsCorner(double x, double y) {
      int handleSize = 6;
      return x >= (double)(this.left - handleSize)
         && x <= (double)(this.left + handleSize)
         && y >= (double)(this.top - handleSize)
         && y <= (double)(this.top + handleSize);
   }
}
