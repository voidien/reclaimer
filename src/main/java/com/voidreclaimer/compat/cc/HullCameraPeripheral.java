package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.HullCameraFunctions;
import com.voidreclaimer.control.BlockNames;
import com.voidreclaimer.shipcam.CameraTurn;
import com.voidreclaimer.shipcam.HullCameraBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/** The Hull Camera on a CC: Tweaked computer: {@link HullCameraFunctions}, and the functions that need CC itself. */
public final class HullCameraPeripheral extends HullCameraFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("hull_camera").toString();
    }

    /**
     * Names it (an empty name clears it), as any rename of a block does ({@code control/BlockNames}); a name over 32 characters is
     * refused. Returns false when the rename was refused (a datapack's {@code #void_reclaimer:control_panel_no_rename}, or an addon).
     */
    @LuaFunction(mainThread = true)
    public final boolean setLabel(HullCameraBlockEntity camera, String name) throws LuaException {
        if (name.strip().length() > BlockNames.MAX_LENGTH) {
            throw new LuaException("A name is at most " + BlockNames.MAX_LENGTH + " characters");
        }
        return BlockNames.rename(camera, name, null);
    }

    /**
     * Turns it {@code yaw} degrees right of its facing (left below 0) and {@code pitch} up (down below 0), each kept within 60 degrees;
     * the picture turns there at 30 degrees a second. Returns the yaw and pitch it took.
     */
    @LuaFunction(mainThread = true)
    public final MethodResult turn(HullCameraBlockEntity camera, double yaw, double pitch) {
        camera.turn(yaw, pitch);
        return MethodResult.of(CameraTurn.forLua(camera.turnYaw()), CameraTurn.forLua(camera.turnPitch()));
    }

    /** The yaw and pitch it was last turned to, in degrees from its facing (0, 0 until turned). */
    @LuaFunction(mainThread = true)
    public final MethodResult getTurn(HullCameraBlockEntity camera) {
        return MethodResult.of(CameraTurn.forLua(camera.turnYaw()), CameraTurn.forLua(camera.turnPitch()));
    }
}
