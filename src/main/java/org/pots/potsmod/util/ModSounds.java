package org.pots.potsmod.util;

import lombok.Generated;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance.Attenuation;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

public final class ModSounds {
   public static final Identifier MEOW_ID = Identifier.fromNamespaceAndPath("potsmod", "meow");
   public static final SoundEvent MEOW = SoundEvent.createVariableRangeEvent(MEOW_ID);

   public static void playClick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc != null && mc.getSoundManager() != null) {
         mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
      }
   }

   public static void playMeow() {
      Minecraft mc = Minecraft.getInstance();
      if (mc != null && mc.getSoundManager() != null) {
         mc.getSoundManager()
            .play(new SimpleSoundInstance(MEOW_ID, SoundSource.PLAYERS, 1.0F, 1.0F, RandomSource.create(), false, 0, Attenuation.NONE, 0.0, 0.0, 0.0, true));
      }
   }

   @Generated
   private ModSounds() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
