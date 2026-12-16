package com.voidreclaimer.compat.cc;

import com.voidreclaimer.display.HoloText;
import com.voidreclaimer.marks.ProgramHud;
import com.voidreclaimer.marks.Waypoint;
import dan200.computercraft.api.lua.IArguments;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.MethodResult;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.Vec3;

/**
 * The waypoint calls on the {@code "hud"} display's handle (docs/CC_PERIPHERALS.md, "The hud display"; the {@code display-hud2d} PR,
 * which moved them from the {@code hud} global, gone since {@code display-hud-retire}): the arguments, returns and refusal words the global
 * had, over {@link ProgramHud}. Server thread.
 */
final class HudWaypointCalls {
    private HudWaypointCalls() {}

    static MethodResult result(ProgramHud.Result result) {
        return result.done() ? MethodResult.of(true) : MethodResult.of(false, result.why());
    }

    /** {@code addWaypoint(name, x, y, z[, colour])}: a waypoint in the computer's dimension, or its own of that name moved. */
    static MethodResult add(MinecraftServer server, ProgramHud.Caller caller, IArguments args) throws LuaException {
        String name = args.getString(0);
        Vec3 at = new Vec3(args.getFiniteDouble(1), args.getFiniteDouble(2), args.getFiniteDouble(3));
        Integer colour = args.get(4) == null ? Integer.valueOf(Waypoint.DEFAULT_COLOUR) : HoloText.color(args.get(4));
        if (colour == null) {
            throw badColour(5);
        }
        return result(ProgramHud.addWaypoint(server, caller, name, at, colour));
    }

    /** {@code removeWaypoint(name)}: one the computer made. */
    static MethodResult remove(MinecraftServer server, ProgramHud.Caller caller, String name) {
        return result(ProgramHud.removeWaypoint(server, caller, name));
    }

    /** {@code showWaypoint(name, shown)}: one the computer made, on the HUD or off it. */
    static MethodResult show(MinecraftServer server, ProgramHud.Caller caller, String name, boolean shown) {
        return result(ProgramHud.showWaypoint(server, caller, name, shown));
    }

    /** {@code getWaypoints()}: every waypoint of the player, a list of tables, or {@code nil} and why. */
    static MethodResult list(MinecraftServer server, ProgramHud.Caller caller) {
        ProgramHud.Read<List<Waypoint>> read = ProgramHud.waypoints(server, caller);
        if (read.value() == null) {
            return MethodResult.of(null, read.why());
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Waypoint waypoint : read.value()) {
            Map<String, Object> row = new HashMap<>();
            row.put("name", waypoint.name());
            row.put("x", waypoint.at().x);
            row.put("y", waypoint.at().y);
            row.put("z", waypoint.at().z);
            row.put("dimension", waypoint.dimension().location().toString());
            row.put("colour", waypoint.colour());
            row.put("shown", waypoint.shown());
            row.put("source", waypoint.source().toString());
            row.put("mine", waypoint.source().equals(ProgramHud.source(caller.id())));
            out.add(row);
        }
        return MethodResult.of(out);
    }

    static LuaException badColour(int argument) {
        return new LuaException("bad argument #" + argument + " (expected a colour: 0xRRGGBB, \"#RRGGBB\" or a dye name)");
    }
}
