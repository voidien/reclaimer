package com.voidreclaimer.compat.cc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import com.voidreclaimer.marks.ar.ArScene;
import com.voidreclaimer.marks.display.Displays;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * CC's monitors as displays of the global {@code display} (docs/design/ui.md, "Display scene API"; the {@code display-monitor} PR): the ROM's
 * autorun file and its module {@code vr.display}, run on CC's own Lua VM ({@link LuaRun}) over stand-ins for the core's {@code display}
 * (one display, {@code "world"}), CC's {@code peripheral} API and monitors that keep every cell blit wrote. A real computer beside a real
 * monitor runs it in {@code CCDisplayGameTests}.
 */
class DisplayMonitorTest {
    private static final Path ROOT = root();
    private static final String ROM = "src/main/resources/data/computercraft/lua/rom/";
    private static final String AUTORUN = ROM + "autorun/void_reclaimer_display.lua";
    private static final String MODULE = ROM + "modules/main/vr/display.lua";

    /**
     * The world the autorun file starts in. {@code __monitor(name, w, h)} attaches a monitor whose cells start as {@code ?}; {@code __others}
     * are peripherals of other types; {@code __core.names} are what the core's {@code display.list()} gives, each a display {@code get} gives a
     * table for. {@code show(name)} prints each row as {@code text|text colours|backgrounds}; {@code note(...)} prints what a call gave.
     */
    private static final String WORLD = """
            __mons, __others, __order = {}, { left = "modem" }, {}
            function __monitor(name, w, h)
              local m = { w = w, h = h, text = {}, fg = {}, bg = {}, cx = 3, cy = 2, tc = 1, bc = 32768, blits = 0, palette = {} }
              for y = 1, h do m.text[y], m.fg[y], m.bg[y] = ("?"):rep(w), ("?"):rep(w), ("?"):rep(w) end
              local api = {}
              function api.getSize() if m.sizeFails then error("No peripheral attached", 0) end return m.w, m.h end
              function api.getCursorPos() return m.cx, m.cy end
              function api.setCursorPos(x, y) m.cx, m.cy = x, y end
              function api.getTextColour() return m.tc end
              function api.setTextColour(c) m.tc = c end
              function api.getBackgroundColour() return m.bc end
              function api.setBackgroundColour(c) m.bc = c end
              function api.getPaletteColour(c) local p = m.palette[c] if p then return p[1], p[2], p[3] end end
              function api.blit(t, f, b)
                assert(#t == #f and #f == #b, "blit's three strings differ in length")
                if m.failAt and m.blits + 1 >= m.failAt then error("No peripheral attached", 0) end
                local y = m.cy
                if y >= 1 and y <= m.h then
                  for i = 1, #t do
                    local x = m.cx + i - 1
                    if x >= 1 and x <= m.w then
                      m.text[y] = m.text[y]:sub(1, x - 1) .. t:sub(i, i) .. m.text[y]:sub(x + 1)
                      m.fg[y] = m.fg[y]:sub(1, x - 1) .. f:sub(i, i) .. m.fg[y]:sub(x + 1)
                      m.bg[y] = m.bg[y]:sub(1, x - 1) .. b:sub(i, i) .. m.bg[y]:sub(x + 1)
                    end
                  end
                end
                m.cx = m.cx + #t
                m.blits = m.blits + 1
              end
              m.api = api
              if not __mons[name] then __order[#__order + 1] = name end
              __mons[name] = m
              return m
            end
            function __detach(name)
              __mons[name] = nil
              for i, each in ipairs(__order) do if each == name then table.remove(__order, i) break end end
            end
            peripheral = {
              getNames = function()
                local names = { "left" }
                for _, name in ipairs(__order) do names[#names + 1] = name end
                return names
              end,
              isPresent = function(name) return __mons[name] ~= nil or __others[name] ~= nil end,
              hasType = function(name, kind) if __mons[name] then return kind == "monitor" end return __others[name] == kind end,
              getType = function(name) if __mons[name] then return "monitor" end return __others[name] end,
              wrap = function(name) return __mons[name] and __mons[name].api end,
            }
            __core = { names = { "world" } }
            display = {
              list = function() local out = {} for i, n in ipairs(__core.names) do out[i] = n end return out end,
              get = function(name)
                if type(name) ~= "string" then error("bad argument #1 (string expected, got " .. type(name) .. ")", 2) end
                for _, n in ipairs(__core.names) do
                  if n == name then return { getType = function() return "core:" .. n end } end
                end
                if name == "hud" then return nil, "no_display", "no_link" end
                return nil, "no_display"
              end,
            }
            __queue, __tick = {}, 0
            os = os or {}
            function os.pullEventRaw(filter) return coroutine.yield(filter) end
            function os.queueEvent(...) local e = table.pack(...) e.tick = __tick __queue[#__queue + 1] = e end
            function os.clock() return __tick * 0.05 end
            -- Runs each function as a coroutine, as CC's parallel does, handing every queued event to each that waits for it
            -- (no filter, or that event's name), until the queue is empty; prints each event as it is handed out.
            function __dispatch(...)
              local runs = {}
              for i, f in ipairs({ ... }) do
                local co = coroutine.create(f)
                local ok, filter = coroutine.resume(co)
                assert(ok, filter)
                runs[i] = { co = co, filter = filter }
              end
              while #__queue > 0 do
                local event = table.remove(__queue, 1)
                __tick = event.tick
                local out = {}
                for i = 1, event.n do out[i] = tostring(event[i]) end
                print(table.concat(out, " "))
                for _, run in ipairs(runs) do
                  if coroutine.status(run.co) == "suspended" and (run.filter == nil or run.filter == event[1]) then
                    local ok, filter = coroutine.resume(run.co, table.unpack(event, 1, event.n))
                    assert(ok, filter)
                    run.filter = filter
                  end
                end
              end
            end
            function __puller() while true do os.pullEventRaw() end end
            term = { write = function() end }
            __term = term.write
            function show(name)
              local m = __mons[name]
              for y = 1, m.h do print(m.text[y] .. "|" .. m.fg[y] .. "|" .. m.bg[y]) end
            end
            function note(...)
              local got = table.pack(...)
              local out = {}
              for i = 1, got.n do out[i] = tostring(got[i]) end
              print(table.concat(out, " "))
            end
            """;

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    /** {@code require "vr.display"} as a computer's shell does it, from the ROM's own file. */
    private static String requireModule() throws IOException {
        return "__module = [==[" + Files.readString(ROOT.resolve(MODULE)) + "]==]\n"
                + "function require(name) assert(name == \"vr.display\", name); return (loadstring or load)(__module, \"vr.display\")() end\n";
    }

    /** Sets up {@code monitors}, runs the autorun file as a computer starts, then {@code driver}; what was printed. */
    private static List<String> run(String monitors, String driver) throws IOException {
        LuaRun.Result result = LuaRun.run(WORLD + requireModule() + monitors, "void_reclaimer_display.lua",
                Files.readString(ROOT.resolve(AUTORUN)) + "\n" + driver);
        assertNull(result.error(), "the autorun file and the driver run to the end: " + result.out());
        return result.out();
    }

    @Test
    void listNamesTheCoresDisplaysThenEveryMonitorAndGetGivesOneHandleForEach() throws IOException {
        assertEquals(List.of(
                "world right top",
                "core:world",
                "computercraft:monitor true",
                "nil no_display",
                "nil no_display",
                "nil no_display no_link",
                "world top"), run("__monitor(\"right\", 7, 5) __monitor(\"top\", 7, 5)", """
                note(table.concat(display.list(), " "))
                note(display.get("world").getType())
                local screen = display.get("right")
                note(screen.getType(), screen == display.get("right"))
                note(display.get("left"))
                note(display.get("nowhere"))
                note(display.get("hud"))
                __detach("right")
                note(table.concat(display.list(), " "))
                """), "the core's names come first, then the monitors attached now; a modem is none, one handle stands for a monitor, and the core's why is passed on");
    }

    @Test
    void aSecondInstallChangesNothingAProgramSeesAndTermAndTheMonitorAreLeftAsTheyWere() throws IOException {
        assertEquals(List.of("world right", "true", "true true", "true 1"), run("__monitor(\"right\", 3, 1)", """
                local blit = __mons.right.api.blit
                require("vr.display").install(display, peripheral)
                note(table.concat(display.list(), " "))
                local screen = display.get("right")
                note(screen == display.get("right"))
                screen.setLayer("a", { public = true })
                note(term.write == __term, __mons.right.api.blit == blit)
                note(screen.put("a", "t", { kind = "text", text = "x" }), __mons.right.blits - 1)
                """), "installed twice, each name is listed once and a monitor keeps one scene; term and the monitor's own calls are untouched");
    }

    @Test
    void aMonitorSaysWhatItDrawsItsSizeAndItsLimits() throws IOException {
        assertEquals(List.of(
                "2 text,rect,line,gauge cells cells,0..1 1 true",
                "15 10",
                "256 64",
                "2 text,rect,line,gauge cells cells,0..1 1 true",
                "nil"), run("__monitor(\"right\", 15, 10)", """
                local screen = display.get("right")
                local function caps()
                  local c = screen.getCapabilities()
                  note(c.dimensions, table.concat(c.kinds, ","), table.concat(c.frames, ","), table.concat(c.units, ","), #c.events, c.public)
                  return c
                end
                local c = caps()
                local size = screen.getSize()
                note(size.width, size.height)
                local limits = screen.getLimits()
                note(limits.objects, limits.layers)
                c.kinds[1] = "box"
                caps()
                __detach("right")
                note(screen.getSize())
                """), "a monitor's capabilities, its size in cells now, and its limits; a program's change to the table it was given changes nothing");
    }

    @Test
    void aLayerMustBeMadePublicToReachAMonitorAndStaysPublic() throws IOException {
        assertEquals(List.of(
                "false private",
                "false private",
                "false private",
                "???|???|???",
                "true",
                "true",
                "false private",
                "x  |000|fff"), run("__monitor(\"right\", 3, 1)", """
                local screen = display.get("right")
                note(screen.setLayer("a"))
                note(screen.setLayer("a", { x = 1 }))
                note(screen.setLayer("a", { public = false }))
                show("right")
                note(screen.setLayer("a", { public = true }))
                note(screen.put("a", "t", { kind = "text", text = "x" }))
                note(screen.setLayer("a", { public = false }))
                show("right")
                """), "a private layer is refused and nothing is drawn; a public one may not be made private again");
    }

    @Test
    void textRectLineAndGaugeAreDrawnInCellsWithBlit() throws IOException {
        assertEquals(List.of(
                "true true true true true",
                "     ab   |0000000000|bbbbb5577b",
                " Hi       |0000000000|bbbbbbbbbb",
                "          |0000000000|bbbbbbbbbb",
                "          |0000000000|eeeeeeeeee"), run("__monitor(\"right\", 10, 4)", """
                local screen = display.get("right")
                note(screen.setLayer("base", { public = true }),
                  screen.put("base", "panel", { kind = "rect", w = 10, h = 4, colour = "blue" }),
                  screen.put("base", "hello", { kind = "text", x = 2, y = 2, text = "Hi" }),
                  screen.put("base", "floor", { kind = "line", x = 1, y = 4, x2 = 10, y2 = 4, colour = colours and colours.red or 16384 }),
                  screen.put("base", "dust", { kind = "gauge", x = 6, y = 1, w = 4, value = 0.5, label = "ab" }))
                show("right")
                """), "a rect fills cells with its colour, text keeps the background beneath, a line colours the cells it crosses, a gauge fills by its value");
    }

    @Test
    void layersStackInTheOrderMadeAndHiddenRemovedAndClearedOnesGo() throws IOException {
        assertEquals(List.of(
                "AB|00|ee",
                "A |0e|ee",
                "  |0e|ee",
                "BA|e0|ef",
                "true true",
                "  |00|ff",
                "false no_such_object",
                "false no_such_layer",
                "true",
                "C |00|ff"), run("__monitor(\"right\", 2, 1)", """
                local screen = display.get("right")
                screen.setLayer("under", { public = true })
                screen.setLayer("over", { public = true })
                screen.put("over", "a", { kind = "text", text = "A" })
                screen.put("under", "red", { kind = "rect", w = 2, colour = "red" })
                screen.put("under", "b", { kind = "text", x = 2, text = "B" })
                show("right")
                screen.put("under", "b", { kind = "text", x = 2, text = " ", colour = "red" })
                show("right")
                screen.setLayer("over", { shown = false })
                show("right")
                screen.setLayer("over", { shown = true, x = 1 })
                screen.removeLayer("under")
                screen.put("over", "b", { kind = "text", x = 0, text = "B", colour = "red", background = "red" })
                show("right")
                note(screen.remove("over", "a"), screen.remove("over", "b"))
                show("right")
                note(screen.remove("over", "a"))
                note(screen.remove("under", "a"))
                note(screen.clear())
                screen.setLayer("again", { public = true })
                screen.put("again", "c", { kind = "text", text = "C" })
                show("right")
                """), "a later layer draws over an earlier one wherever it made, a hidden one keeps its objects, and removed ones go");
    }

    @Test
    void zeroToOneRunsAcrossTheWholeMonitor() throws IOException {
        assertEquals(List.of(
                "    |0000|ffff",
                " X  |0000|f55f",
                " X  |0000|f55f",
                "   Y|0000|ffff"), run("__monitor(\"right\", 4, 4)", """
                local screen = display.get("right")
                screen.setLayer("half", { public = true, units = "0..1" })
                screen.put("half", "box", { kind = "rect", x = 0.25, y = 0.25, w = 0.5, h = 0.5, colour = "lime" })
                screen.put("half", "x", { kind = "text", x = 0.25, y = 0.25, text = "X" })
                screen.put("half", "x2", { kind = "text", x = 0.3, y = 0.5, text = "X" })
                screen.put("half", "y", { kind = "text", x = 1, y = 1, text = "Y" })
                show("right")
                """), "0..1 puts a place at the cell it falls in, and 1 at the last cell; sizes are the share of the monitor's cells");
    }

    @Test
    void whatAMonitorCannotDrawOrKeepIsRefusedWithTheCoresWords() throws IOException {
        assertEquals(List.of(
                "false unsupported", "false unsupported", "false unsupported", "false unsupported",
                "false bad_layer", "false bad_layer", "false bad_layer", "false bad_layer",
                "false unnamed", "false bad_name", "????|????|????", "true",
                "false bad_object", "false bad_object", "false bad_object", "false bad_object", "false bad_object", "false bad_object",
                "false bad_object", "false bad_object", "false no_such_layer", "false unnamed", "false bad_name",
                "true", "false full", "true", "false too_many_layers",
                "error", "error"), run("__monitor(\"right\", 4, 1) __monitor(\"top\", 4, 1)", """
                local screen = display.get("right")
                note(screen.setLayer("a", { public = true, frame = "world" }))
                note(screen.setLayer("a", { public = true, units = "pixels" }))
                note(screen.put("a", "o", { kind = "circle" }))
                note(screen.put("a", "o", { kind = "box" }))
                note(screen.setLayer("a", { public = true, frame = 1 }))
                note(screen.setLayer("a", { public = "yes" }))
                note(screen.setLayer("a", { public = true, x = 1025 }))
                note(screen.setLayer("a", { public = true, shown = 0 }))
                note(screen.setLayer(" ", { public = true }))
                note(screen.setLayer(("n"):rep(33), { public = true }))
                show("right")
                note(screen.setLayer(("n"):rep(32), { public = true }))
                note(screen.put("a", "o", { text = "no kind" }))
                note(screen.put("a", "o", { kind = "text", text = "" }))
                note(screen.put("a", "o", { kind = "text", text = ("t"):rep(65) }))
                note(screen.put("a", "o", { kind = "text", text = "t", colour = "chartreuse" }))
                note(screen.put("a", "o", { kind = "rect", w = 0 }))
                note(screen.put("a", "o", { kind = "line", x2 = 0 / 0 }))
                note(screen.put("a", "o", { kind = "gauge", value = "full" }))
                note(screen.put("a", "o", { kind = "rect", fill = "no" }))
                note(screen.put("a", "o", { kind = "text", text = "t" }))
                note(screen.put(("n"):rep(32), "", { kind = "text", text = "t" }))
                note(screen.put(("n"):rep(32), ("o"):rep(33), { kind = "text", text = "t" }))
                local wall = display.get("top")
                wall.setLayer("l", { public = true })
                local ok = true
                for i = 1, 256 do ok = ok and wall.put("l", "o" .. i, { kind = "text", x = 9, text = "t" }) end
                note(ok)
                note(wall.put("l", "o257", { kind = "text", text = "t" }))
                note(wall.put("l", "o1", { kind = "text", x = 9, text = "u" }))
                for i = 2, 64 do wall.setLayer("l" .. i, { public = true }) end
                note(wall.setLayer("l65", { public = true }))
                note(pcall(screen.put, "a", "o") and "drawn" or "error")
                note(pcall(screen.setLayer, 1) and "drawn" or "error")
                """), "each refusal says why in the core's words, a kind, frame or unit the monitor lacks is unsupported, and a refused call draws nothing");
    }

    @Test
    void aMonitorTakenAwayAnswersDetachedAndItsSceneGoesWithIt() throws IOException {
        assertEquals(List.of("true", "false detached", "false detached", "false detached", "false no_such_layer", "true"),
                run("__monitor(\"right\", 2, 1)", """
                        local screen = display.get("right")
                        note(screen.setLayer("a", { public = true }))
                        __detach("right")
                        note(screen.put("a", "o", { kind = "text", text = "t" }))
                        note(screen.setLayer("b", { public = true }))
                        note(screen.clear())
                        __monitor("right", 2, 1)
                        note(screen.put("a", "o", { kind = "text", text = "t" }))
                        note(screen.setLayer("a", { public = true }))
                        """), "a change to a monitor no longer attached is refused, and the scene it had is gone when it comes back");
    }

    @Test
    void coloursAreCcsSixteenByNameNumberOrTheNearestOfTheMonitorsPalette() throws IOException {
        assertEquals(List.of("e e e b 3 3 7 8 1", "  |00|0e"), run("__monitor(\"right\", 9, 1) __monitor(\"top\", 2, 1)", """
                local screen = display.get("right")
                screen.setLayer("a", { public = true })
                local given = { 16384, 0xCC4C4C, "#cc4c4c", "0x3366CC", "lightBlue", "light_blue", "grey", "LIGHT_GRAY", 0xFFFF00 }
                for i, colour in ipairs(given) do
                  screen.put("a", "c" .. i, { kind = "rect", x = i, colour = colour })
                end
                local bg = __mons.right.bg[1]
                note(bg:sub(1, 1), bg:sub(2, 2), bg:sub(3, 3), bg:sub(4, 4), bg:sub(5, 5), bg:sub(6, 6), bg:sub(7, 7), bg:sub(8, 8), bg:sub(9, 9))
                __mons.top.palette[1] = { 1, 1, 0 }
                local wall = display.get("top")
                wall.setLayer("a", { public = true })
                wall.put("a", "yellow", { kind = "rect", colour = 0xFFFF00 })
                wall.put("a", "red", { kind = "rect", x = 2, colour = "red" })
                show("top")
                """), "CC's colours by number and by its or the dye's name; any other 0xRRGGBB is the nearest colour of the monitor's own palette");
    }

    @Test
    void aRedrawPutsTheMonitorsCursorAndColoursBack() throws IOException {
        assertEquals(List.of("3 2 1 32768", "3 2 1 32768"), run("__monitor(\"right\", 5, 2)", """
                local screen = display.get("right")
                screen.setLayer("a", { public = true })
                local m = __mons.right
                note(m.cx, m.cy, m.tc, m.bc)
                screen.put("a", "o", { kind = "text", x = 4, y = 2, text = "abc", colour = "red", background = "blue" })
                note(m.cx, m.cy, m.tc, m.bc)
                """), "a program writing on the monitor with term calls finds its cursor and colours where it left them");
    }

    @Test
    void aLineIsTheSameCellsWhereverItsEndsLieAndAFarOneIsCutToTheMonitor() throws IOException {
        assertEquals(List.of("0 mismatches", "4 cells"), run("__monitor(\"right\", 10, 4)", """
                local module = require("vr.display")
                local mismatches = 0
                local seed = 7
                local function random(low, high)
                  seed = (seed * 1103515245 + 12345) % 2147483648
                  return low + seed % (high - low + 1)
                end
                for _ = 1, 2000 do
                  local x, y, x2, y2 = random(-30, 30), random(-30, 30), random(-30, 30), random(-30, 30)
                  local scene = { order = { "l" }, layers = { l = { units = "cells", x = 0, y = 0, shown = true, order = { "o" },
                    objects = { o = module.object({ kind = "line", x = x, y = y, x2 = x2, y2 = y2, colour = "red" }) } } } }
                  local _, _, bg = module.draw(scene, 10, 4)
                  local want = {}
                  for r = 1, 4 do want[r] = {} for c = 1, 10 do want[r][c] = "f" end end
                  local steps = math.max(math.abs(x2 - x), math.abs(y2 - y))
                  for i = 0, steps do
                    local t = steps == 0 and 0 or i / steps
                    local c, r = math.floor(x + (x2 - x) * t + 0.5), math.floor(y + (y2 - y) * t + 0.5)
                    if c >= 1 and c <= 10 and r >= 1 and r <= 4 then want[r][c] = "e" end
                  end
                  for r = 1, 4 do
                    if bg[r] ~= table.concat(want[r]) then mismatches = mismatches + 1 break end
                  end
                end
                note(mismatches, "mismatches")
                local screen = display.get("right")
                screen.setLayer("a", { public = true })
                screen.put("a", "far", { kind = "line", x = -1024, y = -1024, x2 = 1024, y2 = 1024, colour = "red" })
                local cells = 0
                for r = 1, 4 do cells = cells + select(2, __mons.right.bg[r]:gsub("e", "")) end
                note(cells, "cells")
                """), "2,000 seeded lines draw the cells a step along the whole line would; a line from far off the monitor crosses only its diagonal");
    }

    @Test
    void aRectWithoutFillIsOnlyItsEdge() throws IOException {
        assertEquals(List.of("    |0000|eeee", "    |0000|effe", "    |0000|eeee"), run("__monitor(\"right\", 4, 3)", """
                local screen = display.get("right")
                screen.setLayer("a", { public = true })
                screen.put("a", "box", { kind = "rect", w = 4, h = 3, colour = "red", fill = false })
                show("right")
                """), "fill = false colours the rect's edge cells and leaves its inside as it was");
    }

    @Test
    void aGaugeFarLongerThanTheMonitorWalksOnlyTheCellsOnIt() throws IOException {
        assertEquals(List.of("10 5555555555", "10 5555555555"), run("__monitor(\"right\", 10, 4)", """
                local module = require("vr.display")
                local function walk(units, gauge)
                  gauge.kind = "gauge"
                  local scene = { order = { "l" }, layers = { l = { units = units, x = 0, y = 0, shown = true, order = { "g" },
                    objects = { g = module.object(gauge) } } } }
                  local _, _, bg, walked = module.draw(scene, 10, 4)
                  note(walked, bg[1])
                end
                walk("0..1", { w = 1024, value = 1 })
                walk("cells", { x = -1000, w = 1024, value = 1 })
                """), "a gauge 1,024 monitors long, or starting a thousand cells to the left, visits only the ten cells it covers on the monitor");
    }

    @Test
    void onlyTheRowsThatChangeAreBlittedAndAResizedMonitorIsDrawnWhole() throws IOException {
        assertEquals(List.of("3", "1", "0", "0", "3", "3", "    |0000|ffff", "    |0000|ffff", "    |0000|ffff"), run("__monitor(\"right\", 3, 2)", """
                local screen = display.get("right")
                local function blits(f) local before = __mons.right.blits f() note(__mons.right.blits - before) end
                blits(function() screen.setLayer("a", { public = true }) __monitor("right", 3, 3) screen.setLayer("a", { x = 0 }) end)
                blits(function() screen.put("a", "t", { kind = "text", y = 2, text = "x" }) end)
                blits(function() screen.put("a", "t", { kind = "text", y = 2, text = "x" }) end)
                blits(function() screen.setLayer("b", { public = true }) end)
                blits(function() screen.clear() end)
                __monitor("right", 4, 3)
                blits(function() screen.setLayer("a", { public = true }) end)
                show("right")
                """), "the first draw blits every row; a change blits the rows it alters, one that alters nothing none; a clear and a new monitor every row");
    }

    @Test
    void aMonitorThatGoesAwayPartwayThroughADrawIsDetachedAndForgotten() throws IOException {
        assertEquals(List.of("true", "false detached", "false no_such_layer", "nil", "false detached", "false no_such_layer", "true",
                "   |000|fff", "   |000|fff"), run("__monitor(\"right\", 3, 2)", """
                local screen = display.get("right")
                note(screen.setLayer("a", { public = true }))
                __mons.right.failAt = __mons.right.blits + 1
                note(screen.put("a", "t", { kind = "text", text = "x" }))
                __mons.right.failAt = nil
                note(screen.put("a", "u", { kind = "text", text = "y" }))
                __mons.right.sizeFails = true
                note(screen.getSize())
                note(screen.setLayer("b", { public = true }))
                __monitor("right", 3, 2)
                note(screen.put("a", "t", { kind = "text", text = "x" }))
                note(screen.setLayer("a", { public = true }))
                show("right")
                """), "a monitor's call that errors (it went away or re-formed) is detached, not a Lua error; the scene is forgotten and the next monitor drawn whole");
    }

    @Test
    void putAllPutsAWholeBatchOrNothingWithTheFirstRefusedId() throws IOException {
        assertEquals(List.of("true", "true", "false unsupported d", "false bad_object e", "true", "false no_such_layer",
                "false " + Displays.TOO_MANY_OBJECTS, "false", "x  |000|fff", "y  |000|fff"), run("__monitor(\"right\", 3, 2)", """
                local screen = display.get("right")
                note(screen.setLayer("a", { public = true }))
                note(screen.putAll("a", { b = { kind = "text", y = 2, text = "y" }, a = { kind = "text", text = "x" } }))
                note(screen.putAll("a", { c = { kind = "text", text = "z" }, d = { kind = "circle" } }))
                note(screen.putAll("a", { c = { kind = "text", text = "z" }, e = { kind = "text", text = "q", x = "no" } }))
                note(screen.putAll("a", {}))
                note(screen.putAll("gone", { a = { kind = "text", text = "x" } }))
                local many = {}
                for i = 1, 257 do many["o" .. i] = { kind = "text", text = "m" } end
                note(screen.putAll("a", many))
                note((pcall(screen.putAll, "a", { { kind = "text", text = "z" } })))
                show("right")
                """), "a batch is put whole; one refused object (an unsupported kind first) leaves the monitor as it was and names its id");
    }

    @Test
    void aTouchOnAnObjectIsADisplayClickOfTheTopmostAfterTheTouch() throws IOException {
        assertEquals(List.of(
                "monitor_touch right 2 1",
                "monitor_touch right 1 1",
                "monitor_touch right 6 1",
                "monitor_touch right 1 3",
                "monitor_touch top 1 1",
                "display_click right top word nil 2 1",
                "display_click right ground back nil 1 1",
                "display_click right ground back nil 6 1",
                "monitor_touch right 2 1",
                "display_click right ground back nil 2 1"), run("__monitor(\"right\", 6, 3) __monitor(\"top\", 3, 1)", """
                local screen = display.get("right")
                screen.setLayer("ground", { public = true })
                screen.put("ground", "back", { kind = "rect", w = 6, h = 2, colour = "blue" })
                screen.setLayer("top", { public = true })
                screen.put("top", "word", { kind = "text", x = 2, y = 1, text = "VR" })
                screen.setLayer("hidden", { public = true, shown = false })
                screen.put("hidden", "over", { kind = "rect", w = 6, h = 3, colour = "red" })
                os.queueEvent("monitor_touch", "right", 2, 1)
                os.queueEvent("monitor_touch", "right", 1, 1)
                os.queueEvent("monitor_touch", "right", 6, 1)
                os.queueEvent("monitor_touch", "right", 1, 3)
                os.queueEvent("monitor_touch", "top", 1, 1)
                __dispatch(__puller)
                screen.setLayer("top", { shown = false })
                __tick = 1
                os.queueEvent("monitor_touch", "right", 2, 1)
                __dispatch(__puller)
                """), "the topmost object shown on the cell is clicked (layers in the order made, objects in the order put, a hidden layer left out), "
                + "queued after the touch, with no player; a touch on no object, or on a monitor this computer never drew on, is only the touch");
    }

    @Test
    void oneTouchIsOneClickHoweverManyCoroutinesPullIt() throws IOException {
        assertEquals(List.of(
                "monitor_touch right 1 1",
                "monitor_touch right 1 1",
                "display_click right a r nil 1 1",
                "heard display_click right a r nil 1 1",
                "display_click right a r nil 1 1",
                "heard display_click right a r nil 1 1"), run("__monitor(\"right\", 2, 1)", """
                local screen = display.get("right")
                screen.setLayer("a", { public = true })
                screen.put("a", "r", { kind = "rect", w = 2, h = 1 })
                require("vr.display").install(display, peripheral, os)
                os.queueEvent("monitor_touch", "right", 1, 1)
                __tick = 1
                os.queueEvent("monitor_touch", "right", 1, 1)
                local function waiter()
                  for _ = 1, 2 do
                    local e = table.pack(os.pullEventRaw("display_click"))
                    local out = {}
                    for i = 1, e.n do out[i] = tostring(e[i]) end
                    print("heard " .. table.concat(out, " "))
                  end
                end
                __dispatch(__puller, __puller, waiter)
                """), "the shell and rednet both pull each touch, and the adapter is installed twice, yet a touch is one click; "
                + "a program waiting only for display_click hears it; the same cell touched again a tick later is a second click");
    }

    @Test
    void theMonitorsRefusalWordsAreTheCoresWords() throws IOException {
        assertEquals(List.of(Displays.UNSUPPORTED, Displays.NO_DISPLAY, ArScene.NO_SUCH_GROUP, ArScene.NO_SUCH_SHAPE, ArScene.TOO_MANY_GROUPS,
                ArScene.FULL, ArScene.BAD_SHAPE, ArScene.BAD_GROUP, ArScene.UNNAMED, ArScene.BAD_NAME, String.valueOf(ArScene.LONGEST_NAME)),
                run("", """
                        local m = require("vr.display")
                        for _, word in ipairs({ m.UNSUPPORTED, m.NO_DISPLAY, m.NO_SUCH_LAYER, m.NO_SUCH_OBJECT, m.TOO_MANY_LAYERS, m.FULL,
                          m.BAD_OBJECT, m.BAD_LAYER, m.UNNAMED, m.BAD_NAME, m.LONGEST_NAME }) do note(word) end
                        """), "a word the core renames is renamed on the monitor too, and names are as long");
    }

    @Test
    void theAutorunFileLeavesAComputerWithNoDisplayGlobalAlone() throws IOException {
        LuaRun.Result result = LuaRun.run(WORLD + requireModule() + "display = nil", "void_reclaimer_display.lua",
                Files.readString(ROOT.resolve(AUTORUN)) + "\nnote(display)");
        assertNull(result.error(), "the autorun file runs to the end without a display global");
        assertEquals(List.of("nil"), result.out());
    }

    @Test
    void theAutorunFileAndModuleCompile() throws IOException {
        assertNull(LuaRun.compileError("display.lua", Files.readString(ROOT.resolve(MODULE))));
        assertTrue(Files.readString(ROOT.resolve(AUTORUN)).contains("require(\"vr.display\").install(display, peripheral, os)"));
    }
}
