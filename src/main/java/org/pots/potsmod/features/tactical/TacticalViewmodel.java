package org.pots.potsmod.features.tactical;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.pots.potsmod.PotsmodClient;
import org.pots.potsmod.config.PotsmodConfig;
import org.pots.potsmod.config.choices.SettingCategory;
import org.pots.potsmod.config.setting.SettingSection;
import org.pots.potsmod.config.setting.ButtonSetting;
import org.pots.potsmod.managers.KeybindManager;

/**
 * An entirely local first-person display. Does not change ItemStacks, input,
 * hit calculation, cooldown, packets, or any third-person model.
 * All meshes/materials are original to this feature.
 */
public final class TacticalViewmodel {
    private static final Identifier MATERIAL = Identifier.fromNamespaceAndPath(
        "potsmod", "textures/viewmodels/tactical_materials.png");
    private static Mesh left;
    private static Mesh right;
    private static boolean failed;
    private static boolean active;
    private static LocalPlayer previousPlayer;
    private static int previousSlot = -1;
    private static float lastSwing;
    private static boolean lastAttackDown;
    private static boolean lastUseDown;
    private static int lastSwingTick;
    private static long drawStarted;
    private static long attackStarted;
    private static long inspectStarted;
    private static long lastFrame;
    private static float movement;
    private static float stride;
    private TacticalViewmodel() {}

    public static List<SettingSection> append(List<SettingSection> sections) {
        ArrayList<SettingSection> result = new ArrayList<>(sections);
        result.add(SettingSection.standard("tactical_viewmodel", "Tactical Viewmodel",
            "Replace both first-person hands and any held item with cosmetic animated gloves and curved knife.",
            SettingCategory.GENERAL, TacticalViewmodel::enabled, TacticalViewmodel::setEnabled,
            List.of(new ButtonSetting("tactical_restore", "Reset Viewmodel", "Disable the viewmodel and restore the original Minecraft hands.",
                 () -> setEnabled(false), "Reset"))));
        return List.copyOf(result);
    }

    private static boolean enabled() {
        return PotsmodConfig.getData().isTacticalViewmodelEnabled();
    }

    private static void setEnabled(boolean enabled) {
        PotsmodConfig.getData().setTacticalViewmodelEnabled(enabled);
        PotsmodConfig.save();
        active = false;
        failed = false;
    }

    public static void registerKey() {
        KeybindManager.registerKeybinding("Inspect Tactical Knife", 71, TacticalViewmodel::inspect);
    }

    private static void inspect() {
        Minecraft mc = Minecraft.getInstance();
        if (enabled() && !failed && mc.player != null && mc.screen == null
                && mc.options.getCameraType().isFirstPerson()) {
            attackStarted = 0;
            inspectStarted = System.nanoTime();
        }
    }

    private static double seconds(long now, long since) {
        return since == 0 ? 100.0 : Math.max(0.0, (now - since) * 1.0e-9);
    }
    private static float sin(double x) { return (float)Math.sin(x); }
    private static float clamp(double t) { return (float)Math.max(0.0, Math.min(1.0, t)); }
    private static float smooth(double t) {
        float v = clamp(t);
        return v*v*(3f-2f*v);
    }
    private static float pulse(double t) {
        if (t <= 0 || t >= 1) return 0f;
        return sin(Math.PI*t);
    }

    /**
     * Called at the existing GameRenderer hand-render seam while its first-person
     * model-view/projection and depth pass are active. Returns false to preserve vanilla.
     */
    public static boolean render(float delta, PoseStack poses, SubmitNodeCollector submits,
                                 LocalPlayer player, int light) {
        if (!enabled() || failed || player == null) {
            active = false;
            previousPlayer = null;
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != player || !mc.options.getCameraType().isFirstPerson() || player.isSpectator()) {
            active = false;
            return false;
        }
        try {
            if (left == null || right == null) {
                left = Mesh.load("tactical_left.bin");
                right = Mesh.load("tactical_right.bin");
            }
            long now = System.nanoTime();
            int slot = player.getInventory().getSelectedSlot();
            if (!active || previousPlayer != player || slot != previousSlot) {
                drawStarted = now;
                inspectStarted = attackStarted = 0;
                lastSwing = 0;
                lastSwingTick = -1;
                lastAttackDown = lastUseDown = false;
                lastFrame = now;
                movement = stride = 0;
            }
            active = true;
            previousPlayer = player;
            previousSlot = slot;

            double dt = Math.min(.075, seconds(now,lastFrame));
            lastFrame = now;
            float swayTarget = clamp(player.getDeltaMovement().horizontalDistance() * 6.5);
            movement += (swayTarget - movement) * Math.min(1f,(float)dt * 10f);
            stride += (float)dt * (player.isSprinting() ? 13f : 8f) * movement;
            float bob = sin(stride) * movement;
            float breath = sin(now * 1.0e-9 * 2.0);
            float swing = player.getAttackAnim(delta);
            boolean attackDown = mc.screen == null && mc.options.keyAttack.isDown();
            boolean useDown = mc.screen == null && mc.options.keyUse.isDown();
            boolean startedSwing = (swing > .001f && (lastSwing <= .001f || swing + .1f < lastSwing))
                 || (player.swinging && (lastSwingTick < 0 || player.swingTime < lastSwingTick));
            if ((startedSwing || (attackDown && !lastAttackDown) || (useDown && !lastUseDown))
                    && seconds(now,attackStarted) > .15) {
                attackStarted = now;
                inspectStarted = 0;
            }
            lastSwing = swing;
            lastSwingTick = player.swinging ? player.swingTime : -1;
            lastAttackDown = attackDown;
            lastUseDown = useDown;
            double swingTime = seconds(now,attackStarted) / .48;
            float slash = pulse(swingTime);
            // Anticipation, sweeping arc, and follow-through. No input synthesis.
            float slashArc = slash * sin(Math.PI * (swingTime + .12));
            double inspect = seconds(now,inspectStarted) / 2.15;
            float inspectIn = smooth(inspect /.23) * (1f - smooth((inspect - .76)/.24));
            float inspectTurn = inspectIn * sin(inspect * Math.PI * 2.0);
            double draw = seconds(now,drawStarted)/.44;
            float drawDrop = 1f - smooth(draw);
            float use = player.isUsingItem() ? 0.65f : 0f;

            // Both hands are always rendered, even when the real main hand is empty.
            // Pose is intentionally low and off-center, so the crosshair remains clear.
            poses.pushPose();
            try {
                poses.translate(-.395 + .025*bob + .10*inspectIn, -.275 + .009*breath + .013*bob - .35*drawDrop - .024*slash, -.72 - .05*inspectIn);
                poses.mulPose(Axis.ZP.rotationDegrees(-68f + 30f*inspectIn - 7f*slash));
                poses.mulPose(Axis.XP.rotationDegrees(28f + 9f*bob - 12f*inspectIn));
                poses.mulPose(Axis.YP.rotationDegrees(-11f + 12f*inspectTurn));
                poses.scale(.205f,.205f,.205f);
                left.submit(poses, submits, light);
            } finally { poses.popPose(); }
            poses.pushPose();
            try {
                poses.translate(.34 + .018*bob - .21*inspectIn - .245*slashArc,
                      -.335 + .010*breath - .014*bob + .09*inspectIn + .105*slash - .35*drawDrop,
                      -.69 - .11*slash - .02*inspectIn);
                poses.mulPose(Axis.ZP.rotationDegrees(40f + 64f*slashArc - 50f*inspectTurn - 50f*drawDrop));
                poses.mulPose(Axis.XP.rotationDegrees(5f + 32f*slash + 25f*inspectTurn + 24f*drawDrop - 15f*use));
                poses.mulPose(Axis.YP.rotationDegrees(-15f + 25f*slashArc + 69f*inspectIn));
                poses.scale(.205f,.205f,.205f);
                right.submit(poses, submits, light);
            } finally { poses.popPose(); }

            // Vanilla does this inside renderHandsWithItems; keep the same render stage
            // and flush before GameRenderer restores its model-view matrix.
            mc.gameRenderer.getFeatureRenderDispatcher().renderAllFeatures();
            mc.renderBuffers().bufferSource().endBatch();
            return true;
        } catch (IOException | RuntimeException | LinkageError e) {
            failed = true;
            active = false;
            PotsmodClient.LOGGER.warn("Tactical viewmodel disabled for this session; vanilla hands restored.", e);
            return false;
        }
    }

    private static final class Mesh {
        private final float[] data;
        private final int[] rgba;
        private Mesh(float[] data, int[] rgba) { this.data=data; this.rgba=rgba; }

        private static Mesh load(String file) throws IOException {
            try (var raw = TacticalViewmodel.class.getResourceAsStream("/assets/potsmod/viewmodels/" + file)) {
                if (raw == null) throw new IOException("Missing " + file);
                try (DataInputStream in = new DataInputStream(new BufferedInputStream(raw))) {
                    if (in.readInt()!=0x50564d31) throw new IOException("Invalid viewmodel mesh header");
                    int count=in.readInt();
                    if (count < 4 || count > 32768 || count%4 != 0) throw new IOException("Invalid viewmodel mesh length");
                    float[] data=new float[count*8];
                    int[] rgba=new int[count];
                    for (int i=0;i<count;i++) {
                        for(int j=0;j<8;j++) {
                            float v=in.readFloat();
                            if(!Float.isFinite(v)) throw new IOException("Invalid vertex");
                            data[i*8+j]=v;
                        }
                        int r=in.readUnsignedByte(), g=in.readUnsignedByte(), b=in.readUnsignedByte(), a=in.readUnsignedByte();
                        rgba[i]=(a<<24)|(r<<16)|(g<<8)|b;
                    }
                    if(in.read()!=-1) throw new IOException("Unexpected trailing mesh data");
                    return new Mesh(data,rgba);
                }
            }
        }

        private void submit(PoseStack stack, SubmitNodeCollector collector, int light) {
            collector.submitCustomGeometry(stack, RenderTypes.entityCutoutNoCull(MATERIAL),
                (pose, consumer) -> emit(pose,consumer,light));
        }

        private void emit(PoseStack.Pose pose, VertexConsumer consumer, int light) {
            for(int i=0,j=0;i<rgba.length;i++,j+=8) {
                consumer.addVertex(pose,data[j],data[j+1],data[j+2])
                    .setColor(rgba[i]).setUv(data[j+6],data[j+7])
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                    .setNormal(pose,data[j+3],data[j+4],data[j+5]);
            }
        }
    }
}
