package com.voidreclaimer.machine;

import net.minecraft.world.Clearable;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * A machine's block entity that holds items: {@link MachineBlock} drops them when the block is broken. It is {@link Clearable} too,
 * since Sable copies a block into a ship and clears the old one before removing it: what it held must not drop as well.
 */
public interface HoldsItems extends Clearable {
    /** What it holds, every slot of which drops when the block is broken. */
    ItemStackHandler inventory();

    @Override
    default void clearContent() {
        ItemStackHandler inventory = inventory();
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            inventory.setStackInSlot(slot, ItemStack.EMPTY);
        }
    }
}
