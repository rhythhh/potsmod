package org.pots.potsmod.gui.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

final class CharacterAtlasSkin {
   private CharacterAtlasSkin() {
   }

   static void wave(GuiGraphics g, PlayerSkin skin, int x, int feet, double time, boolean quiet) {
      Identifier texture = skin.body().texturePath();
      boolean slim = skin.model() == PlayerModelType.SLIM;
      int armSource = slim ? 3 : 4;
      int armW = slim ? 2 : 3;
      double beat = time % 5.4;
      boolean waving = !quiet && beat < 2.8;
      float angle = waving ? (float) (2.10 + .38 * Math.sin(time * 10)) : 0;
      g.fill(x - 5, feet, x + 5, feet + 2, 0x7d1a2830);
      g.pose().pushMatrix();
      g.pose().translate(x, feet);
      part(g, texture, -3, -6, 3, 6, 4, 20, 4, 36, 4, 12);
      part(g, texture, 0, -6, 3, 6, 20, 52, 4, 52, 4, 12);
      part(g, texture, -3, -13, 6, 7, 20, 20, 20, 36, 8, 12);
      part(g, texture, 3, -13, armW, 7, 36, 52, 52, 52, armSource, 12);
      g.pose().pushMatrix();
      g.pose().translate(-3 - armW * .5f, -12);
      g.pose().rotate(angle);
      part(g, texture, -1, -1, armW, 7, 44, 20, 44, 36, armSource, 12);
      g.pose().popMatrix();
      part(g, texture, -4, -20, 8, 8, 8, 8, 40, 8, 8, 8);
      g.pose().popMatrix();
   }

   private static void part(GuiGraphics g, Identifier texture, int x, int y, int w, int h,
         int u, int v, int uu, int vv, int sourceW, int sourceH) {
      g.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, u, v, w, h, sourceW, sourceH, 64, 64);
      g.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, uu, vv, w, h, sourceW, sourceH, 64, 64);
   }
}
