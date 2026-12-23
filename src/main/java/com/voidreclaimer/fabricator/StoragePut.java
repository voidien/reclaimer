package com.voidreclaimer.fabricator;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.event.StorageSortedEvent;
import com.voidreclaimer.api.event.StorageSortedEvent.Rule;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import javax.annotation.Nullable;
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
 * and the others only for what is left: a visitor does not fly off with the station's goods because its hold had some already. A label on
 * the own side steers every side; a visitor's steers that visitor's hold alone, not the own side and not another visitor's.
 *
 * <p>Call {@link #tell} once what was put in, and what is left over, is where it belongs.
 */
final class StoragePut {
    /** A container, what its labels say, and whether a label steers its side: the order for a side with labels, or for one without. */
    private record Shelf(StoredContainer container, StorageLabels labels, boolean steered) {}

    /** One step of the order: the rule it is told by, and which containers it goes to. */
    private record Step(Rule rule, Predicate<Shelf> takes) {}

    /** What came of a container for one item: asked and took it, had no room, would not have it, was not needed, or is not for it. */
    enum Answer { TAKES, FULL, WILL_NOT, SPARE, NEVER }

    /**
     * One container as {@link #look} finds it.
     *
     * @param rule the step it is asked at, or null for {@link Answer#NEVER}
     */
    record Look(StoredContainer container, StorageLabels labels, boolean acrossClamp, @Nullable Rule rule, Answer answer) {}

    private static final List<Step> ANY = List.of(new Step(Rule.ANY, shelf -> true));

    private final Level level;
    private final BlockPos pos;
    private final boolean sorts = Config.FABRICATOR_SORT_STORAGE.get();
    private final List<Shelf> own = new ArrayList<>();
    private final List<Shelf> acrossClamp = new ArrayList<>();
    /** The items each container looked into holds, by its place. */
    private final Map<BlockPos, Set<Item>> held = new HashMap<>();
    private final List<StorageSortedEvent> sorted = new ArrayList<>();
    /** Of the last stack offered: whether a container for it had no room left. */
    private boolean full;
    private StorageRefusal why = StorageRefusal.NONE;
    /** Each container asked so far and what it answered, by its place, while {@link #look} asks; null otherwise. */
    @Nullable
    private Map<BlockPos, Answer> asked;

    StoragePut(Level level, BlockPos pos) {
        this.level = level;
        this.pos = pos;
        List<Set<BlockPos>> docked = StorageLinks.dockedAt(level, pos);
        List<Boolean> home = side(docked, pos);
        Map<StoredContainer, StorageLabels> found = new LinkedHashMap<>();
        Set<List<Boolean>> labelled = new HashSet<>();
        for (StoredContainer container : StorageLinks.containers(level, pos)) {
            StorageLabels labels = sorts ? StorageLabels.of(level, container) : StorageLabels.NONE;
            found.put(container, labels);
            if (labels.any()) {
                labelled.add(side(docked, container.at()));
            }
        }
        found.forEach((container, labels) -> {
            List<Boolean> side = side(docked, container.at());
            (side.equals(home) ? own : acrossClamp).add(new Shelf(container, labels, labelled.contains(home) || labelled.contains(side)));
        });
    }

    /** Which of the docked vessels {@code at} is aboard: two places with the same answer are on one side of every clamp. */
    private static List<Boolean> side(List<Set<BlockPos>> docked, BlockPos at) {
        return docked.stream().map(vessel -> vessel.contains(at)).toList();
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
        full = false;
        List<Step> steps = steps(stack);
        ItemStack left = place(acrossClamp, steps, place(own, steps, stack.copy(), simulate), simulate);
        why = StorageRefusal.of(!left.isEmpty(), !isEmpty(), full);
        return left;
    }

    /** Why the last {@link #insert} left something over; {@link StorageRefusal#NONE} when it all went in. */
    StorageRefusal why() {
        return why;
    }

    /**
     * Every container in the order {@code one}, a single item, is offered to them, then those it is never offered to; {@link #why} says why
     * none takes it. It asks as {@link #insert} does and moves nothing, for {@code fabricator sort} to print.
     */
    List<Look> look(ItemStack one) {
        Map<BlockPos, Answer> answers = new HashMap<>();
        asked = answers;
        insert(one, true);
        asked = null;
        List<Look> looks = new ArrayList<>();
        Set<BlockPos> listed = new HashSet<>();
        List<Step> steps = steps(one);
        for (List<Shelf> side : List.of(own, acrossClamp)) {
            // The order with nothing ever taken: every container that is for the item, each at the step it is asked at.
            StorageOrder.place(side, steps.stream().map(Step::takes).toList(), one, (step, shelf, offered) -> {
                BlockPos at = shelf.container().at();
                listed.add(at);
                looks.add(new Look(shelf.container(), shelf.labels(), side == acrossClamp, steps.get(step).rule(), answers.getOrDefault(at, Answer.SPARE)));
                return offered;
            }, ItemStack::isEmpty);
        }
        for (List<Shelf> side : List.of(own, acrossClamp)) {
            for (Shelf shelf : side) {
                if (!listed.contains(shelf.container().at())) {
                    looks.add(new Look(shelf.container(), shelf.labels(), side == acrossClamp, null, Answer.NEVER));
                }
            }
        }
        return looks;
    }

    /**
     * {@link #insert}, but any container with room takes what the order has no place for: for items that came out of the storage, which must
     * not be refused by it. The own side is gone through to its last free slot before the other side is asked for anything.
     */
    ItemStack insertBack(ItemStack stack) {
        List<Step> steps = steps(stack);
        ItemStack left = place(own, ANY, place(own, steps, stack.copy(), false), false);
        return place(acrossClamp, ANY, place(acrossClamp, steps, left, false), false);
    }

    private List<Step> steps(ItemStack stack) {
        if (!sorts) {
            return ANY;
        }
        return List.of(new Step(Rule.LABEL, shelf -> shelf.labels().match(stack)), new Step(Rule.HOLDS, shelf -> held(shelf).contains(stack.getItem())),
                new Step(Rule.OVERFLOW, shelf -> shelf.labels().takeOver(stack)),
                new Step(Rule.EMPTY, shelf -> shelf.steered() && !shelf.labels().any() && held(shelf).isEmpty()), new Step(Rule.ANY, shelf -> !shelf.steered()));
    }

    private ItemStack place(List<Shelf> shelves, List<Step> steps, ItemStack stack, boolean simulate) {
        return StorageOrder.place(shelves, steps.stream().map(Step::takes).toList(), stack, (step, shelf, offered) -> {
            ItemStack in = offered.copy();
            ItemStack left = ItemHandlerHelper.insertItemStacked(shelf.container().handler(), offered, simulate);
            in.shrink(left.getCount());
            // One that took none of it with a slot free is not full: it will not have the item (a shulker box in a shulker box).
            full |= !left.isEmpty() && (!in.isEmpty() || !hasFreeSlot(shelf.container().handler()));
            if (asked != null) {
                asked.put(shelf.container().at(), !in.isEmpty() ? Answer.TAKES : hasFreeSlot(shelf.container().handler()) ? Answer.WILL_NOT : Answer.FULL);
            }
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

    private static boolean hasFreeSlot(IItemHandler handler) {
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            if (handler.getStackInSlot(slot).isEmpty()) {
                return true;
            }
        }
        return false;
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
