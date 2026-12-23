package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;

/** The body's own arm hangs where the vanilla arm does in first person, the right way round, and only while it is on the body. */
class FirstPersonArmTest {
    private static final float CLOSE = 1e-4f;
    /** A right arm in a baked model whose front is +z, as our rigs are: its right is at -x. From the shoulder down, 14 pixels. */
    private static final float[] ARM = {-9f / 16f, 7f / 16f, -2f / 16f, -5f / 16f, 21f / 16f, 3f / 16f};

    private static Vector3f at(Matrix4f place, float x, float y, float z) {
        return place.transformPosition(new Vector3f(x / 16f, y / 16f, z / 16f)).mul(16f);
    }

    private static void near(float x, float y, float z, Vector3f found) {
        assertTrue(found.distance(x, y, z) < CLOSE * 16f, "expected " + x + ", " + y + ", " + z + " and found " + found);
    }

    @Test
    void theFingertipsAreWhereTheVanillaFistEnds() {
        near(-6f, 13f, 0f, at(FirstPersonArm.place(true, 180f, 0.9f, ARM), -7f, 7f, 0.5f));
        near(6f, 13f, 0f, at(FirstPersonArm.place(false, 180f, 0.9f, ARM), -7f, 7f, 0.5f));
        near(-6f, 13f, 0f, at(FirstPersonArm.place(true, 0f, 2f, ARM), -7f, 7f, 0.5f));
    }

    @Test
    void theArmHangsFromTheShoulderWithTheBodysFrontInFront() {
        Matrix4f place = FirstPersonArm.place(true, 180f, 0.5f, ARM);
        near(-6f, 13f - 7f, 0f, at(place, -7f, 21f, 0.5f));
        near(-6f, 13f, -1f, at(place, -7f, 7f, 2.5f));
        near(-7f, 13f, 0f, at(place, -9f, 7f, 0.5f));
        assertTrue(place.determinant3x3() > 0f, "an arm drawn as its mirror image has its faces inside out");
    }

    @Test
    void aModelWithItsFrontAtTheOtherSideIsTurned() {
        near(-6f, 13f, -1f, at(FirstPersonArm.place(true, 0f, 0.5f, ARM), -7f, 7f, -1.5f));
    }

    @Test
    void anArmIsThereOnlyWithItsSection() {
        GeoBone chest = new GeoBone(null, "chest", false, null, false, false);
        GeoBone arm = new GeoBone(chest, "arm_r", false, null, false, false);
        Map<String, List<String>> sockets = Map.of("right_arm", List.of("pad", "arm_r"), "left_arm", List.of("arm_l"), "torso", List.of("chest"));
        assertTrue(FirstPersonArm.worn(arm, sockets, "left_arm"::equals), "the other arm's socket is empty");
        assertFalse(FirstPersonArm.worn(arm, sockets, "right_arm"::equals), "its own socket is empty");
        assertFalse(FirstPersonArm.worn(arm, sockets, "torso"::equals), "what it hangs on is off");
    }

    @Test
    void theArmIsMeasuredWithItsHandAndWithoutItsEffects() {
        GeoBone arm = bone("arm_r", 0f, 10f);
        arm.getChildBones().add(bone("hand_r", -4f, 0f));
        arm.getChildBones().add(bone("fx_spark", -60f, -4f));
        float[] box = BodyBounds.rest(arm);
        assertEquals(-4f / 16f, box[1], CLOSE);
        assertEquals(10f / 16f, box[4], CLOSE);
    }

    private static GeoBone bone(String name, float low, float high) {
        GeoVertex[] corners = {new GeoVertex(0, low / 16f, 0), new GeoVertex(1, low / 16f, 0), new GeoVertex(1, high / 16f, 1), new GeoVertex(0, high / 16f, 1)};
        GeoBone bone = new GeoBone(null, name, false, null, false, false);
        bone.getCubes().add(new GeoCube(new GeoQuad[] {new GeoQuad(corners, new Vector3f(0f, 1f, 0f), Direction.UP)}, Vec3.ZERO, Vec3.ZERO,
                new Vec3(1, 1, 1), 0.0, false));
        return bone;
    }
}
