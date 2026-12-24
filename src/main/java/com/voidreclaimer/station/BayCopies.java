package com.voidreclaimer.station;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.blockwear.Ghosts;
import com.voidreclaimer.ship.MovingParts;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.sublevel.SubLevelObserver;
import dev.ryanhcode.sable.platform.SableEventPlatform;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The copies Repair Bays keep of the vessels they hold (crash plan PR 9, bay-copy), in the level's saved data, one a vessel by its id,
 * whichever bay took it. When a bay takes hold of a vessel ({@link #taken}): with no ghosts, no cracked block and nothing owed, it takes
 * (or takes again) the vessel's copy, so a change its builder made since counts as the vessel now; with damage and a copy, each block of
 * the copy the vessel lacks now, and that is no ghost already, becomes a ghost ({@code Ghosts.leaveSaved}), so whatever puts ghosts back
 * (the Swarm, a repair drone, the bay's own work) puts back the pieces that broke off, whose own ghosts went with the split. The pieces
 * stay vessels of their own. Written when taken or changed, never each tick; dropped when Sable removes the vessel for good (one that
 * only unloads keeps it). Any vessel gets one, however big (no cap: the owner's answer of 2026-12-19). {@link BayCopy} is the pure part.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class BayCopies {
    private static final String NAME = "void_reclaimer_bay_copies";
    /** Vessels Sable removed for good, by level, forgotten at the level's next tick (Sable's observer is no place to write). */
    private static final Map<ServerLevel, Set<UUID>> REMOVED = Collections.synchronizedMap(new WeakHashMap<>());

    private BayCopies() {}

    /** The key NeoForge saves a block entity's attachments under: never copied. */
    static final String ATTACHMENTS = "neoforge:attachments";

    /** What a hold did with the vessel's copy. */
    public enum Kind {
        /** Undamaged: its copy was taken, or taken again. */
        SAVED,
        /** Damaged, with a copy: {@code blocks} missing blocks became ghosts. */
        MARKED,
        /** Damaged, with no copy: nothing to put back from. */
        NO_COPY,
        /**
         * Damaged, with a copy, but holding fewer of the copied blocks than it lacks: perhaps a piece that kept the id when Sable split the
         * ship. Nothing is marked and the copy is kept as it was.
         */
        SPLIT
    }

    /** What {@link #taken} did, and how many blocks: the copy's on {@code SAVED}, the ghosts left on {@code MARKED}. */
    public record Outcome(Kind kind, int blocks) {}

    /** Called when the mod is constructed: Sable says which vessels are removed for good, and which only unload (their copies stay). */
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

    /** The level's copies, by vessel. */
    static final class Data extends SavedData {
        final Map<UUID, BayCopy> copies = new LinkedHashMap<>();

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag list = new ListTag();
            copies.forEach((vessel, copy) -> list.add(copy.save(vessel)));
            tag.put("copies", list);
            return tag;
        }

        static Data load(CompoundTag tag) {
            Data data = new Data();
            data.copies.putAll(BayCopy.load(tag.getList("copies", Tag.TAG_COMPOUND)));
            return data;
        }
    }

    private static final SavedData.Factory<Data> FACTORY = new SavedData.Factory<>(Data::new, (tag, registries) -> Data.load(tag), null);

    /** Forgets the copies of the vessels Sable removed for good, at the next tick of a level that has any. */
    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level) {
            Set<UUID> removed = REMOVED.get(level);
            if (removed != null && !removed.isEmpty()) {
                data(level);
            }
        }
    }

    /** The level's copies, with the vessels Sable has removed since the last look forgotten. */
    private static Data data(ServerLevel level) {
        Data data = level.getDataStorage().computeIfAbsent(FACTORY, NAME);
        Set<UUID> removed = REMOVED.get(level);
        if (removed != null && !removed.isEmpty()) {
            for (Iterator<UUID> it = removed.iterator(); it.hasNext(); ) {
                if (data.copies.remove(it.next()) != null) {
                    data.setDirty();
                }
                it.remove();
            }
        }
        return data;
    }

    /** {@code vessel}'s copy, as saved, or none. */
    public static Optional<BayCopy> of(ServerLevel level, UUID vessel) {
        return Optional.ofNullable(data(level).copies.get(vessel));
    }

    /** Keeps {@code copy} as {@code vessel}'s (the restart test, and a pack's own tool). */
    public static void put(ServerLevel level, UUID vessel, BayCopy copy) {
        Data data = data(level);
        data.copies.put(vessel, copy);
        data.setDirty();
    }

    /** Forgets {@code vessel}'s copy (the tests). */
    public static void forget(ServerLevel level, UUID vessel) {
        Data data = data(level);
        if (data.copies.remove(vessel) != null) {
            data.setDirty();
        }
    }

    /**
     * A Repair Bay has just taken hold of {@code ship}. Undamaged (no ghost, no block cracked, nothing owed): its copy is taken again,
     * keeping the old copy's blocks whose mod is gone and those a contraption aboard is moving. Damaged, with a copy: the copy's blocks it lacks now become ghosts, up to the room
     * its ghosts have ({@code blockWear.mostGhosts}), nearest the hull first; what did not fit is owed to the next hold; a vessel holding
     * fewer of the copied blocks than it lacks may be a scrap piece that kept the id in a split, and is not marked ({@link Kind#SPLIT}).
     * A block a contraption aboard is moving (a turning propeller) is not lacked: it lands there again.
     * A docked visitor's blocks (a Docking Clamp moves them into the host's plot) are never copied: they leave with it. Reads only loaded
     * chunks: a copied place in one not loaded is left for now. At most one walk of the vessel's blocks, once a hold.
     */
    public static Outcome taken(ServerLevel level, ServerSubLevel ship) {
        return taken(level, ship, true);
    }

    /**
     * {@link #taken(ServerLevel, ServerSubLevel)}, but with {@code mayMark} false a damaged vessel's missing blocks are not marked: it
     * answers {@link Kind#MARKED} with none, its copy and owed left as they were (the Repair Bay's done look marks at most once a hold).
     */
    public static Outcome taken(ServerLevel level, ServerSubLevel ship, boolean mayMark) {
        UUID id = ship.getUniqueId();
        Data data = data(level);
        BayCopy copy = data.copies.get(id);
        // The standing ghosts: a look first drops those filled or cut off, so a ghost already put back does not count as damage.
        Ghosts.of(level, id);
        Set<Long> ghosts = new HashSet<>();
        Ghosts.places(level, id).forEach(pos -> ghosts.add(pos.asLong()));
        Set<Long> moving = movingCells(level, ship);
        boolean damaged = !ghosts.isEmpty() || copy != null && copy.owed();
        if (!damaged) {
            BayCopy fresh = take(level, ship);
            if (fresh != null) {
                BayCopy kept = copy == null ? fresh : BayCopy.keeping(fresh, copy, readable(level, copy)::get, moving);
                data.copies.put(id, kept);
                data.setDirty();
                return new Outcome(Kind.SAVED, kept.size());
            }
        }
        if (copy == null) {
            return new Outcome(Kind.NO_COPY, 0);
        }
        if (!mayMark) {
            return new Outcome(Kind.MARKED, 0);
        }
        Map<Long, Optional<UUID>> owners = new HashMap<>();
        int room = Config.BLOCK_WEAR_MOST_GHOSTS.get() - ghosts.size();
        java.util.BitSet usable = readable(level, copy);
        BayCopy.Missing missing = BayCopy.missing(copy, place -> cell(level, id, place, owners, moving), ghosts, room, usable::get);
        if (missing.split()) {
            return new Outcome(Kind.SPLIT, 0);
        }
        for (int i : missing.blocks()) {
            CompoundTag ghost = copy.state(i);
            CompoundTag held = copy.data(i);
            if (held != null) {
                ghost.put(Ghosts.BLOCK_DATA, held);
            }
            Ghosts.leaveSaved(level, id, copy.place(i), ghost);
        }
        BayCopy now = copy.owing(missing.owed());
        if (now != copy) {
            data.copies.put(id, now);
            data.setDirty();
        }
        return new Outcome(Kind.MARKED, missing.blocks().size());
    }

    /**
     * {@code ship}'s copy taken now, or null when a block of it is cracked (it is damaged). One walk: a palette entry is written once a
     * state, keyed by the state itself (states are shared). A docked visitor's cells are left out.
     */
    @javax.annotation.Nullable
    private static BayCopy take(ServerLevel level, ServerSubLevel ship) {
        Set<BlockPos> docked = dockedCells(level, ship);
        java.util.Map<BlockState, Integer> index = new java.util.IdentityHashMap<>();
        java.util.List<CompoundTag> palette = new java.util.ArrayList<>();
        it.unimi.dsi.fastutil.longs.LongArrayList places = new it.unimi.dsi.fastutil.longs.LongArrayList();
        it.unimi.dsi.fastutil.ints.IntArrayList states = new it.unimi.dsi.fastutil.ints.IntArrayList();
        Map<Long, CompoundTag> held = new HashMap<>();
        for (BlockPos pos : StationAssembly.blocksOf(level, ship)) {
            BlockState state = level.getBlockState(pos);
            if (BlockWearStage.wears(state) && BlockWearStage.of(state) > BlockWearStage.WHOLE) {
                return null;
            }
            if (!Ghosts.leavesAGhost(state) || docked.contains(pos)) {
                continue;
            }
            places.add(pos.asLong());
            states.add(index.computeIfAbsent(state, kept -> {
                palette.add(NbtUtils.writeBlockState(kept));
                return palette.size() - 1;
            }).intValue());
            CompoundTag data = blockData(level, pos);
            if (data != null) {
                held.put(pos.asLong(), data);
            }
        }
        return new BayCopy(places.toLongArray(), states.toIntArray(), palette, level.getGameTime(), false, held);
    }

    /**
     * What a Repair Bay's copy keeps of the block entity at {@code pos} (bay-copy-saved: the owner's answer "copy blocks and their data, not
     * item or chest contents", and in chat "don't restore chest contents"): Create's survival-safe data, as a schematicannon prints and our
     * ship blueprints keep ({@code BlockHelper.prepareBlockEntityData}: a block in {@code #create:safe_nbt} whole, one that writes a safe
     * part only that part, any other nothing), or null. A container keeps nothing whatever its tags say, and NeoForge's attachments and the
     * block's old place are left out, so a block put back never takes the id another block still has ({@code control/BlockIdentity}).
     */
    @javax.annotation.Nullable
    public static CompoundTag blockData(ServerLevel level, BlockPos pos) {
        net.minecraft.world.level.block.entity.BlockEntity entity = level.getBlockEntity(pos);
        if (entity == null || entity instanceof net.minecraft.world.Container) {
            return null;
        }
        CompoundTag data = com.simibubi.create.foundation.utility.BlockHelper.prepareBlockEntityData(level, level.getBlockState(pos), entity);
        if (data == null) {
            return null;
        }
        data = data.copy();
        for (String key : new String[] {ATTACHMENTS, "x", "y", "z"}) {
            data.remove(key);
        }
        return data.isEmpty() ? null : data;
    }

    /** The cells of {@code ship} that Docking Clamps and Hangar Cradles aboard hold a docked visitor's blocks in. */
    private static Set<BlockPos> dockedCells(ServerLevel level, ServerSubLevel ship) {
        Set<BlockPos> docked = new HashSet<>();
        for (net.minecraft.world.level.block.entity.BlockEntity entity : Ships.entitiesOf(level, ship)) {
            if (entity instanceof DockHolder clamp && clamp.dockedShip().isDocked()) {
                docked.addAll(clamp.dockedShip().blocks());
            }
        }
        return docked;
    }

    /** The places the contraptions aboard {@code ship} took their blocks from, which stand empty while they move. */
    private static Set<Long> movingCells(ServerLevel level, ServerSubLevel ship) {
        Set<Long> moving = new HashSet<>();
        for (var entity : MovingParts.aboard(level, ship)) {
            var contraption = entity.getContraption();
            if (contraption != null && contraption.anchor != null) {
                contraption.getBlocks().keySet().forEach(block -> moving.add(contraption.anchor.offset(block).asLong()));
            }
        }
        return moving;
    }

    /** Which of {@code copy}'s palette entries can be read now: the block is known (a gone mod's reads as air) and the tag is whole. */
    private static java.util.BitSet readable(ServerLevel level, BayCopy copy) {
        var blocks = level.holderLookup(Registries.BLOCK);
        java.util.BitSet out = new java.util.BitSet();
        for (int i = 0; i < copy.palette().size(); i++) {
            try {
                out.set(i, !NbtUtils.readBlockState(blocks, copy.palette().get(i)).isAir());
            } catch (RuntimeException unreadable) {
                // Left clear: kept as saved, never read.
            }
        }
        return out;
    }

    /**
     * What a hold would make of {@code ship}'s copy now, read only (the owner's Build it on n1218k-idea-bay-diff; {@code debug bay diff}):
     * of the copy's places, how many the vessel holds a block in, how many are its ghosts already, empty, not loaded, no longer its own,
     * of a block whose mod is gone, or of one a contraption aboard is moving; and of the empty ones, how many a ghost could stand in ({@code reached}) against the room its ghosts
     * have. Nothing is marked, saved or dropped, and no chunk is loaded.
     */
    public record Diff(int copied, int held, int ghosts, int empty, int unloaded, int notIts, int unreadable, int moving, int reached, int room, boolean split,
            boolean owed) {
        /** The ghosts a hold would leave now. */
        public int marked() {
            return split ? 0 : Math.min(reached, Math.max(room, 0));
        }

        /** The reached places past the room: owed to the next hold. */
        public int overRoom() {
            return split ? 0 : Math.max(0, reached - Math.max(room, 0));
        }

        /** The empty places that reach no block of the vessel: a piece broken off far away, never marked. */
        public int unreached() {
            return split ? 0 : empty - reached;
        }
    }

    /** {@code ship}'s {@link Diff}, or none when it has no copy. */
    public static Optional<Diff> diff(ServerLevel level, ServerSubLevel ship) {
        UUID id = ship.getUniqueId();
        BayCopy copy = data(level).copies.get(id);
        if (copy == null) {
            return Optional.empty();
        }
        Set<Long> ghosts = new HashSet<>();
        Ghosts.places(level, id).forEach(pos -> ghosts.add(pos.asLong()));
        Map<Long, Optional<UUID>> owners = new HashMap<>();
        java.util.BitSet usable = readable(level, copy);
        Set<Long> moving = movingCells(level, ship);
        int held = 0, ghosted = 0, empty = 0, unloaded = 0, notIts = 0, unreadable = 0, carried = 0;
        for (int i = 0; i < copy.size(); i++) {
            long place = copy.places()[i];
            if (ghosts.contains(place)) {
                ghosted++;
                continue;
            }
            switch (cell(level, id, place, owners, moving)) {
                case BLOCK -> held++;
                case EMPTY -> {
                    if (usable.get(copy.states()[i])) {
                        empty++;
                    } else {
                        unreadable++;
                    }
                }
                case UNLOADED -> unloaded++;
                case NOT_ITS -> notIts++;
                case MOVING -> carried++;
            }
        }
        int room = Config.BLOCK_WEAR_MOST_GHOSTS.get() - ghosts.size();
        BayCopy.Missing all = BayCopy.missing(copy, place -> cell(level, id, place, owners, moving), ghosts, Integer.MAX_VALUE, usable::get);
        return Optional.of(new Diff(copy.size(), held, ghosted, empty, unloaded, notIts, unreadable, carried, all.blocks().size(), room, all.split(),
                copy.owed()));
    }

    /** What {@code place} of vessel {@code id} holds now, never loading a chunk. */
    private static BayCopy.Cell cell(ServerLevel level, UUID id, long place, Map<Long, Optional<UUID>> owners, Set<Long> moving) {
        BlockPos pos = BlockPos.of(place);
        if (!level.isLoaded(pos)) {
            return BayCopy.Cell.UNLOADED;
        }
        UUID owner = owners.computeIfAbsent(ChunkPos.asLong(pos), chunk -> Optional.ofNullable(Ships.idAt(level, pos))).orElse(null);
        if (!id.equals(owner)) {
            return BayCopy.Cell.NOT_ITS;
        }
        return !level.getBlockState(pos).isAir() ? BayCopy.Cell.BLOCK : moving.contains(place) ? BayCopy.Cell.MOVING : BayCopy.Cell.EMPTY;
    }
}
