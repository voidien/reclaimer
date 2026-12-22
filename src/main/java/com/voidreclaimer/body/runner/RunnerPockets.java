package com.voidreclaimer.body.runner;

import com.voidreclaimer.body.InventoryLock;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * An inventory as a Runner uses it. It takes only from the main rows, never from the hotbar, the hand or what is worn, and puts in only
 * where a pickup could go ({@link InventoryLock}), never dropping what has no room.
 */
final class RunnerPockets {
    /** The first slot past the hotbar. */
    static final int FIRST = Inventory.getSelectionSize();

    private RunnerPockets() {}

    /** How many of {@code item} the body has, whatever their data: the inventory, the offhand and what the player holds on the cursor. */
    static int count(Inventory inventory, Item item) {
        int count = 0;
        for (ItemStack stack : inventory.items) {
            count += stack.is(item) ? stack.getCount() : 0;
        }
        ItemStack offhand = inventory.offhand.get(0);
        ItemStack cursor = inventory.player.containerMenu.getCarried();
        return count + (offhand.is(item) ? offhand.getCount() : 0) + (cursor.is(item) ? cursor.getCount() : 0);
    }

    /** How many of {@code stack} would go in. */
    static int room(Inventory inventory, ItemStack stack) {
        return stack.getCount() - fill(inventory, stack, true).getCount();
    }

    /** Puts {@code stack} in as far as there is room: first where the same is, then an empty main slot, then an empty hotbar slot. What is left. */
    static ItemStack put(Inventory inventory, ItemStack stack) {
        return fill(inventory, stack, false);
    }

    private static ItemStack fill(Inventory inventory, ItemStack stack, boolean simulate) {
        ItemStack left = stack.copy();
        int most = Math.min(left.getMaxStackSize(), inventory.getMaxStackSize());
        for (int slot = 0; slot < inventory.items.size() && !left.isEmpty(); slot++) {
            ItemStack there = inventory.items.get(slot);
            if (!there.isEmpty() && ItemStack.isSameItemSameComponents(there, left) && !InventoryLock.keepsOut(inventory, slot)) {
                int in = Math.min(left.getCount(), most - there.getCount());
                if (in > 0) {
                    left.shrink(in);
                    if (!simulate) {
                        there.grow(in);
                    }
                }
            }
        }
        for (int i = 0; i < inventory.items.size() && !left.isEmpty(); i++) {
            int slot = (FIRST + i) % inventory.items.size();
            if (inventory.items.get(slot).isEmpty() && !InventoryLock.keepsOut(inventory, slot)) {
                ItemStack in = left.split(most);
                if (!simulate) {
                    inventory.items.set(slot, in);
                }
            }
        }
        if (!simulate) {
            inventory.setChanged();
        }
        return left;
    }
}
