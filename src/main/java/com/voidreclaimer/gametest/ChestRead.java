package com.voidreclaimer.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * What a script sees of a chest through CC: Tweaked's own {@code list()} (the generic inventory method; the Core's and the Anchor's own
 * {@code list()} were deleted, {@code t1118a-core-own-list-shadowed}): the slot number of each slot that holds something, and its stack.
 * A test reads the same handler the real computer's {@code list()} does.
 */
public final class ChestRead {
    private ChestRead() {}

    /** The filled slots of {@code chest}, by slot number. */
    public static Map<Integer, ItemStack> filled(IItemHandler chest) {
        Map<Integer, ItemStack> out = new LinkedHashMap<>();
        for (int slot = 0; slot < chest.getSlots(); slot++) {
            ItemStack stack = chest.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                out.put(slot + 1, stack.copy());
            }
        }
        return out;
    }
}
