package com.voidreclaimer.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.voidreclaimer.blackhole.CrewAway;
import com.voidreclaimer.link.BodiesAway;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.SeatsAway;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The one ledger of what happened to players while they were away (n1212c-idea-away-ledgers-one-file), as pure data. */
class AwayLedgerTest {
    private static final UUID GUEST = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID OTHER = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final UUID SHIP = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    private static final UUID BOAT = UUID.fromString("00000000-0000-0000-0000-0000000000a2");
    private static final UUID SHELL = UUID.fromString("00000000-0000-0000-0000-0000000000c1");
    private static final UUID SEAT = UUID.fromString("00000000-0000-0000-0000-0000000000b1");
    /** A dimension of a mod that is gone: its line is kept, not dropped (extensibility rule 9). */
    private static final ResourceKey<Level> GONE_MOD = ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("gone_mod", "far"));

    private static GlobalPos at(int x) {
        return GlobalPos.of(Level.OVERWORLD, new BlockPos(x, 64, 0));
    }

    private static CrewAway.Aboard on(UUID vessel) {
        return CrewAway.Aboard.at(GONE_MOD, vessel, Optional.of("Test vessel"), 600L);
    }

    private static AwayLedger full() {
        return new AwayLedger(CoresGone.EMPTY.plus(GUEST, at(1)).plus(OTHER, at(2)),
                CrewAway.EMPTY.with(GUEST, on(SHIP)),
                SeatsAway.EMPTY.with(OTHER, new SeatsAway.Line(SEAT, Optional.of(BOAT), 900L)),
                BodiesAway.EMPTY.with(GUEST, SHELL, new BodiesAway.Spot(4L, new LinkState.Place(GONE_MOD, new Vec3(1.5, 64.0, 2.5), 0f, 0f))));
    }

    private static Tag save(AwayLedger ledger) {
        return AwayLedger.CODEC.encodeStart(NbtOps.INSTANCE, ledger).getOrThrow();
    }

    private static AwayLedger read(Tag saved) {
        return AwayLedger.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
    }

    @Test
    void everySectionIsSavedAndReadBack() {
        AwayLedger ledger = full();
        assertEquals(ledger, read(save(ledger)));
    }

    @Test
    void anEmptySaveReadsAsTheEmptyLedger() {
        assertEquals(AwayLedger.EMPTY, read(new CompoundTag()));
    }

    /** A section that cannot be read costs that section alone: the other two keep every line. */
    @Test
    void aBrokenSectionCostsItselfAlone() {
        CompoundTag saved = (CompoundTag) save(full());
        saved.put("crew_away", StringTag.valueOf("not a ledger"));
        AwayLedger back = read(saved);
        assertEquals(CrewAway.EMPTY, back.crew());
        assertEquals(full().cores(), back.cores());
        assertEquals(full().seats(), back.seats());
        assertEquals(full().bodies(), back.bodies());
    }

    @Test
    void theOldAttachmentsLinesAreAddedAndTheLedgersOwnLineWins() {
        AwayLedger ledger = new AwayLedger(CoresGone.EMPTY.plus(GUEST, at(1)), CrewAway.EMPTY.with(GUEST, on(BOAT)), SeatsAway.EMPTY, full().bodies());
        AwayLedger merged = ledger.merged(CoresGone.EMPTY.plus(GUEST, at(1)).plus(GUEST, at(3)).plus(OTHER, at(2)),
                CrewAway.EMPTY.with(GUEST, on(SHIP)).with(OTHER, on(SHIP)),
                SeatsAway.EMPTY.with(OTHER, new SeatsAway.Line(SEAT, Optional.empty(), 0L)));
        assertEquals(List.of(at(1), at(3)), merged.cores().of(GUEST), "a place is listed once");
        assertEquals(List.of(at(2)), merged.cores().of(OTHER));
        assertEquals(Optional.of(on(BOAT)), merged.crew().of(GUEST), "the ledger's own line is the newer one");
        assertEquals(Optional.of(on(SHIP)), merged.crew().of(OTHER));
        assertEquals(Optional.of(new SeatsAway.Line(SEAT, Optional.empty(), 0L)), merged.seats().of(OTHER));
        assertEquals(full().bodies(), merged.bodies(), "the old attachments had no bodies: the ledger's own stay");
    }

    @Test
    void nothingToMergeChangesNothing() {
        AwayLedger ledger = full();
        assertSame(ledger, ledger.merged(CoresGone.EMPTY, CrewAway.EMPTY, SeatsAway.EMPTY));
        assertSame(ledger, ledger.withCrew(ledger.crew()));
    }
}
