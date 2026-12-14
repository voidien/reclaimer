package com.voidreclaimer.compat.cc;

import com.voidreclaimer.Config;
import com.voidreclaimer.display.HoloText;
import com.voidreclaimer.marks.PlayerWaypoints;
import com.voidreclaimer.marks.ProgramHud;
import com.voidreclaimer.marks.ProgramPanel;
import com.voidreclaimer.marks.Waypoint;
import dan200.computercraft.api.lua.IArguments;
import dan200.computercraft.api.lua.IComputerSystem;
import dan200.computercraft.api.lua.ILuaAPI;
import dan200.computercraft.api.lua.ILuaAPIFactory;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.ILuaContext;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * The global {@code hud} API on every computer, turtle and pocket computer (docs/design/ui.md, "HUD Link"; docs/CC_PERIPHERALS.md, "The
 * hud API"): a program draws a panel of lines and gauges on the HUD of the player its computer counts as ({@link ComputerPlacers}), and
 * keeps waypoints in that player's list, while the player's core carries a HUD Link. A change gives {@code true}, or {@code false} and why;
 * a read gives its value, or {@code nil} and why. Every call runs on the server thread and goes through {@link ProgramHud}, where the rules
 * are. Registered with CC as a factory, one for each computer, as {@link ComputerBootWatch} is.
 */
final class HudApi implements ILuaAPI {
    private final IComputerSystem system;

    private HudApi(IComputerSystem system) {
        this.system = system;
    }

    /** The factory {@code CCCompat} registers with CC: one API for each computer. */
    static ILuaAPIFactory factory() {
        return HudApi::new;
    }

    @Override
    public String[] getNames() {
        return new String[] {"hud"};
    }

    private ProgramHud.Caller caller() {
        ServerLevel level = system.getLevel();
        return new ProgramHud.Caller(system.getID(), system.getLabel(), level == null ? Level.OVERWORLD : level.dimension());
    }

    private MinecraftServer server() throws LuaException {
        ServerLevel level = system.getLevel();
        MinecraftServer server = level != null ? level.getServer() : ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            throw new LuaException("no server");
        }
        return server;
    }

    /** A change a program asked for, run on the server thread; its caller (and boot) was taken on the computer's thread when it called. */
    private interface Change {
        ProgramHud.Result run() throws LuaException;
    }

    private static MethodResult onServer(ILuaContext context, Change change) throws LuaException {
        return context.executeMainThreadTask(() -> result(change.run()).getResult());
    }

    private static MethodResult result(ProgramHud.Result result) {
        return result.done() ? MethodResult.of(true) : MethodResult.of(false, result.why());
    }

    /** {@code true}, or {@code false} and why this computer cannot draw: {@code "no_player"}, {@code "player_offline"} or {@code "no_link"}. */
    @LuaFunction(mainThread = true)
    public final MethodResult isLinked() throws LuaException {
        ProgramHud.Read<?> reach = ProgramHud.reach(server(), system.getID());
        return reach.value() != null ? MethodResult.of(true) : MethodResult.of(false, reach.why());
    }

    /** {@code setLine(n, text[, colour])}: line {@code n} of this computer's panel; {@code nil} text takes it away. */
    @LuaFunction
    public final MethodResult setLine(ILuaContext context, IArguments args) throws LuaException {
        int index = args.getInt(0);
        String text = args.get(1) == null ? null : args.getString(1);
        int colour = colour(args, 2);
        ProgramHud.Caller caller = caller();
        return onServer(context, () -> ProgramHud.setLine(server(), caller, index, text, colour));
    }

    /** {@code setLines({ ... }[, colour])}: every line of this computer's panel at once, numbered from 1; {@code {}} takes them away. */
    @LuaFunction
    public final MethodResult setLines(ILuaContext context, IArguments args) throws LuaException {
        Map<?, ?> table = args.getTable(0);
        List<String> texts = new ArrayList<>();
        for (int i = 1; table.containsKey((double) i); i++) {
            if (!(table.get((double) i) instanceof String text)) {
                throw new LuaException("bad argument #1 (line " + i + " is not a string)");
            }
            texts.add(text);
        }
        int colour = colour(args, 1);
        ProgramHud.Caller caller = caller();
        return onServer(context, () -> ProgramHud.setLines(server(), caller, texts, colour));
    }

    /** {@code setGauge(n, label, value[, colour])}: gauge {@code n}, its value from 0 to 1 (held to that range); {@code nil} label takes it away. */
    @LuaFunction
    public final MethodResult setGauge(ILuaContext context, IArguments args) throws LuaException {
        int index = args.getInt(0);
        ProgramHud.Caller caller = caller();
        if (args.get(1) == null) {
            return onServer(context, () -> ProgramHud.setGauge(server(), caller, index, null, 0, ProgramPanel.NO_COLOUR));
        }
        String label = args.getString(1);
        double value = args.getFiniteDouble(2);
        int colour = colour(args, 3);
        return onServer(context, () -> ProgramHud.setGauge(server(), caller, index, label, value, colour));
    }

    /** Takes this computer's whole panel off the HUD. */
    @LuaFunction(mainThread = true)
    public final MethodResult clear() throws LuaException {
        return result(ProgramHud.clear(server(), caller()));
    }

    /** {@code addWaypoint(name, x, y, z[, colour])}: a waypoint in this computer's dimension, or this computer's own of that name moved. */
    @LuaFunction(mainThread = true)
    public final MethodResult addWaypoint(IArguments args) throws LuaException {
        String name = args.getString(0);
        Vec3 at = new Vec3(args.getFiniteDouble(1), args.getFiniteDouble(2), args.getFiniteDouble(3));
        Integer colour = args.get(4) == null ? Integer.valueOf(Waypoint.DEFAULT_COLOUR) : HoloText.color(args.get(4));
        if (colour == null) {
            throw badColour(5);
        }
        return result(ProgramHud.addWaypoint(server(), caller(), name, at, colour));
    }

    /** Removes a waypoint this computer made. */
    @LuaFunction(mainThread = true)
    public final MethodResult removeWaypoint(String name) throws LuaException {
        return result(ProgramHud.removeWaypoint(server(), caller(), name));
    }

    /** Shows or hides a waypoint this computer made on the HUD. */
    @LuaFunction(mainThread = true)
    public final MethodResult showWaypoint(String name, boolean shown) throws LuaException {
        return result(ProgramHud.showWaypoint(server(), caller(), name, shown));
    }

    /** Every waypoint of the player, theirs and every computer's: a list of tables, or {@code nil} and why. */
    @LuaFunction(mainThread = true)
    public final MethodResult getWaypoints() throws LuaException {
        ProgramHud.Caller caller = caller();
        ProgramHud.Read<List<Waypoint>> read = ProgramHud.waypoints(server(), caller);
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

    /**
     * The limits: {@code lines}, {@code gauges}, {@code rate} (changes a second), {@code waypoints} (over all the player's computers) and
     * {@code mostWaypoints} (the player's whole list); and, while this computer can draw, what its player's computers use of them now:
     * {@code linesUsed}, {@code gaugesUsed} and {@code waypointsUsed}.
     */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getLimits() throws LuaException {
        Map<String, Object> out = new HashMap<>();
        out.put("lines", Config.CC_HUD_LINES.get());
        out.put("gauges", Config.CC_HUD_GAUGES.get());
        out.put("rate", Config.CC_HUD_RATE.get());
        out.put("waypoints", Config.CC_HUD_WAYPOINTS.get());
        out.put("mostWaypoints", PlayerWaypoints.most());
        var reach = ProgramHud.reach(server(), system.getID());
        if (reach.value() != null) {
            int[] used = ProgramHud.used(reach.value().getUUID());
            out.put("linesUsed", used[0]);
            out.put("gaugesUsed", used[1]);
            out.put("waypointsUsed", ProgramHud.computers(PlayerWaypoints.of(reach.value())));
        }
        return out;
    }

    /** The colour at {@code at}: {@link ProgramPanel#NO_COLOUR} for none, as {@code HoloText.color} reads a program's colours. */
    private static int colour(IArguments args, int at) throws LuaException {
        @Nullable Object value = args.get(at);
        if (value == null) {
            return ProgramPanel.NO_COLOUR;
        }
        Integer colour = HoloText.color(value);
        if (colour == null) {
            throw badColour(at + 1);
        }
        return colour;
    }

    private static LuaException badColour(int argument) {
        return new LuaException("bad argument #" + argument + " (expected a colour: 0xRRGGBB, \"#RRGGBB\" or a dye name)");
    }
}
