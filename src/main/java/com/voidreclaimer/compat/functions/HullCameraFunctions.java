package com.voidreclaimer.compat.functions;

import com.voidreclaimer.control.BlockNames;
import com.voidreclaimer.shipcam.CameraTurn;
import com.voidreclaimer.shipcam.HullCameraBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import javax.annotation.Nullable;

/**
 * Lua functions of the Hull Camera (the plan's {@code cam-cc-api}): its id, name, facing and range, and
 * its turn and zoom ({@code cam-turn}): the server keeps the target, and each player's game eases the picture toward it.
 */
public class HullCameraFunctions {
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
