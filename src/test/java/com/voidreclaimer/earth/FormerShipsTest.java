package com.voidreclaimer.earth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.helper.HelperLinks;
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

    /** From the freighter's plot into the station's, and out of it into the plot of the ship it is after. */
    private static final Relaid IN = new Relaid(new BlockPos(500, 70, 900), new BlockPos(21_000_010, 66, 20_000_000), 1);
    private static final Relaid LET_GO = new Relaid(new BlockPos(21_000_010, 66, 20_000_000), new BlockPos(22_000_000, 64, 20_000_000), 0);
    private static final BlockPos CLAMP = new BlockPos(21_000_009, 66, 20_000_000);

    @Test
    void aDockedShipIsKnownByItsStationAndLetGoItKnowsWhatItWas() {
        CompoundTag its = new CompoundTag();
        its.putBoolean("other", true);
        FormerShips.crossed(its, id(1), id(2), OUT);
        CompoundTag station = new CompoundTag();
        FormerShips.docked(station, id(10), CLAMP, id(2), its, IN);
        assertEquals(IN, FormerShips.berthed(station, id(10), id(2)).orElseThrow(), "how the docked ship lies in the station");
        assertEquals(IN.block(OUT.block(CHEST)), FormerShips.berthed(station, id(10), id(1)).orElseThrow().block(CHEST), "what it was before it crossed");
        assertEquals(Optional.empty(), FormerShips.laid(station, id(10), id(2)), "the station was never that ship");
        BlockPos chest = OUT.block(CHEST);
        assertEquals(new HelperLinks.Berth(id(2), chest), FormerShips.berth(station, id(10), IN.block(chest), (clamp, pos) -> clamp.equals(CLAMP)), "the chest's berth");
        assertEquals(null, FormerShips.berth(station, id(10), IN.block(chest), (clamp, pos) -> false), "a block the clamp does not hold is the station's own");
        assertEquals(null, FormerShips.berth(station, id(11), IN.block(chest), (clamp, pos) -> true), "read at another ship");

        CompoundTag free = FormerShips.undocked(station, id(10), CLAMP, id(3), its, pos -> false, LET_GO);
        assertEquals(LET_GO.block(IN.block(chest)), FormerShips.laid(free, id(3), id(2)).orElseThrow().block(chest), "the ship it docked as");
        assertEquals(LET_GO.block(IN.block(OUT.block(CHEST))), FormerShips.laid(free, id(3), id(1)).orElseThrow().block(CHEST), "the ship it was before it crossed");
        assertTrue(free.getBoolean("other"), "what else the ship keeps is gone");
        assertEquals(Optional.empty(), FormerShips.berthed(station, id(10), id(2)), "the station still has it");
    }

    @Test
    void aShipThatDocksTakesTheOneItsOwnClampHoldsAlongAndBack() {
        BlockPos own = new BlockPos(503, 71, 901);
        CompoundTag freighter = new CompoundTag();
        FormerShips.docked(freighter, id(2), own, id(1), new CompoundTag(), OUT);
        CompoundTag station = new CompoundTag();
        FormerShips.docked(station, id(10), CLAMP, id(2), freighter, IN);
        BlockPos chest = IN.block(OUT.block(CHEST));
        assertEquals(chest, FormerShips.berthed(station, id(10), id(1)).orElseThrow().block(CHEST), "the shuttle's chest in the station");
        assertEquals(id(1), FormerShips.berth(station, id(10), chest, (clamp, pos) -> clamp.equals(IN.block(own))).vessel(), "the shuttle's clamp");

        // The shuttle leaves from there, and the station keeps the freighter.
        CompoundTag before = station.copy();
        CompoundTag shuttle = FormerShips.undocked(station, id(10), IN.block(own), id(4), new CompoundTag(), pos -> false, LET_GO);
        assertEquals(LET_GO.block(chest), FormerShips.laid(shuttle, id(4), id(1)).orElseThrow().block(CHEST), "the shuttle let go");
        assertTrue(FormerShips.berthed(station, id(10), id(2)).isPresent() && FormerShips.berthed(station, id(10), id(1)).isEmpty(), "what the station holds after");

        // Or the freighter leaves with it.
        CompoundTag free = FormerShips.undocked(before, id(10), CLAMP, id(3), freighter, IN.block(own)::equals, LET_GO);
        assertEquals(LET_GO.block(chest), FormerShips.berthed(free, id(3), id(1)).orElseThrow().block(CHEST), "the shuttle aboard the freighter let go");
        assertEquals(id(1), FormerShips.berth(free, id(3), LET_GO.block(chest), (clamp, pos) -> clamp.equals(LET_GO.block(IN.block(own)))).vessel(), "by its clamp's new place");
        assertTrue(FormerShips.berthed(before, id(10), id(1)).isEmpty() && FormerShips.berthed(before, id(10), id(2)).isEmpty(), "the station holds nothing");
    }

    @Test
    void aStationThatSaysNothingOfAShipLeavesItNothingOfWhatItWas() {
        CompoundTag its = new CompoundTag();
        FormerShips.crossed(its, id(1), id(2), OUT);
        CompoundTag free = FormerShips.undocked(new CompoundTag(), null, CLAMP, id(3), its, pos -> true, LET_GO);
        assertTrue(free.isEmpty(), "a ship let go by no station still tells of a ship laid elsewhere: " + free);
        assertTrue(FormerShips.laid(its, id(2), id(1)).isPresent(), "what the clamp keeps was changed");
    }

    /** Docked by a version that wrote nothing down, the freighter is let go: the shuttle its own clamp took in since goes along with it. */
    @Test
    void whatAShipTheStationSaysNothingOfHoldsGoesAlongWithIt() {
        BlockPos own = IN.block(new BlockPos(503, 71, 901));
        CompoundTag station = new CompoundTag();
        FormerShips.docked(station, id(10), own, id(1), new CompoundTag(), OUT);
        CompoundTag free = FormerShips.undocked(station, id(10), CLAMP, id(3), new CompoundTag(), own::equals, LET_GO);
        assertEquals(LET_GO.block(OUT.block(CHEST)), FormerShips.berthed(free, id(3), id(1)).orElseThrow().block(CHEST), "the shuttle aboard the freighter let go");
        assertTrue(FormerShips.berthed(station, id(10), id(1)).isEmpty(), "the station still has it");
        assertEquals(Optional.empty(), FormerShips.laid(free, id(3), id(2)), "it knows a ship it was");
    }

    @Test
    void aClampWhoseShipWasMinedAwayIsForgottenAlone() {
        CompoundTag station = new CompoundTag();
        FormerShips.docked(station, id(10), CLAMP, id(2), new CompoundTag(), IN);
        FormerShips.docked(station, id(10), CLAMP.above(5), id(5), new CompoundTag(), OUT);
        assertTrue(FormerShips.lost(station, id(10), CLAMP), "nothing was forgotten");
        assertTrue(FormerShips.berthed(station, id(10), id(2)).isEmpty() && FormerShips.berthed(station, id(10), id(5)).isPresent(), "what the station holds after");
        assertFalse(FormerShips.lost(station, id(10), CLAMP), "forgotten twice");
    }

    @Test
    void aSecondClampsShipAndTheStationsOwnPastStay() {
        CompoundTag station = new CompoundTag();
        FormerShips.crossed(station, id(9), id(10), BACK);
        FormerShips.docked(station, id(10), CLAMP, id(2), new CompoundTag(), IN);
        FormerShips.docked(station, id(10), CLAMP.above(5), id(5), new CompoundTag(), OUT);
        assertTrue(FormerShips.laid(station, id(10), id(9)).isPresent(), "the station forgot what it was");
        FormerShips.undocked(station, id(10), CLAMP, id(3), new CompoundTag(), pos -> false, LET_GO);
        assertTrue(FormerShips.berthed(station, id(10), id(5)).isPresent(), "the other clamp's ship is forgotten");
        assertTrue(FormerShips.laid(station, id(10), id(9)).isPresent(), "letting go, the station forgot what it was");
    }
}
