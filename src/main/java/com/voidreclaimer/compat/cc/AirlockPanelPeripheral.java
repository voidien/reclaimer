package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.hull.AirlockPanelBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import javax.annotation.Nullable;

/** Lua functions of the Airlock Panel: a script asks for a door as a hand on the panel does, never against a redstone signal that holds one open. */
public final class AirlockPanelPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("airlock_panel").toString();
    }

    /** How many doors its room has. The nearest to the panel is counted first; 0 if the room is no airlock. */
    @LuaFunction(mainThread = true)
    public final int getDoorCount(AirlockPanelBlockEntity panel) {
        return panel.ways();
    }

    /** The door that stands open, or nil. Counted from 1. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final Integer getOpenDoor(AirlockPanelBlockEntity panel) {
        int open = panel.openWay();
        return open < 0 ? null : open + 1;
    }

    /** What its lamp shows: {@code "off"} (no airlock), {@code "ready"}, {@code "cycling"} or {@code "held"} (redstone holds a door open). */
    @LuaFunction(mainThread = true)
    public final String getState(AirlockPanelBlockEntity panel) {
        return panel.look().getSerializedName();
    }

    /** Shuts the open door and opens the next one. As a hand on the panel does; false if it can't. */
    @LuaFunction(mainThread = true)
    public final boolean cycle(AirlockPanelBlockEntity panel) {
        return panel.next();
    }

    /** Opens one door once the others are shut. Doors are counted from 1; false if it can't, or if that door is open already. */
    @LuaFunction(mainThread = true)
    public final boolean openDoor(AirlockPanelBlockEntity panel, int door) {
        return panel.open(door - 1);
    }
}
