package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.StenciledPlateFunctions;
import com.voidreclaimer.hull.StenciledPlateBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;

/** The hull plate with markings painted into its sides on a CC: Tweaked computer: {@link StenciledPlateFunctions}, and the functions that need CC itself. */
public final class StenciledPlatePeripheral extends StenciledPlateFunctions implements GenericPeripheral {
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

    /** The dye of what {@code side} shows, or nil for a bare one. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final String getColor(StenciledPlateBlockEntity plate, String side) throws LuaException {
        StenciledPlateBlockEntity.Side on = plate.on(side(side));
        return on == null ? null : on.paint().color().getName();
    }
}
