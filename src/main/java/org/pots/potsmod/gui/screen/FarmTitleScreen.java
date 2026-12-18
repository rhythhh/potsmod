package org.pots.potsmod.gui.screen;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.layouts.Layout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.ServerData.Type;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.gui.GuiStyle;
import org.pots.potsmod.gui.theme.FarmGui;

public final class FarmTitleScreen extends Screen {
   private static WeakReference<TitleScreen> keptNative = new WeakReference<>(null);
   private static WeakReference<TitleScreen> foreignTitle = new WeakReference<>(null);
   private static WeakReference<Button> nativeReturn = new WeakReference<>(null);
   private static final List<String> MAIN = List.of("menu.singleplayer", "menu.multiplayer", "menu.options", "menu.quit");
   private static final String WYNN_HOST = "play.wynncraft.com";
   private final TitleScreen original;
   private final Map<String, Button> actions;
   private FarmTitleScreen.Box card;

   public static void register() {
      ClientTickEvents.END_CLIENT_TICK
         .register(
            (EndTick)mc -> {
               if (mc.level == null
                  && mc.screen != null
                  && mc.screen.getClass() == TitleScreen.class
                  && !mc.isDemo()
                  && PotsmodConfig.getData().isPillowfarmTitle()) {
                  TitleScreen source = (TitleScreen)mc.screen;
                  if (source == keptNative.get()) {
                     ensureReturnLink(source);
                  } else if (source != foreignTitle.get() && source.width >= 286 && source.height >= 172) {
                     Map<String, Button> nativeButtons = new HashMap<>();

                     for (GuiEventListener child : source.children()) {
                        if (child instanceof Button) {
                           Button b = (Button)child;
                           if (b.visible && b.getMessage().getContents() instanceof TranslatableContents t) {
                              nativeButtons.putIfAbsent(t.getKey(), b);
                           }
                        }
                     }

                     if (!nativeButtons.keySet().containsAll(MAIN)) {
                        foreignTitle = new WeakReference<>(source);
                     } else {
                        mc.setScreen(new FarmTitleScreen(source, nativeButtons));
                     }
                  }
               }
            }
         );
   }

   private FarmTitleScreen(TitleScreen original, Map<String, Button> actions) {
      super(Component.translatable("potsmod.title.farm"));
      this.original = original;
      this.actions = actions;
   }

   public boolean shouldCloseOnEsc() {
      return false;
   }

   public boolean isPauseScreen() {
      return false;
   }

   protected void init() {
      int w = Math.clamp((long)((int)Math.round((double)this.width * 0.408)), Math.min(158, this.width - 12), Math.min(408, this.width - 12));
      int h = Math.clamp((long)((int)Math.round((double)this.height * 0.77)), Math.min(170, this.height - 12), Math.min(338, this.height - 12));
      this.card = new FarmTitleScreen.Box(Math.clamp((long)(this.width / 24), 5, 45), Math.max(3, (this.height - h) / 2), w, h);
      int px = Math.clamp((long)(w / 16), 7, 18);
      int py = Math.clamp((long)(h / 19), 5, 16);
      int x = this.card.x + px;
      int cw = w - 2 * px;
      int gap = Math.clamp((long)(h / 48), 3, 7);
      int breakGap = gap + 2;
      int available = h - 2 * py - 4 * gap - breakGap;
      int[] weight = new int[]{34, 28, 28, 25, 22, 22};
      int[] y = new int[6];
      int[] rowH = new int[6];
      int used = 0;
      int flown = 0;

      for (int i = 0; i < weight.length; i++) {
         y[i] = this.card.y + py + Math.round((float)(available * used) / 159.0F) + flown;
         rowH[i] = Math.round((float)(available * (used + weight[i])) / 159.0F) - Math.round((float)(available * used) / 159.0F);
         used += weight[i];
         flown += i == 3 ? breakGap : gap;
      }

      FarmTitleScreen.FarmButton wynn = this.action(x, y[0], cw, rowH[0], "potsmod.title.wynn", FarmGui.Icon.FLAG, 0, this::startWynnFlow);
      wynn.active = this.canJoin();
      wynn.setTooltip(Tooltip.create(wynn.active ? Component.literal("play.wynncraft.com") : Component.translatable("potsmod.title.disabled")));
      this.nativeButton(MAIN.get(0), x, y[1], cw, rowH[1], FarmGui.Icon.POTATO, 1);
      this.nativeButton(MAIN.get(1), x, y[2], cw, rowH[2], FarmGui.Icon.GRID, 1);
      int half = (cw - gap) / 2;
      this.nativeButton(MAIN.get(2), x, y[3], half, rowH[3], null, 2);
      this.nativeButton(MAIN.get(3), x + half + gap, y[3], cw - half - gap, rowH[3], null, 2);
      this.action(
         x, y[4], cw, rowH[4], "potsmod.title.settings", FarmGui.Icon.SLIDERS, 3, () -> this.minecraft.setScreen(PotsmodConfig.getConfigScreen(this.original))
      );
      this.action(x, y[5], cw, rowH[5], "potsmod.title.more", FarmGui.Icon.GRID, 3, this::openOriginal)
         .setTooltip(Tooltip.create(Component.translatable("potsmod.title.more.hint")));
   }

   private boolean canJoin() {
      Button multiplayer = this.actions.get("menu.multiplayer");
      return this.minecraft.allowsMultiplayer() && multiplayer != null && multiplayer.visible && multiplayer.active;
   }

   private void startWynnFlow() {
      if (this.canJoin()) {
         ServerList servers = new ServerList(this.minecraft);
         servers.load();
         ServerData server = servers.get("play.wynncraft.com");
         if (server == null) {
            server = new ServerData("Wynncraft", "play.wynncraft.com", Type.OTHER);
         }

         ConnectScreen.startConnecting(this, this.minecraft, ServerAddress.parseString("play.wynncraft.com"), server, false, null);
      }
   }

   private void confirmWynn() {
      if (!this.canJoin()) {
         this.minecraft.setScreen(this.original);
      } else {
         this.minecraft
            .setScreen(
               new ConfirmScreen(
                  approved -> {
                     if (approved && this.canJoin()) {
                        ServerList servers = new ServerList(this.minecraft);
                        servers.load();
                        ServerData server = servers.get("play.wynncraft.com");
                        if (server == null) {
                           server = new ServerData("Wynncraft", "play.wynncraft.com", Type.OTHER);
                        }

                        ConnectScreen.startConnecting(this, this.minecraft, ServerAddress.parseString("play.wynncraft.com"), server, false, null);
                     } else {
                        this.minecraft.setScreen(this);
                     }
                  },
                  Component.translatable("potsmod.title.wynn"),
                  Component.literal("play.wynncraft.com"),
                  Component.translatable("selectServer.select"),
                  CommonComponents.GUI_CANCEL
               )
            );
      }
   }

   private void nativeButton(String key, int x, int y, int w, int h, FarmGui.Icon icon, int style) {
      Button underlying = this.actions.get(key);
      FarmTitleScreen.FarmButton button = new FarmTitleScreen.FarmButton(x, y, w, h, underlying.getMessage(), icon, style, underlying);
      button.active = underlying.active;
      if (!button.active) {
         button.setTooltip(Tooltip.create(Component.translatable("potsmod.title.disabled")));
      }

      this.addRenderableWidget(button);
   }

   private FarmTitleScreen.FarmButton action(int x, int y, int w, int h, String key, FarmGui.Icon icon, int style, Runnable press) {
      return (FarmTitleScreen.FarmButton)this.addRenderableWidget(new FarmTitleScreen.FarmButton(x, y, w, h, Component.translatable(key), icon, style, press));
   }

   private void openOriginal() {
      keptNative = new WeakReference<>(this.original);
      this.minecraft.setScreen(this.original);
      ensureReturnLink(this.original);
   }

   private static void ensureReturnLink(TitleScreen original) {
      List<AbstractWidget> buttons = Screens.getButtons(original);
      if (nativeReturn.get() == null || !buttons.contains(nativeReturn.get())) {
         Minecraft minecraft = Minecraft.getInstance();
         int w = Math.min(original.width - 12, minecraft.font.width(Component.translatable("potsmod.title.back")) + 16);
         int[][] candidates = new int[][]{{5, 5}, {original.width - w - 5, 5}, {5, 28}, {original.width - w - 5, 28}};

         for (int[] xy : candidates) {
            if (buttons.stream()
               .noneMatch(b -> b.visible && xy[0] < b.getRight() + 2 && xy[0] + w + 2 > b.getX() && xy[1] < b.getBottom() + 2 && xy[1] + 18 > b.getY())) {
               Button back = Button.builder(Component.translatable("potsmod.title.back"), b -> {
                  keptNative.clear();
                  nativeReturn.clear();
                  minecraft.setScreen(new TitleScreen());
               }).bounds(xy[0], xy[1], w, 16).build();
               buttons.add(back);
               nativeReturn = new WeakReference<>(back);
               break;
            }
         }
      }
   }

   public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
      FarmGui.banner(g, 0, 0, this.width, this.height);
   }

   public void render(GuiGraphics g, int mx, int my, float delta) {
      int x = this.card.x;
      int y = this.card.y;
      int w = this.card.w;
      int h = this.card.h;
      if (PotsmodConfig.getData().isFieldGuideRopes()) {
         for (int peg : new int[]{x + 15, x + w - 16}) {
            g.fill(peg - 1, 0, peg + 2, y + 5, -12043728);
            g.fill(peg, 0, peg + 1, y + 5, -4484760);

            for (int yy = 2; yy < y + 3; yy += 5) {
               g.fill(peg - 1, yy, peg + 1, Math.min(yy + 1, y + 5), -7510714);
            }
         }
      }

      FarmGui.pixelBox(g, x + 3, y + 4, w, h, -2028269029, 3);
      FarmGui.pixelBox(g, x, y, w, h, -13162210, 3);
      FarmGui.pixelBox(g, x + 1, y + 1, w - 2, h - 2, -4352929, 2);
      FarmGui.pixelBox(g, x + 2, y + 2, w - 4, h - 4, -14272722, 1);
      g.fill(x + 5, y + 5, x + w - 5, y + 6, -11509173);
      g.fill(x + 5, y + h - 5, x + w - 5, y + h - 4, -12168898);

      for (int peg : new int[]{x + 4, x + w - 6}) {
         g.fill(peg, y + 3, peg + 2, y + 5, -1652329);
         g.fill(peg, y + 4, peg + 1, y + 5, -8167871);
      }

      super.render(g, mx, my, delta);
   }

   private static record Box(int x, int y, int w, int h) {
   }

   private final class FarmButton extends AbstractButton {
      final FarmGui.Icon icon;
      final int style;
      final Button nativeButton;
      final Runnable local;

      FarmButton(int x, int y, int w, int h, Component message, FarmGui.Icon icon, int style, Button b) {
         super(x, y, w, h, message);
         this.icon = icon;
         this.style = style;
         this.nativeButton = b;
         this.local = null;
      }

      FarmButton(int x, int y, int w, int h, Component message, FarmGui.Icon icon, int style, Runnable r) {
         super(x, y, w, h, message);
         this.icon = icon;
         this.style = style;
         this.nativeButton = null;
         this.local = r;
      }

      public void onPress(InputWithModifiers input) {
         if (this.active) {
            if (this.nativeButton != null) {
               if (this.nativeButton.active && this.nativeButton.visible) {
                  this.nativeButton.onPress(input);
               }
            } else {
               this.local.run();
            }
         }
      }

      protected void updateWidgetNarration(NarrationElementOutput out) {
         this.defaultButtonNarrationText(out);
      }

      public void renderContents(GuiGraphics g, int mx, int my, float delta) {
         int x = this.getX();
         int y = this.getY();
         int w = this.getWidth();
         int h = this.getHeight();
         boolean lit = this.active && this.isHoveredOrFocused();
         int paper = this.style == 0
            ? (lit ? -6227 : -1587573)
            : (this.style == 1 ? (lit ? -11377077 : -13022407) : (this.style == 2 ? (lit ? -11511736 : -13549000) : (lit ? -12299452 : -14272722)));
         int edge = lit ? -7002 : (this.style == 0 ? -6720183 : (this.style == 1 ? -8154771 : (this.style == 2 ? -9931682 : paper)));
         FarmGui.inset(g, x, y, w, h, paper, edge);
         int ink = !this.active ? -5328219 : (this.style == 0 ? -13358559 : -4916);
         float preferred = Math.clamp(Math.min((float)FarmTitleScreen.this.card.w / 181.0F, (float)FarmTitleScreen.this.card.h / 212.0F), 1.0F, 1.85F);
         float scale = this.style < 2 ? preferred : Math.max(1.0F, preferred * 0.92F);
         int pad = Math.max(4, Math.round(5.0F * scale));
         int left = x + pad;
         int right = x + w - pad;
         if (this.icon != null) {
            int size = Math.min(Math.round((float)(this.style < 2 ? 16 : 12) * scale), h - 4);
            FarmGui.sprite(g, this.icon, left, y + (h - size) / 2, size);
            left += size + pad;
            if (this.style < 2 && w >= 138) {
               int arrow = (int)(10.0F * scale);
               FarmGui.sprite(g, FarmGui.Icon.NEXT, right - arrow, y + (h - arrow) / 2, arrow);
               right -= arrow + pad;
            }
         }

         String label = this.getMessage().getString();
         int tw = Math.max(1, GuiStyle.styledWidth(FarmTitleScreen.this.font, label));
         scale = Math.max(0.85F, Math.min(scale, Math.min((float)(right - left) / (float)tw, (float)(h - 3) / 9.0F)));
         int tx = this.icon == null ? left + Math.max(0, Math.round(((float)(right - left) - (float)tw * scale) / 2.0F)) : left;
         int ty = y + Math.round(((float)h - 9.0F * scale) / 2.0F) + 1;
         FarmGui.heading(g, FarmTitleScreen.this.font, label, tx, ty, right - tx, scale, ink);
         if (this.isFocused()) {
            g.fill(x + 2, y + 2, x + 4, y + h - 2, this.style == 0 ? -10663370 : -1655433);
         }
      }
   }
}
