package com.voidreclaimer.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

/** The places of Backup Cores that went while their owner was away (n1118g-core-gone-offline), as pure data. */
class CoresGoneTest {
    private static final UUID OWNER = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID OTHER = UUID.fromString("00000000-0000-0000-0000-00000000000b");

    private static GlobalPos at(int x) {
        return GlobalPos.of(Level.OVERWORLD, new BlockPos(x, 64, 0));
    }

    @Test
    void aPlaceIsWrittenOnceAndInTheOrderItCame() {
        CoresGone ledger = CoresGone.EMPTY.plus(OWNER, at(2)).plus(OWNER, at(1)).plus(OWNER, at(2));
        assertEquals(List.of(at(2), at(1)), ledger.of(OWNER));
    }

    @Test
    void aPlaceAlreadyWrittenChangesNothing() {
        CoresGone ledger = CoresGone.EMPTY.plus(OWNER, at(1));
        assertSame(ledger, ledger.plus(OWNER, at(1)));
    }

    @Test
    void eachOwnerHasTheirOwnPlacesAndTakingOneOwnersLeavesTheOthers() {
        CoresGone ledger = CoresGone.EMPTY.plus(OWNER, at(1)).plus(OTHER, at(1)).plus(OTHER, at(2));
        assertEquals(List.of(at(1)), ledger.of(OWNER));
        assertEquals(List.of(), ledger.without(OWNER).of(OWNER));
        assertEquals(List.of(at(1), at(2)), ledger.without(OWNER).of(OTHER));
        assertTrue(ledger.without(OWNER).gone().get(OWNER) == null, "an owner with nothing is not listed");
        assertSame(CoresGone.EMPTY, CoresGone.EMPTY.without(OWNER));
    }

    @Test
    void theLedgerIsSavedAndReadBack() {
        CoresGone ledger = CoresGone.EMPTY.plus(OWNER, at(1)).plus(OWNER, at(2)).plus(OTHER, at(3));
        var json = CoresGone.CODEC.encodeStart(JsonOps.INSTANCE, ledger).getOrThrow();
        assertEquals(ledger, CoresGone.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
    }

    /**
     * The ledger is an attachment on the overworld: one that fails to read comes back empty and the next save writes it over, so an
     * owner who is not a UUID or a place that is not a place costs that entry alone. Read through NBT, as the game saves it.
     */
    @Test
    void oneBadEntryCostsThatEntryAndNotTheLedger() {
        CoresGone good = CoresGone.EMPTY.plus(OWNER, at(1)).plus(OTHER, at(2)).plus(OTHER, at(3));
        CompoundTag nbt = (CompoundTag) CoresGone.CODEC.encodeStart(NbtOps.INSTANCE, good).getOrThrow();
        nbt.put("not-a-uuid", nbt.get(OWNER.toString()).copy());
        ((ListTag) nbt.get(OTHER.toString())).add(new CompoundTag());
        assertEquals(good, CoresGone.CODEC.parse(NbtOps.INSTANCE, nbt).getOrThrow());
    }

    @Test
    void theLedgerKeepsACopyOfWhatItWasGiven() {
        var places = new java.util.ArrayList<>(List.of(at(1)));
        CoresGone ledger = new CoresGone(java.util.Map.of(OWNER, places));
        places.add(at(2));
        assertEquals(List.of(at(1)), ledger.of(OWNER));
    }
}
