package com.voidreclaimer.control;

import com.voidreclaimer.api.holo.HoloReadout;
import com.voidreclaimer.display.ReadoutKinds;
import com.voidreclaimer.registry.ModDataMaps;
import com.voidreclaimer.registry.ModRegistries;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/**
 * What one block reads, for a Control Panel row and the Create Display Link source: the readout kind the block data map
 * {@code void_reclaimer:readout} ({@link HoloReadout#BLOCK_MAP_ID}) gives the block, read from that block through
 * {@link ReadoutKinds#blockLines}; a block with no entry that stores energy or fluid reads as {@code device}; anything else reads
 * nothing. Server side: the lines are English, made on the server, as a projector's are.
 */
public final class BlockReadouts {
    private BlockReadouts() {}

    /**
     * The readout kind that reads the block at {@code pos}: its data map entry's, or null when it has none or its id names no
     * kind (an addon that is gone: the entry is kept, and reads as none).
     */
    @Nullable
    public static HoloReadout<?> kind(Level level, BlockPos pos) {
        ResourceLocation id = level.getBlockState(pos).getBlockHolder().getData(ModDataMaps.READOUT);
        return id == null ? null : ModRegistries.HOLO_READOUTS.get(id);
    }

    /**
     * Every line the block at {@code pos} reads, its kind's title first (the Display Link's text). A mapped block reads its kind
     * only, so a block of another kind than its entry says reads nothing; an unmapped one reads as {@code device} when it stores
     * energy or fluid. Empty when nothing fits, or when the block's chunk is not loaded.
     */
    public static List<String> lines(Level level, BlockPos pos) {
        HoloReadout<?> kind = reader(level, pos);
        return kind == null ? List.of() : ReadoutKinds.blockLines(kind, level, pos);
    }

    /**
     * The lines of a Control Panel row: {@link #lines} without the kind's title, which the row's name already shows. Only a kind that
     * says it is {@link HoloReadout#titled} loses its first line; an addon's kind that says nothing keeps every line.
     */
    public static List<String> rowLines(Level level, BlockPos pos) {
        HoloReadout<?> kind = reader(level, pos);
        return kind == null ? List.of() : withoutTitle(kind.titled(), ReadoutKinds.blockLines(kind, level, pos));
    }

    /** The kind that reads the block at {@code pos} ({@code device} for a block with no entry), or null when its chunk is not loaded. */
    @Nullable
    private static HoloReadout<?> reader(Level level, BlockPos pos) {
        // Never loads a chunk: a row's block may be far off (control/CLAUDE.md), and isLoaded counts a chunk still loading.
        if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) {
            return null;
        }
        HoloReadout<?> kind = kind(level, pos);
        return kind != null ? kind : ReadoutKinds.DEVICE.get();
    }

    /** {@code lines} without its first line when the kind that made them is {@code titled}; as they are otherwise. */
    static List<String> withoutTitle(boolean titled, List<String> lines) {
        return titled && !lines.isEmpty() ? List.copyOf(lines.subList(1, lines.size())) : lines;
    }
}
