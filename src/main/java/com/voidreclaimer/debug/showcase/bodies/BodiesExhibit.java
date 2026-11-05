package com.voidreclaimer.debug.showcase.bodies;

import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.hull.HullGrade;
import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** What every exhibit of the bodies wing shares: its id and slot, its wing, and the checks its GameTest reads. */
abstract class BodiesExhibit implements Exhibit {
    private final String id;
    private final int slot;

    BodiesExhibit(String id, int slot) {
        this.id = id;
        this.slot = slot;
    }

    @Override
    public final String id() {
        return id;
    }

    @Override
    public final Wing wing() {
        return Wing.BODIES;
    }

    @Override
    public final int slot() {
        return slot;
    }

    /** A pale hull block: plinths and posts, so a body or block stands clear of the floor. */
    static BlockState pale() {
        return ModBlocks.HULL.get(HullGrade.PALE.name()).block().get().defaultBlockState();
    }

    /** Adds a problem unless {@code block} stands at {@code rel}. */
    static void expect(Site site, BlockPos rel, Supplier<? extends Block> block, String what, List<String> problems) {
        BlockState state = site.level().getBlockState(site.at(rel));
        if (!state.is(block.get())) {
            problems.add("no " + what + " at " + site.at(rel).toShortString() + ", but " + state);
        }
    }
}
