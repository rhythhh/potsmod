package org.pots.potsmod.util;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpClient.Version;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import lombok.Generated;

public final class WebUtils {
   private static final HttpClient CLIENT = HttpClient.newBuilder().version(Version.HTTP_2).connectTimeout(Duration.ofSeconds(5L)).build();

   public static CompletableFuture<String> queryAPIAsync(String url) {
      return queryAPIAsyncH(url).thenApply(WebUtils::body);
   }

   public static CompletableFuture<HttpResponse<String>> queryAPIAsyncH(String url) {
      return queryRawAPIAsyncH(url).thenApply(WebUtils::responseOrThrow);
   }

   public static CompletableFuture<HttpResponse<String>> queryRawAPIAsyncH(String url) {
      return queryRawAPIAsyncH(url, Duration.ofSeconds(5L));
   }

   public static CompletableFuture<HttpResponse<String>> queryRawAPIAsyncH(String url, Duration timeout) {
      try {
         return CLIENT.sendAsync(request(url, timeout), BodyHandlers.ofString());
      } catch (Exception var2) {
         return CompletableFuture.failedFuture(new RuntimeException("API request failed", var2));
      }
   }

   private static HttpRequest request(String url, Duration timeout) {
      return HttpRequest.newBuilder()
         .uri(URI.create(url))
         .timeout(timeout)
         .GET()
         .header("User-Agent", "RMod/1.0 (Minecraft Mod)")
         .header("Accept", "application/json")
         .build();
   }

   private static HttpResponse<String> responseOrThrow(HttpResponse<String> response) {
      if (response.statusCode() >= 200 && response.statusCode() < 300) {
         return response;
      } else {
         throw new RuntimeException("HTTP error: " + response.statusCode());
      }
   }

   private static String body(HttpResponse<String> response) {
      return response.body();
   }

   @Generated
   private WebUtils() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
