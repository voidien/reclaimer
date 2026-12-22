package com.voidreclaimer.client.render.body;

import com.mojang.blaze3d.vertex.PoseStack;
import com.voidreclaimer.link.UplinkLamp;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.util.RenderUtil;

/**
 * How the model of a section that is a short-range Uplink stands ({@link com.voidreclaimer.api.body.UplinkStats}, the Crew pack), by what its
 * lamp shows ({@link UplinkLamp}): dark with no body in reach, lit with one, and on the body left behind blinking, with the aerial turning.
 */
final class UplinkPose {
    /** The dark shutter inside the lamp: out of sight at rest, over the light {@link #OUT} further out. */
    static final String LID = "lid";
    static final String RING = "ring";
    /** How far the shutter comes out, in model units. */
    static final float OUT = 0.45f;
    /** A blink is a second long, dark for the last quarter of it. */
    static final int BLINK_TICKS = 20;
    static final int BLINK_LIT_TICKS = 15;
    /** The aerial's turn, in degrees a tick: once round in six seconds. */
    static final float TURN = 3f;

    private UplinkPose() {}

    static boolean dark(int lamp, double ticks) {
        return lamp == UplinkLamp.LINKED ? Mth.positiveModulo(ticks, BLINK_TICKS) >= BLINK_LIT_TICKS : lamp != UplinkLamp.LIT;
    }

    static boolean turns(int lamp) {
        return lamp == UplinkLamp.LINKED;
    }

    static float angle(double ticks) {
        return (float) Mth.positiveModulo(ticks * TURN, 360.0);
    }

    /** Bones moved or hidden for one draw, put back as it closes: a model is shared by every body that wears it. */
    static final class Moved implements AutoCloseable {
        private final List<Runnable> back = new ArrayList<>();

        private void hide(GeoBone bone, boolean children) {
            boolean hidden = bone.isHidden();
            boolean hiding = bone.isHidingChildren();
            back.add(() -> {
                bone.setHidden(hidden);
                bone.setChildrenHidden(hiding);
            });
            bone.setHidden(true);
            bone.setChildrenHidden(children);
        }

        @Override
        public void close() {
            back.forEach(Runnable::run);
        }
    }

    /** The model with its shutter in or out, and without its aerial when that is drawn apart. */
    static Moved still(BakedGeoModel model, boolean dark, boolean withoutRing) {
        Moved moved = new Moved();
        BoneIndex.bone(model, LID).ifPresent(lid -> {
            if (dark) {
                float at = lid.getPosZ();
                moved.back.add(() -> lid.setPosZ(at));
                lid.setPosZ(at + OUT);
            } else {
                moved.hide(lid, true);
            }
        });
        if (withoutRing) {
            BoneIndex.bone(model, RING).ifPresent(ring -> moved.hide(ring, true));
        }
        return moved;
    }

    /** The model with nothing shown but {@code bone} and what hangs on it. */
    static Moved only(BakedGeoModel model, GeoBone bone) {
        Moved moved = new Moved();
        Deque<GeoBone> way = way(bone);
        for (GeoBone other : BoneIndex.of(model).values()) {
            if (way.contains(other) && other != bone) {
                moved.hide(other, false);
            } else if (!way.contains(other) && (other.getParent() == null || way.contains(other.getParent()) && other.getParent() != bone)) {
                moved.hide(other, true);
            }
        }
        return moved;
    }

    /** What to put before the model's own pose so that {@code bone}, and all under it, stands turned {@code degrees} more about its own y. */
    static Matrix4f turn(GeoBone bone, float degrees) {
        PoseStack rest = new PoseStack();
        way(bone).forEach(at -> RenderUtil.prepMatrixForBone(rest, at));
        PoseStack turned = new PoseStack();
        way(bone).stream().filter(at -> at != bone).forEach(at -> RenderUtil.prepMatrixForBone(turned, at));
        float before = bone.getRotY();
        bone.setRotY(before + degrees * Mth.DEG_TO_RAD);
        RenderUtil.prepMatrixForBone(turned, bone);
        bone.setRotY(before);
        return new Matrix4f(turned.last().pose()).mul(new Matrix4f(rest.last().pose()).invert());
    }

    /** From the model's top bone down to {@code bone}. */
    private static Deque<GeoBone> way(GeoBone bone) {
        Deque<GeoBone> way = new ArrayDeque<>();
        for (GeoBone at = bone; at != null; at = at.getParent()) {
            way.addFirst(at);
        }
        return way;
    }
}
