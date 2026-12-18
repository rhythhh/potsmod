package org.pots.potsmod.util;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public final class SafeModUpdate {
   private static final long MAX_BYTES = 67108864L;

   private SafeModUpdate() {
   }

   public static boolean installableName(String name) {
      String n = name.toLowerCase(Locale.ROOT);
      return (n.startsWith("potsmod") || n.startsWith("rmod"))
         && n.endsWith(".jar")
         && !n.contains("sources")
         && !n.contains("javadoc")
         && !n.endsWith("-dev.jar");
   }

   private static String hash(Path path) throws IOException {
      try {
         MessageDigest digest = MessageDigest.getInstance("SHA-256");

         try (InputStream in = new DigestInputStream(Files.newInputStream(path), digest)) {
            in.transferTo(OutputStream.nullOutputStream());
         }

         return HexFormat.of().formatHex(digest.digest());
      } catch (NoSuchAlgorithmException var7) {
         throw new IOException(var7);
      }
   }

   private static void verify(Path file, String version) throws IOException {
      try {
         try (ZipFile jar = new ZipFile(file.toFile())) {
            ZipEntry meta = jar.getEntry("fabric.mod.json");
            if (meta == null) {
               throw new IOException("Not a Fabric mod");
            }

            try (InputStream in = jar.getInputStream(meta)) {
               byte[] b = in.readNBytes(65537);
               if (b.length > 65536) {
                  throw new IOException("Invalid Fabric metadata");
               }

               JsonObject json = JsonParser.parseString(new String(b, StandardCharsets.UTF_8)).getAsJsonObject();
               if (!"potsmod".equals(json.get("id").getAsString()) || !version.equals(json.get("version").getAsString())) {
                  throw new IOException("JAR identity or version does not match");
               }
            }
         }
      } catch (RuntimeException var11) {
         throw new IOException("Invalid Fabric metadata", var11);
      }
   }

   public static SafeModUpdate.Prepared stage(Path mods, Path loadedJar, InputStream payload, String installedVersion, String version, String githubDigest) throws IOException {
      Path dir = mods.toRealPath();
      Path active = loadedJar.toRealPath();
      if (dir.equals(active.getParent()) && !Files.isSymbolicLink(loadedJar) && Files.isRegularFile(active)) {
         verify(active, installedVersion);
         String oldHash = hash(active);
         Path pending = Files.createTempFile(dir, ".potsmod-update-", ".pending");
         boolean ok = false;

         SafeModUpdate.Prepared var25;
         try {
            try (OutputStream out = Files.newOutputStream(pending)) {
               byte[] buf = new byte[16384];
               long n = 0L;

               int k;
               while ((k = payload.read(buf)) != -1) {
                  if ((n += (long)k) > 67108864L) {
                     throw new IOException("Downloaded JAR exceeds size limit");
                  }

                  out.write(buf, 0, k);
               }
            }

            verify(pending, version);
            String newHash = hash(pending);
            if (githubDigest != null && !githubDigest.isBlank() && !githubDigest.equalsIgnoreCase("sha256:" + newHash)) {
               throw new IOException("Release asset digest does not match");
            }

            SafeModUpdate.Prepared result = new SafeModUpdate.Prepared(active, pending, oldHash, newHash);
            ok = true;
            var25 = result;
         } finally {
            if (!ok) {
               Files.deleteIfExists(pending);
            }
         }

         return var25;
      } else {
         throw new IOException("Current mod is not an ordinary installed JAR; update manually");
      }
   }

   public static record Prepared(Path installed, Path pending, String before, String after) {
      public void apply() throws IOException {
         if (Files.isRegularFile(this.installed)
            && SafeModUpdate.hash(this.installed).equals(this.before)
            && Files.isRegularFile(this.pending)
            && SafeModUpdate.hash(this.pending).equals(this.after)) {
            Path backup = this.installed.resolveSibling("." + this.installed.getFileName() + "." + this.before.substring(0, 12) + ".backup");
            if (!Files.exists(backup)) {
               Files.copy(this.installed, backup);
            }

            if (!SafeModUpdate.hash(backup).equals(this.before)) {
               throw new IOException("Could not verify backup");
            } else {
               Files.move(this.pending, this.installed, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            }
         } else {
            throw new IOException("Installed or staged JAR changed; leaving the current mod untouched");
         }
      }
   }
}
