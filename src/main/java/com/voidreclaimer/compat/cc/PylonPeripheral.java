package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.shield.PylonBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.IComputerAccess;

/** Lua functions of a Climate Shield pylon (CC: Tweaked generic peripheral). Read-only. */
public final class PylonPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("shield_pylon").toString();
    }

    /**
     * Asks for this block's events on the calling computer: {@code vr_pylon_charged} ({@link CCEventBridge}). False if it was
     * listening already. Not kept over a restart of the computer or the server.
     */
    @LuaFunction
    public final boolean listen(PylonBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.listen(block, computer);
    }

    /** Ends {@link #listen} for the calling computer; false if it was not listening. */
    @LuaFunction
    public final boolean stopListening(PylonBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.stop(block, computer);
    }

    /** Whether a Quantum Receiver (or another of {@code #void_reclaimer:pylon_drivers}) turns it: nothing else charges it. */
    @LuaFunction(mainThread = true)
    public final boolean isReceiverDriven(PylonBlockEntity pylon) {
        return pylon.drivenByReceiver();
    }

    /** Whether its whole shape has been filled. */
    @LuaFunction(mainThread = true)
    public final boolean isRaised(PylonBlockEntity pylon) {
        return pylon.raised();
    }

    /** Shield Cells it has taken. */
    @LuaFunction(mainThread = true)
    public final int getCells(PylonBlockEntity pylon) {
        return pylon.cells();
    }

    /** Shield Cells it needs before it can charge. */
    @LuaFunction(mainThread = true)
    public final int getCellsNeeded(PylonBlockEntity pylon) {
        return pylon.cellsNeeded();
    }

    /** Millibuckets of Bio-Nutrient Slurry it holds. */
    @LuaFunction(mainThread = true)
    public final int getSlurry(PylonBlockEntity pylon) {
        return pylon.slurry().getFluidAmount();
    }

    /** How far its charge has come, from 0 to 1. */
    @LuaFunction(mainThread = true)
    public final double getCharge(PylonBlockEntity pylon) {
        return pylon.charge();
    }

    /** The corner sector it stands in, numbered from 0. */
    /** The share of its stress the Dyson swarm carries now, from 0 to the config's most (a quarter), by the Forge Energy it is fed. */
    @LuaFunction(mainThread = true)
    public final double getSwarmShare(PylonBlockEntity pylon) {
        return pylon.swarmCarried();
    }

    /** Forge Energy it took a tick over the last second, on average. */
    @LuaFunction(mainThread = true)
    public final int getSwarmEnergy(PylonBlockEntity pylon) {
        return pylon.swarmEnergy();
    }

    @LuaFunction(mainThread = true)
    public final int getSector(PylonBlockEntity pylon) {
        return pylon.sector();
    }
}
