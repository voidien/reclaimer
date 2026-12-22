package com.voidreclaimer.earth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class FormerShipsTest {
    private static final BlockPos CHEST = new BlockPos(20_000_003, 65, 20_000_007);
    private static final Relaid OUT = new Relaid(new BlockPos(20_000_000, 64, 20_000_000), new BlockPos(500, 70, 900), 1);
    private static final Relaid BACK = new Relaid(new BlockPos(500, 70, 900), new BlockPos(20_004_096, 64, 20_000_000), 3);

    private static UUID id(int n) {
        return new UUID(0x7E57L, n);
    }

    @Test
    void aShipThatWentAndCameBackKnowsBothShipsItWas() {
        CompoundTag data = new CompoundTag();
        data.putBoolean("other", true);
        FormerShips.crossed(data, id(1), id(2), OUT);
        FormerShips.crossed(data, id(2), id(3), BACK);
        assertEquals(BACK.block(OUT.block(CHEST)), FormerShips.laid(data, id(3), id(1)).orElseThrow().block(CHEST), "the chest as the first ship had it");
        assertEquals(BACK.block(OUT.block(CHEST)), FormerShips.laid(data, id(3), id(2)).orElseThrow().block(OUT.block(CHEST)), "the chest as the second had it");
        assertEquals(Optional.empty(), FormerShips.laid(data, id(3), id(4)), "a ship it never was");
        assertTrue(data.getBoolean("other"), "what else the ship keeps is gone");
        assertEquals(Optional.empty(), FormerShips.laid(null, id(3), id(1)), "a ship with no data");
    }

    @Test
    void theOldestIdsAreForgottenFirst() {
        CompoundTag data = new CompoundTag();
        for (int n = 0; n < FormerShips.MOST + 3; n++) {
            FormerShips.crossed(data, id(n), id(n + 1), OUT);
        }
        assertEquals(Optional.empty(), FormerShips.laid(data, id(FormerShips.MOST + 3), id(2)), "more ids are kept than MOST");
        assertTrue(FormerShips.laid(data, id(FormerShips.MOST + 3), id(3)).isPresent(), "one within MOST is gone");
        assertEquals(OUT, FormerShips.laid(data, id(FormerShips.MOST + 3), id(FormerShips.MOST + 2)).orElseThrow(), "the newest");
    }

    /** A Docking Clamp hands the ship's own data to the new ship it lets go, whose blocks lie elsewhere. */
    @Test
    void aShipLaidDownAgainSinceKnowsNothingOfWhatItWas() {
        CompoundTag data = new CompoundTag();
        FormerShips.crossed(data, id(1), id(2), OUT);
        assertTrue(FormerShips.laid(data, id(2), id(1)).isPresent(), "the ship that crossed");
        assertEquals(Optional.empty(), FormerShips.laid(data, id(5), id(1)), "the ship the clamp let go");
        FormerShips.crossed(data, id(5), id(6), BACK);
        assertEquals(BACK, FormerShips.laid(data, id(6), id(5)).orElseThrow(), "across again, the ship the clamp let go");
        assertEquals(Optional.empty(), FormerShips.laid(data, id(6), id(1)), "across again, the ship from before the dock");
    }
}
