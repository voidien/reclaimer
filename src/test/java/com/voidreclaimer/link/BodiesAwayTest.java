package com.voidreclaimer.link;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Where absent players' parked bodies are written down ({@link BodiesAway}), and what a login does with it. */
class BodiesAwayTest {
    private static final UUID GUEST = new UUID(1L, 1L);
    private static final UUID OTHER = new UUID(1L, 2L);
    private static final UUID SHELL = new UUID(2L, 1L);
    private static final UUID SECOND = new UUID(2L, 2L);
    private static final ResourceKey<Level> ELSEWHERE = ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("gone_mod", "far"));

    private static LinkState.Place at(double x) {
        return new LinkState.Place(Level.OVERWORLD, new Vec3(x, 64.0, 0.0), 10f, 20f);
    }

    private static BodiesAway.Spot spot(long epoch, double x) {
        return new BodiesAway.Spot(epoch, at(x));
    }

    private static LinkState left(long epoch, double x) {
        return LinkState.NONE.withOutbox(new LinkState.Outbox(SHELL, epoch, new CompoundTag(), at(x), true))
                .withKnown(new LinkState.KnownShell(SHELL, epoch, at(x), false, false).withRelays(true));
    }

    @Test
    void theLedgerIsReadBackAndABadLineCostsItselfAlone() {
        BodiesAway ledger = BodiesAway.EMPTY.with(GUEST, SHELL, spot(3L, 8.0)).with(GUEST, SECOND, spot(1L, 9.0))
                .with(OTHER, SECOND, new BodiesAway.Spot(2L, new LinkState.Place(ELSEWHERE, Vec3.ZERO, 0f, 0f)));
        CompoundTag saved = (CompoundTag) BodiesAway.CODEC.encodeStart(NbtOps.INSTANCE, ledger).getOrThrow();
        assertEquals(ledger, BodiesAway.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow());
        saved.getCompound(GUEST.toString()).put(SHELL.toString(), StringTag.valueOf("not a place"));
        BodiesAway back = BodiesAway.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        assertEquals(Map.of(SECOND, spot(1L, 9.0)), back.of(GUEST));
        assertEquals(ledger.of(OTHER), back.of(OTHER));
    }

    @Test
    void aLineIsWrittenOverByTheSameCopyOrANewerOneOnly() {
        BodiesAway ledger = BodiesAway.EMPTY.with(GUEST, SHELL, spot(3L, 8.0));
        assertSame(ledger, ledger.with(GUEST, SHELL, spot(3L, 8.0)));
        assertSame(ledger, ledger.with(GUEST, SHELL, spot(2L, 90.0)), "an old copy a crash left wrote over the newer one's place");
        assertEquals(spot(3L, 90.0), ledger.with(GUEST, SHELL, spot(3L, 90.0)).of(GUEST).get(SHELL));
        assertEquals(spot(4L, 90.0), ledger.with(GUEST, SHELL, spot(4L, 90.0)).of(GUEST).get(SHELL));
        assertEquals(BodiesAway.EMPTY, ledger.without(GUEST));
        assertSame(ledger, ledger.without(OTHER));
    }

    /** The once-a-second look writes only what a login's look could miss: another chunk, another level, or a newer copy. */
    @Test
    void aLineIsBehindOnceItsBodyLeavesTheChunk() {
        assertFalse(spot(3L, 1.0).behind(spot(3L, 15.0)), "a step inside the chunk");
        assertTrue(spot(3L, 1.0).behind(spot(3L, 17.0)), "the next chunk");
        assertTrue(spot(3L, 1.0).behind(new BodiesAway.Spot(3L, new LinkState.Place(ELSEWHERE, at(1.0).position(), 0f, 0f))), "another level");
        assertTrue(spot(3L, 1.0).behind(spot(4L, 1.0)), "a newer copy in the same place");
        assertFalse(spot(3L, 1.0).behind(spot(2L, 90.0)), "an older copy");
    }

    @Test
    void theOutboxAndTheRowGoToWhereTheBodyWasSeen() {
        LinkState after = BodiesAway.placed(left(3L, 8.0), SHELL, spot(3L, 900.0));
        LinkState.Outbox outbox = after.outbox(SHELL).orElseThrow();
        assertEquals(at(900.0).position(), outbox.at().position());
        assertEquals(3L, outbox.epoch());
        assertTrue(outbox.saved(), "what the saves have seen of it stands");
        LinkState.KnownShell row = after.known(SHELL).orElseThrow();
        assertEquals(at(900.0), row.at());
        assertTrue(row.relays() && !row.gone() && !row.wrecked() && row.epoch() == 3L, "the rest of the row changed: " + row);
    }

    /** As with its owner here ({@code Links.noted}): the newest copy was seen, so it is not missing, and no old copy is the one to find. */
    @Test
    void aRowMarkedMissingIsFoundAgainWhereItsBodyWasSeen() {
        LinkState state = left(3L, 8.0);
        LinkState.KnownShell row = state.known(SHELL).orElseThrow().withMissing(true).withOldCopy(java.util.Optional.of(at(5.0)));
        LinkState.KnownShell after = BodiesAway.placed(state.withKnown(row), SHELL, spot(3L, 900.0)).known(SHELL).orElseThrow();
        assertEquals(at(900.0), after.at());
        assertTrue(!after.missing() && after.oldCopy().isEmpty(), "still marked as lost: " + after);
    }

    @Test
    void nothingNewerThanTheCopySeenIsMoved() {
        LinkState newer = left(4L, 8.0);
        assertSame(newer, BodiesAway.placed(newer, SHELL, spot(3L, 900.0)));
        LinkState same = left(3L, 8.0);
        assertSame(same, BodiesAway.placed(same, SHELL, spot(3L, 8.0)), "nothing to move");
        assertSame(same, BodiesAway.placed(same, SECOND, spot(3L, 900.0)), "a body the player has nothing of");
        LinkState gone = LinkState.NONE.withKnown(left(3L, 8.0).known(SHELL).orElseThrow().destroyed());
        assertSame(gone, BodiesAway.placed(gone, SHELL, spot(3L, 900.0)), "a row that is gone");
    }

    /** A body destroyed with its owner away has nothing left to make it again from; its own later looks don't bring the line back. */
    @Test
    void aBodyThatWentLosesItsCopyAndItsRowCloses() {
        BodiesAway.Spot went = new BodiesAway.Spot(3L, at(900.0), true);
        LinkState after = BodiesAway.placed(left(3L, 8.0), SHELL, went);
        assertTrue(after.outbox(SHELL).isEmpty() && after.known(SHELL).orElseThrow().gone(), "a body gone for good can be made again: " + after);
        LinkState newer = left(4L, 8.0);
        assertSame(newer, BodiesAway.placed(newer, SHELL, went), "an old copy's end took the newer one's record");
        LinkState drone = LinkState.NONE.withKnown(LinkState.KnownShell.drone(SHELL, 3L, at(8.0)));
        assertTrue(BodiesAway.placed(drone, SHELL, went).known(SHELL).isEmpty(), "a drone gone for good stayed on the list");
        BodiesAway ledger = BodiesAway.EMPTY.with(GUEST, SHELL, went);
        assertSame(ledger, ledger.with(GUEST, SHELL, spot(3L, 900.0)), "a body on its way out wrote itself back");
        CompoundTag saved = (CompoundTag) BodiesAway.CODEC.encodeStart(NbtOps.INSTANCE, ledger).getOrThrow();
        assertEquals(ledger, BodiesAway.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow());
    }

    /** An outbox is only ever moved within its level, as {@code Links.moved} moves one; the row says where the body is. */
    @Test
    void anotherLevelMovesTheRowAlone() {
        LinkState.Place far = new LinkState.Place(ELSEWHERE, Vec3.ZERO, 0f, 0f);
        LinkState after = BodiesAway.placed(left(3L, 8.0), SHELL, new BodiesAway.Spot(3L, far));
        assertEquals(at(8.0), after.outbox(SHELL).orElseThrow().at());
        assertEquals(Optional.of(far), after.known(SHELL).map(LinkState.KnownShell::at));
    }
}
