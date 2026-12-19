package org.pots.potsmod.gui.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** A hand-composed archipelago. Locations don't jump around when the slot count changes. */
final class CharacterAtlasLayout {
   static final int WIDTH = 900;
   static final int HEIGHT = 504;
   // Visual order follows the player's sketch, from the upper-left across, then the
   // middle and lower landmarks. Deliberately offset the islands instead of using a grid.
   private static final int[][] LANDMARKS = {
      {186, 152}, {318, 105}, {478, 114}, {690, 126}, {821, 116},
      {102, 270}, {303, 246}, {454, 238}, {610, 236}, {817, 243},
      {123, 386}, {272, 352}, {424, 405}, {609, 354}, {761, 340}
   };
   private static final int[][] TRIO = {{276, 174}, {622, 215}, {436, 349}};
   private static final int[][] QUARTET = {{195, 176}, {548, 136}, {736, 274}, {355, 362}};
   private static final int[][] SMALL_SEA = {{215, 164}, {470, 124}, {706, 181}, {138, 331}, {417, 309}, {675, 364}};
   private static final int[][] MID_SEA = {
      {150, 146}, {367, 121}, {575, 129}, {769, 152}, {125, 277},
      {334, 245}, {551, 264}, {786, 285}, {282, 388}, {613, 386}
   };

   private CharacterAtlasLayout() {
   }

   static List<Plot> arrange(int count) {
      if (count < 1) return List.of();
      int size = Math.min(count, LANDMARKS.length);
      int base = size == 1 ? 156 : size <= 3 ? 140 : size <= 5 ? 122
            : size <= 8 ? 110 : size <= 11 ? 101 : 87;
      int[][] places = size <= 3 ? TRIO : size == 4 ? QUARTET
            : size <= 6 ? SMALL_SEA : size <= 10 ? MID_SEA : LANDMARKS;
      var islands = new ArrayList<Plot>(size);
      for (int i = 0; i < size; i++) {
         int w = base + (i == 0 ? 8 : i % 4 == 2 ? 5 : i % 4 == 1 ? -5 : 0);
         int x = size == 1 ? 450 : places[i][0];
         int y = size == 1 ? 247 : places[i][1];
         islands.add(new Plot(x, y, w, w * 50 / 64, size > 11 ? 110 : 122, i));
      }
      return List.copyOf(islands);
   }

   static List<Plot> position(List<Plot> defaults, Map<Integer, Point> moved) {
      if (moved.isEmpty()) return defaults;
      var result = new Plot[defaults.size()];
      var placed = new ArrayList<Plot>(defaults.size());
      // Manually placed islands keep their centres across playtime reordering
      // before untouched/default islands are considered.
      for (Plot plot : defaults) {
         Point point = moved.get(plot.index());
         if (point != null) {
            Plot candidate = clamp(plot, point.x(), point.y());
            if (fits(candidate, placed)) {
               result[plot.index()] = candidate;
               placed.add(candidate);
            }
         }
      }
      for (Plot plot : defaults) {
         if (result[plot.index()] != null) continue;
         Plot candidate = clamp(plot, plot.x(), plot.y());
         if (!fits(candidate, placed)) {
            Plot best = null;
            long score = Long.MAX_VALUE;
            for (int y = 72; y <= 432; y += 14) {
               for (int x = 56; x <= 854; x += 16) {
                  Plot trial = clamp(plot, x, y);
                  long dx = trial.x() - plot.x(), dy = trial.y() - plot.y();
                  long distance = dx * dx + dy * dy;
                  if (distance < score && fits(trial, placed)) {
                     best = trial;
                     score = distance;
                  }
               }
            }
            if (best != null) candidate = best;
         }
         result[plot.index()] = candidate;
         placed.add(candidate);
      }
      return List.of(result);
   }

   static Plot clamp(Plot plot, int x, int y) {
      Box current = plot.bounds();
      int offsetX = current.x() - plot.x();
      int offsetY = current.y() - plot.y();
      return new Plot(Math.clamp(x, 12 - offsetX, WIDTH - 12 - offsetX - current.w()),
            Math.clamp(y, 56 - offsetY, 450 - offsetY - current.h()), plot.artW(), plot.artH(), plot.labelW(), plot.index());
   }

   static boolean fits(Plot candidate, List<Plot> others) {
      Box a = candidate.bounds();
      for (Plot plot : others) {
         if (plot.index() == candidate.index()) continue;
         Box b = plot.bounds();
         int w = Math.min(a.x() + a.w(), b.x() + b.w()) - Math.max(a.x(), b.x());
         int h = Math.min(a.y() + a.h(), b.y() + b.h()) - Math.max(a.y(), b.y());
         if (w > 0 && h > 0 && 5L * w * h > 2L * Math.min(a.w() * a.h(), b.w() * b.h())) return false;
      }
      return true;
   }

   record Point(int x, int y) {}

   static List<Plot> frame(List<Plot> islands, double time, boolean quiet) {
      if (quiet) return islands;
      var moving = new ArrayList<Plot>(islands.size());
      for (Plot plot : islands) {
         double phase = plot.index() * 2.399963;
         double tempo = .81 + (plot.index() % 5) * .063;
         int offset = (int) Math.round(Math.sin(time * tempo + phase) * (2.6 + plot.index() % 3 * .55));
         moving.add(new Plot(plot.x(), plot.y() + offset, plot.artW(), plot.artH(), plot.labelW(), plot.index()));
      }
      return List.copyOf(moving);
   }

   static Transform fit(int screenW, int screenH) {
      float scale = Math.max(.1f, Math.min(screenW / (float) WIDTH, screenH / (float) HEIGHT));
      return new Transform((float) Math.floor((screenW - WIDTH * scale) / 2),
            (float) Math.floor((screenH - HEIGHT * scale) / 2), scale);
   }

   record Transform(float left, float top, float scale) {
      double x(double absolute) { return (absolute - left) / scale; }
      double y(double absolute) { return (absolute - top) / scale; }
   }

   record Box(int x, int y, int w, int h) {
      boolean hit(double px, double py) {
         return px >= x && px < x + w && py >= y && py < y + h;
      }
   }

   record Plot(int x, int y, int artW, int artH, int labelW, int index) {
      int artTop() { return y - artH / 2 - 7; }
      int labelY() { return artTop() + artH + 3; }
      Plot scaled(double factor) {
         if (factor == 1) return this;
         return new Plot(x, y, (int) Math.round(artW * factor), (int) Math.round(artH * factor), labelW, index);
      }
      Box bounds() {
         int width = Math.max(artW - 8, labelW);
         return new Box(x - width / 2, artTop() - 3, width, artH + 18);
      }
   }
}
