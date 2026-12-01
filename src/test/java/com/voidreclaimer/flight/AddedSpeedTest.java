package com.voidreclaimer.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class AddedSpeedTest {
    /** No kick since login says so, rather than leaving the line out. */
    @Test
    void noKickSaysNoneSent() {
        assertEquals("Added speed (a catch-up's kick): none sent since login", AddedSpeed.line(null, 500L));
    }

    /** The kick in blocks a second, its axes, the server tick it was sent at and how long ago, and where the client's half is. */
    @Test
    void aKickSaysItsSpeedAndWhen() {
        assertEquals("Added speed (a catch-up's kick): 5.0 b/s (3.0, 0.0, -4.0) sent at server tick 1200, 40 ticks ago"
                + " (taken on the client: photo facts, `Client: added speed`)",
                AddedSpeed.line(new AddedSpeed.Sent(1200L, new Vec3(0.15, 0.0, -0.2)), 1240L));
    }
}
