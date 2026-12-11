package com.voidreclaimer.blackhole;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.space.GravityField;
import com.voidreclaimer.space.GravityFields;
import com.voidreclaimer.space.GravityMode;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** When an Orbital Computer's readout shows (the Orbital Computer PR 2): a black hole's reach, else a big rock's natural gravity. */
class OrbitalComputerShowsTest {
    private static final Vec3 AT = new Vec3(10.5, 64.0, -3.5);

    private static GravityFields.Field rock() {
        return new GravityFields.Field(GravityMode.POINT, AT, new Vec3(0, 1, 0), 60.0, 0.016, null, Direction.UP, AT, null);
    }

    @Test
    void aBlackHolesReachShowsItWithNoRock() {
        assertTrue(OrbitalComputer.shows(true, List.of()));
    }

    @Test
    void aBigRocksPointFieldShowsItOutOfEveryReach() {
        assertTrue(OrbitalComputer.rockHolds(List.of(rock())));
        assertTrue(OrbitalComputer.shows(false, List.of(rock())));
    }

    @Test
    void nothingShowsItWithNoReachAndNoField() {
        assertFalse(OrbitalComputer.shows(false, List.of()));
    }

    @Test
    void aPlaneOrABoxedFieldIsNoRock() {
        GravityFields.Field plane = new GravityFields.Field(GravityMode.PLANE, AT, new Vec3(0, 1, 0), 30.0, 0.08, UUID.randomUUID(), Direction.UP, AT, null);
        GravityFields.Field boxed = new GravityFields.Field(GravityMode.POINT, AT, new Vec3(0, 1, 0), 30.0, 0.08, null, Direction.UP, AT,
                new GravityField.Box(new Vec3(1, 0, 0), new Vec3(0, 0, 1), 4.0, 4.0, 4.0));
        assertFalse(OrbitalComputer.rockHolds(List.of(plane, boxed)));
        assertFalse(OrbitalComputer.shows(false, List.of(plane, boxed)));
        assertTrue(OrbitalComputer.rockHolds(List.of(plane, rock())), "a rock's field beside a plane's");
    }
}
