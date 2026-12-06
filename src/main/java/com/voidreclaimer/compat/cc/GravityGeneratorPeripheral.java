package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.space.GravityMode;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** Lua functions of the Gravity Generator (CC: Tweaked generic peripheral): read it, switch it on or off, and set its mode, radius and strength. */
public final class GravityGeneratorPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("gravity_generator").toString();
    }

    /** Whether its field is on: it is switched on, has power and no redstone signal switches it off. */
    @LuaFunction(mainThread = true)
    public final boolean isOnline(GravityGeneratorBlockEntity generator) {
        return generator.isLit();
    }

    /** Whether its own switch is on; it still needs power and no redstone signal to run. */
    @LuaFunction(mainThread = true)
    public final boolean isOn(GravityGeneratorBlockEntity generator) {
        return generator.isOn();
    }

    /**
     * Switches it on or off (saved) and returns the switch's state, as the other setters return what they set. Off goes dark at once and
     * takes its field down; on runs from its next tick with power and no signal.
     */
    @LuaFunction(mainThread = true)
    public final boolean setOn(GravityGeneratorBlockEntity generator, boolean on) {
        generator.setOn(on);
        return generator.isOn();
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

    /** "sphere" or "box": the shape set. A box is a plane field's; in point mode the field is a sphere whatever is set. */
    @LuaFunction(mainThread = true)
    public final String getShape(GravityGeneratorBlockEntity generator) {
        return generator.boxShape() ? "box" : "sphere";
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

    /** The box's sides in blocks: width and depth across the face it stands on, height out of it. */
    @LuaFunction(mainThread = true)
    public final java.util.Map<String, Integer> getBox(GravityGeneratorBlockEntity generator) {
        return java.util.Map.of("width", generator.width(), "height", generator.height(), "depth", generator.depth());
    }

    /** Sets the box's sides, each kept to 1 up to {@code getMaxRadius()}; returns what they were set to. */
    @LuaFunction(mainThread = true)
    public final java.util.Map<String, Integer> setBox(GravityGeneratorBlockEntity generator, int width, int height, int depth) {
        generator.setBox(width, height, depth);
        return getBox(generator);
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
