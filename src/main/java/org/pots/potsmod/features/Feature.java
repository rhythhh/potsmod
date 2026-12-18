package org.pots.potsmod.features;

import java.util.function.Supplier;
import lombok.Generated;
import org.pots.potsmod.PotsmodClient;

public abstract class Feature {
   protected boolean enabled = true;

   public abstract void init();

   public String getFeatureName() {
      return this.getClass().getSimpleName();
   }

   public boolean isDisabled() {
      return !this.enabled;
   }

   public final void runSafe(String action, Runnable runnable) {
      if (!this.isDisabled()) {
         try {
            runnable.run();
         } catch (Throwable var4) {
            this.disableAfterCrash(action, var4);
         }
      }
   }

   public final <T> T callSafe(String action, Supplier<T> supplier, T fallback) {
      if (this.isDisabled()) {
         return fallback;
      } else {
         try {
            return supplier.get();
         } catch (Throwable var5) {
            this.disableAfterCrash(action, var5);
            return fallback;
         }
      }
   }

   protected final Runnable safeRunnable(String action, Runnable runnable) {
      return () -> this.runSafe(action, runnable);
   }

   public final void disableAfterCrash(String action, Throwable throwable) {
      PotsmodClient.LOGGER.error("Feature {} crashed during {} and is being disabled.", new Object[]{this.getFeatureName(), action, throwable});
      this.setEnabled(false);
   }

   @Generated
   public boolean isEnabled() {
      return this.enabled;
   }

   @Generated
   public void setEnabled(boolean enabled) {
      this.enabled = enabled;
   }
}
