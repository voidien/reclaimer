package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Random;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.util.RenderUtil;

/** {@link CubeTurn}: the same pose and normal matrices, to the bit, as GeckoLib's turn of every cube on all three axes. */
class CubeTurnTest {
    @Test
    void aCubeTurnedOnlyOnTheAxesItIsTurnedOnGivesGeckoLibsMatricesToTheBit() {
        Random random = new Random(1210);
        double[] angles = {0.0, 0.0, 0.3926991, -1.5707964, 0.7853982, 2.1};
        int turned = 0;
        for (int i = 0; i < 400; i++) {
            Vec3 turn = new Vec3(angles[random.nextInt(angles.length)], angles[random.nextInt(angles.length)], angles[random.nextInt(angles.length)]);
            turned += turn.lengthSqr() == 0.0 ? 0 : 1;
            GeoCube cube = new GeoCube(new GeoQuad[0], new Vec3(random.nextDouble() * 2 - 1, random.nextDouble(), random.nextDouble()), turn,
                    new Vec3(1, 1, 1), 0.0, false);
            PoseStack theirs = start(random.nextLong());
            PoseStack ours = start(0L);
            copy(theirs, ours);
            RenderUtil.rotateMatrixAroundCube(theirs, cube);
            CubeTurn.turn(ours, cube.rotation());
            assertEquals(theirs.last().pose(), ours.last().pose(), "pose for " + turn);
            assertEquals(theirs.last().normal(), ours.last().normal(), "normals for " + turn);
            Matrix4f a = theirs.last().pose();
            Matrix4f b = ours.last().pose();
            for (int c = 0; c < 4; c++) {
                for (int r = 0; r < 4; r++) {
                    assertEquals(Float.floatToRawIntBits(a.get(c, r)), Float.floatToRawIntBits(b.get(c, r)), "pose bit " + c + "," + r + " for " + turn);
                }
            }
            Matrix3f n = theirs.last().normal();
            Matrix3f m = ours.last().normal();
            for (int c = 0; c < 3; c++) {
                for (int r = 0; r < 3; r++) {
                    assertEquals(Float.floatToRawIntBits(n.get(c, r)), Float.floatToRawIntBits(m.get(c, r)), "normal bit " + c + "," + r + " for " + turn);
                }
            }
        }
        // Both kinds were tried: wholly unturned cubes, and cubes turned on one, two or three axes
        org.junit.jupiter.api.Assertions.assertTrue(turned > 50 && turned < 400, "turned " + turned);
    }

    /** A pose as a body's bone might leave it: moved, turned and scaled unevenly. */
    private static PoseStack start(long seed) {
        Random random = new Random(seed);
        PoseStack stack = new PoseStack();
        stack.translate(random.nextFloat() * 40 - 20, random.nextFloat() * 40 - 20, random.nextFloat() * 40 - 20);
        stack.mulPose(new org.joml.Quaternionf().rotationXYZ(random.nextFloat() * 6, random.nextFloat() * 6, random.nextFloat() * 6));
        stack.scale(0.5f + random.nextFloat() * 3, 0.5f + random.nextFloat() * 3, 0.5f + random.nextFloat() * 3);
        return stack;
    }

    private static void copy(PoseStack from, PoseStack to) {
        to.last().pose().set(from.last().pose());
        to.last().normal().set(from.last().normal());
    }
}
