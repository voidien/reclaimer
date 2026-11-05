package com.voidreclaimer.debug.showcase.factory;

import com.voidreclaimer.debug.PonderStructures;
import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.Site;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A Ponder structure's blocks as an exhibit places them ({@link PonderStructures}), some swapped for others on the way, and the check that
 * every block an exhibit laid out is still where it should be.
 */
final class RigParts {
    private RigParts() {}

    /**
     * The blocks of structure {@code name} with its lowest corner at {@code corner} from the anchor. {@code swap} maps a place in the
     * structure to the block that stands there instead, or to null for none.
     */
    static List<Placed> of(Site site, String name, BlockPos corner, Map<BlockPos, BlockState> swap) {
        List<Placed> blocks = new ArrayList<>();
        for (PonderStructures.Part part : PonderStructures.load(site.level(), name)) {
            BlockState state = swap.containsKey(part.at()) ? swap.get(part.at()) : part.state();
            if (state != null) {
                blocks.add(new Placed(corner.offset(part.at()), state));
            }
        }
        return blocks;
    }

    static List<Placed> of(Site site, String name, BlockPos corner) {
        return of(site, name, corner, Map.of());
    }

    /** The state structure {@code name} has at {@code at}, for reusing its blocks as they stand there (a belt, a deployer). */
    static BlockState stateAt(Site site, String name, BlockPos at) {
        for (PonderStructures.Part part : PonderStructures.load(site.level(), name)) {
            if (part.at().equals(at)) {
                return part.state();
            }
        }
        throw new IllegalStateException("structure " + name + " has nothing at " + at.toShortString());
    }

    /** Each block of {@code layout} that is not the block it should be, at most a few, as text. */
    static List<String> missing(Site site, List<Placed> layout) {
        List<String> problems = new ArrayList<>();
        int wrong = 0;
        for (Placed placed : layout) {
            BlockState there = site.level().getBlockState(site.at(placed.at()));
            if (!there.is(placed.state().getBlock())) {
                if (wrong++ < 4) {
                    problems.add(BuiltInRegistries.BLOCK.getKey(placed.state().getBlock()) + " missing at " + placed.at().toShortString() + ", found "
                            + BuiltInRegistries.BLOCK.getKey(there.getBlock()));
                }
            }
        }
        if (wrong > 4) {
            problems.add((wrong - 4) + " more blocks missing");
        }
        return problems;
    }
}
