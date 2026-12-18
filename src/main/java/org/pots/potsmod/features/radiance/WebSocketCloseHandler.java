package org.pots.potsmod.features.radiance;

import java.net.http.WebSocket;

@FunctionalInterface
public interface WebSocketCloseHandler {
   void handle(WebSocket var1, int var2, String var3);
}
