package com.voidreclaimer.machine;

import com.voidreclaimer.VoidReclaimer;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The blocks of our poured fluids that zero-G holds still ({@link PouredFluid}), so a Gravity Generator that comes on over a pool lets it flow
 * and settle at once: a fluid block gets a tick only when it is placed or a neighbour changes, and one spent where no field reached would not
 * come again. As {@code space.HeldFalling} does for sand: in memory only, the most recent {@link #MOST} of a level; the blocks' random ticks
 * look again at whatever is not in it.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class HeldFluids {
    /** The most held blocks kept for a level; the oldest is forgotten first. */
    static final int MOST = 4096;

    private static final class Held {
        final LongLinkedOpenHashSet blocks = new LongLinkedOpenHashSet();
        boolean sweep;
    }

    /** Only the server thread reads and writes it; the map is concurrent because a level may unload from another thread. */
    private static final Map<LevelAccessor, Held> LEVELS = new ConcurrentHashMap<>();

    private HeldFluids() {}

    /** The fluid block at {@code pos} spent its tick where no field reaches. */
    static void hold(ServerLevel level, BlockPos pos) {
        Held held = LEVELS.computeIfAbsent(level, key -> new Held());
        held.blocks.addAndMoveToLast(pos.asLong());
        if (held.blocks.size() > MOST) {
            held.blocks.removeFirstLong();
        }
    }

    /** Whether the block at {@code pos} is noted here. */
    public static boolean holds(Level level, BlockPos pos) {
        Held held = LEVELS.get(level);
        return held != null && held.blocks.contains(pos.asLong());
    }

    /** A gravity field in {@code level} changed: go through what is held at the end of the level's tick. */
    public static void fieldsChanged(Level level) {
        Held held = level instanceof ServerLevel ? LEVELS.get(level) : null;
        if (held != null && !held.blocks.isEmpty()) {
            held.sweep = true;
        }
    }

    /** Gives every held block a field reaches now its fluid tick back; forgets those that are no fluid of ours any more. */
    private static void sweep(ServerLevel level, Held held) {
        held.sweep = false;
        LongIterator each = held.blocks.iterator();
        while (each.hasNext()) {
            BlockPos pos = BlockPos.of(each.nextLong());
            if (!level.isLoaded(pos)) {
                continue;
            }
            FluidState state = level.getFluidState(pos);
            if (!(state.getType() instanceof PouredFluid.Source) && !(state.getType() instanceof PouredFluid.Flowing)) {
                each.remove();
            } else if (!PouredFluid.stays(level, pos)) {
                level.scheduleTick(pos, state.getType(), state.getType().getTickDelay(level));
                each.remove();
            }
        }
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level) {
            Held held = LEVELS.get(level);
            if (held != null && held.sweep) {
                sweep(level, held);
            }
        }
    }

    @SubscribeEvent
    static void onLevelUnload(LevelEvent.Unload event) {
        LEVELS.remove(event.getLevel());
    }
}
