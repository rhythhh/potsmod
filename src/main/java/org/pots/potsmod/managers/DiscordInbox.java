package org.pots.potsmod.managers;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;

final class DiscordInbox {
   private static final long UNINITIALIZED = -1L;
   private static final int CHECK_RESET_AFTER_EMPTY_POLLS = 60;
   private long cursor = -1L;
   private int emptyPolls;

   long heartbeatId() {
      return Math.max(0L, this.cursor);
   }

   private boolean readingHead() {
      return this.cursor == -1L || this.emptyPolls >= 60;
   }

   String query() {
      return this.readingHead() ? "?latest=1" : "?since=" + this.cursor;
   }

   List<DiscordInbox.Message> accept(JsonObject page) {
      if (!page.has("ok") || !page.get("ok").isJsonPrimitive() || !page.get("ok").getAsBoolean()) {
         return List.of();
      } else if (this.readingHead()) {
         long head = id(page.get("latestId"));
         if (head >= 0L) {
            if (this.cursor == -1L || head < this.cursor) {
               this.cursor = head;
            }

            this.emptyPolls = 0;
         }

         return List.of();
      } else if (page.has("messages") && page.get("messages").isJsonArray()) {
         long before = this.cursor;
         List<DiscordInbox.Message> fresh = new ArrayList<>();

         for (JsonElement element : page.getAsJsonArray("messages")) {
            if (element.isJsonObject()) {
               JsonObject row = element.getAsJsonObject();
               long next = id(row.get("id"));
               if (next > this.cursor) {
                  this.cursor = next;
                  String author = string(row.get("author"));
                  String content = string(row.get("message"));
                  if (author != null && content != null) {
                     fresh.add(new DiscordInbox.Message(author, content, string(row.get("formatted"))));
                  }
               }
            }
         }

         this.emptyPolls = this.cursor > 0L && this.cursor == before ? this.emptyPolls + 1 : 0;
         return fresh;
      } else {
         return List.of();
      }
   }

   private static long id(JsonElement value) {
      if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
         try {
            long result = Long.parseLong(value.getAsString());
            if (result >= 0L && result <= 9007199254740991L) {
               return result;
            }
         } catch (NumberFormatException var3) {
         }

         return -1L;
      } else {
         return -1L;
      }
   }

   private static String string(JsonElement value) {
      return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() ? value.getAsString() : null;
   }

   static record Message(String author, String content, String formatted) {
   }
}
