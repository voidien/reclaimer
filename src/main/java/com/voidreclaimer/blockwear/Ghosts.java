package com.voidreclaimer.blockwear;

import com.voidreclaimer.Config;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.sublevel.SubLevelObserver;
import dev.ryanhcode.sable.platform.SableEventPlatform;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Ghosts (block wear PR 6a, {@code docs/design/plans.md}, "Block wear and repair"): a block broken aboard a vessel by a crash, a debris
 * rock or wear past failing leaves a ghost, its vessel's id, its place in the vessel's own blocks and its state (whole, for a block that
 * wears), kept in the level's saved data by vessel, so the Swarm (6c) or a drone (7) can put it back. A ghost goes when its place is
 * filled, when it no longer reaches a block of its vessel, touching one or through other ghosts (the vessel split there: Sable says
 * nothing of a split), and with its vessel when Sable removes the vessel for good (a vessel merged into another is removed). A vessel keeps at most
 * {@code blockWear.mostGhosts}, the oldest going first. A state is kept as it was written, so the ghost of a block from a mod that is gone
 * stays and is read again when the mod is back.
 */
@net.neoforged.fml.common.EventBusSubscriber(modid = com.voidreclaimer.VoidReclaimer.MOD_ID)
public final class Ghosts {
    private static final String NAME = "void_reclaimer_ghosts";
    /** Vessels Sable removed for good, by level, forgotten at the level's next tick (Sable's observer is no place to write). */
    private static final Map<ServerLevel, Set<UUID>> REMOVED = Collections.synchronizedMap(new WeakHashMap<>());

    private Ghosts() {}

    /** Called when the mod is constructed: Sable says which vessels are removed for good, and which only unload (their ghosts stay). */
    public static void init() {
        SableEventPlatform.INSTANCE.onSubLevelContainerReady((level, container) -> {
            if (level instanceof ServerLevel server) {
                container.addObserver(new SubLevelObserver() {
                    @Override
                    public void onSubLevelRemoved(SubLevel ship, SubLevelRemovalReason reason) {
                        if (reason == SubLevelRemovalReason.REMOVED) {
                            REMOVED.computeIfAbsent(server, key -> ConcurrentHashMap.newKeySet()).add(ship.getUniqueId());
                        }
                    }
                });
            }
        });
    }

    /** The level's ghosts: for each vessel, its places (as longs) and the states written there, oldest first. */
    static final class Data extends SavedData {
        final Map<UUID, LinkedHashMap<Long, CompoundTag>> byVessel = new HashMap<>();

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag vessels = new ListTag();
            byVessel.forEach((vessel, ghosts) -> {
                if (ghosts.isEmpty()) {
                    return;
                }
                CompoundTag entry = new CompoundTag();
                entry.putUUID("vessel", vessel);
                ListTag list = new ListTag();
                ghosts.forEach((pos, state) -> {
                    CompoundTag ghost = new CompoundTag();
                    ghost.putLong("pos", pos);
                    ghost.put("state", state.copy());
                    list.add(ghost);
                });
                entry.put("ghosts", list);
                vessels.add(entry);
            });
            tag.put("vessels", vessels);
            return tag;
        }

        static Data load(CompoundTag tag) {
            Data data = new Data();
            for (Tag element : tag.getList("vessels", Tag.TAG_COMPOUND)) {
                CompoundTag entry = (CompoundTag) element;
                if (!entry.hasUUID("vessel")) {
                    continue;
                }
                LinkedHashMap<Long, CompoundTag> ghosts = new LinkedHashMap<>();
                for (Tag one : entry.getList("ghosts", Tag.TAG_COMPOUND)) {
                    CompoundTag ghost = (CompoundTag) one;
                    // An entry with no place can't be put back anywhere: it is skipped, not read as the world's middle.
                    if (ghost.contains("pos", Tag.TAG_LONG) && ghost.contains("state", Tag.TAG_COMPOUND)) {
                        ghosts.put(ghost.getLong("pos"), ghost.getCompound("state"));
                    }
                }
                data.byVessel.put(entry.getUUID("vessel"), ghosts);
            }
            return data;
        }
    }

    private static final SavedData.Factory<Data> FACTORY = new SavedData.Factory<>(Data::new, (tag, registries) -> Data.load(tag), null);

    /** Forgets the ghosts of the vessels Sable removed for good, each server tick of a level that has any: none outlives its vessel in the save. */
    @net.neoforged.bus.api.SubscribeEvent
    static void onLevelTick(net.neoforged.neoforge.event.tick.LevelTickEvent.Post event) {
        long started = com.voidreclaimer.debug.TickCost.start();
        levelTick(event);
        com.voidreclaimer.debug.TickCost.end(com.voidreclaimer.debug.TickCost.GHOSTS, started);
    }

    private static void levelTick(net.neoforged.neoforge.event.tick.LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level) {
            Set<UUID> removed = REMOVED.get(level);
            if (removed != null && !removed.isEmpty()) {
                data(level);
            }
        }
    }

    /** The level's ghosts, with the vessels Sable has removed since the last look forgotten. */
    private static Data data(ServerLevel level) {
        Data data = level.getDataStorage().computeIfAbsent(FACTORY, NAME);
        Set<UUID> removed = REMOVED.get(level);
        if (removed != null && !removed.isEmpty()) {
            for (Iterator<UUID> it = removed.iterator(); it.hasNext(); ) {
                if (data.byVessel.remove(it.next()) != null) {
                    data.setDirty();
                }
                it.remove();
            }
        }
        return data;
    }

    /**
     * Breaks the block at {@code pos}, as {@code destroyBlock} does (dropping its loot when {@code drop}, by {@code by}), and when it was
     * aboard a vessel, is gone, and the vessel is still there, leaves its ghost. A block in {@code #void_reclaimer:leaves_no_ghost} (rock)
     * or one that can be replaced (fire, plants) leaves none, and a block of the vessel beside it that the break pops off (a torch, a
     * door's other half) leaves its own. Every break by a crash, a debris rock, a black hole's tides or wear past
     * failing goes through here. A block of two halves struck on its second (a door's top) breaks as from its first, which takes the
     * other with it: the first is the one it is put back from.
     */
    public static void breakLeaving(ServerLevel level, BlockPos struck, boolean drop, @Nullable Entity by) {
        BlockPos first = firstHalf(struck, level.getBlockState(struck));
        BlockPos pos = first != null && isFirst(level, first, level.getBlockState(struck)) ? first : struck;
        BlockState state = level.getBlockState(pos);
        UUID vessel = ghostly(state) ? Ships.idAt(level, pos) : null;
        // What the break may pop off with it (a torch on it, a door's half on it), each a block of the same vessel that would leave a ghost.
        Map<BlockPos, BlockState> around = new LinkedHashMap<>();
        if (vessel != null) {
            for (Direction side : Direction.values()) {
                BlockPos next = pos.relative(side);
                BlockState there = level.getBlockState(next);
                if (ghostly(there) && Ships.sameShipAt(level, next, vessel)) {
                    around.put(next, there);
                }
            }
        }
        CompoundTag data = vessel != null && state.is(com.voidreclaimer.registry.ModTags.GHOST_KEEPS_DATA) ? com.voidreclaimer.station.BayCopies.blockData(level, pos) : null;
        BlockPos second = secondHalf(pos, state);
        // Popped off by its first half, the second drops its own loot whatever this break says, and a bed's item is its head's.
        boolean quiet = !drop && second != null && level.getBlockState(second).is(state.getBlock());
        if (quiet) {
            level.setBlock(second, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
        }
        level.destroyBlock(pos, drop, by);
        if (quiet) {
            level.blockUpdated(second, state.getBlock());
            Blocks.AIR.defaultBlockState().updateNeighbourShapes(level, second, Block.UPDATE_ALL);
        }
        // A vessel the break emptied may be gone now: its ghost would outlive it.
        if (level.getBlockState(pos).isAir() && Ships.sameShipAt(level, pos, vessel)) {
            leave(level, vessel, pos, BlockWear.whole(state), data);
            // A block that lost its support with it leaves its ghost too, so the hull's ghosts and the Swarm put it back (L170). Only one
            // that could not stand there now: a block gone for another reason (a part split off to a vessel of its own) leaves none.
            // The second half of a two-half block goes with its first, whatever it says it could stand on.
            around.forEach((next, there) -> {
                if (level.getBlockState(next).isAir() && (next.equals(second) || !there.canSurvive(level, next))) {
                    leave(level, vessel, next, BlockWear.whole(there));
                }
            });
        }
    }

    /**
     * Where the first half of a two-half block stands, for a second half {@code state} at {@code pos}: under a door's top, at the foot of
     * a bed's head. The first half's own placing puts the second there, for the one item both cost. Null for any other block.
     */
    @Nullable
    public static BlockPos firstHalf(BlockPos pos, BlockState state) {
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            return state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER ? pos.below() : null;
        }
        if (state.hasProperty(BlockStateProperties.BED_PART) && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return state.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD
                    ? pos.relative(state.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite()) : null;
        }
        return null;
    }

    /** Where the second half of a two-half block goes, for its first half {@code state} at {@code pos}, or null for any other block. */
    @Nullable
    public static BlockPos secondHalf(BlockPos pos, BlockState state) {
        if (firstHalf(pos, state) != null) {
            return null;
        }
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            return pos.above();
        }
        return state.hasProperty(BlockStateProperties.BED_PART) && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                ? pos.relative(state.getValue(BlockStateProperties.HORIZONTAL_FACING)) : null;
    }

    /** What a body would bump into once the ghost {@code state} is put back at {@code pos}, from that place's corner: both halves of a two-half block. */
    public static VoxelShape wouldFill(ServerLevel level, BlockPos pos, BlockState state) {
        VoxelShape shape = state.getCollisionShape(level, pos);
        BlockPos second = secondHalf(pos, state);
        if (second == null) {
            return shape;
        }
        BlockState other = state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) ? state.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER)
                : state.setValue(BlockStateProperties.BED_PART, BedPart.HEAD);
        BlockPos off = second.subtract(pos);
        return Shapes.or(shape, other.getCollisionShape(level, second).move(off.getX(), off.getY(), off.getZ()));
    }

    /**
     * Whether a ghost is a second half whose first does not stand: it is shown, and is neither work nor an item of its own, for it comes
     * back with the first.
     */
    public static boolean comesWithItsOther(ServerLevel level, BlockPos pos, BlockState state) {
        BlockPos first = firstHalf(pos, state);
        return first != null && !(level.isLoaded(first) && isFirst(level, first, state));
    }

    /** Whether the first half of the block {@code second} is of stands at {@code first}: one more second half there, a door's top under another, is none. */
    private static boolean isFirst(ServerLevel level, BlockPos first, BlockState second) {
        BlockState there = level.getBlockState(first);
        return there.is(second.getBlock()) && firstHalf(first, there) == null;
    }

    /** Whether a break of {@code state} aboard a vessel leaves a ghost: not air, rock ({@code #void_reclaimer:leaves_no_ghost}) or a block that can be replaced. */
    private static boolean ghostly(BlockState state) {
        return !(state.isAir() || state.canBeReplaced() || state.is(com.voidreclaimer.registry.ModTags.LEAVES_NO_GHOST));
    }

    /** Whether {@code state} broken aboard a vessel would leave a ghost (a Repair Bay's copy keeps only those, bay-copy). */
    public static boolean leavesAGhost(BlockState state) {
        return ghostly(state);
    }

    /** For a test, or a pack's own tool: leaves a ghost of a state as saved, which may be a block no mod here knows. */
    public static void leaveSaved(ServerLevel level, UUID vessel, BlockPos pos, CompoundTag state) {
        Data data = data(level);
        data.byVessel.computeIfAbsent(vessel, id -> new LinkedHashMap<>()).put(pos.asLong(), state.copy());
        data.setDirty();
    }

    /** Leaves the ghost of {@code state} at {@code pos} of {@code vessel}, the newest; a vessel over its most loses its oldest. */
    public static void leave(ServerLevel level, UUID vessel, BlockPos pos, BlockState state) {
        leave(level, vessel, pos, state, null);
    }

    /** With the block data it is put back with ({@link #BLOCK_DATA}), or none. */
    private static void leave(ServerLevel level, UUID vessel, BlockPos pos, BlockState state, @Nullable CompoundTag held) {
        Data data = data(level);
        LinkedHashMap<Long, CompoundTag> ghosts = data.byVessel.computeIfAbsent(vessel, id -> new LinkedHashMap<>());
        CompoundTag ghost = NbtUtils.writeBlockState(state);
        if (held != null) {
            ghost.put(BLOCK_DATA, held);
        }
        ghosts.remove(pos.asLong());
        ghosts.put(pos.asLong(), ghost);
        int most = Config.BLOCK_WEAR_MOST_GHOSTS.get();
        for (Iterator<Long> it = ghosts.keySet().iterator(); ghosts.size() > most && it.hasNext(); ) {
            it.next();
            it.remove();
        }
        data.setDirty();
    }

    /** A ghost that stands and is shown. */
    public static final String STANDING = "standing";
    /** A ghost whose place is filled: the next look drops it. */
    public static final String FILLED = "its place is filled, so the next look drops it";
    /** A ghost that reaches no block of its vessel: the next look drops it. */
    public static final String CUT_OFF = "it reaches no block of its ship, so the next look drops it";
    /** A ghost where its vessel isn't loaded, or isn't now: kept, not judged and not shown. */
    public static final String UNSEEN = "its ship isn't loaded there: kept, not shown";
    /** A ghost whose block can't be read (its mod is gone): kept as saved, not shown. */
    public static final String UNREAD = "its block can't be read: kept, not shown";

    /** The second half of a two-half block (a door's top) whose first half is no ghost and doesn't stand: the next look drops it. */
    public static final String HALVED = "half a block whose other half is gone, so the next look drops it";

    /** What a look makes of one ghost ({@link #STANDING}, {@link #FILLED}, ...), and its block when it stands. */
    public record Verdict(BlockPos pos, String verdict, @Nullable BlockState state) {
        public boolean standing() {
            return state != null;
        }
    }

    /**
     * The ghosts of {@code vessel} still standing, by place, in the order they were left. A ghost whose place is filled goes; so does one
     * that no longer reaches a block of the vessel, touching one or through other ghosts that do (a split off part's ghosts, or a hole
     * left alone when all round it went with nothing to hang from). One where its vessel isn't loaded (or isn't now) is kept and not shown, and so is one
     * whose block can't be read (its mod is gone).
     */
    public static Map<BlockPos, BlockState> of(ServerLevel level, UUID vessel) {
        Map<BlockPos, BlockState> standing = new LinkedHashMap<>();
        for (Verdict ghost : judge(level, vessel, true)) {
            if (ghost.standing()) {
                standing.put(ghost.pos(), ghost.state());
            }
        }
        return standing;
    }

    /**
     * Every ghost {@code vessel} keeps, in the order they were left, with what {@link #of} makes of it, none dropped: for
     * {@code debug ghosts}, which so shows why a ghost goes before it goes.
     */
    public static java.util.List<Verdict> verdicts(ServerLevel level, UUID vessel) {
        return judge(level, vessel, false);
    }

    /** Each ghost's verdict; with {@code drop}, the filled and the cut off go, as {@link #of} does. */
    private static java.util.List<Verdict> judge(ServerLevel level, UUID vessel, boolean drop) {
        Data data = data(level);
        LinkedHashMap<Long, CompoundTag> ghosts = data.byVessel.get(vessel);
        java.util.List<Verdict> verdicts = new java.util.ArrayList<>();
        if (ghosts == null) {
            return verdicts;
        }
        // Whose blocks each chunk holds, looked up once a chunk: a ghost is judged only where its own vessel is loaded.
        Map<Long, Optional<UUID>> owners = new HashMap<>();
        // The open places: the vessel's, and still empty. A filled place's ghost goes.
        Set<Long> open = new java.util.HashSet<>();
        Set<Long> filled = new java.util.HashSet<>();
        for (long place : ghosts.keySet()) {
            BlockPos pos = BlockPos.of(place);
            if (!vessel.equals(owner(level, pos, owners))) {
                continue;
            }
            (level.getBlockState(pos).isAir() ? open : filled).add(place);
        }
        // Those that reach a block of the vessel: from each one touching a block, on through the open places beside it.
        Set<Long> reached = new java.util.HashSet<>();
        java.util.ArrayDeque<Long> next = new java.util.ArrayDeque<>();
        for (long place : open) {
            if (touchesABlock(level, BlockPos.of(place), vessel, owners)) {
                reached.add(place);
                next.add(place);
            }
        }
        while (!next.isEmpty()) {
            BlockPos pos = BlockPos.of(next.poll());
            for (Direction side : Direction.values()) {
                long beside = pos.relative(side).asLong();
                if (open.contains(beside) && reached.add(beside)) {
                    next.add(beside);
                }
            }
        }
        var blocks = level.holderLookup(Registries.BLOCK);
        for (Iterator<Map.Entry<Long, CompoundTag>> it = ghosts.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Long, CompoundTag> ghost = it.next();
            BlockPos pos = BlockPos.of(ghost.getKey());
            String verdict;
            BlockState state = null;
            if (filled.contains(ghost.getKey()) || open.contains(ghost.getKey()) && !reached.contains(ghost.getKey())) {
                verdict = filled.contains(ghost.getKey()) ? FILLED : CUT_OFF;
                if (drop) {
                    it.remove();
                    data.setDirty();
                }
            } else if (!open.contains(ghost.getKey())) {
                verdict = UNSEEN;
            } else {
                BlockState read = read(blocks, ghost.getValue());
                state = read != null && !read.isAir() ? read : null;
                verdict = state != null ? STANDING : UNREAD;
                BlockPos first = state == null ? null : firstHalf(pos, state);
                // A second half alone, its first neither standing nor a ghost, has nothing to come back with.
                if (first != null && !ghosts.containsKey(first.asLong()) && comesWithItsOther(level, pos, state)) {
                    verdict = HALVED;
                    state = null;
                    if (drop) {
                        it.remove();
                        data.setDirty();
                    }
                }
            }
            verdicts.add(new Verdict(pos, verdict, state));
        }
        if (drop && ghosts.isEmpty()) {
            data.byVessel.remove(vessel);
        }
        return verdicts;
    }

    /** The vessel whose blocks hold {@code pos}'s chunk, or null (the world, a plot no vessel holds now, or one not loaded). */
    @Nullable
    private static UUID owner(ServerLevel level, BlockPos pos, Map<Long, Optional<UUID>> owners) {
        return owners.computeIfAbsent(net.minecraft.world.level.ChunkPos.asLong(pos),
                chunk -> Optional.ofNullable(level.isLoaded(pos) ? Ships.idAt(level, pos) : null)).orElse(null);
    }

    /**
     * Whether a block of {@code vessel} touches {@code pos}. A place beside it that isn't loaded counts as touching, so a ghost is never
     * dropped for what can't be seen; a block of another vessel next door (plots adjoin) does not.
     */
    private static boolean touchesABlock(ServerLevel level, BlockPos pos, UUID vessel, Map<Long, Optional<UUID>> owners) {
        for (Direction side : Direction.values()) {
            BlockPos beside = pos.relative(side);
            if (!level.isLoaded(beside)) {
                return true;
            }
            if (!level.getBlockState(beside).isAir() && vessel.equals(owner(level, beside, owners))) {
                return true;
            }
        }
        return false;
    }

    /** A ghost's state, or null when it can't be read now (its mod is gone, or the entry is broken): it is kept as saved. */
    @Nullable
    private static BlockState read(net.minecraft.core.HolderGetter<net.minecraft.world.level.block.Block> blocks, CompoundTag state) {
        try {
            return NbtUtils.readBlockState(blocks, state);
        } catch (RuntimeException unreadable) {
            return null;
        }
    }

    /**
     * The ghost at {@code pos} that can be filled now, aboard whatever vessel is there (the Swarm's refill, 6c): kept, its place empty, and
     * beside a block of its vessel, so a refill always builds against the hull; a ghost hanging on other ghosts waits until one beside it
     * is filled. One place only, never the vessel's whole list. A place found filled drops its ghost; a block that can't be read is empty.
     * A two-half block is filled from its first half, once both places are empty and either is beside the hull; its second half comes with it.
     */
    public static Optional<BlockState> fillable(ServerLevel level, BlockPos pos) {
        UUID vessel = Ships.idAt(level, pos);
        Data data = data(level);
        LinkedHashMap<Long, CompoundTag> ghosts = vessel == null ? null : data.byVessel.get(vessel);
        CompoundTag saved = ghosts == null ? null : ghosts.get(pos.asLong());
        if (saved == null) {
            return Optional.empty();
        }
        if (!level.getBlockState(pos).isAir()) {
            ghosts.remove(pos.asLong());
            data.setDirty();
            return Optional.empty();
        }
        BlockState state = read(level.holderLookup(Registries.BLOCK), saved);
        if (state == null || state.isAir() || comesWithItsOther(level, pos, state)) {
            return Optional.empty();
        }
        BlockPos second = secondHalf(pos, state);
        if (second != null && !(level.isLoaded(second) && level.getBlockState(second).isAir())) {
            return Optional.empty(); // its placing would write over what stands there
        }
        return besideItsHull(level, pos, vessel) || second != null && besideItsHull(level, second, vessel) ? Optional.of(state) : Optional.empty();
    }

    private static boolean besideItsHull(ServerLevel level, BlockPos pos, UUID vessel) {
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            if (level.isLoaded(next) && !level.getBlockState(next).isAir() && Ships.sameShipAt(level, next, vessel)) {
                return true;
            }
        }
        return false;
    }

    /**
     * The key of a ghost's tag that holds the block entity data a Repair Bay's copy kept for it (bay-copy-saved), or that a block in
     * {@code #void_reclaimer:ghost_keeps_data} had as it broke: placed with the block that fills it ({@link #keptData}). Beside the state's own keys, which {@code NbtUtils.readBlockState} reads past.
     */
    public static final String BLOCK_DATA = "vr_block_data";

    /** Drops the ghost at {@code pos} of {@code vessel}, if there is one: it was filled. */
    public static void fill(ServerLevel level, UUID vessel, BlockPos pos) {
        Data data = data(level);
        LinkedHashMap<Long, CompoundTag> ghosts = data.byVessel.get(vessel);
        if (ghosts != null && ghosts.remove(pos.asLong()) != null) {
            data.setDirty();
        }
    }

    /**
     * The block data the ghost at {@code pos} carries ({@link #BLOCK_DATA}), for the block that fills it to be placed with
     * ({@code BlockHelper.placeSchematicBlock}) and paid by ({@code ItemRequirement}), or null: none, or a tag that block's own load can't
     * read now (a mod changed since the copy), when the block goes back blank. A copy.
     */
    @javax.annotation.Nullable
    public static CompoundTag keptData(ServerLevel level, BlockPos pos, BlockState want) {
        return keptData(level, Ships.idAt(level, pos), pos, want);
    }

    /** As {@link #keptData(ServerLevel, BlockPos, BlockState)}, of a vessel already known, which may not be loaded there. */
    @javax.annotation.Nullable
    private static CompoundTag keptData(ServerLevel level, @Nullable UUID vessel, BlockPos pos, BlockState want) {
        LinkedHashMap<Long, CompoundTag> ghosts = vessel == null ? null : data(level).byVessel.get(vessel);
        CompoundTag ghost = ghosts == null ? null : ghosts.get(pos.asLong());
        if (ghost == null || !ghost.contains(BLOCK_DATA, net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            return null;
        }
        CompoundTag kept = ghost.getCompound(BLOCK_DATA).copy();
        // The safe part a block writes of itself has no id, and loadStatic reads nothing without one.
        if (!kept.contains("id") && want.getBlock() instanceof net.minecraft.world.level.block.EntityBlock made
                && made.newBlockEntity(pos, want) instanceof net.minecraft.world.level.block.entity.BlockEntity blank) {
            kept.putString("id", String.valueOf(net.minecraft.world.level.block.entity.BlockEntityType.getKey(blank.getType())));
        }
        // Read as the block would be, first: BlockEntity.loadStatic logs and answers null for a tag that throws, where a load in place would not.
        return net.minecraft.world.level.block.entity.BlockEntity.loadStatic(pos, want, kept, level.registryAccess()) == null ? null : kept;
    }

    /** What {@code vessel}'s ghost of {@code want} at {@code pos} costs, with the data it keeps. */
    public static com.simibubi.create.content.schematics.requirement.ItemRequirement needs(ServerLevel level, @Nullable UUID vessel, BlockPos pos, BlockState want) {
        return needs(level, pos, want, keptData(level, vessel, pos, want));
    }

    /** What filling the ghost at {@code pos} with {@code want} costs: the block, and what its kept data holds, as Create counts it. */
    public static com.simibubi.create.content.schematics.requirement.ItemRequirement needs(ServerLevel level, BlockPos pos, BlockState want,
            @javax.annotation.Nullable CompoundTag kept) {
        return com.simibubi.create.content.schematics.requirement.ItemRequirement.of(want,
                kept == null ? null : net.minecraft.world.level.block.entity.BlockEntity.loadStatic(pos, want, kept, level.registryAccess()));
    }

    /**
     * A cheap mark of {@code vessel}'s ghosts as kept now, by their places: it changes when one is left, filled or dropped, so
     * {@link GhostSync} sends them again only then. 0 for none.
     */
    public static int signature(ServerLevel level, UUID vessel) {
        LinkedHashMap<Long, CompoundTag> ghosts = data(level).byVessel.get(vessel);
        return ghosts == null || ghosts.isEmpty() ? 0 : 31 * ghosts.size() + ghosts.keySet().hashCode();
    }

    /** One place of {@code vessel}'s ghosts, the oldest, as kept, or null: where to find the vessel (its plot). */
    @Nullable
    public static BlockPos anyPlace(ServerLevel level, UUID vessel) {
        LinkedHashMap<Long, CompoundTag> ghosts = data(level).byVessel.get(vessel);
        return ghosts == null || ghosts.isEmpty() ? null : BlockPos.of(ghosts.keySet().iterator().next());
    }

    /** The places of {@code vessel}'s ghosts as kept, none read or dropped: cheap, for the Swarm to find those in its reach. */
    public static java.util.List<BlockPos> places(ServerLevel level, UUID vessel) {
        LinkedHashMap<Long, CompoundTag> ghosts = data(level).byVessel.get(vessel);
        return ghosts == null ? java.util.List.of() : ghosts.keySet().stream().map(BlockPos::of).toList();
    }

    /** How many ghosts each vessel of the level keeps, as saved, none dropped (for {@code debug ghosts} and the tests). */
    public static Map<UUID, Integer> counts(ServerLevel level) {
        Map<UUID, Integer> counts = new LinkedHashMap<>();
        data(level).byVessel.forEach((vessel, ghosts) -> {
            if (!ghosts.isEmpty()) {
                counts.put(vessel, ghosts.size());
            }
        });
        return counts;
    }

    /** The ghosts of {@code vessel} as saved, place and block state tag, none dropped and none read (the restart test). */
    public static Map<BlockPos, CompoundTag> raw(ServerLevel level, UUID vessel) {
        Map<BlockPos, CompoundTag> out = new LinkedHashMap<>();
        LinkedHashMap<Long, CompoundTag> ghosts = data(level).byVessel.get(vessel);
        if (ghosts != null) {
            ghosts.forEach((pos, state) -> out.put(BlockPos.of(pos), state.copy()));
        }
        return out;
    }

    /** Forgets every ghost of {@code vessel} ({@code debug ghosts clear}, and the tests). */
    public static void forget(ServerLevel level, UUID vessel) {
        Data data = data(level);
        if (data.byVessel.remove(vessel) != null) {
            data.setDirty();
        }
    }
}
