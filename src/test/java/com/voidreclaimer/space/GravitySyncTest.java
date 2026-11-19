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
