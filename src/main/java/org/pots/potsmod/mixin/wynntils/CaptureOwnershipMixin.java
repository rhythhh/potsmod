package org.pots.potsmod.mixin.wynntils;

import com.llamalad7.mixinextras.sugar.Local;
import com.wynntils.handlers.chat.event.ChatMessageEvent.Match;
import com.wynntils.models.territories.GuildAttackTimerModel;
import java.util.regex.Matcher;
import org.pots.potsmod.features.economysandbox.LiveImportObservations;
import org.pots.potsmod.features.territorymap.MapOwnership;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   value = {GuildAttackTimerModel.class},
   remap = false
)
public abstract class CaptureOwnershipMixin {
   @Inject(
      method = {"onMessage"},
      at = {@At(
         value = "INVOKE",
         target = "Lcom/wynntils/utils/type/TimedSet;put(Ljava/lang/Object;)V"
      )},
      require = 1
   )
   private void potsmod$captured(Match event, CallbackInfo ci, @Local Matcher match) {
      LiveImportObservations.forget(match.group("territory"));
      MapOwnership.captured(match.group("territory"), match.group("guild"));
   }
}
