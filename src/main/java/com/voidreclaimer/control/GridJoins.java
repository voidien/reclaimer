package com.voidreclaimer.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.control.GridJoin;
import com.voidreclaimer.compat.create.ChainConveyorJoin;
import com.voidreclaimer.registry.ModRegistries;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The built-in joins across a gap ({@link GridJoin}, Grid part 2b, the owner's answer {@code n1203g-cp2-joins-scope}): Create's chain
 * conveyors first. Mechanical Arms keep their points to themselves, and TFMG waits for a look at its code.
 */
public final class GridJoins {
    public static final DeferredRegister<GridJoin> JOINS = DeferredRegister.create(VoidReclaimerRegistries.GRID_JOIN, VoidReclaimer.MOD_ID);

    /** A Create chain conveyor's chains: the conveyors at their other ends. */
    public static final DeferredHolder<GridJoin, GridJoin> CHAIN_CONVEYOR = JOINS.register("create/chain_conveyor", ChainConveyorJoin::create);

    private GridJoins() {}

    /** Every place a registered join says {@code blockEntity} is joined to, in registry order; may repeat a place. Server thread only. */
    public static List<BlockPos> of(BlockEntity blockEntity) {
        List<BlockPos> all = new ArrayList<>();
        for (GridJoin join : ModRegistries.GRID_JOINS) {
            Collection<BlockPos> joined = join.joins(blockEntity);
            if (joined != null) {
                all.addAll(joined);
            }
        }
        return all;
    }
}
