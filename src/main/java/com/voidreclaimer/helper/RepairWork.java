package com.voidreclaimer.helper;

import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.foundation.utility.BlockHelper;
import com.voidreclaimer.Config;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.api.dust.DustSource;
import com.voidreclaimer.blockwear.Ghosts;
import com.voidreclaimer.blockwear.SwarmMend;
import com.voidreclaimer.blockwear.WearCensus;
import com.voidreclaimer.fabricator.DustLinks;
import com.voidreclaimer.fabricator.DustPay;
import com.voidreclaimer.fabricator.StorageLinks;
import com.voidreclaimer.replicator.DustCost;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * A repair drone's work (block wear PR 7b, the owner's answers of 2026-11-18): the worn blocks and the ghosts of broken blocks on the vessels
 * within {@code helper.homeRange} of its Charging Pad, each mended a stage or put back while the drone hovers beside it. It is paid from the
 * pad's storage as a Fabricator reads its own, as it works, and nothing is carried: a block from the containers touching the pad, joined to it
 * by Storage Link Cable, or aboard its ship or station ({@link StorageLinks}); dust from the Dust Tanks so placed ({@link DustLinks#blocksAround}),
 * a fifth of the block's worth a stage as the Swarm takes ({@link SwarmMend#cost}). It pays first and gives back what a refused repair took,
 * so a source that refuses part-way, or a mod that refuses the repair, never leaves a repair unpaid or a payment for nothing. Work the storage
 * can't pay for is passed over. It never loads a chunk to look ({@code helper/CLAUDE.md}): a vessel's blocks are read only in its loaded plot
 * chunks, a ghost only where its place is loaded.
 */
public final class RepairWork {
    private RepairWork() {}

    /** A place to work on: the block there is mended a stage, or, for a ghost, put back. */
    public record Job(BlockPos pos, boolean ghost) {}

    /**
     * What the nearest work the pad's storage can't pay for wants (block wear PR 8c): a kind of dust ({@code dust}), or an item to put
     * a block back with. Said over the drone and given to a computer, so a player knows what to stock.
     */
    public record Lack(boolean dust, ResourceLocation id) {
        /** As synced to the client: {@code dust:<kind>} or {@code item:<id>}. */
        public String synced() {
            return (dust ? "dust:" : "item:") + id;
        }

        /** The lack a synced text names, or none for an empty or unreadable one. */
        public static Optional<Lack> read(String synced) {
            int colon = synced.indexOf(':');
            if (colon < 0) {
                return Optional.empty();
            }
            String kind = synced.substring(0, colon);
            ResourceLocation id = ResourceLocation.tryParse(synced.substring(colon + 1));
            if (id == null || !(kind.equals("dust") || kind.equals("item"))) {
                return Optional.empty();
            }
            return Optional.of(new Lack(kind.equals("dust"), id));
        }
    }

    /** A look for work: the nearest the pad's storage can pay for now, and, with none, what the nearest of the rest wants. */
    public record Look(Optional<Job> job, Optional<Lack> wants) {
        static final Look NOTHING = new Look(Optional.empty(), Optional.empty());
    }

    /** How long a vessel's worn blocks are remembered, in ticks, before it is looked through again: not every drone's look reads a big ship. */
    static final int SCAN_TICKS = 100;
    /** How long a drone leaves a place it could not work on (refused, or no way to it), in ticks, before it may take it again. */
    public static final int SKIP_TICKS = 600;

    /**
     * The nearest work to {@code from} on the vessels within reach of the pad at {@code pad} that the pad's storage can pay for now, leaving
     * out the places {@code skipped} says; with none, what the nearest work wants that the storage lacks. The storage is read once for the
     * whole look.
     */
    public static Look next(ServerLevel level, BlockPos pad, Vec3 from, Predicate<BlockPos> skipped) {
        Vec3 padAt = Ships.worldCentre(level, pad);
        if (padAt == null) {
            return Look.NOTHING; // a pad in a ship's plot with no ship there
        }
        double range = Config.HELPER_HOME_RANGE.get();
        List<Job> near = new ArrayList<>();
        Map<Job, Double> away = new HashMap<>();
        // Only the vessels whose bounds come within reach of the pad: not every sub-level of the dimension.
        for (SubLevelAccess access : SableCompanion.INSTANCE.getAllIntersecting(level, new BoundingBox3d(new AABB(padAt, padAt).inflate(range)))) {
            if (access instanceof ServerSubLevel ship && !ship.isRemoved()) {
                for (Job job : jobsOn(level, ship)) {
                    consider(ship, job, padAt, range, from, skipped, near, away);
                }
            }
        }
        return choose(level, pad, near, away);
    }

    /**
     * The same look over {@code ship} alone, whatever its distance from the pad, nearest the pad first: a Repair Bay works only the vessel
     * it holds (crash plan PR 8, bay-work).
     */
    public static Look next(ServerLevel level, BlockPos pad, ServerSubLevel ship, Predicate<BlockPos> skipped) {
        Vec3 padAt = Ships.worldCentre(level, pad);
        if (padAt == null || ship.isRemoved()) {
            return Look.NOTHING;
        }
        List<Job> near = new ArrayList<>();
        Map<Job, Double> away = new HashMap<>();
        for (Job job : jobsOn(level, ship)) {
            consider(ship, job, padAt, Double.POSITIVE_INFINITY, padAt, skipped, near, away);
        }
        return choose(level, pad, near, away);
    }

    /** {@code ship}'s worn blocks as last looked through ({@link #worn}) and its ghosts whose places are loaded. */
    private static List<Job> jobsOn(ServerLevel level, ServerSubLevel ship) {
        List<Job> jobs = new ArrayList<>();
        for (BlockPos pos : worn(level, ship)) {
            jobs.add(new Job(pos, false));
        }
        for (BlockPos place : Ghosts.places(level, ship.getUniqueId())) {
            if (level.isLoaded(place)) {
                jobs.add(new Job(place, true));
            }
        }
        return jobs;
    }

    /** The nearest of {@code near} the pad's storage can pay for now; with none, what the nearest of the rest wants. The storage is read once. */
    private static Look choose(ServerLevel level, BlockPos pad, List<Job> near, Map<Job, Double> away) {
        if (near.isEmpty()) {
            return Look.NOTHING;
        }
        near.sort(Comparator.comparingDouble(away::get));
        Storage storage = new Storage(level, pad);
        Optional<Lack> wants = Optional.empty();
        for (Job job : near) {
            if (stillToDo(level, storage, job)) {
                return new Look(Optional.of(job), Optional.empty());
            }
            if (wants.isEmpty()) {
                wants = lack(level, storage, job);
            }
        }
        return new Look(Optional.empty(), wants);
    }

    /**
     * How much work is left on {@code ship} that could be done at all, whatever the storage holds: its worn blocks as they are now (looked
     * through afresh) and its kept ghosts whose block Create places from items, a ghost a player stands in or that hangs on other ghosts
     * included. Only what is loaded: the caller asks whether the vessel's plot is wholly loaded.
     */
    public static int left(ServerLevel level, ServerSubLevel ship) {
        return count(level, ship, 0, place -> false).left();
    }

    /** {@link #left}, leaving out the ghosts {@code leftOut} names by their place in the plot (a Repair Bay's, bay-ghost-box). */
    public static int left(ServerLevel level, ServerSubLevel ship, Predicate<BlockPos> leftOut) {
        return count(level, ship, 0, leftOut).left();
    }

    /**
     * The work left on a vessel, as {@link #left} counts it: its ghosts Create places from items, its worn blocks, and the stages those
     * have to mend (one a mend; a failing block is three).
     */
    public record Count(int ghosts, int cracks, int stages) {
        /** Ghosts and worn blocks: what {@link RepairWork#left} says. */
        public int left() {
            return ghosts + cracks;
        }

        /** One block's work each: a ghost put back, or a stage mended. */
        public int steps() {
            return ghosts + stages;
        }
    }

    /**
     * {@link #left}, by kind: the ghosts, the worn blocks and their stages, from a look through the vessel's blocks at most {@code maxAge}
     * ticks old ({@link WearCensus}; 0 for the Repair Bay's done look, {@link WearCensus#READOUT_TICKS} for CC {@code getWork}, crash plan
     * PR 10). The blocks the look found worn are read again now, so one mended since is not counted.
     */
    public static Count count(ServerLevel level, ServerSubLevel ship, int maxAge) {
        return count(level, ship, maxAge, place -> false);
    }

    /** {@link #count(ServerLevel, ServerSubLevel, int)}, leaving out the ghosts {@code leftOut} names by their place in the plot. */
    public static Count count(ServerLevel level, ServerSubLevel ship, int maxAge, Predicate<BlockPos> leftOut) {
        int cracks = 0;
        int stages = 0;
        for (BlockPos pos : WearCensus.of(level, ship, maxAge).worn()) {
            if (level.isLoaded(pos)) {
                BlockState state = level.getBlockState(pos);
                if (SwarmMend.worn(state)) {
                    cracks++;
                    stages += BlockWearStage.of(state) - BlockWearStage.WHOLE;
                }
            }
        }
        int ghosts = 0;
        for (Map.Entry<BlockPos, BlockState> ghost : Ghosts.of(level, ship.getUniqueId()).entrySet()) {
            if (!leftOut.test(ghost.getKey()) && !Ghosts.comesWithItsOther(level, ghost.getKey(), ghost.getValue())
                    && fromItems(Ghosts.needs(level, ship.getUniqueId(), ghost.getKey(), ghost.getValue()))) {
                ghosts++;
            }
        }
        return new Count(ghosts, cracks, stages);
    }

    /**
     * Everything the rest of the work on a vessel wants, against what the pad's storage holds now ({@link #bill}; `debug bay bill`): the
     * items its ghosts are put back with and the dust its worn blocks' stages are mended with, each by id. {@code ghosts} are
     * those Create places from items, {@code unloaded} of them in a place not loaded now (their items are in the bill: the work puts them
     * back once it loads); {@code notFromItems} ghosts are never put back.
     */
    public record Bill(Map<ResourceLocation, Long> items, Map<ResourceLocation, Long> itemsHeld, Map<ResourceLocation, Float> dust,
                       Map<ResourceLocation, Float> dustHeld, int ghosts, int unloaded, int notFromItems, int cracks, int stages) {
        /** One block's work each, as {@link Count#steps}: a ghost put back, or a stage mended. */
        public int steps() {
            return ghosts + stages;
        }
    }

    /**
     * The bill for the rest of the work on {@code ship}, read from the storage around {@code pad} the way the work pays (reads only): its
     * worn blocks from a look at most {@link WearCensus#READOUT_TICKS} old, each stage at what {@link SwarmMend#cost} asks; its ghosts but
     * those {@code leftOut} names, as {@link #count} has them.
     */
    public static Bill bill(ServerLevel level, BlockPos pad, ServerSubLevel ship, Predicate<BlockPos> leftOut) {
        Storage storage = new Storage(level, pad);
        Map<ResourceLocation, Long> items = new TreeMap<>();
        Map<ResourceLocation, ItemStack> like = new HashMap<>();
        int ghosts = 0;
        int unloaded = 0;
        int notFromItems = 0;
        for (Map.Entry<BlockPos, BlockState> ghost : Ghosts.of(level, ship.getUniqueId()).entrySet()) {
            if (leftOut.test(ghost.getKey()) || Ghosts.comesWithItsOther(level, ghost.getKey(), ghost.getValue())) {
                continue;
            }
            ItemRequirement needs = Ghosts.needs(level, ship.getUniqueId(), ghost.getKey(), ghost.getValue());
            if (!fromItems(needs)) {
                notFromItems++;
                continue;
            }
            ghosts++;
            if (!level.isLoaded(ghost.getKey())) {
                unloaded++;
            }
            for (ItemRequirement.StackRequirement one : needs.getRequiredItems()) {
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(one.stack.getItem());
                items.merge(id, (long) one.stack.getCount(), Long::sum);
                like.putIfAbsent(id, one.stack);
            }
        }
        Map<ResourceLocation, Long> itemsHeld = new TreeMap<>();
        like.forEach((id, stack) -> itemsHeld.put(id, storage.count(stack)));
        Map<ResourceLocation, Float> dust = new TreeMap<>();
        int cracks = 0;
        int stages = 0;
        for (BlockPos pos : WearCensus.of(level, ship, WearCensus.READOUT_TICKS).worn()) {
            if (!level.isLoaded(pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (!SwarmMend.worn(state)) {
                continue;
            }
            int left = BlockWearStage.of(state) - BlockWearStage.WHOLE;
            cracks++;
            stages += left;
            SwarmMend.cost(level, state).amounts().forEach((kind, amount) -> dust.merge(kind, amount * left, Float::sum));
        }
        Map<ResourceLocation, Float> dustHeld = new TreeMap<>();
        for (ResourceLocation kind : dust.keySet()) {
            float held = 0f;
            for (DustSource source : storage.dust()) {
                held += source.held().get(kind);
            }
            dustHeld.put(kind, held);
        }
        return new Bill(items, itemsHeld, dust, dustHeld, ghosts, unloaded, notFromItems, cracks, stages);
    }

    /** Whether Create places {@code vessel}'s ghost of {@code state} at {@code pos} from items alone: it can be put back from storage. */
    public static boolean placeable(ServerLevel level, java.util.UUID vessel, BlockPos pos, BlockState state) {
        return fromItems(Ghosts.needs(level, vessel, pos, state));
    }

    /** Whether Create places a block of {@code needs} from items alone: one it can place, that only uses up items (not a tool's wear). */
    private static boolean fromItems(ItemRequirement needs) {
        if (needs.isInvalid()) {
            return false;
        }
        for (ItemRequirement.StackRequirement one : needs.getRequiredItems()) {
            if (one.usage != ItemRequirement.ItemUseType.CONSUME) {
                return false;
            }
        }
        return true;
    }

    /**
     * What {@code job} wants that the storage lacks: the first kind of dust its mend is short of, in id order, or the first item its
     * block is put back with. None when it needs nothing more, or can't be done whatever the storage held (no longer worn, a player in
     * the place, a block Create can't place from an item).
     */
    private static Optional<Lack> lack(ServerLevel level, Storage storage, Job job) {
        if (!level.isLoaded(job.pos())) {
            return Optional.empty();
        }
        if (job.ghost()) {
            Optional<BlockState> ghost = Ghosts.fillable(level, job.pos());
            if (ghost.isEmpty() || aPlayerIn(level, job.pos(), ghost.get())) {
                return Optional.empty();
            }
            ItemRequirement needs = Ghosts.needs(level, Ships.idAt(level, job.pos()), job.pos(), ghost.get());
            if (!fromItems(needs)) {
                return Optional.empty();
            }
            for (ItemRequirement.StackRequirement one : needs.getRequiredItems()) {
                if (storage.count(one.stack) < one.stack.getCount()) {
                    return Optional.of(new Lack(false, BuiltInRegistries.ITEM.getKey(one.stack.getItem())));
                }
            }
            return Optional.empty();
        }
        BlockState state = level.getBlockState(job.pos());
        if (!SwarmMend.worn(state)) {
            return Optional.empty();
        }
        DustCost cost = SwarmMend.cost(level, state);
        List<ResourceLocation> kinds = cost.amounts().keySet().stream().sorted(Comparator.comparing(ResourceLocation::toString)).toList();
        for (ResourceLocation kind : kinds) {
            float held = 0f;
            for (DustSource source : storage.dust()) {
                held += source.held().get(kind);
            }
            if (held + 1e-4f < cost.get(kind)) {
                return Optional.of(new Lack(true, kind));
            }
        }
        return Optional.empty();
    }

    private static void consider(ServerSubLevel ship, Job job, Vec3 padAt, double range, Vec3 from, Predicate<BlockPos> skipped, List<Job> near,
                                 Map<Job, Double> away) {
        Vec3 at = ship.logicalPose().transformPosition(Vec3.atCenterOf(job.pos()));
        if (at.distanceToSqr(padAt) <= range * range && !skipped.test(job.pos())) {
            near.add(job);
            away.put(job, at.distanceToSqr(from));
        }
    }

    /** The worn blocks of {@code ship}, in its loaded plot chunks, as looked through at most {@link #SCAN_TICKS} ago ({@link WearCensus}). */
    static List<BlockPos> worn(ServerLevel level, ServerSubLevel ship) {
        return WearCensus.of(level, ship, SCAN_TICKS).worn();
    }

    /** Whether {@code job} still wants doing and the pad's storage can pay for it now. Reads nothing in a chunk that is not loaded. */
    public static boolean stillToDo(ServerLevel level, BlockPos pad, Job job) {
        return stillToDo(level, new Storage(level, pad), job);
    }

    private static boolean stillToDo(ServerLevel level, Storage storage, Job job) {
        if (!level.isLoaded(job.pos())) {
            return false;
        }
        if (job.ghost()) {
            Optional<BlockState> ghost = Ghosts.fillable(level, job.pos());
            return ghost.isPresent() && storage.holds(Ghosts.needs(level, Ships.idAt(level, job.pos()), job.pos(), ghost.get())) && !aPlayerIn(level, job.pos(), ghost.get());
        }
        BlockState state = level.getBlockState(job.pos());
        return SwarmMend.worn(state) && DustPay.canPay(storage.dust(), SwarmMend.cost(level, state));
    }

    /**
     * Mends the block at {@code pos} a stage, paid first from the pad's dust, and given back when the mend is refused ({@code BlockMendEvent},
     * cause {@code void_reclaimer:drone}). Whether it did.
     */
    public static boolean mend(ServerLevel level, BlockPos pad, BlockPos pos) {
        return mend(level, pad, pos, BlockWearStage.DRONE);
    }

    /** The same, mended as {@code cause} ({@link BlockWearStage#BAY} for a Repair Bay). */
    public static boolean mend(ServerLevel level, BlockPos pad, BlockPos pos, ResourceLocation cause) {
        if (!level.isLoaded(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (!SwarmMend.worn(state)) {
            return false;
        }
        DustCost cost = SwarmMend.cost(level, state);
        List<DustSource> sources = DustLinks.blocksAround(level, pad);
        List<Map<ResourceLocation, Float>> paid = DustPay.pay(sources, cost);
        if (paid == null) {
            return false;
        }
        if (BlockWearStage.mend(level, pos, 1, cause) == BlockWearStage.NOT_WORN) {
            DustPay.unpay(sources, paid);
            return false;
        }
        return true;
    }

    /**
     * Puts back the ghost at {@code place} with a block taken first from the pad's storage, placed as Swarm printing places one (Create's item
     * requirement; NeoForge's place event by {@code by}). Refused, or short of what it needs, it puts back what it took. Whether it did.
     */
    public static boolean fill(ServerLevel level, BlockPos pad, BlockPos place, @Nullable Entity by) {
        if (!level.isLoaded(place)) {
            return false;
        }
        Optional<BlockState> ghost = Ghosts.fillable(level, place);
        if (ghost.isEmpty()) {
            return false;
        }
        BlockState want = ghost.get();
        // Block data a Repair Bay's copy kept for this place (bay-copy-saved): placed with the block, and paid for as Create counts it.
        CompoundTag kept = Ghosts.keptData(level, place, want);
        ItemRequirement needs = Ghosts.needs(level, place, want, kept);
        if (!new Storage(level, pad).holds(needs) || aPlayerIn(level, place, want)) {
            return false;
        }
        List<ItemStack> taken = new ArrayList<>();
        for (ItemRequirement.StackRequirement one : needs.getRequiredItems()) {
            ItemStack got = StorageLinks.take(level, pad, one.stack, one.stack.getCount());
            if (!got.isEmpty()) {
                taken.add(got);
            }
            if (got.getCount() < one.stack.getCount()) {
                giveBack(level, pad, taken); // a handler gave less than it showed
                return false;
            }
        }
        UUID vessel = Ships.idAt(level, place);
        BlockSnapshot snapshot = BlockSnapshot.create(level.dimension(), level, place);
        ItemStack used = taken.isEmpty() ? ItemStack.EMPTY : taken.get(0).copyWithCount(1);
        BlockHelper.placeSchematicBlock(level, want, place, used, kept);
        if (level.getBlockState(place).isAir()) {
            giveBack(level, pad, taken);
            return false;
        }
        if (EventHooks.onBlockPlace(by, snapshot, Direction.UP)) {
            com.voidreclaimer.nanite.SchematicPrint.undo(level, place, snapshot);
            giveBack(level, pad, taken);
            return false;
        }
        com.voidreclaimer.registry.SavedStacks.namePrinted(level, place, used);
        Ghosts.fill(level, vessel, place);
        return true;
    }

    /** Puts what a refused fill took back in the pad's storage; what no longer fits is dropped at the pad, never lost. */
    private static void giveBack(ServerLevel level, BlockPos pad, List<ItemStack> taken) {
        StorageLinks.putBack(level, pad, taken, left -> {
            Vec3 at = Ships.worldCentre(level, pad);
            if (at != null) {
                level.addFreshEntity(new ItemEntity(level, at.x, at.y + 1.0, at.z, left));
            }
        });
    }

    /** Whether a player stands where the block would go, measured in its vessel's frame: it waits until they move. */
    private static boolean aPlayerIn(ServerLevel level, BlockPos place, BlockState want) {
        VoxelShape shape = want.getCollisionShape(level, place);
        Vec3 at = Ships.worldCentre(level, place);
        if (shape.isEmpty() || at == null) {
            return false;
        }
        for (ServerPlayer player : level.players()) {
            if (player.position().distanceToSqr(at) > 64.0) {
                continue;
            }
            for (AABB box : com.voidreclaimer.nanite.GhostPrint.bodyFor(player, place)) {
                for (AABB part : shape.move(place.getX(), place.getY(), place.getZ()).toAabbs()) {
                    if (part.intersects(box)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * The pad's storage, read once for a whole look: its item handlers (and how many of each item they hold, counted as asked) and its dust
     * sources, so a look over many places walks the cables and slots once, not once a place.
     */
    private static final class Storage {
        private final ServerLevel level;
        private final BlockPos pad;
        @Nullable
        private List<IItemHandler> handlers;
        @Nullable
        private List<DustSource> dust;
        private final List<ItemStack> counted = new ArrayList<>();
        private final List<Long> counts = new ArrayList<>();

        Storage(ServerLevel level, BlockPos pad) {
            this.level = level;
            this.pad = pad;
        }

        List<DustSource> dust() {
            if (dust == null) {
                dust = DustLinks.blocksAround(level, pad);
            }
            return dust;
        }

        /** Whether the storage holds what {@code needs} takes. A block Create can't place from an item, or one that only wears a tool, is not put back. */
        boolean holds(ItemRequirement needs) {
            if (!fromItems(needs)) {
                return false;
            }
            for (ItemRequirement.StackRequirement one : needs.getRequiredItems()) {
                if (count(one.stack) < one.stack.getCount()) {
                    return false;
                }
            }
            return true;
        }

        long count(ItemStack like) {
            for (int i = 0; i < counted.size(); i++) {
                if (ItemStack.isSameItemSameComponents(counted.get(i), like)) {
                    return counts.get(i);
                }
            }
            if (handlers == null) {
                handlers = StorageLinks.around(level, pad);
            }
            long total = 0;
            for (IItemHandler handler : handlers) {
                for (int slot = 0; slot < handler.getSlots(); slot++) {
                    ItemStack stack = handler.getStackInSlot(slot);
                    if (!stack.isEmpty() && ItemStack.isSameItemSameComponents(stack, like)) {
                        total += stack.getCount();
                    }
                }
            }
            counted.add(like.copy());
            counts.add(total);
            return total;
        }
    }
}
