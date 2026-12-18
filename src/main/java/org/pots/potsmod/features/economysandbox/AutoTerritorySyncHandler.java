package org.pots.potsmod.features.economysandbox;

import com.wynntils.core.WynntilsMod;
import com.wynntils.core.components.Models;
import com.wynntils.handlers.wrappedscreen.event.WrappedScreenOpenEvent;
import com.wynntils.mc.event.ContainerClickEvent;
import com.wynntils.models.territories.TerritoryInfo;
import com.wynntils.screens.territorymanagement.TerritoryManagementScreen;
import java.io.IOException;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Disconnect;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import org.pots.potsmod.PotsmodClient;
import org.pots.potsmod.features.TerritoryApiFeature;
import org.pots.potsmod.managers.FeatureManager;
import org.pots.potsmod.managers.RankManager;

public final class AutoTerritorySyncHandler {
   private static AutoTerritorySyncHandler active;
   private final EconomySandboxState previous;
   private final Object connection;
   private final Object world;
   private String guild;
   private ChestMenu window;
   private boolean clicked;
   private boolean list;
   private boolean received;
   private boolean full;
   private boolean wantedNewPage;
   private boolean haveManage;
   private int age;
   private int quiet;
   private int closedTicks;
   private int expected = -1;
   private final BitSet fresh = new BitSet(45);
   private final ItemStack[] packet = new ItemStack[45];
   private final ImportPages<ImportRow> pages = new ImportPages<>();

   private AutoTerritorySyncHandler(Minecraft mc, EconomySandboxState state) {
      this.previous = state;
      this.connection = mc.getConnection();
      this.world = mc.level;
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)mc -> {
         AutoTerritorySyncHandler a = active;
         if (a != null) {
            try {
               a.tick(mc);
            } catch (RuntimeException var3) {
               PotsmodClient.LOGGER.warn("Could not import guild territories", var3);
               a.fail(mc, "Could not read the territory list. Your practice setup was kept.");
            }
         }
      });
      ClientPlayConnectionEvents.DISCONNECT.register((Disconnect)(handler, mc) -> {
         stop();
         LiveImportObservations.clear();
      });
   }

   public static void start(EconomySandboxState state) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.getConnection() != null && mc.level != null) {
         stop();
         active = new AutoTerritorySyncHandler(mc, state);
         WynntilsMod.registerEventListener(active);
         message(mc, "Reading your guild's territory pages…", ChatFormatting.GRAY);
         mc.setScreen(null);
         mc.getConnection().sendCommand("gu manage");
      } else {
         message(mc, "Join a Wynncraft world before loading your territories.", ChatFormatting.YELLOW);
      }
   }

   public static void stop() {
      AutoTerritorySyncHandler old = active;
      active = null;
      if (old != null) {
         WynntilsMod.unregisterEventListener(old);
      }
   }

   private static String text(Component c) {
      return Objects.toString(ChatFormatting.stripFormatting(c.getString()), "").strip();
   }

   private boolean matchGuild(String name) {
      if (name.isEmpty()) {
         return false;
      } else {
         String model = Models.Guild.getGuildName();
         return (model == null || model.isBlank() || name.equalsIgnoreCase(model)) && (this.guild == null || name.equalsIgnoreCase(this.guild));
      }
   }

   @SubscribeEvent(
      priority = EventPriority.LOWEST
   )
   public void wrapping(WrappedScreenOpenEvent e) {
      if (active == this
         && e.getWrappedScreenClass() == TerritoryManagementScreen.class
         && Minecraft.getInstance().screen instanceof AbstractContainerScreen<?> s
         && this.haveManage
         && this.matchGuild(ImportPages.guild(text(s.getTitle()), "Territories"))) {
         e.setOpenScreen(false);
      }
   }

   private boolean bind(Minecraft mc) {
      if (active == this
         && this.connection == mc.getConnection()
         && this.world == mc.level
         && mc.player != null
         && mc.screen instanceof AbstractContainerScreen<?> screen
         && screen.getMenu() instanceof ChestMenu menu
         && mc.player.containerMenu == menu) {
         String title = text(screen.getTitle());
         String manageGuild = ImportPages.guild(title, "Manage");
         String listGuild = ImportPages.guild(title, "Territories");
         boolean isList = !listGuild.isEmpty();
         if (isList
            ? this.haveManage && this.matchGuild(listGuild) && menu.getRowCount() == 5
            : this.matchGuild(manageGuild) && menu.getRowCount() * 9 > 14 && !this.list) {
            if (this.window != menu) {
               if (this.list && !this.wantedNewPage || this.haveManage && !isList && this.window != null) {
                  return false;
               }

               this.window = menu;
               this.list = isList;
               this.resetWitness(true);
            }

            if (!isList) {
               this.guild = manageGuild;
               this.haveManage = true;
            }

            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private void resetWitness(boolean forget) {
      this.full = this.received = false;
      this.fresh.clear();
      this.quiet = 0;
      if (forget) {
         Arrays.fill(this.packet, ItemStack.EMPTY);
      }
   }

   private static boolean pageSlot(int slot) {
      return ImportPages.grid(slot) || slot == 9 || slot == 27;
   }

   public static void onContent(ClientboundContainerSetContentPacket e) {
      if (active != null && Minecraft.getInstance().isSameThread()) {
         active.content(e);
      }
   }

   private void content(ClientboundContainerSetContentPacket e) {
      Minecraft mc = Minecraft.getInstance();
      if (this.bind(mc) && e.containerId() == this.window.containerId) {
         int n = this.window.getRowCount() * 9;
         if (e.items().size() >= n) {
            if (!this.list) {
               this.observePaper((ItemStack)e.items().get(14));
            } else {
               for (int i = 0; i < 45; i++) {
                  this.packet[i] = ((ItemStack)e.items().get(i)).copy();
               }

               this.full = true;
               this.fresh.clear();
               this.received = true;
               this.quiet = 0;
            }
         }
      }
   }

   public static void onSlot(ClientboundContainerSetSlotPacket e) {
      if (active != null && Minecraft.getInstance().isSameThread()) {
         active.slot(e);
      }
   }

   private void slot(ClientboundContainerSetSlotPacket e) {
      Minecraft mc = Minecraft.getInstance();
      if (this.bind(mc) && e.getContainerId() == this.window.containerId) {
         int i = e.getSlot();
         if (!this.list) {
            if (i == 14) {
               this.observePaper(e.getItem());
            }
         } else if (i >= 0 && i < 45 && pageSlot(i)) {
            if (!ItemStack.matches(this.packet[i], e.getItem())) {
               this.full = false;
            }

            this.packet[i] = e.getItem().copy();
            this.fresh.set(i);
            this.received = true;
            this.quiet = 0;
         }
      }
   }

   private static boolean territoryPaper(ItemStack stack) {
      return stack.is(Items.PAPER) && ImportPages.territoryPaper(text(stack.getHoverName()));
   }

   private void observePaper(ItemStack stack) {
      if (territoryPaper(stack)) {
         this.expected = ImportPages.paperCount(text(stack.getHoverName()));
      }
   }

   @SubscribeEvent
   public void manual(ContainerClickEvent e) {
      Minecraft mc = Minecraft.getInstance();
      if (this.bind(mc) && !this.list && e.getContainerMenu() == this.window && e.getSlotNum() == 14 && territoryPaper(e.getItemStack())) {
         this.observePaper(e.getItemStack());
         this.clicked = true;
      }
   }

   private void tick(Minecraft mc) {
      if (this.connection == mc.getConnection() && this.world == mc.level && mc.player != null) {
         if (++this.age > 600) {
            this.fail(
               mc,
               this.list && this.expected < 0
                  ? "Couldn’t confirm the complete roster. Your practice setup was kept."
                  : "Territory import timed out before all pages arrived. Your practice setup was kept."
            );
         } else if (mc.screen == null) {
            if (this.haveManage && ++this.closedTicks > 6) {
               this.fail(mc, "Territory import cancelled. Your practice setup was kept.");
            }
         } else if (!this.bind(mc)) {
            this.fail(mc, "Unexpected menu. No territories were imported.");
         } else {
            this.closedTicks = 0;
            if (mc.gameMode != null && this.window.getCarried().isEmpty()) {
               if (!this.list) {
                  ItemStack stack = this.window.getSlot(14).getItem();
                  if (!this.clicked && territoryPaper(stack)) {
                     this.observePaper(stack);
                     if (this.expected == 0) {
                        this.fail(mc, "Your guild lists no territories. Your practice setup was kept.");
                        return;
                     }

                     this.clicked = true;
                     this.click(mc, 14);
                  }
               } else if (this.received && ++this.quiet >= 6) {
                  boolean authoritative = this.full || this.fresh.cardinality() == 37;
                  String prev = this.name(9);
                  String next = this.name(27);
                  if (this.control(9, "Previous Page") && this.control(27, "Next Page")) {
                     Map<String, ImportRow> rows = new LinkedHashMap<>();
                     boolean gap = false;

                     for (int i = 0; i < 45; i++) {
                        if (ImportPages.grid(i)) {
                           ItemStack stack = this.packet[i];
                           if (!stack.isEmpty() && !filler(stack)) {
                              Optional<ImportRow> parsed = ImportRow.read(stack);
                              if (parsed.isEmpty() || gap) {
                                 return;
                              }

                              ImportRow item = parsed.get();
                              String key = item.name();
                              if (key.isEmpty() || rows.put(key, item) != null) {
                                 return;
                              }
                           } else {
                              gap = true;
                           }
                        }
                     }

                     Set<String> crossCheck = null;
                     if (this.expected < 0 && !next.equals("Next Page") && !this.pages.mustRewind(prev.equals("Previous Page"))) {
                        TerritoryApiFeature api = FeatureManager.getTerritoryApiFeature();
                        if (api == null || api.freshRows().isEmpty()) {
                           return;
                        }

                        crossCheck = new HashSet<>();

                        for (TerritoryInfo row : api.freshRows()) {
                           if (row != null && row.getGuildInfo() != null && this.guild.equalsIgnoreCase(row.getGuild())) {
                              crossCheck.add(row.getName());
                           }
                        }

                        if (!this.pages.matchesWith(rows.keySet(), crossCheck)) {
                           return;
                        }
                     }

                     ImportPages.Move move = this.pages
                        .consider(
                           rows,
                           prev.equals("Previous Page"),
                           next.equals("Next Page"),
                           authoritative || crossCheck != null,
                           crossCheck == null ? this.expected : crossCheck.size()
                        );
                     if (move != ImportPages.Move.WAIT) {
                        if (move == ImportPages.Move.FINISH) {
                           this.finish(mc);
                        } else {
                           this.wantedNewPage = true;
                           this.resetWitness(false);
                           this.click(mc, move == ImportPages.Move.PREVIOUS_PAGE ? 9 : 27);
                        }
                     }
                  }
               }
            }
         }
      } else {
         stop();
      }
   }

   private String name(int i) {
      return this.packet[i].isEmpty() ? "" : text(this.packet[i].getHoverName());
   }

   private static boolean filler(ItemStack i) {
      if (i.getItem() instanceof BlockItem b && b.getBlock() instanceof StainedGlassPaneBlock && text(i.getHoverName()).isEmpty()) {
         return true;
      }

      return false;
   }

   private boolean control(int i, String wanted) {
      return this.packet[i].isEmpty() || filler(this.packet[i]) || this.name(i).equals(wanted);
   }

   private void click(Minecraft mc, int slot) {
      mc.gameMode.handleInventoryMouseClick(this.window.containerId, slot, 0, ClickType.PICKUP, mc.player);
   }

   private void finish(Minecraft mc) {
      Collection<ImportRow> items = this.pages.result().values();
      EconomySandboxState staged = GuildImportRoster.stage(this.guild, items, this.previous);

      try {
         EconomySandboxStorage.writeCurrentState(staged);
      } catch (IOException var6) {
         PotsmodClient.LOGGER.warn("Unable to save imported territory roster", var6);
         this.fail(mc, "Couldn't save the import. Your old practice setup was kept.");
         return;
      }

      stop();

      try {
         LiveImportObservations.record(mc, this.guild, items, staged);
      } catch (RuntimeException var5) {
         PotsmodClient.LOGGER.warn("Could not share the recent guild observation", var5);
      }

      if (mc.player != null && this.window == mc.player.containerMenu) {
         mc.player.closeContainer();
      }

      mc.setScreen(new EconomySandboxScreen());
      message(mc, "Loaded " + items.size() + " territories from " + this.guild + "'s management menu.", ChatFormatting.GREEN);
   }

   private void fail(Minecraft mc, String reason) {
      if (active == this) {
         stop();
         message(mc, reason, ChatFormatting.YELLOW);
      }
   }

   private static void message(Minecraft mc, String text, ChatFormatting color) {
      if (mc.gui != null) {
         mc.gui.getChat().addMessage(RankManager.buildPotsmodPrefix().append(Component.literal(text).withStyle(color)));
      }
   }
}
