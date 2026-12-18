package org.pots.potsmod.mixin.wynntils;

import com.wynntils.models.territories.TerritoryModel;
import org.pots.potsmod.managers.FeatureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({TerritoryModel.class})
public class TerritoryModelMixin {
   @Inject(
      method = {"updateTerritoryProfileMap"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void cancelWynntilsTerritoryUpdate(CallbackInfo ci) {
      if (FeatureManager.getTerritoryApiFeature() != null && FeatureManager.getTerritoryApiFeature().isEnabled()) {
         ci.cancel();
      }
   }
}
