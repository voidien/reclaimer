package com.voidreclaimer.compat.functions;

import com.voidreclaimer.link.UplinkSeatBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;

/** Lua functions of the Uplink Seat. Read-only: a link needs a player to take it. */
public class UplinkSeatFunctions {
    /** The seat's id, which it keeps for good. */
    @LuaFunction(mainThread = true)
    public final String getSeatId(UplinkSeatBlockEntity seat) {
        return seat.id().toString();
    }

    /** How far the seat reaches now, in blocks. */
    @LuaFunction(mainThread = true)
    public final double getRange(UplinkSeatBlockEntity seat) {
        return seat.range();
    }

    /** Whether a player is linked from this seat. */
    @LuaFunction(mainThread = true)
    public final boolean isOccupied(UplinkSeatBlockEntity seat) {
        return seat.occupant().isPresent();
    }

    /** That player's name, or an empty string. */
    @LuaFunction(mainThread = true)
    public final String getOccupant(UplinkSeatBlockEntity seat) {
        return seat.occupant().map(player -> player.getScoreboardName()).orElse("");
    }

    /** The way it faces, as a side's name ({@code "north"} and so on): aboard a ship, in the ship's own frame. */
    @LuaFunction(mainThread = true)
    public final String getFacing(UplinkSeatBlockEntity seat) {
        return seat.facing().getSerializedName();
    }

    /** Whether it has an Ion Shield Upgrade. */
    @LuaFunction(mainThread = true)
    public final boolean isShielded(UplinkSeatBlockEntity seat) {
        return seat.shielded();
    }
}
