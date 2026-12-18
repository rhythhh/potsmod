package org.pots.potsmod.gui.screen;

import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.config.PotsmodConfigData;
import org.pots.potsmod.gui.theme.FarmGui;
import org.pots.potsmod.util.ModSounds;

public class ClassSelectionScreen extends Screen {
   private static final int[] CHARACTER_SLOTS = new int[]{9, 10, 11, 18, 19, 20, 27, 28, 29, 36, 37, 38, 45, 46, 47};
   private static final int[] CONTROL_SLOTS = new int[]{7, 25, 51, 53};
   private static final String[] CONTROL_LABELS = new String[]{"Cancel Del", "Backups", "Music", "Auto-Open"};
   private static final int COLS = 3;

   private final ChestMenu menu;
   private final Screen fallbackParent;
   private final BarnBackdrop backdrop = new BarnBackdrop();
   private final BarnCompanion barn = new BarnCompanion();
   private int lastHoveredIdx = 0;

   public ClassSelectionScreen(ChestMenu menu, Screen fallbackParent) {
      super(Component.literal("Select a Character"));
      this.menu = menu;
      this.fallbackParent = fallbackParent;
   }

   @Override
   public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   @Override
   public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
      // Full-screen Pillow Farm animated backdrop just like FarmTitleScreen
      FarmLayout.Rect full = new FarmLayout.Rect(0, 0, this.width, this.height);
      PotsmodConfigData farm = PotsmodConfig.getData();
      BarnClimate.Sky sky = this.backdrop.render(g, full, farm.isBarnDayNight(), farm.isBarnWeather(), farm.isBarnChibiReducedMotion());
      this.barn.render(
         g, this.font, full, farm.isBarnChibiEnabled(), farm.isBarnChibiReducedMotion(), farm.isBarnChibiSpeech(), farm.isBarnProps(), sky.landColor()
      );
      this.backdrop.rain(g, full, sky);
      g.fill(0, 0, this.width, this.height, 0x78120E13);

      int panelW = Math.min(620, this.width - 24);
      int panelH = Math.min(370, this.height - 24);
      int panelX = (this.width - panelW) / 2;
      int panelY = (this.height - panelH) / 2;
      FarmLayout.Rect frameRect = new FarmLayout.Rect(panelX, panelY, panelW, panelH);

      FarmGui.frame(g, panelX, panelY, panelW, panelH, 0xE8252429);
      if (farm.isFieldGuideRopes()) {
         FieldbookSuspension.draw(g, frameRect);
      }

      // Header matching ConfigScreen / FarmTitleScreen
      int headerH = 34;
      g.fill(panelX + 2, panelY + 2, panelX + panelW - 2, panelY + headerH, 0xFF313137);
      FarmGui.divider(g, panelX + 8, panelY + headerH, panelW - 16);
      FarmGui.heading(g, this.font, "POTATO SIGMAS  /  CHARACTERS", panelX + 14, panelY + 6, panelW - 28, 0.78F, 0xFFE6BD57);
      FarmGui.heading(g, this.font, "Select a Character", panelX + 14, panelY + 18, panelW - 28, 1.22F, 0xFFFEFCEC);

      int footerH = 30;
      int contentTop = panelY + headerH + 8;
      int contentH = panelH - headerH - footerH - 14;

      // Left: Featured character card
      int previewW = Math.min(185, panelW / 3);
      int previewX = panelX + 12;
      FarmGui.inset(g, previewX, contentTop, previewW, contentH, 0xFF1E1A20, 0xFF866D5A);

      // Right: 3-column character grid
      int gridX = previewX + previewW + 10;
      int gridW = panelX + panelW - 12 - gridX;
      int gapX = 8;
      int gapY = 7;
      int rows = 5;
      int cardW = (gridW - gapX * (COLS - 1)) / COLS;
      int cardH = Math.max(38, (contentH - gapY * (rows - 1)) / rows);

      for (int r = 0; r < rows; r++) {
         int ry = contentTop + r * (cardH + gapY) + cardH / 2;
         g.fill(gridX + 10, ry, gridX + gridW - 10, ry + 1, 0x40866D5A);
      }

      List<Component> hoveredTooltip = null;

      for (int i = 0; i < CHARACTER_SLOTS.length; i++) {
         int slotIdx = CHARACTER_SLOTS[i];
         if (slotIdx >= this.menu.slots.size()) {
            continue;
         }
         ItemStack stack = this.menu.getSlot(slotIdx).getItem();
         int col = i % COLS;
         int row = i / COLS;
         int cx = gridX + col * (cardW + gapX);
         int cy = contentTop + row * (cardH + gapY);

         boolean hovered = mouseX >= cx && mouseX < cx + cardW && mouseY >= cy && mouseY < cy + cardH;
         if (hovered) {
            this.lastHoveredIdx = i;
         }
         boolean empty = stack.isEmpty() || isEmptySlotItem(stack);
         String classType = empty ? "" : detectClassType(stack);
         int accent = empty ? 0xFF474049 : classAccentColor(classType);

         int fill = hovered ? 0xFF362F3B : (empty ? 0xFF211D23 : 0xFF28232C);
         int edge = hovered ? 0xFFE6BD57 : accent;
         FarmGui.inset(g, cx, cy, cardW, cardH, fill, edge);

         if (!empty) {
            g.fill(cx + 2, cy + 4, cx + 4, cy + cardH - 4, hovered ? 0xFFE6BD57 : accent);
         }

         if (empty) {
            FarmGui.centered(g, this.font, "+ New Class", cx, cy, cardW, cardH, hovered ? 0xFFE6BD57 : 0xFF8B808E);
         } else {
            String title = stack.getHoverName().getString().strip();
            Identifier icon = classIcon(classType, hovered);
            int iconSize = Math.min(24, cardH - 10);
            int ix = cx + 8;
            int iy = cy + (cardH - iconSize) / 2;
            if (icon != null) {
               g.blit(RenderPipelines.GUI_TEXTURED, icon, ix, iy, 0.0F, 0.0F, iconSize, iconSize, iconSize, iconSize);
            }

            int tx = ix + iconSize + 6;
            int tw = cardW - (tx - cx) - 6;
            FarmGui.heading(g, this.font, title, tx, cy + 7, tw, 1.0F, hovered ? 0xFFE6BD57 : 0xFFFEFCEC);

            String lvl = extractLevelShort(stack);
            String badge = classLabel(classType) + (lvl.isEmpty() ? "" : " · " + lvl);
            FarmGui.text(g, this.font, badge, tx, cy + 20, tw, hovered ? 0xFFF3DE9B : 0xFFD0C3C4);
         }

         if (hovered && !stack.isEmpty()) {
            hoveredTooltip = stack.getTooltipLines(
               net.minecraft.world.item.Item.TooltipContext.EMPTY,
               Minecraft.getInstance().player,
               net.minecraft.world.item.TooltipFlag.NORMAL
            );
         }
      }

      this.renderPreviewPanel(g, previewX, contentTop, previewW, contentH);

      // Footer controls
      int fy = panelY + panelH - footerH;
      FarmGui.divider(g, panelX + 10, fy - 2, panelW - 20);
      int btnW = 74;
      int btnX = panelX + 12;
      for (int i = 0; i < CONTROL_SLOTS.length; i++) {
         int slotIdx = CONTROL_SLOTS[i];
         if (slotIdx < this.menu.slots.size() && !this.menu.getSlot(slotIdx).getItem().isEmpty()) {
            int bx = btnX + i * (btnW + 6);
            int by = fy + 4;
            boolean hov = mouseX >= bx && mouseX < bx + btnW && mouseY >= by && mouseY < by + 20;
            FarmGui.inset(g, bx, by, btnW, 20, hov ? 0xFF3A323D : 0xFF28232B, hov ? 0xFFE6BD57 : 0xFF866D5A);
            FarmGui.centered(g, this.font, CONTROL_LABELS[i], bx, by, btnW, 20, hov ? 0xFFE6BD57 : 0xFFFEFCEC);
         }
      }

      int closeW = 68;
      int closeX = panelX + panelW - closeW - 12;
      int closeY = fy + 4;
      boolean closeHov = mouseX >= closeX && mouseX < closeX + closeW && mouseY >= closeY && mouseY < closeY + 20;
      FarmGui.inset(g, closeX, closeY, closeW, 20, closeHov ? 0xFF3A323D : 0xFF28232B, closeHov ? 0xFFE6BD57 : 0xFF866D5A);
      FarmGui.centered(g, this.font, "ESC · Close", closeX, closeY, closeW, 20, closeHov ? 0xFFE6BD57 : 0xFFFEFCEC);

      if (hoveredTooltip != null && !hoveredTooltip.isEmpty()) {
         g.setComponentTooltipForNextFrame(this.font, hoveredTooltip, mouseX, mouseY);
      }

      super.render(g, mouseX, mouseY, delta);
   }

   private void renderPreviewPanel(GuiGraphics g, int x, int y, int w, int h) {
      int idx = Math.clamp(this.lastHoveredIdx, 0, CHARACTER_SLOTS.length - 1);
      int slotIdx = CHARACTER_SLOTS[idx];
      ItemStack stack = slotIdx < this.menu.slots.size() ? this.menu.getSlot(slotIdx).getItem() : ItemStack.EMPTY;

      if (stack.isEmpty() || isEmptySlotItem(stack)) {
         FarmGui.centered(g, this.font, "Select a Character", x + 8, y + 12, w - 16, 18, 0xFFE6BD57);
         FarmGui.centered(g, this.font, "Click a slot to play", x + 8, y + h / 2 - 8, w - 16, 16, 0xFFD0C3C4);
         return;
      }

      String classType = detectClassType(stack);
      int accent = classAccentColor(classType);
      Identifier bigIcon = classIcon(classType, true);
      int iconSize = 48;
      int ix = x + (w - iconSize) / 2;
      int iy = y + 12;

      FarmGui.inset(g, ix - 6, iy - 6, iconSize + 12, iconSize + 12, 0xFF29242C, accent);
      if (bigIcon != null) {
         g.blit(RenderPipelines.GUI_TEXTURED, bigIcon, ix, iy, 0.0F, 0.0F, iconSize, iconSize, iconSize, iconSize);
      }

      String title = stack.getHoverName().getString().strip();
      FarmGui.centered(g, this.font, title, x + 8, iy + iconSize + 14, w - 16, 14, 0xFFFEFCEC);
      FarmGui.centered(g, this.font, classLabel(classType), x + 8, iy + iconSize + 28, w - 16, 12, accent);
      FarmGui.divider(g, x + 12, iy + iconSize + 45, w - 24);

      ItemLore lore = stack.get(DataComponents.LORE);
      if (lore != null) {
         int ly = iy + iconSize + 52;
         int maxY = y + h - 10;
         for (Component line : lore.lines()) {
            if (ly + 10 > maxY) {
               break;
            }
            String s = line.getString().strip();
            if (!s.isEmpty()) {
               FarmGui.text(g, this.font, s, x + 10, ly, w - 20, 0xFFD0C3C4);
               ly += 11;
            }
         }
      }
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      double mx = event.x();
      double my = event.y();
      int button = event.button();

      int panelW = Math.min(620, this.width - 24);
      int panelH = Math.min(370, this.height - 24);
      int panelX = (this.width - panelW) / 2;
      int panelY = (this.height - panelH) / 2;

      int headerH = 34;
      int footerH = 30;
      int contentTop = panelY + headerH + 8;
      int contentH = panelH - headerH - footerH - 14;
      int previewW = Math.min(185, panelW / 3);
      int gridX = panelX + 12 + previewW + 10;
      int gridW = panelX + panelW - 12 - gridX;
      int gapX = 8;
      int gapY = 7;
      int rows = 5;
      int cardW = (gridW - gapX * (COLS - 1)) / COLS;
      int cardH = Math.max(38, (contentH - gapY * (rows - 1)) / rows);

      for (int i = 0; i < CHARACTER_SLOTS.length; i++) {
         int slotIdx = CHARACTER_SLOTS[i];
         if (slotIdx >= this.menu.slots.size()) {
            continue;
         }
         int col = i % COLS;
         int row = i / COLS;
         int cx = gridX + col * (cardW + gapX);
         int cy = contentTop + row * (cardH + gapY);
         if (mx >= cx && mx < cx + cardW && my >= cy && my < cy + cardH) {
            this.clickSlot(slotIdx, button);
            return true;
         }
      }

      int fy = panelY + panelH - footerH;
      int btnW = 74;
      int btnX = panelX + 12;
      for (int i = 0; i < CONTROL_SLOTS.length; i++) {
         int slotIdx = CONTROL_SLOTS[i];
         if (slotIdx < this.menu.slots.size() && !this.menu.getSlot(slotIdx).getItem().isEmpty()) {
            int bx = btnX + i * (btnW + 6);
            int by = fy + 4;
            if (mx >= bx && mx < bx + btnW && my >= by && my < by + 20) {
               this.clickSlot(slotIdx, button);
               return true;
            }
         }
      }

      int closeW = 68;
      int closeX = panelX + panelW - closeW - 12;
      int closeY = fy + 4;
      if (mx >= closeX && mx < closeX + closeW && my >= closeY && my < closeY + 20) {
         this.onClose();
         return true;
      }

      return super.mouseClicked(event, doubleClick);
   }

   @Override
   public boolean keyPressed(KeyEvent event) {
      if (event.key() == 256) {
         this.onClose();
         return true;
      }
      return super.keyPressed(event);
   }

   @Override
   public void onClose() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         mc.player.closeContainer();
      }
      if (mc.screen == this) {
         mc.setScreen(this.fallbackParent);
      }
   }

   private void clickSlot(int slotIdx, int button) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.gameMode != null && mc.player != null) {
         ModSounds.playMeow();
         mc.gameMode.handleInventoryMouseClick(this.menu.containerId, slotIdx, button, ClickType.PICKUP, mc.player);
      }
   }

   private static boolean isEmptySlotItem(ItemStack stack) {
      String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
      return name.contains("create a") || name.contains("new character") || name.contains("empty");
   }

   private static String detectClassType(ItemStack stack) {
      StringBuilder sb = new StringBuilder(stack.getHoverName().getString());
      ItemLore lore = stack.get(DataComponents.LORE);
      if (lore != null) {
         for (Component line : lore.lines()) {
            sb.append(' ').append(line.getString());
         }
      }
      String text = sb.toString().toLowerCase(Locale.ROOT);
      if (text.contains("archer") || text.contains("hunter")) {
         return "archer";
      } else if (text.contains("warrior") || text.contains("knight")) {
         return "warrior";
      } else if (text.contains("mage") || text.contains("dark wizard")) {
         return "mage";
      } else if (text.contains("assassin") || text.contains("ninja")) {
         return "assassin";
      } else if (text.contains("shaman") || text.contains("skyseer")) {
         return "shaman";
      }
      return "warrior";
   }

   private static String classLabel(String classType) {
      return switch (classType) {
         case "archer" -> "Archer";
         case "warrior" -> "Warrior";
         case "mage" -> "Mage";
         case "assassin" -> "Assassin";
         case "shaman" -> "Shaman";
         default -> "Class";
      };
   }

   private static int classAccentColor(String classType) {
      return switch (classType) {
         case "archer" -> 0xFF6BCB77;
         case "warrior" -> 0xFFE86A58;
         case "mage" -> 0xFF56B4E9;
         case "assassin" -> 0xFFB983FF;
         case "shaman" -> 0xFF4DD0E1;
         default -> 0xFF866D5A;
      };
   }

   private static Identifier classIcon(String classType, boolean gold) {
      String name = gold ? classType + "gold" : classType;
      return Identifier.fromNamespaceAndPath("potsmod", "textures/gui/classes/" + name + ".png");
   }

   private static String extractLevelShort(ItemStack stack) {
      ItemLore lore = stack.get(DataComponents.LORE);
      if (lore == null) {
         return "";
      }
      for (Component line : lore.lines()) {
         String s = line.getString().strip();
         if (s.toLowerCase(Locale.ROOT).contains("level")) {
            return s;
         }
      }
      return "";
   }
}
