package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.blackhole.BlackHoleOrbits.WatchRow;
import com.voidreclaimer.space.OrbitWatch;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The words of {@code debug orbit watches} ({@link OrbitReadout#watchLine}, n1129i-debug-orbit-watches): one line a watch. */
class OrbitWatchesLineTest {
    private static final UUID SHIP = UUID.fromString("0a1b2c3d-0000-0000-0000-000000000001");
    private static final ResourceLocation KIND = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "dormant");
    private static final Vec3 CENTRE = new Vec3(4000.4, 80, -1200.6);

    @Test
    void aWatchInOrbitSaysItsRunAndWhatItWasLastTold() {
        WatchRow row = new WatchRow(SHIP, "deck", OrbitWatch.State.ORBIT, true, "1 of 3 looks in a row toward leaving it", KIND, CENTRE, 41.25, 980,
                false, false, "came into orbit", 900, false);
        assertEquals("deck: counted in orbit, 1 of 3 looks in a row toward leaving it; watched round void_reclaimer:dormant at 4000 -1201, 41.3 blocks"
                + " from its centre; looked at 20 ticks ago; last told it came into orbit 100 ticks ago", OrbitReadout.watchLine(row, 1000));
    }

    @Test
    void aWatchNotCountedYetWhoseLookJudgedNothingSaysSoAndItsShipIsNamedByItsIdWithNoName() {
        WatchRow row = new WatchRow(SHIP, null, OrbitWatch.State.NONE, false, "0 of 5 looks in a row toward coming into orbit", KIND, CENTRE, 40, 1000,
                false, true, null, 0, false);
        assertEquals("0a1b2c3d: not counted yet, 0 of 5 looks in a row toward coming into orbit; watched round void_reclaimer:dormant at 4000 -1201,"
                + " 40.0 blocks from its centre; looked at 0 ticks ago, which judged nothing (it had just arrived); told nothing yet", OrbitReadout.watchLine(row, 1000));
    }

    @Test
    void anUnreadBodyAndAnEdgeThatTookItAreSaid() {
        WatchRow unread = new WatchRow(SHIP, "deck", OrbitWatch.State.HELD, true, "held: the first look not held lets it go", KIND, CENTRE, 12, 990,
                true, true, "left orbit (HELD)", 500, true);
        assertEquals("deck: counted held, held: the first look not held lets it go; watched round void_reclaimer:dormant at 4000 -1201, 12.0 blocks"
                + " from its centre; looked at 10 ticks ago, its body unread (the next look takes it as just arrived); last told it left orbit (HELD)"
                + " 500 ticks ago; taken by an edge since that look", OrbitReadout.watchLine(unread, 1000));
        WatchRow neither = new WatchRow(SHIP, "deck", OrbitWatch.State.NONE, true, "2 of 5 looks in a row toward coming into orbit", KIND, CENTRE, 30, 1000,
                false, false, "left orbit (UNBOUND)", 960, false);
        assertEquals("deck: counted in neither, 2 of 5 looks in a row toward coming into orbit; watched round void_reclaimer:dormant at 4000 -1201,"
                + " 30.0 blocks from its centre; looked at 0 ticks ago; last told it left orbit (UNBOUND) 40 ticks ago", OrbitReadout.watchLine(neither, 1000));
    }
}
