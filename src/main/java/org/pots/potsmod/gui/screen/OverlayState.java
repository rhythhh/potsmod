package org.pots.potsmod.gui.screen;

import org.pots.potsmod.models.render.HudAlignment;

record OverlayState(int offsetX, int offsetY, float scale, boolean enabled, HudAlignment alignment) {
}
