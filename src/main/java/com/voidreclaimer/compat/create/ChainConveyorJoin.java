package com.voidreclaimer.compat.create;

import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity;
import com.voidreclaimer.api.control.GridJoin;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;

/**
 * A Create chain conveyor's chains as a grid join ({@link GridJoin}): its public {@code connections} (Create 6.0.10) hold each chain's
 * other end relative to the conveyor, and the conveyor at that end holds the chain back; its {@code loopPorts} and {@code travelPorts}
 * are keyed by the frogports on it, also relative, where packages get on and off. Reads the block entity's own set only.
 */
public final class ChainConveyorJoin {
    private ChainConveyorJoin() {}

    public static GridJoin create() {
        return GridJoin.of(ChainConveyorBlockEntity.class, ChainConveyorJoin::ends);
    }

    /** The absolute places {@code conveyor}'s chains end at. */
    static List<BlockPos> ends(ChainConveyorBlockEntity conveyor) {
        BlockPos at = conveyor.getBlockPos();
        List<BlockPos> ends = new ArrayList<>(conveyor.connections.size() + conveyor.loopPorts.size() + conveyor.travelPorts.size());
        for (BlockPos offset : conveyor.connections) {
            ends.add(at.offset(offset));
        }
        // Packages get on and off a chain only at its frogports: each port's place, relative to the conveyor, keys these maps.
        for (BlockPos offset : conveyor.loopPorts.keySet()) {
            ends.add(at.offset(offset));
        }
        for (BlockPos offset : conveyor.travelPorts.keySet()) {
            ends.add(at.offset(offset));
        }
        return ends;
    }
}
