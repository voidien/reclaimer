package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.station.HangarCradleBlockEntity;
import com.voidreclaimer.station.HangarRules;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.IComputerAccess;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;

/** Lua functions of the Hangar Cradle (CC: Tweaked generic peripheral): any cradle of a pad answers for the whole pad. */
public final class HangarCradlePeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("hangar_cradle").toString();
    }

    /**
     * Asks for this pad's events on the calling computer: {@code vr_hangar_parked} and {@code vr_hangar_left}, each with the ship's name
     * ({@link CCEventBridge}). False if it was listening already. Not kept over a restart of the computer or the server.
     */
    @LuaFunction
    public final boolean listen(HangarCradleBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.listen(block, computer);
    }

    /** Ends {@link #listen}. For the calling computer; false if it was not listening. */
    @LuaFunction
    public final boolean stopListening(HangarCradleBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.stop(block, computer);
    }

    /**
     * What the pad does, or why it takes nothing: empty, drawing, parked, leaving, off, not_on_ship, uneven, oversize, or for the ship over
     * it station, held, too_big, too_fast, askew or blocked.
     */
    @LuaFunction(mainThread = true)
    public final String getStatus(HangarCradleBlockEntity cradle) {
        return cradle.padStatus().name().toLowerCase(Locale.ROOT);
    }

    /** Whether a ship is parked on the pad. */
    @LuaFunction(mainThread = true)
    public final boolean isParked(HangarCradleBlockEntity cradle) {
        return cradle.isParked();
    }

    /** The name of the ship parked. Or on its way in; an empty string for none and for one never named. */
    @LuaFunction(mainThread = true)
    public final String getShipName(HangarCradleBlockEntity cradle) {
        return cradle.shipName();
    }

    /** The pad's longer and shorter side, in blocks. */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getPadSize(HangarCradleBlockEntity cradle) {
        HangarRules.Region pad = cradle.region();
        return Map.of("long", pad.longSide(), "short", pad.shortSide());
    }

    /** Lets the parked ship go. Returns leaving, or empty with none parked, or failed. */
    @LuaFunction(mainThread = true)
    public final String release(HangarCradleBlockEntity cradle) {
        return cradle.release().name().toLowerCase(Locale.ROOT);
    }

    /** What a pipe fills aboard. As {@link DockFillLua#reading}, or nil with no ship parked; any cradle of the pad takes the pipe. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getFilling(HangarCradleBlockEntity cradle) {
        return DockFillLua.reading(cradle);
    }

    /** Whether a pipe may fill the ship. The parked ship's tanks, that is, and whether a cable may charge its batteries; on at first. */
    @LuaFunction(mainThread = true)
    public final boolean isFillOn(HangarCradleBlockEntity cradle) {
        return cradle.fills();
    }

    /** Sets {@link #isFillOn}. For the whole pad, this ship and the next, until it is set again; saved. */
    @LuaFunction(mainThread = true)
    public final void setFillOn(HangarCradleBlockEntity cradle, boolean on) {
        cradle.setFills(on);
    }

    /** Whether the pad is on: not switched off by hand or by a computer, and with no redstone signal. */
    @LuaFunction(mainThread = true)
    public final boolean isOn(HangarCradleBlockEntity cradle) {
        return !cradle.isOff() && !cradle.isPowered();
    }

    /** Switches the pad on or off, as sneak-use does. A redstone signal keeps it off either way. */
    @LuaFunction(mainThread = true)
    public final void setOn(HangarCradleBlockEntity cradle, boolean on) {
        cradle.setOn(on);
    }
}
