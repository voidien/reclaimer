package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Random;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** {@link BodyGpuMath}: a part drawn from its mesh is lit as the frame's buffer lit it, and takes its colour as written. */
class BodyGpuMathTest {
    @Test
    void aNormalMeetsTheLightTurnedIntoThePartAsTheFramesBufferTurnedNormalMetTheLight() {
        Random random = new Random(1210);
        int mirrored = 0;
        for (int i = 0; i < 500; i++) {
            PoseStack pose = new PoseStack();
            pose.mulPose(Axis.YP.rotation(random.nextFloat() * 6.3f));
            pose.mulPose(Axis.XP.rotation(random.nextFloat() * 6.3f - 3.1f));
            float scale = 0.2f + random.nextFloat() * 8f;
            pose.scale(scale, scale, scale);
            if (random.nextBoolean()) {
                // A mirrored socket, as BodyPartsLayer draws one.
                pose.scale(-1f, 1f, 1f);
                mirrored++;
            }
            pose.mulPose(Axis.ZP.rotation(random.nextFloat() * 6.3f - 3.1f));
            Vector3f normal = new Vector3f(random.nextFloat() - 0.5f, random.nextFloat() - 0.5f, random.nextFloat() - 0.5f).normalize();
            Vector3f light = new Vector3f(random.nextFloat() - 0.5f, random.nextFloat() - 0.5f, random.nextFloat() - 0.5f).normalize();
            // The frame's buffer: the normal turned by the pose's normal matrix and made one long, met by the frame's light.
            float framesBuffer = pose.last().normal().transform(new Vector3f(normal)).normalize().dot(light);
            Vector3f turned = BodyGpuMath.lightInPart(pose.last().normal(), light.x(), light.y(), light.z());
            assertEquals(framesBuffer, normal.dot(turned), 1e-5f, "pose " + i);
            assertEquals(1f, turned.length(), 1e-5f, "the shader takes a light one long, pose " + i);
        }
        assertTrue(mirrored > 100, "mirrored poses tried");
    }

    @Test
    void aColourGoesToTheShaderAsRedGreenBlueAndAlphaFromZeroToOne() {
        assertArrayEquals(new float[] {1f, 0f, 0x80 / 255f, 0x40 / 255f}, BodyGpuMath.colour(0x40FF0080), 1e-6f);
        assertArrayEquals(new float[] {1f, 1f, 1f, 1f}, BodyGpuMath.colour(0xFFFFFFFF), 1e-6f);
    }
}
