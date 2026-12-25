package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.hull.TableBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

/** The Table: what lies on it. Read-only: only a hand lays or takes. */
public final class TablePeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("table").toString();
    }

    /** What lies on the table: {@code name} and {@code displayName}; nil when nothing does, and nil and {@code unread} when it can't be read. */
    @LuaFunction(mainThread = true)
    public final MethodResult getItem(TableBlockEntity table) {
        ItemStack stack = table.item();
        if (stack.isEmpty()) {
            return table.unread() ? MethodResult.of(null, "unread") : MethodResult.of((Object) null);
        }
        return MethodResult.of(Map.of("name", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), "displayName", stack.getHoverName().getString()));
    }
}
