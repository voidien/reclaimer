package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.station.AnchorMissed;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

/** The words of {@code debug ledger} (t1119e-ledger-debug): what it writes for a player who is here, and what it says the ledgers hold. */
class LedgerDebugTest {
    private static final UUID OWNER = UUID.fromString("00000000-0000-0000-0000-00000000000a");

    @Test
    void theMadeUpAnchorsAreMoreThanLoginTellsOneByOneSoTheCountOfTheRestIsSeenToo() {
        assertTrue(LedgerDebug.MADE_UP > AnchorMissed.SHOWN);
        assertEquals(LedgerDebug.MADE_UP, LedgerDebug.madeUp(Level.OVERWORLD).size());
    }

    @Test
    void theMadeUpAnchorsAreOfEveryKindEachInItsOwnPlaceInTheGivenWorld() {
        List<AnchorMissed.Line> lines = LedgerDebug.madeUp(Level.NETHER);
        assertEquals(2, lines.stream().filter(AnchorMissed.Line::ranOut).count(), "two ran out");
        assertEquals(2, lines.stream().filter(line -> !line.ranOut() && !line.losing()).count(), "two ran low");
        assertEquals(1, lines.stream().filter(line -> !line.ranOut() && line.losing()).count(), "one was losing to a black hole's pull");
        assertTrue(lines.stream().filter(line -> !line.ranOut()).allMatch(line -> line.percent() > 0 && line.percent() < 100), "a low one has a charge left");
        assertTrue(lines.stream().filter(AnchorMissed.Line::ranOut).allMatch(line -> line.percent() == 0), "one that ran out has none");
        assertEquals(lines.size(), new HashSet<>(lines.stream().map(AnchorMissed.Line::at).toList()).size(), "no two share a place, or the ledger would merge them");
        assertTrue(lines.stream().allMatch(line -> line.at().dimension().equals(Level.NETHER)));
        assertEquals(lines.size(), new HashSet<>(lines.stream().map(AnchorMissed.Line::station).toList()).size(), "each has a name of its own");
    }

    @Test
    void theLedgerKeepsAllTheMadeUpAnchorsAndAClearTakesThemAllBack() {
        AnchorMissed ledger = AnchorMissed.EMPTY;
        for (AnchorMissed.Line line : LedgerDebug.madeUp(Level.OVERWORLD)) {
            ledger = ledger.plus(OWNER, line);
        }
        assertEquals(LedgerDebug.MADE_UP, ledger.of(OWNER).size());
        assertEquals(List.of(), ledger.without(OWNER).of(OWNER));
    }

    @Test
    void whatLoginTellsIsCountedTheWayTheToastsAre() {
        assertEquals("nothing", LedgerDebug.told(List.of()));
        List<AnchorMissed.Line> made = LedgerDebug.madeUp(Level.OVERWORLD);
        assertEquals("1 toast for the first Anchors", LedgerDebug.told(made.subList(0, 1)));
        assertEquals("3 toasts for the first Anchors", LedgerDebug.told(made.subList(0, 3)));
        assertEquals("3 toasts for the first Anchors and one for the other 2", LedgerDebug.told(made));
    }

    @Test
    void anAnchorIsDescribedByItsStationAndWhatHappened() {
        List<AnchorMissed.Line> made = LedgerDebug.madeUp(Level.OVERWORLD);
        assertEquals("Debug Anchor A: ran out", LedgerDebug.describe(made.get(0)));
        assertEquals("Debug Anchor B: ran low, at 12%", LedgerDebug.describe(made.get(1)));
        assertEquals("Debug Anchor E: losing to a black hole's pull, at 18%", LedgerDebug.describe(made.get(4)));
    }

    @Test
    void aPlaceIsDescribedByItsWorldAndBlock() {
        assertEquals("minecraft:the_nether 1 -2 3", LedgerDebug.describe(GlobalPos.of(Level.NETHER, new BlockPos(1, -2, 3))));
    }

    @Test
    void anEmptyLedgerSaysSoForBothAndAFullOneListsEachLine() {
        List<String> empty = LedgerDebug.readout("Dev", List.of(), List.of(), java.util.Optional.empty(), false);
        assertEquals(4, empty.size(), empty.toString());
        assertEquals("Vessel left aboard: none", empty.get(3));
        assertTrue(empty.get(1).endsWith("Station Anchors missed: 0"), empty.get(1));
        assertTrue(empty.get(2).endsWith("Backup Cores gone: 0"), empty.get(2));
        assertTrue(empty.get(0).contains("Dev"));

        GlobalPos place = GlobalPos.of(Level.OVERWORLD, new BlockPos(5, 6, 7));
        List<String> full = LedgerDebug.readout("Dev", LedgerDebug.madeUp(Level.OVERWORLD), List.of(place), java.util.Optional.empty(), false);
        assertEquals(4 + LedgerDebug.MADE_UP + 1, full.size(), full.toString());
        assertTrue(full.get(1).contains("Station Anchors missed: " + LedgerDebug.MADE_UP + ", told at login as 3 toasts"), full.get(1));
        assertTrue(full.get(2).startsWith("  Debug Anchor A: ran out"), full.get(2));
        assertTrue(full.get(2 + LedgerDebug.MADE_UP).startsWith("Backup Cores gone: 1, taken off the list at login"), full.get(2 + LedgerDebug.MADE_UP));
        assertEquals("  minecraft:overworld 5 6 7", full.get(full.size() - 2));
        assertFalse(empty.get(2).contains("login"), "an empty ledger says nothing is told");
    }

    @Test
    void aCrewLineSaysItsVesselAndWhatTookIt() {
        UUID vessel = LedgerDebug.MADE_UP_VESSEL;
        var lost = new com.voidreclaimer.blackhole.CrewAway.Lost(new net.minecraft.world.phys.Vec3(100.4, 80, -20.6),
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("void_reclaimer", "black_hole"), 16, 400, 77);
        var line = new com.voidreclaimer.blackhole.CrewAway.Aboard(Level.OVERWORLD, vessel, java.util.Optional.of(LedgerDebug.MADE_UP_VESSEL_NAME), 50,
                java.util.Optional.of(lost));
        String said = LedgerDebug.describe(line);
        assertTrue(said.contains("\"Debug vessel\" (" + vessel + ")"), said);
        assertTrue(said.contains("logged out at game time 50"), said);
        assertTrue(said.contains("taken by the void_reclaimer:black_hole at 100 80 -21 at game time 77"), said);
        String kept = LedgerDebug.describe(new com.voidreclaimer.blackhole.CrewAway.Aboard(Level.OVERWORLD, vessel, java.util.Optional.empty(), 50,
                java.util.Optional.empty()));
        assertTrue(kept.startsWith("aboard " + vessel + " in minecraft:overworld") && kept.endsWith("; not lost"), kept);
        List<String> none = LedgerDebug.readout("Ann", List.of(), List.of(), java.util.Optional.empty(), false);
        assertTrue(none.contains("Vessel left aboard: none"), none.toString());
        List<String> armed = LedgerDebug.readout("Ann", List.of(), List.of(), java.util.Optional.of(line), true);
        assertTrue(armed.stream().anyMatch(text -> text.startsWith("Vessel left aboard: aboard") && text.endsWith("(armed: back, the vessel not loaded yet)")),
                armed.toString());
    }
}
