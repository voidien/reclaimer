package com.voidreclaimer.compat.cc;

import com.voidreclaimer.relic.WreckDoorBlock;
import dan200.computercraft.api.lua.LuaFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Lua functions of a wreck's door (a capability peripheral): a script reads whether it is open and can't open it, as only waking its wreck does. */
public final class WreckDoorPeripheral extends SpawnTravelPeripherals.AtBlock {
    public WreckDoorPeripheral(Level level, BlockPos pos) {
        super(level, pos, "wreck_door");
    }

    /** Whether it is open. Once open it stays open. */
    @LuaFunction(mainThread = true)
    public final boolean isOpen() {
        return WreckDoorBlock.isOpen(level, pos);
    }
}
