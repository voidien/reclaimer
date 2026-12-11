package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** What {@code debug slowticks} makes of its samples ({@link SlowTickStacks}) and when it calls the time between ticks a stall. */
class SlowTickStacksTest {
    private static StackTraceElement frame(String cls, String method) {
        return new StackTraceElement(cls, method, null, -1);
    }

    private static final StackTraceElement[] IN_SABLE = {
            frame("java.util.HashMap", "get"), frame("dev.ryanhcode.sable.physics.Step", "solve"), frame("net.minecraft.server.MinecraftServer", "tickServer")};
    private static final StackTraceElement[] IN_OURS = {
            frame("java.util.HashMap", "get"), frame("com.voidreclaimer.space.hold.Holds", "travel"), frame("dev.ryanhcode.sable.physics.Step", "solve")};
    private static final StackTraceElement[] IN_JDK = {frame("java.lang.Thread", "sleep")};

    @Test
    void theTopFramesAreCountedAsSharesMostFirst() {
        List<StackTraceElement[]> samples = List.of(IN_SABLE, IN_SABLE, IN_OURS, IN_JDK);
        assertEquals(List.of("75% HashMap.get", "25% Thread.sleep"), SlowTickStacks.top(samples, false, 5));
    }

    @Test
    void theOwningFrameIsTheTopmostOfOursSablesCreatesOrMinecrafts() {
        List<StackTraceElement[]> samples = List.of(IN_SABLE, IN_SABLE, IN_OURS, IN_JDK);
        assertEquals(List.of("50% Step.solve", "25% Holds.travel", "25% (none)"), SlowTickStacks.top(samples, true, 5));
        assertEquals(List.of("50% Step.solve"), SlowTickStacks.top(samples, true, 1));
    }

    @Test
    void ourFrameIsTheOwnerUnderMinecraftsOnTop() {
        StackTraceElement[] scene = {
                frame("net.minecraft.world.level.lighting.ChunkSkyLightSources", "update"), frame("dev.ryanhcode.sable.api.SubLevelAssemblyHelper", "moveBlocks"),
                frame("com.voidreclaimer.debug.OrbitScene", "deck"), frame("net.minecraft.server.MinecraftServer", "tickServer")};
        assertEquals("OrbitScene.deck", SlowTickStacks.name(SlowTickStacks.owner(scene)));
    }

    @Test
    void aStallIsALateNextTickNotTheWaitForItOrACatchUp() {
        long ms = 1_000_000L;
        // The last tick took 10 ms; 40 ms after it the server is only waiting for the next tick's time.
        assertFalse(SlowTicks.stalled(50 * ms, 0, 10 * ms, 30 * ms));
        // A 200 ms tick, and the catch-up tick starts at once: 5 ms after it ended is no stall.
        assertFalse(SlowTicks.stalled(205 * ms, 0, 200 * ms, 30 * ms));
        // 100 ms after a 10 ms tick ended, the next is 60 ms late: a stall over 30 ms.
        assertTrue(SlowTicks.stalled(110 * ms, 0, 10 * ms, 30 * ms));
        // Before any tick ended nothing is a stall.
        assertFalse(SlowTicks.stalled(500 * ms, 0, 0, 30 * ms));
    }
}
