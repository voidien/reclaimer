package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.CrewStationBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import javax.annotation.Nullable;

/** Lua functions of the Crew Station (CC: Tweaked generic peripheral). Read-only: a computer gives the controls by the Helm ({@link HelmPeripheral#giveControls}). */
public final class CrewStationPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("crew_station").toString();
    }

    /** The name of whoever sits here, or nil. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final String getSitter(CrewStationBlockEntity station) {
        return station.sitter() == null ? null : station.sitter().getGameProfile().getName();
    }

    /** Whether whoever sits here flies the vessel. */
    @LuaFunction(mainThread = true)
    public final boolean isFlying(CrewStationBlockEntity station) {
        return station.flies();
    }

    /** Whether there is a Helm aboard for this station to work with. */
    @LuaFunction(mainThread = true)
    public final boolean hasHelm(CrewStationBlockEntity station) {
        return station.helm() != null;
    }
}
