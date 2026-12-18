package org.pots.potsmod.overlays;

import java.util.Locale;
import lombok.Generated;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.config.choices.RadianceOverlayMode;
import org.pots.potsmod.features.radiance.CloudflareSync;
import org.pots.potsmod.features.radiance.RadianceCooldownParser;
import org.pots.potsmod.features.radiance.WarStateTracker;
import org.pots.potsmod.managers.FeatureManager;
import org.pots.potsmod.mixin.PlayerListHudAccessor;
import org.pots.potsmod.models.radiance.CooldownOverlayLine;
import org.pots.potsmod.models.radiance.RadianceSyncEntry;
import org.pots.potsmod.models.render.TextOverlay;

public class RadianceOverlaySync implements TextOverlay {
   private static final long OVERLAY_MAX_MS = 15000L;
   private static final long CONNECTION_NOTICE_TIMEOUT_MS = 6000L;
   private final WarStateTracker warStateTracker;
   private final CloudflareSync cloudflareSync = new CloudflareSync();
   private long timerStartMs;
   private double timerDurationSeconds;
   private double timerBufferedDurationSeconds;
   private boolean timerActive;
   private boolean pinged;
   private long castPromptUntilMs;
   private boolean wasOnCooldown;
   private boolean connectionNoticePending;
   private long connectionNoticeDeadlineMs;
   private boolean syncConnectionActive;
   private boolean manualConnectRequested;

   public void onJoin() {
      this.connectionNoticePending = false;
      this.syncConnectionActive = false;
      this.manualConnectRequested = false;
      this.warStateTracker.reset();
      this.cloudflareSync.reset();
   }

   public boolean isRequireWar() {
      return PotsmodConfig.getData().isRadianceSyncRequireWar();
   }

   public void setRequireWar(boolean requireWar) {
      if (PotsmodConfig.getData().isRadianceSyncRequireWar() != requireWar) {
         PotsmodConfig.getData().setRadianceSyncRequireWar(requireWar);
      }
   }

   public void setManualConnectRequested(boolean manualConnectRequested) {
      if (this.manualConnectRequested != manualConnectRequested) {
         this.manualConnectRequested = manualConnectRequested;
         if (!manualConnectRequested && !this.syncConnectionActive) {
            this.connectionNoticePending = false;
            this.cloudflareSync.reset();
         }
      }
   }

   public int getSelfAspectTier() {
      return PotsmodConfig.getData().getRadianceSyncSelfTier();
   }

   public void setSelfAspectTier(int tier) {
      if (tier >= 0 && tier <= 3 && PotsmodConfig.getData().getRadianceSyncSelfTier() != tier) {
         PotsmodConfig.getData().setRadianceSyncSelfTier(tier);
      }
   }

   public RadianceOverlayMode getOverlayMode() {
      RadianceOverlayMode mode = PotsmodConfig.getData().getRadianceSyncOverlayMode();
      return mode == null ? RadianceOverlayMode.CAST : mode;
   }

   public boolean isStatusOverlayMode() {
      return this.getOverlayMode() == RadianceOverlayMode.STATUS;
   }

   public String getGroupKey() {
      String key = PotsmodConfig.getData().getRadianceSyncGroupKey();
      return key == null ? "" : key;
   }

   public void setGroupKey(String key) {
      String normalised = key == null ? "" : key.trim();
      if (!normalised.equals(this.getGroupKey())) {
         PotsmodConfig.getData().setRadianceSyncGroupKey(normalised);
         this.cloudflareSync.reset();
      }
   }

   public void onClientTick(Minecraft client) {
      long now = System.currentTimeMillis();
      if (client != null && client.player != null) {
         String key = this.getGroupKey();
         String playerName = client.player.getGameProfile().name();
         String playerUuid = client.player.getGameProfile().id() == null ? "" : client.player.getGameProfile().id().toString();
         boolean warActive = this.warStateTracker.isInWar();
         boolean connectAllowed = warActive || this.manualConnectRequested;
         this.updateSyncConnection(client, now, key, playerName, playerUuid, connectAllowed);
         if (PotsmodConfig.getData().isRadianceSyncRequireWar() && !warActive) {
            this.clearTimer();
            this.clearCastPrompt();
            this.wasOnCooldown = false;
         } else {
            boolean statusMode = this.isStatusOverlayMode();
            Double cooldownSecondsBoxed = this.getCooldownRemainingSeconds(client);
            boolean onCooldown = cooldownSecondsBoxed != null;
            if (cooldownSecondsBoxed != null && !this.wasOnCooldown) {
               double cooldownSeconds = cooldownSecondsBoxed;
               double remainingDuration = this.getDetectedRemainingDurationSeconds(PotsmodConfig.getData().getRadianceSyncSelfTier(), cooldownSeconds);
               this.cloudflareSync.send(PotsmodConfig.getData().getRadianceSyncSelfTier(), this.toMillis(remainingDuration));
               if (statusMode) {
                  this.startTimerAt(now, remainingDuration, remainingDuration);
               }
            }

            this.wasOnCooldown = onCooldown;
            RadianceSyncEntry cfEntry = this.cloudflareSync.consumePending();
            if (cfEntry != null) {
               int tier = cfEntry.tier();
               if (tier >= 0 && tier <= 3) {
                  double remainingDuration = this.getRemoteRemainingDurationSeconds(now, cfEntry, tier);
                  if (remainingDuration > 0.0) {
                     double buffered = statusMode
                        ? remainingDuration
                        : this.applyCastModePairBuffer(PotsmodConfig.getData().getRadianceSyncSelfTier(), tier, remainingDuration);
                     this.startTimerAt(now, remainingDuration, buffered);
                  }
               }
            }

            if (this.timerActive) {
               double remaining = this.getRemainingBufferedSeconds(now);
               if (!this.pinged && remaining <= 0.0) {
                  this.playPing(client);
                  this.pinged = true;
                  if (!statusMode) {
                     this.showCastPrompt(now);
                  }
               }

               if (!statusMode && remaining <= 0.0 && this.pinged && !this.isCastPromptActive(now)) {
                  this.clearTimer();
               }
            }

            if (this.timerActive && now - this.timerStartMs > 15000L) {
               this.clearTimer();
            }

            if (!this.timerActive && !this.isCastPromptActive(now)) {
               this.clearCastPrompt();
            }
         }
      }
   }

   @Override
   public String defaultValue() {
      return this.isStatusOverlayMode() ? "RADIANCE: 8.7s" : "RADIANCE IN 3.0s";
   }

   @Override
   public int getXOffset() {
      return PotsmodConfig.getData().getRadianceSyncOverlayOffsetX();
   }

   @Override
   public void setXOffset(int xOffset) {
      PotsmodConfig.getData().setRadianceSyncOverlayOffsetX(xOffset);
   }

   @Override
   public int getYOffset() {
      return PotsmodConfig.getData().getRadianceSyncOverlayOffsetY();
   }

   @Override
   public void setYOffset(int yOffset) {
      PotsmodConfig.getData().setRadianceSyncOverlayOffsetY(yOffset);
   }

   @Override
   public float getScale() {
      return PotsmodConfig.getData().getRadianceSyncOverlayScale();
   }

   @Override
   public void setScale(float scale) {
      PotsmodConfig.getData().setRadianceSyncOverlayScale(scale);
   }

   @Override
   public boolean isEnabled() {
      return PotsmodConfig.getData().isRadianceSyncEnabled();
   }

   @Override
   public void setEnabled(boolean enabled) {
      PotsmodConfig.getData().setRadianceSyncEnabled(enabled);
      if (FeatureManager.getRadianceSyncFeature() != null) {
         FeatureManager.getRadianceSyncFeature().setEnabled(enabled);
      }
   }

   @Override
   public void onHudRender(GuiGraphics drawContext, DeltaTracker tickCounter) {
      Minecraft client = Minecraft.getInstance();
      if (client.player != null) {
         if (!PotsmodConfig.getData().isRadianceSyncRequireWar() || this.warStateTracker.isInWar()) {
            long now = System.currentTimeMillis();
            boolean statusMode = this.isStatusOverlayMode();
            boolean castPromptActive = !statusMode && this.isCastPromptActive(now);
            int baseX = 0;
            int primaryLineY = 0;
            int cooldownLineY = 12;
            if (statusMode) {
               if (this.timerActive) {
                  double remaining = Math.max(0.0, this.getRemainingSeconds(now));
                  String text = String.format(Locale.ROOT, "RADIANCE: %.1fs", remaining);
                  int color = remaining <= 0.0 ? -43691 : -171;
                  this.drawCenteredText(drawContext, client, text, baseX, primaryLineY, color);
               }

               this.drawCooldownLine(drawContext, client, baseX, cooldownLineY);
            } else {
               if (this.timerActive) {
                  double remaining = this.getRemainingBufferedSeconds(now);
                  if (remaining > 0.0) {
                     String text = String.format(Locale.ROOT, "RADIANCE IN %.1fs", Math.max(0.0, remaining));
                     this.drawCenteredText(drawContext, client, text, baseX, primaryLineY, -171);
                  } else if (castPromptActive) {
                     this.drawCenteredText(drawContext, client, "CAST RADIANCE", baseX, primaryLineY, -43691);
                  }
               }

               this.drawCooldownLine(drawContext, client, baseX, cooldownLineY);
            }
         }
      }
   }

   private void updateSyncConnection(Minecraft client, long now, String key, String playerName, String playerUuid, boolean warActive) {
      boolean hasIdentity = playerName != null && !playerName.isBlank() && !playerUuid.isBlank();
      boolean shouldConnect = warActive && this.isValidKey(key) && hasIdentity;
      if (shouldConnect) {
         if (!this.syncConnectionActive) {
            this.connectionNoticePending = true;
            this.connectionNoticeDeadlineMs = now + 6000L;
         }

         this.cloudflareSync.tick(key, playerName, playerUuid);
      } else {
         this.connectionNoticePending = false;
         if (this.syncConnectionActive) {
            this.cloudflareSync.reset();
         }
      }

      this.syncConnectionActive = shouldConnect;
      if (this.connectionNoticePending && client.player != null) {
         if (this.cloudflareSync.isConnected()) {
            this.connectionNoticePending = false;
            client.player.displayClientMessage(Component.literal("Connected to backend").withStyle(ChatFormatting.GREEN), false);
         } else if (now >= this.connectionNoticeDeadlineMs) {
            this.connectionNoticePending = false;
            client.player.displayClientMessage(Component.literal("Backend unreachable").withStyle(ChatFormatting.RED), false);
         }
      }
   }

   private void startTimerAt(long startMs, double durationSeconds, double bufferedDurationSeconds) {
      this.timerActive = true;
      this.timerStartMs = startMs;
      this.timerDurationSeconds = durationSeconds;
      this.timerBufferedDurationSeconds = bufferedDurationSeconds;
      this.clearCastPrompt();
      this.pinged = false;
   }

   private void clearTimer() {
      this.timerActive = false;
      this.pinged = false;
   }

   private void showCastPrompt(long now) {
      long durationMs = Math.round((double)PotsmodConfig.getData().getRadianceSyncCastPromptSeconds() * 1000.0);
      this.castPromptUntilMs = now + Math.max(0L, durationMs);
   }

   private boolean isCastPromptActive(long now) {
      return now < this.castPromptUntilMs;
   }

   private void clearCastPrompt() {
      this.castPromptUntilMs = 0L;
   }

   private void drawCooldownLine(GuiGraphics drawContext, Minecraft client, int centerX, int y) {
      CooldownOverlayLine cooldownLine = this.getCooldownOverlayLine(client);
      this.drawCenteredText(drawContext, client, cooldownLine.text(), centerX, y, cooldownLine.color());
   }

   private CooldownOverlayLine getCooldownOverlayLine(Minecraft client) {
      Double cooldownSeconds = this.getCooldownRemainingSeconds(client);
      if (cooldownSeconds == null) {
         return new CooldownOverlayLine("RADIANCE READY", -11141291);
      } else {
         String cooldownText = String.format(Locale.ROOT, "COOLDOWN: %.0fs", Math.max(0.0, cooldownSeconds));
         return new CooldownOverlayLine(cooldownText, -11141121);
      }
   }

   private double getRemainingSeconds(long nowMs) {
      double durationMs = this.timerDurationSeconds * 1000.0;
      return (durationMs - (double)(nowMs - this.timerStartMs)) / 1000.0;
   }

   private double getRemainingBufferedSeconds(long nowMs) {
      double durationMs = this.timerBufferedDurationSeconds * 1000.0;
      return (durationMs - (double)(nowMs - this.timerStartMs)) / 1000.0;
   }

   private void playPing(Minecraft client) {
      if (PotsmodConfig.getData().isRadianceSyncPingEnabled() && client.player != null) {
         client.player
            .playSound(
               (SoundEvent)SoundEvents.NOTE_BLOCK_PLING.value(),
               PotsmodConfig.getData().getRadianceSyncPingVolume(),
               PotsmodConfig.getData().getRadianceSyncPingPitch()
            );
      }
   }

   private double getDurationForTier(int tier) {
      return switch (tier) {
         case 1 -> 9.0;
         case 2 -> 9.65;
         case 3 -> 10.0;
         default -> 8.0;
      };
   }

   private double applyCastModePairBuffer(int selfTier, int partnerTier, double durationSeconds) {
      double bufferSeconds = this.getCastModePairBufferSeconds(selfTier, partnerTier);
      return Math.max(0.0, durationSeconds - bufferSeconds);
   }

   private double getCastModePairBufferSeconds(int selfTier, int partnerTier) {
      if (selfTier == 3 && partnerTier == 3) {
         return 4.0;
      } else if ((selfTier != 0 || partnerTier != 3) && (selfTier != 3 || partnerTier != 0)) {
         double selfExtra = this.getTierExtraDuration(selfTier);
         double partnerExtra = this.getTierExtraDuration(partnerTier);
         return (selfExtra + partnerExtra) / 2.0;
      } else {
         return 2.0;
      }
   }

   private double getTierExtraDuration(int tier) {
      return switch (tier) {
         case 1 -> 1.0;
         case 2 -> 1.65;
         case 3 -> 2.0;
         default -> 0.0;
      };
   }

   private double getDetectedRemainingDurationSeconds(int tier, double cooldownSeconds) {
      return Math.clamp(cooldownSeconds, 0.0, this.getDurationForTier(tier));
   }

   private double getRemoteRemainingDurationSeconds(long now, RadianceSyncEntry entry, int tier) {
      if (entry.remainingMs() > 0L) {
         long remainingMs = entry.remainingMs();
         remainingMs -= this.cloudflareSync.getEstimatedOneWayLatencyMs();
         if (entry.receivedAtMs() > 0L && now > entry.receivedAtMs()) {
            remainingMs -= now - entry.receivedAtMs();
         }

         return remainingMs <= 0L ? 0.0 : (double)remainingMs / 1000.0;
      } else {
         return this.getDurationForTier(tier);
      }
   }

   private Double getCooldownRemainingSeconds(Minecraft client) {
      if (client.gui.getTabList() instanceof PlayerListHudAccessor accessor) {
         Component footer = accessor.rmod$getFooter();
         return footer == null ? null : RadianceCooldownParser.remainingSeconds(footer.getString());
      } else {
         return null;
      }
   }

   private long toMillis(double seconds) {
      return Math.max(0L, Math.round(seconds * 1000.0));
   }

   private boolean isValidKey(String key) {
      return key != null && !key.isBlank() && key.length() <= 64;
   }

   @Generated
   public RadianceOverlaySync(WarStateTracker warStateTracker) {
      this.warStateTracker = warStateTracker;
   }

   @Generated
   public boolean isManualConnectRequested() {
      return this.manualConnectRequested;
   }
}
