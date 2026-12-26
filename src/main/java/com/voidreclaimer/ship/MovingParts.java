package com.voidreclaimer.ship;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.contraptions.bearing.ClockworkBearingBlockEntity;
import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import com.simibubi.create.content.contraptions.piston.LinearActuatorBlockEntity;
import com.voidreclaimer.mixin.PistonContraptionAccessor;
import com.voidreclaimer.station.BayCopies;
import com.voidreclaimer.station.DockedShip;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * The Create contraptions aboard a vessel: what a bearing, piston, pulley or gantry turns or pushes is an entity that holds its blocks,
 * not blocks of the vessel. Sable deletes such an entity with its vessel, so whoever takes a vessel apart sets them down first.
 */
public final class MovingParts {
    private MovingParts() {}

    /** How far (blocks) past the vessel's blocks a contraption's entity is looked for: a long piston's stands at the end of its reach. */
    private static final double REACH = 64.0;
    /** A contraption set down can carry the machine that drives another, which is found in the next pass. */
    private static final int PASSES = 8;

    /**
     * Sets every assembled contraption aboard {@code ship} down as blocks of the ship, as its machine does when it stops, and answers how
     * many there were. The machine is told where it is one of Create's own kinds (Aeronautics' propeller bearings are bearings), so it is
     * at rest too; any other contraption is set down by its entity.
     */
    public static int setDown(ServerLevel level, ServerSubLevel ship) {
        int down = 0;
        for (int pass = 0; pass < PASSES; pass++) {
            List<AbstractContraptionEntity> moving = aboard(level, ship);
            if (moving.isEmpty()) {
                break;
            }
            down += moving.size();
            Ships.entitiesOf(level, ship).forEach(MovingParts::stop);
            moving.stream().filter(AbstractContraptionEntity::isAlive).forEach(AbstractContraptionEntity::disassemble);
        }
        return down;
    }

    /**
     * Stops every bearing, piston and pulley that stands at one of {@code places}, each setting down what it moves where it was assembled from:
     * for blocks that are no vessel of their own just then (a docked one's, a station's still in the world). Answers whether there was one.
     */
    public static boolean stopAt(ServerLevel level, Collection<BlockPos> places) {
        boolean stopped = false;
        for (int pass = 0; pass < PASSES; pass++) {
            boolean any = false;
            for (BlockPos place : places) {
                any |= stop(level.getBlockEntity(place));
            }
            if (!any) {
                break;
            }
            stopped = true;
        }
        return stopped;
    }

    /** Whether a bearing, piston or pulley at one of {@code places} is moving blocks now, whose own cells are empty until it stops. */
    public static boolean anyRunning(ServerLevel level, Collection<BlockPos> places) {
        for (BlockPos place : places) {
            BlockEntity machine = level.isLoaded(place) ? level.getBlockEntity(place) : null;
            if (machine instanceof MechanicalBearingBlockEntity bearing && bearing.isRunning()
                    || machine instanceof ClockworkBearingBlockEntity clock && clock.isRunning()
                    || machine instanceof LinearActuatorBlockEntity actuator && actuator.running) {
                return true;
            }
        }
        return false;
    }

    /** The cell of the world {@code contraption} took its block at {@code local} from. A piston taken up partly out names them as if it were in. */
    public static BlockPos takenFrom(Contraption contraption, BlockPos local) {
        BlockPos from = contraption.anchor.offset(local);
        return contraption instanceof PistonContraptionAccessor piston && piston.void_reclaimer$orientation() != null
                ? from.relative(piston.void_reclaimer$orientation(), piston.void_reclaimer$initialExtensionProgress()) : from;
    }

    /**
     * The cell of the machine that {@code contraption} names among its blocks and that yet never leaves its place: a piston, whose head or pole
     * was in the same cell. Null for any other.
     */
    @Nullable
    private static BlockPos staysPut(Contraption contraption) {
        return contraption instanceof PistonContraptionAccessor piston && piston.void_reclaimer$orientation() != null
                ? contraption.anchor.relative(piston.void_reclaimer$orientation(), -1) : null;
    }

    /** The cells that the contraptions aboard {@code ship} took their blocks from, which stand empty while they move. */
    public static Set<BlockPos> takenFrom(ServerLevel level, ServerSubLevel ship) {
        Set<BlockPos> cells = new HashSet<>();
        for (AbstractContraptionEntity entity : aboard(level, ship)) {
            Contraption contraption = entity.getContraption();
            if (contraption != null && contraption.anchor != null) {
                contraption.getBlocks().keySet().forEach(local -> cells.add(takenFrom(contraption, local)));
            }
        }
        return cells;
    }

    /**
     * Sets down, where it has got to, every contraption aboard {@code ship} that took a block from one of {@code cells}: for one that no machine
     * standing at a cell moves, as a gantry's carriage rides along ({@link #stopAt} stops the others). Answers whether there was one.
     */
    public static boolean setDownFrom(ServerLevel level, ServerSubLevel ship, Set<BlockPos> cells) {
        boolean any = false;
        for (AbstractContraptionEntity entity : aboard(level, ship)) {
            Contraption contraption = entity.getContraption();
            if (contraption != null && contraption.anchor != null
                    && contraption.getBlocks().keySet().stream().anyMatch(local -> cells.contains(takenFrom(contraption, local)))) {
                entity.disassemble();
                any = true;
            }
        }
        return any;
    }

    /** {@code contraption} has set its blocks down in {@code level}, moved by {@code transform}: whoever names a block by its cell is told. */
    public static void hasSetDown(ServerLevel level, Contraption contraption, StructureTransform transform) {
        if (contraption.anchor == null) {
            return;
        }
        Set<BlockPos> from = new HashSet<>();
        Map<BlockPos, BlockPos> moved = new HashMap<>();
        BlockPos machine = staysPut(contraption);
        contraption.getBlocks().forEach((local, info) -> {
            BlockPos cell = takenFrom(contraption, local);
            BlockPos now = transform.apply(local);
            // The piston is there yet, and its head or pole came out of it all the same.
            if (!cell.equals(machine)) {
                from.add(cell);
            }
            // Dropped instead, where an unbreakable block stands: that one is not its.
            if (level.getBlockState(now).is(transform.apply(info.state()).getBlock())) {
                moved.put(cell, now);
            }
        });
        DockedShip.setDown(level, from, moved);
        BayCopies.setDown(level, contraption, transform, machine);
    }

    /** Stops {@code machine} if it is one of Create's that moves blocks and it does; answers whether it did. */
    private static boolean stop(@Nullable BlockEntity machine) {
        if (machine instanceof MechanicalBearingBlockEntity bearing && bearing.isRunning()) {
            bearing.disassemble();
            return true;
        }
        if (machine instanceof ClockworkBearingBlockEntity clock && clock.isRunning()) {
            clock.disassemble();
            return true;
        }
        if (machine instanceof LinearActuatorBlockEntity actuator && actuator.running) {
            actuator.disassemble();
            return true;
        }
        return false;
    }

    /** The assembled contraptions aboard {@code ship}, which stand in its plot. */
    public static List<AbstractContraptionEntity> aboard(ServerLevel level, ServerSubLevel ship) {
        var blocks = ship.getPlot().getBoundingBox();
        if (blocks == null) {
            return List.of();
        }
        AABB box = new AABB(blocks.minX(), blocks.minY(), blocks.minZ(), blocks.maxX() + 1.0, blocks.maxY() + 1.0, blocks.maxZ() + 1.0).inflate(REACH);
        return level.getEntitiesOfClass(AbstractContraptionEntity.class, box,
                entity -> entity.isAlive() && Sable.HELPER.getContaining(entity) == ship);
    }
}
