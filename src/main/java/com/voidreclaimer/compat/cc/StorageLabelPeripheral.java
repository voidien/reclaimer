package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.StorageLabelBlock;
import com.voidreclaimer.fabricator.StorageLabelBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Lua functions of the Storage Label (CC: Tweaked generic peripheral; the owner's answers of 2026-12-21): a computer reads what any label
 * shows, sets and clears a plain item, and flips the overflow mark. A Create filter in the slot is a real item, so a computer neither takes
 * it out nor puts one in.
 */
public final class StorageLabelPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("storage_label").toString();
    }

    /** What the label shows: {@code name}, {@code displayName} and {@code filterItem} (true for a real Create filter); nil when it is blank, and nil and {@code unread} when it can't be read. */
    @LuaFunction(mainThread = true)
    public final MethodResult getFilter(StorageLabelBlockEntity label) {
        ItemStack filter = label.filter();
        if (filter.isEmpty()) {
            return label.filterUnread() ? MethodResult.of(null, "unread") : MethodResult.of((Object) null);
        }
        Map<String, Object> table = new HashMap<>();
        table.put("name", BuiltInRegistries.ITEM.getKey(filter.getItem()).toString());
        table.put("displayName", filter.getHoverName().getString());
        table.put("filterItem", label.holdsFilterItem());
        return MethodResult.of(table);
    }

    /** Shows a plain item by its id; false, changing nothing, while the slot holds a real filter. */
    @LuaFunction(mainThread = true)
    public final boolean setFilter(StorageLabelBlockEntity label, String item) throws LuaException {
        ResourceLocation id = ResourceLocation.tryParse(item);
        ItemStack stack = id == null ? ItemStack.EMPTY : BuiltInRegistries.ITEM.getOptional(id).map(ItemStack::new).orElse(ItemStack.EMPTY);
        if (stack.isEmpty()) {
            throw new LuaException("Unknown item " + item);
        }
        if (StorageLabelBlockEntity.isFilterItem(stack)) {
            throw new LuaException(item + " is a real filter: put it in by hand");
        }
        return label.setPlain(stack);
    }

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
