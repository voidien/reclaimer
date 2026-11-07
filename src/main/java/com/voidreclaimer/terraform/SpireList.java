package com.voidreclaimer.terraform;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;

/**
 * The assembled Terraforming Spire towers of a level in loaded chunks (UI 6.4). Not saved (the owner's answer of 2026-11-07): the
 * Planetary Grid marks only towers in loaded chunks, and a far sector shows only whether it is restored. {@link Spires} keeps it current: a
 * tower writes its row when it changes, and its row goes when the Spire is broken or replaced or its chunk unloads. Only the server has it.
 */
public record SpireList(List<Entry> spires) {
    public static final SpireList EMPTY = new SpireList(List.of());

    /**
     * One tower.
     *
     * @param pos     where its Spire block is
     * @param sector  the sector its tower stands in, as {@link SpireBlockEntity#sector()} says
     * @param working whether it was charging or pulsing when last seen
     */
    public record Entry(BlockPos pos, int sector, boolean working) {}

    public SpireList {
        spires = List.copyOf(spires);
    }

    /** The row for the Spire at {@code pos}. */
    public Optional<Entry> at(BlockPos pos) {
        return spires.stream().filter(entry -> entry.pos().equals(pos)).findFirst();
    }

    /** This list with {@code entry}'s row in place of any row for the same block. */
    public SpireList with(Entry entry) {
        List<Entry> rows = new ArrayList<>(without(entry.pos()).spires());
        rows.add(entry);
        return new SpireList(rows);
    }

    public SpireList without(BlockPos pos) {
        return new SpireList(spires.stream().filter(entry -> !entry.pos().equals(pos)).toList());
    }

    /** One bit per sector that holds a tower. */
    public int towers() {
        int bits = 0;
        for (Entry entry : spires) {
            bits |= bit(entry.sector());
        }
        return bits;
    }

    /** One bit per sector that holds a tower charging or pulsing. */
    public int working() {
        int bits = 0;
        for (Entry entry : spires) {
            if (entry.working()) {
                bits |= bit(entry.sector());
            }
        }
        return bits;
    }

    private static int bit(int sector) {
        return sector >= 0 && sector < com.voidreclaimer.earth.Sectors.COUNT ? 1 << sector : 0;
    }
}
