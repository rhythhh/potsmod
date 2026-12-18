package org.pots.potsmod.features.radiance;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import lombok.Generated;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.models.radiance.RadianceSyncEntry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CloudflareSync {
   @Generated
   private static final Logger log = LoggerFactory.getLogger("potsmod");
   private static final Gson GSON = new Gson();
   private static final long RECONNECT_INTERVAL_MS = 5000L;
   private static final long PING_INTERVAL_MS = 5000L;
   private static final long MAX_REASONABLE_RTT_MS = 10000L;
   private static final String DEFAULT_WORKER_URL = "https://radiancesync.wavelink.workers.dev";
   private final HttpClient httpClient = HttpClient.newHttpClient();
   private final AtomicReference<RadianceSyncEntry> pendingEntry = new AtomicReference<>(null);
   private final AtomicBoolean connecting = new AtomicBoolean(false);
   private volatile WebSocket webSocket;
   private volatile String connectedKey;
   private volatile String connectedPlayerName;
   private volatile String connectedPlayerUuid;
   private volatile long lastReconnectAttemptMs;
   private volatile long lastPingSentMs;
   private volatile long estimatedRttMs;

   private static String getString(JsonObject message, String key) {
      if (message.has(key) && !message.get(key).isJsonNull()) {
         try {
            return message.get(key).getAsString();
         } catch (Exception var3) {
            return "";
         }
      } else {
         return "";
      }
   }

   private static int getInt(JsonObject message, String key) {
      if (message.has(key) && !message.get(key).isJsonNull()) {
         try {
            return message.get(key).getAsInt();
         } catch (Exception var3) {
            return -1;
         }
      } else {
         return -1;
      }
   }

   private static long getLong(JsonObject message, String key) {
      if (message.has(key) && !message.get(key).isJsonNull()) {
         try {
            return message.get(key).getAsLong();
         } catch (Exception var3) {
            return -1L;
         }
      } else {
         return -1L;
      }
   }

   private static boolean isValidKey(String key) {
      return key != null && !key.isBlank() && key.length() <= 64;
   }

   public void tick(String key, String playerName, String playerUuid) {
      if (isValidKey(key) && playerName != null && !playerName.isEmpty() && playerUuid != null && !playerUuid.isEmpty()) {
         boolean targetChanged = !key.equals(this.connectedKey) || !playerName.equals(this.connectedPlayerName) || !playerUuid.equals(this.connectedPlayerUuid);
         if (targetChanged && this.webSocket != null) {
            this.disconnect();
         }

         long now = System.currentTimeMillis();
         if (this.webSocket == null && !this.connecting.get()) {
            if (now - this.lastReconnectAttemptMs >= 5000L) {
               this.lastReconnectAttemptMs = now;
               this.connect(key, playerName, playerUuid);
            }
         } else {
            this.maybeSendPing(now);
         }
      } else {
         this.disconnect();
      }
   }

   private void connect(String key, String playerName, String playerUuid) {
      if (this.connecting.compareAndSet(false, true)) {
         URI wsUri = this.workerWebSocketUri();
         if (wsUri == null) {
            this.connecting.set(false);
         } else {
            try {
               this.httpClient
                  .newWebSocketBuilder()
                  .buildAsync(
                     wsUri,
                     new RadianceWebSocketListener(
                        ws -> this.handleOpen(ws, key, playerName, playerUuid),
                        (ws, payload) -> this.handleIncomingMessage(payload),
                        this::handleClose,
                        this::handleError
                     )
                  )
                  .exceptionally(ex -> {
                     this.connecting.set(false);
                     log.warn("[RadianceSync] WebSocket connect failed: {}", ex.getMessage());
                     return null;
                  });
            } catch (Exception var6) {
               this.connecting.set(false);
               log.warn("[RadianceSync] Failed to start WS connect: {}", var6.getMessage());
            }
         }
      }
   }

   private void handleOpen(WebSocket ws, String key, String playerName, String playerUuid) {
      this.webSocket = ws;
      this.connectedKey = key;
      this.connectedPlayerName = playerName;
      this.connectedPlayerUuid = playerUuid;
      this.lastPingSentMs = 0L;
      this.connecting.set(false);
      log.info("[RadianceSync] WebSocket connected");
      this.sendHello(ws, key, playerName, playerUuid);
   }

   private void handleClose(WebSocket ws, int statusCode, String reason) {
      log.info("[RadianceSync] WebSocket closed: {} {}", statusCode, reason);
      this.clearSocketState(ws);
      this.connecting.set(false);
   }

   private void handleError(WebSocket ws, Throwable error) {
      log.warn("[RadianceSync] WebSocket error: {}", error.getMessage());
      this.clearSocketState(ws);
      this.connecting.set(false);
   }

   private URI workerWebSocketUri() {
      String workerUrl = PotsmodConfig.getData().getRadianceSyncWorkerUrl();
      if (workerUrl == null || workerUrl.isBlank()) {
         workerUrl = "https://radiancesync.wavelink.workers.dev";
      }

      try {
         URI uri = URI.create(workerUrl.trim());
         String host = uri.getHost();
         if (host != null && !host.isBlank()) {
            String scheme = uri.getScheme();
            if (!"https".equalsIgnoreCase(scheme) && !"wss".equalsIgnoreCase(scheme)) {
               log.warn("[RadianceSync] Refusing unsupported worker URL scheme: {}", scheme);
               return this.defaultWorkerWebSocketUri();
            } else {
               String path = uri.getPath() == null ? "" : uri.getPath();
               return new URI("wss", null, host, uri.getPort(), path, null, null);
            }
         } else {
            log.warn("[RadianceSync] Invalid worker URL host");
            return this.defaultWorkerWebSocketUri();
         }
      } catch (Exception var6) {
         log.warn("[RadianceSync] Invalid worker URL, using default: {}", var6.getMessage());
         return this.defaultWorkerWebSocketUri();
      }
   }

   private URI defaultWorkerWebSocketUri() {
      return URI.create("https://radiancesync.wavelink.workers.dev".replaceFirst("^https://", "wss://"));
   }

   private void sendHello(WebSocket ws, String key, String playerName, String playerUuid) {
      JsonObject payload = new JsonObject();
      payload.addProperty("type", "hello");
      payload.addProperty("key", key);
      payload.addProperty("ign", playerName);
      payload.addProperty("uuid", playerUuid);
      this.sendText(ws, GSON.toJson(payload));
   }

   public void send(int tier, long remainingMs) {
      if (tier >= 0 && tier <= 3 && remainingMs > 0L) {
         WebSocket ws = this.webSocket;
         if (ws != null) {
            long now = System.currentTimeMillis();
            long senderOneWayMs = this.getEstimatedOneWayLatencyMs();
            JsonObject payload = new JsonObject();
            payload.addProperty("type", "cast");
            payload.addProperty("tier", tier);
            payload.addProperty("timestamp", now);
            payload.addProperty("remainingMs", remainingMs);
            payload.addProperty("senderOneWayMs", senderOneWayMs);
            this.sendText(ws, GSON.toJson(payload));
         }
      }
   }

   public RadianceSyncEntry consumePending() {
      return this.pendingEntry.getAndSet(null);
   }

   public boolean isConnected() {
      return this.webSocket != null;
   }

   public long getEstimatedOneWayLatencyMs() {
      long rttMs = this.estimatedRttMs;
      return rttMs <= 0L ? 0L : rttMs / 2L;
   }

   private void disconnect() {
      WebSocket ws = this.webSocket;
      this.webSocket = null;
      this.connectedKey = null;
      this.connectedPlayerName = null;
      this.connectedPlayerUuid = null;
      this.lastPingSentMs = 0L;
      this.connecting.set(false);
      if (ws != null) {
         try {
            ws.sendClose(1000, "disconnect");
         } catch (Exception var3) {
         }
      }
   }

   public void reset() {
      this.disconnect();
      this.pendingEntry.set(null);
      this.estimatedRttMs = 0L;
      this.lastReconnectAttemptMs = 0L;
   }

   private void maybeSendPing(long now) {
      WebSocket ws = this.webSocket;
      if (ws != null) {
         if (this.lastPingSentMs == 0L || now - this.lastPingSentMs >= 5000L) {
            this.lastPingSentMs = now;
            JsonObject payload = new JsonObject();
            payload.addProperty("type", "ping");
            payload.addProperty("clientSentAt", now);
            this.sendText(ws, GSON.toJson(payload));
         }
      }
   }

   private void handleIncomingMessage(String payload) {
      try {
         JsonObject message = (JsonObject)GSON.fromJson(payload, JsonObject.class);
         if (message == null) {
            return;
         }

         String type = getString(message, "type");
         if ("pong".equals(type)) {
            this.handlePong(message);
            return;
         }

         RadianceSyncEntry entry = this.parseEntry(message);
         if (entry != null) {
            this.pendingEntry.set(entry);
         }
      } catch (Exception var5) {
         log.warn("[RadianceSync] Failed to parse WS message: {}", var5.getMessage());
      }
   }

   private void handlePong(JsonObject message) {
      long clientSentAt = getLong(message, "clientSentAt");
      if (clientSentAt > 0L) {
         long now = System.currentTimeMillis();
         long rttMs = now - clientSentAt;
         if (rttMs > 0L && rttMs <= 10000L) {
            if (this.estimatedRttMs <= 0L) {
               this.estimatedRttMs = rttMs;
            } else {
               this.estimatedRttMs = Math.round((double)this.estimatedRttMs * 0.75 + (double)rttMs * 0.25);
            }
         }
      }
   }

   private RadianceSyncEntry parseEntry(JsonObject message) {
      int tier = getInt(message, "tier");
      if (tier >= 0 && tier <= 3) {
         long remainingMs = getLong(message, "remainingMs");
         return remainingMs <= 0L ? null : new RadianceSyncEntry(tier, remainingMs, System.currentTimeMillis());
      } else {
         return null;
      }
   }

   private void sendText(WebSocket ws, String payload) {
      ws.sendText(payload, true).exceptionally(ex -> {
         log.warn("[RadianceSync] WS send failed: {}", ex.getMessage());
         this.clearSocketState(ws);
         this.connecting.set(false);
         return null;
      });
   }

   private void clearSocketState(WebSocket ws) {
      if (this.webSocket == ws) {
         this.webSocket = null;
         this.connectedKey = null;
         this.connectedPlayerName = null;
         this.connectedPlayerUuid = null;
         this.lastPingSentMs = 0L;
      }
   }
}
