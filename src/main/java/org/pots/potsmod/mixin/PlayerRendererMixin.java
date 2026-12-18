package org.pots.potsmod.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import org.pots.potsmod.gui.avatar.ChibiPose;
import org.pots.potsmod.managers.BackendManager;
import org.pots.potsmod.util.GuildRankTagHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   value = {AvatarRenderer.class},
   priority = 2000
)
public class PlayerRendererMixin {
   @Unique
   private static final WeakHashMap<AvatarRenderState, Float> POTSMOD_SIZES = new WeakHashMap<>();
   @Unique
   private static final WeakHashMap<AvatarRenderState, String> POTSMOD_USERNAMES = new WeakHashMap<>();

   @Inject(
      method = {"shouldShowName"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private <AvatarlikeEntity extends Avatar & ClientAvatarEntity> void onShouldShowName(
      AvatarlikeEntity entity, double squaredDistance, CallbackInfoReturnable<Boolean> cir
   ) {
      if (entity != null) {
         cir.setReturnValue(true);
      }
   }

   @Inject(
      method = {"extractRenderState"},
      at = {@At("RETURN")}
   )
   private <AvatarlikeEntity extends Avatar & ClientAvatarEntity> void onExtractRenderState(
      AvatarlikeEntity entity, AvatarRenderState state, float partialTick, CallbackInfo ci
   ) {
      if (entity != null && state != null) {
         boolean var10000;
         label38: {
            if (entity instanceof AbstractClientPlayer player && BackendManager.drawChibi(player, Minecraft.getInstance())) {
               var10000 = true;
               break label38;
            }

            var10000 = false;
         }

         boolean chibi = var10000;
         ((ChibiPose)state).potsmod$setChibi(chibi);
         String username = entity.getName().getString();
         POTSMOD_USERNAMES.put(state, username);
         if (state.nameTag == null) {
            state.nameTag = entity.getDisplayName();
         }

         state.nameTag = GuildRankTagHelper.formatNameTag(username, state.nameTag);
         float size = BackendManager.getPlayerSize(username);
         if (Math.abs(size - 1.0F) >= 0.001F) {
            POTSMOD_SIZES.put(state, size);
            if (state.nameTagAttachment != null) {
               state.nameTagAttachment = new Vec3(state.nameTagAttachment.x, state.nameTagAttachment.y * (double)size, state.nameTagAttachment.z);
            }
         } else {
            POTSMOD_SIZES.remove(state);
         }

         if (chibi && state.nameTagAttachment != null && (state.hasPose(Pose.STANDING) || state.hasPose(Pose.CROUCHING))) {
            Vec3 a = state.nameTagAttachment;
            state.nameTagAttachment = new Vec3(a.x, a.y * 0.79537505F, a.z);
         }
      }
   }

   @Inject(
      method = {"submitNameTag"},
      at = {@At("HEAD")}
   )
   private void onSubmitNameTag(AvatarRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
      if (state != null) {
         String username = POTSMOD_USERNAMES.get(state);
         if (username != null) {
            state.nameTag = GuildRankTagHelper.formatNameTag(username, state.nameTag);
         }
      }
   }

   @Inject(
      method = {"scale"},
      at = {@At("RETURN")}
   )
   private void onScale(AvatarRenderState state, PoseStack poseStack, CallbackInfo ci) {
      if (state != null) {
         Float size = POTSMOD_SIZES.get(state);
         if (size != null && Math.abs(size - 1.0F) >= 0.001F) {
            poseStack.scale(size, size, size);
         }

         if (ChibiPose.active(state)) {
            poseStack.scale(0.63F, 0.63F, 0.63F);
         }
      }
   }
}
