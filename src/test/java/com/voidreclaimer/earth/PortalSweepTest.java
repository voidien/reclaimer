package com.voidreclaimer.earth;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Which moves go through a portal's pane between two ticks ({@link PortalSweep#sweeps}): a Mech's box, 0.72 wide and 2.16 tall. */
class PortalSweepTest {
    private static final BlockPos PANE = new BlockPos(0, 64, 0);
    private static final double WIDTH = 0.72;
    private static final double HEIGHT = 2.16;

    @Test
    void aMoveThatJumpsThePaneGoesThroughIt() {
        // Three blocks a tick along z, a block and a half short of the pane to a block and a half past it: never in it at a tick.
        assertTrue(PortalSweep.sweeps(new Vec3(0.5, 64, -1.5), new Vec3(0.5, 64, 2.5), PANE, WIDTH, HEIGHT));
        // The other way too, and slantwise.
        assertTrue(PortalSweep.sweeps(new Vec3(0.5, 64, 2.5), new Vec3(0.5, 64, -1.5), PANE, WIDTH, HEIGHT));
        assertTrue(PortalSweep.sweeps(new Vec3(-1.0, 63.5, -1.5), new Vec3(2.0, 64.5, 2.5), PANE, WIDTH, HEIGHT));
    }

    @Test
    void theBoxCountsNotJustTheFeet() {
        // Feet a block and a half under the pane: the box, 2.16 tall, still passes through it.
        assertTrue(PortalSweep.sweeps(new Vec3(0.5, 62.5, -1.5), new Vec3(0.5, 62.5, 2.5), PANE, WIDTH, HEIGHT));
        // Feet above it, or the box's side clear of it, do not.
        assertFalse(PortalSweep.sweeps(new Vec3(0.5, 65.01, -1.5), new Vec3(0.5, 65.01, 2.5), PANE, WIDTH, HEIGHT));
        assertFalse(PortalSweep.sweeps(new Vec3(1.37, 64, -1.5), new Vec3(1.37, 64, 2.5), PANE, WIDTH, HEIGHT));
        assertTrue(PortalSweep.sweeps(new Vec3(1.35, 64, -1.5), new Vec3(1.35, 64, 2.5), PANE, WIDTH, HEIGHT));
    }

    @Test
    void aMoveThatStopsShortOrStartsInThePaneIsNotACrossing() {
        assertFalse(PortalSweep.sweeps(new Vec3(0.5, 64, -3.0), new Vec3(0.5, 64, -0.5), PANE, WIDTH, HEIGHT), "stopped short");
        // A body the pane found a tick ago is the pane block's own to keep or let go.
        assertFalse(PortalSweep.sweeps(new Vec3(0.5, 64, 0.5), new Vec3(0.5, 64, 3.5), PANE, WIDTH, HEIGHT), "started in it");
        assertFalse(PortalSweep.sweeps(new Vec3(0.5, 64, -1.5), new Vec3(0.5, 64, -1.5), PANE, WIDTH, HEIGHT), "did not move");
    }
}
