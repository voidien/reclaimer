package com.voidreclaimer.compat.cc;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.squiddev.cobalt.Constants;
import org.squiddev.cobalt.LuaError;
import org.squiddev.cobalt.LuaState;
import org.squiddev.cobalt.LuaTable;
import org.squiddev.cobalt.LuaThread;
import org.squiddev.cobalt.LuaValue;
import org.squiddev.cobalt.ValueFactory;
import org.squiddev.cobalt.Varargs;
import org.squiddev.cobalt.compiler.CompileException;
import org.squiddev.cobalt.compiler.LoadState;
import org.squiddev.cobalt.function.LuaFunction;
import org.squiddev.cobalt.lib.CoreLibraries;

/**
 * Runs Lua on CC: Tweaked's own Lua VM (Cobalt), for the programs the mod ships (the owner's answer of 2026-11-11: shipped Lua is tested on CC's VM
 * with stand-in peripherals, and in a GameTest with a real computer). Cobalt is nested in CC's jar; {@code build.gradle} unpacks it for the unit
 * tests. It is the standard Lua libraries only: no CC {@code peripheral}, {@code os.pullEvent} or {@code term}, so a test hands the program the
 * stand-ins it needs in a prelude, which runs first in the same globals. {@link #CC} is the part every program wants: {@code print}, {@code printError}
 * and {@code textutils.pagedPrint}, which record what the program says instead of writing it anywhere.
 */
final class LuaRun {
    /** Stand-ins for the CC globals nearly every program prints with: they collect their output, one entry for each call. */
    static final String CC = """
            __out = {}
            local function say(prefix, ...)
              local parts = {}
              for i = 1, select("#", ...) do parts[#parts + 1] = tostring((select(i, ...))) end
              __out[#__out + 1] = prefix .. table.concat(parts, "\\t")
            end
            function print(...) say("", ...) end
            function printError(...) say("ERR: ", ...) end
            textutils = { pagedPrint = function(text) say("", text) end }
            """;

    /** What a program said (through {@code print}, {@code printError} and {@code textutils.pagedPrint}, in order) and the error that ended it, or null. */
    record Result(List<String> out, String error) {}

    private LuaRun() {}

    /**
     * A fake vessel for CC demo programs, run after {@link #CC} as (part of) a prelude (the owner's Build it on n1213a-idea-lua-fake-vessel):
     * a Helm whose {@code holdPosition} puts the vessel there at once and prints "fly x y z", a Vessel Sensor whose {@code scan} hands out
     * {@code __scans} in turn (none: nothing seen) and has no rangefinder, files kept in {@code __files} (name to text; opened to read, write or append), redstone inputs in
     * {@code __input}, numbered timers, {@code sleep} and {@code shell.run} (prints "run NAME"), and {@code rednet}. {@code peripheral.find}
     * answers from {@code fake.peripherals} (type to object; a test adds or clears entries), {@code peripheral.getName} from
     * {@code fake.sides} (object to side, else "top"). {@code os.pullEvent} and {@code os.pullEventRaw} run {@code fake.events}, a list of
     * functions, one each call, each returning an event; past the last they error "no more events", which ends an event loop.
     */
    static final String VESSEL = """
            fake = { peripherals = {}, sides = {}, events = {}, next = 0 }
            __pos, __files, __input, __scans, __timers = { x = 0, y = 0, z = 0 }, {}, {}, {}, 0
            fake.helm = {
              getPosition = function() return { x = __pos.x, y = __pos.y, z = __pos.z } end,
              holdPosition = function(x, y, z) __pos = { x = x, y = y, z = z } print(string.format("fly %g %g %g", x, y, z)) return true end,
              isDocked = function() return false end, isOnShip = function() return true end, getPilot = function() return nil end,
              getVesselName = function() return "Base Vessel" end, getDockedTo = function() return nil end, hasControl = function() return true end,
              getSupplies = function() return { energy = 0, energyCapacity = 0, fuel = 0 } end, clearAutopilot = function() end,
            }
            fake.sensor = { scan = function() return table.remove(__scans, 1) or {} end }
            fake.peripherals["void_reclaimer:helm"] = fake.helm
            fake.peripherals["void_reclaimer:vessel_sensor"] = fake.sensor
            peripheral = {
              find = function(kind) return fake.peripherals[kind] end,
              getName = function(p) return fake.sides[p] or "top" end,
            }
            fs = {
              exists = function(name) return __files[name] ~= nil end,
              delete = function(name) __files[name] = nil end,
              open = function(name, mode)
                if mode ~= nil and (mode:sub(1, 1) == "w" or mode:sub(1, 1) == "a") then
                  local parts = { mode:sub(1, 1) == "a" and __files[name] or "" }
                  return { write = function(text) parts[#parts + 1] = tostring(text) end,
                    writeLine = function(text) parts[#parts + 1] = tostring(text) .. "\\n" end,
                    close = function() __files[name] = table.concat(parts) end }
                end
                local text = __files[name]
                if text == nil then return nil end
                return { readAll = function() return text end, close = function() end }
              end,
            }
            redstone = {
              getSides = function() return { "front", "back", "left", "right", "top", "bottom" } end,
              getInput = function(side) return __input[side] == true end,
              setOutput = function(side, on) print("redstone " .. side .. " " .. tostring(on)) end,
            }
            rednet = { open = function() end, host = function() end, send = function() end, receive = function() return nil end }
            os = os or {}
            function os.startTimer() __timers = __timers + 1 return __timers end
            local function nextEvent()
              fake.next = fake.next + 1
              local step = fake.events[fake.next]
              if not step then error("no more events") end
              return step()
            end
            os.pullEvent, os.pullEventRaw = nextEvent, nextEvent
            function sleep() end
            shell = { run = function(name) print("run " .. name) end }
            """;

    private static LuaFunction load(LuaState state, String name, String source) throws LuaError, CompileException {
        return LoadState.load(state, new ByteArrayInputStream(source.getBytes(StandardCharsets.UTF_8)), "@" + name, state.globals());
    }

    /** Whether {@code source} compiles: null if it does, or the compiler's message. */
    static String compileError(String name, String source) {
        try {
            LuaState state = LuaState.builder().build();
            CoreLibraries.standardGlobals(state);
            load(state, name, source);
            return null;
        } catch (CompileException | LuaError e) {
            return e.getMessage();
        }
    }

    /** Runs {@code prelude} and then {@code program}, which is handed {@code args} as its {@code ...}, in one set of globals. */
    static Result run(String prelude, String name, String program, String... args) {
        LuaState state = LuaState.builder().build();
        LuaTable globals;
        try {
            CoreLibraries.standardGlobals(state);
            globals = state.globals();
            LuaThread.runMain(state, load(state, "prelude", CC + prelude));
        } catch (CompileException | LuaError e) {
            throw new IllegalStateException("the test's prelude does not run: " + e.getMessage(), e);
        }
        String error = null;
        try {
            LuaFunction function = load(state, name, program);
            Varargs given = Constants.NONE;
            if (args.length > 0) {
                LuaValue[] values = new LuaValue[args.length];
                for (int i = 0; i < args.length; i++) {
                    values[i] = ValueFactory.valueOf(args[i]);
                }
                given = ValueFactory.varargsOf(values);
            }
            LuaThread.runMain(state, function, given);
        } catch (CompileException | LuaError e) {
            error = e.getMessage();
        }
        List<String> out = new ArrayList<>();
        LuaValue recorded = globals.rawget("__out");
        if (recorded instanceof LuaTable table) {
            for (int i = 1; i <= table.length(); i++) {
                out.add(table.rawget(i).toString());
            }
        }
        return new Result(out, error);
    }
}
