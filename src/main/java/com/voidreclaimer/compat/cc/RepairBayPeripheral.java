package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.RepairBayFunctions;
import com.voidreclaimer.helper.RepairWork;
import com.voidreclaimer.station.RepairBayBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.IComputerAccess;
import java.util.Map;

/** The Repair Bay on a CC: Tweaked computer: {@link RepairBayFunctions}, and the functions that need CC itself. */
public final class RepairBayPeripheral extends RepairBayFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("repair_bay").toString();
    }

    /**
     * Asks for this bay's events on the calling computer: {@code vr_repair_short}, with the vessel's name and what the bay lacks, and
     * {@code vr_repair_done}, with the vessel's name and the blocks put back and mended ({@link CCEventBridge}). False if it was listening already. Not kept over a restart of the computer or the server.
     */
    @LuaFunction
    public final boolean listen(RepairBayBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.listen(block, computer);
    }

    /** Ends {@link #listen} for the calling computer; false if it was not listening. */
    @LuaFunction
    public final boolean stopListening(RepairBayBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.stop(block, computer);
    }

    /**
     * Everything the rest of the work on the held vessel wants against what is to hand now, or nil when the bay holds none: {@code vessel},
     * {@code items} by item id and {@code dust} by kind, each {@code {need, have, short}}, {@code energy} {@code {need, have, short}} in FE,
     * the counts {@code ghosts}, {@code unloaded}, {@code notFromItems}, {@code cracks}, {@code stages} and {@code steps}, and
     * {@code enough} ({@link BayNeeds#of}). {@code getStatus}'s {@code lack} names only the first thing short; this is the whole bill.
     */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getNeeds(RepairBayBlockEntity bay) {
        RepairWork.Bill bill = bay.bill();
        return bill == null ? null : BayNeeds.of(bay.heldName(), bill, bay.fePerBlock(), bay.energy().stored());
    }
}
