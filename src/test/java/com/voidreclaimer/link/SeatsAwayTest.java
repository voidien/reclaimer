package com.voidreclaimer.link;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.Test;

/** The Uplink Seats players were linked from as they logged out, and the black hole's mark on them (wake-clear-of-holes), as pure data. */
class SeatsAwayTest {
    private static final UUID ANN = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID BOB = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final UUID SEAT = UUID.fromString("00000000-0000-0000-0000-0000000000c1");
    private static final UUID OTHER_SEAT = UUID.fromString("00000000-0000-0000-0000-0000000000c2");
    private static final UUID VESSEL = UUID.fromString("00000000-0000-0000-0000-0000000000d1");
    private static final UUID OTHER_VESSEL = UUID.fromString("00000000-0000-0000-0000-0000000000d2");

    private static SeatsAway.Line seat(UUID seat) {
        return new SeatsAway.Line(seat, Optional.empty(), 0L);
    }

    /** A body left aboard {@code vessel} through {@code player}'s own Uplink: the link's seat is the player's own id. */
    private static SeatsAway.Line aboard(UUID player, UUID vessel) {
        return new SeatsAway.Line(player, Optional.of(vessel), 0L);
    }

    @Test
    void aLogoutFromASeatThatStandsWritesItAndNoSeatOrALostOneWritesNothing() {
        assertEquals(Optional.of(seat(SEAT)), SeatsAway.atLogout(Optional.of(SEAT), 0L, Optional.empty()));
        assertEquals(Optional.of(aboard(ANN, VESSEL)), SeatsAway.atLogout(Optional.of(ANN), 0L, Optional.of(VESSEL)));
        assertEquals(Optional.empty(), SeatsAway.atLogout(Optional.empty(), 0L, Optional.empty()));
        assertEquals(Optional.empty(), SeatsAway.atLogout(Optional.of(SEAT), 500L, Optional.empty()), "a seat lost already is not written");
    }

    @Test
    void theEdgeMarksTheLinesOfTheSeatsAboardAndOfBodiesLeftAboardAndNoOthers() {
        SeatsAway ledger = SeatsAway.EMPTY.with(ANN, seat(SEAT)).with(BOB, aboard(BOB, VESSEL))
                .with(UUID.randomUUID(), seat(OTHER_SEAT));
        SeatsAway after = ledger.lost(List.of(SEAT), VESSEL, 1200L);
        assertEquals(1200L, after.of(ANN).orElseThrow().lostAt());
        assertEquals(1200L, after.of(BOB).orElseThrow().lostAt());
        assertEquals(2, after.away().values().stream().filter(SeatsAway.Line::lost).count(), "a seat not aboard was marked");
        assertSame(ledger, ledger.lost(List.of(UUID.randomUUID()), OTHER_VESSEL, 1200L),
                "a vessel with none of the seats aboard changed the ledger");
    }

    @Test
    void aLineLostAlreadyKeepsItsFirstTimeAndATakeAtTickZeroIsNotNotLost() {
        SeatsAway first = SeatsAway.EMPTY.with(ANN, seat(SEAT)).lost(List.of(SEAT), VESSEL, 100L);
        assertSame(first, first.lost(List.of(SEAT), VESSEL, 900L));
        assertEquals(1L, SeatsAway.EMPTY.with(ANN, seat(SEAT)).lost(List.of(SEAT), VESSEL, 0L).of(ANN).orElseThrow().lostAt());
    }

    @Test
    void aLoginMarksTheLinkOnlyForALostLineOfTheSameSeatThatStillSaysItStands() {
        SeatsAway.Line lost = new SeatsAway.Line(SEAT, Optional.empty(), 700L);
        assertEquals(700L, SeatsAway.seatEndAtLogin(lost, Optional.of(SEAT), 0L, 500L));
        assertEquals(0L, SeatsAway.seatEndAtLogin(seat(SEAT), Optional.of(SEAT), 0L, 500L), "a line not lost marked the link");
        assertEquals(0L, SeatsAway.seatEndAtLogin(lost, Optional.of(OTHER_SEAT), 0L, 500L), "a link from another seat was marked");
        assertEquals(0L, SeatsAway.seatEndAtLogin(lost, Optional.empty(), 0L, 500L), "a link with no seat was marked");
        assertEquals(0L, SeatsAway.seatEndAtLogin(lost, Optional.of(SEAT), 300L, 500L), "a seat lost already was marked again");
        assertEquals(700L, SeatsAway.seatEndAtLogin(lost, Optional.of(SEAT), 0L, 700L), "a link begun at the take's tick was not marked");
        assertEquals(0L, SeatsAway.seatEndAtLogin(lost, Optional.of(SEAT), 0L, 701L),
                "a link begun after the take (own Uplink, a stale line kept by a crash) was marked lost");
    }

    /**
     * A seat broken while its player is away marks only that seat's lines (lost-seat-at-login-2), keeping a first time; a seat found standing
     * again (a ship only moved it) takes the mark back off. Neither touches a body left aboard through its own Uplink, whose seat id is the
     * player's.
     */
    @Test
    void aSeatThatGoesMarksItsLinesAndASeatFoundStandingTakesTheMarkOff() {
        SeatsAway ledger = SeatsAway.EMPTY.with(ANN, seat(SEAT)).with(BOB, aboard(BOB, VESSEL)).with(UUID.randomUUID(), seat(OTHER_SEAT));
        SeatsAway gone = ledger.lostSeat(SEAT, 900L);
        assertEquals(900L, gone.of(ANN).orElseThrow().lostAt());
        assertEquals(1, gone.away().values().stream().filter(SeatsAway.Line::lost).count(), "another seat's line was marked");
        assertSame(ledger, ledger.lostSeat(BOB, 900L), "a seat block's id matched a body left aboard through its own Uplink");
        assertSame(gone, gone.lostSeat(SEAT, 1500L), "a second going moved the first time");
        assertEquals(ledger, gone.found(SEAT), "a seat found standing kept its mark");
        assertSame(gone, gone.found(OTHER_SEAT), "another seat found standing changed the ledger");
        SeatsAway taken = ledger.lost(List.of(), VESSEL, 400L);
        assertSame(taken, taken.found(BOB), "a seat found standing took the mark off a body left aboard a vessel the edge took");
    }

    @Test
    void withAndWithoutChangeOnlyWhatTheyMust() {
        SeatsAway ledger = SeatsAway.EMPTY.with(ANN, seat(SEAT));
        assertSame(ledger, ledger.with(ANN, seat(SEAT)));
        assertSame(SeatsAway.EMPTY, SeatsAway.EMPTY.without(ANN));
        assertTrue(ledger.without(ANN).away().isEmpty());
    }

    /**
     * The ledger is an attachment on the overworld: one that fails to read comes back empty and the next save writes it over, so a player
     * who is not a UUID or a line that is not a line costs that entry alone. A save with no time reads as not lost. Read through NBT.
     */
    @Test
    void theLedgerIsSavedAndReadBackAndOneBadEntryCostsThatEntry() {
        SeatsAway good = SeatsAway.EMPTY.with(ANN, seat(SEAT)).with(BOB, aboard(BOB, VESSEL)).lost(List.of(), VESSEL, 40L);
        CompoundTag nbt = (CompoundTag) SeatsAway.CODEC.encodeStart(NbtOps.INSTANCE, good).getOrThrow();
        assertEquals(good, SeatsAway.CODEC.parse(NbtOps.INSTANCE, nbt).getOrThrow());
        nbt.put("not-a-uuid", nbt.get(ANN.toString()).copy());
        nbt.put(UUID.randomUUID().toString(), new CompoundTag());
        assertEquals(good, SeatsAway.CODEC.parse(NbtOps.INSTANCE, nbt).getOrThrow());
        CompoundTag bare = new CompoundTag();
        CompoundTag line = new CompoundTag();
        line.putString("seat", SEAT.toString());
        bare.put(ANN.toString(), line);
        assertEquals(seat(SEAT), SeatsAway.CODEC.parse(NbtOps.INSTANCE, bare).getOrThrow().of(ANN).orElseThrow());
    }
}
