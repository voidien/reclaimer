package com.voidreclaimer.fabricator;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;

/**
 * Where a cancelled job's items go back to (the owner's answer of 2026-11-14: each item back to where it came from). A job keeps which of
 * the items it took the storage paid ({@link FabricatorJob#fromStorage}); this splits what it took into the storage's part and the
 * body's. Pure over item stacks, so it is tested without a world.
 */
public final class JobReturn {
    /**
     * What a cancel gives back, split by who paid it.
     *
     * @param storage the items the storage paid, to go back into it
     * @param body    everything else the job took: the body's own, to go to whoever cancels
     */
    public record Split(List<ItemStack> storage, List<ItemStack> body) {}

    private JobReturn() {}

    /**
     * Splits {@code paid} into what the storage paid and the rest. Never more of an item goes to the storage than the job took, whatever
     * {@code fromStorage} says (a save that was edited, or from a later version, cannot make items): each stack of it is matched against
     * what is left of {@code paid}, by item and components, and gives up at most that much. The two lists add up to {@code paid} exactly.
     * Nothing in either argument is changed.
     */
    public static Split split(List<ItemStack> paid, List<ItemStack> fromStorage) {
        List<ItemStack> body = new ArrayList<>();
        for (ItemStack stack : paid) {
            if (!stack.isEmpty()) {
                body.add(stack.copy());
            }
        }
        List<ItemStack> storage = new ArrayList<>();
        for (ItemStack owed : fromStorage) {
            int left = owed.getCount();
            for (ItemStack have : body) {
                if (left <= 0) {
                    break;
                }
                if (!have.isEmpty() && ItemStack.isSameItemSameComponents(have, owed)) {
                    int move = Math.min(left, have.getCount());
                    have.shrink(move);
                    left -= move;
                    storage.add(owed.copyWithCount(move));
                }
            }
        }
        body.removeIf(ItemStack::isEmpty);
        return new Split(storage, body);
    }
}
