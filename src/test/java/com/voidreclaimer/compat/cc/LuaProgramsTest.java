package com.voidreclaimer.compat.cc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The Lua programs the mod ships, run on CC: Tweaked's own Lua VM ({@link LuaRun}) with stand-in peripherals (the owner's answer of 2026-11-11).
 * {@link ShippedProgramsTest} and {@link DockProgramTest} read the same programs as text, which cannot see a syntax error or a wrong
 * {@code string.format}; this does, for the programs in CC's ROM and the old scripts found on data cores (item 11). A real computer with the real
 * peripheral runs the ROM programs in {@code CCRealComputerGameTests}.
 */
class LuaProgramsTest {
    private static final Path ROOT = root();
    private static final String ROM = "src/main/resources/data/computercraft/lua/rom/programs/";
    private static final String FOUND = "src/main/resources/data/void_reclaimer/found_scripts/void_reclaimer/";
    private static final String SHELTER_FILE = FOUND + "ship/4/shelter.lua";
    private static final String LAST_BURN_FILE = FOUND + "ship/6/last-burn.lua";
    private static final String THE_COUNT_FILE = FOUND + "ship/1/the-count.lua";
    private static final String ADVISORY_FILE = FOUND + "mind/1/advisory.lua";
    private static final String SQUARE_FILE = FOUND + "ship/5/square.lua";
    private static final String ROLL_CALL_FILE = FOUND + "mind/2/roll-call.lua";
    private static final String MANIFEST_FILE = FOUND + "ship/7/manifest.lua";
    private static final String ROTA_FILE = FOUND + "ship/7/rota.lua";
    private static final String DISPATCH_FILE = FOUND + "ship/7/dispatch.lua";
    private static final String ORBIT_KEEPER_FILE = FOUND + "mind/3/orbit-keeper.lua";
    private static final String FORMATION_FILE = FOUND + "ship/6/formation.lua";
    private static final String FUEL_GAUGE_FILE = FOUND + "ship/6/fuel-gauge.lua";
    private static final String WEATHER_NOTE_FILE = FOUND + "ship/4/weather-note.lua";
    private static final String BRAKING_FILE = FOUND + "ship/6/braking.lua";
    private static final String STOWAGE_FILE = FOUND + "ship/7/stowage.lua";
    private static final String WORTH_FILE = FOUND + "ship/3/worth.lua";
    private static final String STOKE_FILE = FOUND + "ship/2/stoke.lua";
    private static final String DESK_FILE = FOUND + "ship/7/desk.lua";
    private static final String SHORT_FILE = FOUND + "ship/1/short.lua";
    private static final String SHARE_FILE = FOUND + "ship/5/share.lua";
    private static final String STOCK_FILE = FOUND + "mind/2/stock.lua";

    /** What a {@code peripheral.find} sees: a test puts a stand-in in {@code __devices} under the type id the program asks for. */
    private static final String PERIPHERALS = """
            __devices = {}
            peripheral = { find = function(kind) return __devices[kind] end }
            """;

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private static String program(String name) throws IOException {
        return Files.readString(ROOT.resolve(ROM + name + ".lua"));
    }

    private static LuaRun.Result run(String prelude, String name, String... args) throws IOException {
        return LuaRun.run(PERIPHERALS + prelude, name + ".lua", program(name), args);
    }

    /** A scanner that answers {@code scan} with a few marks, the same one {@code survey} gets from a Survey Scanner or a turtle's Ore Prospector. */
    private static String scanner(String type) {
        return """
                __devices["%s"] = {
                  scan = function() return {
                    { x = 1, y = 0, z = -2, block = "void_reclaimer:asteroid_iron_ore", distance = 2.6 },
                    { x = -3, y = 4, z = 0, block = "void_reclaimer:rich_asteroid_ice", distance = 5.1 },
                    { x = 10, y = -12, z = 30, block = "void_reclaimer:asteroid_gold_ore", distance = 33.9 },
                  } end,
                  getRange = function() return 128 end,
                  getLimit = function() return 64 end,
                }
                """.formatted(type);
    }

    private static String row(String name, int x, int y, int z, double away) {
        return String.format(Locale.ROOT, "%-26s %+5d %+5d %+5d %7.1f", name, x, y, z, away);
    }

    private static List<Path> luaFiles() throws IOException {
        List<Path> files = new ArrayList<>();
        for (String folder : new String[] {"src/main/resources/data", "src/main/resources/gametest_pack"}) {
            try (Stream<Path> walk = Files.walk(ROOT.resolve(folder))) {
                walk.filter(p -> p.toString().endsWith(".lua")).forEach(files::add);
            }
        }
        return files;
    }

    @Test
    void everyLuaFileWeShipCompilesOnCcsVm() throws IOException {
        List<Path> files = luaFiles();
        assertFalse(files.isEmpty(), "found no Lua files to check: the path is wrong");
        for (Path file : files) {
            assertNull(LuaRun.compileError(ROOT.relativize(file).toString(), Files.readString(file)), "a syntax error in " + ROOT.relativize(file));
        }
    }

    @Test
    void theHarnessSeesASyntaxErrorAndARuntimeError() {
        assertNotNull(LuaRun.compileError("bad.lua", "local = 1"), "a program that does not compile is reported");
        LuaRun.Result result = LuaRun.run("", "boom.lua", "local t = nil\nprint(t.x)");
        assertNotNull(result.error(), "a program that fails while it runs is reported, with what it printed before");
        assertEquals(List.of(), result.out());
    }

    /** CC's VM rounds a tie up, as Java does ({@code 1.25} is {@code 1.3}), where the C Lua on a desktop gives {@code 1.2}: the by-hand runs on that Lua cannot show it. */
    @Test
    void theFormatsTheProgramsUseComeOutAsOnJava() {
        LuaRun.Result result = LuaRun.run("", "format.lua", "print(string.format('%-6s|%+5d|%7.1f|%.0f|%d', 'ab', 3, 2.25, 11.5, 4))");
        assertNull(result.error());
        assertEquals(List.of(String.format(Locale.ROOT, "%-6s|%+5d|%7.1f|%.0f|%d", "ab", 3, 2.25, 11.5, 4)), result.out());
    }

    @Test
    void surveyListsEveryMarkNearestFirstAsTheScannerGaveThem() throws IOException {
        LuaRun.Result result = run(scanner("void_reclaimer:survey_scanner"), "survey");
        assertNull(result.error());
        assertEquals(3, result.out().size(), "the count line, the column heads and the list, which pagedPrint shows as one text");
        assertEquals("3 of 3 blocks in reach (128 blocks), nearest first", result.out().get(0));
        assertEquals(String.format(Locale.ROOT, "%-26s %5s %5s %5s %7s", "block", "x", "y", "z", "away"), result.out().get(1));
        assertEquals(String.join("\n",
                row("asteroid_iron_ore", 1, 0, -2, 2.6),
                row("rich_asteroid_ice", -3, 4, 0, 5.1),
                row("asteroid_gold_ore", 10, -12, 30, 33.9)), result.out().get(2));
    }

    @Test
    void surveyFiltersByWordInTheBlockNameWithoutPatternsAndCountsWhatItKept() throws IOException {
        LuaRun.Result ice = run(scanner("void_reclaimer:survey_scanner"), "survey", "ice");
        assertNull(ice.error());
        assertEquals("1 of 3 blocks in reach (128 blocks), nearest first", ice.out().get(0));
        assertEquals(row("rich_asteroid_ice", -3, 4, 0, 5.1), ice.out().get(2));

        LuaRun.Result none = run(scanner("void_reclaimer:survey_scanner"), "survey", "diamond");
        assertNull(none.error());
        assertEquals(List.of("0 of 3 blocks in reach (128 blocks), nearest first"), none.out(), "no table under a count of none");

        // "_" and "." are plain text for the filter, not pattern characters: "iron.ore" is not "iron_ore"
        assertEquals(List.of("0 of 3 blocks in reach (128 blocks), nearest first"), run(scanner("void_reclaimer:survey_scanner"), "survey", "iron.ore").out());
        assertEquals("1 of 3 blocks in reach (128 blocks), nearest first", run(scanner("void_reclaimer:survey_scanner"), "survey", "iron_ore").out().get(0));
    }

    @Test
    void surveyFallsBackToATurtlesOreProspectorAndPrefersTheScanner() throws IOException {
        LuaRun.Result turtle = run(scanner("void_reclaimer:ore_prospector"), "survey");
        assertNull(turtle.error());
        assertEquals("3 of 3 blocks in reach (128 blocks), nearest first", turtle.out().get(0));

        LuaRun.Result both = run(scanner("void_reclaimer:ore_prospector") + """
                __devices["void_reclaimer:survey_scanner"] = {
                  scan = function() return {} end,
                  getRange = function() return 7 end,
                  getLimit = function() return 1 end,
                }
                """, "survey");
        assertEquals(List.of("0 of 0 blocks in reach (7 blocks), nearest first"), both.out(), "the scanner is asked first");
    }

    @Test
    void surveySaysWhyAScanWasRefused() throws IOException {
        String outOfFuel = """
                __devices["void_reclaimer:ore_prospector"] = {
                  scan = function() error("Out of fuel") end,
                  getRange = function() return 128 end,
                }
                """;
        LuaRun.Result result = run(outOfFuel, "survey");
        assertNull(result.error(), "a refused scan stops the program");
        assertEquals(List.of("ERR: survey: Out of fuel"), result.out(), "the reason is said without where the error was raised");
        assertEquals(List.of("ERR: survey: Out of fuel"), run(outOfFuel.replace("error(\"Out of fuel\")", "error(\"Out of fuel\", 0)"), "survey").out(),
                "a reason with no place in front is said as it is");
    }

    @Test
    void surveySaysWhatIsMissingWhenThereIsNoScanner() throws IOException {
        LuaRun.Result result = run("", "survey");
        assertNull(result.error());
        assertEquals(1, result.out().size());
        assertTrue(result.out().get(0).startsWith("ERR: No Survey Scanner or Ore Prospector found."), result.out().get(0));
    }

    private static final String SENSOR = """
            __devices["void_reclaimer:vessel_sensor"] = {
              scan = function() return {
                { id = "a-b-c", name = "Hauler", x = 10, y = 0, z = -5, vx = 0, vy = 0, vz = 0, speed = 1.26, distance = 11.2, mass = 1234.6,
                  docked = true, dockedNames = { "Tug", "" } },
                { id = "d-e-f", x = -300, y = 20, z = 40, speed = 0, distance = 303, mass = 99 },
                { id = "g-h-i", name = "", x = 0, y = 0, z = 600, speed = 30, distance = 600, mass = 5 },
              } end,
              getRange = function() return 512 end,
            }
            """;

    @Test
    void vesselsListsEachContactWithItsNameOrItsIdAndHowFastItMoves() throws IOException {
        LuaRun.Result result = run(SENSOR, "vessels");
        assertNull(result.error());
        assertEquals(2, result.out().size(), "the count line and the list, which pagedPrint shows as one text");
        assertEquals("3 vessels in reach (512 blocks), nearest first", result.out().get(0));
        assertEquals(String.join("\n",
                "Hauler: 11 away at +10 +0 -5, 1.3 a second, mass 1235, docked: Tug, unnamed",
                "d-e-f: 303 away at -300 +20 +40, 0.0 a second, mass 99",
                "g-h-i: 600 away at +0 +0 +600, 30.0 a second, mass 5"), result.out().get(1));
    }

    @Test
    void vesselsSaysSoWhenNothingIsInReachOrNoSensorIsThere() throws IOException {
        LuaRun.Result empty = run("""
                __devices["void_reclaimer:vessel_sensor"] = { scan = function() return {} end, getRange = function() return 512 end }
                """, "vessels");
        assertNull(empty.error());
        assertEquals(List.of("0 vessels in reach (512 blocks), nearest first"), empty.out());

        LuaRun.Result missing = run("", "vessels");
        assertNull(missing.error());
        assertEquals(1, missing.out().size());
        assertTrue(missing.out().get(0).startsWith("ERR: No Vessel Sensor found."), missing.out().get(0));
    }

    @Test
    void vesselsSaysWhyASensorWithoutPowerRefusedTheScan() throws IOException {
        LuaRun.Result result = run("""
                __devices["void_reclaimer:vessel_sensor"] = {
                  scan = function() error("Out of power: a scan takes 200 FE, 50 stored") end,
                  getRange = function() return 512 end,
                }
                """, "vessels");
        assertNull(result.error(), "the program ends on its own, without the error going up");
        assertEquals(List.of("ERR: vessels: Out of power: a scan takes 200 FE, 50 stored"), result.out());
    }
    /**
     * The parts of CC a program that waits on events and draws one status line needs: {@code __events} is what {@code os.pullEventRaw} hands it, in
     * order ({@code os.pullEventRaw} on an empty queue ends the run with an error, so a program that never ends is a failure, not a hang;
     * {@code os.pullEvent} raises {@code Terminated}, which is Ctrl+T), {@code term} records what it writes,
     * and {@code __helm} is the stand-in Helm a test fills in, with {@code __calls} noting what the program told it.
     */
    private static final String EVENTS = """
            __events = {}
            __calls = {}
            os = os or {}
            os.startTimer = function() return 1 end
            os.pullEvent = function()
              local event = table.remove(__events, 1)
              if not event then error("Terminated", 0) end
              return unpack(event)
            end
            os.pullEventRaw = function()
              local event = table.remove(__events, 1)
              if not event then error("the program waited for an event nobody sent", 0) end
              return unpack(event)
            end
            term = {
              getCursorPos = function() return 1, 1 end,
              setCursorPos = function() end,
              clearLine = function() end,
              write = function(text) __out[#__out + 1] = "term: " .. text end,
            }
            local function note(name, result) return function() __calls[#__calls + 1] = name; return result end end
            __helm = {
              isOnShip = note("isOnShip", true), isDocked = note("isDocked", false), getDockedTo = note("getDockedTo", nil),
              getPilot = note("getPilot", nil), listen = note("listen"), approachDock = note("approachDock", true),
              hasControl = note("hasControl", true), setDampener = note("setDampener"), clearAutopilot = note("clearAutopilot"),
              getOnScriptLoss = note("getOnScriptLoss", "hold"),
              getApproach = function() return { station = "Alpha", powered = true, faceClear = true, yaw = 0, level = 0, tolerance = 5, distance = 12.34, closing = 1.5 } end,
            }
            __devices["void_reclaimer:helm"] = __helm
            """;

    /** The Helm's autopilot, as dock reads it: the command it gave has number 7, and none has ended yet. */
    private static final String DOCK_COMMAND = """
            __helm.getAutopilot = function() return { command = "approachDock", serial = 7 } end
            __helm.getLastAutopilotEnd = function() return nil end
            """;

    private static LuaRun.Result dock(String setup) throws IOException {
        return run(EVENTS + DOCK_COMMAND + setup, "dock");
    }

    @Test
    void dockFliesTheApproachAndSaysHowItEnded() throws IOException {
        LuaRun.Result result = dock("""
                __events = { { "timer", 1 }, { "vr_autopilot_done", "Alpha", "approachDock", "docked" } }
                """);
        assertNull(result.error());
        assertEquals(List.of(
                "Docking at Alpha. Hold Ctrl+T to stop.",
                "term: 12.3 blocks out, closing at 1.5 a second",
                "",
                "Docked."), result.out());
    }

    @Test
    void dockSaysWhyTheClampWillNotTakeTheVesselAndWhatTheHelmDoesNext() throws IOException {
        LuaRun.Result result = dock("""
                __helm.getApproach = function() return { powered = true, faceClear = true, yaw = 9.4, level = 1, tolerance = 5, distance = 3, closing = 0 } end
                __helm.getOnScriptLoss = function() return "coast" end
                __events = { { "timer", 1 }, { "vr_autopilot_done", "Alpha", "approachDock", "not_ready" } }
                """);
        assertNull(result.error());
        assertEquals("Docking. Hold Ctrl+T to stop.", result.out().get(0));
        assertEquals("term: 3.0 blocks out, closing at 0.0 a second; lining up (9 and 1 degrees off, 5 allowed)", result.out().get(1));
        assertEquals("The clamp would not take the vessel for 30 seconds: lining up (9 and 1 degrees off, 5 allowed).", result.out().get(3));
        assertEquals("In a few seconds the Helm lets go and the vessel coasts.", result.out().get(4));
    }

    @Test
    void dockStopsOnCtrlTByClearingTheAutopilotAndSaysTheHelmHoldsTheVessel() throws IOException {
        LuaRun.Result result = dock("""
                __events = { { "terminate" } }
                """);
        assertNull(result.error());
        assertEquals(List.of(
                "Docking at Alpha. Hold Ctrl+T to stop.",
                "",
                "Stopped.",
                "In a few seconds the Helm holds the vessel still, until a pilot sits or a script flies it."), result.out());
    }

    @Test
    void dockReadsHowItsCommandEndedFromTheHelmWhenTheEventForItWasLost() throws IOException {
        // The event lands while a call on the main thread waits and CC drops it: the timer finds the end on the Helm, by this command's number.
        LuaRun.Result result = dock("""
                __helm.getLastAutopilotEnd = function() return { serial = 7, command = "approachDock", reason = "out_of_range", byScript = false } end
                __events = { { "timer", 1 } }
                """);
        assertNull(result.error());
        assertEquals(List.of(
                "Docking at Alpha. Hold Ctrl+T to stop.",
                "",
                "The clamp is out of range now, gone, or took another vessel.",
                "In a few seconds the Helm holds the vessel still, until a pilot sits or a script flies it."), result.out());
    }

    @Test
    void dockLeavesAnOlderCommandsEndOnTheHelmAloneAndWaitsForItsOwn() throws IOException {
        // An end the Helm kept from another command (number 6, or not a dock) is not this one's: the run goes on to the event for its own.
        LuaRun.Result result = dock("""
                local ends = {
                  { serial = 6, command = "approachDock", reason = "refused", byScript = false },
                  { serial = 7, command = "holdPosition", reason = "cleared", byScript = true },
                }
                __helm.getLastAutopilotEnd = function() return table.remove(ends, 1) end
                __events = { { "timer", 1 }, { "timer", 1 }, { "vr_autopilot_done", "Alpha", "approachDock", "docked" } }
                """);
        assertNull(result.error());
        assertEquals(List.of(
                "Docking at Alpha. Hold Ctrl+T to stop.",
                "term: 12.3 blocks out, closing at 1.5 a second",
                "term: 12.3 blocks out, closing at 1.5 a second",
                "",
                "Docked."), result.out());
    }

    @Test
    void dockNamesAWordItDoesNotKnowAsAnEndToo() throws IOException {
        LuaRun.Result result = dock("""
                __events = { { "vr_autopilot_done", "Alpha", "approachDock", "melted" } }
                """);
        assertNull(result.error());
        assertEquals("The autopilot ended: melted.", result.out().get(2));
    }

    @Test
    void dockRefusesBeforeItFliesWhenThereIsNoHelmNoShipNoClampOrAPilotAtTheHelm() throws IOException {
        assertTrue(run("", "dock").out().get(0).startsWith("ERR: No Helm found."));
        assertEquals(List.of("ERR: This Helm is not built into a ship."), dock("__helm.isOnShip = function() return false end").out());
        assertEquals(List.of("Docked at Beta."), dock("__helm.isDocked = function() return true end; __helm.getDockedTo = function() return 'Beta' end").out());
        assertEquals(List.of("ERR: Ada sits at the Helm: a pilot flies, not this computer."), dock("__helm.getPilot = function() return 'Ada' end").out());
        assertTrue(dock("__helm.getApproach = function() return nil end").out().get(0).startsWith("ERR: No free Docking Clamp in range."));
        assertTrue(dock("__helm.approachDock = function() return false end").out().get(1).startsWith("ERR: The Helm did not take the command"));
    }

    /**
     * Notes what a program told a stand-in in its output as {@code call: <what>} lines, which {@link #calls} reads and {@link #said} leaves
     * out: the Helm's {@code listen} and {@code clearAutopilot} are noted so too.
     */
    private static final String CALLS = """
            function call(text) __out[#__out + 1] = "call: " .. text end
            __helm.listen = function() call("listen") end
            __helm.clearAutopilot = function() call("clearAutopilot") end
            """;

    private static List<String> calls(LuaRun.Result result) {
        return result.out().stream().filter(line -> line.startsWith("call: ")).map(line -> line.substring(6)).toList();
    }

    private static List<String> said(LuaRun.Result result) {
        return result.out().stream().filter(line -> !line.startsWith("call: ")).toList();
    }

    /**
     * The Helm of a vessel {@code goto} flies (n1214w-idea-vr-goto-intercept): it reads where it is and how fast from {@code __at} and
     * {@code __speed}, which a test's events move on, and its hold has number 9.
     */
    private static final String GOTO_HELM = CALLS + """
            __at = { x = 0, y = 80, z = 0 }
            __speed = 2
            __helm.holdPosition = function(x, y, z) call(string.format("holdPosition %s %s %s", x, y, z)); return true end
            __helm.getAutopilot = function() return { command = "holdPosition", serial = 9, x = 10, y = 80, z = 0 } end
            __helm.getLastAutopilotEnd = function() return nil end
            __helm.getPosition = function() return __at end
            __helm.getVelocity = function() return { speed = __speed } end
            """;

    private static LuaRun.Result goTo(String setup, String... args) throws IOException {
        return run(EVENTS + GOTO_HELM + setup, "goto", args);
    }

    @Test
    void gotoHoldsTheSpotAndSaysItIsThereWithinHalfABlockAndUnderATenthOfABlockASecond() throws IOException {
        // Each timer moves the vessel on: 4 blocks out, then 0.4 out but still moving at 0.3, then 0.4 out at 0.05, which is there.
        LuaRun.Result result = goTo("""
                local steps = { { 6, 2 }, { 9.6, 0.3 }, { 9.6, 0.05 } }
                __events = { { "timer", 1 }, { "timer", 1 }, { "timer", 1 } }
                __helm.getPosition = function()
                  local step = table.remove(steps, 1)
                  __at = { x = step[1], y = 80, z = 0 }
                  __speed = step[2]
                  return __at
                end
                """, "10", "80", "0");
        assertNull(result.error());
        assertEquals(List.of(
                "Flying to 10 80 0. Hold Ctrl+T to stop.",
                "term: 4.0 blocks to go, at 2.0 blocks a second",
                "term: 0.4 blocks to go, at 0.3 blocks a second",
                "",
                "There: within half a block of the spot.",
                "In a few seconds the Helm holds the vessel still, until a pilot sits or a script flies it."), said(result));
        assertTrue(calls(result).contains("holdPosition 10 80 0"), "the spot goes to the Helm as typed: " + result);
    }

    @Test
    void gotoSaysHowItsHoldEndedFromTheEventOrTheHelmAndStopsOnCtrlT() throws IOException {
        LuaRun.Result pilot = goTo("""
                __events = { { "vr_autopilot_done", "top", "holdPosition", "pilot", 9, false } }
                """, "10", "80", "0");
        assertNull(pilot.error());
        assertEquals(List.of("Flying to 10 80 0. Hold Ctrl+T to stop.", "", "A pilot took the Helm."), said(pilot));
        LuaRun.Result lost = goTo("""
                __helm.getLastAutopilotEnd = function() return { serial = 9, command = "holdPosition", reason = "replaced", byScript = false } end
                __events = { { "timer", 1 } }
                """, "10", "80", "0");
        assertEquals("Another command, or another computer, took the Helm.", said(lost).get(2));
        LuaRun.Result older = goTo("""
                __events = { { "vr_autopilot_done", "top", "holdPosition", "replaced", 8, true }, { "terminate" } }
                __helm.getOnScriptLoss = function() return "coast" end
                """, "10", "80", "0");
        assertNull(older.error());
        assertEquals(List.of("Flying to 10 80 0. Hold Ctrl+T to stop.", "", "Stopped.", "In a few seconds the Helm lets go and the vessel coasts."), said(older),
                "an older command's end is not this one's, and Ctrl+T clears the hold");
        assertTrue(calls(older).contains("clearAutopilot"));
    }

    @Test
    void gotoPrintsAPlainUsageLineAndRefusesBeforeItFlies() throws IOException {
        String usage = "Usage: goto <x> <y> <z>";
        assertEquals(List.of(usage), said(goTo("")));
        assertEquals(List.of(usage), said(goTo("", "1", "2")));
        assertEquals(List.of(usage), said(goTo("", "1", "two", "3")));
        assertEquals(List.of(usage), said(goTo("", "1", "2", "3", "4")));
        assertTrue(said(run("", "goto", "1", "2", "3")).get(0).startsWith("ERR: No Helm found."));
        assertEquals(List.of("ERR: This Helm is not built into a ship."), said(goTo("__helm.isOnShip = function() return false end", "1", "2", "3")));
        assertEquals(List.of("ERR: A Docking Clamp holds the vessel. Undock it first."), said(goTo("__helm.isDocked = function() return true end", "1", "2", "3")));
        assertEquals(List.of("ERR: Ada sits at the Helm: a pilot flies, not this computer."), said(goTo("__helm.getPilot = function() return 'Ada' end", "1", "2", "3")));
        assertTrue(said(goTo("__helm.holdPosition = function() return false end", "1", "2", "3")).get(1).startsWith("ERR: The Helm did not take the command"));
    }

    /**
     * A Vessel Sensor that sees the vessel Lead 12 blocks east, and a Helm that turns to it (its facing command, number 4, is reached at the
     * second look) and then keeps pace with it (number 5).
     */
    private static final String INTERCEPT = CALLS + """
            __sensor = {
              scan = function() return { { id = "u1", name = "Lead", x = 12, y = 0, z = 0, distance = 12 }, { id = "u2", name = "Far", x = 0, y = 0, z = 90, distance = 90 } } end,
              range = function(dx, dy, dz, reach) call(string.format("range %s %s %s %s", dx, dy, dz, reach)); return { distance = 10.5, x = 0, y = 0, z = 0, block = "minecraft:stone", vessel = "Lead" } end,
            }
            __devices["void_reclaimer:vessel_sensor"] = __sensor
            __command = nil
            __looks = 0
            __helm.faceDirection = function(x, y, z) call(string.format("faceDirection %s %s %s", x, y, z)); __command = "face"; return true end
            __helm.matchVelocity = function() call("matchVelocity"); __command = "match"; return true end
            __helm.getAutopilot = function()
              if __command == "face" then
                __looks = __looks + 1
                return { command = "faceDirection", serial = 4, reached = __looks > 2 }
              elseif __command == "match" then
                return { command = "matchVelocity", serial = 5, vessel = "Lead" }
              end
            end
            __helm.getLastAutopilotEnd = function() return nil end
            __helm.getVelocity = function() return { speed = 1.5 } end
            """;

    private static LuaRun.Result intercept(String setup, String... args) throws IOException {
        return run(EVENTS + INTERCEPT + setup, "intercept", args);
    }

    @Test
    void interceptTurnsTowardTheNearestVesselThenKeepsPaceUntilItIsLost() throws IOException {
        LuaRun.Result result = intercept("""
                __events = { { "timer", 1 }, { "timer", 1 }, { "vr_autopilot_done", "top", "faceDirection", "replaced", 4, true }, { "timer", 1 },
                  { "vr_autopilot_done", "top", "matchVelocity", "out_of_range", 5, false } }
                """);
        assertNull(result.error());
        assertEquals(List.of(
                "Turning toward Lead. Hold Ctrl+T to stop.",
                "term: Turning toward Lead",
                "",
                "Facing Lead. Keeping pace with Lead.",
                "term: Keeping pace at 1.5 blocks a second",
                "",
                "It is out of range now, or gone.",
                "In a few seconds the Helm holds the vessel still, until a pilot sits or a script flies it."), said(result));
        assertEquals(List.of("range 12 0 0 12", "listen", "faceDirection 12 0 0", "matchVelocity"),
                calls(result).stream().filter(c -> c.startsWith("range") || c.equals("listen") || c.startsWith("faceDirection") || c.equals("matchVelocity")).toList(),
                "one ray to the nearest contact, then the turn toward it, then the match");
    }

    @Test
    void interceptRefusesWhenNothingIsInReachSomethingIsInTheWayOrTheSensorHasNoPower() throws IOException {
        assertEquals(List.of("Usage: intercept"), said(intercept("", "Lead")));
        assertEquals(List.of("No vessel in reach of the Vessel Sensor."), said(intercept("__sensor.scan = function() return {} end")));
        assertEquals(List.of("ERR: Something is in the way of Lead: void_reclaimer:asteroid_rock, 6 blocks out."),
                said(intercept("__sensor.range = function() return { distance = 6.2, x = 0, y = 0, z = 0, block = 'void_reclaimer:asteroid_rock' } end")));
        assertEquals(List.of("ERR: intercept: Out of power: a scan takes 200 FE, 50 stored"),
                said(intercept("__sensor.scan = function() error('Out of power: a scan takes 200 FE, 50 stored') end")));
        assertTrue(said(intercept("__devices['void_reclaimer:vessel_sensor'] = nil")).get(0).startsWith("ERR: No Vessel Sensor found."));
        assertEquals(List.of("ERR: Ada sits at the Helm: a pilot flies, not this computer."), said(intercept("__helm.getPilot = function() return 'Ada' end")));
    }

    @Test
    void interceptStopsOnCtrlTWhileItTurns() throws IOException {
        LuaRun.Result result = intercept("""
                __events = { { "timer", 1 }, { "terminate" } }
                """);
        assertNull(result.error());
        assertEquals(List.of("Turning toward Lead. Hold Ctrl+T to stop.", "term: Turning toward Lead", "", "Stopped.",
                "In a few seconds the Helm holds the vessel still, until a pilot sits or a script flies it."), said(result));
        assertTrue(calls(result).contains("clearAutopilot") && !calls(result).contains("matchVelocity"));
    }

    /** CC's {@code shell.execute}, which a test cannot have without the shell: each call is noted as {@code RAN}, the path and the arguments. */
    private static final String SHELL = """
            shell = { execute = function(path, ...) print("RAN", path, ...) return true end }
            """;

    private static final List<String> VR_LIST = List.of(
            "vr <command>: Void Reclaimer's programs",
            "  survey [word]    ore near a scanner or prospector",
            "  vessels          vessels near a Vessel Sensor",
            "  dock             fly in to a free Docking Clamp",
            "  mine [word]      a turtle digs the nearest ore",
            "  status           the Cortex's readings of the body",
            "  here             where the Helm or Cortex says this computer stands",
            "  goto <x> <y> <z> fly to a spot and stop",
            "  intercept        pace the nearest vessel",
            "  assist           talk with this computer's daemon",
            "\"help <command>\" tells more.");

    @Test
    void vrAloneOrVrHelpListsItsCommandsAndRunsNothing() throws IOException {
        LuaRun.Result alone = run(SHELL, "vr");
        assertNull(alone.error());
        assertEquals(VR_LIST, alone.out());
        assertEquals(VR_LIST, run(SHELL, "vr", "help").out());
    }

    @Test
    void vrRunsTheRomsOwnCopyOfTheCommandWithEveryWordAfterItAsGiven() throws IOException {
        LuaRun.Result survey = run(SHELL, "vr", "survey", "iron");
        assertNull(survey.error());
        assertEquals(List.of("RAN\t/rom/programs/survey.lua\tiron"), survey.out());
        assertEquals(List.of("RAN\t/rom/programs/survey.lua\ta b\tc"), run(SHELL, "vr", "survey", "a b", "c").out(), "a word with a space stays one word");
        assertEquals(List.of("RAN\t/rom/programs/vessels.lua"), run(SHELL, "vr", "vessels").out());
        assertEquals(List.of("RAN\t/rom/programs/dock.lua"), run(SHELL, "vr", "dock").out());
        assertEquals(List.of("RAN\t/rom/programs/mine.lua\tiron\t20\tnorth"), run(SHELL, "vr", "mine", "iron", "20", "north").out());
        assertEquals(List.of("RAN\t/rom/programs/status.lua"), run(SHELL, "vr", "status").out());
        assertEquals(List.of("RAN\t/rom/programs/here.lua"), run(SHELL, "vr", "here").out());
        assertEquals(List.of("RAN\t/rom/programs/goto.lua\t10\t-2.5\t30"), run(SHELL, "vr", "goto", "10", "-2.5", "30").out());
        assertEquals(List.of("RAN\t/rom/programs/intercept.lua"), run(SHELL, "vr", "intercept").out());
    }

    @Test
    void vrNamesACommandItDoesNotHaveAndListsTheOnesItHas() throws IOException {
        LuaRun.Result result = run(SHELL, "vr", "nope");
        assertNull(result.error());
        List<String> expected = new ArrayList<>(List.of("ERR: vr: no command \"nope\"."));
        expected.addAll(VR_LIST);
        assertEquals(expected, result.out());
    }

    /**
     * A Cortex that gives what the real one gives a body in the deep, as the stand-in for {@code peripheral.find("void_reclaimer:cortex")}: a drone
     * holding 30 metallic and 12.5 ice in a cloud of ice. A test overrides one reading after it; {@code __cortex.held = false} is a computer no body holds.
     */
    private static final String CORTEX = """
            __cortex = {
              held = true,
              isHeld = function() return __cortex.held end,
              getEnergy = function() return { energy = 250.0, capacity = 1000.0, fraction = 0.25, lowPower = false } end,
              getDust = function() return {
                kinds = { ["void_reclaimer:metallic"] = 30.0, ["void_reclaimer:silicate"] = 0.0, ["void_reclaimer:ice"] = 12.5, ["void_reclaimer:carbon"] = 0.0 },
                total = 42.5, capacity = 200.0 } end,
              getPosition = function() return { x = 524608.25, y = 80.0, z = -2.75 } end,
              getCloud = function() return { inside = true, kind = "void_reclaimer:ice", density = 0.62 } end,
              getBody = function() return { size = "void_reclaimer:drone", scale = 1.0, mass = 5.0, massBudget = 12.0, overloaded = false,
                coreTier = 1, maxHealth = 20.0, energyCapacity = 0.0, dustCapacity = 0.0, slots = 9, maxSpeed = 2.0, acceleration = 0.8 } end,
            }
            __devices["void_reclaimer:cortex"] = __cortex
            """;

    private static String dustLine(String kind, double amount) {
        return String.format(Locale.ROOT, "  %-10s %7.1f", kind, amount);
    }

    @Test
    void statusTellsEverythingTheCortexReadsInOneTextWithTheKindsInOrder() throws IOException {
        LuaRun.Result result = run(CORTEX, "status");
        assertNull(result.error());
        assertEquals(List.of(String.join("\n",
                "Energy 250 of 1000 (25%)",
                "Dust 42.5, up to 200 of each",
                dustLine("carbon", 0.0),
                dustLine("ice", 12.5),
                dustLine("metallic", 30.0),
                dustLine("silicate", 0.0),
                "At 524608 80 -3",
                "Cloud ice, 62% thick",
                "Body drone, scale 1.00",
                "Mass 5.0 of 12.0",
                "Core mark 1, 20 health",
                "Speed up to 2.0, 0.8 faster each second")), result.out());
    }

    @Test
    void statusSaysLowPowerOverloadNoCloudAndNoPlaceWhenThatIsWhatTheCortexReads() throws IOException {
        LuaRun.Result result = run(CORTEX + """
                __cortex.getEnergy = function() return { energy = 10.0, capacity = 1000.0, fraction = 0.01, lowPower = true } end
                __cortex.getPosition = function() return nil end
                __cortex.getCloud = function() return { inside = false, density = 0.0 } end
                local body = __cortex.getBody()
                body.mass = 14.0
                body.overloaded = true
                __cortex.getBody = function() return body end
                """, "status");
        assertNull(result.error());
        List<String> lines = List.of(result.out().get(0).split("\n"));
        assertEquals(List.of("Energy 10 of 1000 (1%)", "  LOW POWER"), lines.subList(0, 2));
        assertTrue(lines.contains("At nowhere in the world"), lines.toString());
        assertTrue(lines.contains("Cloud none"), lines.toString());
        assertTrue(lines.contains("Mass 14.0 of 12.0 OVERLOADED"), lines.toString());
    }

    @Test
    void statusSaysWhenThereIsNoCortexAndWhenNoBodyHoldsTheComputer() throws IOException {
        assertEquals(List.of("ERR: No Cortex found. Fit a Cortex to this pocket computer."), run("", "status").out());
        LuaRun.Result unheld = run(CORTEX + "__cortex.held = false\n", "status");
        assertNull(unheld.error());
        assertEquals(List.of("ERR: status: no body holds this computer."), unheld.out(), "it asks isHeld first and reads nothing else");
    }

    /**
     * A Helm that gives what the real one gives a ship in the deep, as the stand-in for {@code peripheral.find("void_reclaimer:helm")}: the ship
     * Wayfarer, flying, with a black hole that pulls it 350 blocks off. A test overrides one reading after it.
     */
    private static final String HERE_HELM = """
            __here = {
              onShip = true,
              docked = false,
              isOnShip = function() return __here.onShip end,
              isDocked = function() return __here.docked end,
              getVesselName = function() return "Wayfarer" end,
              getDockedTo = function() return nil end,
              getPosition = function() return { x = 1200.25, y = 80.0, z = -30.25 } end,
              getAttitude = function() return { pitch = 12.4, roll = 0.0, heading = 271.6 } end,
              getVelocity = function() return { surge = 3.0, sway = 0.0, heave = 4.0, speed = 5.0 } end,
              getBlackHoles = function() return {
                { x = 900.0, y = 80.0, z = 100.0, kind = "void_reclaimer:stellar", edge = 8.0, reach = 400.0, distance = 350.2 },
                { x = -5000.0, y = 80.0, z = 0.0, kind = "void_reclaimer:stellar", edge = 8.0, reach = 400.0, distance = 6200.0 } } end,
            }
            __devices["void_reclaimer:helm"] = __here
            """;

    @Test
    void hereTellsOfTheShipAHelmIsOnTheNearestBlackHoleAndWhetherItPullsHere() throws IOException {
        LuaRun.Result result = run(HERE_HELM, "here");
        assertNull(result.error());
        assertEquals(List.of(String.join("\n",
                "Vessel Wayfarer",
                "At 1200 80 -30",
                "Heading 272, nose +12 from level",
                "Speed 5.0 blocks a second",
                "Black hole stellar, 350 blocks away, it pulls here")), result.out());
    }

    @Test
    void hereSaysDockedAndTheStationAndABlackHoleOutOfReachOrNotFound() throws IOException {
        LuaRun.Result docked = run(HERE_HELM + """
                __here.docked = true
                __here.getDockedTo = function() return "Dry Dock" end
                __here.getBlackHoles = function() return { { kind = "void_reclaimer:stellar", edge = 8.0, reach = 400.0, distance = 6200.0 } } end
                """, "here");
        assertNull(docked.error());
        List<String> lines = List.of(docked.out().get(0).split("\n"));
        assertEquals("Vessel Wayfarer, docked to Dry Dock", lines.get(0));
        assertEquals("Black hole stellar, 6200 blocks away", lines.get(lines.size() - 1), "out of its reach it does not pull here");
        LuaRun.Result unnamed = run(HERE_HELM + """
                __here.docked = true
                __here.getVesselName = function() return nil end
                __here.getBlackHoles = function() return {} end
                """, "here");
        List<String> lines2 = List.of(unnamed.out().get(0).split("\n"));
        assertEquals("Vessel with no name, docked", lines2.get(0), "no name and no station named");
        assertEquals("Black hole none found", lines2.get(lines2.size() - 1));
    }

    @Test
    void hereHasNothingToSayOfAShipForAHelmOnNoneAndNoPlaceInAPlotWithNoShip() throws IOException {
        LuaRun.Result result = run(HERE_HELM + """
                __here.onShip = false
                __here.getPosition = function() return nil end
                __here.getBlackHoles = function() return {} end
                """, "here");
        assertNull(result.error());
        assertEquals(List.of(String.join("\n", "Helm on no ship", "At nowhere in the world", "Black hole none found")), result.out());
    }

    @Test
    void hereReadsAPocketComputersCortexForThePlaceAndTheCloud() throws IOException {
        LuaRun.Result result = run(CORTEX, "here");
        assertNull(result.error());
        assertEquals(List.of(String.join("\n", "At 524608 80 -3", "Cloud ice, 62% thick")), result.out());
        LuaRun.Result clear = run(CORTEX + """
                __cortex.getCloud = function() return { inside = false, density = 0.0 } end
                __cortex.getPosition = function() return nil end
                """, "here");
        assertEquals(List.of(String.join("\n", "At nowhere in the world", "Cloud none")), clear.out());
    }

    @Test
    void hereWithAHelmAndACortexTellsOfTheShipAndAddsTheCloud() throws IOException {
        LuaRun.Result result = run(HERE_HELM + CORTEX, "here");
        assertNull(result.error());
        List<String> lines = List.of(result.out().get(0).split("\n"));
        assertEquals("Vessel Wayfarer", lines.get(0));
        assertEquals("At 1200 80 -30", lines.get(1), "the place is the Helm's, the ship's, and not the Cortex's");
        assertEquals("Cloud ice, 62% thick", lines.get(lines.size() - 1));
    }

    @Test
    void hereSaysWhenThereIsNoHelmOrCortexAndLeavesAnUnheldCortexAlone() throws IOException {
        String none = "ERR: No Helm or Cortex found. Put this computer beside a Helm, or fit a Cortex to a pocket computer a body holds.";
        assertEquals(List.of(none), run("", "here").out());
        LuaRun.Result unheld = run(CORTEX + "__cortex.held = false\n", "here");
        assertNull(unheld.error());
        assertEquals(List.of(none), unheld.out(), "a Cortex no body holds reads nothing");
        LuaRun.Result helmOnly = run(HERE_HELM + CORTEX + "__cortex.held = false\n", "here");
        assertTrue(helmOnly.out().get(0).startsWith("Vessel Wayfarer"), helmOnly.out().toString());
        assertTrue(!helmOnly.out().get(0).contains("Cloud"), "an unheld Cortex adds no cloud: " + helmOnly.out());
    }

    /** Doors of the three kinds {@code shelter} shuts, one shut already and one held open by redstone, a chest it must leave alone, and a Sky Sensor; each call is noted in the output. */
    private static final String SHELTER = """
            local function door(name, open, held)
              local d = { open_ = open }
              function d.isOpen() return d.open_ end
              function d.close() if not d.open_ or held then return false end d.open_ = false __out[#__out + 1] = "door " .. name .. " shut" return true end
              function d.open() if d.open_ or held then return false end d.open_ = true __out[#__out + 1] = "door " .. name .. " open" return true end
              return d
            end
            local doors = { a = door("a", true), b = door("b", false), c = door("c", true, true), d = door("d", true) }
            local types = { a = "void_reclaimer:hull_door", b = "void_reclaimer:sliding_hatch", c = "void_reclaimer:iris_hatch", d = "void_reclaimer:hull_door", chest = "minecraft:chest" }
            __weather = { state = "calm" }
            __devices["void_reclaimer:sky_sensor"] = {
              listen = function() __out[#__out + 1] = "sky listen" end,
              stopListening = function() __out[#__out + 1] = "sky stopListening" end,
              getWeather = function() return __weather end,
            }
            peripheral.getNames = function() return { "a", "b", "c", "d", "chest" } end
            peripheral.getType = function(name) return types[name] end
            peripheral.wrap = function(name) return doors[name] end
            """;

    private static LuaRun.Result shelter(String setup, String... args) throws IOException {
        return LuaRun.run(PERIPHERALS + EVENTS + SHELTER + setup, "shelter.lua", Files.readString(ROOT.resolve(SHELTER_FILE)), args);
    }

    @Test
    void shelterShutsTheDoorsItCanForAWarningAndOpensOnlyThoseOnceTheWeatherEnds() throws IOException {
        LuaRun.Result result = shelter("""
                __events = {
                  { "vr_weather_warning", "sky", "void_reclaimer:ion_storm" },
                  { "vr_weather_started", "sky", "void_reclaimer:ion_storm" },
                  { "vr_weather_ended", "sky", "void_reclaimer:ion_storm" },
                  { "vr_weather_warning", "sky", "void_reclaimer:toxic_air" },
                  { "vr_weather_ended", "sky", "void_reclaimer:toxic_air" },
                }
                """);
        assertNull(result.error(), "Ctrl+T ends it quietly");
        assertEquals(List.of(
                "sky listen",
                "Watching the sky. Hold Ctrl+T to stop.",
                "door a shut", "door d shut", "Sheltering: 2 doors shut",
                "door a open", "door d open", "Clear: 2 doors open",
                "door a shut", "door d shut", "Sheltering: 2 doors shut",
                "door a open", "door d open", "Clear: 2 doors open",
                "sky stopListening"), result.out(), "the shut hatch and the door held open by redstone are never touched");
    }

    @Test
    void shelterWithNamedWeatherIgnoresTheOthersAndTakesTheNameWithOrWithoutItsNamespace() throws IOException {
        LuaRun.Result result = shelter("""
                __events = {
                  { "vr_weather_warning", "sky", "void_reclaimer:toxic_air" },
                  { "vr_weather_warning", "sky", "void_reclaimer:ion_storm" },
                  { "vr_weather_ended", "sky", "void_reclaimer:toxic_air" },
                  { "vr_weather_ended", "sky", "void_reclaimer:ion_storm" },
                }
                """, "ion_storm");
        assertNull(result.error());
        assertEquals(List.of(
                "sky listen",
                "Watching the sky. Hold Ctrl+T to stop.",
                "door a shut", "door d shut", "Sheltering: 2 doors shut",
                "door a open", "door d open", "Clear: 2 doors open",
                "sky stopListening"), result.out());
        LuaRun.Result full = shelter("""
                __events = { { "vr_weather_warning", "sky", "void_reclaimer:toxic_air" } }
                """, "void_reclaimer:toxic_air");
        assertEquals("Sheltering: 2 doors shut", full.out().get(4), "the full id works too");
    }

    @Test
    void shelterSaysOneDoorInTheSingularAndNoneInThePlural() throws IOException {
        LuaRun.Result one = shelter("""
                peripheral.getNames = function() return { "a", "chest" } end
                __events = {
                  { "vr_weather_warning", "sky", "void_reclaimer:ion_storm" },
                  { "vr_weather_ended", "sky", "void_reclaimer:ion_storm" },
                }
                """);
        assertNull(one.error());
        assertEquals(List.of("sky listen", "Watching the sky. Hold Ctrl+T to stop.", "door a shut", "Sheltering: 1 door shut",
                "door a open", "Clear: 1 door open", "sky stopListening"), one.out());
        LuaRun.Result none = shelter("""
                peripheral.getNames = function() return { "chest" } end
                __events = {
                  { "vr_weather_warning", "sky", "void_reclaimer:ion_storm" },
                  { "vr_weather_ended", "sky", "void_reclaimer:ion_storm" },
                }
                """);
        assertNull(none.error());
        assertEquals(List.of("sky listen", "Watching the sky. Hold Ctrl+T to stop.", "Sheltering: 0 doors shut", "Clear: 0 doors open", "sky stopListening"), none.out());
    }

    @Test
    void shelterShutsAtOnceWhenTheWeatherIsAlreadyOnAndSaysSoWhenThereIsNoSkySensor() throws IOException {
        LuaRun.Result midStorm = shelter("""
                __weather = { state = "active", id = "void_reclaimer:ion_storm" }
                """);
        assertNull(midStorm.error());
        assertEquals(List.of("sky listen", "Watching the sky. Hold Ctrl+T to stop.", "door a shut", "door d shut", "Sheltering: 2 doors shut", "sky stopListening"), midStorm.out());

        LuaRun.Result none = shelter("""
                __devices["void_reclaimer:sky_sensor"] = nil
                """);
        assertNull(none.error());
        assertEquals(List.of("ERR: shelter: no Sky Sensor on this network"), none.out());
    }

    /**
     * A Holo Projector that notes each board written in the output, two energy stores, two Charging Pads that reach three drones between them (one is in
     * reach of both) and a Sky Sensor with a weather table to change; the {@code sleep} stand-in notes itself, then runs the next scripted step, and
     * with none left is Ctrl+T. A test removes what it does not want from {@code __stores}, {@code __pads} and {@code __sky}.
     */
    private static final String SQUARE = """
            __stores = { { energy = 20000, capacity = 50000 }, { energy = 5000, capacity = 10000 } }
            __drones = {
              a = { id = "a1", status = "working" }, b = { id = "b2", status = "idle" }, c = { id = "c3", status = "working" },
            }
            __reach = { { "a", "b" }, { "b", "c" } }
            __weather = { state = "calm", id = "void_reclaimer:solar_storm", secondsLeft = 0 }
            __sky = { getWeather = function() return __weather end }
            __board = { setLines = function(lines) __out[#__out + 1] = "board: " .. table.concat(lines, " | ") end }
            peripheral.find = function(kind)
              if kind == "void_reclaimer:holo_projector" then return __board end
              if kind == "void_reclaimer:sky_sensor" then return __sky end
              if kind == "energy_storage" then
                local wrapped = {}
                for i, store in ipairs(__stores) do
                  wrapped[i] = { getEnergy = function() return store.energy end, getEnergyCapacity = function() return store.capacity end }
                end
                return unpack(wrapped)
              end
              if kind == "void_reclaimer:charging_pad" then
                local pads = {}
                for i, keys in ipairs(__reach) do
                  pads[i] = { getDrones = function()
                    local list = {}
                    for _, key in ipairs(keys) do list[#list + 1] = __drones[key] end
                    return list
                  end }
                end
                return unpack(pads)
              end
            end
            __steps = {}
            function sleep(seconds)
              __out[#__out + 1] = "sleep " .. seconds
              local step = table.remove(__steps, 1)
              if not step then error("Terminated", 0) end
              step()
            end
            """;

    private static LuaRun.Result square(String setup, String... args) throws IOException {
        return LuaRun.run(PERIPHERALS + SQUARE + setup, "square.lua", Files.readString(ROOT.resolve(SQUARE_FILE)), args);
    }

    @Test
    void squareWritesTheBoardAndWritesAgainOnlyWhenANumberChanges() throws IOException {
        LuaRun.Result result = square("""
                __steps = {
                  function() end,
                  function() __stores[1].energy = 19620 end,
                  function() __weather.state = "warning"; __weather.secondsLeft = 90 end,
                  function() __weather.state = "active"; __weather.secondsLeft = 45 end,
                }
                """);
        assertTrue(result.error() != null && result.error().startsWith("Terminated"), "it never ends but by Ctrl+T, which CC raises as Terminated: " + result.error());
        assertEquals(List.of(
                "Writing the board every 5 seconds. Hold Ctrl+T to stop.",
                "board: THE SQUARE | Power  25,000 of 60,000 FE | Drones 3 in reach, 2 working | Sky    calm",
                "sleep 5",
                "sleep 5",
                "board: THE SQUARE | Power  24,620 of 60,000 FE | Drones 3 in reach, 2 working | Sky    calm",
                "sleep 5",
                "board: THE SQUARE | Power  24,620 of 60,000 FE | Drones 3 in reach, 2 working | Sky    solar storm warning, 1 minute left",
                "sleep 5",
                "board: THE SQUARE | Power  24,620 of 60,000 FE | Drones 3 in reach, 2 working | Sky    solar storm active, 45 seconds left",
                "sleep 5"), result.out(), "a drone two pads reach is counted once, and a tick that changes nothing writes nothing");
    }

    @Test
    void squareLeavesOffWhatItDoesNotFindAndSaysWhenThereIsNothingToCount() throws IOException {
        LuaRun.Result power = square("__reach = {}; __sky = nil");
        assertEquals("board: THE SQUARE | Power  25,000 of 60,000 FE", power.out().get(1));
        LuaRun.Result drones = square("__stores = {}; __sky = nil");
        assertEquals("board: THE SQUARE | Drones 3 in reach, 2 working", drones.out().get(1));
        LuaRun.Result sky = square("__stores = {}; __reach = {}");
        assertEquals("board: THE SQUARE | Sky    calm", sky.out().get(1));
        LuaRun.Result nothing = square("__stores = {}; __reach = {}; __sky = nil");
        assertEquals("board: THE SQUARE | Nothing here to count.", nothing.out().get(1));
    }

    @Test
    void squareWritesEveryFiveSecondsOrTheNumberOfSecondsItIsGiven() throws IOException {
        assertEquals(List.of("Writing the board every 5 seconds. Hold Ctrl+T to stop.", "board: THE SQUARE | Power  25,000 of 60,000 FE | Drones 3 in reach, 2 working | Sky    calm", "sleep 5"), square("").out());
        assertEquals("sleep 30", square("", "30").out().get(2));
        assertEquals("sleep 1", square("", "0").out().get(2), "a nonsense interval is held to a second");
        assertEquals("Writing the board every 1 second. Hold Ctrl+T to stop.", square("", "0").out().get(0));
    }

    @Test
    void squareSaysSoWhenThereIsNoHoloProjector() throws IOException {
        LuaRun.Result result = square("__board = nil");
        assertNull(result.error());
        assertEquals(List.of("ERR: square: no Holo Projector on this network"), result.out());
    }

    /** Two energy stores, whose contents the {@code sleep} stand-in moves by a scripted step each time the program sleeps; an empty script is Ctrl+T. */
    private static final String ADVISORY = """
            local stores = { { energy = 20000, capacity = 50000 }, { energy = 5000, capacity = 10000 } }
            local function wrap(store) return { getEnergy = function() return store.energy end, getEnergyCapacity = function() return store.capacity end } end
            peripheral.find = function(kind)
              if kind == "energy_storage" and #stores > 0 then
                local wrapped = {}
                for i, store in ipairs(stores) do wrapped[i] = wrap(store) end
                return unpack(wrapped)
              end
            end
            __slept = {}
            __steps = {}
            function sleep(seconds)
              __slept[#__slept + 1] = seconds
              local step = table.remove(__steps, 1)
              if not step then error("Terminated", 0) end
              stores[1].energy = math.max(0, stores[1].energy + step[1])
              if stores[2] then stores[2].energy = math.max(0, stores[2].energy + step[2]) end
            end
            function __noStores() stores = {} end
            """;

    private static LuaRun.Result advisory(String setup, String... args) throws IOException {
        return LuaRun.run(PERIPHERALS + ADVISORY + setup, "advisory.lua", Files.readString(ROOT.resolve(ADVISORY_FILE)), args);
    }

    @Test
    void advisorySaysHowLongTheStoresLastWhileTheyFallAndKeepsSayingIt() throws IOException {
        LuaRun.Result result = advisory("""
                __steps = { { -380, 0 }, { 0, 0 }, { 150, 0 }, { -20000, -4500 } }
                """);
        assertTrue(result.error() != null && result.error().startsWith("Terminated"), "it never ends but by Ctrl+T, which CC raises as Terminated: " + result.error());
        assertEquals(List.of(
                "Counting 2 stores. Hold Ctrl+T to stop.",
                "25,000 of 60,000 FE.",
                "24,620 of 60,000 FE, falling 38 a second. Empty in 10 minutes 47 seconds.",
                "24,620 of 60,000 FE, steady.",
                "24,770 of 60,000 FE, rising 15 a second.",
                "500 of 60,000 FE, falling 2,427 a second. Empty in less than a second."), result.out());
    }

    @Test
    void advisoryMeasuresEveryTenSecondsOrTheNumberOfSecondsItIsGiven() throws IOException {
        // 1,000 FE lost over the interval: a rate of 100 a second over 10 seconds, a third of that over 30
        assertEquals("24,000 of 60,000 FE, falling 100 a second. Empty in 4 minutes 0 seconds.", advisory("__steps = { { -1000, 0 } }").out().get(2));
        assertEquals("24,000 of 60,000 FE, falling 33 a second. Empty in 12 minutes 0 seconds.", advisory("__steps = { { -1000, 0 } }", "30").out().get(2));
        assertEquals("24,000 of 60,000 FE, falling 1,000 a second. Empty in 24 seconds.", advisory("__steps = { { -1000, 0 } }", "1").out().get(2), "a nonsense interval is held to a second");
        assertEquals("24,000 of 60,000 FE, falling 1,000 a second. Empty in 24 seconds.", advisory("__steps = { { -1000, 0 } }", "0").out().get(2));
    }

    @Test
    void advisoryNamesWhatIsMissing() throws IOException {
        LuaRun.Result result = advisory("__noStores()");
        assertNull(result.error());
        assertEquals(List.of("ERR: advisory: no energy storage on this network"), result.out());
    }
    /**
     * A turtle in a tunnel: block {@code i} ahead of where it started is rock where {@code __rock[i]} is true (thirty of them), {@code __hard[i]} makes a
     * block one a drill cannot break, {@code __fuel} is its fuel, {@code __digCost} what a block dug burns, and the bag takes {@code __space}
     * mined blocks before its last slot is in use. {@code __at} is how far in it is.
     */
    private static final String TURTLE = """
            __rock, __hard = {}, {}
            for i = 1, 30 do __rock[i] = true end
            __at, __fuel, __mined, __space, __digCost = 0, 100, 0, 100, 0
            turtle = {
              getFuelLevel = function() return __fuel end,
              getItemCount = function(slot) if slot == 16 and __mined >= __space then return 1 end return 0 end,
              detect = function() return __rock[__at + 1] == true end,
              dig = function()
                if not __rock[__at + 1] then return false, "Nothing to dig here" end
                if __hard[__at + 1] then return false, "Unbreakable block detected" end
                if __fuel < __digCost then return false, "Out of fuel" end
                __fuel = __fuel - __digCost
                __rock[__at + 1] = false
                __mined = __mined + 1
                return true
              end,
              forward = function()
                if __rock[__at + 1] or __fuel < 1 then return false end
                __at = __at + 1
                __fuel = __fuel - 1
                return true
              end,
              back = function()
                if __at < 1 or __fuel < 1 then return false end
                __at = __at - 1
                __fuel = __fuel - 1
                return true
              end,
            }
            """;

    private static LuaRun.Result lastBurn(String setup, String... args) throws IOException {
        return LuaRun.run(TURTLE + setup, "last-burn.lua", Files.readString(ROOT.resolve(LAST_BURN_FILE)), args);
    }

    @Test
    void lastBurnDigsInAsFarAsAskedAndComesBackToTheStartWithTheFuelItHasLeft() throws IOException {
        assertEquals(List.of("Went in 5 blocks, as far as asked.", "Back where it started, with 90 of fuel left."), lastBurn("", "5").out());
        assertEquals(List.of("Went in 16 blocks, as far as asked.", "Back where it started, with 68 of fuel left."), lastBurn("").out(), "16 blocks is the depth when none is given");
        assertEquals(List.of("Went in 1 block, as far as asked.", "Back where it started, with 98 of fuel left."), lastBurn("", "0").out(), "a nonsense depth is held to a block");
        assertEquals(List.of("Went in 16 blocks, as far as asked.", "Back where it started, with 68 of fuel left."), lastBurn("", "abc").out());
    }

    @Test
    void lastBurnKeepsTheFuelToGetOutAndTurnsRoundWhenThatIsAllItHas() throws IOException {
        // fuel 7: three steps in leave 4, and a fourth would leave 3 for four steps out
        assertEquals(List.of("Went in 3 blocks and turned round: fuel for the way out was all that was left.", "Back where it started, with 1 of fuel left."),
                lastBurn("__fuel = 7", "20").out());
        assertEquals(List.of("Went in 0 blocks and turned round: fuel for the way out was all that was left.", "Back where it started, with 1 of fuel left."),
                lastBurn("__fuel = 1", "20").out(), "with one fuel it does not go in at all");
        assertEquals(List.of("Went in 0 blocks and turned round: fuel for the way out was all that was left.", "Back where it started, with 1 of fuel left."),
                lastBurn("__fuel = 1; __rock[1] = false", "20").out(), "with one fuel it does not step into a gap either: no rock ahead means no dig to stop it, only the first check");
        assertEquals(List.of("Went in 3 blocks, as far as asked.", "Back where it started."),
                lastBurn("turtle.getFuelLevel = function() return \"unlimited\" end", "3").out(), "a turtle that needs no fuel says nothing of it");
    }

    @Test
    void lastBurnCountsWhatTheDrillBurnsAndStillGetsOut() throws IOException {
        // fuel 8, a block dug costs 1: two blocks in leave 4, and a third would leave 2 for three steps out
        assertEquals(List.of("Went in 2 blocks and turned round: fuel for the way out was all that was left.", "Back where it started, with 2 of fuel left."),
                lastBurn("__fuel = 8; __digCost = 1", "20").out());
        assertEquals(List.of("Went in 5 blocks, as far as asked.", "Back where it started, with 85 of fuel left."),
                lastBurn("__digCost = 1", "5").out(), "each block dug costs 1 on top of the step in and the step out");
        assertEquals(List.of("Went in 0 blocks and turned round: fuel for the way out was all that was left.", "Back where it started, with 3 of fuel left."),
                lastBurn("__fuel = 3; __digCost = 5", "20").out(), "a drill out of fuel at the first block is a turn round for fuel");
        assertEquals(List.of("Went in 0 blocks and turned round: fuel for the way out was all that was left.", "Back where it started, with 1 of fuel left."),
                lastBurn("__fuel = 3; __digCost = 2", "20").out(), "the first block's dig, dearer than it knew, leaves too little to step in");
    }

    @Test
    void lastBurnTurnsRoundWhenTheBagIsFullOrTheRockWillNotBreakAndSpendsNoDigOnAGap() throws IOException {
        assertEquals(List.of("Went in 3 blocks and turned round: its last slot is taken.", "Back where it started, with 94 of fuel left."),
                lastBurn("__space = 3").out());
        assertEquals(List.of("Went in 4 blocks and turned round: its last slot is taken.", "Back where it started, with 92 of fuel left."),
                lastBurn("__space = 3; __rock[2] = false").out(), "a gap in the rock costs no block of the bag");
        assertEquals(List.of("Went in 3 blocks and turned round: something it cannot break is in the way.", "Back where it started, with 94 of fuel left."),
                lastBurn("__hard[4] = true").out());
    }

    @Test
    void lastBurnSaysSoWhenItIsNotATurtleOrCannotGetBack() throws IOException {
        LuaRun.Result notATurtle = lastBurn("turtle = nil");
        assertNull(notATurtle.error());
        assertEquals(List.of("ERR: last-burn: this is not a turtle"), notATurtle.out());
        assertEquals(List.of("Went in 3 blocks, as far as asked.", "ERR: last-burn: stopped 3 blocks from the start"),
                lastBurn("turtle.back = function() return false end", "3").out());
    }

    /**
     * Two Relays (one lit and shielded, one dark) and a chest, each call that changes something noted in the output; and two Uplink Seats
     * ({@code __seats}, which a test changes through an event's {@code act}) that a test lists in {@code peripheral.getNames} when it wants them.
     *
     * <p>A seat's calls, and a Relay's reads of itself (not its {@code listen}), are calls into the game, answered on its next tick, as on a real computer, where an event that comes meanwhile is lost to a
     * program that waits for the answer in its own thread (2026-11-19, the real-computer test of two Relays that change in one tick). The stand-in
     * has a queue of events, {@code parallel.waitForAny} that gives each thread only the events its filter asks for, as CC's does, and
     * {@code os.queueEvent}. The events in {@code __events} come one tick each; an entry with {@code same = true} comes in the tick of the one before.
     * A seat call made in a parallel thread waits behind the events already queued, which the other threads hear; one made outside of one
     * loses them.
     */
    private static final String ROLL_CALL = """
            local queue, inside = {}, false
            local pullOutside = os.pullEvent
            os.queueEvent = function(...) queue[#queue + 1] = { ... } end
            local function nextEvent()
              if #queue == 0 then
                local event = table.remove(__events, 1)
                if not event then return { "terminate" } end
                queue[1] = event
                while __events[1] and __events[1].same do queue[#queue + 1] = table.remove(__events, 1) end
              end
              -- An event may carry an act: something that changes in the world as it arrives.
              local event = table.remove(queue, 1)
              if event.act then event.act() end
              return event
            end
            os.pullEvent = function(filter)
              if not inside then
                local event = nextEvent()
                if event[1] == "terminate" then error("Terminated", 0) end
                return unpack(event)
              end
              local event = { coroutine.yield(filter) }
              if event[1] == "terminate" then error("Terminated", 0) end
              return unpack(event)
            end
            parallel = {
              waitForAny = function(...)
                local routines, filters = {}, {}
                for i, f in ipairs({ ... }) do routines[i] = coroutine.create(f) end
                inside = true
                local event = {}
                while true do
                  for i, routine in ipairs(routines) do
                    if filters[i] == nil or filters[i] == event[1] or event[1] == "terminate" then
                      local ok, param = coroutine.resume(routine, unpack(event))
                      if not ok then inside = false; error(param, 0) end
                      if coroutine.status(routine) == "dead" then inside = false; return i end
                      filters[i] = param
                    end
                  end
                  event = nextEvent()
                end
              end,
            }
            local function game(call)
              return function(...)
                if inside then
                  queue[#queue + 1] = { "task_complete" }
                  coroutine.yield("task_complete")
                else
                  queue = {}
                end
                return call(...)
              end
            end
            local function relay(name, id, on, range, shielded, energy)
              local r = {}
              r.isOnline = game(function() return on end)
              r.getRelayId = game(function() return id end)
              r.getRange = game(function() return range end)
              r.isShielded = game(function() return shielded end)
              r.getEnergy = game(function() return energy end)
              r.getEnergyCapacity = game(function() return 10000 end)
              function r.listen() __out[#__out + 1] = "listen " .. name end
              function r.stopListening() __out[#__out + 1] = "stop " .. name end
              return r
            end
            __seats = {
              seat_a = { id = "cccccccc-3333", who = "", range = 512.4, shielded = true },
              seat_b = { id = "dddddddd-4444", who = "Ana", range = 128, shielded = false },
            }
            local function seat(name)
              local s = __seats[name]
              local o = {}
              o.getSeatId = game(function() return s.id end)
              o.isOccupied = game(function() return s.who ~= "" end)
              o.getOccupant = game(function() return s.who end)
              o.getRange = game(function() return s.range end)
              o.isShielded = game(function() return s.shielded end)
              return o
            end
            local devices = {
              relay_b = relay("relay_b", "bbbbbbbb-1111", false, 0, false, 0),
              relay_a = relay("relay_a", "aaaaaaaa-2222", true, 512.4, true, 4000),
              seat_a = seat("seat_a"),
              seat_b = seat("seat_b"),
              chest_1 = {},
            }
            local types = {
              relay_a = "void_reclaimer:relay", relay_b = "void_reclaimer:relay", chest_1 = "minecraft:chest",
              seat_a = "void_reclaimer:uplink_seat", seat_b = "void_reclaimer:uplink_seat",
            }
            peripheral.getNames = function() return { "relay_b", "chest_1", "relay_a" } end
            peripheral.getType = function(name) return types[name] end
            peripheral.hasType = function(name, kind) return types[name] == kind end
            peripheral.wrap = function(name) return devices[name] end
            """;

    private static LuaRun.Result rollCall(String setup) throws IOException {
        return LuaRun.run(PERIPHERALS + EVENTS + ROLL_CALL + setup, "roll-call.lua", Files.readString(ROOT.resolve(ROLL_CALL_FILE)));
    }

    @Test
    void rollCallCallsTheRollThenFollowsEachRelayGoingDarkAndComingBack() throws IOException {
        LuaRun.Result result = rollCall("""
                __events = {
                  { "vr_relay_online", "relay_b" },
                  { "vr_relay_offline", "relay_a", "unpowered" },
                  { "vr_relay_offline", "relay_a", "unpowered" },
                  { "key", "x" },
                  { "vr_relay_online", "chest_1" },
                }
                """);
        assertNull(result.error(), "Ctrl+T ends it quietly");
        assertEquals(List.of(
                "Roll call: 2 relays.",
                "relay_a (aaaaaaaa): lit, reaches 512 blocks, shielded, 4000 of 10000 FE",
                "relay_b (bbbbbbbb): dark, unshielded, 0 of 10000 FE",
                "1 of 2 answer.",
                "listen relay_a", "listen relay_b",
                "Listening. Hold Ctrl+T to stop.",
                "relay_b answers again. 2 of 2 answer.",
                "relay_a went dark (unpowered). 1 of 2 answer.",
                "stop relay_a", "stop relay_b"), result.out(), "a second offline event for a dark relay, another event and a chest are all ignored");
    }

    @Test
    void rollCallSaysUnshieldedOutrightForALitRelayToo() throws IOException {
        LuaRun.Result result = rollCall("""
                devices.relay_a = relay("relay_a", "aaaaaaaa-2222", true, 64, false, 10000)
                """);
        assertNull(result.error());
        assertEquals("relay_a (aaaaaaaa): lit, reaches 64 blocks, unshielded, 10000 of 10000 FE", result.out().get(1));
        assertEquals("relay_b (bbbbbbbb): dark, unshielded, 0 of 10000 FE", result.out().get(2));
    }

    @Test
    void rollCallAlsoCallsEachSeatAndSaysAgainOnlyTheOnesThatChangedWhenARelayChanges() throws IOException {
        LuaRun.Result result = rollCall("""
                peripheral.getNames = function() return { "seat_b", "relay_b", "seat_a", "relay_a", "chest_1" } end
                __events = {
                  { "vr_relay_offline", "relay_a", "unpowered", act = function() __seats.seat_a.range = 0 end },
                  { "vr_relay_online", "relay_b", act = function() __seats.seat_b.who = "" end },
                  { "key", "x", act = function() __seats.seat_a.who = "Bo" end },
                  { "vr_relay_online", "relay_b" },
                  { "vr_relay_offline", "relay_b", "out of fuel" },
                }
                """);
        assertNull(result.error(), "Ctrl+T ends it quietly");
        assertEquals(List.of(
                "Roll call: 2 relays.",
                "relay_a (aaaaaaaa): lit, reaches 512 blocks, shielded, 4000 of 10000 FE",
                "relay_b (bbbbbbbb): dark, unshielded, 0 of 10000 FE",
                "1 of 2 answer.",
                "2 Uplink Seats on the network:",
                "seat_a (cccccccc): free, reaches 512 blocks, shielded",
                "seat_b (dddddddd): linked to Ana, reaches 128 blocks, unshielded",
                "listen relay_a", "listen relay_b",
                "Listening. Hold Ctrl+T to stop.",
                "relay_a went dark (unpowered). 0 of 2 answer.",
                "seat_a (cccccccc): free, reaches 0 blocks, shielded",
                "relay_b answers again. 1 of 2 answer.",
                "seat_b (dddddddd): free, reaches 128 blocks, unshielded",
                "relay_b went dark (out of fuel). 0 of 2 answer.",
                "seat_a (cccccccc): linked to Bo, reaches 0 blocks, shielded",
                "stop relay_a", "stop relay_b"), result.out(),
                "a seat is called once, said again only when a relay's change finds it changed, and a change nobody saw is said at the next one");
    }

    @Test
    void rollCallHearsTwoRelaysThatChangeInOneTickThoughItCallsASeatForEach() throws IOException {
        LuaRun.Result result = rollCall("""
                peripheral.getNames = function() return { "seat_a", "relay_b", "relay_a" } end
                __events = {
                  { "vr_relay_offline", "relay_a", "unpowered" },
                  { "vr_relay_online", "relay_b", same = true },
                  { "vr_relay_offline", "relay_b", "out of fuel" },
                  { "vr_relay_online", "relay_a", same = true },
                }
                """);
        assertNull(result.error(), "Ctrl+T ends it quietly");
        assertEquals(List.of(
                "Roll call: 2 relays.",
                "relay_a (aaaaaaaa): lit, reaches 512 blocks, shielded, 4000 of 10000 FE",
                "relay_b (bbbbbbbb): dark, unshielded, 0 of 10000 FE",
                "1 of 2 answer.",
                "1 Uplink Seat on the network:",
                "seat_a (cccccccc): free, reaches 512 blocks, shielded",
                "listen relay_a", "listen relay_b",
                "Listening. Hold Ctrl+T to stop.",
                "relay_a went dark (unpowered). 0 of 2 answer.",
                "relay_b answers again. 1 of 2 answer.",
                "relay_b went dark (out of fuel). 0 of 2 answer.",
                "relay_a answers again. 1 of 2 answer.",
                "stop relay_a", "stop relay_b"), result.out(),
                "the second event of a tick is not lost to the call a seat's answer waits for after the first");
    }

    @Test
    void rollCallNamesOneSeatInTheSingular() throws IOException {
        LuaRun.Result result = rollCall("""
                peripheral.getNames = function() return { "relay_a", "seat_b" } end
                """);
        assertNull(result.error());
        assertTrue(result.out().contains("1 Uplink Seat on the network:"), result.out().toString());
        assertTrue(result.out().contains("seat_b (dddddddd): linked to Ana, reaches 128 blocks, unshielded"), result.out().toString());
    }

    @Test
    void rollCallSaysSoWhenThereIsNoRelay() throws IOException {
        LuaRun.Result result = rollCall("""
                peripheral.getNames = function() return { "chest_1" } end
                """);
        assertNull(result.error());
        assertEquals(List.of("ERR: roll-call: no Relay on this network"), result.out());
    }

    /**
     * Four drones and two Charging Pads (the pads' reach is {@code __reach}, as keys of {@code __drones}: one drone is in reach of both). A pad hands
     * out a fresh copy of each table on every call, as the real one does. The {@code sleep} stand-in notes itself in the output, then runs the next
     * scripted step; with no step left it is Ctrl+T.
     */
    private static final String MANIFEST = """
            __drones = {
              a = { id = "aaaaaaaa-0001", battery = 0.8, status = "working", job = "ferry", carrying = true },
              b = { id = "bbbbbbbb-0002", battery = 0.3, status = "idle", job = "none", carrying = false },
              c = { id = "cccccccc-0003", battery = 0.9, status = "idle", job = "none", carrying = false },
              d = { id = "dddddddd-0004", battery = 1.0, status = "idle", job = "none", carrying = false },
            }
            __reach = { { "a", "b" }, { "b", "c" } }
            local function pad(i)
              return { getDrones = function()
                local list = {}
                for _, key in ipairs(__reach[i]) do
                  local copy = {}
                  for k, v in pairs(__drones[key]) do copy[k] = v end
                  list[#list + 1] = copy
                end
                return list
              end }
            end
            peripheral.find = function(kind)
              if kind ~= "void_reclaimer:charging_pad" then return end
              local pads = {}
              for i = 1, #__reach do pads[i] = pad(i) end
              return unpack(pads)
            end
            __steps = {}
            function sleep(seconds)
              __out[#__out + 1] = "sleep " .. seconds
              local step = table.remove(__steps, 1)
              if not step then error("Terminated", 0) end
              step()
            end
            """;

    private static LuaRun.Result manifest(String setup, String... args) throws IOException {
        return LuaRun.run(PERIPHERALS + MANIFEST + setup, "manifest.lua", Files.readString(ROOT.resolve(MANIFEST_FILE)), args);
    }

    @Test
    void manifestListsTheDronesOnceEachThenSaysWhatChangesAndHowManyAreLeft() throws IOException {
        LuaRun.Result result = manifest("""
                __steps = {
                  function() __drones.a.status = "blocked"; __drones.b.battery = 0.2 end,
                  function() __drones.a.status = "idle"; __drones.a.job = "none"; __drones.a.carrying = false; __reach[2] = { "b" } end,
                  function() end,
                  function() __reach = { { "a", "b", "d" }, { "b", "c" } } end,
                  function() __reach = { { "a", "d" }, { "c" } } end,
                }
                """);
        assertTrue(result.error() != null && result.error().startsWith("Terminated"), "it never ends but by Ctrl+T, which CC raises as Terminated: " + result.error());
        assertEquals(List.of(
                "Manifest: 3 drones in reach.",
                "aaaaaaaa   80%  working     ferry, carrying",
                "bbbbbbbb   30%  idle        no job",
                "cccccccc   90%  idle        no job",
                "Watching. Hold Ctrl+T to stop.",
                "sleep 10",
                "aaaaaaaa: blocked, ferry. Was working, ferry.",
                "bbbbbbbb: battery at 20%.",
                "sleep 10",
                "aaaaaaaa: idle, no job. Was blocked, ferry.",
                "cccccccc is out of reach. 2 drones in reach, down from 3.",
                "sleep 10",
                "sleep 10",
                "dddddddd is in reach: 100%, idle, no job.",
                "cccccccc is in reach: 90%, idle, no job.",
                "sleep 10",
                "bbbbbbbb is out of reach. 3 drones in reach, down from 4.",
                "sleep 10"), result.out(), "the drone two pads reach is listed once; a battery already low and a tick with nothing new say nothing");
    }

    @Test
    void manifestWatchesEveryTenSecondsOrTheNumberOfSecondsItIsGiven() throws IOException {
        assertEquals("sleep 10", manifest("").out().get(5));
        assertEquals("sleep 30", manifest("", "30").out().get(5));
        assertEquals("sleep 1", manifest("", "0").out().get(5), "a nonsense interval is held to a second");
    }

    @Test
    void manifestCountsFromNothingAndSaysDownFromTheMostItHasSeen() throws IOException {
        LuaRun.Result result = manifest("""
                __reach = { {}, {} }
                __steps = { function() __reach[1] = { "a" } end, function() __reach[1] = {} end }
                """);
        assertEquals(List.of(
                "Manifest: 0 drones in reach.",
                "Watching. Hold Ctrl+T to stop.",
                "sleep 10",
                "aaaaaaaa is in reach: 80%, working, ferry.",
                "sleep 10",
                "aaaaaaaa is out of reach. 0 drones in reach, down from 1.",
                "sleep 10"), result.out());
    }

    @Test
    void manifestSaysAJobChangedWhenTheStatusStaysTheSame() throws IOException {
        LuaRun.Result result = manifest("""
                __reach = { { "b" }, {} }
                __steps = { function() __drones.b.job = "mine" end, function() __drones.b.job = "none" end }
                """);
        assertEquals(List.of(
                "Manifest: 1 drone in reach.",
                "bbbbbbbb   30%  idle        no job",
                "Watching. Hold Ctrl+T to stop.",
                "sleep 10",
                "bbbbbbbb: idle, mine. Was idle, no job.",
                "sleep 10",
                "bbbbbbbb: idle, no job. Was idle, mine.",
                "sleep 10"), result.out(), "a job that changes alone, with the drone still idle, is told both ways");
    }

    @Test
    void manifestSaysSoWhenThereIsNoChargingPad() throws IOException {
        LuaRun.Result result = manifest("__reach = {}");
        assertNull(result.error());
        assertEquals(List.of("ERR: manifest: no Charging Pad on this network"), result.out());
    }

    /**
     * Six idle, charged drones, one Charging Pad (more pads are more entries of {@code __reach}, each the keys of the drones it reaches, the nearest
     * first), a plan file in {@code __files} and the CC {@code fs}, {@code shell} and {@code sleep} that reach it. A pad's {@code setFerry},
     * {@code setMine} and {@code setCollect} note themselves in the output ("pad1 setCollect aaaaaaaa 3 3 3"), then are refused with the message in
     * {@code __refuse} under the first place, or give the drone the job, as the real pad does. {@code __notYours[pad][drone]} makes that pad say the
     * drone is not its owner's.
     */
    private static final String ROTA = """
            __drones = {
              a = { id = "aaaaaaaa-0001", battery = 0.8, status = "idle", job = "none", carrying = false, yours = true, complete = false },
              b = { id = "bbbbbbbb-0002", battery = 0.9, status = "idle", job = "none", carrying = false, yours = true, complete = false },
              c = { id = "cccccccc-0003", battery = 1.0, status = "idle", job = "none", carrying = false, yours = true, complete = false },
              d = { id = "dddddddd-0004", battery = 0.6, status = "idle", job = "none", carrying = false, yours = true, complete = false },
              e = { id = "eeeeeeee-0005", battery = 0.7, status = "idle", job = "none", carrying = false, yours = true, complete = false },
              f = { id = "ffffffff-0006", battery = 0.95, status = "idle", job = "none", carrying = false, yours = true, complete = false },
            }
            __reach = { { "a", "b", "c" } }
            __notYours = {}
            __refuse = {}
            __files = { ["rota.txt"] = "" }
            local function copy(value)
              if type(value) ~= "table" then return value end
              local out = {}
              for k, v in pairs(value) do out[k] = copy(v) end
              return out
            end
            local function place(t, n) return { x = t[n], y = t[n + 1], z = t[n + 2] } end
            local function pad(i)
              local function order(name, job, links)
                return function(id, ...)
                  local at = { ... }
                  __out[#__out + 1] = "pad" .. i .. " " .. name .. " " .. id:sub(1, 8) .. " " .. table.concat(at, " ")
                  local refusal = __refuse[at[1] .. " " .. at[2] .. " " .. at[3]]
                  if refusal then error(refusal, 0) end
                  for _, drone in pairs(__drones) do
                    if drone.id == id then
                      drone.job = job
                      drone.source, drone.destination, drone.mine, drone.collect = nil, nil, nil, nil
                      links(drone, at)
                    end
                  end
                end
              end
              return {
                getDrones = function()
                  local list = {}
                  for _, key in ipairs(__reach[i]) do
                    local drone = copy(__drones[key])
                    if __notYours[i] and __notYours[i][key] then drone.yours = false end
                    list[#list + 1] = drone
                  end
                  return list
                end,
                setFerry = order("setFerry", "ferry", function(d, at) d.source = place(at, 1); d.destination = place(at, 4) end),
                setMine = order("setMine", "mine", function(d, at) d.mine = place(at, 1); d.destination = place(at, 4) end),
                setCollect = order("setCollect", "collect", function(d, at) d.collect = place(at, 1) end),
              }
            end
            peripheral.find = function(kind)
              if kind ~= "void_reclaimer:charging_pad" then return end
              local pads = {}
              for i = 1, #__reach do pads[i] = pad(i) end
              return unpack(pads)
            end
            shell = { resolve = function(path) return "/" .. path end }
            fs = {
              exists = function(path) return __files[path:sub(2)] ~= nil end,
              open = function(path)
                local text = __files[path:sub(2)]
                return { readAll = function() return text end, close = function() end }
              end,
            }
            __steps = {}
            function sleep(seconds)
              __out[#__out + 1] = "sleep " .. seconds
              local step = table.remove(__steps, 1)
              if not step then error("Terminated", 0) end
              step()
            end
            """;

    private static LuaRun.Result rota(String setup, String... args) throws IOException {
        return LuaRun.run(PERIPHERALS + ROTA + setup, "rota.lua", Files.readString(ROOT.resolve(ROTA_FILE)), args);
    }

    private static void assertCtrlT(LuaRun.Result result) {
        assertTrue(result.error() != null && result.error().startsWith("Terminated"), "it never ends but by Ctrl+T, which CC raises as Terminated: " + result.error());
    }

    @Test
    void rotaGivesEachJobNobodyHoldsToTheNearestIdleDroneOnceAndSaysSo() throws IOException {
        LuaRun.Result result = rota("""
                __files["rota.txt"] = [[
                # the evening round
                ferry 10 64 20  to  12 64 25   # ore to the furnaces
                mine  40 70 33  to  12 64 25
                collect 100 80 100
                ]]
                __steps = { function() end }
                """);
        assertCtrlT(result);
        assertEquals(List.of(
                "Rota: 3 jobs in rota.txt, 3 drones in reach.",
                "Watching. Hold Ctrl+T to stop.",
                "pad1 setFerry aaaaaaaa 10 64 20 12 64 25",
                "aaaaaaaa: ferry 10 64 20 to 12 64 25.",
                "pad1 setMine bbbbbbbb 40 70 33 12 64 25",
                "bbbbbbbb: mine 40 70 33 to 12 64 25.",
                "pad1 setCollect cccccccc 100 80 100",
                "cccccccc: collect at 100 80 100.",
                "sleep 10",
                "sleep 10"), result.out(), "each job goes to the next drone in reach, and a look when every job is held says and does nothing");
    }

    @Test
    void rotaSkipsADroneThatIsCarryingLowOnChargeBusyOrNotTheOwnersAndTakesOneAtExactlyHalf() throws IOException {
        LuaRun.Result result = rota("""
                __reach = { { "a", "b", "c", "d", "e", "f" } }
                __drones.a.carrying = true
                __drones.b.battery = 0.49
                __drones.c.job = "mine"
                __drones.c.mine = { x = 1, y = 2, z = 3 }
                __drones.c.destination = { x = 4, y = 5, z = 6 }
                __drones.d.yours = false
                __drones.e.battery = 0.5
                __files["rota.txt"] = [[
                ferry 1 1 1 to 2 2 2
                collect 3 3 3
                collect 4 4 4
                ]]
                """);
        assertCtrlT(result);
        assertEquals(List.of(
                "Rota: 3 jobs in rota.txt, 6 drones in reach.",
                "Watching. Hold Ctrl+T to stop.",
                "pad1 setFerry eeeeeeee 1 1 1 2 2 2",
                "eeeeeeee: ferry 1 1 1 to 2 2 2.",
                "pad1 setCollect ffffffff 3 3 3",
                "ffffffff: collect at 3 3 3.",
                "1 job waits for a drone.",
                "sleep 10"), result.out(), "only the drone at half charge and the one beyond it were free; the third job waits, and a busy drone's own job is not touched");
    }

    @Test
    void rotaNeverGivesAJobAHandHoldsAndStaffsAgainAJobWhoseHandIsLost() throws IOException {
        LuaRun.Result result = rota("""
                __reach = { { "a", "b" } }
                __drones.a.job = "ferry"
                __drones.a.source = { x = 1, y = 1, z = 1 }
                __drones.a.destination = { x = 2, y = 2, z = 2 }
                __files["rota.txt"] = [[
                ferry 1 1 1 to 2 2 2
                ferry 1 1 1 to 2 2 2
                mine 5 5 5 to 6 6 6
                ]]
                __steps = {
                  function() __reach = { { "b", "c" } } end,
                  function() __reach = { { "b", "c", "d" } } end,
                }
                """);
        assertCtrlT(result);
        assertEquals(List.of(
                "Rota: 3 jobs in rota.txt, 2 drones in reach.",
                "Watching. Hold Ctrl+T to stop.",
                "pad1 setFerry bbbbbbbb 1 1 1 2 2 2",
                "bbbbbbbb: ferry 1 1 1 to 2 2 2.",
                "1 job waits for a drone.",
                "sleep 10",
                "pad1 setFerry cccccccc 1 1 1 2 2 2",
                "cccccccc: ferry 1 1 1 to 2 2 2.",
                "sleep 10",
                "pad1 setMine dddddddd 5 5 5 6 6 6",
                "dddddddd: mine 5 5 5 to 6 6 6.",
                "Every job has a drone.",
                "sleep 10"), result.out(), "the same line twice is two jobs, one drone holding it covers one; a lost drone's job goes to the next idle drone");
    }

    @Test
    void rotaHoldsAMineAFerryAndACollectJobByEveryPlaceOfItAndGivesTheOneNoDroneMatches() throws IOException {
        LuaRun.Result result = rota("""
                __reach = { { "a", "b", "c", "d", "e", "f" } }
                __drones.a.job = "mine"
                __drones.a.mine = { x = 5, y = 6, z = 7 }
                __drones.a.destination = { x = 8, y = 9, z = 10 }
                __drones.b.job = "collect"
                __drones.b.collect = { x = 1, y = 2, z = 3 }
                __drones.c.job = "mine"
                __drones.c.mine = { x = 5, y = 6, z = 7 }
                __drones.c.destination = { x = 8, y = 9, z = 11 }
                __drones.d.job = "ferry"
                __drones.d.source = { x = 14, y = 15, z = 16 }
                __drones.d.destination = { x = 1, y = 2, z = 4 }
                __drones.f.job = "collect"
                __drones.f.collect = { x = 20, y = 21, z = 23 }
                __files["rota.txt"] = [[
                mine 5 6 7 to 8 9 10
                collect 1 2 3
                mine 5 6 7 to 11 12 13
                ferry 14 15 16 to 1 2 3
                collect 20 21 22
                ]]
                """);
        assertCtrlT(result);
        assertEquals(List.of(
                "Rota: 5 jobs in rota.txt, 6 drones in reach.",
                "Watching. Hold Ctrl+T to stop.",
                "pad1 setMine eeeeeeee 5 6 7 11 12 13",
                "eeeeeeee: mine 5 6 7 to 11 12 13.",
                "2 jobs wait for a drone.",
                "sleep 10"), result.out(), "a drone whose job is the same but for one number of one place holds nothing of the plan, and a busy drone is not given another");
    }

    @Test
    void rotaTellsOnceWhenThePadRefusesAJobGoesOnWithTheRestAndTriesItAgainSilently() throws IOException {
        LuaRun.Result result = rota("""
                __reach = { { "a" } }
                __refuse["7 7 7"] = "there is no inventory at 7 7 7"
                __files["rota.txt"] = [[
                ferry 7 7 7 to 8 8 8
                collect 3 3 3
                ]]
                __steps = { function() __reach = { { "a", "b" } } end }
                """);
        assertCtrlT(result);
        assertEquals(List.of(
                "Rota: 2 jobs in rota.txt, 1 drone in reach.",
                "Watching. Hold Ctrl+T to stop.",
                "pad1 setFerry aaaaaaaa 7 7 7 8 8 8",
                "ERR: rota: rota.txt line 1, \"ferry 7 7 7 8 8 8\": there is no inventory at 7 7 7",
                "pad1 setCollect aaaaaaaa 3 3 3",
                "aaaaaaaa: collect at 3 3 3.",
                "sleep 10",
                "pad1 setFerry bbbbbbbb 7 7 7 8 8 8",
                "sleep 10"), result.out(), "the refusal does not use up the drone, and is said once though the job is tried at every look");
    }

    @Test
    void rotaReadsThePlanAgainAtEveryLookAndSaysOnceWhatIsWrongWithALineAndWhenTheFileIsGone() throws IOException {
        LuaRun.Result result = rota("""
                __reach = { { "a" } }
                __files["rota.txt"] = [[
                dig 1 2 3
                ferry 1 2 3 to 4 5
                mine 1 2 x to 4 5 6
                collect 1.5 2 3
                ]]
                __steps = {
                  function() end,
                  function() __files["rota.txt"] = "dig 1 2 3\\nFERRY 1,2,3 -> 4,5,6    # capitals, commas and an arrow\\n" end,
                  function() __files["rota.txt"] = nil end,
                  function() end,
                }
                """);
        assertCtrlT(result);
        assertEquals(List.of(
                "ERR: rota: rota.txt line 1, \"dig 1 2 3\": I do not know that job. I know ferry, mine and collect.",
                "ERR: rota: rota.txt line 2, \"ferry 1 2 3 4 5\": a ferry wants 6 whole numbers.",
                "ERR: rota: rota.txt line 3, \"mine 1 2 x 4 5 6\": a mine wants 6 whole numbers.",
                "ERR: rota: rota.txt line 4, \"collect 1.5 2 3\": a collect wants 3 whole numbers.",
                "Rota: 0 jobs in rota.txt, 1 drone in reach.",
                "Watching. Hold Ctrl+T to stop.",
                "sleep 10",
                "sleep 10",
                "pad1 setFerry aaaaaaaa 1 2 3 4 5 6",
                "aaaaaaaa: ferry 1 2 3 to 4 5 6.",
                "sleep 10",
                "ERR: rota: no file called rota.txt any more, so the jobs stay as they were.",
                "sleep 10",
                "sleep 10"), result.out(), "a bad line is named once with its number, a new line is read at the next look, and a missing file is said once and changes nothing");
    }

    @Test
    void rotaCountsTheJobsThatWaitForADroneAndSaysWhenTheCountChangesAndWhenNoneWaits() throws IOException {
        LuaRun.Result result = rota("""
                __reach = { { "a", "b" } }
                __drones.a.carrying = true
                __drones.b.carrying = true
                __files["rota.txt"] = [[
                collect 1 1 1
                collect 2 2 2
                collect 3 3 3
                ]]
                __steps = {
                  function() __drones.a.carrying = false end,
                  function() end,
                  function() __drones.b.carrying = false; __reach = { { "a", "b", "c" } } end,
                }
                """);
        assertCtrlT(result);
        assertEquals(List.of(
                "Rota: 3 jobs in rota.txt, 2 drones in reach.",
                "Watching. Hold Ctrl+T to stop.",
                "3 jobs wait for a drone.",
                "sleep 10",
                "pad1 setCollect aaaaaaaa 1 1 1",
                "aaaaaaaa: collect at 1 1 1.",
                "2 jobs wait for a drone.",
                "sleep 10",
                "sleep 10",
                "pad1 setCollect bbbbbbbb 2 2 2",
                "bbbbbbbb: collect at 2 2 2.",
                "pad1 setCollect cccccccc 3 3 3",
                "cccccccc: collect at 3 3 3.",
                "Every job has a drone.",
                "sleep 10"), result.out());
    }

    @Test
    void rotaCountsADroneTwoPadsReachOnceAndOrdersItByThePadWhoseOwnerItIs() throws IOException {
        LuaRun.Result result = rota("""
                __reach = { { "a", "b" }, { "a", "b" } }
                __notYours = { [1] = { a = true } }
                __files["rota.txt"] = [[
                collect 1 1 1
                collect 2 2 2
                ]]
                """);
        assertCtrlT(result);
        assertEquals(List.of(
                "Rota: 2 jobs in rota.txt, 2 drones in reach.",
                "Watching. Hold Ctrl+T to stop.",
                "pad2 setCollect aaaaaaaa 1 1 1",
                "aaaaaaaa: collect at 1 1 1.",
                "pad1 setCollect bbbbbbbb 2 2 2",
                "bbbbbbbb: collect at 2 2 2.",
                "sleep 10"), result.out());
    }

    @Test
    void rotaTakesTheFileAndTheSecondsFromItsArgumentsAndHoldsANonsenseIntervalToASecond() throws IOException {
        String plan = "__files = { [\"plan.txt\"] = \"collect 1 1 1\" }\n";
        LuaRun.Result named = rota(plan, "plan.txt", "30");
        assertEquals("Rota: 1 job in plan.txt, 3 drones in reach.", named.out().get(0));
        assertEquals("sleep 30", named.out().getLast());
        assertEquals("sleep 10", rota(plan, "plan.txt").out().getLast(), "the file alone is enough; the seconds are ten");
        assertEquals("sleep 1", rota(plan, "plan.txt", "0").out().getLast());
        assertEquals("sleep 10", rota(plan, "plan.txt", "soon").out().getLast(), "words for seconds are ten, as none were given");
        assertEquals("Rota: 0 jobs in rota.txt, 3 drones in reach.", rota("__files = { [\"rota.txt\"] = \"\" }").out().get(0), "with no arguments it reads rota.txt");
    }

    @Test
    void rotaSaysSoWhenThereIsNoChargingPadOrNoPlan() throws IOException {
        LuaRun.Result noPad = rota("__reach = {}");
        assertNull(noPad.error());
        assertEquals(List.of("ERR: rota: no Charging Pad on this network"), noPad.out());
        LuaRun.Result noPlan = rota("__files = {}");
        assertNull(noPlan.error());
        assertEquals(List.of("ERR: rota: no plan in rota.txt. Write one job to a line, such as: ferry 10 64 20 to 12 64 25"), noPlan.out());
    }

    /**
     * Two Cargo Railguns (one with two crates in its hold, one with no energy), a Catcher and a chest. A gun's {@code fire} notes itself and takes a
     * crate from its hold; the {@code sleep} stand-in notes itself, then is Ctrl+T, and the arrival events come from {@code __events}.
     */
    private static final String DISPATCH = """
            __holds = { gun_a = 2 }
            local function gun(name)
              local g = {}
              function g.canFire()
                if name == "gun_b" then return false, "no_energy" end
                if __holds[name] == 0 then return false, "empty" end
                return true
              end
              function g.fire()
                __holds[name] = __holds[name] - 1
                __out[#__out + 1] = "fire " .. name
                return true
              end
              function g.getTarget() return { x = 10, y = 20, z = -30 } end
              return g
            end
            local catcher = {
              listen = function() __out[#__out + 1] = "listen catcher_1" end,
              stopListening = function() __out[#__out + 1] = "stop catcher_1" end,
            }
            local devices = { gun_b = gun("gun_b"), catcher_1 = catcher, gun_a = gun("gun_a"), chest_1 = {} }
            local types = { gun_a = "void_reclaimer:cargo_railgun", gun_b = "void_reclaimer:cargo_railgun", catcher_1 = "void_reclaimer:railgun_catcher", chest_1 = "minecraft:chest" }
            peripheral.getNames = function() return { "gun_b", "chest_1", "catcher_1", "gun_a" } end
            -- As real CC answers (a real computer showed it, 2026-11-18, dispatch-gt): the block entity's type first, then the generic ones
            -- ("inventory", "energy_storage"); "void_reclaimer:railgun", the id of the railgun's generic methods, is not a type at all.
            peripheral.getType = function(name) return types[name], "inventory", "energy_storage" end
            peripheral.hasType = function(name, kind) return types[name] == kind or kind == "inventory" or kind == "energy_storage" end
            peripheral.wrap = function(name) return devices[name] end
            function sleep(seconds)
              __out[#__out + 1] = "sleep " .. seconds
              error("Terminated", 0)
            end
            """;

    private static LuaRun.Result dispatch(String setup, String... args) throws IOException {
        return LuaRun.run(PERIPHERALS + EVENTS + DISPATCH + setup, "dispatch.lua", Files.readString(ROOT.resolve(DISPATCH_FILE)), args);
    }

    @Test
    void dispatchFiresOneCrateAtATimeWaitsForTheCatcherAndKeepsTheCount() throws IOException {
        LuaRun.Result result = dispatch("""
                __events = {
                  { "key", "x" },
                  { "vr_railgun_arrived", "chest_1", true },
                  { "vr_railgun_arrived", "catcher_1", true },
                  { "vr_railgun_arrived", "catcher_1", false },
                }
                """);
        assertNull(result.error(), "Ctrl+T ends it quietly");
        assertEquals(List.of(
                "Dispatching from 2 guns to 1 catcher. Hold Ctrl+T to stop.",
                "listen catcher_1",
                "fire gun_a",
                "gun_a fired at 10, 20, -30.",
                "catcher_1 caught it. 1 sent, 1 caught.",
                "gun_b waits: it has no energy.",
                "fire gun_a",
                "gun_a fired at 10, 20, -30.",
                "It came down beside catcher_1, or was knocked off course. 2 sent, 1 caught.",
                "gun_a waits: its hold is empty.",
                "sleep 5",
                "stop catcher_1",
                "Stopped. 2 sent, 1 caught."), result.out(), "another event and a chest's arrival are ignored; a gun that stays stuck says why once");
    }

    @Test
    void dispatchSaysAgainThatAGunIsReloadingWhenItHasFiredInBetween() throws IOException {
        // A gun reloads after every shot: "it is reloading" before the shot is one thing and after it another, so a shot clears what was said.
        LuaRun.Result result = dispatch("""
                local script = { { false, "reloading" }, { true }, { false, "reloading" } }
                local asked = 0
                peripheral.wrap("gun_a").canFire = function()
                  asked = asked + 1
                  return script[asked][1], script[asked][2]
                end
                local slept = 0
                function sleep(seconds)
                  __out[#__out + 1] = "sleep " .. seconds
                  slept = slept + 1
                  if slept >= 2 then error("Terminated", 0) end
                end
                __events = { { "vr_railgun_arrived", "catcher_1", true } }
                """);
        assertNull(result.error());
        assertEquals(List.of(
                "Dispatching from 2 guns to 1 catcher. Hold Ctrl+T to stop.",
                "listen catcher_1",
                "gun_a waits: it is reloading.",
                "gun_b waits: it has no energy.",
                "sleep 5",
                "fire gun_a",
                "gun_a fired at 10, 20, -30.",
                "catcher_1 caught it. 1 sent, 1 caught.",
                "gun_a waits: it is reloading.",
                "sleep 5",
                "stop catcher_1",
                "Stopped. 1 sent, 1 caught."), result.out(), "the second reloading is said again after a shot; gun_b, stuck all along, said it once");
    }

    @Test
    void dispatchIgnoresATimerThatIsNotItsOwnWhileItWaitsForACrate() throws IOException {
        LuaRun.Result result = dispatch("""
                __holds.gun_a = 1
                __events = { { "timer", 2 }, { "vr_railgun_arrived", "catcher_1", true } }
                """);
        assertNull(result.error());
        assertTrue(result.out().contains("catcher_1 caught it. 1 sent, 1 caught."), "another timer went off first and did not end the wait: " + result.out());
        assertTrue(result.out().stream().noneMatch(line -> line.startsWith("No word")), "no word of it was said: " + result.out());
    }

    @Test
    void dispatchGivesUpOnACrateAfterAMinute() throws IOException {
        LuaRun.Result result = dispatch("""
                __holds.gun_a = 1
                __events = { { "timer", 1 } }
                """);
        assertNull(result.error());
        assertEquals(List.of(
                "Dispatching from 2 guns to 1 catcher. Hold Ctrl+T to stop.",
                "listen catcher_1",
                "fire gun_a",
                "gun_a fired at 10, 20, -30.",
                "No word of it after 60 seconds. 1 sent, 0 caught.",
                "gun_b waits: it has no energy.",
                "gun_a waits: its hold is empty.",
                "sleep 5",
                "stop catcher_1",
                "Stopped. 1 sent, 0 caught."), result.out());
    }

    @Test
    void dispatchAsksAgainAfterTheNumberOfSecondsItIsGivenAtLeastOne() throws IOException {
        assertEquals("sleep 20", dispatch("__holds.gun_a = 0", "20").out().get(4));
        assertEquals("sleep 1", dispatch("__holds.gun_a = 0", "0").out().get(4), "a nonsense interval is held to a second");
        assertEquals("sleep 5", dispatch("__holds.gun_a = 0", "soon").out().get(4), "words are not a number");
    }

    @Test
    void dispatchSaysSoWhenThereIsNoGunOrNoCatcher() throws IOException {
        LuaRun.Result noGun = dispatch("""
                peripheral.getNames = function() return { "catcher_1", "chest_1" } end
                """);
        assertNull(noGun.error());
        assertEquals(List.of("ERR: dispatch: no Cargo Railgun on this network"), noGun.out());
        LuaRun.Result noCatcher = dispatch("""
                peripheral.getNames = function() return { "gun_a", "chest_1" } end
                """);
        assertNull(noCatcher.error());
        assertEquals(List.of("ERR: dispatch: no Railgun Catcher on this network"), noCatcher.out());
    }

    /**
     * A Helm for the orbit keeper. {@code __orbit} is the orbit it tells (nil for none), {@code __velocity} its speed along the Helm's axes, and
     * {@code __pilot}, {@code __control}, {@code __fuel} and {@code __parked} are its state. Every call that flies or lets go is written into the
     * output as {@code helm: ...}, in order with what the program says. {@code sleep} runs the next scripted step in {@code __steps} (a function
     * that changes the stand-ins) and, with none left, is Ctrl+T.
     */
    private static final String ORBIT_KEEPER = """
            __steps = {}
            __control = true
            __parked = false
            __fuel = 100
            __orbit = { kind = "void_reclaimer:small", x = 0, y = 0, z = 0, edge = 100, reach = 400, distance = 300, speed = 4,
              radialSpeed = 0, circularSpeed = 4, escapeSpeed = 5.7, bound = true, eccentricity = 0.2, periapsis = 240,
              semiMajorAxis = 300, apoapsis = 360, period = 72, innerBand = 200, innerBandR = 2 }
            __velocity = { surge = 4, sway = 0, heave = 0, speed = 4 }
            local function note(name)
              return function(...)
                local parts = { name }
                for i = 1, select("#", ...) do parts[#parts + 1] = tostring((select(i, ...))) end
                __out[#__out + 1] = "helm: " .. table.concat(parts, " ")
              end
            end
            __helm = {
              isOnShip = function() return true end,
              isParked = function() return __parked end,
              getPilot = function() return __pilot end,
              getThrusterCount = function() return 4 end,
              getTranslation = function() return { forward = 1, back = 1, right = 1, left = 1, up = 1, down = 1 } end,
              getSupplies = function() return { fuel = __fuel, fuelCapacity = 100, energy = 0, energyCapacity = 0 } end,
              hasControl = function() return __control end,
              getOrbit = function() return __orbit end,
              getVelocity = function() return __velocity end,
              setInput = note("setInput"), setDampener = note("setDampener"), faceVelocity = note("faceVelocity"),
              clearAutopilot = note("clearAutopilot"), clearInput = note("clearInput"),
            }
            __devices["void_reclaimer:helm"] = __helm
            function sleep()
              local step = table.remove(__steps, 1)
              if not step then error("Terminated", 0) end
              step()
            end
            """;

    private static final String KEEPER_FIRST = "Watching the orbit every 5 seconds. Hold Ctrl+T to stop.";
    private static final String KEEPER_ORBIT = "Round the small black hole: closest pass 240 blocks (40 clear of the inner band), farthest 360, a lap in 1 minute 12 seconds.";

    private static LuaRun.Result orbitKeeper(String setup, String... args) throws IOException {
        return LuaRun.run(PERIPHERALS + ORBIT_KEEPER + setup, "orbit-keeper.lua", Files.readString(ROOT.resolve(ORBIT_KEEPER_FILE)), args);
    }

    private static boolean ctrlT(LuaRun.Result result) {
        return result.error() != null && result.error().startsWith("Terminated");
    }

    @Test
    void orbitKeeperSaysTheOrbitWhenItChangesAndIsQuietWhenItDoesNot() throws IOException {
        LuaRun.Result result = orbitKeeper("""
                __steps = { function() end, function() __orbit.periapsis = 259.6; __orbit.apoapsis = 340.4; __orbit.period = 65.4 end }
                """);
        assertTrue(ctrlT(result), "it never ends but by Ctrl+T, which CC raises as Terminated: " + result.error());
        assertEquals(List.of(
                KEEPER_FIRST,
                KEEPER_ORBIT,
                "Round the small black hole: closest pass 260 blocks (60 clear of the inner band), farthest 340, a lap in 1 minute 5 seconds."), result.out());
    }

    @Test
    void orbitKeeperWarnsOnceWhenTheClosestPassComesNearTheInnerBandAndSaysWhenItIsClearAgain() throws IOException {
        // Near is under 0.3 edge radii outside the inner band: 230 blocks here, the band at 200 and the edge at 100.
        LuaRun.Result result = orbitKeeper("""
                __orbit.periapsis = 215
                __steps = { function() end, function() __orbit.periapsis = 250 end }
                """);
        assertTrue(ctrlT(result), result.error());
        assertEquals(List.of(
                KEEPER_FIRST,
                "Round the small black hole: closest pass 215 blocks (15 clear of the inner band), farthest 360, a lap in 1 minute 12 seconds.",
                "Careful: the closest pass is only 15 blocks outside the inner band, where a passing hull's blocks break.",
                "Round the small black hole: closest pass 250 blocks (50 clear of the inner band), farthest 360, a lap in 1 minute 12 seconds.",
                "The closest pass is clear of the inner band again."), result.out());
        LuaRun.Result dips = orbitKeeper("__orbit.periapsis = 140");
        assertEquals(List.of(
                KEEPER_FIRST,
                "Round the small black hole: closest pass 140 blocks (60 inside the inner band), farthest 360, a lap in 1 minute 12 seconds.",
                "Careful: the closest pass dips 60 blocks into the inner band: every lap breaks hull blocks."), dips.out(), "a closest pass in the band itself");
        LuaRun.Result edge = orbitKeeper("__orbit.periapsis = 60");
        assertEquals(List.of(
                KEEPER_FIRST,
                "Round the small black hole: closest pass 60 blocks (40 inside the edge), farthest 360, a lap in 1 minute 12 seconds.",
                "Careful: the closest pass is inside the edge, and the edge keeps what crosses it."), edge.out(), "a closest pass inside the edge");
    }

    @Test
    void orbitKeeperTellsAnOrbitThatIsNotBoundFallingPastOrLeavingAndWarnsOnlyOfTheFirst() throws IOException {
        String unbound = "__orbit.bound = false; __orbit.semiMajorAxis = nil; __orbit.apoapsis = nil; __orbit.period = nil; __orbit.periapsis = 120; __orbit.speed = 6.1; __orbit.escapeSpeed = 5.2\n";
        LuaRun.Result falling = orbitKeeper(unbound + "__orbit.radialSpeed = -3");
        assertTrue(ctrlT(falling), falling.error());
        assertEquals(List.of(
                KEEPER_FIRST,
                "Falling past the small black hole, not bound: closest pass 120 blocks (80 inside the inner band).",
                "Careful: the closest pass dips 80 blocks into the inner band: every lap breaks hull blocks."), falling.out());
        assertEquals(List.of(
                KEEPER_FIRST,
                "Leaving the small black hole: not bound, flying out at 6.1 blocks a second against an escape speed of 5.2."),
                orbitKeeper(unbound + "__orbit.radialSpeed = 2").out(), "an orbit that is leaving has passed its closest point: no warning");
    }

    @Test
    void orbitKeeperSaysOnceThatNothingPullsAndTheOrbitAgainWhenSomethingDoes() throws IOException {
        LuaRun.Result result = orbitKeeper("""
                local held = __orbit
                __orbit = nil
                __steps = { function() end, function() __orbit = held end }
                """);
        assertTrue(ctrlT(result), result.error());
        assertEquals(List.of(KEEPER_FIRST, "Clear of every pull.", KEEPER_ORBIT), result.out());
    }

    @Test
    void orbitKeeperBurnWaitsForTheNoseAndTheFarSideThenBurnsUntilTheClosestPassIsClearAndLetsGo() throws IOException {
        LuaRun.Result result = orbitKeeper("""
                __orbit.periapsis = 120
                __velocity.surge = 1                                             -- the far side of the lap, the nose off the way it goes
                __steps = {
                  function() __velocity.surge = 3.9; __orbit.distance = 200 end, -- the nose on it now, but the near side
                  function() __orbit.distance = 295 end,                         -- both: it burns
                  function() __orbit.periapsis = 245 end,                        -- past near (230 blocks), short of the target (260)
                  function() __orbit.periapsis = 265 end,                        -- clear
                  function() end,
                }
                """, "burn");
        assertTrue(ctrlT(result), result.error());
        assertEquals(List.of(
                KEEPER_FIRST + " It will burn to lift the closest pass.",
                "Round the small black hole: closest pass 120 blocks (80 inside the inner band), farthest 360, a lap in 1 minute 12 seconds.",
                "Careful: the closest pass dips 80 blocks into the inner band: every lap breaks hull blocks.",
                "helm: setDampener false",                                       // the check takes the Helm, so that it counts its thrusters
                "helm: setDampener false",
                "helm: faceVelocity",
                "helm: setInput 0 0 0 0 0 0",
                "helm: faceVelocity",
                "helm: setInput 0 0 0 0 0 0",
                "helm: faceVelocity",
                "helm: setInput 1 0 0 0 0 0",
                "helm: faceVelocity",
                "helm: setInput 1 0 0 0 0 0",
                "helm: faceVelocity",
                "helm: clearAutopilot",
                "helm: clearInput",
                "Closest pass lifted from 120 to 265 blocks in 1 second of burning. The Helm is let go.",
                "Round the small black hole: closest pass 265 blocks (65 clear of the inner band), farthest 360, a lap in 1 minute 12 seconds.",
                "The closest pass is clear of the inner band again."), result.out());
    }

    @Test
    void orbitKeeperLetsGoOfTheHelmWhenCtrlTEndsAFlownBurn() throws IOException {
        LuaRun.Result result = orbitKeeper("""
                __orbit.periapsis = 120
                __steps = { function() end }
                """, "burn");
        assertTrue(ctrlT(result), "Ctrl+T still ends the program: " + result.error());
        List<String> out = result.out();
        assertEquals(List.of("helm: clearAutopilot", "helm: clearInput"), out.subList(out.size() - 2, out.size()), "the Helm is let go before the program ends");
        assertTrue(out.stream().noneMatch(line -> line.startsWith("Closest pass lifted")), out.toString());
    }

    @Test
    void orbitKeeperBurnGivesUpWhenTheClosestPassWillNotRiseAndDoesNotTryAgainUntilItIsClear() throws IOException {
        LuaRun.Result result = orbitKeeper("""
                __orbit.periapsis = 120
                for i = 1, 400 do __steps[i] = function() end end
                """, "burn");
        assertTrue(ctrlT(result), result.error());
        List<String> out = result.out();
        assertEquals(2, out.stream().filter("helm: setDampener false"::equals).count(), "one burn, not one a round (the check's take of the Helm and the burn's)");
        assertEquals(180, out.stream().filter("helm: setInput 1 0 0 0 0 0"::equals).count(), "90 seconds of burning, half a second at a time");
        assertTrue(out.contains("The burn stopped: the closest pass was still low after 1 minute 30 seconds of burning. The closest pass is 120 blocks."
                + " It will not burn again until the closest pass has been clear of the inner band."), "it says why it stopped");
    }

    @Test
    void orbitKeeperBurnSaysOnceWhyItCannotBurnAndFliesNothing() throws IOException {
        LuaRun.Result pilot = orbitKeeper("""
                __orbit.periapsis = 120
                __pilot = "Ada"
                __steps = { function() end, function() end }
                """, "burn");
        assertTrue(ctrlT(pilot), pilot.error());
        assertEquals(1, pilot.out().stream().filter("It cannot burn: a pilot sits at the Helm."::equals).count(), "said once, not every round");
        assertTrue(pilot.out().stream().noneMatch(line -> line.startsWith("helm:")), "it flew nothing: " + pilot.out());
        LuaRun.Result empty = orbitKeeper("__orbit.periapsis = 120; __fuel = 0", "burn");
        assertTrue(empty.out().contains("It cannot burn: the thrusters have no fuel or power."));
        assertEquals(List.of("helm: setDampener false", "helm: clearInput"), empty.out().stream().filter(line -> line.startsWith("helm:")).toList(),
                "the check took the Helm to count its thrusters and lets it go again, flying nothing");
        LuaRun.Result none = orbitKeeper("__orbit.periapsis = 120; __helm.getThrusterCount = function() return 0 end", "burn");
        assertTrue(none.out().contains("It cannot burn: the vessel has no thruster."));
    }

    @Test
    void orbitKeeperRefusesWithoutAHelmOnAShipAndOnAWordItDoesNotKnow() throws IOException {
        LuaRun.Result none = LuaRun.run(PERIPHERALS, "orbit-keeper.lua", Files.readString(ROOT.resolve(ORBIT_KEEPER_FILE)));
        assertNull(none.error());
        assertEquals(List.of("ERR: orbit-keeper: no Helm found. Put this computer beside one, or on its wired network."), none.out());
        assertEquals(List.of("ERR: orbit-keeper: this Helm is not built into a ship, so it has no orbit to keep."),
                orbitKeeper("__helm.isOnShip = function() return false end").out());
        assertEquals(List.of("ERR: orbit-keeper: I do not know \"fly\". Use: orbit-keeper [burn] [seconds]"), orbitKeeper("", "fly").out());
    }

    @Test
    void orbitKeeperLooksEveryFiveSecondsOrTheNumberGivenAndSaysWhenTheParkingHoldIsOn() throws IOException {
        assertEquals("Watching the orbit every 10 seconds. Hold Ctrl+T to stop.", orbitKeeper("", "10").out().get(0));
        assertEquals("Watching the orbit every 1 second. Hold Ctrl+T to stop.", orbitKeeper("", "0").out().get(0), "a nonsense interval is held to a second");
        assertEquals("The Helm's parking hold is on: it holds the vessel still while nobody sits, and that stops an orbit. helm.setParked(false) turns it off.",
                orbitKeeper("__parked = true").out().get(1));
    }

    @Test
    void orbitKeeperBurnEndsWhenAPilotOrAClampTakesTheHelmBack() throws IOException {
        LuaRun.Result result = orbitKeeper("""
                __orbit.periapsis = 120
                __steps = { function() __control = false end, function() end }
                """, "burn");
        assertTrue(ctrlT(result), result.error());
        List<String> out = result.out();
        assertEquals(1, out.stream().filter("helm: setInput 1 0 0 0 0 0"::equals).count(), "it pushed once, before the Helm was taken back");
        assertTrue(out.contains("The burn stopped: it lost the Helm (a pilot sat down, or a clamp took the vessel). The closest pass is 120 blocks."
                + " It will not burn again until the closest pass has been clear of the inner band."), "it says why it stopped");
        assertTrue(out.contains("helm: clearInput"), "it still lets go");
    }

    @Test
    void orbitKeeperBurnGivesUpWhenTheFarSideOfTheLapDoesNotComeInTenMinutes() throws IOException {
        LuaRun.Result result = orbitKeeper("""
                __orbit.periapsis = 120
                __orbit.distance = 200
                for i = 1, 1400 do __steps[i] = function() end end
                """, "burn");
        assertTrue(ctrlT(result), result.error());
        List<String> out = result.out();
        assertEquals(0, out.stream().filter("helm: setInput 1 0 0 0 0 0"::equals).count(), "it never pushed on the near side");
        assertEquals(1200, out.stream().filter("helm: setInput 0 0 0 0 0 0"::equals).count(), "ten minutes, half a second at a time");
        assertTrue(out.contains("The burn stopped: the far side of the lap did not come in 10 minutes 0 seconds. The closest pass is 120 blocks."
                + " It will not burn again until the closest pass has been clear of the inner band."), "it says why it stopped");
    }

    /**
     * A turtle facing a Cloud Siphon with a chest under it. {@code __siphon} holds the output slots (slot to {@code name, count}), the density and the shaft
     * speed; {@code __chest} is name to count (nil is no chest); {@code __facing} false is a turtle that cannot take from it. Each {@code sleep} runs the next
     * of {@code __steps}, which change the siphon as time would; when they run out it adds what the chest and the ledger hold to the output and ends.
     */
    private static final String THE_COUNT = """
            __siphon = { items = {}, density = 0.62, speed = 64 }
            __bag, __chest, __selected, __ledger, __facing = {}, {}, 1, {}, true
            turtle = {
              select = function(slot) __selected = slot; return true end,
              getItemCount = function(slot) return __bag[slot] and __bag[slot].count or 0 end,
              getItemDetail = function(slot)
                local stack = __bag[slot]
                if not stack then return nil end
                return { name = stack.name, count = stack.count }
              end,
              suck = function()
                if not __facing then return false, "No items to take" end
                for slot = 1, 9 do
                  local stack = __siphon.items[slot]
                  if stack then
                    for into = 1, 16 do
                      local held = __bag[into]
                      if not held then
                        __bag[into] = { name = stack.name, count = stack.count }
                        __siphon.items[slot] = nil
                        return true
                      elseif held.name == stack.name then
                        held.count = held.count + stack.count
                        __siphon.items[slot] = nil
                        return true
                      end
                    end
                    return false, "No space for items"
                  end
                end
                return false, "No items to take"
              end,
              dropDown = function()
                local stack = __bag[__selected]
                if not stack then return false, "No items to drop" end
                if not __chest then return false, "No space for items" end
                __chest[stack.name] = (__chest[stack.name] or 0) + stack.count
                __bag[__selected] = nil
                return true
              end,
            }
            __devices["void_reclaimer:cloud_siphon"] = {
              getItems = function()
                local copy = {}
                for slot, stack in pairs(__siphon.items) do copy[slot] = { name = stack.name, count = stack.count } end
                return copy
              end,
              getDensity = function() return __siphon.density end,
              getSpeed = function() return __siphon.speed end,
            }
            fs = { open = function(path, mode)
              if path ~= "/count.log" or mode ~= "a" then error("the ledger is /count.log, appended to: " .. path .. " " .. mode) end
              return { writeLine = function(line) __ledger[#__ledger + 1] = line end, close = function() end }
            end }
            os = os or {}
            os.day = function() return 7 end
            __steps = {}
            function sleep(seconds)
              __out[#__out + 1] = "sleep " .. seconds
              local step = table.remove(__steps, 1)
              if not step then
                for _, line in ipairs(__ledger) do __out[#__out + 1] = "ledger: " .. line end
                local names = {}
                for name in pairs(__chest or {}) do names[#names + 1] = name end
                table.sort(names)
                local parts = {}
                for _, name in ipairs(names) do parts[#parts + 1] = name .. " " .. __chest[name] end
                if #parts > 0 then __out[#__out + 1] = "chest: " .. table.concat(parts, ", ") end
                error("Terminated", 0)
              end
              step()
            end
            function __stack(name, count) return { name = name, count = count } end
            """;

    private static LuaRun.Result theCount(String setup, String... args) throws IOException {
        return LuaRun.run(PERIPHERALS + THE_COUNT + setup, "the-count.lua", Files.readString(ROOT.resolve(THE_COUNT_FILE)), args);
    }

    @Test
    void theCountTakesWhatTheSiphonMadeIntoTheChestAndWritesEachCountOnTheLedger() throws IOException {
        LuaRun.Result result = theCount("""
                __siphon.items = { [1] = __stack("void_reclaimer:metallic_grains", 14), [3] = __stack("void_reclaimer:raw_ice_shards", 3) }
                __steps = {
                  function() end,
                  function() __siphon.items = { [1] = __stack("void_reclaimer:metallic_grains", 15) } end,
                  function() __siphon.speed = 0; __siphon.items = { [2] = __stack("void_reclaimer:silicon_grit", 2) } end,
                }
                """);
        assertTrue(ctrlT(result), result.error());
        List<String> one = List.of("Count 1: 17 in 60 s (metallic_grains 14, raw_ice_shards 3). Density 0.62, shaft 64 rpm.");
        List<String> two = List.of("Count 2: 15 in 60 s (metallic_grains 15). Density 0.62, shaft 64 rpm.");
        List<String> three = List.of("Count 3: 2 in 60 s (silicon_grit 2). Density 0.62, shaft 0 rpm. Short of the 16 it averages: the shaft is still.");
        List<String> expected = new ArrayList<>(List.of("The Count: every 60 seconds. Hold Ctrl+T to stop."));
        for (List<String> count : List.of(one, two, three)) {
            expected.add("sleep 60");
            expected.addAll(count);
        }
        expected.add("sleep 60");
        for (List<String> count : List.of(one, two, three)) {
            expected.add("ledger: Day 7. " + count.get(0));
        }
        expected.add("chest: void_reclaimer:metallic_grains 29, void_reclaimer:raw_ice_shards 3, void_reclaimer:silicon_grit 2");
        assertEquals(expected, result.out(), "all of what came in went in the chest, and a turn under three fifths of the good turns' mean is short");
    }

    @Test
    void theCountSaysWhyATurnCameInShortFromTheReadingsNowAgainstTheGoodTurns() throws IOException {
        LuaRun.Result result = theCount("""
                __siphon.density = 0
                __steps = {
                  function() end,
                  function() __siphon.density = 0.62; __siphon.items = { [1] = __stack("void_reclaimer:metallic_grains", 10) } end,
                  function() __siphon.density = 0.30; __siphon.items = { [1] = __stack("void_reclaimer:metallic_grains", 3) } end,
                  function() __siphon.density = 0.62; __siphon.speed = 32; __siphon.items = { [1] = __stack("void_reclaimer:metallic_grains", 4) } end,
                  function() __siphon.speed = 64; __siphon.items = {} end,
                  function() __siphon.items = { [1] = __stack("void_reclaimer:metallic_grains", 3) } end,
                  function() __siphon.items = { [1] = __stack("void_reclaimer:metallic_grains", 7) } end,
                }
                """);
        assertTrue(ctrlT(result), result.error());
        List<String> counts = result.out().stream().filter(line -> line.startsWith("Count ")).toList();
        assertEquals(List.of(
                "Count 1: 0 in 60 s. Density 0.00, shaft 64 rpm. Nothing came in: the siphon is outside a cloud.",
                "Count 2: 10 in 60 s (metallic_grains 10). Density 0.62, shaft 64 rpm.",
                "Count 3: 3 in 60 s (metallic_grains 3). Density 0.30, shaft 64 rpm. Short of the 10 it averages: the cloud is thinner than it was, 0.30 against 0.62.",
                "Count 4: 4 in 60 s (metallic_grains 4). Density 0.62, shaft 32 rpm. Short of the 10 it averages: the shaft is slower than it was, 32 rpm against 64.",
                "Count 5: 0 in 60 s. Density 0.62, shaft 64 rpm. Nothing came in: the cloud is too thin here.",
                "Count 6: 3 in 60 s (metallic_grains 3). Density 0.62, shaft 64 rpm. Short of the 10 it averages: nothing in the siphon's readings says why.",
                "Count 7: 7 in 60 s (metallic_grains 7). Density 0.62, shaft 64 rpm."), counts,
                "a short turn is not a good one, so it does not pull the average down, and a turn that came in empty before there was a good one has nothing to be short of");
    }

    @Test
    void theCountReadsAShaftTurningTheOtherWayAsTurning() throws IOException {
        LuaRun.Result result = theCount("""
                __siphon.speed = -64
                __siphon.items = { [1] = __stack("void_reclaimer:metallic_grains", 5) }
                __steps = { function() end }
                """);
        assertTrue(ctrlT(result), result.error());
        assertEquals("Count 1: 5 in 60 s (metallic_grains 5). Density 0.62, shaft 64 rpm.", result.out().get(2));
        assertTrue(result.out().stream().noneMatch(line -> line.contains("still")), "a negative speed is a shaft turning the other way, not a still one");
    }

    @Test
    void theCountCountsEverySecondsItIsGivenAndHoldsANonsenseNumberToTheMinute() throws IOException {
        assertEquals(List.of("The Count: every 60 seconds. Hold Ctrl+T to stop.", "sleep 60"), theCount("").out());
        assertEquals(List.of("The Count: every 30 seconds. Hold Ctrl+T to stop.", "sleep 30"), theCount("", "30").out());
        assertEquals(List.of("The Count: every 1 second. Hold Ctrl+T to stop.", "sleep 1"), theCount("", "0").out(), "a nonsense interval is held to a second");
        assertEquals(List.of("The Count: every 60 seconds. Hold Ctrl+T to stop.", "sleep 60"), theCount("", "abc").out());
        assertEquals(List.of("The Count: every 2 seconds. Hold Ctrl+T to stop.", "sleep 2"), theCount("", "2.9").out(), "seconds are whole");
    }

    @Test
    void theCountSaysSoWhenItIsNotATurtleHasNoSiphonOrACrowdedBag() throws IOException {
        assertEquals(List.of("ERR: the-count: this is not a turtle"), theCount("turtle = nil").out());
        assertEquals(List.of("ERR: the-count: no Cloud Siphon beside this turtle"), theCount("__devices[\"void_reclaimer:cloud_siphon\"] = nil").out());
        LuaRun.Result crowded = theCount("__bag[3] = __stack(\"minecraft:stick\", 1)");
        assertNull(crowded.error());
        assertEquals(List.of("ERR: the-count: empty the turtle's bag first, for it puts everything it holds in the chest"), crowded.out());
    }

    @Test
    void theCountTellsATurtleThatCannotTakeFromTheSiphonToFaceItInsteadOfCountingNothing() throws IOException {
        LuaRun.Result result = theCount("""
                __facing = false
                __siphon.items = { [1] = __stack("void_reclaimer:metallic_grains", 5) }
                __steps = { function() end }
                """);
        assertNull(result.error());
        assertEquals(List.of("The Count: every 60 seconds. Hold Ctrl+T to stop.", "sleep 60",
                "ERR: the-count: the siphon holds items the turtle cannot take: face the siphon"), result.out(), "no count line, and no ledger line, for a turn that was never one");
    }

    @Test
    void theCountSaysWhenTheChestIsMissingAndStopsWhenTheBagIsFull() throws IOException {
        LuaRun.Result result = theCount("""
                __chest = nil
                local items = {}
                for i = 1, 8 do items[i] = __stack("x:a" .. i, 1) end
                __siphon.items = items
                __steps = {
                  function() end,
                  function()
                    local more = {}
                    for i = 1, 9 do more[i] = __stack("x:b" .. i, 1) end
                    __siphon.items = more
                  end,
                }
                """);
        assertNull(result.error(), "it ends itself, and does not wait for Ctrl+T");
        assertEquals(List.of("The Count: every 60 seconds. Hold Ctrl+T to stop.",
                "sleep 60",
                "Count 1: 8 in 60 s (a1 1, a2 1, a3 1, a4 1, a5 1, a6 1, a7 1, a8 1). Density 0.62, shaft 64 rpm.",
                "8 still in the bag: the chest below is full or not there.",
                "sleep 60",
                "Count 2: 8 in 60 s (b1 1, b2 1, b3 1, b4 1, b5 1, b6 1, b7 1, b8 1). Density 0.62, shaft 64 rpm.",
                "16 still in the bag: the chest below is full or not there.",
                "ERR: the-count: the bag is full and nothing takes from it: put a chest under the turtle"), result.out(),
                "what is already in the bag is not counted again, and a bag that cannot take the rest of the siphon's output ends the count");
    }

    private static final String FURNACES_FILE = FOUND + "ship/2/furnaces.lua";

    /** Two siphons, an Electrolyzer and a Spinner, found in that order; a test changes what the machines read, or breaks one, between two looks. */
    private static final String FURNACES = """
            __machines = {
              { kind = "void_reclaimer:cloud_siphon", name = "void_reclaimer:cloud_siphon_0", speed = 64, density = 0.62,
                items = { { name = "void_reclaimer:metallic_grains", count = 10 }, { name = "void_reclaimer:raw_ice_shards", count = 4 } } },
              { kind = "void_reclaimer:cloud_siphon", name = "void_reclaimer:cloud_siphon_1", speed = 32, density = 0.5, items = {} },
              { kind = "void_reclaimer:electrolyzer", name = "void_reclaimer:electrolyzer_0", speed = 128, progress = 0.42 },
              { kind = "void_reclaimer:spinner", name = "void_reclaimer:spinner_0", speed = 0, progress = 0 },
            }
            __board = { setLines = function(lines) __out[#__out + 1] = "board: " .. table.concat(lines, " | ") end }
            peripheral.getName = function(device) return device.__name end
            peripheral.find = function(kind)
              if kind == "void_reclaimer:holo_projector" then return __board end
              local list = {}
              for _, m in ipairs(__machines) do
                if m.kind == kind then
                  list[#list + 1] = {
                    __name = m.name,
                    getSpeed = function()
                      if m.broken then error("The peripheral has been detached", 0) end
                      if m.ctrlT then error("Terminated", 0) end
                      return m.speed
                    end,
                    getDensity = function() return m.density end,
                    getItems = function() return m.items end,
                    getProgress = function() return m.progress end,
                  }
                end
              end
              return unpack(list)
            end
            __steps = {}
            function sleep(seconds)
              __out[#__out + 1] = "sleep " .. seconds
              local step = table.remove(__steps, 1)
              if not step then error("Terminated", 0) end
              step()
            end
            """;

    private static LuaRun.Result furnaces(String setup, String... args) throws IOException {
        return LuaRun.run(PERIPHERALS + FURNACES + setup, "furnaces.lua", Files.readString(ROOT.resolve(FURNACES_FILE)), args);
    }

    private static final String SIPHON_1 = "Siphon 1  64 rpm, density 0.62, 14 waiting";
    private static final String SIPHON_2 = "Siphon 2  32 rpm, density 0.50, 0 waiting";

    @Test
    void furnacesWritesTheBoardAndSaysOnceWhenAMachineStopsStartsAgainJoinsOrGoes() throws IOException {
        LuaRun.Result result = furnaces("""
                __steps = {
                  function() end,
                  function() __machines[2].speed = 0 end,
                  function() __machines[2].speed = -32 end,
                  function() __machines[4].speed = 64; __machines[4].progress = 0.17 end,
                  function() table.remove(__machines, 3) end,
                  function()
                    table.insert(__machines, 3, { kind = "void_reclaimer:cloud_siphon", name = "void_reclaimer:cloud_siphon_2", speed = 16, density = 0.3, items = { { count = 2 } } })
                  end,
                }
                """);
        assertTrue(ctrlT(result), "it never ends but by Ctrl+T, which CC raises as Terminated: " + result.error());
        assertEquals(List.of(
                "The Furnaces: 4 machines, 3 turning. Writing the board every 5 seconds. Hold Ctrl+T to stop.",
                "board: THE FURNACES | 3 of 4 turning | " + SIPHON_1 + " | " + SIPHON_2 + " | Electrolyzer 1  42%, 128 rpm | Spinner 1  still",
                "sleep 5",
                "sleep 5",
                "Siphon 2 has stopped.",
                "board: THE FURNACES | 2 of 4 turning | " + SIPHON_1 + " | Siphon 2  still | Electrolyzer 1  42%, 128 rpm | Spinner 1  still",
                "sleep 5",
                "Siphon 2 is turning again.",
                "board: THE FURNACES | 3 of 4 turning | " + SIPHON_1 + " | " + SIPHON_2 + " | Electrolyzer 1  42%, 128 rpm | Spinner 1  still",
                "sleep 5",
                "Spinner 1 is turning again.",
                "board: THE FURNACES | 4 of 4 turning | " + SIPHON_1 + " | " + SIPHON_2 + " | Electrolyzer 1  42%, 128 rpm | Spinner 1  17%, 64 rpm",
                "sleep 5",
                "Electrolyzer 1 is gone.",
                "board: THE FURNACES | 3 of 3 turning | " + SIPHON_1 + " | " + SIPHON_2 + " | Spinner 1  17%, 64 rpm",
                "sleep 5",
                "Siphon 3 is on the network, turning.",
                "board: THE FURNACES | 4 of 4 turning | " + SIPHON_1 + " | " + SIPHON_2 + " | Siphon 3  16 rpm, density 0.30, 2 waiting | Spinner 1  17%, 64 rpm",
                "sleep 5"), result.out(), "a look that changes nothing writes nothing, a shaft turning the other way is turning, and a new machine takes the next number");
    }

    @Test
    void furnacesLeavesOutAMachineThatGoesWhileItIsBeingReadAndSaysItIsGone() throws IOException {
        LuaRun.Result result = furnaces("""
                __steps = { function() __machines[1].broken = true end }
                """);
        assertTrue(ctrlT(result), result.error());
        assertEquals(List.of(
                "The Furnaces: 4 machines, 3 turning. Writing the board every 5 seconds. Hold Ctrl+T to stop.",
                "board: THE FURNACES | 3 of 4 turning | " + SIPHON_1 + " | " + SIPHON_2 + " | Electrolyzer 1  42%, 128 rpm | Spinner 1  still",
                "sleep 5",
                "Siphon 1 is gone.",
                "board: THE FURNACES | 2 of 3 turning | " + SIPHON_2 + " | Electrolyzer 1  42%, 128 rpm | Spinner 1  still",
                "sleep 5"), result.out());
    }

    @Test
    void furnacesSaysSoOnTheBoardWhenEveryMachineIsGone() throws IOException {
        LuaRun.Result result = furnaces("""
                __steps = { function() __machines = {} end }
                """);
        assertTrue(ctrlT(result), result.error());
        assertEquals(List.of("Siphon 1 is gone.", "Siphon 2 is gone.", "Electrolyzer 1 is gone.", "Spinner 1 is gone.", "board: THE FURNACES | Nothing here to count.", "sleep 5"),
                result.out().subList(3, 9));
    }

    @Test
    void furnacesNeedsAProjectorAndAtLeastOneMachineToStart() throws IOException {
        assertEquals(List.of("ERR: furnaces: no Holo Projector on this network"), furnaces("__board = nil").out());
        assertEquals(List.of("ERR: furnaces: no Cloud Siphon, Electrolyzer or Spinner on this network"), furnaces("__machines = {}").out());
    }

    @Test
    void furnacesLooksEveryFiveSecondsOrTheNumberOfSecondsItIsGiven() throws IOException {
        assertEquals("sleep 5", furnaces("").out().get(2));
        LuaRun.Result thirty = furnaces("", "30");
        assertEquals("sleep 30", thirty.out().get(2));
        assertTrue(thirty.out().get(0).contains("every 30 seconds"), thirty.out().get(0));
        LuaRun.Result nonsense = furnaces("", "0");
        assertEquals("sleep 1", nonsense.out().get(2), "a nonsense interval is held to a second");
        assertTrue(nonsense.out().get(0).contains("every 1 second."), nonsense.out().get(0));
    }

    private static final String LEDGER_FILE = FOUND + "ship/3/ledger.lua";

    /**
     * Stores on a network: {@code __store(name, items)} adds one (slot to {@code name, count}), {@code __stores[name].dark = true} is one that is found but
     * does not answer {@code list}, and {@code __stores[name] = nil} is one that left. Each {@code sleep} runs the next of {@code __steps}, which change the
     * stores as time would; when they run out it adds the lines the book holds to the output and ends as Ctrl+T does.
     */
    private static final String LEDGER = """
            __stores, __book = {}, {}
            local function wrap(name)
              return { __name = name, list = function()
                local store = __stores[name]
                if store.dark then error("The peripheral went away", 0) end
                if store.ctrlT then error("Terminated", 0) end
                local held = {}
                for slot, stack in pairs(store.items) do held[slot] = { name = stack.name, count = stack.count } end
                return held
              end }
            end
            peripheral = {
              find = function(kind)
                if kind ~= "inventory" then return nil end
                local names, found = {}, {}
                for name in pairs(__stores) do names[#names + 1] = name end
                table.sort(names)
                for _, name in ipairs(names) do found[#found + 1] = wrap(name) end
                return unpack(found)
              end,
              getName = function(store) return store.__name end,
            }
            fs = { open = function(path, mode)
              if path ~= "/ledger.log" or mode ~= "a" then error("the book is /ledger.log, appended to: " .. path .. " " .. mode) end
              return { writeLine = function(line) __book[#__book + 1] = line end, close = function() end }
            end }
            os = os or {}
            os.day = function() return 7 end
            __steps = {}
            function sleep(seconds)
              __out[#__out + 1] = "sleep " .. seconds
              local step = table.remove(__steps, 1)
              if not step then
                for _, line in ipairs(__book) do __out[#__out + 1] = "book: " .. line end
                error("Terminated", 0)
              end
              step()
            end
            function __store(name, items) __stores[name] = { items = items or {} } end
            function __stack(name, count) return { name = name, count = count } end
            """;

    private static LuaRun.Result ledger(String setup, String... args) throws IOException {
        return LuaRun.run(PERIPHERALS + LEDGER + setup, "ledger.lua", Files.readString(ROOT.resolve(LEDGER_FILE)), args);
    }

    @Test
    void theLedgerSaysWhatWentOutAndWhatCameInAndWritesEachLineInTheBookWithTheDay() throws IOException {
        LuaRun.Result result = ledger("""
                __store("left", { [1] = __stack("minecraft:emerald", 64), [2] = __stack("minecraft:stick", 10) })
                __store("right")
                __steps = {
                  function() end,
                  function() __stores.left.items[2] = nil; __stores.right.items[1] = __stack("minecraft:stick", 10) end,
                  function() __stores.left.items[1] = nil; __stores.right.items[2] = __stack("minecraft:oak_log", 12) end,
                  function() __stores.right.items[3] = __stack("minecraft:stick", 5) end,
                  function() __stores.right.items[2].count = 8 end,
                  function()
                    __stores.left.items[1] = __stack("create:iron_sheet", 2)
                    __stores.right.items[1] = nil
                    __stores.right.items[2] = nil
                    __stores.right.items[4] = __stack("minecraft:apple", 1)
                  end,
                }
                """);
        assertTrue(ctrlT(result), result.error());
        String traded = "Traded. Out: emerald 64. In: oak_log 12.";
        String in = "In: stick 5.";
        String out = "Out: oak_log 4.";
        String many = "Traded. Out: oak_log 8, stick 10. In: apple 1, iron_sheet 2.";
        assertEquals(List.of("The Ledger: 2 stores, 74 items of 2 kinds. Looking every 10 seconds. Hold Ctrl+T to stop.",
                "sleep 10", "sleep 10",
                "sleep 10", traded,
                "sleep 10", in,
                "sleep 10", out,
                "sleep 10", many,
                "sleep 10",
                "book: Day 7. " + traded, "book: Day 7. " + in, "book: Day 7. " + out, "book: Day 7. " + many), result.out(),
                "a stack that moved between two stores changed no total and made no line; a sale and a purchase in one look are one trade, and what is named is sorted by the name it shows, without its mod");
    }

    @Test
    void theLedgerSaysAStoreThatJoinedWentDarkOrLeftAndStartsTheCountAgainRatherThanCallItASale() throws IOException {
        LuaRun.Result result = ledger("""
                __store("left", { [1] = __stack("minecraft:emerald", 64) })
                __store("right", { [1] = __stack("minecraft:stick", 10) })
                __steps = {
                  function() __stores.right.dark = true end,
                  function() __stores.right.dark = nil end,
                  function() __store("top", { [1] = __stack("minecraft:oak_log", 12) }) end,
                  function() __stores.top.items[1] = nil end,
                  function() __stores.left = nil; __stores.right = nil; __stores.top = nil end,
                  function() __store("left", { [1] = __stack("minecraft:emerald", 3) }) end,
                }
                """);
        assertTrue(ctrlT(result), result.error());
        List<String> lines = result.out().stream().filter(line -> !line.startsWith("sleep ") && !line.startsWith("book: ")).toList();
        assertEquals(List.of("The Ledger: 2 stores, 74 items of 2 kinds. Looking every 10 seconds. Hold Ctrl+T to stop.",
                "The stores changed: now 1 store.",
                "The stores changed: now 2 stores.",
                "The stores changed: now 3 stores.",
                "Out: oak_log 12.",
                "The stores are gone.",
                "The stores changed: now 1 store."), lines,
                "a store that stopped answering took its stock out of the look, not out of the world, and one that came back or joined brought it in, so neither is a trade; a real sale after the count began again is one");
        assertEquals(6, result.out().stream().filter(line -> line.startsWith("book: ")).count(), "every line but the header is in the book");
    }

    @Test
    void theLedgerSaysSoWhenNothingOnTheNetworkHoldsItems() throws IOException {
        assertEquals(List.of("ERR: ledger: no chest or other inventory on this network"), ledger("").out());
        LuaRun.Result dark = ledger("__store(\"left\", { [1] = __stack(\"minecraft:stick\", 1) }); __stores.left.dark = true");
        assertNull(dark.error(), "it ends itself, and does not wait for Ctrl+T");
        assertEquals(List.of("ERR: ledger: no chest or other inventory on this network"), dark.out(), "a store that does not answer is no store");
    }

    @Test
    void theLedgerLooksEverySecondsItIsGivenAndHoldsANonsenseNumberToTheDefaultOrTheSecond() throws IOException {
        String store = "__store(\"left\", { [1] = __stack(\"minecraft:stick\", 1) })";
        String header = "The Ledger: 1 store, 1 item of 1 kind. Looking every %s. Hold Ctrl+T to stop.";
        assertEquals(List.of(header.formatted("10 seconds"), "sleep 10"), ledger(store).out());
        assertEquals(List.of(header.formatted("30 seconds"), "sleep 30"), ledger(store, "30").out());
        assertEquals(List.of(header.formatted("1 second"), "sleep 1"), ledger(store, "0").out(), "a nonsense interval is held to a second");
        assertEquals(List.of(header.formatted("10 seconds"), "sleep 10"), ledger(store, "abc").out());
        assertEquals(List.of(header.formatted("2 seconds"), "sleep 2"), ledger(store, "2.7").out(), "seconds are whole");
    }

    @Test
    void theLedgerSaysNothingWhenTheTotalsDoNotChange() throws IOException {
        LuaRun.Result result = ledger("""
                __store("left", { [1] = __stack("minecraft:emerald", 64) })
                __store("right", { [1] = __stack("minecraft:emerald", 8) })
                __steps = {
                  function() __stores.left.items[1].count = 40; __stores.right.items[1].count = 32 end,
                  function() __stores.right.items[2] = __stack("minecraft:emerald", 8); __stores.left.items[1].count = 32 end,
                }
                """);
        assertTrue(ctrlT(result), result.error());
        assertEquals(List.of("The Ledger: 2 stores, 72 items of 1 kind. Looking every 10 seconds. Hold Ctrl+T to stop.", "sleep 10", "sleep 10", "sleep 10"), result.out(),
                "emeralds moved between chests and between slots are still the same 72 emeralds, and the book stays empty");
    }

    private static final String BRIDGE_FILE = FOUND + "ship/5/bridge.lua";
    private static final String VR_MODULE_FILE = "src/main/resources/data/computercraft/lua/rom/modules/main/vr.lua";

    /** {@code require "vr"} as a computer does it, from the ROM's own file: the program gets the module the mod ships, not a copy. */
    private static String requireVr() throws IOException {
        return "__vr = [==[" + Files.readString(ROOT.resolve(VR_MODULE_FILE)) + "]==]\n"
                + "function require(name) assert(name == \"vr\", name); return (loadstring or load)(__vr, \"vr\")() end\n";
    }

    /**
     * A Helm and a Holo Projector for the bridge board. The Helm is a vessel called Wanderer with a pilot, four thrusters, a black hole, an orbit and a
     * dock found by tests that set them ({@code __holes}, {@code __orbit}, {@code __approach}, {@code __autopilot}), and every table its functions
     * give is a global a test changes between looks. The projector notes each board written in the output. {@code sleep} notes itself, then runs
     * the next scripted step, and with none left is Ctrl+T.
     */
    private static final String BRIDGE = """
            __steps = {}
            __vessel = "Wanderer"
            __docked, __dockedTo, __pilot, __input, __lost, __parked = false, nil, "Ada", nil, false, false
            __thrusters = 4
            __supplies = { fuel = 60, fuelCapacity = 100, energy = 9000, energyCapacity = 12000 }
            __velocity = { surge = 8, sway = 0, heave = 0, speed = 12.34 }
            __attitude = { pitch = 0, roll = 0, heading = 270 }
            __autopilot, __holes, __orbit, __approach = nil, {}, nil, nil
            __g = { reading = 0, load = 0, limit = 10 }
            __helm = {
              isOnShip = function() return __onShip ~= false end,
              isDocked = function() return __docked end,
              getDockedTo = function() return __dockedTo end,
              getPilot = function() return __pilot end,
              getInput = function() return __input end,
              isHoldingAfterScriptLoss = function() return __lost end,
              isParked = function() return __parked end,
              getVesselName = function() return __vessel end,
              getVelocity = function() return __velocity end,
              getAttitude = function() return __attitude end,
              getThrusterCount = function() return __thrusters end,
              getSupplies = function() return __supplies end,
              getAutopilot = function() return __autopilot end,
              getBlackHoles = function() return __holes end,
              getOrbit = function() return __orbit end,
              getApproach = function() return __approach end,
              getG = function() return __g end,
            }
            __size = { 8, 48 }
            __board = {
              getSize = function() return __size[1], __size[2] end,
              setLines = function(lines) __out[#__out + 1] = "board: " .. table.concat(lines, " | ") end,
            }
            __devices["void_reclaimer:helm"] = __helm
            __devices["void_reclaimer:holo_projector"] = __board
            function sleep(seconds)
              __out[#__out + 1] = "sleep " .. seconds
              local step = table.remove(__steps, 1)
              if not step then error("Terminated", 0) end
              step()
            end
            """;

    private static final String BRIDGE_FIRST = "Writing the board every 2 seconds. Hold Ctrl+T to stop.";
    private static final String BRIDGE_BOARD = "board: THE BRIDGE: Wanderer | Flown by Ada | Speed 12.3 blocks/s, heading 270 (west) | 4 thrusters: fuel 60%, energy 75%";

    private static LuaRun.Result bridge(String setup, String... args) throws IOException {
        return LuaRun.run(PERIPHERALS + requireVr() + BRIDGE + setup, "bridge.lua", Files.readString(ROOT.resolve(BRIDGE_FILE)), args);
    }

    private static List<String> board(LuaRun.Result result) {
        return result.out().stream().filter(line -> line.startsWith("board: ")).toList();
    }

    @Test
    void bridgeWritesTheBoardAndWritesAgainOnlyWhenALineChanges() throws IOException {
        LuaRun.Result result = bridge("""
                __steps = {
                  function() end,
                  function() __velocity.speed = 20.06; __attitude.heading = 358 end,
                  function() __supplies.fuel = 59.6 end,
                }
                """);
        assertTrue(ctrlT(result), "it never ends but by Ctrl+T, which CC raises as Terminated: " + result.error());
        assertEquals(List.of(
                BRIDGE_FIRST,
                BRIDGE_BOARD,
                "sleep 2",
                "sleep 2",
                "board: THE BRIDGE: Wanderer | Flown by Ada | Speed 20.1 blocks/s, heading 358 (north) | 4 thrusters: fuel 60%, energy 75%",
                "sleep 2",
                "sleep 2"), result.out(), "a look that changes nothing a line says writes nothing: fuel 59.6 is still 60%");
    }

    @Test
    void bridgeSaysHowHardTheHullIsPulledAgainstTheLoadItHoldsAndWhenToEaseOff() throws IOException {
        // Under the line the pull is a line of its own, right under the supplies; over four fifths of the limit it says to ease off.
        assertEquals(BRIDGE_BOARD + " | G 2.3, load 1.2 of 10",
                board(bridge("__g = { reading = 2.34, load = 1.2, limit = 10 }")).get(0));
        assertEquals(BRIDGE_BOARD + " | G 9.0, load 8.0 of 10, ease off",
                board(bridge("__g = { reading = 9.04, load = 8.0, limit = 10 }")).get(0));
        // With wear off the limit is 0: the pull and the load, and no "of".
        assertEquals(BRIDGE_BOARD + " | G 4.0, load 3.0",
                board(bridge("__g = { reading = 4.0, load = 3.0, limit = 0 }")).get(0));
        // The load still cooling after the pull has stopped is worth a line; both under a twentieth of a g are not.
        assertEquals(BRIDGE_BOARD + " | G 0.0, load 0.5 of 10", board(bridge("__g = { reading = 0.0, load = 0.5, limit = 10 }")).get(0));
        assertEquals(BRIDGE_BOARD, board(bridge("__g = { reading = 0.04, load = 0.04, limit = 10 }")).get(0));
    }

    @Test
    void bridgeKeepsTheGLineAheadOfTheAutopilotAndOffAFullBoard() throws IOException {
        String board = board(bridge("__g = { reading = 1.0, load = 1.0, limit = 10 }; __autopilot = { command = \"holdPosition\", x = 1, y = 2, z = 3 }")).get(0);
        String[] rows = board.substring("board: ".length()).split(" \\| ");
        assertEquals("G 1.0, load 1.0 of 10", rows[4]);
        assertTrue(rows[5].startsWith("Autopilot: "), "the autopilot line comes after the G line: " + board);
    }

    @Test
    void bridgeNamesTheCompassWayAndTheVesselItIsFlyingAndDropsTheNameWithNone() throws IOException {
        assertEquals("board: THE BRIDGE | Flown by Ada | Speed 12.3 blocks/s, heading 270 (west) | 4 thrusters: fuel 60%, energy 75%",
                board(bridge("__vessel = nil")).get(0));
        String[] ways = { "0", "north", "44", "northeast", "90", "east", "135", "southeast", "180", "south", "225", "southwest", "270", "west", "315", "northwest", "359", "north", "-90", "west" };
        for (int i = 0; i < ways.length; i += 2) {
            String written = board(bridge("__attitude.heading = " + ways[i])).get(0);
            assertTrue(written.contains("(" + ways[i + 1] + ")"), "a nose at " + ways[i] + " degrees is " + ways[i + 1] + ": " + written);
        }
    }

    @Test
    void bridgeSaysWhoHasTheHelmInTheOrderThatDecidesIt() throws IOException {
        assertEquals("Flown by Ada", board(bridge("")).get(0).split(" \\| ")[1]);
        assertEquals("Docked to Haven", board(bridge("__docked = true; __dockedTo = 'Haven'")).get(0).split(" \\| ")[1], "a clamp outranks a pilot");
        assertEquals("Docked", board(bridge("__docked = true")).get(0).split(" \\| ")[1], "a station with no name is still a station");
        assertEquals("Flown by a computer", board(bridge("__pilot = nil; __input = { surge = 1 }")).get(0).split(" \\| ")[1]);
        assertEquals("Flown by Ada", board(bridge("__input = { surge = 1 }")).get(0).split(" \\| ")[1], "a pilot outranks a script, as the Helm has it");
        assertEquals("Holding still: its computer was lost", board(bridge("__pilot = nil; __lost = true; __parked = true")).get(0).split(" \\| ")[1]);
        assertEquals("Parked, nobody at the Helm", board(bridge("__pilot = nil; __parked = true")).get(0).split(" \\| ")[1]);
        assertEquals("Nobody at the Helm", board(bridge("__pilot = nil")).get(0).split(" \\| ")[1]);
    }

    @Test
    void bridgeSaysTheThrustersAndLeavesOutASupplyThatTheyDoNotHold() throws IOException {
        assertEquals("No thrusters", board(bridge("__thrusters = 0")).get(0).split(" \\| ")[3]);
        assertEquals("1 thruster: fuel 60%", board(bridge("__thrusters = 1; __supplies.energyCapacity = 0")).get(0).split(" \\| ")[3]);
        assertEquals("4 thrusters: energy 75%", board(bridge("__supplies.fuelCapacity = 0")).get(0).split(" \\| ")[3]);
        assertEquals("4 thrusters", board(bridge("__supplies.fuelCapacity = 0; __supplies.energyCapacity = 0")).get(0).split(" \\| ")[3]);
    }

    @Test
    void bridgeTellsTheAutopilotTheBlackHoleTheOrbitAndTheDockWhenThereIsOneAndLeavesThemOffWhenThereIsNot() throws IOException {
        assertEquals(4, board(bridge("")).get(0).split(" \\| ").length, "a bare ship has the four lines and no more");
        assertEquals("board: THE BRIDGE: Wanderer | Flown by Ada | Speed 12.3 blocks/s, heading 270 (west) | 4 thrusters: fuel 60%, energy 75% | "
                + "Autopilot: hold position at 1,200, 64, -30 | Black hole: small, 540 blocks off, reach 900 | "
                + "Orbit: lap 4 minutes, closest 30, edge 12 | Dock: Haven, 40 blocks out, ready", board(bridge("""
                __autopilot = { command = "holdPosition", x = 1200.4, y = 64, z = -30 }
                __holes = { { kind = "void_reclaimer:small", x = 0, y = 0, z = 0, edge = 12, reach = 900, distance = 540.4 }, { kind = "void_reclaimer:large", edge = 90, reach = 4000, distance = 9000 } }
                __orbit = { kind = "void_reclaimer:small", edge = 12, reach = 900, bound = true, period = 270, periapsis = 30, radialSpeed = 0 }
                __approach = { station = "Haven", distance = 39.6, ready = true, powered = true, faceClear = true }
                """)).get(0), "the nearest black hole is the first of the list");
    }

    @Test
    void bridgeReadsTheAutopilotsCommandInWordsAndItsNumbersAsAWayOrASpot() throws IOException {
        assertEquals("Autopilot: face direction along 0.6, 0.0, -0.8", board(bridge("__autopilot = { command = 'faceDirection', x = 0.6, y = 0, z = -0.8 }")).get(0).split(" \\| ")[4]);
        assertEquals("Autopilot: face velocity", board(bridge("__autopilot = { command = 'faceVelocity' }")).get(0).split(" \\| ")[4]);
        assertEquals("Autopilot: match velocity", board(bridge("__autopilot = { command = 'matchVelocity' }")).get(0).split(" \\| ")[4]);
        assertEquals("Autopilot: approach dock", board(bridge("__autopilot = { command = 'approachDock' }")).get(0).split(" \\| ")[4]);
    }

    @Test
    void bridgeSaysAnOrbitThatIsNotBoundAndOneThatCrossesTheEdge() throws IOException {
        String setup = "__orbit = { kind = 'void_reclaimer:small', edge = 12, reach = 900, bound = %s, period = 45, periapsis = %s, radialSpeed = %s }";
        assertEquals("Orbit: lap 45 seconds, closest 30, edge 12", board(bridge(setup.formatted("true", "30", "0"))).get(0).split(" \\| ")[4]);
        assertEquals("Orbit: lap 45 seconds, closest 5, INSIDE edge 12", board(bridge(setup.formatted("true", "5", "0"))).get(0).split(" \\| ")[4]);
        assertEquals("Orbit: falling in, closest 5, INSIDE edge 12", board(bridge(setup.formatted("false", "5", "-2"))).get(0).split(" \\| ")[4]);
        assertEquals("Orbit: leaving, closest 30, edge 12", board(bridge(setup.formatted("false", "30", "3"))).get(0).split(" \\| ")[4]);
    }

    @Test
    void bridgeSaysWhyTheDockIsNotReady() throws IOException {
        String setup = "__approach = { distance = 8, ready = %s, powered = %s, faceClear = %s }";
        assertEquals("Dock: a clamp, 8 blocks out, ready", board(bridge(setup.formatted("true", "true", "true"))).get(0).split(" \\| ")[4], "a clamp with no name is a clamp");
        assertEquals("Dock: a clamp, 8 blocks out, no signal", board(bridge(setup.formatted("false", "false", "true"))).get(0).split(" \\| ")[4]);
        assertEquals("Dock: a clamp, 8 blocks out, face blocked", board(bridge(setup.formatted("false", "true", "false"))).get(0).split(" \\| ")[4]);
        assertEquals("Dock: a clamp, 8 blocks out, not lined up", board(bridge(setup.formatted("false", "true", "true"))).get(0).split(" \\| ")[4]);
        assertEquals("Dock: a clamp, 1 block out, ready", board(bridge("__approach = { distance = 0.6, ready = true, powered = true, faceClear = true }")).get(0).split(" \\| ")[4]);
    }

    @Test
    void bridgeSaysABlackHoleWithNoDistanceWhenTheShipIsGone() throws IOException {
        assertEquals("Black hole: small, reach 900", board(bridge("__holes = { { kind = 'void_reclaimer:small', edge = 12, reach = 900 } }")).get(0).split(" \\| ")[4]);
    }

    @Test
    void bridgeKeepsEachLineToTheBoardsWidthAndDropsTheLinesItHasNoRowFor() throws IOException {
        LuaRun.Result result = bridge("""
                __vessel = "A very long vessel name indeed"
                __size = { 3, 20 }
                """);
        assertEquals(List.of("board: THE BRIDGE: A very l | Flown by Ada | Speed 12.3 blocks/s,"), board(result), "a line is cut to the width and the lines past the rows are left off");
    }

    @Test
    void bridgeWritesEveryTwoSecondsOrTheNumberOfSecondsItIsGiven() throws IOException {
        assertEquals(List.of(BRIDGE_FIRST, BRIDGE_BOARD, "sleep 2"), bridge("").out());
        assertEquals("sleep 10", bridge("", "10").out().get(2));
        assertEquals("sleep 1", bridge("", "0").out().get(2), "a nonsense interval is held to a second");
        assertEquals("Writing the board every 1 second. Hold Ctrl+T to stop.", bridge("", "0").out().get(0));
        assertEquals("Writing the board every 2 seconds. Hold Ctrl+T to stop.", bridge("", "slowly").out().get(0), "a word that is not a number is the default");
    }

    @Test
    void bridgeSaysSoWhenThereIsNoHelmNoShipOrNoHoloProjector() throws IOException {
        LuaRun.Result noHelm = bridge("__devices['void_reclaimer:helm'] = nil");
        assertNull(noHelm.error());
        assertEquals(List.of("ERR: bridge: no Helm found. Put this computer beside one, or on its wired network."), noHelm.out());
        LuaRun.Result noShip = bridge("__onShip = false");
        assertNull(noShip.error());
        assertEquals(List.of("ERR: bridge: this Helm is not built into a ship, so there is no bridge to read."), noShip.out());
        LuaRun.Result noBoard = bridge("__devices['void_reclaimer:holo_projector'] = nil");
        assertNull(noBoard.error());
        assertEquals(List.of("ERR: bridge: no Holo Projector on this network"), noBoard.out());
    }

    @Test
    void bridgeStopsAndSaysSoWhenTheHelmGoesAwayYetCtrlTStillEndsItWhereverItLands() throws IOException {
        LuaRun.Result gone = bridge("""
                __steps = { function() __helm.getVelocity = function() error("peripheral is not attached", 0) end end }
                """);
        assertNull(gone.error(), "it ends itself: " + gone.error());
        assertEquals(List.of(BRIDGE_FIRST, BRIDGE_BOARD, "sleep 2", "board: THE BRIDGE | The Helm is gone.", "ERR: bridge: the Helm went away (peripheral is not attached)"), gone.out());
        LuaRun.Result terminated = bridge("""
                __steps = { function() __helm.getVelocity = function() error("Terminated", 0) end end }
                """);
        assertTrue(ctrlT(terminated), "a Ctrl+T that lands inside a Helm call still ends the program: " + terminated.error());
        assertEquals(List.of(BRIDGE_FIRST, BRIDGE_BOARD, "sleep 2"), terminated.out());
    }

    private static LuaRun.Result vrProbe(String code) throws IOException {
        return LuaRun.run(PERIPHERALS + requireVr(), "probe.lua", "local vr = require \"vr\"\n" + code);
    }

    @Test
    void theVrLibraryCountsGroupsAndTimesTheWayTheFoundScriptsDo() throws IOException {
        LuaRun.Result result = vrProbe("""
                print(vr.plural(1, "store"), vr.plural(0, "store"), vr.plural(2, "store"))
                print(vr.group(0), vr.group(999), vr.group(1000), vr.group(1234567.4), vr.group(-1234.6))
                print(vr.howLong(0), vr.howLong(1), vr.howLong(59.9), vr.howLong(60), vr.howLong(150))
                print(vr.percent(1, 4), vr.percent(1, 3), vr.percent(2, 3), vr.percent(0, 5), vr.percent(5, 5))
                print(vr.percent(3, 0), vr.percent(3, -1), vr.percent(3, nil))
                """);
        assertNull(result.error(), result.error());
        assertEquals(List.of(
                "1 store\t0 stores\t2 stores",
                "0\t999\t1,000\t1,234,567\t-1,235",
                "0 seconds\t1 second\t59 seconds\t1 minute\t2 minutes",
                "25%\t33%\t67%\t0%\t100%",
                "nil\tnil\tnil"), result.out());
    }

    @Test
    void requireVrGivesEachProgramTheSameLibraryTheRomHolds() throws IOException {
        LuaRun.Result result = vrProbe("""
                local names = {}
                for name in pairs(vr) do names[#names + 1] = name end
                table.sort(names)
                print(table.concat(names, " "))
                """);
        assertEquals(List.of("group howLong percent plural"), result.out(), "the library gives these four, and a program that wants another copies its own");
    }

    /**
     * Ctrl+T reaches a call that waits for the main thread as an error, and a {@code pcall} around the call takes it for the machine having gone
     * away (2026-11-15): the machine is left out and the program carries on to its next look, so the player holds Ctrl+T a second time. It ends the program.
     */
    @Test
    void furnacesEndsOnCtrlTThatLandsInsideAReadWhereAMachineThatWentIsOnlyLeftOut() throws IOException {
        LuaRun.Result result = furnaces("""
                __steps = { function() __machines[2].ctrlT = true end }
                """);
        assertTrue(ctrlT(result), result.error());
        assertEquals(List.of(
                "The Furnaces: 4 machines, 3 turning. Writing the board every 5 seconds. Hold Ctrl+T to stop.",
                "board: THE FURNACES | 3 of 4 turning | " + SIPHON_1 + " | " + SIPHON_2 + " | Electrolyzer 1  42%, 128 rpm | Spinner 1  still",
                "sleep 5"), result.out(), "the look that Ctrl+T lands in ends the program: no board without the machine, and no second sleep");
    }

    @Test
    void ledgerEndsOnCtrlTThatLandsInsideALookWhereAStoreThatWentIsOnlyLeftOut() throws IOException {
        LuaRun.Result result = ledger("""
                __store("left", { [1] = __stack("minecraft:emerald", 64) })
                __store("right", { [1] = __stack("minecraft:stick", 10) })
                __steps = { function() __stores.right.ctrlT = true end }
                """);
        assertTrue(ctrlT(result), result.error());
        assertEquals(List.of(
                "The Ledger: 2 stores, 74 items of 2 kinds. Looking every 10 seconds. Hold Ctrl+T to stop.",
                "sleep 10"), result.out(), "the look that Ctrl+T lands in ends the program: no 'stores changed' line, and no second sleep");
    }

    private static final String AUTORUN_FILE = "src/main/resources/data/computercraft/lua/rom/autorun/void_reclaimer.lua";

    /** The stand-in shell the autorun file sets its completions on, and {@code ask}, which prints what a completion offers (or "nothing" when it gives none). */
    private static final String COMPLETIONS = """
            __completions = {}
            shell = { setCompletionFunction = function(path, fn) __completions[path] = fn end }
            function ask(path, index, text, ...)
              local result = __completions[path](shell, index, text, { ... })
              print(result and ("[" .. table.concat(result, "|") .. "]") or "nothing")
            end
            """;

    /** Runs the ROM's autorun file as CC does as a computer starts, then {@code driver}, which asks the completions it set. */
    private static List<String> completions(String driver) throws IOException {
        LuaRun.Result result = LuaRun.run(COMPLETIONS, "void_reclaimer.lua", Files.readString(ROOT.resolve(AUTORUN_FILE)) + "\n" + driver);
        assertNull(result.error(), "the autorun file and the driver run to the end");
        return result.out();
    }

    @Test
    void theAutorunFileSetsTheCompletionOfVrMineAndAssistAndNothingElse() throws IOException {
        assertEquals(List.of("rom/programs/assist.lua rom/programs/mine.lua rom/programs/vr.lua"), completions("""
                local paths = {}
                for path in pairs(__completions) do paths[#paths + 1] = path end
                table.sort(paths)
                print(table.concat(paths, " "))
                """), "CC finds a completion by the program's path in the ROM");
    }

    @Test
    void vrCompletesItsCommandsAndWhatIsLeftToTypeOfEach() throws IOException {
        assertEquals(List.of(
                "[survey |vessels |dock |mine |status |here |goto |intercept |assist |help ]",
                "[urvey |tatus ]",
                "[ine ]",
                "[re |lp ]",
                "[ ]",
                "[]",
                "[oto ]",
                "[ntercept ]"), completions("""
                local vr = "rom/programs/vr.lua"
                ask(vr, 1, "", "vr")
                ask(vr, 1, "s", "vr")
                ask(vr, 1, "m", "vr")
                ask(vr, 1, "he", "vr")
                ask(vr, 1, "status", "vr")
                ask(vr, 1, "x", "vr")
                ask(vr, 1, "g", "vr")
                ask(vr, 1, "i", "vr")
                """), "each word that starts with what is typed, the rest of it and a space; a word typed whole gives the space; nothing matches nothing");
    }

    @Test
    void vrMineCompletesTheWayTheTurtleFacesAndTheOtherCommandsCompleteNothing() throws IOException {
        assertEquals(List.of(
                "[orth ]",
                "[north |east |south |west ]",
                "[ast ]",
                "nothing",
                "nothing"), completions("""
                local vr = "rom/programs/vr.lua"
                ask(vr, 2, "n", "vr", "mine")
                ask(vr, 3, "", "vr", "mine", "iron")
                ask(vr, 4, "e", "vr", "mine", "iron", "20")
                ask(vr, 2, "n", "vr", "survey")
                ask(vr, 2, "", "vr", "dock")
                """), "only mine's arguments are completed, past the command");
    }

    @Test
    void assistCompletesItsCommandsAndTheModelAndVoiceTheyTake() throws IOException {
        assertEquals(List.of(
                "[new |key |model |voice |budget |help ]",
                "[oice ]",
                "[haiku |sonnet ]",
                "[log |chat ]",
                "[hat ]",
                "[off ]",
                "nothing"), completions("""
                local assist = "rom/programs/assist.lua"
                ask(assist, 1, "", "assist")
                ask(assist, 1, "v", "assist")
                ask(assist, 2, "", "assist", "model")
                ask(assist, 2, "", "assist", "voice")
                ask(assist, 2, "c", "assist", "voice")
                ask(assist, 2, "", "assist", "budget")
                ask(assist, 2, "", "assist", "key")
                """), "the commands, then the models after model, the voices after voice and off after budget; key takes none");
    }

    @Test
    void mineCompletesTheWayTheTurtleFacesInAnyPlaceAfterItsWord() throws IOException {
        assertEquals(List.of(
                "[north |east |south |west ]",
                "[outh ]",
                "[ ]",
                "[]"), completions("""
                local mine = "rom/programs/mine.lua"
                ask(mine, 1, "", "mine")
                ask(mine, 3, "s", "mine", "iron", "20")
                ask(mine, 3, "west", "mine", "iron", "20")
                ask(mine, 1, "iron", "mine")
                """), "the four directions, the rest of one, a whole one gives its space, and a word that is no direction gives nothing");
    }

    /**
     * A Helm with a vessel that may or may not be in range: {@code __near} is the name of the one {@code matchVelocity} would find (nil: none, ""
     * a vessel with no name), {@code __command} what {@code getAutopilot} reads. Each call that changes the Helm is written to the output.
     */
    private static final String FORMATION = """
            __steps = {}
            __pilot = nil
            __docked = false
            __near = nil
            __command = nil
            local function note(name)
              return function() __out[#__out + 1] = "helm: " .. name end
            end
            __devices["void_reclaimer:helm"] = {
              isOnShip = function() return true end,
              getPilot = function() return __pilot end,
              isDocked = function() return __docked end,
              getAutopilot = function() return __command end,
              matchVelocity = function()
                __out[#__out + 1] = "helm: matchVelocity"
                if __near == nil then return false end
                __command = { command = "matchVelocity", serial = 1, vessel = __near }
                return true
              end,
              clearAutopilot = function() __out[#__out + 1] = "helm: clearAutopilot"; __command = nil end,
              clearInput = note("clearInput"),
            }
            function sleep()
              local step = table.remove(__steps, 1)
              if not step then error("Terminated", 0) end
              step()
            end
            """;

    private static LuaRun.Result formation(String setup, String... args) throws IOException {
        return LuaRun.run(PERIPHERALS + FORMATION + setup, "formation.lua", Files.readString(ROOT.resolve(FORMATION_FILE)), args);
    }

    private static final String FORMATION_FIRST = "Keeping pace with the nearest vessel, looking every 2 seconds. Hold Ctrl+T to stop.";

    @Test
    void formationFindsALeadKeepsPaceSaysWhenItIsLostLooksForAnotherAndLetsGoOnCtrlT() throws IOException {
        LuaRun.Result result = formation("""
                __steps = {
                  function() end,
                  function() __near = "Lead" end,
                  function() end,
                  function() __command = nil; __near = nil end,
                  function() __near = "Wing" end,
                }
                """);
        assertTrue(ctrlT(result), "it never ends but by Ctrl+T, which CC raises as Terminated: " + result.error());
        assertEquals(List.of(
                FORMATION_FIRST,
                "helm: matchVelocity",
                "No other vessel in range: looking.",
                "helm: matchVelocity",
                "helm: matchVelocity",
                "Keeping pace with Lead.",
                "helm: matchVelocity",
                "Lost Lead: it is out of range or gone. Looking for another.",
                "helm: matchVelocity",
                "Keeping pace with Wing.",
                "helm: clearAutopilot",
                "helm: clearInput"), result.out());
    }

    @Test
    void formationAsksOnlyOnceWhileItsMatchStandsAndSaysTheSameLeadOnce() throws IOException {
        LuaRun.Result result = formation("""
                __near = "Lead"
                __steps = { function() end, function() end, function() end }
                """);
        assertTrue(ctrlT(result), result.error());
        assertEquals(List.of(
                FORMATION_FIRST,
                "helm: matchVelocity",
                "Keeping pace with Lead.",
                "helm: clearAutopilot",
                "helm: clearInput"), result.out(), "four looks, one request: a standing match is not asked for again, nor said again");
    }

    @Test
    void formationNamesALeadWithNoNameAndWaitsOutAPilotAndAClampBeforeTakingTheHelm() throws IOException {
        LuaRun.Result result = formation("""
                __near = ""
                __pilot = "Ada"
                __steps = {
                  function() __pilot = nil; __docked = true end,
                  function() __docked = false end,
                }
                """);
        assertTrue(ctrlT(result), result.error());
        assertEquals(List.of(
                FORMATION_FIRST,
                "A pilot sits at the Helm: waiting for the chair to be empty.",
                "The ship is docked: waiting for the clamp to let go.",
                "helm: matchVelocity",
                "Keeping pace with a vessel with no name.",
                "helm: clearAutopilot",
                "helm: clearInput"), result.out(), "it asks for no match while a pilot sits or a clamp holds the ship");
    }

    @Test
    void formationLooksEveryTheSecondsAskedForAndNeverLessThanOne() throws IOException {
        assertEquals("Keeping pace with the nearest vessel, looking every 5 seconds. Hold Ctrl+T to stop.", formation("", "5").out().get(0));
        assertEquals("Keeping pace with the nearest vessel, looking every 1 second. Hold Ctrl+T to stop.", formation("", "0").out().get(0));
    }

    @Test
    void formationSaysSoWithNoHelmOrAHelmOnNoShip() throws IOException {
        LuaRun.Result none = LuaRun.run(PERIPHERALS, "formation.lua", Files.readString(ROOT.resolve(FORMATION_FILE)));
        assertEquals(List.of("ERR: formation: no Helm found. Put this computer beside one, or on its wired network."), none.out());
        LuaRun.Result loose = formation("__devices[\"void_reclaimer:helm\"].isOnShip = function() return false end");
        assertEquals(List.of("ERR: formation: this Helm is not built into a ship, so there is nothing to fly in line."), loose.out());
    }

    /** The one line of {@code fuel-gauge} that is broken on purpose, and what it should say: a Helm's function is called, not read. */
    private static final String FUEL_GAUGE_BROKEN = "local supplies = helm.getSupplies\n";
    private static final String FUEL_GAUGE_FIXED = "local supplies = helm.getSupplies()\n";

    private static String fuelGaugeSetup(double fuel, double energy) {
        return """
                __devices["void_reclaimer:helm"] = {
                  getSupplies = function() return { fuel = %s, fuelCapacity = 100, energy = %s, energyCapacity = 0 } end,
                }
                """.formatted(fuel, energy);
    }

    private static LuaRun.Result fuelGauge(String source, double fuel, double energy) {
        return LuaRun.run(PERIPHERALS + fuelGaugeSetup(fuel, energy), "fuel-gauge.lua", source);
    }

    /**
     * A script broken on purpose (CC track, item 11: "a few found scripts are broken on purpose, to fix"): the unfixed file and the same file
     * with its one broken line mended run side by side on CC's VM, so the break is the one the file's own comment points a player at and the
     * mend is the whole of it.
     */
    @Test
    void fuelGaugeIsBrokenOnPurposeInOneLineAndWorksOnceThatLineIsMended() throws IOException {
        String broken = Files.readString(ROOT.resolve(FUEL_GAUGE_FILE));
        assertEquals(1, broken.split(java.util.regex.Pattern.quote(FUEL_GAUGE_BROKEN), -1).length - 1, "the broken line is in the file once");
        LuaRun.Result unfixed = fuelGauge(broken, 62, 0);
        assertNotNull(unfixed.error(), "the file as found does not run");
        assertTrue(unfixed.error().contains("supplies") && unfixed.error().contains("function"), "the error names the supplies and the function a player forgot to call: " + unfixed.error());
        assertEquals(List.of(), unfixed.out(), "it says nothing before it breaks");
        String fixed = broken.replace(FUEL_GAUGE_BROKEN, FUEL_GAUGE_FIXED);
        assertEquals(2, fixed.length() - broken.length(), "the mend is a pair of brackets and nothing else");
    }

    @Test
    void fuelGaugeMendedSaysFuelAndEnergyInPlainWordsAndWarnsUnderAQuarter() throws IOException {
        String fixed = Files.readString(ROOT.resolve(FUEL_GAUGE_FILE)).replace(FUEL_GAUGE_BROKEN, FUEL_GAUGE_FIXED);
        LuaRun.Result plenty = fuelGauge(fixed, 62, 0);
        assertNull(plenty.error(), "mended, it runs");
        assertEquals(List.of("Fuel: 62 of 100 (62%)", "Energy: none aboard."), plenty.out());
        LuaRun.Result low = fuelGauge(fixed, 24, 0);
        assertEquals(List.of("Fuel: 24 of 100 (24%). Under a quarter: keep one correction back.", "Energy: none aboard."), low.out());
        LuaRun.Result edge = fuelGauge(fixed, 25, 0);
        assertEquals("Fuel: 25 of 100 (25%)", edge.out().get(0), "a quarter exactly is not under it");
    }

    /** The one word of {@code weather-note} that is broken on purpose: a type id is written with an underscore, not a hyphen. */
    private static final String WEATHER_NOTE_BROKEN = "peripheral.find(\"void_reclaimer:sky-sensor\")";
    private static final String WEATHER_NOTE_FIXED = "peripheral.find(\"void_reclaimer:sky_sensor\")";

    private static LuaRun.Result weatherNote(String source, String weather) {
        return LuaRun.run(PERIPHERALS + "__devices[\"void_reclaimer:sky_sensor\"] = { getWeather = function() return " + weather + " end }\n", "weather-note.lua", source);
    }

    /**
     * The second script broken on purpose, of another kind than {@code fuel-gauge}: this one does not crash, it says there is no Sky Sensor with one
     * in reach, because it asks for a misspelt type. The unfixed and the mended file run side by side, so the break is the one the file's own comment
     * points a player at and the mend is one character.
     */
    @Test
    void weatherNoteIsBrokenOnPurposeByAMisspeltTypeAndWorksOnceThatIsMended() throws IOException {
        String broken = Files.readString(ROOT.resolve(WEATHER_NOTE_FILE));
        assertEquals(1, broken.split(java.util.regex.Pattern.quote(WEATHER_NOTE_BROKEN), -1).length - 1, "the misspelt type is in the file once");
        LuaRun.Result unfixed = weatherNote(broken, "{ state = \"calm\", strength = 0, secondsLeft = 0 }");
        assertNull(unfixed.error(), "the file as found does not crash: it says there is nothing to read");
        assertEquals(List.of("ERR: weather-note: no Sky Sensor found. Put this computer beside one, or on its wired network."), unfixed.out(), "it denies a sensor that is in reach");
        String fixed = broken.replace(WEATHER_NOTE_BROKEN, WEATHER_NOTE_FIXED);
        assertEquals(broken.length(), fixed.length(), "the mend swaps one character for another");
        assertEquals(List.of("Calm: nothing in the sky."), weatherNote(fixed, "{ state = \"calm\", strength = 0, secondsLeft = 0 }").out());
    }

    @Test
    void weatherNoteMendedSaysWhatIsComingAndWhatIsHereInPlainWords() throws IOException {
        String fixed = Files.readString(ROOT.resolve(WEATHER_NOTE_FILE)).replace(WEATHER_NOTE_BROKEN, WEATHER_NOTE_FIXED);
        LuaRun.Result warning = weatherNote(fixed, "{ state = \"warning\", id = \"void_reclaimer:ion_storm\", strength = 0.6, secondsLeft = 45 }");
        assertNull(warning.error(), "mended, it runs");
        assertEquals(List.of("Warning: ion storm in 45 seconds, strength 60%."), warning.out());
        LuaRun.Result active = weatherNote(fixed, "{ state = \"active\", id = \"void_reclaimer:toxic_air\", strength = 0.25, secondsLeft = 300 }");
        assertEquals(List.of("Toxic air is here for 5 minutes more, strength 25%."), active.out());
        LuaRun.Result soon = weatherNote(fixed, "{ state = \"warning\", id = \"void_reclaimer:ion_storm\", strength = 1, secondsLeft = 1 }");
        assertEquals(List.of("Warning: ion storm in 1 second, strength 100%."), soon.out(), "one second is not plural");
        assertEquals(List.of("Warning: ion storm in 89 seconds, strength 100%."), weatherNote(fixed, "{ state = \"warning\", id = \"void_reclaimer:ion_storm\", strength = 1, secondsLeft = 89 }").out(), "under 90 it counts seconds");
        assertEquals(List.of("Warning: ion storm in 2 minutes, strength 100%."), weatherNote(fixed, "{ state = \"warning\", id = \"void_reclaimer:ion_storm\", strength = 1, secondsLeft = 90 }").out(), "from 90 it counts minutes");
    }

    /** The one line of {@code braking} that is broken on purpose: the Helm's push is already in blocks per second each second, and the speed beside it is too. */
    private static final String BRAKING_BROKEN = "local push = helm.getAcceleration() / 20\n";
    private static final String BRAKING_FIXED = "local push = helm.getAcceleration()\n";

    private static LuaRun.Result braking(String source, double speed, double push, boolean onShip) {
        return braking(source, speed, push, onShip, 0);
    }

    /** The same Helm with a G limit of {@code limit} g (0: the blocks do not wear). */
    private static LuaRun.Result braking(String source, double speed, double push, boolean onShip, double limit) {
        return LuaRun.run(PERIPHERALS + """
                __devices["void_reclaimer:helm"] = {
                  isOnShip = function() return %s end,
                  getVelocity = function() return { surge = %s, sway = 0, heave = 0, speed = %s } end,
                  getAcceleration = function() return %s end,
                  getG = function() return { reading = 0, load = 0, limit = %s } end,
                }
                """.formatted(onShip, speed, speed, push, limit), "braking.lua", source);
    }

    /**
     * The third script broken on purpose, of a third kind: {@code fuel-gauge} stops with an error, {@code weather-note} denies a sensor, and this one
     * runs to its end and prints numbers that look like any others, twenty times too big, because the push is divided by a tick rate the speed beside
     * it was never given. The unfixed and the mended file run side by side, so the break is the one the file's own comment points a player at (the
     * units) and the mend is deleting five characters.
     */
    @Test
    void brakingIsBrokenOnPurposeByAUnitSlipAndWorksOnceThatLineIsMended() throws IOException {
        String broken = Files.readString(ROOT.resolve(BRAKING_FILE));
        assertEquals(1, broken.split(java.util.regex.Pattern.quote(BRAKING_BROKEN), -1).length - 1, "the unit slip is in the file once");
        LuaRun.Result unfixed = braking(broken, 40, 20, true);
        assertNull(unfixed.error(), "the file as found does not crash: its numbers are only wrong");
        assertEquals(List.of(
                "Speed: 40.0 blocks per second.",
                "Push: 1.0 blocks per second, each second, at the most.",
                "To stop: 40.0 seconds and 800 blocks at best. Start the burn that far out, and further to keep one correction back."), unfixed.out(),
                "a ship that stops in two seconds and forty blocks is told forty seconds and eight hundred, as the file's own comment says");
        String fixed = broken.replace(BRAKING_BROKEN, BRAKING_FIXED);
        assertEquals(5, broken.length() - fixed.length(), "the mend deletes ' / 20' and nothing else");
        assertEquals(List.of(
                "Speed: 40.0 blocks per second.",
                "Push: 20.0 blocks per second, each second, at the most.",
                "To stop: 2.0 seconds and 40 blocks at best. Start the burn that far out, and further to keep one correction back."), braking(fixed, 40, 20, true).out());
    }

    /**
     * The warning is worked out from the same {@code push} the numbers are: the unfixed file's push is twenty times too small, so its pull is too,
     * and it keeps quiet where the mended one warns. The one slip is still the only slip, and mending it mends this too.
     */
    @Test
    void brakingSaysWhenTheBurnWouldPullTheBlocksPastTheLoadTheyHoldAndOnlyOnceMended() throws IOException {
        String broken = Files.readString(ROOT.resolve(BRAKING_FILE));
        String fixed = broken.replace(BRAKING_BROKEN, BRAKING_FIXED);
        // A push of 160 blocks a second each second is 5 g (one g is 32): over a limit of 4, under 8.
        List<String> over = braking(fixed, 40, 160, true, 4).out();
        assertEquals(4, over.size(), "the three lines it always says, then the warning: " + over);
        assertEquals("Warning: that burn pulls 5.0 g at the most, over the 4 g the blocks hold. Ease off.", over.get(3));
        assertEquals("Warning: that burn pulls 5.5 g at the most, over the 5 g the blocks hold. Ease off.", braking(fixed, 40, 176, true, 5).out().get(3));
        assertEquals(3, braking(fixed, 40, 160, true, 8).out().size(), "under the limit it says nothing more");
        assertEquals(3, braking(fixed, 40, 128, true, 4).out().size(), "a pull that is exactly the limit is not over it");
        assertEquals(3, braking(fixed, 40, 160, true, 0).out().size(), "a limit of 0 is wear off: nothing to warn of");
        assertEquals(3, braking(broken, 40, 160, true, 4).out().size(), "the unfixed file's push is twenty times too small, and so is what it would warn of");
    }

    @Test
    void brakingMendedRoundsTheDistanceUpAndSaysSoWhenThereIsNothingToStopOrNoPush() throws IOException {
        String fixed = Files.readString(ROOT.resolve(BRAKING_FILE)).replace(BRAKING_BROKEN, BRAKING_FIXED);
        LuaRun.Result odd = braking(fixed, 12.5, 5, true);
        assertNull(odd.error(), "mended, it runs");
        assertEquals("To stop: 2.5 seconds and 16 blocks at best. Start the burn that far out, and further to keep one correction back.", odd.out().get(2), "15.6 blocks is told as 16: never short");
        assertEquals(List.of("At rest: nothing to stop."), braking(fixed, 0.04, 5, true).out(), "under a twentieth of a block per second is at rest");
        assertEquals("To stop: 0.0 seconds and 1 block at best. Start the burn that far out, and further to keep one correction back.", braking(fixed, 0.05, 5, true).out().get(2), "a twentieth is not at rest, and one block is not plural");
        assertEquals(List.of("The thrusters give no push I can read, so there is no figure to give."), braking(fixed, 40, 0, true).out(), "no push, no division by nothing");
        assertEquals(List.of("ERR: braking: this Helm is not built into a ship, so there is nothing to stop."), braking(fixed, 40, 20, false).out());
        LuaRun.Result none = LuaRun.run(PERIPHERALS, "braking.lua", fixed);
        assertEquals(List.of("ERR: braking: no Helm found. Put this computer beside one, or on its wired network."), none.out());
    }

    /** The one line of {@code stowage} that is broken on purpose: it counts a store's slots up to the one before the last. */
    private static final String STOWAGE_BROKEN = "for slot = 1, size - 1 do\n";
    private static final String STOWAGE_FIXED = "for slot = 1, size do\n";

    /**
     * Stand-in stores for CC's own {@code inventory} peripheral: {@code __stores[name] = { size = n, items = { [slot] = { name = ..., count = ... } } }},
     * found by {@code peripheral.find("inventory")} in no set order, each with {@code size()} and {@code list()} (the occupied slots only, as CC gives them).
     */
    private static final String STOWAGE = """
            __stores = {}
            peripheral = {
              find = function(kind)
                if kind ~= "inventory" then return nil end
                local found = {}
                for name, store in pairs(__stores) do
                  found[#found + 1] = {
                    __name = name,
                    size = function() return store.size end,
                    list = function()
                      local held = {}
                      for slot, stack in pairs(store.items) do held[slot] = { name = stack.name, count = stack.count } end
                      return held
                    end,
                  }
                end
                return unpack(found)
              end,
              getName = function(store) return store.__name end,
            }
            """;

    private static LuaRun.Result stowage(String source, String stores) {
        return LuaRun.run(STOWAGE + stores, "stowage.lua", source);
    }

    /**
     * The fourth script broken on purpose, of a fourth kind: {@code fuel-gauge} stops with an error, {@code weather-note} denies a sensor,
     * {@code braking} prints numbers twenty times too big, and this one counts one short, quietly: its loop stops at the slot before the last, so a
     * stack in a store's last slot is never on the list. The unfixed and the mended file run side by side, so the mend is the one the file's own
     * comment points at (where each count starts and where it ends) and deletes four characters.
     */
    @Test
    void stowageIsBrokenOnPurposeByAnOffByOneAndWorksOnceThatLineIsMended() throws IOException {
        String broken = Files.readString(ROOT.resolve(STOWAGE_FILE));
        assertEquals(1, broken.split(java.util.regex.Pattern.quote(STOWAGE_BROKEN), -1).length - 1, "the off-by-one is in the file once");
        String chest = """
                __stores["minecraft:chest_0"] = { size = 27, items = {
                  [1] = { name = "minecraft:stone", count = 64 },
                  [2] = { name = "minecraft:diamond", count = 3 },
                  [27] = { name = "minecraft:wheat_seeds", count = 8 },
                } }
                """;
        LuaRun.Result unfixed = stowage(broken, chest);
        assertNull(unfixed.error(), "the file as found does not crash: its count is only one slot short");
        assertEquals(List.of(
                "minecraft:chest_0: 2 of 27 slots in use, 67 items.",
                "  64 minecraft:stone",
                "  3 minecraft:diamond"), unfixed.out(), "the sack of seed in the last slot is not on the list, as the file's own comment says");
        String fixed = broken.replace(STOWAGE_BROKEN, STOWAGE_FIXED);
        assertEquals(4, broken.length() - fixed.length(), "the mend deletes ' - 1' and nothing else");
        assertEquals(List.of(
                "minecraft:chest_0: 3 of 27 slots in use, 75 items.",
                "  64 minecraft:stone",
                "  8 minecraft:wheat_seeds",
                "  3 minecraft:diamond"), stowage(fixed, chest).out());
    }

    @Test
    void stowageMendedCountsEachStoreOnceTheMostFirstAndSaysTheTotalForMoreThanOne() throws IOException {
        String fixed = Files.readString(ROOT.resolve(STOWAGE_FILE)).replace(STOWAGE_BROKEN, STOWAGE_FIXED);
        assertEquals(List.of("minecraft:chest_0: 0 of 27 slots in use, 0 items."), stowage(fixed, "__stores[\"minecraft:chest_0\"] = { size = 27, items = {} }").out(), "an empty store says so, and no total for one");
        assertEquals(List.of("minecraft:chest_0: 1 of 1 slot in use, 1 item.", "  1 minecraft:stone"),
                stowage(fixed, "__stores[\"minecraft:chest_0\"] = { size = 1, items = { [1] = { name = \"minecraft:stone\", count = 1 } } }").out(), "one slot is one slot, and one is not plural");
        assertEquals(List.of("minecraft:chest_0: 0 of 0 slots in use, 0 items."), stowage(fixed, "__stores[\"minecraft:chest_0\"] = { size = 0, items = {} }").out(), "a store with no slots has none to count");
        assertEquals(List.of(
                "barrel_0: 3 of 9 slots in use, 14 items.",
                "  7 minecraft:apple",
                "  7 minecraft:bread",
                "chest_0: 3 of 27 slots in use, 148 items.",
                "  74 minecraft:coal",
                "  74 minecraft:stone",
                "All 2 stores: 6 of 36 slots in use, 162 items."), stowage(fixed, """
                __stores["chest_0"] = { size = 27, items = {
                  [1] = { name = "minecraft:stone", count = 64 },
                  [5] = { name = "minecraft:coal", count = 74 },
                  [27] = { name = "minecraft:stone", count = 10 },
                } }
                __stores["barrel_0"] = { size = 9, items = {
                  [1] = { name = "minecraft:apple", count = 2 },
                  [2] = { name = "minecraft:bread", count = 7 },
                  [9] = { name = "minecraft:apple", count = 5 },
                } }
                """).out(), "stores in the order of their names, a kind added up over its slots, equal counts by name, and a total after more than one");
        LuaRun.Result none = LuaRun.run("peripheral = { find = function() end }\n", "stowage.lua", fixed);
        assertEquals(List.of("ERR: stowage: no chest or other inventory on this network. Put this computer beside one, or on its wired network."), none.out());
    }

    /** The one call of {@code worth} that is broken on purpose: the last line asks for a name with two letters the wrong way round. */
    private static final String WORTH_BROKEN = "pluarl(total, \"emerald\")";
    private static final String WORTH_FIXED = "plural(total, \"emerald\")";

    private static LuaRun.Result worth(String source, String stores) {
        return LuaRun.run(STOWAGE + stores, "worth.lua", source);
    }

    /**
     * The seventh script broken on purpose, of a seventh kind: {@code worth} prints every line of its list right, and then its last line calls a global
     * nobody defined, a word with two letters swapped. The error says so ("attempt to call global 'pluarl' (a nil value)"), so the file's own hint, to
     * read the line it stops at for a name that nothing made, finds it. The unfixed and the mended file run side by side, and the mend swaps the two
     * letters back and changes nothing else. The same three stacks as {@code stowage}, in a chest of the same size, so the two scripts read alike.
     */
    @Test
    void worthIsBrokenOnPurposeByATypoInTheLastLineAndWorksOnceThatNameIsMended() throws IOException {
        String broken = Files.readString(ROOT.resolve(WORTH_FILE));
        assertEquals(1, broken.split("pluarl", -1).length - 1, "the misspelt name is in the file once, and the header does not give it away");
        assertEquals(1, broken.split(java.util.regex.Pattern.quote(WORTH_BROKEN), -1).length - 1, "the call that uses it is in the file once");
        String chest = """
                __stores["minecraft:chest_0"] = { size = 27, items = {
                  [1] = { name = "minecraft:oak_log", count = 64 },
                  [2] = { name = "minecraft:diamond", count = 3 },
                  [27] = { name = "minecraft:wheat_seeds", count = 8 },
                } }
                """;
        LuaRun.Result unfixed = worth(broken, chest);
        assertTrue(unfixed.error() != null && unfixed.error().matches("(?s)worth\\.lua:\\d+: attempt to call global 'pluarl' \\(a nil value\\).*"),
                "the file as found stops with an error naming the misspelt global: " + unfixed.error());
        assertEquals(List.of(
                "  64 minecraft:oak_log at 1 each: 64 emeralds",
                "  3 minecraft:diamond at 12 each: 36 emeralds",
                "  8 minecraft:wheat_seeds: not on the list"), unfixed.out(), "every line of the list is on the screen before the last line stops it, and the sum is not");
        String fixed = broken.replace(WORTH_BROKEN, WORTH_FIXED);
        assertEquals(broken.length(), fixed.length(), "the mend swaps two letters and nothing else");
        LuaRun.Result mended = worth(fixed, chest);
        assertNull(mended.error());
        assertEquals(List.of(
                "  64 minecraft:oak_log at 1 each: 64 emeralds",
                "  3 minecraft:diamond at 12 each: 36 emeralds",
                "  8 minecraft:wheat_seeds: not on the list",
                "Worth: 100 emeralds."), mended.out(), "what is not on the list is said and left out of the sum");
    }

    @Test
    void worthMendedAddsAKindUpOverEveryStoreTheDearestLineFirstAndSaysWhatIsNotOnTheList() throws IOException {
        String fixed = Files.readString(ROOT.resolve(WORTH_FILE)).replace(WORTH_BROKEN, WORTH_FIXED);
        assertEquals(List.of("Worth: 0 emeralds."), worth(fixed, "__stores[\"minecraft:chest_0\"] = { size = 27, items = {} }").out(), "an empty store is worth nothing and says so");
        assertEquals(List.of("  1 minecraft:emerald at 1 each: 1 emerald", "Worth: 1 emerald."),
                worth(fixed, "__stores[\"minecraft:chest_0\"] = { size = 1, items = { [1] = { name = \"minecraft:emerald\", count = 1 } } }").out(), "one emerald is one emerald, not plural");
        assertEquals(List.of("  3 minecraft:apple: not on the list", "Worth: 0 emeralds."),
                worth(fixed, "__stores[\"minecraft:chest_0\"] = { size = 9, items = { [4] = { name = \"minecraft:apple\", count = 3 } } }").out(), "a store of things not on the list is worth nothing, and each is said");
        assertEquals(List.of(
                "  8 minecraft:iron_ingot at 2 each: 16 emeralds",
                "  16 minecraft:oak_log at 1 each: 16 emeralds",
                "  1 minecraft:gold_ingot at 5 each: 5 emeralds",
                "  4 minecraft:apple: not on the list",
                "  20 minecraft:cobblestone: not on the list",
                "Worth: 37 emeralds."), worth(fixed, """
                __stores["chest_0"] = { size = 27, items = {
                  [1] = { name = "minecraft:oak_log", count = 10 },
                  [5] = { name = "minecraft:iron_ingot", count = 5 },
                  [27] = { name = "minecraft:cobblestone", count = 20 },
                } }
                __stores["barrel_0"] = { size = 9, items = {
                  [1] = { name = "minecraft:oak_log", count = 6 },
                  [2] = { name = "minecraft:iron_ingot", count = 3 },
                  [3] = { name = "minecraft:gold_ingot", count = 1 },
                  [9] = { name = "minecraft:apple", count = 4 },
                } }
                """).out(), "a kind is added up over its slots and its stores, the line worth the most first and equal lines by name, then what is not on the list by name");
        LuaRun.Result none = LuaRun.run("peripheral = { find = function() end }\n", "worth.lua", fixed);
        assertEquals(List.of("ERR: worth: no chest or other inventory on this network. Put this computer beside one, or on its wired network."), none.out());
    }

    /** The line of {@code stoke} the mend goes under: the top of the loop, where the file as found has no wait. */
    private static final String STOKE_LOOP = "while not limit or count < limit do\n";
    private static final String STOKE_WAIT = "  os.pullEvent(\"redstone\")\n";

    /**
     * Stand-ins for CC's {@code redstone} and {@code os.pullEvent}: {@code __frames} is what the computer's six sides read at each wait ({@code { left = true }}
     * is a signal on the left), the first frame being what it reads from the start. {@code os.pullEvent} moves on to the next frame, and ends the program with
     * "Terminated" (the Ctrl+T) when the frames are used up. CC stops a program that looks 500 times without waiting once, with its own message: "Too long
     * without yielding" (the real limit is seven seconds, which a GameTest runs on a real computer).
     */
    private static final String STOKE = """
            os = os or {}
            __frames = { {} }
            __t = 1
            __looks = 0
            redstone = {
              getSides = function() return { "top", "bottom", "left", "right", "front", "back" } end,
              getInput = function(side)
                __looks = __looks + 1
                if __looks > 500 then error("Too long without yielding", 0) end
                return __frames[__t][side] == true
              end,
            }
            os.pullEvent = function(name)
              if name ~= "redstone" then error("the program waits for " .. tostring(name) .. ", which the stand-in does not send", 0) end
              __looks = 0
              __t = __t + 1
              if not __frames[__t] then error("Terminated", 0) end
              return "redstone"
            end
            """;

    private static LuaRun.Result stoke(String source, String frames, String... args) {
        return LuaRun.run(STOKE + "__frames = " + frames + "\n", "stoke.lua", source, args);
    }

    private static String stokeMended() throws IOException {
        String broken = Files.readString(ROOT.resolve(STOKE_FILE));
        assertEquals(1, broken.split(java.util.regex.Pattern.quote(STOKE_LOOP), -1).length - 1, "the loop the mend goes in is in the file once");
        return broken.replace(STOKE_LOOP, STOKE_LOOP + STOKE_WAIT);
    }

    /**
     * The fifth script broken on purpose, of the last kind the owner asked for (a loop that never waits): {@code stoke} counts strokes on the computer's
     * sides by looking at them again and again, and never waits for anything, so CC stops it with "Too long without yielding" after a few seconds, however
     * quiet the lever. The mend is one line, a wait for the {@code redstone} event at the top of the loop, as the file's own comment points at ("the machine
     * will tell a program when a signal has changed, if the program asks it to").
     */
    @Test
    void stokeIsBrokenOnPurposeByALoopThatNeverWaitsAndWorksOnceItWaitsForTheRedstoneEvent() throws IOException {
        String broken = Files.readString(ROOT.resolve(STOKE_FILE));
        LuaRun.Result unfixed = stoke(broken, "{ {}, { left = true } }");
        assertEquals(List.of("Stoke: counting strokes. Hold Ctrl+T to stop."), unfixed.out(), "it starts, and says nothing more before CC stops it");
        assertNotNull(unfixed.error(), "the file as found never waits, so CC stops it");
        assertTrue(unfixed.error().contains("Too long without yielding"), "stopped for going too long without waiting: " + unfixed.error());
        String fixed = stokeMended();
        assertEquals(STOKE_WAIT.length(), fixed.length() - broken.length(), "the mend adds that one line and nothing else");
        LuaRun.Result counted = stoke(fixed, "{ {}, { left = true }, {}, { left = true }, { left = true, top = true, right = true } }");
        assertEquals(List.of(
                "Stoke: counting strokes. Hold Ctrl+T to stop.",
                "Stroke 1, from the left.",
                "Stroke 2, from the left.",
                "Stroke 3, from the top.",
                "Stroke 4, from the right."), counted.out(), "each side that comes on is a stroke, the left's second time too, and a side that stays on is not another");
        assertTrue(counted.error() != null && counted.error().contains("Terminated"), "the mended file waits until Ctrl+T: " + counted.error());
    }

    @Test
    void stokeMendedIgnoresASignalThatWasOnFromTheStartAndOneThatStaysOn() throws IOException {
        String fixed = stokeMended();
        assertEquals(List.of("Stoke: counting strokes. Hold Ctrl+T to stop.", "Stroke 1, from the back."),
                stoke(fixed, "{ { front = true }, { front = true, back = true }, { front = true, back = true } }").out(),
                "the front was on when it started, so it is not a stroke; the back coming on is, once");
        assertEquals(List.of("Stoke: counting strokes. Hold Ctrl+T to stop."), stoke(fixed, "{ { left = true }, { left = true }, { left = true } }").out(), "a signal that stays on is no stroke");
    }

    @Test
    void stokeMendedWithANumberCountsThatManyAndStopsWithoutWaitingAgain() throws IOException {
        String fixed = stokeMended();
        LuaRun.Result two = stoke(fixed, "{ {}, { left = true }, {}, { left = true }, { top = true } }", "2");
        assertEquals(List.of("Stoke: counting 2 strokes. Hold Ctrl+T to stop.", "Stroke 1, from the left.", "Stroke 2, from the left.", "Done: 2 strokes."), two.out());
        assertNull(two.error(), "it stops by itself at the second stroke, with no wait for another change");
        assertEquals(List.of("Stoke: counting 2 strokes. Hold Ctrl+T to stop.", "Stroke 1, from the top.", "Stroke 2, from the left.", "Done: 2 strokes."),
                stoke(fixed, "{ {}, { top = true, left = true, right = true } }", "2").out(), "three sides coming on at once are counted in the order of the sides, up to the number asked for, and the rest are left");
        assertEquals(List.of("Stoke: counting 1 stroke. Hold Ctrl+T to stop.", "Stroke 1, from the front.", "Done: 1 stroke."),
                stoke(fixed, "{ {}, { front = true } }", "1").out(), "one is not plural");
    }

    @Test
    void stokeMendedRefusesANumberThatIsNotAWholeNumberOfAtLeastOne() throws IOException {
        String fixed = stokeMended();
        for (String bad : List.of("0", "-3", "1.5", "many")) {
            LuaRun.Result result = stoke(fixed, "{ {} }", bad);
            assertEquals(List.of("ERR: Use: stoke [strokes]"), result.out(), "'" + bad + "' is no number of strokes");
            assertNull(result.error());
        }
    }

    /** What the mend of {@code desk} changes: the name of the event the program waits for a disk going in by. */
    private static final String DESK_WRONG_NAME = "event == \"disk_insert\"";
    private static final String DESK_RIGHT_NAME = "event == \"disk\"";

    /**
     * Stand-ins for CC's {@code os.pullEvent}, {@code disk} and {@code fs}: {@code __events} is what the machine tells the program, in order, each
     * as {@code { name, drive }}, and when they are used up the program ends with "Terminated" (the Ctrl+T). {@code __disks} is what each drive holds
     * ({@code { label = "x", entries = { "file", "folder/" } }}, a name with a slash after it being a folder, {@code data = false} for a music disk).
     * CC itself sends {@code disk} when a disk goes into a drive and {@code disk_eject} when it comes out; there is no {@code disk_insert}.
     */
    private static final String DESK = """
            os = os or {}
            __events = {}
            __e = 0
            __disks = {}
            os.pullEvent = function(filter)
              while true do
                __e = __e + 1
                local event = __events[__e]
                if not event then error("Terminated", 0) end
                if filter == nil or event[1] == filter then return event[1], event[2] end
              end
            end
            disk = {
              hasData = function(drive) local d = __disks[drive]; return d ~= nil and d.data ~= false end,
              getLabel = function(drive) local d = __disks[drive]; return d and d.label end,
              getMountPath = function(drive) local d = __disks[drive]; if d and d.data ~= false then return "disk_" .. drive end end,
            }
            fs = {
              combine = function(a, b) return a .. "/" .. b end,
              list = function(path)
                local names = {}
                for _, entry in ipairs(__disks[path:sub(6)].entries) do names[#names + 1] = (entry:gsub("/$", "")) end
                return names
              end,
              isDir = function(path)
                local drive, name = path:match("^disk_([^/]+)/(.*)$")
                for _, entry in ipairs(__disks[drive].entries) do if entry == name .. "/" then return true end end
                return false
              end,
            }
            """;

    private static LuaRun.Result desk(String source, String events, String disks) {
        return LuaRun.run(DESK + "__events = " + events + "\n__disks = " + disks + "\n", "desk.lua", source);
    }

    private static String deskMended() throws IOException {
        String broken = Files.readString(ROOT.resolve(DESK_FILE));
        assertEquals(1, broken.split(java.util.regex.Pattern.quote(DESK_WRONG_NAME), -1).length - 1, "the wrong name is in the file once");
        return broken.replace(DESK_WRONG_NAME, DESK_RIGHT_NAME);
    }

    private static final String DESK_START = "Desk: watching the drives. Hold Ctrl+T to stop.";

    /**
     * The sixth script broken on purpose, of a kind none of the five before it is: a wrong name. {@code desk} says when a disk is put into a drive and
     * when it comes out, and waits for a disk going in by the name {@code disk_insert}, which CC never sends (it sends {@code disk}). So it
     * runs, says it is watching, says nothing at all when a disk goes in, and does say when one comes out: a symptom a player who looks can follow to
     * the name. The mend is the one word the file's own comment points at ("the fault is one word, and the word is a name"), seven characters
     * for four.
     */
    @Test
    void deskIsBrokenOnPurposeByAWrongEventNameAndWorksOnceItAsksForTheNameCcSends() throws IOException {
        String broken = Files.readString(ROOT.resolve(DESK_FILE));
        String events = "{ { \"disk\", \"left\" }, { \"disk_eject\", \"left\" } }";
        String disks = "{ left = { label = \"Genesis\", entries = { \"a.txt\", \"b.txt\", \"c.txt\", \"books/\" } } }";
        LuaRun.Result unfixed = desk(broken, events, disks);
        assertEquals(List.of(DESK_START, "Disk out of the left drive."), unfixed.out(), "as found it says when the disk comes out and not a word when it goes in");
        assertTrue(unfixed.error() != null && unfixed.error().contains("Terminated"), "it waits until Ctrl+T: " + unfixed.error());
        String fixed = deskMended();
        assertEquals(DESK_WRONG_NAME.length() - DESK_RIGHT_NAME.length(), broken.length() - fixed.length(), "the mend changes the one name and nothing else");
        LuaRun.Result described = desk(fixed, events, disks);
        assertEquals(List.of(DESK_START, "Disk in the left drive: \"Genesis\", 3 files and 1 folder.", "Disk out of the left drive."), described.out());
        assertTrue(described.error() != null && described.error().contains("Terminated"), "the mended file waits until Ctrl+T: " + described.error());
    }

    @Test
    void deskMendedSaysWhatADiskHoldsWithItsLabelAndThePluralsRight() throws IOException {
        String fixed = deskMended();
        assertEquals(List.of(DESK_START, "Disk in the right drive: no label, 0 files."),
                desk(fixed, "{ { \"disk\", \"right\" } }", "{ right = { entries = {} } }").out(), "a blank disk has no label and no files, and 0 is plural");
        assertEquals(List.of(DESK_START, "Disk in the top drive: \"Log\", 1 file."),
                desk(fixed, "{ { \"disk\", \"top\" } }", "{ top = { label = \"Log\", entries = { \"log.txt\" } } }").out(), "one file is not plural");
        assertEquals(List.of(DESK_START, "Disk in the back drive: no label, 2 files and 2 folders."),
                desk(fixed, "{ { \"disk\", \"back\" } }", "{ back = { entries = { \"x\", \"y\", \"one/\", \"two/\" } } }").out(), "folders are counted apart from files, and 2 folders is plural");
        assertEquals(List.of(DESK_START, "Disk in the front drive: no label, 0 files and 1 folder."),
                desk(fixed, "{ { \"disk\", \"front\" } }", "{ front = { entries = { \"only/\" } } }").out(), "a disk with one folder and no file says both");
    }

    @Test
    void deskMendedNamesADriveOnTheNetworkByItsNameAndAMusicDiskHasNothingToRead() throws IOException {
        String fixed = deskMended();
        assertEquals(List.of(DESK_START, "Disk in drive_0: \"Atlas\", 1 file.", "Disk out of drive_0."),
                desk(fixed, "{ { \"disk\", \"drive_0\" }, { \"disk_eject\", \"drive_0\" } }", "{ drive_0 = { label = \"Atlas\", entries = { \"map\" } } }").out(),
                "a drive on the wired network is named as the network names it, with no 'the' and no 'drive' after it");
        assertEquals(List.of(DESK_START, "Disk in the left drive: nothing to read on it."),
                desk(fixed, "{ { \"disk\", \"left\" } }", "{ left = { data = false } }").out(), "a music disk has nothing to read");
        assertEquals(List.of(DESK_START, "Disk in the left drive: nothing to read on it."),
                desk(fixed, "{ { \"disk\", \"left\" } }", "{}").out(), "a disk gone again before the desk looks has nothing to read");
    }

    @Test
    void deskMendedIgnoresEveryOtherEventAndSaysNothingOfADiskAlreadyInADriveAtStart() throws IOException {
        String fixed = deskMended();
        assertEquals(List.of(DESK_START), desk(fixed, "{ { \"key\", \"left\" }, { \"timer\", \"left\" }, { \"redstone\" }, { \"peripheral\", \"left\" } }",
                "{ left = { label = \"Old\", entries = { \"a\" } } }").out(), "a disk that was in the drive when it started is not said, and no other event is a disk");
    }

    /** The one line of {@code short} that is broken on purpose: it keeps the number as it was typed, which is text, and compares with it. */
    private static final String SHORT_BROKEN = "  limit = (...)\n";
    private static final String SHORT_FIXED = "  limit = tonumber((...))\n";

    private static LuaRun.Result shortOf(String source, String stores, String... args) {
        return LuaRun.run(STOWAGE + stores, "short.lua", source, args);
    }

    /** Four stacks in one chest of 27 slots, in the slots the other store scripts use: logs are enough, the other three are short. */
    private static final String SHORT_CHEST = """
            __stores["minecraft:chest_0"] = { size = 27, items = {
              [1] = { name = "minecraft:oak_log", count = 64 },
              [2] = { name = "minecraft:iron_ingot", count = 12 },
              [3] = { name = "minecraft:diamond", count = 3 },
              [27] = { name = "minecraft:wheat_seeds", count = 8 },
            } }
            """;

    /**
     * The eighth script broken on purpose, of the last kind on the list: {@code short} checks that the number it was given is whole digits, which it
     * is, and then keeps the digits as they were typed, which is text. With no number it counts short of sixty-four and works. With one it prints its
     * first line, which can say a string, and stops at the first comparison of a count with the limit: "attempt to compare number with string". The
     * file's own hint says two things are put side by side that are not the same kind of thing. The unfixed and the mended file run side by side, and
     * the mend wraps the one name in a conversion and changes nothing else.
     */
    @Test
    void shortIsBrokenOnPurposeByATypedNumberKeptAsTextAndWorksOnceItIsMadeANumber() throws IOException {
        String broken = Files.readString(ROOT.resolve(SHORT_FILE));
        assertEquals(1, broken.split(java.util.regex.Pattern.quote(SHORT_BROKEN), -1).length - 1, "the line that keeps the number is in the file once");
        assertEquals(0, broken.split("tonumber", -1).length - 1, "the file as found never converts anything, and its header does not name the call that does");
        LuaRun.Result alone = shortOf(broken, SHORT_CHEST);
        assertNull(alone.error(), "left without a number it works, as the header says");
        assertEquals(List.of(
                "Short of 64:",
                "  3 minecraft:diamond, 61 short",
                "  8 minecraft:wheat_seeds, 56 short",
                "  12 minecraft:iron_ingot, 52 short",
                "3 kinds short of 64."), alone.out(), "a stack of 64 is not short of 64");
        LuaRun.Result unfixed = shortOf(broken, SHORT_CHEST, "50");
        assertTrue(unfixed.error() != null && unfixed.error().matches("(?s)short\\.lua:\\d+: attempt to compare number with string.*"),
                "the file as found stops with an error that says a number was compared with a string: " + unfixed.error());
        assertEquals(List.of("Short of 50:"), unfixed.out(), "the line that says the number can use the text, so it is on the screen before the first comparison stops it");
        String fixed = broken.replace(SHORT_BROKEN, SHORT_FIXED);
        assertEquals(10, fixed.length() - broken.length(), "the mend wraps the name in tonumber( ) and changes nothing else");
        LuaRun.Result mended = shortOf(fixed, SHORT_CHEST, "50");
        assertNull(mended.error());
        assertEquals(List.of(
                "Short of 50:",
                "  3 minecraft:diamond, 47 short",
                "  8 minecraft:wheat_seeds, 42 short",
                "  12 minecraft:iron_ingot, 38 short",
                "3 kinds short of 50."), mended.out(), "the same list, short of the number that was typed");
    }

    @Test
    void shortMendedAddsAKindUpOverEveryStoreTheFewestFirstAndSaysWhenNothingIsShort() throws IOException {
        String fixed = Files.readString(ROOT.resolve(SHORT_FILE)).replace(SHORT_BROKEN, SHORT_FIXED);
        String empty = "__stores[\"minecraft:chest_0\"] = { size = 27, items = {} }";
        assertEquals(List.of("Short of 64:", "Nothing is short of 64."), shortOf(fixed, empty).out(), "an empty store has nothing short in it, and says so");
        assertEquals(List.of("Short of 1:", "Nothing is short of 1."), shortOf(fixed, SHORT_CHEST, "1").out(), "no count is under one");
        assertEquals(List.of("Short of 0:", "Nothing is short of 0."), shortOf(fixed, SHORT_CHEST, "0").out(), "no count is under nothing");
        assertEquals(List.of("Short of 13:", "  3 minecraft:diamond, 10 short", "  8 minecraft:wheat_seeds, 5 short", "  12 minecraft:iron_ingot, 1 short", "3 kinds short of 13."),
                shortOf(fixed, SHORT_CHEST, "13").out(), "twelve is short of thirteen by one");
        assertEquals(List.of("Short of 4:", "  3 minecraft:diamond, 1 short", "1 kind short of 4."), shortOf(fixed, SHORT_CHEST, "4").out(), "one kind is one kind, and a count equal to the number is not short");
        assertEquals(List.of("Short of 3:", "Nothing is short of 3."), shortOf(fixed, SHORT_CHEST, "3").out(), "three is not short of three");
        assertEquals(List.of(
                "Short of 64:",
                "  8 minecraft:apple, 56 short",
                "  8 minecraft:bread, 56 short",
                "  8 minecraft:coal, 56 short",
                "3 kinds short of 64."), shortOf(fixed, """
                __stores["chest_0"] = { size = 27, items = {
                  [1] = { name = "minecraft:stone", count = 64 },
                  [2] = { name = "minecraft:coal", count = 8 },
                  [3] = { name = "minecraft:apple", count = 5 },
                } }
                __stores["barrel_0"] = { size = 9, items = {
                  [1] = { name = "minecraft:bread", count = 8 },
                  [9] = { name = "minecraft:apple", count = 3 },
                } }
                """).out(), "a kind is added up over its slots and its stores before it is judged, and equal counts go by name");
    }

    @Test
    void shortMendedTakesOnlyWholeDigitsForANumberAndNeedsAStore() throws IOException {
        String fixed = Files.readString(ROOT.resolve(SHORT_FILE)).replace(SHORT_BROKEN, SHORT_FIXED);
        for (String bad : new String[] {"abc", "1.5", "-3", "12x", ""}) {
            assertEquals(List.of("ERR: Use: short [number]"), shortOf(fixed, SHORT_CHEST, bad).out(), "'" + bad + "' is not a number to count short of");
        }
        assertEquals(List.of("Short of 7:", "  3 minecraft:diamond, 4 short", "1 kind short of 7."), shortOf(fixed, SHORT_CHEST, "007").out(), "leading zeros are still a number, and it is said as one");
        LuaRun.Result none = LuaRun.run("peripheral = { find = function() end }\n", "short.lua", fixed);
        assertEquals(List.of("ERR: short: no chest or other inventory on this network. Put this computer beside one, or on its wired network."), none.out());
    }

    /** The one line of {@code share} that is broken on purpose: a second {@code local} inside the loop makes a new total each time round. */
    private static final String SHARE_BROKEN = "  local over = over + left\n";
    private static final String SHARE_FIXED = "  over = over + left\n";

    private static LuaRun.Result share(String source, String stores, String... args) {
        return LuaRun.run(STOWAGE + stores, "share.lua", source, args);
    }

    private static String shareMended() throws IOException {
        return Files.readString(ROOT.resolve(SHARE_FILE)).replace(SHARE_BROKEN, SHARE_FIXED);
    }

    /**
     * The ninth script broken on purpose, of a kind the list never named: {@code share} adds what will not split evenly to a total, on a line that
     * says {@code local} again, so each time round the loop it makes a new total that ends with the loop, and the total the last line reads is never
     * added to. It never stops and never errs: every kind's own line is right, and the last line says nothing is left over while the lines above it
     * say some are. The file's own hint says one word makes a second total with the same name. The unfixed and the mended file run side by side, and
     * the mend takes the one word out and changes nothing else.
     */
    @Test
    void shareIsBrokenOnPurposeByALocalThatHidesTheTotalAndWorksOnceTheWordIsGone() throws IOException {
        String broken = Files.readString(ROOT.resolve(SHARE_FILE));
        assertEquals(1, broken.split(java.util.regex.Pattern.quote(SHARE_BROKEN), -1).length - 1, "the line that adds to the total says local once, in the loop");
        assertEquals(2, broken.split("local over", -1).length - 1, "the total is made once before the loop and once more inside it, and nowhere else");
        assertEquals(1, broken.split("\nlocal over = 0\n", -1).length - 1, "the total the last line reads starts at nothing, before the loop");
        List<String> lines = List.of(
                "Split 5 ways:",
                "  minecraft:diamond: 0 each, 3 over",
                "  minecraft:iron_ingot: 2 each, 2 over",
                "  minecraft:oak_log: 12 each, 4 over",
                "  minecraft:wheat_seeds: 1 each, 3 over");
        LuaRun.Result unfixed = share(broken, SHORT_CHEST, "5");
        assertNull(unfixed.error(), "the file as found never stops: it is wrong, not broken");
        List<String> found = new ArrayList<>(lines);
        found.add("Nothing left over.");
        assertEquals(found, unfixed.out(), "every kind's own line is right, and the last line says nothing is over while the lines above say twelve are");
        String fixed = broken.replace(SHARE_BROKEN, SHARE_FIXED);
        assertEquals(-6, fixed.length() - broken.length(), "the mend takes out the one word and its space, and changes nothing else");
        LuaRun.Result mended = share(fixed, SHORT_CHEST, "5");
        assertNull(mended.error());
        List<String> said = new ArrayList<>(lines);
        said.add("12 items left over.");
        assertEquals(said, mended.out(), "the same lines, and the last one adds up what is over: three, two, four and three");
    }

    @Test
    void shareMendedAddsAKindUpOverEveryStoreByNameAndSaysWhenNothingIsOver() throws IOException {
        String fixed = shareMended();
        String empty = "__stores[\"minecraft:chest_0\"] = { size = 27, items = {} }";
        assertEquals(List.of("Split 2 ways:", "The stores are empty."), share(fixed, empty, "2").out(), "an empty store has nothing to split, and says so");
        assertEquals(List.of(
                "Split 1 way:",
                "  minecraft:diamond: 3 each, 0 over",
                "  minecraft:iron_ingot: 12 each, 0 over",
                "  minecraft:oak_log: 64 each, 0 over",
                "  minecraft:wheat_seeds: 8 each, 0 over",
                "Nothing left over."), share(fixed, SHORT_CHEST, "1").out(), "one way is everything to the one share, and one way is one way");
        assertEquals(List.of("Split 2 ways:", "  minecraft:diamond: 2 each, 1 over", "1 item left over."),
                share(fixed, "__stores[\"chest_0\"] = { size = 27, items = { [4] = { name = \"minecraft:diamond\", count = 5 } } }", "2").out(),
                "one item over is one item");
        assertEquals(List.of(
                "Split 3 ways:",
                "  minecraft:apple: 2 each, 2 over",
                "  minecraft:bread: 2 each, 2 over",
                "  minecraft:coal: 2 each, 2 over",
                "  minecraft:stone: 21 each, 1 over",
                "7 items left over."), share(fixed, """
                __stores["chest_0"] = { size = 27, items = {
                  [1] = { name = "minecraft:stone", count = 64 },
                  [2] = { name = "minecraft:coal", count = 8 },
                  [3] = { name = "minecraft:apple", count = 5 },
                } }
                __stores["barrel_0"] = { size = 9, items = {
                  [1] = { name = "minecraft:bread", count = 8 },
                  [9] = { name = "minecraft:apple", count = 3 },
                } }
                """, "3").out(), "a kind is added up over its slots and its stores before it is split, and the kinds go by name");
    }

    @Test
    void shareMendedTakesOnlyAWholeNumberOfWaysAndNeedsAStore() throws IOException {
        String fixed = shareMended();
        for (String bad : new String[] {"abc", "1.5", "-3", "0", "12x", ""}) {
            assertEquals(List.of("ERR: Use: share <ways>"), share(fixed, SHORT_CHEST, bad).out(), "'" + bad + "' is not a number of ways to split");
        }
        assertEquals(List.of("ERR: Use: share <ways>"), share(fixed, SHORT_CHEST).out(), "with no number there is nothing to split by");
        assertEquals(List.of(
                "Split 7 ways:",
                "  minecraft:diamond: 0 each, 3 over",
                "  minecraft:iron_ingot: 1 each, 5 over",
                "  minecraft:oak_log: 9 each, 1 over",
                "  minecraft:wheat_seeds: 1 each, 1 over",
                "10 items left over."), share(fixed, SHORT_CHEST, "007").out(), "leading zeros are still a number, and it is said as one");
        LuaRun.Result none = LuaRun.run("peripheral = { find = function() end }\n", "share.lua", fixed, "4");
        assertEquals(List.of("ERR: share: no chest or other inventory on this network. Put this computer beside one, or on its wired network."), none.out());
    }

    /** The one line of {@code stock} that is broken on purpose: {@code ipairs} walks a store's slots from the first and stops at the first empty one. */
    private static final String STOCK_BROKEN = "  for _, stack in ipairs(store.list()) do\n";
    private static final String STOCK_FIXED = "  for _, stack in pairs(store.list()) do\n";

    /** Four stacks in one chest of 27 slots with a gap: logs and iron in the first two slots, the third empty, diamonds in the fourth and seeds in the last. */
    private static final String STOCK_CHEST = """
            __stores["minecraft:chest_0"] = { size = 27, items = {
              [1] = { name = "minecraft:oak_log", count = 64 },
              [2] = { name = "minecraft:iron_ingot", count = 12 },
              [4] = { name = "minecraft:diamond", count = 3 },
              [27] = { name = "minecraft:wheat_seeds", count = 8 },
            } }
            """;

    private static LuaRun.Result stock(String source, String stores, String... args) {
        return LuaRun.run(STOWAGE + stores, "stock.lua", source, args);
    }

    private static String stockMended() throws IOException {
        return Files.readString(ROOT.resolve(STOCK_FILE)).replace(STOCK_BROKEN, STOCK_FIXED);
    }

    /**
     * The tenth script broken on purpose, of a kind the list never named: {@code stock} walks the slots CC's {@code list()} gives with {@code ipairs},
     * but that table has a hole wherever a slot is empty, and {@code ipairs} stops at the first hole. It never stops and never errs: it lists what
     * comes before the first empty slot of each store, right, and leaves out everything after it, so the stores look emptier than they are. The file's
     * own hint says the line that walks a store's slots has one letter too many. The unfixed and the mended file run side by side, and the mend takes
     * the one letter out and changes nothing else.
     */
    @Test
    void stockIsBrokenOnPurposeByAnIpairsThatStopsAtTheFirstEmptySlotAndCountsAllOnceTheLetterIsGone() throws IOException {
        String broken = Files.readString(ROOT.resolve(STOCK_FILE));
        assertEquals(1, broken.split(java.util.regex.Pattern.quote(STOCK_BROKEN), -1).length - 1, "the line that walks a store's slots says ipairs, once");
        assertEquals(1, broken.split(java.util.regex.Pattern.quote("(store.list())"), -1).length - 1, "a store's slots are walked on that one line and nowhere else");
        LuaRun.Result unfixed = stock(broken, STOCK_CHEST);
        assertNull(unfixed.error(), "the file as found never stops: it is wrong, not broken");
        assertEquals(List.of(
                "1 store, 2 of 27 slots full.",
                "  12 minecraft:iron_ingot in 1 stack",
                "  64 minecraft:oak_log in 1 stack",
                "In all: 76 items in 2 stacks."), unfixed.out(), "the two stacks before the empty third slot are right, and the two after it are never counted");
        assertEquals(List.of("1 store, 0 of 27 slots full.", "The stores are empty."),
                stock(broken, "__stores[\"chest_0\"] = { size = 27, items = { [2] = { name = \"minecraft:diamond\", count = 5 } } }").out(),
                "with the first slot empty, the file as found sees nothing at all in the store");
        String fixed = broken.replace(STOCK_BROKEN, STOCK_FIXED);
        assertEquals(-1, fixed.length() - broken.length(), "the mend takes out the one letter, and changes nothing else");
        LuaRun.Result mended = stock(fixed, STOCK_CHEST);
        assertNull(mended.error());
        assertEquals(List.of(
                "1 store, 4 of 27 slots full.",
                "  3 minecraft:diamond in 1 stack",
                "  12 minecraft:iron_ingot in 1 stack",
                "  64 minecraft:oak_log in 1 stack",
                "  8 minecraft:wheat_seeds in 1 stack",
                "In all: 87 items in 4 stacks."), mended.out(), "every slot that holds something is counted, the gap or not");
    }

    @Test
    void stockMendedAddsAKindUpOverItsStacksAndStoresByNameAndSaysWhenTheStoresAreEmpty() throws IOException {
        String fixed = stockMended();
        assertEquals(List.of("1 store, 0 of 27 slots full.", "The stores are empty."),
                stock(fixed, "__stores[\"minecraft:chest_0\"] = { size = 27, items = {} }").out(), "an empty store says so");
        assertEquals(List.of("1 store, 1 of 27 slots full.", "  1 minecraft:diamond in 1 stack", "In all: 1 item in 1 stack."),
                stock(fixed, "__stores[\"chest_0\"] = { size = 27, items = { [3] = { name = \"minecraft:diamond\", count = 1 } } }").out(),
                "one item in one stack is said in the singular");
        assertEquals(List.of(
                "2 stores, 5 of 36 slots full.",
                "  1 minecraft:apple in 1 stack",
                "  9 minecraft:coal in 2 stacks",
                "  128 minecraft:stone in 2 stacks",
                "In all: 138 items in 5 stacks."), stock(fixed, """
                __stores["chest_0"] = { size = 27, items = {
                  [1] = { name = "minecraft:stone", count = 64 },
                  [2] = { name = "minecraft:stone", count = 64 },
                  [5] = { name = "minecraft:coal", count = 8 },
                } }
                __stores["barrel_0"] = { size = 9, items = {
                  [3] = { name = "minecraft:coal", count = 1 },
                  [9] = { name = "minecraft:apple", count = 1 },
                } }
                """).out(), "a kind is added up over its stacks and its stores, the slots over every store, and the kinds go by name");
    }

    @Test
    void stockMendedListsOnlyTheKindsWithThePartOfANameGivenAndNeedsAStore() throws IOException {
        String fixed = stockMended();
        String header = "1 store, 4 of 27 slots full.";
        assertEquals(List.of(header, "  12 minecraft:iron_ingot in 1 stack", "In all: 12 items in 1 stack."), stock(fixed, STOCK_CHEST, "IRON").out(),
                "a part of a name picks the kinds that have it, in any case, and the slots are still the whole store's");
        assertEquals(List.of(header, "  12 minecraft:iron_ingot in 1 stack", "  64 minecraft:oak_log in 1 stack", "  8 minecraft:wheat_seeds in 1 stack",
                "In all: 84 items in 3 stacks."), stock(fixed, STOCK_CHEST, "_").out(), "every kind with the part in its name is listed and added up");
        assertEquals(List.of(header, "Nothing with \"gold\" in its name."), stock(fixed, STOCK_CHEST, "gold").out(), "a part no kind has is said");
        assertEquals(List.of(header, "Nothing with \".\" in its name."), stock(fixed, STOCK_CHEST, ".").out(),
                "the part is plain text, not a Lua pattern, so a dot is a dot");
        assertEquals(List.of("ERR: Use: stock [part of a name]"), stock(fixed, STOCK_CHEST, "iron", "ingot").out(), "one part of a name, not two");
        LuaRun.Result none = LuaRun.run("peripheral = { find = function() end }\n", "stock.lua", fixed);
        assertEquals(List.of("ERR: stock: no chest or other inventory on this network. Put this computer beside one, or on its wired network."), none.out());
    }
}
