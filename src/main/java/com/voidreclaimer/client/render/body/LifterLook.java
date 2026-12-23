package com.voidreclaimer.client.render.body;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.voidreclaimer.body.lifter.LifterLoad;
import com.voidreclaimer.body.lifter.Lifters;
import com.voidreclaimer.registry.ModDataComponents;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;

/** How a Lifter is drawn: its arms up with the block between its hands, or its empty hands resting on the Diver's shoulders. A model without these bones stays as made. */
final class LifterLook {
    /** The bone the middle of the block is drawn at. */
    static final String LOAD = "load";
    /** The block's edge between the hands, in the model's own blocks: its hands stand nine pixels apart. */
    static final float LOAD_SIZE = 9f / 16f;
    /** Each bone's turn while it carries nothing, in the model file's degrees about x, y and z. */
    static final Map<String, float[]> RESTING = Map.of(
            "arm_l", new float[] {23.6f, 0f, 58.8f}, "fore_l", new float[] {49.9f, 15.3f, 141.4f}, "hand_l", new float[] {-10.6f, 30f, 69.5f},
            "arm_r", new float[] {23.6f, 0f, -58.8f}, "fore_r", new float[] {49.9f, -15.3f, -141.4f}, "hand_r", new float[] {-10.6f, -30f, -69.5f});

    private LifterLook() {}

    /** Whether {@code section} is a Lifter with nothing in its hands. */
    static boolean rests(ItemStack section) {
        return section.has(ModDataComponents.LIFTER.get()) && Lifters.load(section) == null;
    }

    /** Rests the hands of {@code model} on the shoulders; what is given back puts them as they were. */
    static Runnable rest(BakedGeoModel model) {
        List<Runnable> back = new ArrayList<>();
        RESTING.forEach((name, turn) -> BoneIndex.bone(model, name).ifPresent(bone -> {
            float x = bone.getRotX();
            float y = bone.getRotY();
            float z = bone.getRotZ();
            back.add(() -> bone.updateRotation(x, y, z));
            // GeckoLib reads a model file's x and y the other way round.
            bone.updateRotation((float) Math.toRadians(-turn[0]), (float) Math.toRadians(-turn[1]), (float) Math.toRadians(turn[2]));
        }));
        return () -> back.forEach(Runnable::run);
    }

    /** Draws the block {@code section} carries at the model's {@link #LOAD} bone, with the pose at the model's own origin. */
    static void drawLoad(BakedGeoModel model, ItemStack section, PoseStack poseStack, MultiBufferSource bufferSource, int light, int overlay) {
        LifterLoad load = Lifters.load(section);
        BlockState state = load == null ? null : load.state();
        GeoBone bone = state == null ? null : BoneIndex.bone(model, LOAD).orElse(null);
        if (bone == null) {
            return;
        }
        poseStack.pushPose();
        to(poseStack, bone);
        poseStack.translate(bone.getPivotX() / 16f, bone.getPivotY() / 16f, bone.getPivotZ() / 16f);
        poseStack.scale(LOAD_SIZE, LOAD_SIZE, LOAD_SIZE);
        poseStack.translate(-0.5f, -0.5f, -0.5f);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, poseStack, bufferSource, light, overlay);
        poseStack.popPose();
    }

    /** The turns of {@code bone} and of every bone it hangs on, each about its own pivot. */
    private static void to(PoseStack poseStack, GeoBone bone) {
        if (bone.getParent() != null) {
            to(poseStack, bone.getParent());
        }
        float x = bone.getPivotX() / 16f;
        float y = bone.getPivotY() / 16f;
        float z = bone.getPivotZ() / 16f;
        poseStack.translate(x, y, z);
        poseStack.mulPose(Axis.ZP.rotation(bone.getRotZ()));
        poseStack.mulPose(Axis.YP.rotation(bone.getRotY()));
        poseStack.mulPose(Axis.XP.rotation(bone.getRotX()));
        poseStack.translate(-x, -y, -z);
    }
}
