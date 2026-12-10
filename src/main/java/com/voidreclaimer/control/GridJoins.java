package com.voidreclaimer.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.control.GridJoin;
import com.voidreclaimer.compat.create.ChainConveyorJoin;
import com.voidreclaimer.compat.createaddition.WireNodeJoin;
import com.voidreclaimer.registry.ModRegistries;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.LoggerFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The built-in joins across a gap ({@link GridJoin}, Grid part 2b, the owner's answer {@code n1203g-cp2-joins-scope}): Create's chain
 * conveyors first, then Create Crafts &amp; Additions' wires. Mechanical Arms keep their points to themselves, and TFMG waits for a look at
 * its code.
 */
public final class GridJoins {
    public static final DeferredRegister<GridJoin> JOINS = DeferredRegister.create(VoidReclaimerRegistries.GRID_JOIN, VoidReclaimer.MOD_ID);

    /** A Create chain conveyor's chains: the conveyors at their other ends. */
    public static final DeferredHolder<GridJoin, GridJoin> CHAIN_CONVEYOR = JOINS.register("create/chain_conveyor", ChainConveyorJoin::create);

    /** Create Crafts & Additions' wires: the wire nodes at their other ends. */
    public static final DeferredHolder<GridJoin, GridJoin> WIRE_NODE = JOINS.register("createaddition/wire_node", WireNodeJoin::create);

    private GridJoins() {}

    /** The joins that threw, each logged once. */
    private static final Set<ResourceLocation> BROKEN = ConcurrentHashMap.newKeySet();

    /**
     * Every place a registered join says {@code blockEntity} is joined to, in registry order; may repeat a place. Server thread only.
     * A join that throws costs only itself (it joins nothing, logged once, as {@code api/CarriedEntities} does), null places are
     * skipped, and each place is copied ({@code immutable}), so an addon's join never stops the census on the server tick.
     */
    public static List<BlockPos> of(BlockEntity blockEntity) {
        List<BlockPos> all = new ArrayList<>();
        for (Map.Entry<ResourceKey<GridJoin>, GridJoin> entry : ModRegistries.GRID_JOINS.entrySet()) {
            try {
                Collection<BlockPos> joined = entry.getValue().joins(blockEntity);
                if (joined != null) {
                    for (BlockPos place : joined) {
                        if (place != null) {
                            all.add(place.immutable());
                        }
                    }
                }
            } catch (RuntimeException broken) {
                if (BROKEN.add(entry.getKey().location())) {
                    LoggerFactory.getLogger(GridJoins.class).error("Grid join {} threw; it joins nothing", entry.getKey().location(), broken);
                }
            }
        }
        return all;
    }
}
