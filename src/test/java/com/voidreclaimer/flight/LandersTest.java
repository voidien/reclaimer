package com.voidreclaimer.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.body.ModuleStats;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class LandersTest {
    private static final ModuleStats.Lander LANDER = new ModuleStats.Lander(24f, 3f);
    private static final double TOP = 0.5;

    @Test
    void atTheBrakeHeightAndUpTheFallIsFree() {
        assertEquals(TOP, Landers.fastestFall(24.0, LANDER, TOP), 1e-6);
        assertEquals(TOP, Landers.fastestFall(200.0, LANDER, TOP), 1e-6);
    }

    @Test
    void atTheGroundItMeetsTheTouchdownSpeed() {
        assertEquals(0.15, Landers.fastestFall(0.0, LANDER, TOP), 1e-6);
    }

    @Test
    void itEasesInBetween() {
        double high = Landers.fastestFall(18.0, LANDER, TOP);
        double low = Landers.fastestFall(6.0, LANDER, TOP);
        assertTrue(high > low && low > 0.15 && high < TOP, high + " and " + low);
    }

    @Test
    void aBodySlowerThanTheTouchdownIsNotPushedDown() {
        assertEquals(0.15, Landers.fastestFall(12.0, LANDER, 0.1), 1e-6);
    }

    @Test
    void theFallIsHeldAlongTheWeightsOwnDown() {
        Vec3 east = new Vec3(1, 0, 0);
        Vec3 held = Landers.holdFall(new Vec3(0.9, 0.2, -0.3), east, 0.15);
        assertEquals(0.15, held.x, 1e-9, "the fall toward a wall the pull is toward is held");
        assertEquals(0.2, held.y, 1e-9, "the rest of the speed is left alone");
        assertEquals(-0.3, held.z, 1e-9);
        Vec3 slant = new Vec3(0, -1, 1).normalize();
        assertEquals(0.15, Landers.holdFall(slant.scale(0.6).add(0.1, 0.1, 0.1), slant, 0.15).dot(slant), 1e-9, "at 45 degrees too");
        Vec3 down = new Vec3(0, -1, 0);
        Vec3 straight = Landers.holdFall(new Vec3(0.3, -0.8, 0.0), down, 0.15);
        assertEquals(-0.15, straight.y, 1e-9, "straight down as before");
        assertEquals(0.3, straight.x, 1e-9, "straight down as before");
        assertEquals(new Vec3(0.3, 0.4, 0.0), Landers.holdFall(new Vec3(0.3, 0.4, 0.0), down, 0.15), "rising is no fall");
    }

    @Test
    void theGroundIsMeasuredFromTheFaceTowardDown() {
        AABB box = new AABB(0, 0, 0, 0.6, 1.8, 0.6);
        assertEquals(0.9, Landers.reachToward(box, new Vec3(0, -1, 0)), 1e-9, "half the height straight down");
        assertEquals(0.3, Landers.reachToward(box, new Vec3(0, 0, 1)), 1e-9, "half the width toward a wall");
        assertTrue(Math.abs(Landers.reachToward(box, new Vec3(0, -1, 1).normalize()) - 1.2 / Math.sqrt(2)) < 1e-9, "the corner's plane at 45 degrees");
    }
}
