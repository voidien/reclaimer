package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.control.BlockNames;
import com.voidreclaimer.shipcam.CameraTurn;
import com.voidreclaimer.shipcam.HullCameraBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import javax.annotation.Nullable;

/**
 * Lua functions of the Hull Camera (CC: Tweaked generic peripheral; the plan's {@code cam-cc-api}): its id, name, facing and range, and
 * its turn and zoom ({@code cam-turn}): the server keeps the target, and each player's game eases the picture toward it.
 */
public final class HullCameraPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("hull_camera").toString();
    }

    /** Its id: a whole number unique in the world, which a Video Screen or a Feed Card names it by. */
    @LuaFunction(mainThread = true)
    public final int getId(HullCameraBlockEntity camera) {
        return camera.id();
    }

    /** Its name, or nil when it has none. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final String getLabel(HullCameraBlockEntity camera) {
        return BlockNames.name(camera);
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

    /** The way it looks, as a side's name ({@code "up"}, {@code "north"} and so on): aboard a ship, in the ship's own frame. */
    @LuaFunction(mainThread = true)
    public final String getFacing(HullCameraBlockEntity camera) {
        return camera.facing().getSerializedName();
    }

    /** How far it sees, in blocks: the range set on it, or the config's default (64 unless changed). */
    @LuaFunction(mainThread = true)
    public final int getRange(HullCameraBlockEntity camera) {
        return camera.range();
    }

    /** Sets how far it sees, in blocks: kept between 1 and the config's limit (96 unless changed). Returns the range it took. */
    @LuaFunction(mainThread = true)
    public final int setRange(HullCameraBlockEntity camera, int blocks) {
        return camera.setRange(blocks);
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

    /** Sets its zoom, kept between 1 (its whole view) and 4. Returns the zoom it took. */
    @LuaFunction(mainThread = true)
    public final double setZoom(HullCameraBlockEntity camera, double zoom) {
        return CameraTurn.forLua((float) camera.setZoom(zoom));
    }

    /** Its zoom, 1 to 4 (1 until set). */
    @LuaFunction(mainThread = true)
    public final double getZoom(HullCameraBlockEntity camera) {
        return CameraTurn.forLua(camera.zoom());
    }
}
