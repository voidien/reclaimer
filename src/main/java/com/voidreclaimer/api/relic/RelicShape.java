package com.voidreclaimer.api.relic;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;

/**
 * A way of building a wreck out of hull parts, different every time, from the registry {@code void_reclaimer:relic_shape}. A design names one
 * and fills in the blocks: a shape says only which part goes where, and a design's palette says what each part is made of. A part the
 * palette doesn't have is left out, so a small wreck has no core by leaving {@value #CORE} out of its palette.
 */
public interface RelicShape {
    String HULL = "hull";
    String TRIM = "trim";
    String SEAT = "seat";
    String ARRAY = "array";
    String LOCKER = "locker";
    String CORE = "core";

    /** The parts of a wreck about {@code length} blocks long, around its middle, the same every time for the same {@code random}. */
    List<Cell> build(RandomSource random, int length);

    /** One block of a wreck, around its middle. */
    record Cell(BlockPos at, String part) {}
}
