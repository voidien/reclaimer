package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** The words of {@code debug section watch}: its log line and its summary. */
class SectionWatchTest {
    private static final String HEAD = "Section 12 3 -5 (blocks 192 48 -80 to 207 63 -65), in the world";

    @Test
    void aLogLineNamesTheTickThePlaceAndBothStates() {
        assertEquals("VR_SECTION_WATCH tick 1200 192,48,-80 minecraft:stone -> minecraft:air",
                SectionWatch.logLine(1200, 192, 48, -80, "minecraft:stone", "minecraft:air"));
    }

    @Test
    void theSummaryRanksTheMostChangedPositionsAndNamesTheirBlockEntities() {
        List<SectionWatch.Spot> spots = List.of(
                new SectionWatch.Spot(new BlockPos(192, 48, -80), 1, "minecraft:air", "minecraft:stone", null),
                new SectionWatch.Spot(new BlockPos(193, 48, -80), 5, "create:shaft[axis=x]", "create:shaft[axis=y]", "create:bracketed_kinetic"),
                new SectionWatch.Spot(new BlockPos(194, 48, -80), 2, "minecraft:air", "minecraft:water[level=0]", null),
                new SectionWatch.Spot(new BlockPos(195, 49, -79), 2, "minecraft:stone", "minecraft:air", null));
        assertEquals(List.of(
                "Section watch ended after 200 ticks: " + HEAD,
                "  10 sets that changed a block, at 4 distinct positions (each in the log as VR_SECTION_WATCH)",
                "  most changed:",
                "    193 48 -80: 5 sets, create:shaft[axis=x] -> create:shaft[axis=y], block entity create:bracketed_kinetic",
                "    194 48 -80: 2 sets, minecraft:air -> minecraft:water[level=0], no block entity",
                "    195 49 -79: 2 sets, minecraft:stone -> minecraft:air, no block entity"),
                SectionWatch.summary(HEAD, 200, 10, 10, spots, false));
    }

    @Test
    void aWatchThatSawNothingSaysSoAndAGoneSectionIsSaid() {
        assertEquals(List.of(
                "Section watch ended after 1 tick: " + HEAD,
                "  no block in it changed",
                "  the section was unloaded or made anew during the watch: sets in the new one were not seen"),
                SectionWatch.summary(HEAD, 1, 0, 0, List.of(), true));
    }

    @Test
    void aFullLogSaysHowManyWereLoggedAndOnePositionIsOne() {
        List<String> lines = SectionWatch.summary(HEAD, 40, 700, SectionWatch.MAX_LOGGED,
                List.of(new SectionWatch.Spot(new BlockPos(0, 0, 0), 700, "minecraft:air", "minecraft:stone", null)), false);
        assertEquals("  700 sets that changed a block, at 1 position (the first 500 in the log as VR_SECTION_WATCH)", lines.get(1));
        assertEquals("    0 0 0: 700 sets, minecraft:air -> minecraft:stone, no block entity", lines.get(3));
        assertEquals(4, lines.size());
    }
}
