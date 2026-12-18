package org.pots.potsmod.util;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;

public final class AtomicFiles {
   private AtomicFiles() {
   }

   public static void write(Path destination, AtomicFiles.Contents contents) throws IOException {
      Path dir = Objects.requireNonNull(destination.toAbsolutePath().getParent());
      Files.createDirectories(dir);
      Path tmp = Files.createTempFile(dir, ".potsmod-", ".pending");

      try {
         try (Writer out = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
            contents.write(out);
         }

         try {
            Files.move(tmp, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
         } catch (AtomicMoveNotSupportedException var13) {
            Files.move(tmp, destination, StandardCopyOption.REPLACE_EXISTING);
         }
      } finally {
         Files.deleteIfExists(tmp);
      }
   }

   public static Path preserveDamaged(Path source) throws IOException {
      Path copy = Files.createTempFile(source.toAbsolutePath().getParent(), source.getFileName() + ".invalid-", ".bak");

      try {
         Files.copy(source, copy, StandardCopyOption.REPLACE_EXISTING);
         return copy;
      } catch (IOException var3) {
         Files.deleteIfExists(copy);
         throw var3;
      }
   }

   @FunctionalInterface
   public interface Contents {
      void write(Writer var1) throws IOException;
   }
}
