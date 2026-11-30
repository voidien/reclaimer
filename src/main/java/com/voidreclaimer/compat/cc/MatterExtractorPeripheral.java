package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.MatterExtractorBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/**
 * Lua functions of the Matter Extractor (CC: Tweaked generic peripheral; black holes Phase 6 PR 5): whether its casing is formed and the
 * Forge Energy it holds. What it is working, its rate and why not come with the server pass (PR 6).
 */
public final class MatterExtractorPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("matter_extractor").toString();
    }

    /** Whether its 3 x 3 x 3 casing is formed. */
    @LuaFunction(mainThread = true)
    public final boolean isFormed(MatterExtractorBlockEntity extractor) {
        return extractor.formed();
    }

    /** Forge Energy it holds. */
    @LuaFunction(mainThread = true)
    public final long getEnergy(MatterExtractorBlockEntity extractor) {
        return extractor.stored();
    }

    /** The most it holds. */
    @LuaFunction(mainThread = true)
    public final long getEnergyCapacity(MatterExtractorBlockEntity extractor) {
        return extractor.capacity();
    }
}
