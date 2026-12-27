package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.HangarCradleFunctions;
import com.voidreclaimer.station.HangarCradleBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.IComputerAccess;
import java.util.Map;
import javax.annotation.Nullable;

/** The Hangar Cradle on a CC: Tweaked computer: {@link HangarCradleFunctions}, and the functions that need CC itself. */
public final class HangarCradlePeripheral extends HangarCradleFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("hangar_cradle").toString();
    }

    /**
     * Asks for this pad's events. The calling computer gets {@code vr_hangar_parked} and {@code vr_hangar_left}, each with the ship's name
     * ({@link CCEventBridge}). False if it was listening already. Not kept over a restart of the computer or the server.
     */
    @LuaFunction
    public final boolean listen(HangarCradleBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.listen(block, computer);
    }

    /** Ends {@link #listen}. For the calling computer; false if it was not listening. */
    @LuaFunction
    public final boolean stopListening(HangarCradleBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.stop(block, computer);
    }

    /** What a pipe fills aboard. As {@link DockFillLua#reading}, or nil with no ship parked; any cradle of the pad takes the pipe. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getFilling(HangarCradleBlockEntity cradle) {
        return DockFillLua.reading(cradle);
    }
}
