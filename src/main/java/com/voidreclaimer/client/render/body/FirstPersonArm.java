package com.voidreclaimer.client.render.body;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyView;
import com.voidreclaimer.debug.FrameCost;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;

/**
 * The body's own arm in place of the vanilla one in first person: the empty hand, and both hands on a map. It hangs from the same pose, so it
 * swings, sinks and rises as the vanilla arm does. A rig says which bones are its arms ({@link BodyRigSpec.FirstPerson}); one that does not
 * keeps the vanilla arm. An arm whose section is off is not there in first person either.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class FirstPersonArm {
    private static final float PIXELS = 16f;
    /** The middle of the vanilla arm's fist from the middle of its body, in pixels: the arm hangs 6 to the side. */
    static final float SIDE = 6f;
    /** How far down the fingertips reach: a pixel past the vanilla fist, as a hand narrows toward its end. */
    static final float FINGERTIPS = 13f;
    /** The right arm measured last and the left one, each once per baked model. */
    private static final GeoBone[] MEASURED = new GeoBone[2];
    private static final float[][] BOXES = new float[2][];

    private FirstPersonArm() {}

    @SubscribeEvent
    static void onRenderArm(RenderArmEvent event) {
        long started = FrameCost.start();
        renderArm(event);
        FrameCost.end(FrameCost.FIRST_PERSON_ARM, started);
    }

    private static void renderArm(RenderArmEvent event) {
        BodyView view = Bodies.view(event.getPlayer());
        BodyRigs.Rig rig = BodyRigs.of(view);
        BodyRigSpec spec = rig.spec();
        boolean right = event.getArm() == HumanoidArm.RIGHT;
        GeoBone arm = spec == null || spec.firstPerson().isEmpty() ? null : bone(rig, spec.firstPerson().get().bone(right));
        if (arm == null) {
            return;
        }
        event.setCanceled(true);
        if (!worn(arm, spec.sockets(), socket -> view.data().section(socket).isEmpty())) {
            return;
        }
        int side = right ? 0 : 1;
        if (MEASURED[side] != arm) {
            MEASURED[side] = arm;
            BOXES[side] = BodyBounds.rest(arm);
        }
        int tint = view.data().cosmetics().tint();
        VertexConsumer buffer = event.getMultiBufferSource().getBuffer(RenderType.entityCutoutNoCull(BodyTextures.INSTANCE.coloured(spec, tint)));
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.mulPose(place(right, spec.yaw(), spec.firstPerson().get().scale(), BOXES[side]));
        draw(pose, arm, buffer, BodyLight.atLeast(event.getPackedLight(), ClientConfig.BODY_MIN_LIGHT.get()), 0xFF000000 | rig.wash(tint));
        pose.popPose();
    }

    @Nullable
    private static GeoBone bone(BodyRigs.Rig rig, String name) {
        BakedGeoModel model = GeckoLibCache.getBakedModels().get(rig.model());
        return model == null ? null : BoneIndex.bone(model, name).orElse(null);
    }

    /** Whether the arm is on the body: neither its bone nor one above it belongs to an empty socket. */
    static boolean worn(GeoBone arm, Map<String, List<String>> sockets, Predicate<String> empty) {
        for (GeoBone bone = arm; bone != null; bone = bone.getParent()) {
            String name = bone.getName();
            if (sockets.entrySet().stream().anyMatch(socket -> socket.getValue().contains(name) && empty.test(socket.getKey()))) {
                return false;
            }
        }
        return true;
    }

    /**
     * From the baked model's space (up is up) to the vanilla player model's, in which the arm event draws (down is up, the front at -z): the
     * middle of the arm's lower end comes to where the vanilla fist ends, whatever the arm's length, so a long arm goes on out of the picture.
     *
     * @param yaw what turns the model's front to the body's ({@link BodyRigSpec#yaw})
     * @param box the arm at rest, in blocks: the low corner, then the high one
     */
    static Matrix4f place(boolean right, float yaw, float scale, float[] box) {
        return new Matrix4f().translate((right ? -SIDE : SIDE) / PIXELS, FINGERTIPS / PIXELS, 0f)
                .rotateZ((float) Math.PI).rotateY((float) Math.toRadians(yaw)).scale(scale)
                .translate(-(box[0] + box[3]) / 2f, -box[1], -(box[2] + box[5]) / 2f);
    }

    /** The bone and all that hangs on it, as the model has them at rest: the animated turns are the third-person body's. */
    private static void draw(PoseStack pose, GeoBone bone, VertexConsumer buffer, int light, int colour) {
        if (BodyBounds.effect(bone)) {
            return;
        }
        for (GeoCube cube : bone.getCubes()) {
            pose.pushPose();
            BodyRenderer.get().renderCube(pose, cube, buffer, light, OverlayTexture.NO_OVERLAY, colour);
            pose.popPose();
        }
        for (GeoBone child : bone.getChildBones()) {
            draw(pose, child, buffer, light, colour);
        }
    }
}
