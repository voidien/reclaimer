package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.railgun.CargoRelay;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

/** {@link RelayReadout} (relays-readout): the relays in orbit in {@code debug railguns}. */
class RelayReadoutTest {
    private static final GlobalPos RAILGUN = GlobalPos.of(Level.OVERWORLD, new BlockPos(1, 2, 3));
    private static final GlobalPos CATCHER = GlobalPos.of(Level.NETHER, new BlockPos(-4, 5, 6));

    @Test
    void eachRelayHasItsIdEndsLifeAndAge() {
        UUID one = new UUID(0, 1);
        UUID two = new UUID(0, 2);
        List<String> lines = RelayReadout.lines(List.of(new CargoRelay(one, RAILGUN, CATCHER, 100L, 2400L),
                new CargoRelay(two, CATCHER, RAILGUN, 150L, CargoRelay.NEVER_WEARS)), 0, 400L);
        assertEquals(List.of("2 relays in orbit",
                "relay " + one + ": railgun minecraft:overworld 1, 2, 3 to catcher minecraft:the_nether -4, 5, 6, 2400 ticks of life left, launched 300 ticks ago",
                "relay " + two + ": railgun minecraft:the_nether -4, 5, 6 to catcher minecraft:overworld 1, 2, 3, never wears, launched 250 ticks ago"), lines);
    }

    @Test
    void noneAndRowsThatCantBeRead() {
        assertEquals(List.of("0 relays in orbit"), RelayReadout.lines(List.of(), 0, 0L));
        assertEquals(List.of("0 relays in orbit, and 1 row that can't be read, kept as saved"), RelayReadout.lines(List.of(), 1, 0L));
        assertEquals("1 relay in orbit, and 3 rows that can't be read, kept as saved",
                RelayReadout.lines(List.of(new CargoRelay(new UUID(0, 3), RAILGUN, CATCHER, 0L, 0L)), 3, 0L).get(0));
    }
}
