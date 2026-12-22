package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

class StationGogglesTest {
    private static List<String> keys(StationGoggles.State state) {
        List<Component> lines = new ArrayList<>();
        state.lines(lines);
        return lines.stream().map(line -> ((TranslatableContents) line.getContents()).getKey().replace("goggles.void_reclaimer.station.", "")).toList();
    }

    @Test
    void wholeNumbersPrintBareAndOthersToOneDecimal() {
        assertEquals("2", StationGoggles.times(2.0));
        assertEquals("8", StationGoggles.times(8.0));
        assertEquals("1.5", StationGoggles.times(1.5));
        assertEquals("1.3", StationGoggles.times(1.25));
        assertEquals("2", StationGoggles.times(1.96));
    }

    @Test
    void aHeartSaysItsNameItsSizeAndItsSpeed() {
        assertEquals(List.of("name", "assembled", "replicator"), keys(new StationGoggles.State("Outpost 7", true, 4, 50_000, 2.0, 8.0)));
        assertEquals(List.of("name", "not_assembled", "preview", "replicator"), keys(new StationGoggles.State("Outpost 7", false, 0, 2_000, 1.5, 8.0)));
    }

    @Test
    void noSpeedLineWithoutABonusAndNoNameLineWithoutAName() {
        assertEquals(List.of("not_assembled", "preview"), keys(new StationGoggles.State("", false, 0, 2_000, 1.0, 8.0)));
        assertEquals(List.of("not_assembled", "preview"), keys(StationGoggles.State.NONE));
    }

    @Test
    void aHeartAboardAVesselThatIsNoStationSaysSoWithTheVesselsSize() {
        // An Anchor set on a Helm's hull: built into a vessel, but not its station, so no "Assembled: N of M".
        assertEquals(List.of("name", "not_its_station", "replicator"), keys(new StationGoggles.State("Outpost 7", true, false, 12, 2_000, 2.0, 8.0)));
        assertEquals(List.of("not_its_station"), keys(new StationGoggles.State("", true, false, 12, 2_000, 1.0, 8.0)));
        assertEquals(List.of("assembled"), keys(new StationGoggles.State("", true, true, 12, 2_000, 1.0, 8.0)));
        assertEquals(List.of("not_assembled", "preview"), keys(new StationGoggles.State("", false, false, 0, 2_000, 1.0, 8.0)));
    }

    @Test
    void whatTheClientIsToldReadsBackTheSameWithItsStation() {
        StationGoggles.State state = new StationGoggles.State("Waystone 2", true, false, 4, 2_000, 1.5, 8.0);
        assertEquals(state, StationGoggles.State.read(state.save()));
        net.minecraft.nbt.CompoundTag old = new net.minecraft.nbt.CompoundTag();
        old.putBoolean("assembled", true);
        assertEquals(true, StationGoggles.State.read(old).itsStation(), "a tag without it reads as aboard its station");
    }

    @Test
    void aHeartSaysHowManyStacksItKeepsForAMissingModOnlyWhenItKeepsSome() {
        StationGoggles.State keeps = new StationGoggles.State("", true, true, 4, 2_000, 1.0, 8.0, 3);
        List<Component> lines = new ArrayList<>();
        keeps.lines(lines);
        assertEquals(List.of("assembled", "goggles.void_reclaimer.fabricator.unread"), keys(keeps));
        assertEquals(3, ((TranslatableContents) lines.get(1).getContents()).getArgs()[0]);
        assertEquals(List.of("assembled"), keys(new StationGoggles.State("", true, true, 4, 2_000, 1.0, 8.0, 0)));
        assertEquals(keeps, StationGoggles.State.read(keeps.save()));
        assertEquals(0, StationGoggles.State.read(new net.minecraft.nbt.CompoundTag()).unread(), "a tag without it keeps none");
    }

    @Test
    void whatTheClientIsToldReadsBackTheSame() {
        StationGoggles.State state = new StationGoggles.State("Waystone 2", true, 4, 2_000, 1.5, 8.0);
        assertEquals(state, StationGoggles.State.read(state.save()));
        assertEquals(1.0, StationGoggles.State.read(new net.minecraft.nbt.CompoundTag()).speed(), "a tag without a speed is no bonus");
    }
}
