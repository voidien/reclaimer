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
