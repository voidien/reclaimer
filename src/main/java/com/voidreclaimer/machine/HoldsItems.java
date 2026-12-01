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

    /**
     * Emptied without a drop: its slots, and in a machine that keeps stacks it can't read ({@link com.voidreclaimer.registry.KeepsUnread})
     * every list of those too, since Sable copies the block into a ship and clears the old one, and the copy has it all.
     */
    @Override
    default void clearContent() {
        emptySlots();
        if (this instanceof com.voidreclaimer.registry.KeepsUnread keeps) {
            keeps.keptLists().forEach(list -> list.keep().accept(java.util.List.of()));
        }
    }

    /**
     * Its slots emptied and nothing else: as it breaks, once they have dropped, what it kept as saved and can't read stays for its item to
     * carry (L134), as the loot table reads the block after this when a player breaks it.
     */
    default void emptySlots() {
        ItemStackHandler inventory = inventory();
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            inventory.setStackInSlot(slot, ItemStack.EMPTY);
        }
    }

    /**
     * As it breaks, before its slots drop: drops what it kept as saved that can be read now; the rest stays for its item (L134). Nothing
     * for a machine that keeps no such stacks.
     */
    default void dropKeptAsItBreaks(net.minecraft.world.level.Level level) {
    }
}
