package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.control.BlockNames;
import com.voidreclaimer.shipcam.HullCameraBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import javax.annotation.Nullable;

/**
 * Lua functions of the Hull Camera (CC: Tweaked generic peripheral; the plan's {@code cam-cc-api}): its id, name, facing and range.
 * Turn and zoom come with the camera's turn (the plan's PR 7).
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
}
