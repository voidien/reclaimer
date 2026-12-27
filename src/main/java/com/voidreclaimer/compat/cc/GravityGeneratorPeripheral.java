package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.GravityGeneratorFunctions;
import com.voidreclaimer.space.GravityMode;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Gravity Generator on a CC: Tweaked computer: {@link GravityGeneratorFunctions}, and the functions that need CC itself. */
public final class GravityGeneratorPeripheral extends GravityGeneratorFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("gravity_generator").toString();
    }

    /** Sets the mode, "point" or "plane". */
    @LuaFunction(mainThread = true)
    public final String setMode(GravityGeneratorBlockEntity generator, String mode) throws LuaException {
        for (GravityMode each : GravityMode.values()) {
            if (each.id().equalsIgnoreCase(mode)) {
                generator.setMode(each);
                return each.id();
            }
        }
        throw new LuaException("unknown mode '" + mode + "': point or plane");
    }

    /** Sets the shape, "sphere" or "box". */
    @LuaFunction(mainThread = true)
    public final String setShape(GravityGeneratorBlockEntity generator, String shape) throws LuaException {
        if (!"sphere".equalsIgnoreCase(shape) && !"box".equalsIgnoreCase(shape)) {
            throw new LuaException("unknown shape '" + shape + "': sphere or box");
        }
        generator.setBoxShape("box".equalsIgnoreCase(shape));
        return getShape(generator);
    }
}
