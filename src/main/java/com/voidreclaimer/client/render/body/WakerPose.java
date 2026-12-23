package com.voidreclaimer.client.render.body;

import com.voidreclaimer.body.waker.WakerCharge;
import com.voidreclaimer.body.waker.WakerRules;
import java.util.ArrayList;
import java.util.List;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;

/**
 * A Waker's bones set for one drawing and put back after it ({@link #close}): the model is drawn for every body that wears one. At rest the
 * boom is folded as the model has it and the spark is hidden; at full reach its joints have no turn at all.
 */
final class WakerPose implements AutoCloseable {
    /** The joints of the boom, folded by the turn the model gives them. */
    static final List<String> JOINTS = List.of("boom", "fore", "contact");
    /** How far each prong opens, in radians. */
    private static final float OPEN = (float) Math.toRadians(16);
    private final List<Runnable> back = new ArrayList<>();
    private final boolean moving;

    WakerPose(BakedGeoModel model, WakerCharge charge, double now) {
        double out = WakerRules.out(charge, now);
        moving = out > 0.0;
        if (moving) {
            JOINTS.forEach(joint -> BoneIndex.bone(model, joint).ifPresent(bone -> turnX(bone, folded(bone.getRotX(), out))));
            BoneIndex.bone(model, "coil").ifPresent(bone -> turnY(bone, (float) Math.toRadians(WakerRules.turned(charge, now))));
            BoneIndex.bone(model, "prong_l").ifPresent(bone -> turnY(bone, (float) (OPEN * out)));
            BoneIndex.bone(model, "prong_r").ifPresent(bone -> turnY(bone, (float) (-OPEN * out)));
        }
        if (out < 1.0) {
            BoneIndex.bone(model, "spark").ifPresent(this::hide);
        }
    }

    /** Whether it is on the move, so not to be drawn from a mesh kept on the graphics card. */
    boolean moving() {
        return moving;
    }

    /** A joint's turn with the boom {@code out} of 1 of the way: its {@code rest} turn folded, none reaching. */
    static float folded(float rest, double out) {
        return (float) (rest * (1.0 - out));
    }

    private void turnX(GeoBone bone, float to) {
        float was = bone.getRotX();
        back.add(() -> bone.setRotX(was));
        bone.setRotX(to);
    }

    private void turnY(GeoBone bone, float to) {
        float was = bone.getRotY();
        back.add(() -> bone.setRotY(was));
        bone.setRotY(to);
    }

    private void hide(GeoBone bone) {
        boolean was = bone.isHidden();
        back.add(() -> bone.setHidden(was));
        bone.setHidden(true);
    }

    @Override
    public void close() {
        back.forEach(Runnable::run);
    }
}
