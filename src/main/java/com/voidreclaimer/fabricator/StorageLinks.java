package com.voidreclaimer.fabricator;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.ShipDockedEvent;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.DockingClampBlockEntity;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The storage a Fabricator pays a job from before the body (the owner's answers of 2026-11-14): the storage blocks (a chest, a barrel, a
 * Create vault, our Station Core, Station Anchor and Relic Locker: {@link ModTags#LINKED_STORAGE}, less {@link ModTags#NOT_LINKED}, so a
 * machine's slots never count) that touch one of its six faces, by their item handlers, and when it is on a ship or station, every storage
 * block aboard it, touching or not. A chain of belts or funnels into a chest beside it reaches farther, as in any Create factory, and so does
 * a run of Storage Link Cables ({@link StorageLinkCableBlock}, {@link CableNetwork}): a container touching any cable of a run that touches
 * the Fabricator counts as touching it. Each container counts once, by its place ({@link StoredContainer}): a double chest or a vault met at
 * two of its blocks, and a shulker box that both touches the Fabricator and is aboard its ship.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class StorageLinks {
    private StorageLinks() {}

    /** How long, in ticks, the storage blocks aboard a ship are remembered before the ship is looked through again. */
    static final int ABOARD_TICKS = 20;
    /** The storage blocks aboard each ship, and the vessels docked to it, as of a tick: looking through a big ship is not done for every job, screen and stock check. */
    private static final Map<ServerSubLevel, Aboard> ABOARD = new WeakHashMap<>();

    /**
     * What a look through a ship found.
     *
     * @param storage where its storage blocks are
     * @param docked  the blocks of each vessel a Docking Clamp aboard holds, which are in the ship's plot while it does
     */
    private record Aboard(long tick, List<BlockPos> storage, List<Set<BlockPos>> docked) {}

    /**
     * A vessel that docks joins its station at once: the look kept of the station is dropped before any other listener reads it, or for up to
     * {@link #ABOARD_TICKS} what is made aboard the vessel would go into the station's chests. A vessel let go needs nothing: its blocks are
     * no longer where the look has them, and it is a new ship.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onDocked(ShipDockedEvent event) {
        ABOARD.keySet().removeIf(ship -> ship.getUniqueId().equals(event.getStation()));
        DustLinks.forget(event.getStation());
    }

    /** Whether a block counts as storage: in {@link ModTags#LINKED_STORAGE} and not in {@link ModTags#NOT_LINKED}. */
    public static boolean counts(BlockState state) {
        return state.is(ModTags.LINKED_STORAGE) && !state.is(ModTags.NOT_LINKED);
    }

    /** Whether {@code at} holds a block in {@link ModTags#STORAGE_LINK_CABLES} (our Storage Link Cable, or a pack's), in a chunk that is loaded. */
    static boolean isCable(Level level, BlockPos at) {
        return level.isLoaded(at) && level.getBlockState(at).is(ModTags.STORAGE_LINK_CABLES);
    }

    /**
     * Whether the block {@code state} reads the run of cables it touches: one in {@link ModTags#READS_STORAGE_LINKS} (the Fabricator, the
     * Blueprint Printer, or a pack's or addon's machine).
     */
    public static boolean readsRuns(BlockState state) {
        return state.is(ModTags.READS_STORAGE_LINKS);
    }

    /**
     * The run of Storage Link Cables that touches {@code pos} (a Fabricator or a Blueprint Printer): every cable that touches one of
     * those on a face, and so on, at most {@code fabricator.cableBlocks} of them, nearest first. None, with no look past the six
     * neighbours, when no cable touches it.
     */
    public static CableNetwork.Walk cablesAt(Level level, BlockPos pos) {
        List<BlockPos> starts = new ArrayList<>(0);
        for (Direction side : Direction.values()) {
            BlockPos at = pos.relative(side);
            if (isCable(level, at)) {
                starts.add(at);
            }
        }
        return starts.isEmpty() ? CableNetwork.Walk.NONE : CableNetwork.walk(starts, at -> isCable(level, at), Config.FABRICATOR_CABLE_BLOCKS.get());
    }

    /**
     * What the run of cables that {@code cable} is in reaches, for a script to read: the run itself, the storage blocks touching it (a
     * double chest is two blocks here, though it counts once as a handler) and the Fabricators and Blueprint Printers that read it.
     */
    public record Reach(CableNetwork.Walk cables, List<BlockPos> storage, List<BlockPos> readers) {}

    /** {@link Reach} of the run that holds the cable at {@code cable}; a place that is no cable has an empty run. */
    public static Reach reach(Level level, BlockPos cable) {
        CableNetwork.Walk walk = CableNetwork.walk(List.of(cable), at -> isCable(level, at), Config.FABRICATOR_CABLE_BLOCKS.get());
        List<BlockPos> storage = new ArrayList<>();
        List<BlockPos> readers = new ArrayList<>();
        for (BlockPos run : walk.cables()) {
            for (Direction side : Direction.values()) {
                BlockPos at = run.relative(side);
                if (!level.isLoaded(at)) {
                    continue;
                }
                BlockState state = level.getBlockState(at);
                if (counts(state)) {
                    if (!storage.contains(at)) {
                        storage.add(at.immutable());
                    }
                } else if (readsRuns(state) && !readers.contains(at)) {
                    readers.add(at.immutable());
                }
            }
        }
        return new Reach(walk, List.copyOf(storage), List.copyOf(readers));
    }

    /**
     * Adds the container at {@code at}, as asked for on {@code side} (null for none), to {@code found}, unless it is there already or a part
     * of it is in a chunk that is not loaded.
     */
    private static void add(Level level, BlockPos at, @Nullable Direction side, List<StoredContainer> found) {
        if (!StoredContainer.loaded(level, at)) {
            return;
        }
        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, at, side);
        if (handler == null) {
            return;
        }
        StoredContainer container = StoredContainer.of(level, at, handler);
        for (StoredContainer known : found) {
            if (known.same(container)) {
                return;
            }
        }
        found.add(container);
    }

    /** Adds the containers touching {@code pos}, each once, to {@code found}. */
    private static void touching(Level level, BlockPos pos, List<StoredContainer> found) {
        for (Direction side : Direction.values()) {
            BlockPos at = pos.relative(side);
            if (level.isLoaded(at) && counts(level.getBlockState(at))) {
                add(level, at, side.getOpposite(), found);
            }
        }
    }

    /**
     * The storage touching {@code pos} or touching a Storage Link Cable of the run that touches it ({@link #cablesAt}), and, when
     * {@code pos} is on a ship or station, every container aboard it (nearest first), each once; none when {@code fabricator.storageLinks}
     * is off. Reads nothing in an unloaded chunk: a double chest or a vault that reaches into one is left out until all of it is loaded.
     */
    public static List<StoredContainer> containers(Level level, BlockPos pos) {
        List<StoredContainer> found = new ArrayList<>();
        if (!Config.FABRICATOR_STORAGE.get()) {
            return found;
        }
        touching(level, pos, found);
        for (BlockPos cable : cablesAt(level, pos).cables()) {
            touching(level, cable, found);
        }
        if (level instanceof ServerLevel server && Ships.shipAt(server, pos) instanceof ServerSubLevel ship) {
            aboard(server, ship, pos, found);
        }
        return found;
    }

    /** The item handlers of {@link #containers}, in the same order. */
    public static List<IItemHandler> around(Level level, BlockPos pos) {
        return containers(level, pos).stream().map(StoredContainer::handler).toList();
    }

    /** Adds the containers aboard {@code ship} to {@code found}, nearest {@code from} first. */
    private static void aboard(ServerLevel level, ServerSubLevel ship, BlockPos from, List<StoredContainer> found) {
        List<BlockPos> positions = new ArrayList<>(aboard(level, ship).storage());
        positions.sort(Comparator.comparingDouble(at -> at.distSqr(from)));
        for (BlockPos at : positions) {
            if (level.isLoaded(at)) {
                add(level, at, null, found);
            }
        }
    }

    /**
     * The blocks of each vessel docked to the ship or station {@code pos} is on, one set a vessel, as of at most {@link #ABOARD_TICKS} ago:
     * two blocks are on one side of a clamp when each set holds both or neither. None off a ship.
     */
    static List<Set<BlockPos>> dockedAt(Level level, BlockPos pos) {
        return level instanceof ServerLevel server && Ships.shipAt(server, pos) instanceof ServerSubLevel ship ? aboard(server, ship).docked() : List.of();
    }

    /** Where the storage blocks of {@code ship} are, in its plot, and what is docked to it, as of at most {@link #ABOARD_TICKS} ago. */
    private static Aboard aboard(ServerLevel level, ServerSubLevel ship) {
        long now = level.getGameTime();
        Aboard cached = ABOARD.get(ship);
        if (cached != null && now >= cached.tick() && now - cached.tick() < ABOARD_TICKS) {
            return cached;
        }
        List<BlockPos> storage = new ArrayList<>();
        List<Set<BlockPos>> docked = new ArrayList<>();
        for (BlockPos at : Ships.blocksOf(level, ship)) {
            if (counts(level.getBlockState(at))) {
                storage.add(at.immutable());
            } else if (level.getBlockEntity(at) instanceof DockingClampBlockEntity clamp && clamp.isDocked()) {
                docked.add(Set.copyOf(clamp.dockedBlocks()));
            }
        }
        Aboard found = new Aboard(now, List.copyOf(storage), List.copyOf(docked));
        ABOARD.put(ship, found);
        return found;
    }

    /** Copies of what the storage touching {@code pos} holds, the slots a job could take from: for a screen to count and a computer to read. */
    public static List<ItemStack> stacks(Level level, BlockPos pos) {
        return PayPool.of(List.of(), around(level, pos), Config.FABRICATOR_STORAGE_SLOTS.get()).stacks();
    }

    /**
     * How many items the storage touching {@code pos} holds that {@code counts}, in every slot of it, however many there are (a job reads
     * only the first {@code fabricator.storageSlots}, so a stock must not miss what lies past them), and with no copy made.
     */
    public static long count(Level level, BlockPos pos, Predicate<ItemStack> counts) {
        long total = 0;
        for (IItemHandler handler : around(level, pos)) {
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                ItemStack stack = handler.getStackInSlot(slot);
                if (!stack.isEmpty() && counts.test(stack)) {
                    total += stack.getCount();
                }
            }
        }
        return total;
    }

    /**
     * What a screen is told of the storage: the stacks a job could use, merged by item and data and split at the item's stack size, in the
     * order they were first met. A slot counts for at most one stack of its item, as {@code StackedContents} counts it when a job is
     * planned, so the client reaches the answer the server does; what a job would never take (damaged, enchanted or named items, an
     * artifact) is left out. It is never longer than the slots it was made from.
     */
    public static List<ItemStack> compact(List<ItemStack> slots) {
        List<ItemStack> kinds = new ArrayList<>();
        List<int[]> totals = new ArrayList<>();
        Map<Integer, List<Integer>> byHash = new HashMap<>();
        for (ItemStack stack : slots) {
            if (!Fabricator.usable(stack)) {
                continue;
            }
            int hash = ItemStack.hashItemAndComponents(stack);
            List<Integer> same = byHash.computeIfAbsent(hash, key -> new ArrayList<>(1));
            int found = -1;
            for (int index : same) {
                if (ItemStack.isSameItemSameComponents(kinds.get(index), stack)) {
                    found = index;
                    break;
                }
            }
            if (found < 0) {
                found = kinds.size();
                kinds.add(stack.copyWithCount(1));
                totals.add(new int[1]);
                same.add(found);
            }
            totals.get(found)[0] += Math.min(stack.getCount(), stack.getMaxStackSize());
        }
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < kinds.size(); i++) {
            int left = totals.get(i)[0];
            int size = kinds.get(i).getMaxStackSize();
            while (left > 0) {
                int count = Math.min(left, size);
                out.add(kinds.get(i).copyWithCount(count));
                left -= count;
            }
        }
        return out;
    }

    /**
     * The most slots the Storage tab looks through for one view: far more than a job reads ({@code fabricator.storageSlots}), since
     * seeing a whole base's storage is the point of it.
     */
    public static final int VIEW_SLOTS = 65_536;

    /** Every item the storage touching {@code pos} holds, merged by item and data, as the Storage tab shows it ({@link StorageView}). */
    public static StorageView.View view(Level level, BlockPos pos) {
        List<ItemStack> slots = new ArrayList<>();
        int looked = 0;
        looking:
        for (IItemHandler handler : around(level, pos)) {
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                if (looked++ >= VIEW_SLOTS) {
                    break looking;
                }
                ItemStack stack = handler.getStackInSlot(slot);
                if (!stack.isEmpty()) {
                    slots.add(stack);
                }
            }
        }
        return StorageView.of(slots);
    }

    /**
     * Takes up to {@code amount} of {@code like} (matched by item and data) out of the storage touching {@code pos}, never more than one
     * stack, from the first containers that hold it. What was taken, which may be less than asked for; empty when the storage holds none.
     */
    public static ItemStack take(Level level, BlockPos pos, ItemStack like, int amount) {
        int want = Math.min(amount, like.getMaxStackSize());
        if (like.isEmpty() || want <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack taken = ItemStack.EMPTY;
        for (IItemHandler handler : around(level, pos)) {
            for (int slot = 0; slot < handler.getSlots() && taken.getCount() < want; slot++) {
                ItemStack there = handler.getStackInSlot(slot);
                if (there.isEmpty() || !ItemStack.isSameItemSameComponents(there, like)) {
                    continue;
                }
                ItemStack got = handler.extractItem(slot, want - taken.getCount(), false);
                if (got.isEmpty()) {
                    continue;
                }
                if (taken.isEmpty()) {
                    taken = got;
                } else {
                    taken.grow(got.getCount());
                }
            }
            if (taken.getCount() >= want) {
                break;
            }
        }
        return taken;
    }

    /**
     * Puts {@code stack} into the storage touching {@code pos}, as far as it has a place for it: the labels say where, then the containers
     * that already hold the item ({@link StoragePut}). What is left, empty when it all went in, goes to {@code rest} before anyone is told of
     * the put ({@link com.voidreclaimer.api.event.StorageSortedEvent}), so that no listener meets an item in the storage and in a hand.
     * Returns why something was left, if anything was.
     */
    public static StorageRefusal put(Level level, BlockPos pos, ItemStack stack, Consumer<ItemStack> rest) {
        StoragePut storage = new StoragePut(level, pos);
        rest.accept(storage.insert(stack, false));
        StorageRefusal why = storage.why();
        storage.tell();
        return why;
    }

    /** {@link #put(Level, BlockPos, ItemStack, Consumer)} of a stack nothing else holds. What is left: empty when it all went in. */
    public static ItemStack put(Level level, BlockPos pos, ItemStack stack) {
        ItemStack[] left = {stack};
        put(level, pos, stack, rest -> left[0] = rest);
        return left[0];
    }

    /**
     * How many of each of {@code stacks} {@link #put} would find a place for in the storage touching {@code pos}, each asked for on its own
     * and nothing moved: for a carrier that brings only what will be taken.
     */
    public static int[] fits(Level level, BlockPos pos, List<ItemStack> stacks) {
        StoragePut storage = new StoragePut(level, pos);
        return stacks.stream().mapToInt(stack -> stack.getCount() - storage.insert(stack, true).getCount()).toArray();
    }

    /** Why {@link #put} would leave some of {@code stack} over in the storage touching {@code pos}, with nothing moved. */
    public static StorageRefusal refusal(Level level, BlockPos pos, ItemStack stack) {
        StoragePut storage = new StoragePut(level, pos);
        storage.insert(stack, true);
        return storage.why();
    }

    /**
     * Puts back what was just taken out of the storage touching {@code pos} and could not be used. In the order {@link #put} goes by, and
     * then any container with room, whatever the labels say: only a storage with no room at all gives some of it back. What is left of an
     * undone take is dropped, so an undo always comes here and never to {@link #put}, which refuses an item the labels have no place for.
     * What is left of each stack, if anything, goes to {@code rest}, and as in {@link #put} before anyone is told.
     */
    public static void putBack(Level level, BlockPos pos, List<ItemStack> stacks, Consumer<ItemStack> rest) {
        StoragePut storage = new StoragePut(level, pos);
        for (ItemStack stack : stacks) {
            ItemStack left = storage.insertBack(stack);
            if (!left.isEmpty()) {
                rest.accept(left);
            }
        }
        storage.tell();
    }

    /** What {@link #stacks} holds, {@link #compact compacted}: the list sent to a player with the Fabricator's screen open. */
    public static List<ItemStack> forScreen(Level level, BlockPos pos) {
        return compact(stacks(level, pos));
    }
}
