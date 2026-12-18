package org.pots.potsmod.util;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import lombok.Generated;

public final class MathUtils {
   public static int mode(List<Integer> numbers) {
      if (numbers.isEmpty()) {
         return 0;
      } else {
         Map<Integer, Integer> counts = new HashMap<>();

         for (int n : numbers) {
            counts.put(n, 1 + counts.getOrDefault(n, 0));
         }

         int mostCommon = numbers.getFirst();
         int maxCount = 0;

         for (Entry<Integer, Integer> entry : counts.entrySet()) {
            if (entry.getValue() > maxCount) {
               mostCommon = entry.getKey();
               maxCount = entry.getValue();
            }
         }

         return mostCommon;
      }
   }

   @Generated
   private MathUtils() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
