package com.voidreclaimer.blackhole;

import com.voidreclaimer.launch.LaunchPad;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * The Matter Extractor's casing, pure (black holes Phase 6 PR 5; row {@code n1130a-bh6-shape}): a {@value #SIZE} x {@value #SIZE} x
 * {@value #SIZE} cube with the extractor in the middle of its near face, the cube standing in front of it along its facing. Every other
 * cell, the cube's middle included, holds a casing block ({@code #void_reclaimer:matter_extractor_frame}). Cells are (across, forward,
 * up) from the extractor, as the Spire's tower's are: across positive to its right, forward along its facing.
 */
public final class ExtractorCasing {
    public static final int SIZE = 3;
    public static final int HALF = SIZE / 2;

    private ExtractorCasing() {}

    public static BlockPos cell(BlockPos extractor, Direction facing, int across, int forward, int up) {
        return LaunchPad.cell(extractor, facing, across, forward).above(up);
    }

    /** The cube's middle cell. */
    public static BlockPos centre(BlockPos extractor, Direction facing) {
        return cell(extractor, facing, 0, HALF, 0);
    }

    /** The cells that must hold casing blocks: the cube but the extractor's own. */
    public static List<BlockPos> casing(BlockPos extractor, Direction facing) {
        List<BlockPos> cells = new ArrayList<>(SIZE * SIZE * SIZE - 1);
        for (int up = -HALF; up <= HALF; up++) {
            for (int forward = 0; forward < SIZE; forward++) {
                for (int across = -HALF; across <= HALF; across++) {
                    if (across != 0 || forward != 0 || up != 0) {
                        cells.add(cell(extractor, facing, across, forward, up));
                    }
                }
            }
        }
        return cells;
    }
}
