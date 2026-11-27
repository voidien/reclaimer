package com.voidreclaimer.space;

import com.voidreclaimer.VoidReclaimer;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The falling blocks (sand, gravel, concrete powder, anvils) and the stalactites with no roof that zero gravity holds in place, so a
 * Gravity Generator that lights under one lets it fall.
 *
 * <p>A falling block gets one scheduled tick when it is placed or disturbed, and {@code FallingBlockMixin} cancels that tick while its spot
 * is zero-G; nothing schedules another, so sand held in the air stayed there even once a field covered it (the full CI of 2026-11-10 and
 * 2026-11-16 caught the test of a floor field on exactly this). The mixin tells this class each block it holds ({@link #hold}); when a
 * generator is lit, switched, set anew, placed or removed ({@link GravityFields#changed}), the next tick of that level goes through what
 * is held and schedules the tick of every block whose spot is not zero-G now ({@link #sweep}).
 *
 * <p>Kept only in memory and only for the most recent {@link #MOST} blocks of a level, so it costs a few kilobytes: a block held before a
 * restart is not in it, and falls when something next disturbs it, as it did before. A field that moves (a generator on a ship) does not
 * start a sweep, since its pose changes every tick.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class HeldFalling {
    /** The most held blocks kept for a level; the oldest is forgotten first. */
    public static final int MOST = 4096;

    /** What a falling block waits after it is placed: vanilla's {@code FallingBlock.getDelayAfterPlace}. */
    private static final int DELAY = 2;

    private static final class Held {
        final Set<Long> blocks = new LinkedHashSet<>();
        boolean sweep;
    }

    /** Only the server thread reads and writes it; the map is concurrent because a level may unload from another thread. */
    private static final Map<LevelAccessor, Held> LEVELS = new ConcurrentHashMap<>();

    private HeldFalling() {}

    /** {@code FallingBlockMixin} held the block at {@code pos}: its tick was cancelled while the spot is zero-G. */
    public static void hold(ServerLevel level, BlockPos pos) {
        Held held = LEVELS.computeIfAbsent(level, key -> new Held());
        long key = pos.asLong();
        held.blocks.remove(key);
        held.blocks.add(key);
        if (held.blocks.size() > MOST) {
            Iterator<Long> eldest = held.blocks.iterator();
            eldest.next();
            eldest.remove();
        }
    }

    /** A generator in {@code level} changed: go through what is held on the level's next tick. */
    static void fieldsChanged(Level level) {
        Held held = level instanceof ServerLevel ? LEVELS.get(level) : null;
        if (held != null && !held.blocks.isEmpty()) {
            held.sweep = true;
        }
    }

    /** Whether the block at {@code pos} is one held and noted here. */
    public static boolean holds(Level level, BlockPos pos) {
        Held held = LEVELS.get(level);
        return held != null && held.blocks.contains(pos.asLong());
    }

    /**
     * Goes through the held blocks of {@code level} now: one that is no longer a falling block or a roofless stalactite, or has fallen, is forgotten; one whose spot
     * is not zero-G any more gets its tick back and is forgotten; the rest stay held. A block in a chunk that is not loaded waits.
     *
     * @return how many blocks were given their tick back
     */
    public static int sweep(ServerLevel level) {
        Held held = LEVELS.get(level);
        if (held == null) {
            return 0;
        }
        held.sweep = false;
        int ticked = 0;
        Iterator<Long> each = held.blocks.iterator();
        while (each.hasNext()) {
            BlockPos pos = BlockPos.of(each.next());
            if (!level.isLoaded(pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (!falls(level, pos, state)) {
                each.remove();
            } else if (!ZeroGravity.isZeroG(level, pos)) {
                level.scheduleTick(pos, state.getBlock(), DELAY);
                each.remove();
                ticked++;
            }
        }
        return ticked;
    }

    /**
     * Whether the block at {@code pos} would fall on its next tick: a falling block, or a stalactite with nothing to hang from (pointed
     * dripstone is no {@code FallingBlock}; its tick drops it whenever it runs, so one that hangs from something again is not ticked).
     */
    private static boolean falls(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof FallingBlock) {
            return true;
        }
        return state.getBlock() instanceof PointedDripstoneBlock && state.getValue(PointedDripstoneBlock.TIP_DIRECTION) == Direction.DOWN
                && !state.canSurvive(level, pos);
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level) {
            Held held = LEVELS.get(level);
            if (held != null && held.sweep) {
                sweep(level);
            }
        }
    }

    @SubscribeEvent
    static void onLevelUnload(LevelEvent.Unload event) {
        LEVELS.remove(event.getLevel());
    }
}
