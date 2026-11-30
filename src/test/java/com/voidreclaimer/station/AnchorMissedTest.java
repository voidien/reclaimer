package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import com.voidreclaimer.network.NoticePayload;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

/** What a Station Anchor's owner is told at login of what happened while they were away (n1118g-anchor-offline), as pure data. */
class AnchorMissedTest {
    private static final UUID OWNER = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID OTHER = UUID.fromString("00000000-0000-0000-0000-00000000000b");

    private static AnchorMissed.Line line(int x, boolean ranOut, int percent) {
        return new AnchorMissed.Line(GlobalPos.of(Level.OVERWORLD, new BlockPos(x, 64, 0)), "Outpost " + x, ranOut, percent);
    }

    @Test
    void anAnchorHasOneLineAndItsLaterLineTakesTheEarlierOnesPlace() {
        AnchorMissed ledger = AnchorMissed.EMPTY.plus(OWNER, line(1, false, 20)).plus(OWNER, line(2, false, 20)).plus(OWNER, line(1, true, 0));
        assertEquals(List.of(line(1, true, 0), line(2, false, 20)), ledger.of(OWNER));
        assertEquals(List.of(), ledger.of(OTHER));
    }

    @Test
    void anAnchorSableMovedTakesItsLineAlongInItsPlace() {
        GlobalPos there = GlobalPos.of(Level.OVERWORLD, new BlockPos(9, 70, 9));
        AnchorMissed ledger = AnchorMissed.EMPTY.plus(OWNER, line(1, false, 20)).plus(OWNER, line(2, true, 0)).plus(OTHER, line(1, false, 5));
        AnchorMissed moved = ledger.moved(OWNER, line(1, false, 20).at(), there);
        assertEquals(List.of(line(1, false, 20).at(there), line(2, true, 0)), moved.of(OWNER));
        assertEquals(List.of(line(1, false, 5)), moved.of(OTHER));
        assertSame(ledger, ledger.moved(OWNER, line(3, false, 20).at(), there));
        assertSame(ledger, ledger.moved(OWNER, line(1, false, 20).at(), line(1, false, 20).at()));
    }

    @Test
    void aMovedLineOntoAnotherKeepsTheOneThatSaysMore() {
        AnchorMissed ledger = AnchorMissed.EMPTY.plus(OWNER, line(1, false, 20)).plus(OWNER, line(2, true, 0));
        assertEquals(List.of(line(2, true, 0)), ledger.moved(OWNER, line(1, false, 20).at(), line(2, true, 0).at()).of(OWNER));
        assertEquals(List.of(line(1, true, 0).at(line(2, false, 0).at())),
                AnchorMissed.EMPTY.plus(OWNER, line(1, true, 0)).plus(OWNER, line(2, false, 20)).moved(OWNER, line(1, true, 0).at(), line(2, false, 0).at()).of(OWNER));
    }

    @Test
    void anAnchorThatRanOutDoesNotBecomeLowAgain() {
        AnchorMissed ran = AnchorMissed.EMPTY.plus(OWNER, line(1, true, 0));
        assertSame(ran, ran.plus(OWNER, line(1, false, 9)));
    }

    @Test
    void anAnchorTakesItsLineBackAndAnEmptyOwnerLeavesNothing() {
        AnchorMissed ledger = AnchorMissed.EMPTY.plus(OWNER, line(1, false, 20)).plus(OWNER, line(2, true, 0)).plus(OTHER, line(1, false, 20));
        assertEquals(List.of(line(2, true, 0)), ledger.without(OWNER, line(1, false, 0).at()).of(OWNER));
        assertEquals(List.of(line(1, false, 20)), ledger.without(OWNER, line(1, false, 0).at()).of(OTHER));
        AnchorMissed none = ledger.without(OWNER, line(1, false, 0).at()).without(OWNER, line(2, false, 0).at());
        assertTrue(none.missed().get(OWNER) == null, "an owner with no lines is not listed");
        assertSame(ledger, ledger.without(OWNER, line(3, false, 0).at()));
        assertEquals(List.of(), ledger.without(OWNER).of(OWNER));
        assertEquals(1, ledger.without(OWNER).of(OTHER).size());
    }

    @Test
    void theLedgerIsSavedAndReadBack() {
        AnchorMissed ledger = AnchorMissed.EMPTY.plus(OWNER, line(1, false, 20)).plus(OWNER, line(2, true, 0)).plus(OTHER, line(3, false, 7));
        var json = AnchorMissed.CODEC.encodeStart(JsonOps.INSTANCE, ledger).getOrThrow();
        AnchorMissed read = AnchorMissed.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(ledger, read);
    }

    @Test
    void theOwnerHearsTheAnchorsThatRanOutFirstAndTheRestAreCounted() {
        List<AnchorMissed.Line> lines = List.of(line(1, false, 20), line(2, false, 10), line(3, true, 0), line(4, false, 5), line(5, true, 0));
        List<NoticePayload> told = AnchorMissed.notices(lines);
        assertEquals(AnchorMissed.SHOWN + 1, told.size());
        assertEquals(List.of("empty_away", "empty_away", "low_away", "more_away"), told.stream().map(AnchorMissedTest::ending).toList());
        assertEquals(2, ((TranslatableContents) told.get(AnchorMissed.SHOWN).body().getContents()).getArgs()[0]);
        assertEquals("Outpost 3", told.get(0).title().getString());
        assertEquals("Outpost 5", told.get(1).title().getString());
    }

    @Test
    void fewAnchorsAreToldOneByOneWithNoCount() {
        assertEquals(List.of("low_away"), AnchorMissed.notices(List.of(line(1, false, 20))).stream().map(AnchorMissedTest::ending).toList());
        assertEquals(List.of(), AnchorMissed.notices(List.of()));
        assertEquals(20, ((TranslatableContents) AnchorMissed.notice(line(1, false, 20)).body().getContents()).getArgs()[0]);
        assertTrue(AnchorMissed.notice(line(1, true, 0)).warning());
    }

    /**
     * The ledger is an attachment on the overworld: one that fails to read comes back empty and the next save writes it over, so an
     * owner who is not a UUID or a line with a wrong field costs that entry alone. Read through NBT, as the game saves it.
     */
    @Test
    void oneBadEntryCostsThatEntryAndNotTheLedger() {
        AnchorMissed good = AnchorMissed.EMPTY.plus(OWNER, line(1, false, 20)).plus(OTHER, line(3, false, 7)).plus(OTHER, line(4, true, 0));
        CompoundTag nbt = (CompoundTag) AnchorMissed.CODEC.encodeStart(NbtOps.INSTANCE, good).getOrThrow();
        nbt.put("not-a-uuid", nbt.get(OWNER.toString()).copy());
        CompoundTag wrongField = nbt.getList(OTHER.toString(), Tag.TAG_COMPOUND).getCompound(0).copy();
        wrongField.putString("percent", "a lot");
        nbt.getList(OTHER.toString(), Tag.TAG_COMPOUND).add(wrongField);
        assertEquals(good, AnchorMissed.CODEC.parse(NbtOps.INSTANCE, nbt).getOrThrow());
    }

    private static String ending(NoticePayload notice) {
        String key = ((TranslatableContents) notice.body().getContents()).getKey();
        return key.substring(key.lastIndexOf('.') + 1);
    }

    private static AnchorMissed.Line losing(int x) {
        return new AnchorMissed.Line(GlobalPos.of(Level.OVERWORLD, new BlockPos(x, 64, 0)), "Outpost " + x, false, 3, true);
    }

    /** A hold losing to a black hole's pull says more than a low reserve and less than one that ran out (black holes Phase 5). */
    @Test
    void anAnchorLosingToAPullRanksBetweenLowAndRanOut() {
        AnchorMissed lost = AnchorMissed.EMPTY.plus(OWNER, losing(1));
        assertSame(lost, lost.plus(OWNER, line(1, false, 9)), "a low line took the place of one losing to a pull");
        assertEquals(List.of(line(1, true, 0)), lost.plus(OWNER, line(1, true, 0)).of(OWNER), "running out did not take the place of losing");
        AnchorMissed three = AnchorMissed.EMPTY.plus(OWNER, line(1, false, 20)).plus(OWNER, losing(2)).plus(OWNER, line(3, true, 0));
        List<NoticePayload> told = AnchorMissed.notices(three.of(OWNER));
        assertEquals(List.of("toast.void_reclaimer.station_anchor.empty_away", "toast.void_reclaimer.station_anchor.losing_away",
                "toast.void_reclaimer.station_anchor.low_away"), told.stream().map(one -> ((TranslatableContents) one.body().getContents()).getKey()).toList(),
                "the owner is not told ran out, then losing, then low");
    }

    /** A line saved before the losing flag reads as not losing, and one losing is saved and read back. */
    @Test
    void aLineSavedBeforeLosingReadsAsNotLosing() {
        CompoundTag old = new CompoundTag();
        old.put("at", GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, GlobalPos.of(Level.OVERWORLD, new BlockPos(1, 64, 0))).getOrThrow());
        old.putString("station", "Outpost 1");
        old.putBoolean("ran_out", false);
        old.putInt("percent", 20);
        assertEquals(line(1, false, 20), AnchorMissed.Line.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow());
        Tag saved = AnchorMissed.Line.CODEC.encodeStart(NbtOps.INSTANCE, losing(2)).getOrThrow();
        assertEquals(losing(2), AnchorMissed.Line.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow());
    }
}
