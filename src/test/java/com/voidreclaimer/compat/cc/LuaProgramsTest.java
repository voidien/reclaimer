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
 * {@code string.format}; this does. A real computer with the real peripheral runs them in {@code CCRealComputerGameTests}.
 */
class LuaProgramsTest {
    private static final Path ROOT = root();
    private static final String ROM = "src/main/resources/data/computercraft/lua/rom/programs/";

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
    void surveySaysWhatIsMissingWhenThereIsNoScanner() throws IOException {
        LuaRun.Result result = run("", "survey");
        assertNull(result.error());
        assertEquals(1, result.out().size());
        assertTrue(result.out().get(0).startsWith("ERR: No Survey Scanner or Ore Prospector found."), result.out().get(0));
    }

    private static final String SENSOR = """
            __devices["void_reclaimer:vessel_sensor"] = {
              scan = function() return {
                { id = "a-b-c", name = "Hauler", x = 10, y = 0, z = -5, vx = 0, vy = 0, vz = 0, speed = 1.26, distance = 11.2, mass = 1234.6 },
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
                "Hauler: 11 away at +10 +0 -5, 1.3 a second, mass 1235",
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
    /**
     * The parts of CC a program that waits on events and draws one status line needs: {@code __events} is what {@code os.pullEventRaw} hands it, in
     * order (an empty queue ends the run with an error, so a program that never ends is a failure, not a hang), {@code term} records what it writes,
     * and {@code __helm} is the stand-in Helm a test fills in, with {@code __calls} noting what the program told it.
     */
    private static final String EVENTS = """
            __events = {}
            __calls = {}
            os = os or {}
            os.startTimer = function() return 1 end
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

    private static LuaRun.Result dock(String setup) throws IOException {
        return run(EVENTS + setup, "dock");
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
}
