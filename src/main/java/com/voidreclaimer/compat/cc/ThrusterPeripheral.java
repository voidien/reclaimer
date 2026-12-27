package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.LuaValues;
import com.voidreclaimer.ship.ChemicalThrusterBlockEntity;
import com.voidreclaimer.ship.ElectricThrusterBlockEntity;
import com.voidreclaimer.ship.ThrusterMath;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.IComputerAccess;
import java.util.List;
import java.util.Map;

/**
 * Lua functions of the ship thrusters (CC: Tweaked generic peripheral). A computer sets a Chemical, Ion or RCS Thruster's or a Bio
 * Engine's power with Create Propulsion's names ({@code setPower}, {@code setPowerNormalized}, {@code getPower}, the owner's answer
 * {@code n1214e-q-thr-names}), and holds it from redstone and a Helm until it calls {@code release()} or goes (turned off, broken or
 * unloaded: {@code ship/ComputerHold}). The power is the same throttle redstone gives, through the same firing, fuel and energy. A
 * computer also orders a Reaction Wheel Gyroscope's turn ({@code setTurn}) and scales an Airship Propeller's push ({@code setPower}), each
 * held from a Helm the same way (the owner's answers {@code n1214e-q-thr-which}).
 */
public final class ThrusterPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("thrusters").toString();
    }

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

    /** Sets its power, a whole 0 to 15 as redstone's, and holds it from redstone and a Helm until {@code release()}. */
    @LuaFunction(mainThread = true)
    public final void setPower(ElectricThrusterBlockEntity thruster, IComputerAccess computer, long power) throws LuaException {
        thruster.setComputerThrottle(new AttachedComputer(computer), throttleOf(power));
    }

    /** Sets its power as a share, 0 to 1, and holds it as {@code setPower} does. */
    @LuaFunction(mainThread = true)
    public final void setPowerNormalized(ElectricThrusterBlockEntity thruster, IComputerAccess computer, double power) throws LuaException {
        thruster.setComputerThrottle(new AttachedComputer(computer), share(power));
    }

    /** The power it runs at now, 0 to 15: a computer's, else a Helm's, else redstone's. */
    @LuaFunction(mainThread = true)
    public final double getPower(ElectricThrusterBlockEntity thruster) {
        return thruster.throttle() * ThrusterMath.MAX_SIGNAL;
    }

    /** Gives it back to redstone, if this computer holds it; whether it did. */
    @LuaFunction(mainThread = true)
    public final boolean release(ElectricThrusterBlockEntity thruster, IComputerAccess computer) {
        return thruster.releaseComputer(new AttachedComputer(computer));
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

    /**
     * Orders a turn, held until {@code release()} or the computer goes: {@code pitch} nose up, {@code yaw} turn left and {@code roll} roll
     * right, each -1 to 1 as a Helm's axes, in the frame of a Helm facing the ship's north. A Helm steers with the other gyroscopes.
     */
    @LuaFunction(mainThread = true)
    public final void setTurn(com.voidreclaimer.ship.GyroscopeBlockEntity gyroscope, IComputerAccess computer, double pitch, double yaw, double roll)
            throws LuaException {
        gyroscope.setComputerTurn(new AttachedComputer(computer), axis("pitch", pitch), axis("yaw", yaw), axis("roll", roll));
    }

    /** Gives it back to a Helm, if this computer holds it; whether it did. */
    @LuaFunction(mainThread = true)
    public final boolean release(com.voidreclaimer.ship.GyroscopeBlockEntity gyroscope, IComputerAccess computer) {
        return gyroscope.releaseComputer(new AttachedComputer(computer));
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

    /** Scales its push, a whole 0 (none) to 15 (full), held until {@code release()}; with no computer it pushes fully. */
    @LuaFunction(mainThread = true)
    public final void setPower(com.voidreclaimer.ship.AirshipPropellerBlockEntity propeller, IComputerAccess computer, long power) throws LuaException {
        propeller.setComputerShare(new AttachedComputer(computer), throttleOf(power));
    }

    /** Scales its push as a share, 0 to 1, held as {@code setPower} does. */
    @LuaFunction(mainThread = true)
    public final void setPowerNormalized(com.voidreclaimer.ship.AirshipPropellerBlockEntity propeller, IComputerAccess computer, double power)
            throws LuaException {
        propeller.setComputerShare(new AttachedComputer(computer), share(power));
    }

    /** The share of its push it gives now, 0 to 15: a computer's, else 15. */
    @LuaFunction(mainThread = true)
    public final double getPower(com.voidreclaimer.ship.AirshipPropellerBlockEntity propeller) {
        return propeller.share() * ThrusterMath.MAX_SIGNAL;
    }

    /** Lets it push fully again, if this computer holds it; whether it did. */
    @LuaFunction(mainThread = true)
    public final boolean release(com.voidreclaimer.ship.AirshipPropellerBlockEntity propeller, IComputerAccess computer) {
        return propeller.releaseComputer(new AttachedComputer(computer));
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

    /** Sets its power, a whole 0 to 15 as redstone's, and holds it from redstone and a Helm until {@code release()}. */
    @LuaFunction(mainThread = true)
    public final void setPower(ChemicalThrusterBlockEntity thruster, IComputerAccess computer, long power) throws LuaException {
        thruster.setComputerThrottle(new AttachedComputer(computer), throttleOf(power));
    }

    /** Sets its power as a share, 0 to 1, and holds it as {@code setPower} does. */
    @LuaFunction(mainThread = true)
    public final void setPowerNormalized(ChemicalThrusterBlockEntity thruster, IComputerAccess computer, double power) throws LuaException {
        thruster.setComputerThrottle(new AttachedComputer(computer), share(power));
    }

    /** The power it runs at now, 0 to 15: a computer's, else a Helm's, else redstone's. */
    @LuaFunction(mainThread = true)
    public final double getPower(ChemicalThrusterBlockEntity thruster) {
        return thruster.throttle() * ThrusterMath.MAX_SIGNAL;
    }

    /** Gives it back to redstone, if this computer holds it; whether it did. */
    @LuaFunction(mainThread = true)
    public final boolean release(ChemicalThrusterBlockEntity thruster, IComputerAccess computer) {
        return thruster.releaseComputer(new AttachedComputer(computer));
    }

    /**
     * A {@code setPower} argument as a throttle, clamped to 0 to 15 as Propulsion's is (the owner's answer of 2026-12-14): taken as a long,
     * so a huge number is full power and never wraps round to a small one through an int; CC drops a fraction and refuses not a number.
     */
    static double throttleOf(long power) {
        return ThrusterMath.throttle((int) Math.max(0L, Math.min(ThrusterMath.MAX_SIGNAL, power)));
    }

    /** A {@code setTurn} axis, clamped to -1 to 1 as the powers are (the owner's answer of 2026-12-14); not a number is an error. */
    static double axis(String name, double value) throws LuaException {
        if (Double.isNaN(value)) {
            throw new LuaException(name + " must be a number from -1 to 1, got NaN");
        }
        return Math.max(-1.0, Math.min(1.0, value));
    }

    /**
     * A {@code setPowerNormalized} argument, kept as it is: the block it goes to clamps it to 0 to 1 (the owner's answer of 2026-12-14), and
     * not a number, which a clamp would keep, is an error.
     */
    static double share(double power) throws LuaException {
        if (Double.isNaN(power)) {
            throw new LuaException("power must be a number from 0 to 1, got NaN");
        }
        return power;
    }
}
