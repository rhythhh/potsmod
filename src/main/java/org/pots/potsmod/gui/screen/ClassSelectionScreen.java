package org.pots.potsmod.gui.screen;

import static org.lwjgl.glfw.GLFW.*;

import com.wynntils.core.WynntilsMod;
import com.wynntils.mc.event.ContainerClickEvent;
import com.wynntils.utils.wynn.ContainerUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.features.ClassSelectionMenuFeature;
import org.pots.potsmod.gui.screen.CharacterAtlasLayout.Box;
import org.pots.potsmod.gui.screen.CharacterAtlasLayout.Plot;
import org.pots.potsmod.gui.screen.CharacterAtlasLayout.Point;
import org.pots.potsmod.gui.screen.ClassAtlasMenu.Control;
import org.pots.potsmod.gui.screen.ClassAtlasMenu.Entry;
import org.pots.potsmod.gui.screen.ClassAtlasMenu.Kind;
import org.pots.potsmod.gui.theme.FarmGui;

public final class ClassSelectionScreen extends Screen {
   private static final int CREAM = 0xfff6e5c7;
   private static final int GOLD = 0xffecc178;
   private static final int SOFT = 0xffc7c9ae;
   private static final Identifier SKY = texture("cloud-sea");
   private static final Identifier PLOTS = texture("plots");
   private static final int SKY_W = 900;
   private static final int SKY_H = 504;
   private static final int SPRITE_W = 64;
   private static final int SPRITE_H = 50;
   private static final int SPRITE_COLUMNS = 5;
   private static final int SPRITE_ROWS = 4;
   private static final double MAX_HOVER_ZOOM = 1.18;
   private static final Box BACK = new Box(26, 465, 65, 20);
   private static final Box DELETIONS = new Box(288, 465, 119, 20);
   private static final Box BACKUPS = new Box(420, 465, 83, 20);
   private static final Box NATIVE = new Box(516, 465, 118, 20);
   private static final Box EDIT_LAYOUT = new Box(657, 465, 99, 20);
   private static final Box RESET_LAYOUT = new Box(767, 465, 105, 20);

   private final AbstractContainerScreen<?> nativeScreen;
   private final ChestMenu menu;
   private final LocalPlayer player;
   private final ClientPacketListener connection;
   private final UUID account;
   private List<Entry> entries;
   private List<Plot> plots;
   private List<Plot> anchorPlots;
   private List<Plot> framePlots;
   private final double[] zoomBySlot = new double[54];
   private final CharacterAtlasNotes.Details[] appearanceBySlot = new CharacterAtlasNotes.Details[54];
   private boolean playtimeOrder;
   private int hovered = -1;
   private final long frameStart = System.nanoTime();
   private long previousFrame = frameStart;
   private long hoverStarts;
   private int tooltipSlot = -1;
   private int playing;
   private int selection;
   private int stateId;
   private int stableTicks = 5;
   private int awaiting;
   private String notice = "";
   private int noticeTicks;
   private Context context;
   private boolean editingLayout;
   private boolean resetLayoutOnSave;
   private final Map<CharacterAtlasPositions.Key, Point> layoutDraft = new HashMap<>();
   private int draggingPlot = -1;
   private double grabX;
   private double grabY;
   private Plot dragGhost;
   private boolean legalDrop;

   public ClassSelectionScreen(AbstractContainerScreen<?> nativeScreen, ChestMenu menu, List<Entry> entries,
         LocalPlayer player, ClientPacketListener connection) {
      super(Component.literal("Characters"));
      this.nativeScreen = nativeScreen;
      this.menu = menu;
      this.playtimeOrder = PotsmodConfig.getData().isClassAtlasPlaytimeOrder();
      this.account = Minecraft.getInstance().getUser().getProfileId();
      setEntries(entries);
      this.playing = CharacterAtlasActive.activeSlot(entries);
      this.player = player;
      this.connection = connection;
      this.selection = this.entries.getFirst().slot();
      this.stateId = menu.getStateId();
   }

   @Override
   public boolean isPauseScreen() { return false; }

   @Override
   public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
      // The full-bleed sky and islands are painted in renderMap.
   }

   @Override
   public Component getNarrationMessage() {
      if (editingLayout) return Component.literal("Editing character layout. Drag an island. Done saves, Reset Layout restores defaults, Escape cancels.");
      Entry entry = selected();
      return Component.literal("Characters. Island " + (entries.indexOf(entry) + 1) + ": " + display(entry)
            + ". Arrows move, Enter plays or creates, R edits local notes and V opens the Wynncraft menu.");
   }

   @Override
   public void tick() {
      Minecraft mc = Minecraft.getInstance();
      if (!menuIsLive()) {
         if (mc.screen == this) mc.setScreen(null);
         return;
      }
      if (!PotsmodConfig.getData().isClassAtlasEnabled() || ClassAtlasMenu.isManagementView(menu) || !menu.getCarried().isEmpty()) {
         nativeMenu(mc);
         return;
      }
      if (awaiting > 0) {
         if (--awaiting == 0) {
            CharacterAtlasActive.cancelRequest(mc);
            announce("No reply. Try again, or open the Wynncraft menu.");
         }
         return;
      }
      if (noticeTicks > 0) noticeTicks--;
      boolean ordered = PotsmodConfig.getData().isClassAtlasPlaytimeOrder();
      if (menu.getStateId() != stateId || ordered != playtimeOrder) {
         stateId = menu.getStateId();
         playtimeOrder = ordered;
         List<Entry> current = ClassAtlasMenu.read(menu);
         if (current.isEmpty()) {
            nativeMenu(mc);
            return;
         }
         setEntries(current);
         if (entries.stream().noneMatch(entry -> entry.slot() == selection)) selection = entries.getFirst().slot();
         context = null;
         stableTicks = 5;
      }
      playing = CharacterAtlasActive.activeSlot(entries);
      if (stableTicks > 0 && --stableTicks == 0) {
         CharacterAtlasNotes.clearKnownEmpty(account, entries);
         CharacterAtlasPositions.clearKnownEmpty(account, entries);
      }
   }

   private void setEntries(List<Entry> current) {
      entries = ClassAtlasMenu.visualOrder(current, playtimeOrder);
      java.util.Arrays.fill(appearanceBySlot, CharacterAtlasNotes.BLANK);
      for (Entry entry : entries) appearanceBySlot[entry.slot()] = CharacterAtlasNotes.read(account, entry);
      clearDrag();
      rebuildPlots();
   }

   private void rebuildPlots() {
      var overrides = new HashMap<Integer, Point>();
      for (int i = 0; i < entries.size(); i++) {
         Entry entry = entries.get(i);
         var key = CharacterAtlasPositions.key(account, entry);
         Point point = editingLayout ? layoutDraft.get(key) : null;
         if (point == null && !(editingLayout && resetLayoutOnSave)) point = CharacterAtlasPositions.get(account, entry);
         if (point != null) overrides.put(i, point);
      }
      plots = CharacterAtlasLayout.position(CharacterAtlasLayout.arrange(entries.size()), overrides);
      anchorPlots = framePlots = plots;
      hovered = -1;
      java.util.Arrays.fill(zoomBySlot, 0);
   }

   @Override
   public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
      renderMap(g, mouseX, mouseY, delta);
      super.render(g, mouseX, mouseY, delta);
      if (!editingLayout && context == null && awaiting == 0) {
         var view = CharacterAtlasLayout.fit(width, height);
         int over = hovered;
         int hover = over >= 0 ? entries.get(over).slot() : -1;
         long now = System.nanoTime();
         if (hover != tooltipSlot) {
            tooltipSlot = hover;
            hoverStarts = now;
         }
         if (over >= 0 && now - hoverStarts >= 330_000_000L) {
            g.setComponentTooltipForNextFrame(font, tooltip(entries.get(over), over + 1), mouseX, mouseY);
         } else if (BACKUPS.hit(view.x(mouseX), view.y(mouseY)) && Control.BACKUPS.item(menu).isEmpty()) {
            g.setComponentTooltipForNextFrame(font,
                  List.of(Component.literal("Wynncraft hasn't offered character backups here.")), mouseX, mouseY);
         }
      }
   }

   void renderMap(GuiGraphics g, int mouseX, int mouseY, float delta) {
      // This is a full-screen atmosphere, not a portrait/background loaded from the title scene.
      g.blit(RenderPipelines.GUI_TEXTURED, SKY, 0, 0, 0, 0, width, height, SKY_W, SKY_H, SKY_W, SKY_H);
      var view = CharacterAtlasLayout.fit(width, height);
      double mx = view.x(mouseX);
      double my = view.y(mouseY);
      var config = PotsmodConfig.getData();
      boolean quiet = editingLayout || !config.isClassAtlasMotion() || config.isBarnChibiReducedMotion();
      long now = System.nanoTime();
      double time = quiet ? 0 : (now - frameStart) / 1e9;
      double elapsed = Math.clamp((now - previousFrame) / 1e9, 0, .1);
      previousFrame = now;
      anchorPlots = CharacterAtlasLayout.frame(plots, time, quiet);
      hovered = !editingLayout && context == null && awaiting == 0 ? hoverAt(mx, my) : -1;
      framePlots = animateHover(elapsed, !editingLayout && config.isClassAtlasHoverGrowth(), quiet);

      g.pose().pushMatrix();
      g.pose().translate(view.left(), view.top());
      g.pose().scale(view.scale(), view.scale());
      drawTitle(g);
      // The motes fall behind the land. No straight borders, routes, or equal rows.
      if (!quiet && config.isClassAtlasParticles()) {
         for (Plot plot : framePlots) drawMotes(g, plot, time);
      }
      for (int i = 0; i < framePlots.size(); i++) {
         if (i != hovered && i != draggingPlot) drawIsland(g, entries.get(i), framePlots.get(i), false, time, quiet);
      }
      if (hovered >= 0) drawIsland(g, entries.get(hovered), framePlots.get(hovered), true, time, quiet);

      if (editingLayout && dragGhost != null && draggingPlot >= 0) {
         drawIsland(g, entries.get(draggingPlot), dragGhost, false, 0, true);
         Box outline = dragGhost.bounds();
         int color = legalDrop ? 0xb8ecd085 : 0xd4ee847a;
         g.fill(outline.x(), outline.y(), outline.x() + outline.w(), outline.y() + 1, color);
         g.fill(outline.x(), outline.y() + outline.h(), outline.x() + outline.w(), outline.y() + outline.h() + 1, color);
         g.fill(outline.x(), outline.y(), outline.x() + 1, outline.y() + outline.h(), color);
         g.fill(outline.x() + outline.w(), outline.y(), outline.x() + outline.w() + 1, outline.y() + outline.h(), color);
      }
      drawDock(g, BACK, editingLayout ? "Cancel" : "Esc Back", BACK.hit(mx, my), true, 0xffc7ba9b);
      if (editingLayout) {
         drawDock(g, EDIT_LAYOUT, "Done", EDIT_LAYOUT.hit(mx, my), true, 0xffc5dba8);
         drawDock(g, RESET_LAYOUT, "Reset Layout", RESET_LAYOUT.hit(mx, my), true, 0xffdba389);
      } else {
         drawDock(g, DELETIONS, "Cancel deletion", DELETIONS.hit(mx, my),
               awaiting == 0 && !Control.DELETIONS.item(menu).isEmpty(), 0xffdba389);
         drawDock(g, BACKUPS, "Backups", BACKUPS.hit(mx, my),
               awaiting == 0 && !Control.BACKUPS.item(menu).isEmpty(), 0xffadcad6);
         drawDock(g, NATIVE, "Wynncraft menu", NATIVE.hit(mx, my), awaiting == 0, 0xffc5dba8);
         drawDock(g, EDIT_LAYOUT, "Edit Layout", EDIT_LAYOUT.hit(mx, my), awaiting == 0 && account != null, 0xffefd08e);
      }
      String hint = awaiting > 0 ? "Waiting for Wynncraft\u2026"
            : noticeTicks > 0 ? notice
            : editingLayout ? (dragGhost != null && !legalDrop ? "Too close. Move away from the other island." : "Drag islands to move them    \u00b7    Done saves on this device")
            : "Left: play or create    \u00b7    Right: character options";
      g.drawCenteredString(font, hint, CharacterAtlasLayout.WIDTH / 2, 489,
            awaiting > 0 || noticeTicks > 0 || editingLayout ? GOLD : 0xffc2d0cb);
      if (context != null) drawContext(g, mx, my);
      g.pose().popMatrix();
   }

   private void drawTitle(GuiGraphics g) {
      float size = 2.15f;
      String title = "Characters";
      int titleWidth = Math.round(font.width(title) * size);
      int x = (CharacterAtlasLayout.WIDTH - titleWidth) / 2;
      g.pose().pushMatrix();
      g.pose().translate(x, 21);
      g.pose().scale(size, size);
      g.drawString(font, title, 0, 0, CREAM);
      g.pose().popMatrix();
      FarmGui.sprite(g, FarmGui.Icon.POTATO, x - 30, 18, 22);
      diamond(g, x + titleWidth + 14, 30, 0xffdcb889);
      g.fill(x + titleWidth + 22, 30, x + titleWidth + 33, 31, 0xff787d87);
      long saved = entries.stream().filter(entry -> entry.kind() == Kind.SAVED).count();
      long empty = entries.stream().filter(entry -> entry.kind() == Kind.EMPTY).count();
      g.drawCenteredString(font, saved + " saved  \u00b7  " + empty + " empty",
            CharacterAtlasLayout.WIDTH / 2, 47, 0xffbccfc8);
   }

   private void drawIsland(GuiGraphics g, Entry entry, Plot tile, boolean hover, double time, boolean quiet) {
      boolean active = entry.slot() == playing;
      boolean selected = entry.slot() == selection;
      int x = tile.x(), y = tile.y();
      int labelY = tile.labelY();
      int spriteW = tile.artW(), spriteH = tile.artH();
      int haloY = y + spriteH / 5;
      int rx = spriteW * 47 / 100;
      int ry = Math.max(12, spriteH * 24 / 100);
      if (hover || active) {
         ellipse(g, x, haloY, rx + 6, ry + 2, active ? 0xbfb8d78e : 0x9dd6aa73);
         ellipse(g, x, haloY, rx + 10, ry + 4, active ? 0x597fc2a0 : 0x50c5a373);
         for (int i = 0; i < 4; i++) {
            double orbit = i * Math.PI / 2 + time * .72 + .6;
            int px = x + (int)Math.round(Math.cos(orbit) * (rx + 7));
            int py = haloY + (int)Math.round(Math.sin(orbit) * (ry + 4));
            diamond(g, px, py, active ? 0xffcceaa4 : 0xfff2cea4);
         }
      }
      int art = sprite(entry);
      g.blit(RenderPipelines.GUI_TEXTURED, PLOTS, x - spriteW / 2, tile.artTop(),
            (art % SPRITE_COLUMNS) * SPRITE_W, (art / SPRITE_COLUMNS) * SPRITE_H,
            spriteW, spriteH, SPRITE_W, SPRITE_H, SPRITE_W * SPRITE_COLUMNS, SPRITE_H * SPRITE_ROWS);

      if (active) {
         // The avatar stands on the near grassy edge and follows the exact same bob as its island.
         int boots = tile.artTop() + spriteH * 62 / 100;
         CharacterAtlasSkin.wave(g, player.getSkin(), x + spriteW * 17 / 100, boots, time, quiet);
      }

      String name = display(entry);
      String label = fit(number(tile.index() + 1) + "  " + name, tile.labelW());
      int labelWidth = font.width(label);
      int color = accent(entry);
      // A soft shadow and one small star mark instead of caption-sized boxes.
      g.drawCenteredString(font, label, x, labelY, color);
      if (active) {
         g.drawCenteredString(font, "Playing", x, labelY + 11, 0xffb3dba7);
      } else if (selected) {
         g.fill(x - 6, labelY + 11, x + 7, labelY + 12, 0xffa4a481);
      }
      if (hover) {
         diamond(g, x - labelWidth / 2 - 7, labelY + 4, color);
         diamond(g, x + labelWidth / 2 + 7, labelY + 4, color);
      }
   }

   private static void drawMotes(GuiGraphics g, Plot plot, double time) {
      for (int i = 0; i < 4; i++) {
         double phase = (time * (.19 + i * .023) + plot.index() * .187 + i * .315) % 1;
         int initial = (int) Math.round(Math.sin(plot.index() * 2.23 + i * 1.91) * plot.artW() * .35);
         int x = plot.x() + initial + (int) Math.round(Math.sin(phase * 5 + i) * 5);
         int y = plot.artTop() + plot.artH() - 13 + (int) (phase * (19 + i * 3));
         int alpha = Math.min(196, (int) (Math.sin(phase * Math.PI) * 160) + 32);
         int color = (alpha << 24) | (i % 3 == 0 ? 0xffca88 : 0xa5d4ac);
         g.fill(x, y, x + 1 + (i == 0 ? 1 : 0), y + 1, color);
      }
   }

   private void drawDock(GuiGraphics g, Box b, String label, boolean hovered, boolean enabled, int accent) {
      FarmGui.pixelBox(g, b.x(), b.y(), b.w(), b.h(), hovered && enabled ? 0xbb395955 : 0x8714232d, 6);
      int stripe = enabled ? accent : 0xff6a7480;
      g.fill(b.x() + b.w() / 2 - 7, b.y() + b.h() - 2, b.x() + b.w() / 2 + 8, b.y() + b.h() - 1, stripe);
      g.drawCenteredString(font, label, b.x() + b.w() / 2, b.y() + 6,
            enabled ? hovered ? 0xffffe2a2 : 0xffe6decb : 0xff89959d);
   }

   private void drawContext(GuiGraphics g, double mx, double my) {
      Context popup = context;
      Entry entry = entry(popup.slot());
      if (entry == null) return;
      Box shell = popup.box();
      FarmGui.pixelBox(g, shell.x() + 2, shell.y() + 3, shell.w(), shell.h(), 0xa018211a, 2);
      FarmGui.inset(g, shell.x(), shell.y(), shell.w(), shell.h(), 0xff28342b, GOLD);
      FarmGui.text(g, font, number(entries.indexOf(entry) + 1) + "  " + display(entry), shell.x() + 8, shell.y() + 7, shell.w() - 16, GOLD);
      switch (entry.kind()) {
         case SAVED -> {
            drawButton(g, popup.row(0), "Local name / color / notes", popup.row(0).hit(mx, my), true);
            drawButton(g, popup.row(1), "Wynncraft edit / delete", popup.row(1).hit(mx, my), true);
         }
         case EMPTY -> drawButton(g, popup.row(0), "Create character", popup.row(0).hit(mx, my), true);
         case LOCKED -> drawButton(g, popup.row(0), "Locked by Wynncraft", false, false);
      }
   }

   private List<Component> tooltip(Entry entry, int rank) {
      var text = new ArrayList<Component>(8);
      text.add(Component.literal(number(rank) + "  " + display(entry)).withColor(accent(entry) & 0x00ffffff));
      text.add(Component.literal("Wynncraft slot " + entry.number()).withColor(0x9caea6));
      if (entry.kind() == Kind.SAVED) {
         String details = entry.classLabel() + (entry.level() > 0 ? " \u00b7 Level " + entry.level() : "");
         text.add(Component.literal(details).withColor(SOFT & 0x00ffffff));
         if (entry.playtimeHours() >= 0) {
            double hours = entry.playtimeHours();
            String duration = hours == 0 ? "0 h" : hours < .01 ? "<0.01 h"
                  : String.format(Locale.ROOT, "%,.2f h", hours);
            text.add(Component.literal("Time played: " + duration).withColor(SOFT & 0x00ffffff));
         }
         CharacterAtlasNotes.Details note = appearanceBySlot[entry.slot()];
         for (String line : note.description().split("\n")) {
            while (!line.isBlank()) {
               String shown = font.plainSubstrByWidth(line, 205);
               if (shown.isEmpty()) break;
               text.add(Component.literal(shown).withColor(SOFT & 0x00ffffff));
               line = line.substring(shown.length()).stripLeading();
            }
         }
         text.add(Component.literal("Left click to play \u00b7 Right click for options").withColor(GOLD & 0x00ffffff));
      } else {
         text.add(Component.literal(entry.kind() == Kind.EMPTY ? "Left click to create a character." : "This slot isn't playable.").withColor(SOFT & 0x00ffffff));
      }
      return text;
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      var view = CharacterAtlasLayout.fit(width, height);
      double mx = view.x(event.x()), my = view.y(event.y());
      int button = event.button();
      if (awaiting > 0) {
         if (button == GLFW_MOUSE_BUTTON_LEFT && BACK.hit(mx, my)) onClose();
         return true;
      }
      if (editingLayout) {
         if (button == GLFW_MOUSE_BUTTON_LEFT) {
            if (BACK.hit(mx, my)) cancelLayout();
            else if (EDIT_LAYOUT.hit(mx, my)) saveLayout();
            else if (RESET_LAYOUT.hit(mx, my)) resetLayout();
            else startDrag(mx, my);
         }
         return true;
      }
      if (button == GLFW_MOUSE_BUTTON_RIGHT) {
         int hovered = plotAt(mx, my);
         if (hovered < 0) context = null;
         else showContext(entries.get(hovered), mx, my);
         return true;
      }
      if (button != GLFW_MOUSE_BUTTON_LEFT) return true;
      if (context != null) {
         Context popup = context;
         Entry chosen = entry(popup.slot());
         context = null;
         if (chosen == null) return true;
         if (popup.row(0).hit(mx, my)) {
            if (chosen.kind() == Kind.SAVED) openNotes(chosen);
            else if (chosen.kind() == Kind.EMPTY) activate(chosen, false);
         } else if (chosen.kind() == Kind.SAVED && popup.row(1).hit(mx, my)) {
            activate(chosen, true);
         }
         return true;
      }
      if (BACK.hit(mx, my)) onClose();
      else if (NATIVE.hit(mx, my)) nativeMenu(Minecraft.getInstance());
      else if (DELETIONS.hit(mx, my)) control(Control.DELETIONS);
      else if (BACKUPS.hit(mx, my)) control(Control.BACKUPS);
      else if (EDIT_LAYOUT.hit(mx, my)) beginLayout();
      else {
         int hovered = plotAt(mx, my);
         if (hovered >= 0) {
            Entry target = entries.get(hovered);
            selection = target.slot();
            activate(target, false);
         }
      }
      return true;
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
      if (!editingLayout) return super.mouseDragged(event, deltaX, deltaY);
      if (event.button() == GLFW_MOUSE_BUTTON_LEFT && draggingPlot >= 0) updateDrag(event);
      return true;
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent event) {
      if (!editingLayout) return super.mouseReleased(event);
      if (event.button() == GLFW_MOUSE_BUTTON_LEFT && draggingPlot >= 0) {
         updateDrag(event);
         Plot original = plots.get(draggingPlot);
         if (legalDrop && (dragGhost.x() != original.x() || dragGhost.y() != original.y())) {
            var key = CharacterAtlasPositions.key(account, entries.get(draggingPlot));
            if (key != null) layoutDraft.put(key, new Point(dragGhost.x(), dragGhost.y()));
            clearDrag();
            rebuildPlots();
         } else {
            if (!legalDrop) announce("Those islands are too close. The layout stayed unchanged.");
            clearDrag();
         }
      }
      return true;
   }

   private void beginLayout() {
      if (account == null || !menuIsLive()) return;
      editingLayout = true;
      resetLayoutOnSave = false;
      layoutDraft.clear();
      context = null;
      noticeTicks = 0;
      rebuildPlots();
   }

   private void cancelLayout() {
      editingLayout = false;
      resetLayoutOnSave = false;
      layoutDraft.clear();
      clearDrag();
      rebuildPlots();
      announce("Layout edits discarded.");
   }

   private void resetLayout() {
      layoutDraft.clear();
      resetLayoutOnSave = true;
      clearDrag();
      rebuildPlots();
      announce("Default arrangement previewed. Done saves it.");
   }

   private void saveLayout() {
      if (!menuIsLive()) { cancelLayout(); return; }
      if (!CharacterAtlasPositions.save(account, entries, layoutDraft, resetLayoutOnSave)) {
         announce("Couldn't save the layout. Your edits are still open.");
         return;
      }
      editingLayout = false;
      resetLayoutOnSave = false;
      layoutDraft.clear();
      clearDrag();
      rebuildPlots();
      announce("Character layout saved.");
   }

   private void startDrag(double mx, double my) {
      clearDrag();
      draggingPlot = nearest(plots, mx, my);
      if (draggingPlot < 0) return;
      Plot base = plots.get(draggingPlot);
      grabX = mx - base.x();
      grabY = my - base.y();
      dragGhost = base;
      legalDrop = true;
      noticeTicks = 0;
   }

   private void updateDrag(MouseButtonEvent event) {
      var view = CharacterAtlasLayout.fit(width, height);
      Plot base = plots.get(draggingPlot);
      dragGhost = CharacterAtlasLayout.clamp(base,
            (int) Math.round(view.x(event.x()) - grabX), (int) Math.round(view.y(event.y()) - grabY));
      legalDrop = CharacterAtlasLayout.fits(dragGhost, plots);
   }

   private void clearDrag() {
      draggingPlot = -1;
      dragGhost = null;
      legalDrop = false;
   }

   @Override
   public boolean keyPressed(KeyEvent event) {
      if (editingLayout) {
         if (event.key() == GLFW_KEY_ESCAPE) cancelLayout();
         return true;
      }
      if (event.key() == GLFW_KEY_ESCAPE) {
         if (context != null) context = null;
         else onClose();
         return true;
      }
      if (awaiting > 0) return true;
      if (context != null && event.key() != GLFW_KEY_R) return true;
      return switch (event.key()) {
         case GLFW_KEY_V -> { nativeMenu(Minecraft.getInstance()); yield true; }
         case GLFW_KEY_R -> { context = null; openNotes(selected()); yield true; }
         case GLFW_KEY_ENTER, GLFW_KEY_KP_ENTER -> { activate(selected(), false); yield true; }
         case GLFW_KEY_LEFT, GLFW_KEY_UP -> { step(-1); yield true; }
         case GLFW_KEY_RIGHT, GLFW_KEY_DOWN -> { step(1); yield true; }
         default -> super.keyPressed(event);
      };
   }

   private void showContext(Entry entry, double mx, double my) {
      selection = entry.slot();
      int h = entry.kind() == Kind.SAVED ? 61 : 41;
      int x = Math.clamp((int) mx + 10, 20, CharacterAtlasLayout.WIDTH - 192);
      int y = Math.clamp((int) my + 10, 58, 453 - h);
      context = new Context(entry.slot(), new Box(x, y, 173, h));
   }

   private void openNotes(Entry entry) {
      if (!canEditNotes(entry) || account == null) return;
      Minecraft.getInstance().setScreen(new CharacterAtlasNoteScreen(this, entry, CharacterAtlasNotes.read(account, entry)));
   }

   boolean canEditNotes(Entry entry) {
      return PotsmodConfig.getData().isClassAtlasEnabled() && menuIsLive()
            && entry.kind() == Kind.SAVED && entry.stillMatches(menu)
            && !ClassAtlasMenu.isManagementView(menu);
   }

   boolean saveNotes(Entry entry, String name, String description, String accentHex) {
      if (!canEditNotes(entry) || !CharacterAtlasNotes.put(account, entry, name, description, accentHex)) return false;
      appearanceBySlot[entry.slot()] = CharacterAtlasNotes.read(account, entry);
      return true;
   }

   private void control(Control control) {
      ItemStack item = control.item(menu);
      if (item.isEmpty()) {
         announce("Wynncraft hasn't offered that option here.");
         return;
      }
      sendAction(control.slot(), item.copy(), GLFW_MOUSE_BUTTON_LEFT, true);
   }

   private void activate(Entry entry, boolean edit) {
      if (!entry.actionable() || (edit && entry.kind() != Kind.SAVED)) return;
      int button = edit ? GLFW_MOUSE_BUTTON_RIGHT : GLFW_MOUSE_BUTTON_LEFT;
      sendAction(entry.slot(), entry.snapshot(), button, edit || entry.kind() == Kind.EMPTY);
   }

   private void sendAction(int slot, ItemStack expected, int button, boolean toNative) {
      Minecraft mc = Minecraft.getInstance();
      if (editingLayout || mc.screen != this || !menuIsLive() || awaiting > 0) return;
      if (!PotsmodConfig.getData().isClassAtlasEnabled()) {
         nativeMenu(mc);
         return;
      }
      if (ClassAtlasMenu.isManagementView(menu) || !menu.getCarried().isEmpty()) {
         nativeMenu(mc);
         return;
      }
      if (!ItemStack.matches(expected, menu.getSlot(slot).getItem())) {
         announce("That slot changed on the server. Try it again.");
         return;
      }
      if (WynntilsMod.postEvent(new ContainerClickEvent(menu, slot, ClickType.PICKUP, button))) {
         announce("That action was blocked. Try the Wynncraft menu.");
         return;
      }
      // Wynncraft treats the book as a menu, not a chest. Use the existing Wynn protocol
      // helper: the real slot/button goes to the server without locally taking a display item.
      if (!toNative) {
         Entry target = entry(slot);
         if (target != null) CharacterAtlasActive.requestPlay(mc, target);
      }
      ContainerUtils.clickOnSlot(slot, menu.containerId, button, menu.getItems());
      if (toNative) ClassSelectionMenuFeature.openNative(mc, this, nativeScreen, true);
      else awaiting = 45;
   }

   boolean menuIsLive() {
      Minecraft mc = Minecraft.getInstance();
      return mc.player == player && mc.getConnection() == connection
            && player.containerMenu == menu && connection.getConnection().isConnected();
   }

   private void nativeMenu(Minecraft mc) {
      if (menuIsLive()) ClassSelectionMenuFeature.openNative(mc, this, nativeScreen, false);
   }

   @Override
   public void onClose() {
      if (editingLayout) { cancelLayout(); return; }
      Minecraft mc = Minecraft.getInstance();
      if (mc.screen != this) return;
      CharacterAtlasActive.cancelRequest(mc);
      if (menuIsLive()) player.closeContainer();
      if (mc.screen == this) mc.setScreen(null);
   }

   private void announce(String message) {
      notice = message;
      noticeTicks = 80;
   }

   private String display(Entry entry) {
      if (entry.kind() != Kind.SAVED) return entry.kind() == Kind.EMPTY ? "Empty slot" : "Locked";
      String alias = appearanceBySlot[entry.slot()].name();
      if (!alias.isEmpty()) return alias;
      return entry.nickname().isBlank() ? entry.classLabel() : entry.nickname();
   }

   private int hoverAt(double mx, double my) {
      // Use unscaled anchors so growing art can't make itself keep the pointer.
      int hit = nearest(anchorPlots, mx, my);
      if (hit >= 0 || hovered < 0 || hovered >= anchorPlots.size()) return hit;
      Box box = anchorPlots.get(hovered).bounds();
      Box buffer = new Box(box.x() - 3, box.y() - 3, box.w() + 6, box.h() + 6);
      return buffer.hit(mx, my) ? hovered : -1;
   }

   private List<Plot> animateHover(double elapsed, boolean grow, boolean instant) {
      var result = new ArrayList<Plot>(anchorPlots.size());
      for (Plot plot : anchorPlots) {
         int slot = entries.get(plot.index()).slot();
         double target = grow && hovered == plot.index() ? 1 : 0;
         double current = zoomBySlot[slot];
         double approach = !grow || instant ? 1 : 1 - Math.exp(-elapsed * (target > current ? 20 : 15));
         double value = current + (target - current) * approach;
         if (Math.abs(value - target) < .02) value = target;
         zoomBySlot[slot] = value;
         result.add(plot.scaled(1 + (MAX_HOVER_ZOOM - 1) * value));
      }
      return result;
   }

   private int plotAt(double mx, double my) {
      // Click the island at the bobbing position drawn this frame. Stable unscaled targets
      // win against a neighbour which happens to be shrinking on top of them.
      int index = nearest(anchorPlots, mx, my);
      return index >= 0 ? index : nearest(framePlots, mx, my);
   }

   private static int nearest(List<Plot> tiles, double mx, double my) {
      int found = -1;
      double distance = Double.POSITIVE_INFINITY;
      for (Plot p : tiles) {
         if (!p.bounds().hit(mx, my)) continue;
         double dx = p.x() - mx, dy = p.y() - my;
         double d = dx * dx + dy * dy;
         if (d < distance) {
            distance = d;
            found = p.index();
         }
      }
      return found;
   }

   private Entry entry(int slot) {
      for (Entry entry : entries) if (entry.slot() == slot) return entry;
      return null;
   }

   private Entry selected() {
      Entry entry = entry(selection);
      return entry == null ? entries.getFirst() : entry;
   }

   private void step(int direction) {
      int current = entries.indexOf(selected());
      selection = entries.get(Math.clamp(current + direction, 0, entries.size() - 1)).slot();
   }

   private void drawButton(GuiGraphics g, Box b, String label, boolean hovered, boolean enabled) {
      int edge = !enabled ? 0xff525a48 : hovered ? GOLD : 0xff868165;
      int surface = !enabled ? 0xff2c332a : hovered ? 0xff556945 : 0xff303a2e;
      FarmGui.inset(g, b.x(), b.y(), b.w(), b.h(), surface, edge);
      g.drawCenteredString(font, label, b.x() + b.w() / 2, b.y() + (b.h() - 8) / 2 + 1, enabled ? CREAM : 0xffa3ac95);
   }

   private String fit(String text, int maxWidth) {
      if (font.width(text) <= maxWidth) return text;
      return font.plainSubstrByWidth(text, maxWidth - font.width("\u2026")).stripTrailing() + "\u2026";
   }

   private static void ellipse(GuiGraphics g, int x, int y, int rx, int ry, int color) {
      int px = x + rx, py = y;
      for (int i = 1; i <= 48; i++) {
         double a = i * Math.PI / 24;
         int nx = x + (int)Math.round(Math.cos(a) * rx);
         int ny = y + (int)Math.round(Math.sin(a) * ry);
         int n = Math.max(Math.abs(px - nx), Math.abs(py - ny));
         for (int t = 0; t <= n; t++) {
            int xx = px + (nx - px) * t / Math.max(1, n);
            int yy = py + (ny - py) * t / Math.max(1, n);
            g.fill(xx, yy, xx + 1, yy + 1, color);
         }
         px = nx;
         py = ny;
      }
   }

   private static void diamond(GuiGraphics g, int x, int y, int color) {
      g.fill(x - 1, y, x + 2, y + 1, color);
      g.fill(x, y - 1, x + 1, y + 2, color);
   }

   private static int sprite(Entry e) {
      // Choose art by real slot so playtime reshuffling cannot change a character's island.
      if (e.kind() == Kind.EMPTY) return 15 + Math.floorMod(e.number() - 1, 3);
      if (e.kind() == Kind.LOCKED) return 18 + Math.floorMod(e.number() - 1, 2);
      return Math.clamp(e.number() - 1, 0, 14);
   }

   private int accent(Entry e) {
      if (e.kind() == Kind.EMPTY) return 0xffd5e0b3;
      if (e.kind() == Kind.LOCKED) return 0xffcbb19a;
      Integer rgb = appearanceBySlot[e.slot()].colorRgb();
      if (rgb == null) rgb = e.wynnColorRgb();
      if (rgb != null) return 0xff000000 | (rgb & 0x00ffffff);
      return switch (e.type()) {
         case WARRIOR -> 0xffe6ae91;
         case MAGE -> 0xffdfcff5;
         case ARCHER -> 0xffcfdfa3;
         case ASSASSIN -> 0xffa7d4be;
         case SHAMAN -> 0xffead29a;
         default -> CREAM;
      };
   }

   private static Identifier texture(String name) {
      return Identifier.fromNamespaceAndPath("potsmod", "textures/gui/class_atlas/" + name + ".png");
   }

   private static String number(int slot) {
      return String.format(Locale.ROOT, "%02d", slot);
   }

   private record Context(int slot, Box box) {
      Box row(int index) { return new Box(box.x() + 6, box.y() + 20 + index * 20, box.w() - 12, 17); }
   }
}
