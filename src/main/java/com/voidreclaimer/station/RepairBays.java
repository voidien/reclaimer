package com.voidreclaimer.station;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModBlocks;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * The level-aware side of a Repair Bay's frame: reading cells for {@link BayShape} without ever loading a chunk, and the loaded bays of
 * each level, so a frame block placed or broken asks the bays that could reach it to look again. Kept while the level is loaded, never
 * saved.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class RepairBays {
    private static final Map<LevelAccessor, Set<RepairBayBlockEntity>> LEVELS = new ConcurrentHashMap<>();

    private RepairBays() {}

    /** The most blocks a side, from the config (3 to 256). */
    public static int maxSide() {
        return Math.max(BayShape.MIN_SIDE, Config.REPAIR_BAY_MAX_SIDE.get());
    }

    /**
     * What each cell holds for the bay at {@code bay}: a cell whose chunk is not loaded is {@link BayShape.Cell#UNKNOWN}, never read, as
     * {@code getBlockState} would load it (only a chunk loaded now, {@code getChunkNow}, is read). Another Repair Bay stands in for a frame block: two bays may share a face or an edge.
     */
    public static Function<BlockPos, BayShape.Cell> cells(Level level, BlockPos bay) {
        return pos -> {
            if (pos.equals(bay)) {
                return BayShape.Cell.FRAME;
            }
            if (level.isOutsideBuildHeight(pos)) {
                return BayShape.Cell.OTHER;
            }
            LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null) {
                return BayShape.Cell.UNKNOWN;
            }
            BlockState state = chunk.getBlockState(pos);
            return state.is(ModBlocks.REPAIR_BAY_FRAME.get()) ? BayShape.Cell.FRAME
                    : state.is(ModBlocks.REPAIR_BAY.get()) ? BayShape.Cell.BAY : BayShape.Cell.OTHER;
        };
    }

    /** The Repair Bays loaded in {@code level} now, for {@code debug bay}. */
    public static java.util.List<RepairBayBlockEntity> loaded(Level level) {
        Set<RepairBayBlockEntity> bays = LEVELS.get(level);
        return bays == null ? java.util.List.of() : java.util.List.copyOf(bays);
    }

    /**
     * The Repair Bays of {@code level} now, as a live view, not a copy: on a client, the ones its chunks hold, for the formed frame's
     * outline each frame (crash plan PR 11, bay-look).
     */
    public static java.util.Collection<RepairBayBlockEntity> view(Level level) {
        Set<RepairBayBlockEntity> bays = LEVELS.get(level);
        return bays == null ? Set.of() : java.util.Collections.unmodifiableSet(bays);
    }

    /** Both sides keep their loaded bays: a server's to look again, a client's to draw. */
    static void add(RepairBayBlockEntity bay) {
        if (bay.getLevel() != null) {
            LEVELS.computeIfAbsent(bay.getLevel(), key -> ConcurrentHashMap.newKeySet()).add(bay);
        }
    }

    static void remove(RepairBayBlockEntity bay) {
        Set<RepairBayBlockEntity> bays = bay.getLevel() == null ? null : LEVELS.get(bay.getLevel());
        if (bays != null) {
            bays.remove(bay);
        }
    }

    /** A frame or bay block came or went at {@code pos}: every loaded bay whose box could reach it looks again on its next tick. */
    public static void changed(Level level, BlockPos pos) {
        if (level.isClientSide()) {
            return;
        }
        Set<RepairBayBlockEntity> bays = LEVELS.get(level);
        if (bays == null) {
            return;
        }
        int reach = maxSide();
        for (RepairBayBlockEntity bay : bays) {
            BlockPos at = bay.getBlockPos();
            if (Math.abs(at.getX() - pos.getX()) <= reach && Math.abs(at.getY() - pos.getY()) <= reach && Math.abs(at.getZ() - pos.getZ()) <= reach) {
                bay.lookAgain();
            }
        }
    }

    @SubscribeEvent
    static void onLevelUnload(LevelEvent.Unload event) {
        LEVELS.remove(event.getLevel());
    }
}
