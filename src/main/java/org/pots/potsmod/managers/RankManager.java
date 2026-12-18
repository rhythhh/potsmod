package org.pots.potsmod.managers;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.FontDescription.Resource;
import net.minecraft.resources.Identifier;
import org.pots.potsmod.PotsmodClient;

public final class RankManager {
   static final URI RANKS_URL = URI.create("https://potatosigmas.com/api/mod/ranks");
   private static final Identifier PILL_FONT_ID = Identifier.fromNamespaceAndPath("minecraft", "banner/pill");
   private static final FontDescription PILL_FONT = new Resource(PILL_FONT_ID);
   private static final GuildRankFeed FEED = new GuildRankFeed(System::currentTimeMillis);
   private static volatile ScheduledExecutorService scheduler;
   private static Path cache;
   private static int failures;
   private static final RankManager.RankInfo POTSMOD_PILL_RANK = new RankManager.RankInfo("potsmod", "potsmod", 13122334, 11819555);

   private RankManager() {
   }

   public static synchronized void init() {
      if (scheduler == null) {
         scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "Potsmod-RankAPI");
            t.setDaemon(true);
            return t;
         });
         scheduler.execute(() -> {
            try {
               cache = FabricLoader.getInstance().getGameDir().resolve(".fabric/potsmod/guild-ranks-v1.json");
               FEED.restore(cache);
            } catch (RuntimeException | IOException var1) {
            }

            refresh();
         });
      }
   }

   public static RankManager.RankInfo getByUsername(String username) {
      if (scheduler == null) {
         init();
      }

      GuildRankFeed.Role found = FEED.lookup(username);
      return found == null ? null : new RankManager.RankInfo(found.name(), found.title(), found.color(), found.color2());
   }

   private static void refresh() {
      try {
         FEED.update(GuildRankFeed.fetch(RANKS_URL));
         failures = 0;
         if (cache != null) {
            try {
               FEED.persist(cache);
            } catch (RuntimeException | IOException var5) {
            }
         }
      } catch (RuntimeException | IOException var6) {
         if (failures == 0) {
            PotsmodClient.LOGGER.warn("Guild rank feed unavailable; retrying ({})", var6.getClass().getSimpleName());
         }

         failures = Math.min(7, failures + 1);
      } finally {
         scheduler.schedule(RankManager::refresh, (long)GuildRankFeed.delaySeconds(failures), TimeUnit.SECONDS);
      }
   }

   public static Component buildColoredTextComponent(String text, RankManager.RankInfo rank) {
      return buildColoredTextComponent(text, rank, false);
   }

   public static Component buildColoredTextComponent(String text, RankManager.RankInfo rank, boolean italic) {
      if (text == null || text.isEmpty()) {
         return Component.empty();
      } else if (rank.color2() == null) {
         return Component.literal(text).setStyle(Style.EMPTY.withColor(TextColor.fromRgb(rank.color1())).withItalic(italic));
      } else {
         int[] codePoints = text.codePoints().toArray();
         MutableComponent out = Component.empty();
         int len = Math.max(1, codePoints.length - 1);

         for (int i = 0; i < codePoints.length; i++) {
            float t = (float)i / (float)len;
            int rgb = lerpRgb(rank.color1(), rank.color2(), t);
            out.append(
               Component.literal(new String(Character.toChars(codePoints[i]))).setStyle(Style.EMPTY.withColor(TextColor.fromRgb(rgb)).withItalic(italic))
            );
         }

         return out;
      }
   }

   public static MutableComponent buildPotsmodPrefix() {
      return Component.empty().append(buildPillComponent(POTSMOD_PILL_RANK)).append(Component.literal(" "));
   }

   public static Component buildPillComponent(RankManager.RankInfo rank) {
      String encoded = pillLabel(rank.pill());
      if (rank.color2() == null) {
         Style style = Style.EMPTY.withFont(PILL_FONT).withColor(TextColor.fromRgb(rank.color1()));
         return Component.literal(encoded).setStyle(style);
      } else {
         int[] codePoints = encoded.codePoints().toArray();
         MutableComponent out = Component.empty();
         int len = Math.max(1, codePoints.length - 1);

         for (int i = 0; i < codePoints.length; i++) {
            float t = (float)i / (float)len;
            int rgb = lerpRgb(rank.color1(), rank.color2(), t);
            Style style = Style.EMPTY.withFont(PILL_FONT).withColor(TextColor.fromRgb(rgb));
            out.append(Component.literal(new String(Character.toChars(codePoints[i]))).setStyle(style));
         }

         return out;
      }
   }

   private static String pillLabel(String label) {
      StringBuilder out = new StringBuilder();
      out.appendCodePoint(57440).appendCodePoint(851967);

      for (int i = 0; i < label.length(); i++) {
         int letter = Character.toLowerCase(label.charAt(i)) - 'a';
         if (letter >= 0 && letter < 26) {
            out.appendCodePoint(57392 + letter).appendCodePoint(851967);
         }
      }

      out.appendCodePoint(57442);
      return out.toString();
   }

   private static int lerpRgb(int c1, int c2, float t) {
      int r1 = c1 >> 16 & 0xFF;
      int g1 = c1 >> 8 & 0xFF;
      int b1 = c1 & 0xFF;
      int r2 = c2 >> 16 & 0xFF;
      int g2 = c2 >> 8 & 0xFF;
      int b2 = c2 & 0xFF;
      int r = Math.round((float)r1 + (float)(r2 - r1) * t);
      int g = Math.round((float)g1 + (float)(g2 - g1) * t);
      int b = Math.round((float)b1 + (float)(b2 - b1) * t);
      return r << 16 | g << 8 | b;
   }

   public static record RankInfo(String username, String pill, int color1, Integer color2) {
   }
}
