package com.voidreclaimer.compat.cc;

import com.voidreclaimer.marks.display.Displays;
import com.voidreclaimer.api.display.DisplayComputer;
import com.voidreclaimer.api.display.DisplayTarget;
import com.voidreclaimer.marks.display.DisplayTargets;
import com.voidreclaimer.marks.HudDisplay;
import com.voidreclaimer.marks.ProgramHud;
import com.voidreclaimer.marks.display.DisplayPoints;
import dan200.computercraft.api.lua.IArguments;
import dan200.computercraft.api.lua.IComputerSystem;
import dan200.computercraft.api.lua.ILuaAPI;
import dan200.computercraft.api.lua.ILuaAPIFactory;
import dan200.computercraft.api.lua.ILuaContext;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * The global {@code display} on every computer, turtle and pocket computer (docs/design/ui.md, "Display scene API"; docs/CC_PERIPHERALS.md,
 * "The display API"; the {@code display-core} PR): {@code display.list()} names the displays this computer reaches, {@code display.get(name)}
 * gives a {@link Handle}, the core every display shares, over the {@code display_target} registry ({@link DisplayTargets}). Each change
 * gives {@code true}, or {@code false} and why. A table is read on the computer's thread by the target; every change
 * runs on the server thread. Registered with CC as a factory, one for each computer, as {@link ComputerBootWatch} is.
 */
final class DisplayApi implements ILuaAPI {
    private final IComputerSystem system;

    private DisplayApi(IComputerSystem system) {
        this.system = system;
    }

    /** The factory {@code CCCompat} registers with CC: one API for each computer. */
    static ILuaAPIFactory factory() {
        return DisplayApi::new;
    }

    @Override
    public String[] getNames() {
        return new String[] {"display"};
    }

    /** Lets the computer hear {@code display_look} and {@code display_click} while it runs ({@link DisplayEvents}). */
    @Override
    public void startup() {
        DisplayEvents.started(system);
        // A rebooted computer's objects are new: forget the looks at the old ones, on the server thread that keeps them.
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            int computer = system.getID();
            server.execute(() -> DisplayPoints.booted(computer));
        }
    }

    @Override
    public void shutdown() {
        DisplayEvents.stopped(system);
    }

    /** The computer as it calls now, its boot read here. */
    private DisplayComputer computer() throws LuaException {
        ServerLevel level = system.getLevel();
        MinecraftServer server = level != null ? level.getServer() : ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            throw new LuaException("no server");
        }
        BlockPos position = system.getPosition() == null ? BlockPos.ZERO : system.getPosition();
        return new DisplayComputer(server, system.getID(), system.getLabel(), ComputerBoots.of(system.getID()), level, position);
    }

    /** The names of the displays this computer can reach now, as a list: {@code "world"} while its placer's core carries a HUD Link Mk II. */
    @LuaFunction(mainThread = true)
    public final List<String> list() throws LuaException {
        return DisplayTargets.names(computer());
    }

    /**
     * A handle on the display {@code name}, or {@code nil, "no_display"} when this computer reaches none by it, with why as a third value
     * when a display of that name is out of reach ({@code no_player}, {@code player_offline}, {@code no_link}, {@code no_mk2}).
     */
    @LuaFunction(mainThread = true)
    public final MethodResult get(String name) throws LuaException {
        DisplayComputer computer = computer();
        DisplayTargets.Found found = DisplayTargets.find(computer, name);
        if (found == null) {
            String why = DisplayTargets.unreached(computer, name);
            return why == null ? MethodResult.of(null, Displays.NO_DISPLAY) : MethodResult.of(null, Displays.NO_DISPLAY, why);
        }
        return MethodResult.of(Displays.HUD_ID.equals(found.id()) ? new HudHandle(found.id(), found.target(), found.name())
                : new Handle(found.id(), found.target(), found.name()));
    }

    /**
     * One display as a program holds it: the core every display shares. A handle stays a handle: once the display can no longer be reached
     * (the Mk II left the core), each change says why, and {@code display.get} gives {@code nil} again.
     */
    public class Handle {
        private final ResourceLocation id;
        private final DisplayTarget target;
        private final String name;

        Handle(ResourceLocation id, DisplayTarget target, String name) {
            this.id = id;
            this.target = target;
            this.name = name;
        }

        private MethodResult run(ILuaContext context, DisplayTarget.Edit edit) throws LuaException {
            return context.executeMainThreadTask(() -> {
                String why = edit.apply();
                return (why == null ? MethodResult.of(true) : MethodResult.of(false, why)).getResult();
            });
        }

        /** Its kind: the {@code display_target} id, {@code "void_reclaimer:world"}. */
        @LuaFunction
        public final String getType() {
            return id.toString();
        }

        /** What it draws: {@code dimensions}, {@code kinds}, {@code frames}, {@code units}, {@code events} and {@code public}. */
        @LuaFunction
        public final Map<String, Object> getCapabilities() {
            return target.capabilities().table();
        }

        /** Its size, or {@code nil} where it has none (the world). */
        @LuaFunction(mainThread = true)
        public final MethodResult getSize() throws LuaException {
            return MethodResult.of(target.size(computer(), name));
        }

        /** Its limits: for the world, {@code objects}, {@code triangles}, {@code layers}, {@code rate} and {@code distance}. */
        @LuaFunction(mainThread = true)
        public final Map<String, Object> getLimits() throws LuaException {
            return target.limits(computer(), name);
        }

        /** Takes everything this computer drew on it away. */
        @LuaFunction
        public final MethodResult clear(ILuaContext context) throws LuaException {
            return run(context, target.clear(computer(), name));
        }

        /** {@code setLayer(name[, options])}: makes the layer or changes the options given; fields left out keep their values. */
        @LuaFunction
        public final MethodResult setLayer(ILuaContext context, IArguments args) throws LuaException {
            String layer = args.getString(0);
            Map<?, ?> options = args.optTable(1).orElse(null);
            String unsupported = Displays.unsupportedLayer(target.capabilities(), options);
            if (unsupported != null) {
                return MethodResult.of(false, unsupported);
            }
            return run(context, target.setLayer(computer(), name, layer, options));
        }

        /** {@code put(layer, id, object)}: puts the object in the layer, or in place of the one of that id. */
        @LuaFunction
        public final MethodResult put(ILuaContext context, IArguments args) throws LuaException {
            String layer = args.getString(0);
            String object = args.getString(1);
            Map<?, ?> table = args.getTable(2);
            String unsupported = Displays.unsupportedObject(target.capabilities(), table);
            if (unsupported != null) {
                return MethodResult.of(false, unsupported);
            }
            return run(context, target.put(computer(), name, layer, object, table));
        }

        /**
         * {@code putAll(layer, objects)}: every object of {@code objects} (id to object table) put in the layer as one change toward the
         * rate, checked whole: {@code true}, or {@code false}, why and the first refused id in id order with nothing changed. An empty
         * table is {@code true} and counts nothing; more than the display keeps is {@code too_many_objects}, uncounted.
         */
        @LuaFunction
        public final MethodResult putAll(ILuaContext context, IArguments args) throws LuaException {
            String layer = args.getString(0);
            Map<?, ?> table = args.getTable(1);
            if (table.size() > target.mostInBatch()) {
                return MethodResult.of(false, Displays.TOO_MANY_OBJECTS);
            }
            SortedMap<String, Map<?, ?>> objects = Displays.batch(table);
            if (objects == null) {
                throw new LuaException("bad argument #2 (a table of string ids to object tables expected)");
            }
            if (objects.isEmpty()) {
                return MethodResult.of(true);
            }
            String unsupported = Displays.firstUnsupported(target.capabilities(), objects);
            if (unsupported != null) {
                return MethodResult.of(false, Displays.UNSUPPORTED, unsupported);
            }
            DisplayTarget.Batch batch = target.putAll(computer(), name, layer, objects);
            return context.executeMainThreadTask(() -> {
                DisplayTarget.Refusal refused = batch.apply();
                MethodResult result = refused == null ? MethodResult.of(true)
                        : refused.id() == null ? MethodResult.of(false, refused.why()) : MethodResult.of(false, refused.why(), refused.id());
                return result.getResult();
            });
        }

        /** {@code remove(layer, id)}: takes the object out of the layer. */
        @LuaFunction
        public final MethodResult remove(ILuaContext context, IArguments args) throws LuaException {
            String layer = args.getString(0);
            String object = args.getString(1);
            return run(context, target.remove(computer(), name, layer, object));
        }

        /** {@code removeLayer(name)}: takes the layer away with its objects. */
        @LuaFunction
        public final MethodResult removeLayer(ILuaContext context, IArguments args) throws LuaException {
            String layer = args.getString(0);
            return run(context, target.removeLayer(computer(), name, layer));
        }
    }

    /**
     * The {@code "hud"} display's handle (the {@code display-hud2d} PR): the shared core, and the player's waypoints with the arguments,
     * returns and refusal words the retired {@code hud} global had ({@link HudWaypointCalls}). Waypoints are saved data, not scene objects.
     */
    public final class HudHandle extends Handle {
        HudHandle(ResourceLocation id, DisplayTarget target, String name) {
            super(id, target, name);
        }

        private ProgramHud.Caller caller() throws LuaException {
            return HudDisplay.caller(computer());
        }

        /** {@code addWaypoint(name, x, y, z[, colour])}: a waypoint in this computer's dimension, or this computer's own of that name moved. */
        @LuaFunction(mainThread = true)
        public final MethodResult addWaypoint(IArguments args) throws LuaException {
            return HudWaypointCalls.add(computer().server(), caller(), args);
        }

        /** Removes a waypoint this computer made. */
        @LuaFunction(mainThread = true)
        public final MethodResult removeWaypoint(String waypoint) throws LuaException {
            return HudWaypointCalls.remove(computer().server(), caller(), waypoint);
        }

        /** Shows or hides a waypoint this computer made on the HUD. */
        @LuaFunction(mainThread = true)
        public final MethodResult showWaypoint(String waypoint, boolean shown) throws LuaException {
            return HudWaypointCalls.show(computer().server(), caller(), waypoint, shown);
        }

        /** Every waypoint of the player, theirs and every computer's: a list of tables, or {@code nil} and why. */
        @LuaFunction(mainThread = true)
        public final MethodResult getWaypoints() throws LuaException {
            return HudWaypointCalls.list(computer().server(), caller());
        }
    }
}
