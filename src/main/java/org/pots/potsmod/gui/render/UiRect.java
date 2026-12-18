package org.pots.potsmod.gui.render;

public record UiRect(int x, int y, int width, int height) {
   public int right() {
      return this.x + this.width;
   }

   public int bottom() {
      return this.y + this.height;
   }

   public boolean contains(double mouseX, double mouseY) {
      return mouseX >= (double)this.x && mouseX <= (double)this.right() && mouseY >= (double)this.y && mouseY <= (double)this.bottom();
   }

   public UiRect inset(int amount) {
      return new UiRect(this.x + amount, this.y + amount, this.width - amount * 2, this.height - amount * 2);
   }

   public UiRect withHeight(int h) {
      return new UiRect(this.x, this.y, this.width, h);
   }

   public UiRect withY(int newY) {
      return new UiRect(this.x, newY, this.width, this.height);
   }

   public UiRect withWidth(int w) {
      return new UiRect(this.x, this.y, w, this.height);
   }

   public int centerX() {
      return this.x + this.width / 2;
   }

   public int centerY() {
      return this.y + this.height / 2;
   }
}
