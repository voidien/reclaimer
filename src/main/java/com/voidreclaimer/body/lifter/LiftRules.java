package com.voidreclaimer.body.lifter;

import com.simibubi.create.foundation.blockEntity.IMultiBlockEntityContainer;
import com.voidreclaimer.api.control.OwnedBlock;
import com.voidreclaimer.registry.KeepsUnread;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.Tags;

/** Which blocks a Lifter lifts, and where it sets one down. It changes nothing. */
public final class LiftRules {
    private LiftRules() {}

    /** Whether a click on {@code state} is the Lifter's at all; either side. */
    public static boolean listed(BlockState state) {
        return state.is(ModBlocks.LIFTER_CAN_CARRY) && state.hasBlockEntity();
    }

    /** Whether the block at {@code pos} may be lifted by {@code player}, who may be anywhere. */
    static LiftCheck lift(Player player, Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        BlockEntity block = level.getBlockEntity(pos);
        if (state.is(ModBlocks.LIFTER_NEVER_CARRIES) || state.is(Tags.Blocks.RELOCATION_NOT_SUPPORTED)) {
            return LiftCheck.NEVER_MOVED;
        }
        if (!listed(state) || block == null) {
            return LiftCheck.NOT_CARRIED;
        }
        if (joined(state) || block instanceof IMultiBlockEntityContainer part
                && (!(part.isController() && part.getWidth() * part.getHeight() == 1) || partOf(level, pos))) {
            return LiftCheck.JOINED;
        }
        // Sable removes a vessel with its last block and writes that at its next save only: a crash before it brings the block back aboard.
        if (level instanceof ServerLevel server && Ships.shipAt(server, pos) instanceof ServerSubLevel ship && StationAssembly.countOf(server, ship) <= 1) {
            return LiftCheck.LAST_OF_VESSEL;
        }
        if (block instanceof OwnedBlock owned && owned.owner().filter(owner -> !owner.equals(player.getUUID())).isPresent()) {
            return LiftCheck.OWNED;
        }
        CompoundTag saved = block.saveWithId(level.registryAccess());
        if (saved.contains("Lock")) {
            return LiftCheck.LOCKED;
        }
        return KeepsUnread.keepsAny(block) || !comesBack(state, pos, saved, level.registryAccess()) ? LiftCheck.UNREADABLE : LiftCheck.OK;
    }

    /** Whether a block beside {@code pos} takes the one there for the head of the bigger block it is part of. */
    private static boolean partOf(Level level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockPos beside = pos.relative(side);
            if (level.isLoaded(beside) && level.getBlockEntity(beside) instanceof IMultiBlockEntityContainer part && pos.equals(part.getController())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether {@code state} at {@code pos} would stand beside a block of its kind that Create makes one of ({@link IMultiBlockEntityContainer}).
     * What both hold is shared out as they join, and a move here writes one block with what it holds, so none is set down there.
     */
    static boolean joins(Level level, BlockPos pos, BlockState state) {
        for (Direction side : Direction.values()) {
            BlockPos beside = pos.relative(side);
            if (level.isLoaded(beside) && level.getBlockState(beside).is(state.getBlock()) && level.getBlockEntity(beside) instanceof IMultiBlockEntityContainer) {
                return true;
            }
        }
        return false;
    }

    /** Whether {@code state} is one half of a pair: a double chest, a door, a bed. */
    static boolean joined(BlockState state) {
        return state.hasProperty(BlockStateProperties.CHEST_TYPE) && state.getValue(BlockStateProperties.CHEST_TYPE) != ChestType.SINGLE
                || state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) || state.hasProperty(BlockStateProperties.BED_PART);
    }

    /** Whether a new block entity reads {@code saved} and holds as many stacks as it did. */
    static boolean comesBack(BlockState state, BlockPos pos, CompoundTag saved, HolderLookup.Provider registries) {
        try {
            BlockEntity back = BlockEntity.loadStatic(pos, state, saved.copy(), registries);
            return back != null && back.isValidBlockState(state) && LifterLoad.stacks(back.saveWithId(registries)) >= LifterLoad.stacks(saved);
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Whether {@code state} may stand at {@code pos}: a loaded, free cell nobody's body is in. */
    static boolean fits(Level level, BlockPos pos, BlockState state) {
        return level.isInWorldBounds(pos) && level.isLoaded(pos) && level.getWorldBorder().isWithinBounds(pos)
                && level.getBlockState(pos).canBeReplaced() && level.getBlockEntity(pos) == null
                && state.canSurvive(level, pos) && level.isUnobstructed(state, pos, CollisionContext.empty())
                && !bodyAboard(level, pos);
    }

    /** Whether a body stands in the cell {@code pos} of a vessel: bodies are out in the world, not in the vessel's plot. */
    private static boolean bodyAboard(Level level, BlockPos pos) {
        Vec3 middle = Ships.inPlots(level, pos) ? Ships.worldCentre(level, pos) : null;
        return middle != null && !level.getEntities((Entity) null, AABB.ofSize(middle, 0.9, 0.9, 0.9), entity -> entity.blocksBuilding && !entity.isRemoved()).isEmpty();
    }

    /** The first of {@code cells} in the open that {@code state} fits and joins nothing in, with no vessel over it, or null. */
    @Nullable
    static BlockPos open(Level level, List<BlockPos> cells, BlockState state) {
        for (BlockPos cell : cells) {
            if (fits(level, cell, state) && !joins(level, cell, state) && !Ships.over(level, new AABB(cell))) {
                return cell;
            }
        }
        return null;
    }

    /** Every cell within {@code reach} of {@code middle} along each axis, the nearest first. */
    static List<BlockPos> around(BlockPos middle, int reach) {
        List<BlockPos> cells = new ArrayList<>();
        BlockPos.betweenClosed(middle.offset(-reach, -reach, -reach), middle.offset(reach, reach, reach)).forEach(cell -> cells.add(cell.immutable()));
        cells.sort(Comparator.comparingDouble(cell -> cell.distSqr(middle)));
        return cells;
    }
}
