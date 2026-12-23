package com.voidreclaimer.fabricator;

import com.simibubi.create.foundation.blockEntity.IMultiBlockEntityContainer;
import com.voidreclaimer.control.LoadedNow;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * One container of the storage a Fabricator reaches ({@link StorageLinks#containers}), whichever of its blocks it was met at and on
 * whichever side. A double chest makes a new handler each time it is asked, and a shulker box one for each side, so two handlers can't
 * say whether they are one container: its place does.
 *
 * @param at      the one block that stands for the container: the lower half of a double chest (the lesser x or z), the controller of a
 *                Create vault, else the block itself
 * @param cells   every block of the container, {@code at} among them
 * @param handler its items, as asked for at the block and side it was first met at
 */
public record StoredContainer(BlockPos at, List<BlockPos> cells, IItemHandler handler) {
    /**
     * Whether every block of the container at {@code met} is in a chunk that is loaded now. Asked before its handler is: a double chest's
     * reads its other half, and a part of a Create vault its controller, and that read would load the chunk.
     */
    static boolean loaded(Level level, BlockPos met) {
        BlockState state = level.getBlockState(met);
        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            return LoadedNow.loaded(level, met.relative(ChestBlock.getConnectedDirection(state)));
        }
        if (level.getBlockEntity(met) instanceof IMultiBlockEntityContainer part && part.getController() != null) {
            if (!LoadedNow.loaded(level, part.getController())) {
                return false;
            }
            if (level.getBlockEntity(part.getController()) instanceof IMultiBlockEntityContainer controller) {
                BlockPos from = part.getController();
                int along = controller.getHeight() - 1;
                int across = controller.getWidth() - 1;
                BlockPos to = from.offset(controller.getMainConnectionAxis() == Direction.Axis.X ? along : across, 0,
                        controller.getMainConnectionAxis() == Direction.Axis.Z ? along : across);
                for (int x = SectionPos.blockToSectionCoord(from.getX()); x <= SectionPos.blockToSectionCoord(to.getX()); x++) {
                    for (int z = SectionPos.blockToSectionCoord(from.getZ()); z <= SectionPos.blockToSectionCoord(to.getZ()); z++) {
                        if (level.getChunkSource().getChunkNow(x, z) == null) {
                            return false;
                        }
                    }
                }
            }
        }
        return true;
    }

    /** The container whose block at {@code met} gave {@code handler}: one that is {@link #loaded}. */
    static StoredContainer of(Level level, BlockPos met, IItemHandler handler) {
        BlockPos other = otherHalf(level, met);
        if (other != null) {
            BlockPos lower = met.compareTo(other) < 0 ? met : other;
            return new StoredContainer(lower.immutable(), List.of(met.immutable(), other.immutable()), handler);
        }
        if (level.getBlockEntity(met) instanceof IMultiBlockEntityContainer part && part.getController() != null
                && level.isLoaded(part.getController()) && level.getBlockEntity(part.getController()) instanceof IMultiBlockEntityContainer controller) {
            BlockPos at = part.getController().immutable();
            return new StoredContainer(at, box(at, controller.getMainConnectionAxis(), controller.getWidth(), controller.getHeight()), handler);
        }
        return new StoredContainer(met.immutable(), List.of(met.immutable()), handler);
    }

    /** Whether the two are one container: the same place, or, for another mod's block that shares its items some other way, the same handler. */
    boolean same(StoredContainer other) {
        return at.equals(other.at) || handler.equals(other.handler);
    }

    /** The other half of the double chest at {@code at}, or null when there is none there or it is not loaded. */
    @Nullable
    private static BlockPos otherHalf(Level level, BlockPos at) {
        BlockState state = level.getBlockState(at);
        if (!(state.getBlock() instanceof ChestBlock) || state.getValue(ChestBlock.TYPE) == ChestType.SINGLE) {
            return null;
        }
        BlockPos other = at.relative(ChestBlock.getConnectedDirection(state));
        if (!level.isLoaded(other)) {
            return null;
        }
        BlockState there = level.getBlockState(other);
        boolean pair = there.is(state.getBlock()) && there.getValue(ChestBlock.TYPE) == state.getValue(ChestBlock.TYPE).getOpposite()
                && there.getValue(ChestBlock.FACING) == state.getValue(ChestBlock.FACING);
        return pair ? other : null;
    }

    /** The blocks of a Create multiblock from its controller, its least corner: {@code length} along {@code axis}, {@code width} each way across. */
    private static List<BlockPos> box(BlockPos controller, Direction.Axis axis, int width, int length) {
        List<BlockPos> cells = new ArrayList<>();
        BlockPos far = controller.offset(axis == Direction.Axis.X ? length - 1 : width - 1, axis == Direction.Axis.Y ? length - 1 : width - 1,
                axis == Direction.Axis.Z ? length - 1 : width - 1);
        for (BlockPos cell : BlockPos.betweenClosed(controller, far)) {
            cells.add(cell.immutable());
        }
        return List.copyOf(cells);
    }
}
