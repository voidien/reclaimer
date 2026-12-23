package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.hull.CoverFrameBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;

/** Lua function of the Cover Frame (CC: Tweaked generic peripheral): which block it looks like. */
public final class CoverFramePeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("cover_frame").toString();
    }

    /** The id of the block it looks like, or nil for a bare frame. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final String getCover(CoverFrameBlockEntity frame) {
        return frame.cover() == null ? null : BuiltInRegistries.BLOCK.getKey(frame.cover().getBlock()).toString();
    }
}
