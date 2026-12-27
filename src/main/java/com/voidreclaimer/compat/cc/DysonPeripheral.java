package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.DysonFunctions;
import com.voidreclaimer.dyson.DysonSphereData;
import com.voidreclaimer.launch.LaunchControllerBlockEntity;
import com.voidreclaimer.machine.MassDriverBaseBlockEntity;
import com.voidreclaimer.machine.QuantumReceiverBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.IComputerAccess;
import java.util.Map;
import net.minecraft.world.level.block.entity.BlockEntity;

/** The Dyson launch chain on a CC: Tweaked computer: {@link DysonFunctions}, and the functions that need CC itself. */
public final class DysonPeripheral extends DysonFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("dyson").toString();
    }

    /** The sphere as the server sees it: launch counters, sky tier, shell progress and remaining sunlight. */
    static Map<String, Object> sphere(BlockEntity entity) {
        return SkyReadings.dyson(DysonSphereData.of(entity.getLevel()));
    }

    // ---- Launch Controller (the launch complex) ---------------------------------------------------------------------

    /**
     * Asks for this block's events on the calling computer: {@code vr_launch} ({@link CCEventBridge}). False if it was listening already.
     * Not kept over a restart of the computer or the server.
     */
    @LuaFunction
    public final boolean listen(LaunchControllerBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.listen(block, computer);
    }

    /** Ends {@link #listen} for the calling computer; false if it was not listening. */
    @LuaFunction
    public final boolean stopListening(LaunchControllerBlockEntity block, IComputerAccess computer) {
        return ListeningComputers.stop(block, computer);
    }

    @LuaFunction(mainThread = true)
    public final Map<String, Object> getSphere(LaunchControllerBlockEntity controller) {
        return sphere(controller);
    }

    @LuaFunction(mainThread = true)
    public final Map<String, Object> getSphere(MassDriverBaseBlockEntity base) {
        return sphere(base);
    }

    @LuaFunction(mainThread = true)
    public final Map<String, Object> getSphere(QuantumReceiverBlockEntity receiver) {
        return sphere(receiver);
    }
}
