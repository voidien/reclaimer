package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.station.ArtificialMassBlockEntity;
import com.voidreclaimer.station.ArtificialMassMenu;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** Lua functions of the Artificial Mass block (CC: Tweaked generic peripheral): read it, and set its mass. */
public final class ArtificialMassPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("artificial_mass").toString();
    }

    /** Whether it has mass now: it has power and no redstone signal switches it off. */
    @LuaFunction(mainThread = true)
    public final boolean isOnline(ArtificialMassBlockEntity mass) {
        return mass.isLit();
    }

    /** Whether a redstone signal switches it off, which a script can't override. */
    @LuaFunction(mainThread = true)
    public final boolean isPowered(ArtificialMassBlockEntity mass) {
        return mass.isPowered();
    }

    /** The mass it is set to, from 0 to 1. */
    @LuaFunction(mainThread = true)
    public final double getMass(ArtificialMassBlockEntity mass) {
        return mass.mass();
    }

    /**
     * Sets the mass, kept to 0 up to 1 and to the nearest twentieth, as the screen's buttons and the Control Panel's row set it (the owner's
     * Build it on n1208d-cc-setmass-twentieths, 2026-12-08: one rule for all three); returns what it was set to. Less mass is pulled less and
     * uses less power.
     */
    @LuaFunction(mainThread = true)
    public final double setMass(ArtificialMassBlockEntity mass, double asked) {
        return mass.setMass(ArtificialMassMenu.massAfter(asked, 0));
    }

    /** The mass fields pull on now: what it is set to while it runs, 0 while it is dark or switched off. */
    @LuaFunction(mainThread = true)
    public final double getPulledMass(ArtificialMassBlockEntity mass) {
        return mass.pulledMass();
    }

    /**
     * The gravity where the block stands now, whether it runs or not: {@code x}, {@code y} and {@code z} along the world's axes, as
     * shares of normal gravity, every field that reaches it added up. All 0 where no field reaches. What pushes its vessel is this
     * times {@code getPulledMass()}.
     */
    @LuaFunction(mainThread = true)
    public final java.util.Map<String, Double> getGravity(ArtificialMassBlockEntity mass) {
        net.minecraft.world.phys.Vec3 pull = mass.gravityHere();
        return java.util.Map.of("x", pull.x, "y", pull.y, "z", pull.z);
    }

    /** Forge Energy in the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergy(ArtificialMassBlockEntity mass) {
        return mass.storedEnergy();
    }

    /** The size of the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergyCapacity(ArtificialMassBlockEntity mass) {
        return mass.energyCapacity();
    }

    /** Forge Energy it uses each tick it runs, for its mass as set now. */
    @LuaFunction(mainThread = true)
    public final int getEnergyUse(ArtificialMassBlockEntity mass) {
        return mass.energyPerTick();
    }
}
