package org.pots.potsmod.features;

import com.wynntils.core.components.Managers;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.ChestMenu;
import org.pots.potsmod.PotsmodClient;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.gui.screen.ClassAtlasMenu;
import org.pots.potsmod.gui.screen.CharacterAtlasActive;
import org.pots.potsmod.gui.screen.ClassSelectionScreen;

public final class ClassSelectionMenuFeature {
   private static final String CLASS_SELECTION_TITLE = "\udaff\udfd5\ue01f";
   private static boolean initialized;
   private static ChestMenu nativeBypass;
   private static ChestMenu lastReported;
   private static NativeRoute nativeRoute;

   private ClassSelectionMenuFeature() {
   }

   public static void init() {
      if (initialized) return;
      initialized = true;
      // Fabric can invoke Potsmod before Wynntils. Both entrypoints have finished at CLIENT_STARTED.
      ClientLifecycleEvents.CLIENT_STARTED.register(client -> CharacterAtlasActive.register());
      // WynnExtras can clear its pending target on its first render. Claim the native
      // hand-off before that render, with an end-tick check for late-arriving menu state.
      ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
         if (PotsmodConfig.getData().isClassAtlasEnabled() && client.player != null && client.getConnection() != null
               && screen instanceof AbstractContainerScreen<?> nativeScreen
               && nativeScreen.getMenu() instanceof ChestMenu menu && menu.getRowCount() == 6
               && isSelectionTitle(nativeScreen.getTitle().getString(), Managers.Connection.onServer())
               && WynnExtrasBankRoute.isPending()) {
            nativeBypass = menu;
         }
      });
      ClientTickEvents.END_CLIENT_TICK.register(client -> {
         CharacterAtlasActive.tick(client);
         tryOpenAtlas(client);
      });
   }

   private static boolean isSelectionTitle(String title, boolean onWynncraft) {
      // The font glyph and actual menu contents identify Wynncraft even on an alias or proxy.
      // Plain English alone is intentionally not enough when the Wynncraft flag isn't set.
      String plain = title.strip().replaceAll("(?i)§[0-9A-FK-ORX]", "").toLowerCase(Locale.ROOT);
      if (plain.contains("delet") || plain.contains("backup") || plain.contains("confirm")
            || plain.contains("create") || plain.contains("restore")) return false;
      return title.contains(CLASS_SELECTION_TITLE)
            || (onWynncraft && ("select a character".equals(plain) || "select your character".equals(plain)));
   }

   private static void tryOpenAtlas(Minecraft client) {
      LocalPlayer player = client.player;
      ClientPacketListener connection = client.getConnection();
      if (nativeBypass != null && (player == null || player.containerMenu != nativeBypass)) nativeBypass = null;
      if (lastReported != null && (player == null || player.containerMenu != lastReported)) lastReported = null;
      if (nativeRoute != null) {
         if (player != nativeRoute.player || connection != nativeRoute.connection || ++nativeRoute.ticks > 45) {
            nativeRoute = null;
         } else if (player.containerMenu != nativeRoute.origin
               && client.screen instanceof AbstractContainerScreen<?> shown
               && shown.getMenu() == player.containerMenu) {
            if (shown.getMenu() instanceof ChestMenu next) nativeBypass = next;
            nativeRoute = null;
            return;
         }
      }
      if (!PotsmodConfig.getData().isClassAtlasEnabled() || player == null || connection == null
            || !(client.screen instanceof AbstractContainerScreen<?> nativeScreen)
            || !(nativeScreen.getMenu() instanceof ChestMenu menu)
            || menu != player.containerMenu || menu == nativeBypass || menu.getRowCount() != 6
            || !isSelectionTitle(nativeScreen.getTitle().getString(), Managers.Connection.onServer())
            || !menu.getCarried().isEmpty()) return;

      if (WynnExtrasBankRoute.isPending()) {
         // WynnExtras highlights and clicks through the native container. Keep it until
         // this menu closes, including the ticks after WynnExtras clears its pending target.
         nativeBypass = menu;
         return;
      }

      // The screen and inventory snapshots travel in separate packets. Do not depend on
      // AFTER_INIT ordering or give up on the live screen before the inventory arrives.
      List<ClassAtlasMenu.Entry> entries = ClassAtlasMenu.read(menu);
      if (entries.stream().noneMatch(ClassAtlasMenu.Entry::actionable)) {
         if (menu != lastReported && menu.getItems().stream().limit(54).anyMatch(item -> !item.isEmpty())) {
            lastReported = menu;
            PotsmodClient.LOGGER.info("Class Atlas left the character book native while it waits for playable slots (delete controls: {})",
                  ClassAtlasMenu.isManagementView(menu));
         }
         return;
      }
      PotsmodClient.LOGGER.info("Class Atlas opened with {} slots", entries.size());
      client.setScreen(new ClassSelectionScreen(nativeScreen, menu, entries, player, connection));
   }

   public static void openNative(Minecraft client, ClassSelectionScreen atlas, AbstractContainerScreen<?> screen, boolean manage) {
      if (client.screen != atlas || !(screen.getMenu() instanceof ChestMenu menu)
            || client.player == null || client.player.containerMenu != menu) return;
      // Preserve the override through resize/re-init. A different server menu resets it.
      nativeBypass = menu;
      nativeRoute = manage ? new NativeRoute(menu, client.player, client.getConnection()) : null;
      client.setScreen(screen);
   }

   private static final class NativeRoute {
      private final ChestMenu origin;
      private final LocalPlayer player;
      private final ClientPacketListener connection;
      private int ticks;

      private NativeRoute(ChestMenu origin, LocalPlayer player, ClientPacketListener connection) {
         this.origin = origin;
         this.player = player;
         this.connection = connection;
      }
   }

   /** Optional interop: don't link WynnExtras or initialize its bank class if it isn't installed. */
   private record WynnExtrasBankRoute(Method id, Method name, Method level) {
      private static WynnExtrasBankRoute access = find();

      private static WynnExtrasBankRoute find() {
         if (!FabricLoader.getInstance().isModLoaded("wynnextras")) return null;
         try {
            Class<?> overlay = Class.forName("julianh06.wynnextras.features.bankoverlay.BankOverlay2", false,
                  ClassSelectionMenuFeature.class.getClassLoader());
            return new WynnExtrasBankRoute(accessor(overlay, "Id", String.class),
                  accessor(overlay, "Name", String.class), accessor(overlay, "Level", int.class));
         } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
            PotsmodClient.LOGGER.debug("WynnExtras bank hand-off is unavailable", error);
            return null;
         }
      }

      private static Method accessor(Class<?> owner, String part, Class<?> returnType) throws NoSuchMethodException {
         Method method = owner.getMethod("getTargetCharacter" + part + "ForClassMenu");
         if (!Modifier.isStatic(method.getModifiers()) || method.getReturnType() != returnType) {
            throw new NoSuchMethodException(method.toString());
         }
         return method;
      }

      private static boolean isPending() {
         WynnExtrasBankRoute route = access;
         if (route == null) return false;
         try {
            return hasText(route.id().invoke(null)) || hasText(route.name().invoke(null))
                  || (int) route.level().invoke(null) > 0;
         } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
            access = null;
            PotsmodClient.LOGGER.debug("WynnExtras bank hand-off stopped responding", error);
            return false;
         }
      }

      private static boolean hasText(Object value) {
         return value instanceof String text && !text.isBlank();
      }
   }
}
