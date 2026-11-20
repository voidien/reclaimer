package com.voidreclaimer.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class ClientShipSpinsTest {
    private static final UUID SHIP = UUID.fromString("abcdef12-3456-7890-abcd-ef1234567890");

    @Test
    void spinsSaysEachVesselsSpinAsTheServerSentItAndAsThePosesShowIt() {
        assertEquals("  vessel abcdef12: the server's 1.500 rad/s about (0.00, 1.00, 0.00) round (10.0, 64.0, -2.5); the poses' 0.750 rad/s about"
                + " (0.00, 0.00, -1.00) round (10.5, 64.0, -2.5); pull at you: the server's 0.25 g toward (0.60, 0.00, 0.80), the poses' none",
                ClientShipSpins.line(new ClientShipSpins.Seen(SHIP, new Vec3(0, 1.5, 0), new Vec3(10, 64, -2.5), new Vec3(0.012, 0, 0.016),
                        new Vec3(0, 0, -0.75), new Vec3(10.5, 64, -2.5), Vec3.ZERO)));
        assertEquals("  vessel abcdef12: the server's none sent; the poses' 2.000 rad/s about (1.00, 0.00, 0.00) round (0.0, 0.0, 0.0);"
                + " pull at you: the server's none, the poses' 0.25 g toward (0.60, 0.00, 0.80)",
                ClientShipSpins.line(new ClientShipSpins.Seen(SHIP, null, null, Vec3.ZERO, new Vec3(2, 0, 0), Vec3.ZERO, new Vec3(0.012, 0, 0.016))),
                "turning in this game's poses, none sent");
        assertEquals("  vessel abcdef12: the server's 1.000 rad/s about (0.00, -1.00, 0.00), not placed: the vessel is not in your game; the poses'"
                + " unknown (the vessel is not in your game); pull at you: the server's none, the poses' none",
                ClientShipSpins.line(new ClientShipSpins.Seen(SHIP, new Vec3(0, -1, 0), null, Vec3.ZERO, null, null, Vec3.ZERO)),
                "sent for a vessel this game hasn't got");
        assertEquals("still", ClientShipSpins.spin(Vec3.ZERO));
        assertEquals("Spins near you: the server sent 2; your game sees 1 turning in their poses, of 3 vessels within 72 blocks",
                ClientShipSpins.header(2, 1, 3));
    }
}
