package org.pots.potsmod.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.phys.Vec3;
import org.pots.potsmod.managers.BackendManager;
import org.pots.potsmod.util.GuildRankTagHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.WeakHashMap;

@Mixin(value = AvatarRenderer.class, priority = 2000)
public class PlayerRendererMixin {

    @Unique
    private static final WeakHashMap<AvatarRenderState, Float> POTSMOD_SIZES = new WeakHashMap<>();

    @Unique
    private static final WeakHashMap<AvatarRenderState, String> POTSMOD_USERNAMES = new WeakHashMap<>();

    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/Avatar;D)Z", at = @At("RETURN"), cancellable = true)
    private <AvatarlikeEntity extends Avatar & ClientAvatarEntity> void onShouldShowName(
            AvatarlikeEntity entity, double squaredDistance, CallbackInfoReturnable<Boolean> cir) {
        if (entity != null) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("RETURN"))
    private <AvatarlikeEntity extends Avatar & ClientAvatarEntity> void onExtractRenderState(
            AvatarlikeEntity entity, AvatarRenderState state, float partialTick, CallbackInfo ci) {
        if (entity == null || state == null) {
            return;
        }
        String username = entity.getName().getString();
        POTSMOD_USERNAMES.put(state, username);
        if (state.nameTag == null) {
            state.nameTag = entity.getDisplayName();
        }
        state.nameTag = GuildRankTagHelper.formatNameTag(username, state.nameTag);

        float size = BackendManager.getPlayerSize(username);
        if (Math.abs(size - 1.0f) >= 0.001f) {
            POTSMOD_SIZES.put(state, size);
            if (state.nameTagAttachment != null) {
                state.nameTagAttachment = new Vec3(
                        state.nameTagAttachment.x,
                        state.nameTagAttachment.y * size,
                        state.nameTagAttachment.z
                );
            }
        } else {
            POTSMOD_SIZES.remove(state);
        }
    }

    @Inject(method = "submitNameTag(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V", at = @At("HEAD"))
    private void onSubmitNameTag(
            AvatarRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
        if (state == null) {
            return;
        }
        String username = POTSMOD_USERNAMES.get(state);
        if (username != null) {
            state.nameTag = GuildRankTagHelper.formatNameTag(username, state.nameTag);
        }
    }

    @Inject(method = "scale(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V", at = @At("RETURN"))
    private void onScale(AvatarRenderState state, PoseStack poseStack, CallbackInfo ci) {
        if (state == null) {
            return;
        }
        Float size = POTSMOD_SIZES.get(state);
        if (size != null && Math.abs(size - 1.0f) >= 0.001f) {
            poseStack.scale(size, size, size);
        }
    }
}
