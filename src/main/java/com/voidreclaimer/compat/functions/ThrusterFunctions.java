package com.voidreclaimer.compat.functions;

import com.voidreclaimer.ship.ChemicalThrusterBlockEntity;
import com.voidreclaimer.ship.ElectricThrusterBlockEntity;
import com.voidreclaimer.ship.ThrusterMath;
import dan200.computercraft.api.lua.LuaFunction;
import java.util.List;
import java.util.Map;

/**
 * Lua functions of the ship thrusters. A computer sets a Chemical, Ion or RCS Thruster's or a Bio
 * Engine's power with Create Propulsion's names ({@code setPower}, {@code setPowerNormalized}, {@code getPower}, the owner's answer
 * {@code n1214e-q-thr-names}), and holds it from redstone and a Helm until it calls {@code release()} or goes (turned off, broken or
 * unloaded: {@code ship/ComputerHold}). The power is the same throttle redstone gives, through the same firing, fuel and energy. A
 * computer also orders a Reaction Wheel Gyroscope's turn ({@code setTurn}) and scales an Airship Propeller's push ({@code setPower}), each
 * held from a Helm the same way (the owner's answers {@code n1214e-q-thr-which}).
 */
public class ThrusterFunctions {
    // ---- Ion and RCS Thrusters --------------------------------------------------------------------------------------

    /** The throttle it runs at, 0 to 1: a computer's, else a Helm's, else redstone's. */
    @LuaFunction(mainThread = true)
    public final double getThrottle(ElectricThrusterBlockEntity thruster) {
        return thruster.throttle();
    }

    /** The force it pushes with right now. */
    @LuaFunction(mainThread = true)
    public final double getForce(ElectricThrusterBlockEntity thruster) {
        return thruster.force();
    }

    @LuaFunction(mainThread = true)
    public final boolean isFiring(ElectricThrusterBlockEntity thruster) {
        return thruster.force() > 0.0;
    }

    /** Forge Energy in the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergy(ElectricThrusterBlockEntity thruster) {
        return thruster.storedEnergy();
    }

    @LuaFunction(mainThread = true)
    public final int getEnergyCapacity(ElectricThrusterBlockEntity thruster) {
        return thruster.energy().getMaxEnergyStored();
    }

    /** The power it runs at now, 0 to 15: a computer's, else a Helm's, else redstone's. */
    @LuaFunction(mainThread = true)
    public final double getPower(ElectricThrusterBlockEntity thruster) {
        return thruster.throttle() * ThrusterMath.MAX_SIGNAL;
    }

    // ---- Reaction Wheel Gyroscope ------------------------------------------------------------------------------------

    /** How fast it is changing the ship's spin right now, degrees per second squared. */
    @LuaFunction(mainThread = true)
    public final double getTurn(com.voidreclaimer.ship.GyroscopeBlockEntity gyroscope) {
        return gyroscope.turnNow();
    }

    /** Forge Energy in the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergy(com.voidreclaimer.ship.GyroscopeBlockEntity gyroscope) {
        return gyroscope.storedEnergy();
    }

    @LuaFunction(mainThread = true)
    public final int getEnergyCapacity(com.voidreclaimer.ship.GyroscopeBlockEntity gyroscope) {
        return gyroscope.energy().getMaxEnergyStored();
    }

    // ---- Airship Propeller -------------------------------------------------------------------------------------------

    /** Whether it is turning fast enough to push. */
    @LuaFunction(mainThread = true)
    public final boolean isActive(com.voidreclaimer.ship.AirshipPropellerBlockEntity propeller) {
        return propeller.isActive();
    }

    /** How hard it pushes at this speed in thin air's terms, by the share a computer allows: what the pressure takes off it is Sable's. */
    @LuaFunction(mainThread = true)
    public final double getThrust(com.voidreclaimer.ship.AirshipPropellerBlockEntity propeller) {
        return propeller.getThrust();
    }

    /** How fast it moves air at this speed. */
    @LuaFunction(mainThread = true)
    public final double getAirflow(com.voidreclaimer.ship.AirshipPropellerBlockEntity propeller) {
        return propeller.getAirflow();
    }

    /** The share of its push it gives now, 0 to 15: a computer's, else 15. */
    @LuaFunction(mainThread = true)
    public final double getPower(com.voidreclaimer.ship.AirshipPropellerBlockEntity propeller) {
        return propeller.share() * ThrusterMath.MAX_SIGNAL;
    }

    // ---- Chemical Thruster ------------------------------------------------------------------------------------------

    /** The throttle it runs at, 0 to 1: a computer's, else a Helm's, else redstone's. */
    @LuaFunction(mainThread = true)
    public final double getThrottle(ChemicalThrusterBlockEntity thruster) {
        return thruster.throttle();
    }

    /** The force it pushes with right now. */
    @LuaFunction(mainThread = true)
    public final double getForce(ChemicalThrusterBlockEntity thruster) {
        return thruster.force();
    }

    @LuaFunction(mainThread = true)
    public final boolean isFiring(ChemicalThrusterBlockEntity thruster) {
        return thruster.force() > 0.0;
    }

    @LuaFunction(mainThread = true)
    public final double getSpeed(ChemicalThrusterBlockEntity thruster) {
        return thruster.getSpeed();
    }

    /** The fuel tank: one {name, amount, capacity} in mB. */
    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> getTanks(ChemicalThrusterBlockEntity thruster) {
        return LuaValues.tanks(thruster.tank());
    }

    /** The power it runs at now, 0 to 15: a computer's, else a Helm's, else redstone's. */
    @LuaFunction(mainThread = true)
    public final double getPower(ChemicalThrusterBlockEntity thruster) {
        return thruster.throttle() * ThrusterMath.MAX_SIGNAL;
    }
}
