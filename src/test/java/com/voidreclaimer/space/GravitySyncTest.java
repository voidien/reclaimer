package com.voidreclaimer.space;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** {@link GravitySync}: what is sent of a field, and when a player is sent the list again (i084, gravity sync PR 1). */
class GravitySyncTest {
    private static final UUID SHIP = UUID.fromString("6f1c2a5e-0000-4000-8000-000000000001");

    /** A vessel's box field at a world middle and up, with the same source on the same vessel. */
    private static GravityFields.Field aboard(Vec3 centre, Vec3 up, Vec3 across, Vec3 along) {
        return new GravityFields.Field(GravityMode.PLANE, centre, up, 30.0, 0.08, SHIP, Direction.UP, new Vec3(12.5, 64.5, -3.5),
                new GravityField.Box(across, along, 16.0, 6.0, 24.0));
    }

    /** A far vessel's place at {@code x} along, turned {@code turn} radians about y. */
    private static GravitySync.Far far(double x, double turn) {
        var pose = new dev.ryanhcode.sable.companion.math.Pose3d(new org.joml.Vector3d(x, 90.0, -40.75), new org.joml.Quaterniond().rotateY(turn),
                new org.joml.Vector3d(8.5, 64.5, 2.5), new org.joml.Vector3d(1, 1, 1));
        return GravitySync.Far.of(SHIP, pose);
    }

    @Test
    void aFarVesselsPlaceIsItsPose() {
        var pose = new dev.ryanhcode.sable.companion.math.Pose3d(new org.joml.Vector3d(1_000.25, 90.0, -40.75),
                new org.joml.Quaterniond().rotateX(Math.PI / 2).rotateY(0.3), new org.joml.Vector3d(8.5, 64.5, 2.5), new org.joml.Vector3d(1, 1, 1));
        var back = GravitySync.Far.of(SHIP, pose).pose();
        Vec3 local = new Vec3(4.5, 66.5, 9.5);
        assertTrue(back.transformPosition(local).distanceTo(pose.transformPosition(local)) < 1.0E-9,
                "a field placed by the place sent is not where the vessel's own pose puts it: " + back.transformPosition(local) + " for " + pose.transformPosition(local));
        assertEquals(GravitySync.Far.of(SHIP, pose), GravitySync.Far.of(SHIP, back), "the place does not survive being made a pose again");
    }

    @Test
    void aFarVesselIsSentAgainOnlyOnceItHasMovedOrTurnedEnough() {
        var was = java.util.Map.of(SHIP, far(1_000.0, 0.3));
        assertFalse(GravitySync.farMoved(was, java.util.Map.of(SHIP, far(1_000.0 + GravitySync.FAR_MOVE * 0.5, 0.3)), java.util.List.of()), "half of FAR_MOVE along");
        assertTrue(GravitySync.farMoved(was, java.util.Map.of(SHIP, far(1_000.0 + GravitySync.FAR_MOVE * 1.5, 0.3)), java.util.List.of()), "past FAR_MOVE along");
        assertFalse(GravitySync.farMoved(was, java.util.Map.of(SHIP, far(1_000.0, 0.3 + GravitySync.FAR_TURN * 0.5)), java.util.List.of()), "half of FAR_TURN round");
        assertTrue(GravitySync.farMoved(was, java.util.Map.of(SHIP, far(1_000.0, 0.3 + GravitySync.FAR_TURN * 1.5)), java.util.List.of()), "past FAR_TURN round");
        UUID other = UUID.fromString("6f1c2a5e-0000-4000-8000-000000000009");
        assertTrue(GravitySync.farMoved(was, java.util.Map.of(), java.util.List.of()), "a vessel come into the chunks sent: its place no longer goes");
        assertTrue(GravitySync.farMoved(java.util.Map.of(), was, java.util.List.of()), "a vessel gone out of them");
        assertTrue(GravitySync.farMoved(was, java.util.Map.of(SHIP, far(1_000.0, 0.3), other, far(0.0, 0.0)), java.util.List.of()), "another far vessel");
        assertFalse(GravitySync.farMoved(java.util.Map.of(), java.util.Map.of(), java.util.List.of()), "none far, none far");
    }

    @Test
    void aFarVesselsTurnCountsByHowFarItsFieldLiesFromTheTurnAndNotByHowTheTurnIsWritten() {
        GravitySync.Far was = far(1_000.0, 0.3);
        var before = java.util.Map.of(SHIP, was);
        var turned = java.util.Map.of(SHIP, far(1_000.0, 0.3 + GravitySync.FAR_TURN * 0.5));
        GravitySync.Sent close = sentOn(new Vec3(10.5, 64.5, 2.5));
        GravitySync.Sent off = sentOn(new Vec3(108.5, 64.5, 2.5));
        assertFalse(GravitySync.farMoved(before, turned, java.util.List.of(close)), "half a degree with the field 2 blocks from the turn");
        assertTrue(GravitySync.farMoved(before, turned, java.util.List.of(close, off)),
                "half a degree moves a field 100 blocks from the turn 0.87 blocks, and its place was not sent again");
        assertFalse(GravitySync.farMoved(before, java.util.Map.of(SHIP, new GravitySync.Far(SHIP, was.position(), -was.qx(), -was.qy(), -was.qz(), -was.qw(),
                was.rotationPoint(), was.scale())), java.util.List.of(off)), "the same turn written with the other sign");
        double longer = 0.9999;
        assertFalse(GravitySync.farMoved(before, java.util.Map.of(SHIP, new GravitySync.Far(SHIP, was.position(), was.qx() * longer, was.qy() * longer,
                was.qz() * longer, was.qw() * longer, was.rotationPoint(), was.scale())), java.util.List.of()), "the same turn a hair short of unit length");
        assertTrue(GravitySync.farMoved(before, java.util.Map.of(SHIP, new GravitySync.Far(SHIP, was.position(), was.qx(), was.qy(), was.qz(), was.qw(),
                was.rotationPoint().add(0.5, 0.0, 0.0), was.scale())), java.util.List.of()), "a vessel that turns on another point");
        assertTrue(GravitySync.farMoved(before, java.util.Map.of(SHIP, new GravitySync.Far(SHIP, was.position(), was.qx(), was.qy(), was.qz(), was.qw(),
                was.rotationPoint(), new Vec3(1.1, 1.1, 1.1))), java.util.List.of()), "a vessel scaled");
    }

    /** A sphere field of reach 8 on the test vessel, its middle at {@code local} in the vessel's own blocks. */
    private static GravitySync.Sent sentOn(Vec3 local) {
        return new GravitySync.Sent(GravityMode.POINT, java.util.Optional.of(SHIP), local, Direction.UP, 8.0, 1.0, java.util.Optional.empty());
    }

    @Test
    void aVesselsFieldIsSentTheSameWhileTheVesselFliesAndTurns() {
        var here = aboard(new Vec3(1_000.5, 90.5, -40.5), new Vec3(0, 1, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1));
        // Moved 300 blocks and turned a quarter about x: its world middle, up and box axes are all new.
        var there = aboard(new Vec3(1_300.5, 90.5, -40.5), new Vec3(0, 0, 1), new Vec3(1, 0, 0), new Vec3(0, -1, 0));
        GravitySync.Sent sent = GravitySync.Sent.of(here);
        assertEquals(sent, GravitySync.Sent.of(there), "a flying vessel's field would be sent again every tick");
        assertEquals(new GravitySync.Sent(GravityMode.PLANE, Optional.of(SHIP), new Vec3(12.5, 64.5, -3.5), Direction.UP, 30.0, 0.08,
                Optional.of(new Vec3(16.0, 6.0, 24.0))), sent, "not the source's middle, vessel, facing and box sides");
    }

    @Test
    void aFieldIsInReachWithinNearOfItsShapeAndAKeptOneAWhileLonger() {
        double radius = 20.0;
        assertTrue(GravitySync.reaches(radius + GravitySync.NEAR - 1.0, radius, false), "a field just within its reach and NEAR");
        assertFalse(GravitySync.reaches(radius + GravitySync.NEAR + 1.0, radius, false), "a new field just past its reach and NEAR");
        assertTrue(GravitySync.reaches(radius + GravitySync.NEAR + 1.0, radius, true), "a field already sent, just past");
        assertFalse(GravitySync.reaches(radius + GravitySync.NEAR + GravitySync.KEEP + 1.0, radius, true), "a field sent, past KEEP too");
    }

    @Test
    void aPlayerIsSentTheListWhenTheSetOrTheDimensionChanges() {
        var a = new GravitySync.Sent(GravityMode.POINT, Optional.empty(), new Vec3(0.5, 64.5, 0.5), Direction.UP, 8.0, 0.08, Optional.empty());
        var b = new GravitySync.Sent(GravityMode.PLANE, Optional.of(SHIP), new Vec3(4.5, 70.5, 9.5), Direction.NORTH, 12.0, 0.04, Optional.empty());
        Set<GravitySync.Sent> ab = new LinkedHashSet<>(List.of(a, b));
        Set<GravitySync.Sent> ba = new LinkedHashSet<>(List.of(b, a));
        assertTrue(GravitySync.needsSending(null, null, "space", Set.of()), "a player never sent any, with none near: its game goes by the server's from the start");
        assertFalse(GravitySync.needsSending("space", Set.of(), "space", Set.of()), "still none near");
        assertTrue(GravitySync.needsSending(null, null, "space", ab), "a player never sent any, with two near");
        assertFalse(GravitySync.needsSending("space", ab, "space", ba), "the same two in another order");
        assertTrue(GravitySync.needsSending("space", ab, "space", Set.of(a)), "one gone");
        assertTrue(GravitySync.needsSending("space", ab, "earth", ab), "the same two in another dimension");
        assertTrue(GravitySync.needsSending("space", Set.of(), "earth", Set.of()), "none in either, but another dimension");
    }
}
