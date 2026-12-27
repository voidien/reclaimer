package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.ThrusterFunctions;
import com.voidreclaimer.ship.ChemicalThrusterBlockEntity;
import com.voidreclaimer.ship.ElectricThrusterBlockEntity;
import com.voidreclaimer.ship.ThrusterMath;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.IComputerAccess;

/** The ship thrusters on a CC: Tweaked computer: {@link ThrusterFunctions}, and the functions that need CC itself. */
public final class ThrusterPeripheral extends ThrusterFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("thrusters").toString();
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

    /** Gives it back to redstone, if this computer holds it; whether it did. */
    @LuaFunction(mainThread = true)
    public final boolean release(ElectricThrusterBlockEntity thruster, IComputerAccess computer) {
        return thruster.releaseComputer(new AttachedComputer(computer));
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

    /** Lets it push fully again, if this computer holds it; whether it did. */
    @LuaFunction(mainThread = true)
    public final boolean release(com.voidreclaimer.ship.AirshipPropellerBlockEntity propeller, IComputerAccess computer) {
        return propeller.releaseComputer(new AttachedComputer(computer));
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
