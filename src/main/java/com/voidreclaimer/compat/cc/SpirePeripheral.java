package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.SpireFunctions;
import com.voidreclaimer.terraform.SpireBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.IComputerAccess;

/** The Terraforming Spire on a CC: Tweaked computer: {@link SpireFunctions}, and the functions that need CC itself. */
public final class SpirePeripheral extends SpireFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("terraforming_spire").toString();
    }

    /**
     * Asks for this block's events on the calling computer: {@code vr_sector_restored}, for any sector of the planet
     * ({@link CCEventBridge}). False if it was listening already. Not kept over a restart of the computer or the server.
     */
    @LuaFunction
    public final boolean listen(SpireBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.listen(block, computer);
    }

    /** Ends {@link #listen} for the calling computer; false if it was not listening. */
    @LuaFunction
    public final boolean stopListening(SpireBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.stop(block, computer);
    }

    /**
     * Charges and fires the Genesis Pulse, as a right-click would. Returns {@code true}, or {@code false} and why:
     * "busy", "wrong_world" (only on ruined Earth), "not_assembled", "off_planet", "sector_restored", "no_profile",
     * "no_catalyst", "no_water", "no_slurry", "no_rotation" or "sector_busy" (another tower in the sector is charging or pulsing).
     */
    @LuaFunction(mainThread = true)
    public final MethodResult pulse(SpireBlockEntity spire) {
        SpireBlockEntity.Start result = spire.tryStart();
        if (result == SpireBlockEntity.Start.STARTED) {
            return MethodResult.of(true);
        }
        return MethodResult.of(false, result.key());
    }
}
