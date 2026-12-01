package com.voidreclaimer.space;

import com.voidreclaimer.VoidReclaimer;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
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
        /** Blocks let loose and put back that fall by no {@link FallingBlock} tick (scaffolding, a Potato Cannon's block), with the block. */
        final Map<Long, Block> loose = new LinkedHashMap<>();
        /** Falling block entities read from disk, put back on the level's next tick ({@link #onEntityJoinLevel} says why not at once). */
        final List<FallingBlockEntity> read = new ArrayList<>();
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

    /**
     * {@link #onEntityJoinLevel} put {@code block} back at {@code pos} and cleared its tick: noted, so a field that lights over it later
     * gives the tick back and the block decides again whether it falls (scaffolding with nothing under it does), as a held sand does.
     */
    static void holdLoose(ServerLevel level, BlockPos pos, Block block) {
        Held held = LEVELS.computeIfAbsent(level, key -> new Held());
        long key = pos.asLong();
        held.loose.remove(key);
        held.loose.put(key, block);
        if (held.loose.size() > MOST) {
            Iterator<Long> eldest = held.loose.keySet().iterator();
            eldest.next();
            eldest.remove();
        }
    }

    /** A generator in {@code level} changed: go through what is held on the level's next tick. */
    static void fieldsChanged(Level level) {
        Held held = level instanceof ServerLevel ? LEVELS.get(level) : null;
        if (held != null && (!held.blocks.isEmpty() || !held.loose.isEmpty())) {
            held.sweep = true;
        }
    }

    /** Whether the block at {@code pos} is one held and noted here: a falling block whose tick was cancelled, or one let loose and put back. */
    public static boolean holds(Level level, BlockPos pos) {
        Held held = LEVELS.get(level);
        return held != null && (held.blocks.contains(pos.asLong()) || held.loose.containsKey(pos.asLong()));
    }

    /**
     * Goes through the held blocks of {@code level} now: one that is no longer a falling block or a roofless stalactite, or has fallen, is forgotten; one whose spot
     * is not zero-G any more gets its tick back and is forgotten; the rest stay held. A block let loose and put back is forgotten once
     * another block is in its place, and gets its tick back as a falling block does. A block in a chunk that is not loaded waits.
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
        Iterator<Map.Entry<Long, Block>> loose = held.loose.entrySet().iterator();
        while (loose.hasNext()) {
            Map.Entry<Long, Block> entry = loose.next();
            BlockPos pos = BlockPos.of(entry.getKey());
            if (!level.isLoaded(pos)) {
                continue;
            }
            if (!level.getBlockState(pos).is(entry.getValue())) {
                loose.remove();
            } else if (!ZeroGravity.isZeroG(level, pos)) {
                level.scheduleTick(pos, entry.getValue(), DELAY);
                loose.remove();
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

    /** Puts back the falling blocks read from disk since the last tick, before any of them has ticked as an entity. */
    @SubscribeEvent
    static void onLevelTickPre(LevelTickEvent.Pre event) {
        if (event.getLevel() instanceof ServerLevel level) {
            Held held = LEVELS.get(level);
            if (held == null || held.read.isEmpty()) {
                return;
            }
            List<FallingBlockEntity> read = new ArrayList<>(held.read);
            held.read.clear();
            for (FallingBlockEntity falling : read) {
                if (falling.isRemoved() || falling.level() != level) {
                    continue;
                }
                if (!level.isLoaded(falling.blockPosition())) {
                    // Its chunk is not whole yet: asked again on the next tick, until the entity goes with its chunk.
                    held.read.add(falling);
                } else if (putBack(level, falling)) {
                    falling.discard();
                }
            }
        }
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

    /**
     * A falling block let loose some other way than by a {@link FallingBlock}'s own tick (scaffolding with nothing to stand on, a block from
     * Create's Potato Cannon, a mod's own falling block) would drift off in zero-G as an entity and drop as an item after 30 seconds: it is
     * put back where it starts, as the block it carries, as {@code FallingBlockMixin} holds a falling block (2026-11-28). A block that
     * falls by its own tick would come loose again at once, so the tick its placing scheduled is cleared, and it is noted ({@link #holdLoose}):
     * a field that lights over it gives the tick back.
     *
     * <p>One read from disk (saved while it drifted, from before this was here or when every spot by it was taken) is put back too, but on
     * the level's next tick (falling-block-spot, 2026-12-01): NeoForge may send this event before the chunk it is read into is whole, and
     * setting a block then can stall the chunk's loading, so nothing in the world is read or set until the tick.
     */
    @SubscribeEvent
    static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof FallingBlockEntity falling) || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (event.loadedFromDisk()) {
            LEVELS.computeIfAbsent(level, key -> new Held()).read.add(falling);
        } else if (putBack(level, falling)) {
            event.setCanceled(true);
        }
    }

    /**
     * Puts the block {@code falling} carries back where it is, if that is zero-G: in its own spot, or, when that is taken, in the free
     * neighbour of it nearest the entity (falling-block-spot, 2026-12-01: a falling block summoned into a wall drifted off before).
     *
     * @return whether it was put back, so the entity is to go
     */
    static boolean putBack(ServerLevel level, FallingBlockEntity falling) {
        BlockState state = falling.getBlockState();
        BlockPos own = spot(level, falling);
        if (state.isAir() || !ZeroGravity.isZeroG(level, own)) {
            return false;
        }
        BlockPos pos = free(level, own, falling);
        if (pos == null) {
            return false;
        }
        // Letting go of a waterlogged block leaves its water behind (FallingBlockEntity.fall), so it takes the water back.
        if (state.hasProperty(BlockStateProperties.WATERLOGGED) && level.getFluidState(pos).isSourceOfType(Fluids.WATER)) {
            state = state.setValue(BlockStateProperties.WATERLOGGED, true);
        }
        level.setBlock(pos, state, Block.UPDATE_ALL);
        CompoundTag data = falling.blockData;
        BlockEntity entity = data == null ? null : level.getBlockEntity(pos);
        if (entity != null) {
            // As a falling block that lands does it: what it carried goes over what the new block entity starts with.
            CompoundTag tag = entity.saveWithoutMetadata(level.registryAccess());
            tag.merge(data);
            entity.loadWithComponents(tag, level.registryAccess());
            entity.setChanged();
        }
        if (!(state.getBlock() instanceof FallingBlock)) {
            level.getBlockTicks().clearArea(new BoundingBox(pos));
            holdLoose(level, pos, state.getBlock());
        }
        return true;
    }

    /**
     * Where the block goes: {@code own} if it is free, else the loaded, zero-G, free one of its six neighbours whose middle is nearest the
     * entity's, or none. A spot aboard a ship is only ever named when it is free ({@link #spot}), so the neighbours are only looked for in
     * the world, where the entity is.
     */
    private static BlockPos free(ServerLevel level, BlockPos own, FallingBlockEntity falling) {
        if (level.getBlockState(own).canBeReplaced()) {
            return own;
        }
        Vec3 middle = falling.position().add(0.0, falling.getBbHeight() / 2.0, 0.0);
        List<BlockPos> beside = new ArrayList<>(6);
        for (Direction side : Direction.values()) {
            beside.add(own.relative(side));
        }
        beside.sort(Comparator.comparingDouble(next -> next.getCenter().distanceToSqr(middle)));
        for (BlockPos next : beside) {
            if (level.isLoaded(next) && level.getBlockState(next).canBeReplaced() && ZeroGravity.isZeroG(level, next)) {
                return next;
            }
        }
        return null;
    }

    /**
     * Where a falling block entity let loose starts, as a block: its own block, or, for one let loose aboard a ship, the place in that
     * ship's plot it came from. Sable moves every new entity whose type isn't tagged {@code sable:retain_in_sub_level} out of a ship's
     * plot into the world, a falling block's too, at the head of {@code ServerLevel.addFreshEntity} and so before this event: it places
     * the entity's middle by the ship's pose and keeps its feet that far below it ({@code EntitySubLevelUtil.kickEntity}, read as names
     * with javap, 2026-11-28). Undone here, so a block let loose on a ship goes back on the ship, not into the world where its hull is.
     * Any spot that is free within a block of a ship's own block bounds counts, so a falling block let loose in the world inside a hull's
     * box is put aboard too. The block more is the block itself: it has left its place by the time Sable moves it, and with it the bounds
     * may have shrunk off its cell (a block on a deck one block deep).
     */
    static BlockPos spot(ServerLevel level, FallingBlockEntity falling) {
        Vec3 at = falling.position();
        Vec3 middle = new Vec3(0.0, falling.getBbHeight() / 2.0, 0.0);
        for (SubLevelAccess access : SableCompanion.INSTANCE.getAllIntersecting(level, new BoundingBox3d(new AABB(at, at).inflate(1.0E-3)))) {
            if (!(access instanceof SubLevel ship) || ship.getPlot() == null) {
                continue;
            }
            Vec3 local = access.logicalPose().transformPositionInverse(at.add(middle)).subtract(middle);
            // Its feet are on its block's floor; a quarter up keeps a hair of rounding from naming the block under it.
            BlockPos aboard = BlockPos.containing(local.x, local.y + 0.25, local.z);
            BoundingBox3ic blocks = ship.getPlot().getBoundingBox();
            if (blocks != null && blocks.minX() <= blocks.maxX() && aboard.getX() >= blocks.minX() - 1 && aboard.getX() <= blocks.maxX() + 1
                    && aboard.getY() >= blocks.minY() - 1 && aboard.getY() <= blocks.maxY() + 1
                    && aboard.getZ() >= blocks.minZ() - 1 && aboard.getZ() <= blocks.maxZ() + 1
                    && level.getBlockState(aboard).canBeReplaced()) {
                return aboard;
            }
        }
        return falling.blockPosition();
    }

    @SubscribeEvent
    static void onLevelUnload(LevelEvent.Unload event) {
        LEVELS.remove(event.getLevel());
    }
}
