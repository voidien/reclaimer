package com.voidreclaimer.client.render.body;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * A GeckoLib cube's turn about its pivot (its {@code rotation}, radians), made only on the axes it is turned on: on z, then y, then x,
 * each by its own quaternion, as GeckoLib turns every cube on all three. A turn by zero is an exact identity (a quaternion of 0, 0, 0, 1
 * multiplies each matrix by ones and zeros), so the pose and normal matrices come out the same to the bit (the idea row
 * n1210o-idea-cube-rotation-skip; {@code CubeTurnTest} holds it against GeckoLib's own).
 */
public final class CubeTurn {
    private CubeTurn() {}

    public static void turn(PoseStack poseStack, Vec3 turn) {
        if (turn.z() != 0.0) {
            poseStack.mulPose(new Quaternionf().rotationXYZ(0f, 0f, (float) turn.z()));
        }
        if (turn.y() != 0.0) {
            poseStack.mulPose(new Quaternionf().rotationXYZ(0f, (float) turn.y(), 0f));
        }
        if (turn.x() != 0.0) {
            poseStack.mulPose(new Quaternionf().rotationXYZ((float) turn.x(), 0f, 0f));
        }
    }
}
