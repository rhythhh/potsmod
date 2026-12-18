package org.pots.potsmod.features;

import com.wynntils.core.components.Models;
import com.wynntils.core.text.StyledText;
import com.wynntils.core.text.fonts.WynnFont;
import com.wynntils.models.territories.TerritoryAttackTimer;
import com.wynntils.utils.colors.CustomColor;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.AfterEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.pots.potsmod.PotsmodClient;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.managers.FeatureManager;
import org.pots.potsmod.managers.KeybindManager;
import org.pots.potsmod.managers.SchedulerManager;
import org.pots.potsmod.models.api.TerritoryResponse;
import org.pots.potsmod.models.records.NearbyTerritoryEntry;
import org.pots.potsmod.models.records.QueuedTerritoryEntry;
import org.pots.potsmod.models.records.Territory;
import org.pots.potsmod.models.records.TerritoryPalette;
import org.pots.potsmod.render.Render3D;
import org.pots.potsmod.util.WynncraftAPI;

public class WarTimersFeature extends Feature {
   private static final int RENDER_MIN_Y = 0;
   private static final int RENDER_MAX_Y = 512;
   private final Map<String, Territory> territories = new HashMap<>();
   private boolean showAll;

   public static void registerKeys() {
      KeybindManager.registerKeybinding("Show unqueued territories", -1, () -> {
         WarTimersFeature f = FeatureManager.getWarTimersFeature();
         if (f != null && f.isEnabled()) {
            f.showAll = !f.showAll;
         }
      });
   }

   @Override
   public void init() {
      this.loadTerritoriesAsync();
      WorldRenderEvents.AFTER_ENTITIES.register((AfterEntities)context -> this.runSafe("render", () -> this.render(context)));
      this.scheduleWarn();
   }

   private void loadTerritoriesAsync() {
      WynncraftAPI.territoryResponseAsync().whenComplete((response, throwable) -> {
         if (throwable != null) {
            PotsmodClient.LOGGER.warn("Failed to load territory data", throwable);
         } else {
            Minecraft.getInstance().execute(() -> this.replaceTerritories((Map<String, TerritoryResponse>)response));
         }
      });
   }

   private void replaceTerritories(Map<String, TerritoryResponse> response) {
      this.territories.clear();
      if (response != null && !response.isEmpty()) {
         response.forEach((name, territoryResponse) -> {
            Territory territory = this.toTerritory(name, territoryResponse);
            if (territory != null) {
               this.territories.put(name, territory);
            }
         });
      }
   }

   private Territory toTerritory(String name, TerritoryResponse response) {
      if (name != null && response != null && response.location() != null) {
         int[] start = response.location().start();
         int[] end = response.location().end();
         return start != null && end != null && start.length >= 2 && end.length >= 2
            ? new Territory(name, this.toTerritoryCorner(start), this.toTerritoryCorner(end))
            : null;
      } else {
         return null;
      }
   }

   private BlockPos toTerritoryCorner(int[] location) {
      return new BlockPos(location[0], 0, location[1]);
   }

   private void scheduleWarn() {
      SchedulerManager.scheduleRepeating(this::warnUpcomingTerritories, () -> PotsmodConfig.getData().getWarnTime() * 20, () -> false);
   }

   private void warnUpcomingTerritories() {
      Minecraft mc = Minecraft.getInstance();
      if (!this.isDisabled() && mc.player != null && PotsmodConfig.getData().getTerritoryWarningCount() > 0) {
         MutableComponent prefix = StyledText.fromString(
               WynnFont.asBackgroundFont("QUEUES", CustomColor.fromInt(-1152146), CustomColor.fromInt(-12905660), "NONE", "FLAG")
            )
            .getComponent();
         long now = System.currentTimeMillis();
         long maxWarningWindowMillis = (long)PotsmodConfig.getData().getMaxTimeTerr() * 60000L;
         Models.GuildAttackTimer
            .getUpcomingTimers()
            .filter(timer -> this.isTimerWithinWarningWindow(timer, now, maxWarningWindowMillis))
            .sorted(Comparator.comparingLong(TerritoryAttackTimer::timerEnd))
            .limit((long)PotsmodConfig.getData().getTerritoryWarningCount())
            .map(this::createWarningLine)
            .forEach(line -> mc.player.displayClientMessage(prefix.copy().append(line), false));
      }
   }

   private boolean isTimerWithinWarningWindow(TerritoryAttackTimer timer, long now, long maxWarningWindowMillis) {
      long remainingMillis = timer.timerEnd() - now;
      return remainingMillis >= 0L && remainingMillis < maxWarningWindowMillis;
   }

   private Component createWarningLine(TerritoryAttackTimer timer) {
      return Component.literal(" " + timer.territoryName() + " - " + this.timeFromNow(timer.timerEnd()) + "\n").withColor(-1152146);
   }

   @Override
   public void setEnabled(boolean enabled) {
      this.enabled = enabled;
   }

   private String timeFromNow(long end) {
      long diff = Math.max(0L, end - System.currentTimeMillis());
      int minutes = Math.toIntExact(diff / 60000L);
      int seconds = Math.toIntExact(diff / 1000L % 60L);
      return String.format("%02d:%02d", minutes, seconds);
   }

   public void render(WorldRenderContext ctx) {
      LocalPlayer player = Minecraft.getInstance().player;
      if (player != null && !this.territories.isEmpty()) {
         BlockPos playerPosition = player.blockPosition().atY(0);
         List<TerritoryAttackTimer> upcomingTimers = Models.GuildAttackTimer.getUpcomingTimers().toList();
         int maximumDistanceSquared = this.getMaximumDistanceSquared();
         TerritoryPalette queuedPalette = this.queuedPalette();
         this.collectQueuedTerritories(upcomingTimers, playerPosition, maximumDistanceSquared)
            .forEach(entry -> this.renderTerritory(ctx, entry.territory(), playerPosition, queuedPalette));
         if (this.showAll) {
            Set<String> queuedTerritoryNames = upcomingTimers.stream().<String>map(TerritoryAttackTimer::territoryName).collect(Collectors.toSet());
            TerritoryPalette unqueuedPalette = this.unqueuedPalette();
            this.collectUnqueuedTerritories(queuedTerritoryNames, playerPosition, maximumDistanceSquared)
               .forEach(entry -> this.renderTerritory(ctx, entry.territory(), playerPosition, unqueuedPalette));
         }
      }
   }

   private TerritoryPalette queuedPalette() {
      return new TerritoryPalette(PotsmodConfig.getData().getColor(), PotsmodConfig.getData().getColorInside());
   }

   private TerritoryPalette unqueuedPalette() {
      return new TerritoryPalette(PotsmodConfig.getData().getNotQColor(), PotsmodConfig.getData().getNotQInsideColor());
   }

   private int getMaximumDistanceSquared() {
      int maximumDistance = PotsmodConfig.getData().getMaximumDistance();
      return maximumDistance * maximumDistance;
   }

   private List<QueuedTerritoryEntry> collectQueuedTerritories(List<TerritoryAttackTimer> upcomingTimers, BlockPos playerPosition, int maximumDistanceSquared) {
      return upcomingTimers.stream()
         .map(timer -> this.toQueuedTerritoryEntry(timer, playerPosition))
         .filter(entry -> entry != null && entry.distanceSquared() <= maximumDistanceSquared)
         .sorted(Comparator.comparingLong(QueuedTerritoryEntry::timerEnd).thenComparingInt(QueuedTerritoryEntry::distanceSquared))
         .limit((long)PotsmodConfig.getData().getMaximumTerritories())
         .toList();
   }

   private QueuedTerritoryEntry toQueuedTerritoryEntry(TerritoryAttackTimer timer, BlockPos playerPosition) {
      Territory territory = this.territories.get(timer.territoryName());
      return territory == null ? null : new QueuedTerritoryEntry(territory, territory.distanceSquaredTo(playerPosition), timer.timerEnd());
   }

   private List<NearbyTerritoryEntry> collectUnqueuedTerritories(Set<String> queuedTerritoryNames, BlockPos playerPosition, int maximumDistanceSquared) {
      return this.territories
         .values()
         .stream()
         .filter(territory -> !queuedTerritoryNames.contains(territory.name()))
         .map(territory -> new NearbyTerritoryEntry(territory, territory.distanceSquaredTo(playerPosition)))
         .filter(entry -> entry.distanceSquared() <= maximumDistanceSquared)
         .sorted(Comparator.comparingInt(NearbyTerritoryEntry::distanceSquared))
         .limit((long)PotsmodConfig.getData().getMaximumTerritories())
         .toList();
   }

   private void renderTerritory(WorldRenderContext ctx, Territory territory, BlockPos playerPosition, TerritoryPalette palette) {
      int color = palette.colorFor(territory.contains(playerPosition));
      Render3D.box(ctx, territory.minCorner().atY(0), territory.maxCorner().atY(512), color);
   }
}
