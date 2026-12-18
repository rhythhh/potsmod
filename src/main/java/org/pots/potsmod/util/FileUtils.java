package org.pots.potsmod.util;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import lombok.Generated;

public final class FileUtils {
   public static String readFile(String fileName) {
      try {
         String var2;
         try (InputStream is = FileUtils.class.getClassLoader().getResourceAsStream(fileName)) {
            if (is == null) {
               throw new IllegalArgumentException("File not found: " + fileName);
            }

            var2 = new String(is.readAllBytes(), StandardCharsets.UTF_8);
         }

         return var2;
      } catch (Exception var6) {
         throw new RuntimeException("Failed to read resource file", var6);
      }
   }

   @Generated
   private FileUtils() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
