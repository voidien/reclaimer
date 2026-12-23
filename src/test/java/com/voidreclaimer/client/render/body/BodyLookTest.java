package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BuiltinBodies;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class BodyLookTest {
    /** The rigs there are, in place of the loaded files: ours, and one of an addon's. */
    private static final java.util.Set<ResourceLocation> THERE = java.util.Set.of(VoidReclaimer.id("drone"), VoidReclaimer.id("mech"),
            VoidReclaimer.id("freighter"), VoidReclaimer.id("colossus"), other("tripod"));

    private static ResourceLocation other(String path) {
        return ResourceLocation.fromNamespaceAndPath("addon", path);
    }

    @Test
    void aChassisUsesTheRigOfItsOwnId() {
        assertEquals(VoidReclaimer.id("mech"), BodyLook.rig(VoidReclaimer.id("mech"), THERE::contains));
        assertEquals(VoidReclaimer.id("freighter"), BodyLook.rig(VoidReclaimer.id("freighter"), THERE::contains));
        assertEquals(other("tripod"), BodyLook.rig(other("tripod"), THERE::contains), "an addon's chassis has its own rig");
    }

    @Test
    void aChassisWithNoRigOfItsOwnFallsBackToOursOfItsNameThenTheDrones() {
        assertEquals(VoidReclaimer.id("mech"), BodyLook.rig(other("mech"), THERE::contains), "as before rigs went by namespace");
        assertEquals(VoidReclaimer.id("drone"), BodyLook.rig(other("barge"), THERE::contains));
        assertEquals(VoidReclaimer.id("drone"), BodyLook.rig(VoidReclaimer.id("tripod"), THERE::contains), "another namespace's rig is not ours");
        assertEquals(VoidReclaimer.id("drone"), BodyLook.rig((ResourceLocation) null, THERE::contains));
    }

    @Test
    void theCoreSectionsChassisPicksTheRig() {
        var torso = new com.voidreclaimer.api.body.SectionStats(BuiltinBodies.COLOSSUS_TORSO, 3, 0f, 0f, 0f, 0f, 0f, 0, 0f, 0f, 0f, java.util.Map.of(),
                java.util.Optional.of(BuiltinBodies.COLOSSUS));
        assertEquals(VoidReclaimer.id("colossus"), BodyLook.rig(torso, THERE::contains));
        assertEquals(VoidReclaimer.id("drone"), BodyLook.rig((com.voidreclaimer.api.body.SectionStats) null, THERE::contains), "no core section names no chassis");
    }

    @Test
    void onlyTheMechAndTheColossusStayUpright() {
        assertTrue(BodyLook.pitches(VoidReclaimer.id("drone")));
        assertTrue(BodyLook.pitches(VoidReclaimer.id("freighter")));
        assertFalse(BodyLook.pitches(VoidReclaimer.id("mech")));
        assertFalse(BodyLook.pitches(VoidReclaimer.id("colossus")));
        assertTrue(BodyLook.pitches(other("mech")), "an addon's composed rig of that name is its own");
    }

    @Test
    void mountBonesFollowTheRigNaming() {
        BodyData.Mount core = new BodyData.Mount("torso", ModuleKind.CORE, 0);
        BodyData.Mount sensor = new BodyData.Mount("head", ModuleKind.SENSOR, 1);
        assertEquals("mount_core_1", BodyLook.rigMountBone("torso", core));
        assertEquals("head__mount_sensor_2", BodyLook.rigMountBone("torso", sensor));
        assertEquals("mount_sensor_2", BodyLook.sectionMountBone(sensor));
    }

    @Test
    void capBonesAreRecognised() {
        assertTrue(BodyLook.isCap("cap_head"));
        assertFalse(BodyLook.isCap("head"));
        assertFalse(BodyLook.isCap("mount_core_1"));
    }

    @Test
    void speedingUpIsThrustSlowingDownIsBrakingSteadyIsIdle() {
        assertEquals(BodyLook.Pose.THRUST, BodyLook.pose(0.10, 0.05, false));
        assertEquals(BodyLook.Pose.BRAKE, BodyLook.pose(0.05, 0.10, false));
        assertEquals(BodyLook.Pose.IDLE, BodyLook.pose(0.10, 0.10, false));
        assertEquals(BodyLook.Pose.IDLE, BodyLook.pose(0.0, 0.0, false));
    }

    @Test
    void layersLookForTheToolAnimationFirstOnlyWhileSwingingAndPowered() {
        assertEquals(java.util.List.of("module_work", "thrust", "idle"), BodyLook.layerKeys(true, BodyLook.Pose.THRUST));
        assertEquals(java.util.List.of("thrust", "idle"), BodyLook.layerKeys(false, BodyLook.Pose.THRUST));
        assertEquals(java.util.List.of("low_power", "idle"), BodyLook.layerKeys(true, BodyLook.Pose.LOW_POWER), "no tool work in low power");
    }

    @Test
    void theIdleVariantAlternatesEveryTwentySecondsOfStandingStill() {
        assertFalse(BodyLook.idleVariant(0));
        assertFalse(BodyLook.idleVariant(BodyLook.IDLE_VARIANT_TICKS - 1));
        assertTrue(BodyLook.idleVariant(BodyLook.IDLE_VARIANT_TICKS));
        assertTrue(BodyLook.idleVariant(2 * BodyLook.IDLE_VARIANT_TICKS - 1));
        assertFalse(BodyLook.idleVariant(2 * BodyLook.IDLE_VARIANT_TICKS));
        assertTrue(BodyLook.idleVariant(3 * BodyLook.IDLE_VARIANT_TICKS));
    }

    @Test
    void aSteadyCruiseUnderThrustKeepsTheThrustPose() {
        assertEquals(BodyLook.Pose.THRUST, BodyLook.pose(0.2, 0.2, false, 0.2, 0.0, true));
        assertEquals(BodyLook.Pose.IDLE, BodyLook.pose(0.2, 0.2, false, 0.2, 0.0, false));
        assertEquals(BodyLook.Pose.IDLE, BodyLook.pose(0.0, 0.0, false, 0.0, 0.0, true));
    }

    @Test
    void stoppingNeedsSomethingToStopBeforeItCountsAsBraking() {
        assertEquals(BodyLook.Pose.IDLE, BodyLook.pose(0.0, 0.005, false));
    }

    @Test
    void lowPowerWinsOverMotion() {
        assertEquals(BodyLook.Pose.LOW_POWER, BodyLook.pose(0.2, 0.1, true));
        assertEquals(BodyLook.Pose.LOW_POWER, BodyLook.pose(0.0, 0.0, true));
    }

    @Test
    void animationNamesMatchTheArtFiles() {
        assertEquals("animation.void_reclaimer.mech.low_power", BodyLook.animationName(VoidReclaimer.id("mech"), BodyLook.Pose.LOW_POWER.animation()));
        assertEquals("animation.void_reclaimer.freighter.thrust", BodyLook.animationName(VoidReclaimer.id("freighter"), BodyLook.Pose.THRUST.animation()));
    }

    @Test
    void casingIsPaintedOverTheTopLeftSwatchOnly() {
        int width = 32;
        int[] base = new int[width * 32];
        java.util.Arrays.fill(base, 0xFF112233);
        int[] swatch = new int[16 * 16];
        java.util.Arrays.fill(swatch, 0xFFAABBCC);
        int[] out = BodyLook.paintCasing(base, width, swatch, 16);
        assertEquals(0xFFAABBCC, out[0]);
        assertEquals(0xFFAABBCC, out[15 * width + 15]);
        assertEquals(0xFF112233, out[16]);
        assertEquals(0xFF112233, out[16 * width]);
        assertNotSame(base, out);
        assertEquals(0xFF112233, base[0], "the input must not change");
    }

    @Test
    void aLargerSwatchIsSampledToFit() {
        int width = 16;
        int[] base = new int[16 * 16];
        int[] swatch = new int[32 * 32];
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 32; x++) {
                swatch[y * 32 + x] = x < 16 ? 0xFF000001 : 0xFF000002;
            }
        }
        int[] out = BodyLook.paintCasing(base, width, swatch, 32);
        assertEquals(0xFF000001, out[0]);
        assertEquals(0xFF000002, out[15], "the right half of the swatch lands on the right half of the area");
    }

    @Test
    void anUnusableSwatchLeavesTheTextureAlone() {
        int[] base = {1, 2, 3, 4};
        assertArrayEquals(base, BodyLook.paintCasing(base, 2, new int[0], 0));
        assertArrayEquals(base, BodyLook.paintCasing(base, 2, new int[4], 2), "a texture smaller than the swatch area is left alone");
    }

    @Test
    void forwardAndLateralFollowTheFacing() {
        // Yaw 0 faces +Z (south); the body's right hand is -X (west).
        assertEquals(1.0, BodyLook.forward(0, 1, 0f), 1e-9);
        assertEquals(-1.0, BodyLook.forward(0, -1, 0f), 1e-9);
        assertEquals(1.0, BodyLook.lateral(-1, 0, 0f), 1e-9);
        assertEquals(-1.0, BodyLook.lateral(1, 0, 0f), 1e-9);
        // Facing west (yaw 90): ahead is -X, right is +Z... checked against the same rotation.
        assertEquals(1.0, BodyLook.forward(-1, 0, 90f), 1e-9);
        assertEquals(1.0, BodyLook.lateral(0, -1, 90f), 1e-9);
    }

    @Test
    void sidewaysMotionIsAStrafeBackwardMotionIsFlyingBack() {
        assertEquals(BodyLook.Pose.STRAFE_RIGHT, BodyLook.pose(0.1, 0.1, false, 0.0, 0.1));
        assertEquals(BodyLook.Pose.STRAFE_LEFT, BodyLook.pose(0.1, 0.1, false, 0.0, -0.1));
        assertEquals(BodyLook.Pose.BACK, BodyLook.pose(0.1, 0.1, false, -0.1, 0.0));
        assertEquals(BodyLook.Pose.THRUST, BodyLook.pose(0.1, 0.05, false, 0.1, 0.0));
    }

    @Test
    void aSlightDriftSidewaysIsNotAStrafe() {
        assertEquals(BodyLook.Pose.IDLE, BodyLook.pose(0.1, 0.1, false, 0.09, 0.04));
        assertEquals(BodyLook.Pose.IDLE, BodyLook.pose(0.005, 0.005, false, 0.0, 0.005), "too slow to count");
    }

    @Test
    void lowPowerBeatsStrafing() {
        assertEquals(BodyLook.Pose.LOW_POWER, BodyLook.pose(0.1, 0.1, true, 0.0, 0.1));
    }

    @Test
    void missingPosesFallBackToThrustThenIdle() {
        assertEquals(java.util.List.of("strafe_left", "thrust", "idle"), BodyLook.fallbacks(BodyLook.Pose.STRAFE_LEFT));
        assertEquals(java.util.List.of("back", "thrust", "idle"), BodyLook.fallbacks(BodyLook.Pose.BACK));
        assertEquals(java.util.List.of("brake", "idle"), BodyLook.fallbacks(BodyLook.Pose.BRAKE));
        assertEquals(java.util.List.of("low_power", "idle"), BodyLook.fallbacks(BodyLook.Pose.LOW_POWER));
        assertEquals(java.util.List.of("idle"), BodyLook.fallbacks(BodyLook.Pose.IDLE));
    }

    @Test
    void bigBodiesGetTheCameraFurtherBackSmallOnesKeepTheirs() {
        // Vanilla multiplies the distance by the body scale after this: result * scale is what the camera really gets.
        assertEquals(4f, BodyRenderEvents.cameraDistance(4f, 0.4f, 1.2f), "a Drone keeps vanilla's distance");
        assertEquals(4f, BodyRenderEvents.cameraDistance(4f, 1f, 1.1f), "so does a Mech");
        assertEquals(BodyRenderEvents.CAMERA_FIT * 2.4f, BodyRenderEvents.cameraDistance(4f, 3f, 2.4f), 1e-4f, "a freighter: by its own size");
        float ship = BodyRenderEvents.cameraDistance(4f, 3f, 2.4f) * 3f;
        float leviathan = BodyRenderEvents.cameraDistance(4f, 8f, 4.8f) * 8f;
        assertEquals(leviathan / ship, (4.8f * 8f) / (2.4f * 3f), 1e-4f, "each stands back in step with its real size, so each fills the same share of the screen");
        assertEquals(4f, BodyRenderEvents.cameraDistance(4f, 3f, 0f), "no model loaded yet: vanilla's distance");
    }

    @Test
    void aBodyOnTheGroundAndGoingSomewhereWalksOrRunsWhateverItsSpeedIsDoing() {
        assertEquals(BodyLook.Pose.WALK, BodyLook.pose(0.2, 0.1, false, 0.2, 0.0, true, true, false), "speeding up is the start of a stride, not thrust");
        assertEquals(BodyLook.Pose.WALK, BodyLook.pose(0.1, 0.2, false, 0.1, 0.0, false, true, false), "slowing down is the end of one, not brake");
        assertEquals(BodyLook.Pose.WALK, BodyLook.pose(0.2, 0.2, false, -0.2, 0.0, true, true, false), "backward and sideways too: the rig has one walk");
        assertEquals(BodyLook.Pose.WALK, BodyLook.pose(0.2, 0.2, false, 0.0, 0.2, true, true, false));
        assertEquals(BodyLook.Pose.RUN, BodyLook.pose(0.28, 0.28, false, 0.28, 0.0, true, true, true), "sprinting runs");
    }

    @Test
    void aBodyThatIsNotWalkingKeepsEveryOtherPoseAsItWas() {
        assertEquals(BodyLook.Pose.THRUST, BodyLook.pose(0.2, 0.1, false, 0.2, 0.0, true, false, false), "in the air, speeding up");
        assertEquals(BodyLook.Pose.BRAKE, BodyLook.pose(0.1, 0.2, false, 0.1, 0.0, false, false, false));
        assertEquals(BodyLook.Pose.THRUST, BodyLook.pose(0.2, 0.1, false, 0.2, 0.0, true, false, true), "sprinting in the air is not a run");
        assertEquals(BodyLook.pose(0.2, 0.1, false, 0.2, 0.0, true), BodyLook.pose(0.2, 0.1, false, 0.2, 0.0, true, false, false), "the short forms are the long one not walking");
    }

    @Test
    void aWalkerWithNoMotionOrNoPowerHasNoGait() {
        assertEquals(BodyLook.Pose.IDLE, BodyLook.pose(0.0, 0.0, false, 0.0, 0.0, true, true, false), "a key held against a wall moves nothing");
        assertEquals(BodyLook.Pose.IDLE, BodyLook.pose(0.005, 0.005, false, 0.005, 0.0, true, true, true), "too slow to count");
        assertEquals(BodyLook.Pose.LOW_POWER, BodyLook.pose(0.2, 0.2, true, 0.2, 0.0, true, true, true), "no power, no stride");
    }

    @Test
    void aRunFallsBackToAWalkAndThenIdleAndAWalkToIdle() {
        assertEquals(java.util.List.of("run", "walk", "idle"), BodyLook.fallbacks(BodyLook.Pose.RUN));
        assertEquals(java.util.List.of("walk", "idle"), BodyLook.fallbacks(BodyLook.Pose.WALK));
        assertEquals(java.util.List.of("module_work", "run", "walk", "idle"), BodyLook.layerKeys(true, BodyLook.Pose.RUN));
    }

    /** A body in a seat sits, whatever its ship does and with its power down too, where its model can; the others show what they did before. */
    @Test
    void aBodyInASeatSitsWhereItsModelCan() {
        for (BodyLook.Pose pose : BodyLook.Pose.values()) {
            java.util.List<String> keys = BodyLook.mainKeys(false, true, true, pose, 0);
            assertEquals("seated", keys.get(0), pose + " in a seat");
            assertEquals(BodyLook.fallbacks(pose), keys.subList(1, keys.size()), pose + " in a seat, on a model that can't sit");
            assertEquals(BodyLook.fallbacks(pose), BodyLook.mainKeys(false, true, false, pose, 0), pose + " out of a seat");
        }
        assertEquals(java.util.List.of("seated", "idle_long", "idle"), BodyLook.mainKeys(false, true, true, BodyLook.Pose.IDLE, BodyLook.IDLE_VARIANT_TICKS));
        assertEquals("seated", BodyLook.mainKeys(true, true, true, BodyLook.Pose.IDLE, 0).get(0), "the arm swings as a layer over the seat");
        assertEquals(java.util.List.of("module_work", "seated", "idle"), BodyLook.mainKeys(true, false, true, BodyLook.Pose.IDLE, 0), "a swing with no layer shows");
        assertEquals(java.util.List.of("low_power", "idle"), BodyLook.mainKeys(true, false, false, BodyLook.Pose.LOW_POWER, 0), "no swing with no power");
    }

    /** The body left in an Uplink Seat has its feet on the seat's block: only one with a seated move is drawn down in it. */
    @Test
    void onlyABodyThatCanSitIsDrawnDownInAnUplinkSeat() {
        assertEquals(1.0, BodyLook.seatDrop(true, true, 1.0), "a Mech sits from the floor of the seat's block");
        assertEquals(0.808, BodyLook.seatDrop(true, true, 0.68), 1e-9, "a Diver as high as a Helm's chair holds it");
        assertEquals(0.0, BodyLook.seatDrop(true, false, 0.5), "a Drone stays on the seat, not in it");
        assertEquals(0.0, BodyLook.seatDrop(false, true, 0.68), "a Helm's rider is down in the chair already");
    }
}
