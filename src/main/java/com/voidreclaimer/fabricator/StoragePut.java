package com.voidreclaimer.fabricator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * One look at the storage a block reaches, to put items into it in order (the owner's answers of 2026-12-21): first a container that
 * already holds the item (the same item is enough, whatever its data), then any with room, the nearest first each time. What each container
 * holds is read at most once a look, so make one for a job done now and let it go.
 *
 * <p>At a station with a vessel docked, the containers on the asking block's own side of the clamp are gone through first, in every step,
 * and the others only for what is left: a visitor does not fly off with the station's goods because its hold had some already.
 */
final class StoragePut {
    private final List<StoredContainer> own = new ArrayList<>();
    private final List<StoredContainer> acrossClamp = new ArrayList<>();
    /** The items each container looked into holds, by its place. */
    private final Map<BlockPos, Set<Item>> held = new HashMap<>();

    StoragePut(Level level, BlockPos pos) {
        List<Set<BlockPos>> docked = StorageLinks.dockedAt(level, pos);
        for (StoredContainer container : StorageLinks.containers(level, pos)) {
            boolean across = docked.stream().anyMatch(vessel -> vessel.contains(container.at()) != vessel.contains(pos));
            (across ? acrossClamp : own).add(container);
        }
    }

    /** Puts {@code stack} in as far as there is room. What is left: empty when it all went in. The stack given is not changed. */
    ItemStack insert(ItemStack stack) {
        List<Predicate<StoredContainer>> steps = List.of(container -> holds(container, stack.getItem()), container -> true);
        ItemStack left = StorageOrder.place(own, steps, stack.copy(), this::insertInto, ItemStack::isEmpty);
        return StorageOrder.place(acrossClamp, steps, left, this::insertInto, ItemStack::isEmpty);
    }

    private ItemStack insertInto(StoredContainer container, ItemStack stack) {
        return ItemHandlerHelper.insertItemStacked(container.handler(), stack, false);
    }

    private boolean holds(StoredContainer container, Item item) {
        return held.computeIfAbsent(container.at(), at -> items(container.handler())).contains(item);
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
