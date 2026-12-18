package org.pots.potsmod.features.radiance;

import java.net.http.WebSocket;
import java.net.http.WebSocket.Listener;
import java.util.concurrent.CompletionStage;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import lombok.Generated;

public class RadianceWebSocketListener implements Listener {
   private final StringBuilder textBuffer = new StringBuilder();
   private final Consumer<WebSocket> openHandler;
   private final BiConsumer<WebSocket, String> messageHandler;
   private final WebSocketCloseHandler closeHandler;
   private final BiConsumer<WebSocket, Throwable> errorHandler;

   @Override
   public void onOpen(WebSocket webSocket) {
      this.openHandler.accept(webSocket);
      webSocket.request(1L);
   }

   @Override
   public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
      if (last) {
         this.messageHandler.accept(webSocket, this.completePayload(data));
      } else {
         this.textBuffer.append(data);
      }

      webSocket.request(1L);
      return null;
   }

   @Override
   public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
      this.closeHandler.handle(webSocket, statusCode, reason);
      return null;
   }

   @Override
   public void onError(WebSocket webSocket, Throwable error) {
      this.errorHandler.accept(webSocket, error);
   }

   private String completePayload(CharSequence data) {
      if (this.textBuffer.isEmpty()) {
         return data.toString();
      } else {
         this.textBuffer.append(data);
         String payload = this.textBuffer.toString();
         this.textBuffer.setLength(0);
         return payload;
      }
   }

   @Generated
   public RadianceWebSocketListener(
      Consumer<WebSocket> openHandler,
      BiConsumer<WebSocket, String> messageHandler,
      WebSocketCloseHandler closeHandler,
      BiConsumer<WebSocket, Throwable> errorHandler
   ) {
      this.openHandler = openHandler;
      this.messageHandler = messageHandler;
      this.closeHandler = closeHandler;
      this.errorHandler = errorHandler;
   }
}
