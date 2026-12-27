package com.voidreclaimer.compat.functions;

import com.voidreclaimer.hull.CoverFrameBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;

/** Lua function of the Cover Frame: which block it looks like. */
public class CoverFrameFunctions {
    /** The id of the block it looks like, or nil for a bare frame. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final String getCover(CoverFrameBlockEntity frame) {
        return frame.cover() == null ? null : BuiltInRegistries.BLOCK.getKey(frame.cover().getBlock()).toString();
    }
}
