package com.voidreclaimer.compat.functions;

import com.voidreclaimer.fabricator.StorageLabelBlock;
import com.voidreclaimer.fabricator.StorageLabelBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import net.minecraft.world.item.ItemStack;

/**
 * Lua functions of the Storage Label (the owner's answers of 2026-12-21): a computer reads what any label
 * shows, sets and clears a plain item, and flips the overflow mark. A Create filter in the slot is a real item, so a computer neither takes
 * it out nor puts one in.
 */
public class StorageLabelFunctions {
    /** Blanks the label; false, changing nothing, while the slot holds a real filter or the label keeps one that can't be read. */
    @LuaFunction(mainThread = true)
    public final boolean clearFilter(StorageLabelBlockEntity label) {
        return label.setPlain(ItemStack.EMPTY);
    }

    /** Whether the label is marked as an overflow. */
    @LuaFunction(mainThread = true)
    public final boolean isOverflow(StorageLabelBlockEntity label) {
        return label.overflow();
    }

    /** Marks the label as an overflow, or takes the mark off, as a wrench does; what it shows stays. */
    @LuaFunction(mainThread = true)
    public final void setOverflow(StorageLabelBlockEntity label, boolean overflow) {
        StorageLabelBlock.setOverflow(label.getLevel(), label.getBlockPos(), label.getBlockState(), overflow);
    }
}
