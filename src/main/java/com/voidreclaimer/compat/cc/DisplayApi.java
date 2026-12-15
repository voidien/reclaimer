package com.voidreclaimer.compat.cc;

import com.voidreclaimer.marks.display.Displays;
import com.voidreclaimer.api.display.DisplayComputer;
import com.voidreclaimer.api.display.DisplayTarget;
import com.voidreclaimer.marks.display.DisplayTargets;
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
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * The global {@code display} on every computer, turtle and pocket computer (docs/design/ui.md, "Display scene API"; docs/CC_PERIPHERALS.md,
 * "The display API"; the {@code display-core} PR): {@code display.list()} names the displays this computer reaches, {@code display.get(name)}
 * gives a {@link Handle}, the core every display shares, over the {@code display_target} registry ({@link DisplayTargets}). Each change
 * gives {@code true}, or {@code false} and why, as {@code hud}'s do. A table is read on the computer's thread by the target; every change
 * runs on the server thread. Registered with CC as a factory, one for each computer, as {@link HudApi} is.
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

    /** A handle on the display {@code name}, or {@code nil, "no_display"} when this computer reaches none by it. */
    @LuaFunction(mainThread = true)
    public final MethodResult get(String name) throws LuaException {
        DisplayTargets.Found found = DisplayTargets.find(computer(), name);
        return found == null ? MethodResult.of(null, Displays.NO_DISPLAY) : MethodResult.of(new Handle(found.id(), found.target(), found.name()));
    }

    /**
     * One display as a program holds it: the core every display shares. A handle stays a handle: once the display can no longer be reached
     * (the Mk II left the core), each change says why, and {@code display.get} gives {@code nil} again.
     */
    public final class Handle {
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
        public final Map<String, Object> getLimits() {
            return target.limits();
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
}
