package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.shield.PylonBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** Lua functions of a Climate Shield pylon (CC: Tweaked generic peripheral). Read-only. */
public final class PylonPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("shield_pylon").toString();
    }

    /** Whether its whole shape has been filled. */
    @LuaFunction(mainThread = true)
    public final boolean isRaised(PylonBlockEntity pylon) {
        return pylon.raised();
    }

    /** Shield Cells it has taken. */
    @LuaFunction(mainThread = true)
    public final int getCells(PylonBlockEntity pylon) {
        return pylon.cells();
    }

    /** Shield Cells it needs before it can charge. */
    @LuaFunction(mainThread = true)
    public final int getCellsNeeded(PylonBlockEntity pylon) {
        return pylon.cellsNeeded();
    }

    /** Millibuckets of Bio-Nutrient Slurry it holds. */
    @LuaFunction(mainThread = true)
    public final int getSlurry(PylonBlockEntity pylon) {
        return pylon.slurry().getFluidAmount();
    }

    /** How far its charge has come, from 0 to 1. */
    @LuaFunction(mainThread = true)
    public final double getCharge(PylonBlockEntity pylon) {
        return pylon.charge();
    }

    /** The corner sector it stands in, numbered from 0. */
    @LuaFunction(mainThread = true)
    public final int getSector(PylonBlockEntity pylon) {
        return pylon.sector();
    }
}
