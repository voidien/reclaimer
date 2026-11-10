package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.space.GravityMode;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** Lua functions of the Gravity Generator (CC: Tweaked generic peripheral): read it, and set its mode, radius and strength. */
public final class GravityGeneratorPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("gravity_generator").toString();
    }

    /** Whether its field is on: it has power and no redstone signal switches it off. */
    @LuaFunction(mainThread = true)
    public final boolean isOnline(GravityGeneratorBlockEntity generator) {
        return generator.isLit();
    }

    /** Whether a redstone signal switches it off, which a script can't override. */
    @LuaFunction(mainThread = true)
    public final boolean isPowered(GravityGeneratorBlockEntity generator) {
        return generator.isPowered();
    }

    /** "point" (toward itself) or "plane" (onto the face it stands on). */
    @LuaFunction(mainThread = true)
    public final String getMode(GravityGeneratorBlockEntity generator) {
        return generator.mode().id();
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

    /** The field's radius, in blocks. */
    @LuaFunction(mainThread = true)
    public final int getRadius(GravityGeneratorBlockEntity generator) {
        return generator.radius();
    }

    /** Sets the radius, kept to 1 up to {@code getMaxRadius()}; returns what it was set to. */
    @LuaFunction(mainThread = true)
    public final int setRadius(GravityGeneratorBlockEntity generator, int radius) {
        return generator.setRadius(radius);
    }

    /** The largest radius this world allows. */
    @LuaFunction(mainThread = true)
    public final int getMaxRadius(GravityGeneratorBlockEntity generator) {
        return GravityGeneratorBlockEntity.maxRadius();
    }

    /** The field's strength, from -1 to 1 of normal gravity: negative pushes away. */
    @LuaFunction(mainThread = true)
    public final double getStrength(GravityGeneratorBlockEntity generator) {
        return generator.strength();
    }

    /** Sets the strength, kept to -1 up to 1; returns what it was set to. Negative pushes away; a weaker field, either way, uses less power. */
    @LuaFunction(mainThread = true)
    public final double setStrength(GravityGeneratorBlockEntity generator, double strength) {
        return generator.setStrength(strength);
    }

    /** Forge Energy in the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergy(GravityGeneratorBlockEntity generator) {
        return generator.storedEnergy();
    }

    /** The size of the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergyCapacity(GravityGeneratorBlockEntity generator) {
        return generator.energyCapacity();
    }

    /** Forge Energy it uses each tick it runs, for its field as set now. */
    @LuaFunction(mainThread = true)
    public final int getEnergyUse(GravityGeneratorBlockEntity generator) {
        return generator.energyPerTick();
    }
}
