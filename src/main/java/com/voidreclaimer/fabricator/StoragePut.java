package com.voidreclaimer.fabricator;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.event.StorageSortedEvent;
import com.voidreclaimer.api.event.StorageSortedEvent.Rule;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * One look at the storage a block reaches, to put items into it in order (the owner's answers of 2026-12-21), the nearest container first in
 * each step: one with a label that matches the item ({@link StorageLabels}), one that already holds the item (the same item is enough,
 * whatever its data), one with an overflow label that takes it, an empty one with no label. What finds no place is left over. While no label
 * steers the storage, one that holds the item and then any with room, and with {@code fabricator.sortStorage} off any with room. What each
 * container holds is read at most once a look, and what the look puts in is counted with it, so make one for a job done now and let it go.
 *
 * <p>At a station with a vessel docked, the containers on the asking block's own side of the clamp are gone through first, in every step,
 * and the others only for what is left: a visitor does not fly off with the station's goods because its hold had some already. Only a label
 * on the own side steers the own side: a visitor's changes where the station's goods go in the visitor's hold, and nothing at home.
 *
 * <p>Call {@link #tell} once what was put in, and what is left over, is where it belongs.
 */
final class StoragePut {
    /** A container and what its labels say. */
    private record Shelf(StoredContainer container, StorageLabels labels) {}

    /** One step of the order: the rule it is told by, and which containers it goes to. */
    private record Step(Rule rule, Predicate<Shelf> takes) {}

    private static final List<Step> ANY = List.of(new Step(Rule.ANY, shelf -> true));

    private final Level level;
    private final BlockPos pos;
    private final boolean sorts = Config.FABRICATOR_SORT_STORAGE.get();
    private final List<Shelf> own = new ArrayList<>();
    private final List<Shelf> acrossClamp = new ArrayList<>();
    /** Whether a label steers the own side, and the other side: a label at home steers both. */
    private final boolean ownSteered;
    private final boolean acrossSteered;
    /** The items each container looked into holds, by its place. */
    private final Map<BlockPos, Set<Item>> held = new HashMap<>();
    private final List<StorageSortedEvent> sorted = new ArrayList<>();

    StoragePut(Level level, BlockPos pos) {
        this.level = level;
        this.pos = pos;
        List<Set<BlockPos>> docked = StorageLinks.dockedAt(level, pos);
        for (StoredContainer container : StorageLinks.containers(level, pos)) {
            StorageLabels labels = sorts ? StorageLabels.of(level, container) : StorageLabels.NONE;
            boolean across = docked.stream().anyMatch(vessel -> vessel.contains(container.at()) != vessel.contains(pos));
            (across ? acrossClamp : own).add(new Shelf(container, labels));
        }
        ownSteered = own.stream().anyMatch(shelf -> shelf.labels().any());
        acrossSteered = ownSteered || acrossClamp.stream().anyMatch(shelf -> shelf.labels().any());
    }

    /** Whether the block reaches no container at all. */
    boolean isEmpty() {
        return own.isEmpty() && acrossClamp.isEmpty();
    }

    /**
     * Puts {@code stack} in as far as the order finds a place for it, or only asks what would go in when {@code simulate}. What is left:
     * empty when it all went in. The stack given is not changed.
     */
    ItemStack insert(ItemStack stack, boolean simulate) {
        ItemStack left = place(own, steps(ownSteered, stack), stack.copy(), simulate);
        return place(acrossClamp, steps(acrossSteered, stack), left, simulate);
    }

    /** {@link #insert}, and then into any container with room: for items that came out of the storage, which must not be refused by it. */
    ItemStack insertBack(ItemStack stack) {
        ItemStack left = insert(stack, false);
        return place(acrossClamp, ANY, place(own, ANY, left, false), false);
    }

    private List<Step> steps(boolean steered, ItemStack stack) {
        if (!sorts) {
            return ANY;
        }
        Step holds = new Step(Rule.HOLDS, shelf -> held(shelf).contains(stack.getItem()));
        if (!steered) {
            return List.of(holds, ANY.get(0));
        }
        return List.of(new Step(Rule.LABEL, shelf -> shelf.labels().match(stack)), holds, new Step(Rule.OVERFLOW, shelf -> shelf.labels().takeOver(stack)),
                new Step(Rule.EMPTY, shelf -> !shelf.labels().any() && held(shelf).isEmpty()));
    }

    private ItemStack place(List<Shelf> shelves, List<Step> steps, ItemStack stack, boolean simulate) {
        return StorageOrder.place(shelves, steps.stream().map(Step::takes).toList(), stack, (step, shelf, offered) -> {
            ItemStack in = offered.copy();
            ItemStack left = ItemHandlerHelper.insertItemStacked(shelf.container().handler(), offered, simulate);
            in.shrink(left.getCount());
            if (!simulate && !in.isEmpty()) {
                held.computeIfPresent(shelf.container().at(), (at, items) -> {
                    items.add(in.getItem());
                    return items;
                });
                if (level instanceof ServerLevel server) {
                    sorted.add(new StorageSortedEvent(server, pos, shelf.container().at(), in, steps.get(step).rule()));
                }
            }
            return left;
        }, ItemStack::isEmpty);
    }

    /** Fires {@link StorageSortedEvent} for what went in. Last of all, so a listener that looks finds every item in one place. */
    void tell() {
        List<StorageSortedEvent> told = List.copyOf(sorted);
        sorted.clear();
        told.forEach(NeoForge.EVENT_BUS::post);
    }

    private Set<Item> held(Shelf shelf) {
        return held.computeIfAbsent(shelf.container().at(), at -> items(shelf.container().handler()));
    }

    private static Set<Item> items(IItemHandler handler) {
        Set<Item> items = new HashSet<>();
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack stack = handler.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                items.add(stack.getItem());
            }
        }
        return items;
    }
}
