package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.hull.ShelfBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

/** The Wall Shelf and the Tool Hooks: what is on each place. Read-only: only a hand puts or takes. */
public final class ShelfPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("shelf").toString();
    }

    /** How many places it has. */
    @LuaFunction(mainThread = true)
    public final int getPlaces(ShelfBlockEntity shelf) {
        return shelf.places();
    }

    /** What it shows, by place from 1 at the top left: {@code name}, {@code displayName} and {@code count} each. An empty place is not in it. */
    @LuaFunction(mainThread = true)
    public final Map<Integer, Map<String, Object>> getItems(ShelfBlockEntity shelf) {
        Map<Integer, Map<String, Object>> items = new HashMap<>();
        for (int place = 0; place < shelf.places(); place++) {
            ItemStack stack = shelf.item(place);
            if (!stack.isEmpty()) {
                items.put(place + 1, Map.of("name", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), "displayName", stack.getHoverName().getString(), "count", stack.getCount()));
            }
        }
        return items;
    }

    /** How many things of a mod that is gone it keeps and can't show. */
    @LuaFunction(mainThread = true)
    public final int getUnread(ShelfBlockEntity shelf) {
        return shelf.unread();
    }
}
