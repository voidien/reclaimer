package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.hull.Marking;
import com.voidreclaimer.hull.StenciledPlateBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;

/**
 * Lua functions of a hull plate with markings painted into its sides (CC: Tweaked generic peripheral): the {@link MarkingPeripheral}'s, a side at a time.
 * A side is named by the way it faces, on a ship by the ship's own ways. Painting a bare side and wiping one stay the Stencil's: the last one wiped
 * would take the peripheral away under the script.
 */
public final class StenciledPlatePeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("stenciled_plate").toString();
    }

    private static Direction side(String name) throws LuaException {
        Direction side = Direction.byName(MarkingPeripheral.plain(name));
        if (side == null) {
            throw new LuaException("unknown side '" + name + "': one of up, down, north, south, east, west");
        }
        return side;
    }

    private static StenciledPlateBlockEntity.Side painted(StenciledPlateBlockEntity plate, String name) throws LuaException {
        StenciledPlateBlockEntity.Side side = plate.on(side(name));
        if (side == null) {
            throw new LuaException("nothing is painted on the side '" + name + "': getSides() lists those that are");
        }
        return side;
    }

    /** The painted sides, by the way each faces. */
    @LuaFunction(mainThread = true)
    public final List<String> getSides(StenciledPlateBlockEntity plate) {
        List<String> sides = new ArrayList<>();
        for (Direction side : Direction.values()) {
            if (plate.on(side) != null) {
                sides.add(side.getName());
            }
        }
        return sides;
    }

    /** The name of what {@code side} shows, or nil for a bare one. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final String getMarking(StenciledPlateBlockEntity plate, String side) throws LuaException {
        StenciledPlateBlockEntity.Side on = plate.on(side(side));
        return on == null ? null : on.paint().savedName();
    }

    /** Shows another on a painted side, by its name in any case; it lies as it did. */
    @LuaFunction(mainThread = true)
    public final void setMarking(StenciledPlateBlockEntity plate, String side, String name) throws LuaException {
        Marking to = MarkingPeripheral.marking(name);
        if (to != painted(plate, side).paint().marking()) {
            plate.show(side(side), to);
        }
    }

    /** Every name {@code setMarking} takes. */
    @LuaFunction(mainThread = true)
    public final List<String> getMarkings(StenciledPlateBlockEntity plate) {
        return List.copyOf(Marking.names());
    }

    /** The dye of what {@code side} shows, or nil for a bare one. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final String getColor(StenciledPlateBlockEntity plate, String side) throws LuaException {
        StenciledPlateBlockEntity.Side on = plate.on(side(side));
        return on == null ? null : on.paint().color().getName();
    }

    /** Dyes a painted side, free, and all of the landing circle it is in: one of the sixteen dye names. */
    @LuaFunction(mainThread = true)
    public final void setColor(StenciledPlateBlockEntity plate, String side, String name) throws LuaException {
        painted(plate, side);
        plate.dye(side(side), MarkingPeripheral.dye(name));
    }
}
