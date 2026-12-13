package com.voidreclaimer.compat.cc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * {@code scene base}'s {@code patrol} and {@code dockmaster} programs ({@link BaseSceneComputer}) is Lua in a Java string, which no compiler reads: a Helm or
 * clamp function renamed would leave it calling nothing. Every function it calls on either is one the peripheral offers.
 */
class BaseSceneProgramTest {
    private static final Pattern OFFERED = Pattern.compile("@LuaFunction[^\\n]*\\n\\s*public final [\\w<>, ]+ (\\w+)\\(");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private static Set<String> all(Pattern pattern, String text) {
        Set<String> found = new TreeSet<>();
        Matcher m = pattern.matcher(text);
        while (m.find()) {
            found.add(m.group(1));
        }
        return found;
    }

    private static void callsOnly(String variable, String peripheral, int least) throws IOException {
        Set<String> called = all(Pattern.compile("\\b" + variable + "\\.(\\w+)\\("), BaseSceneComputer.PATROL + BaseSceneComputer.DOCKMASTER + BaseSceneComputer.DOOR + BaseSceneComputer.RELEASE);
        Set<String> offered = all(OFFERED, Files.readString(root().resolve("src/main/java/com/voidreclaimer/compat/cc/" + peripheral + ".java")));
        assertTrue(called.size() >= least, "the pattern still finds the program's calls on " + variable + ": " + called);
        Set<String> missing = new TreeSet<>(called);
        missing.removeAll(offered);
        assertTrue(missing.isEmpty(), "patrol calls " + peripheral + " functions that do not exist: " + missing);
    }

    @Test
    void everyHelmFunctionPatrolCallsIsOne() throws IOException {
        callsOnly("helm", "HelmPeripheral", 6);
    }

    @Test
    void everyClampFunctionPatrolCallsIsOne() throws IOException {
        callsOnly("clamp", "DockingClampPeripheral", 1);
    }

    @Test
    void everyIrisFunctionTheDoorCallsIsOne() throws IOException {
        callsOnly("iris", "MovingDoorPeripheral", 2);
    }

    @Test
    void everySensorFunctionPatrolCallsIsOne() throws IOException {
        // pcall(sensor.scan) names the function without calling it, so this reads it as a field too.
        Set<String> named = all(Pattern.compile("\\bsensor\\.(\\w+)"), BaseSceneComputer.PATROL + BaseSceneComputer.DOCKMASTER);
        Set<String> offered = all(OFFERED, Files.readString(root().resolve("src/main/java/com/voidreclaimer/compat/cc/VesselSensorPeripheral.java")));
        assertTrue(named.contains("scan"), "patrol scans: " + named);
        Set<String> missing = new TreeSet<>(named);
        missing.removeAll(offered);
        assertTrue(missing.isEmpty(), "patrol names Vessel Sensor functions that do not exist: " + missing);
        assertTrue(BaseSceneComputer.PATROL.contains("peripheral.find(\"void_reclaimer:vessel_sensor\")"), "finds the sensor by type");
        assertTrue(BaseSceneComputer.DOOR.contains("peripheral.find(\"void_reclaimer:iris_hatch\")"), "the door finds the iris by type");
    }

    @Test
    void theProgramsCompile() {
        for (String[] program : new String[][] {{"patrol", BaseSceneComputer.PATROL}, {"door", BaseSceneComputer.DOOR}, {"door startup", BaseSceneComputer.DOOR_STARTUP},
                {"dockmaster", BaseSceneComputer.DOCKMASTER}, {"startup", BaseSceneComputer.STARTUP}, {"release", BaseSceneComputer.RELEASE}}) {
            assertNull(LuaRun.compileError(program[0], program[1]), program[0] + " does not compile");
        }
    }

    private static List<String> route(String calls) {
        LuaRun.Result result = LuaRun.run("", "route", BaseSceneComputer.ROUTE + "\n" + """
                local function show(points, name)
                  if not points then print("none " .. tostring(name)) return end
                  local parts = {}
                  for _, p in ipairs(points) do parts[#parts + 1] = string.format("%g %g %g", p.x, p.y, p.z) end
                  print(table.concat(parts, " | ") .. " / " .. tostring(name))
                end
                local station = { name = "Base Station", min = { x = -5, y = -5, z = -5 }, max = { x = 5, y = 5, z = 5 } }
                """ + calls);
        assertNull(result.error(), "the route math runs: " + result.out());
        return result.out();
    }

    @Test
    void everyWaypointIsFromHome() {
        assertEquals(List.of("114 4 182 / nil"), route("show({ route.at({ x = 100, y = 4, z = 200 }, { 14, 0, -18 }) })"));
    }

    @Test
    void aClearLegIsFlownStraight() {
        assertEquals(List.of("-20 0 30 / nil"), route("show(route.plan({ x = 20, y = 0, z = 30 }, { x = -20, y = 0, z = 30 }, { station }, 4))"));
    }

    @Test
    void aLegThroughTheStationGoesOverItWithTheMarginToSpare() {
        // Grown by 4, the box tops out at 9: the detour flies at 10.
        assertEquals(List.of("20 10 0 | -20 10 0 | -20 0 0 / Base Station"),
                route("show(route.plan({ x = 20, y = 0, z = 0 }, { x = -20, y = 0, z = 0 }, { station }, 4))"));
    }

    @Test
    void aLegPassingWithinTheMarginIsADetourToo() {
        // 7 blocks from the box's side, inside the margin of 9.
        assertEquals("Base Station", route("show(route.plan({ x = 20, y = 0, z = 12 }, { x = -20, y = 0, z = 12 }, { station }, 9))").get(0).split(" / ")[1]);
    }

    @Test
    void withTheWayOverBlockedItGoesUnder() {
        assertEquals(List.of("20 -10 0 | -20 -10 0 | -20 0 0 / Base Station"), route("""
                local lid = { name = "lid", min = { x = -30, y = 8, z = -30 }, max = { x = 30, y = 12, z = 30 } }
                show(route.plan({ x = 20, y = 0, z = 0 }, { x = -20, y = 0, z = 0 }, { station, lid }, 4))
                """));
    }

    @Test
    void aVesselNearTheStationFliesStraightOut() {
        // Docked, home is inside the station's grown box: the first leg leaves it.
        assertEquals(List.of("30 0 0 / nil"), route("show(route.plan({ x = 7, y = 0, z = 0 }, { x = 30, y = 0, z = 0 }, { station }, 4))"));
    }

    /** Runs {@code door watch} over the events {@code script} lists, with stand-ins for the iris, redstone, timers and files; what the iris was told. */
    private static List<String> doorWatch(String script) {
        LuaRun.Result result = LuaRun.run("""
                __files, __input, __timers = {}, {}, 0
                peripheral = { find = function(kind)
                  if kind ~= "void_reclaimer:iris_hatch" then return nil end
                  return { open = function() print("open") end, close = function() print("close") end }
                end }
                redstone = { getSides = function() return { "left", "right", "back" } end, getInput = function(side) return __input[side] == true end }
                fs = { exists = function(name) return __files[name] ~= nil end }
                os = os or {}
                function os.startTimer() __timers = __timers + 1 return __timers end
                local events = {
                """ + script + """
                }
                local next = 0
                function os.pullEventRaw()
                  next = next + 1
                  local step = events[next]
                  if not step then error("no more events") end
                  return step()
                end
                """, "door", BaseSceneComputer.DOOR, "watch");
        assertTrue(result.error() != null && result.error().contains("no more events"), "door watch ends only when the events do: " + result.error());
        return result.out();
    }

    @Test
    void theDoorKeepsItOpenAsLongAsTheChatSays() {
        assertTrue(BaseSceneComputer.DOOR.contains("local seconds = " + com.voidreclaimer.debug.BaseScene.DOOR_SECONDS + "\n"), "door's seconds are BaseScene.DOOR_SECONDS");
    }

    @Test
    void aButtonOpensTheDoorUntilItsTimer() {
        assertEquals(List.of("open", "close"), doorWatch("""
                function() __input.back = true return "redstone" end,
                function() __input.back = false return "redstone" end,
                function() return "timer", 1 end,
                """));
    }

    @Test
    void anOldTimerDoesNotShutTheDoorAndDoorOpenHoldsIt() {
        assertEquals(List.of("open", "open"), doorWatch("""
                function() __input.left = true return "redstone" end,
                function() __input.left = false __input.right = true return "redstone" end,
                function() return "timer", 1 end,
                function() __files["door.hold"] = true return "timer", 2 end,
                """));
    }

    /** Runs the dockmaster over the events {@code script} lists, with stand-ins; what it did to the clamp, with the events' own marks. */
    private static List<String> dockmaster(String script) {
        LuaRun.Result result = LuaRun.run("""
                __input, __docked, __scans, __timers = {}, true, {}, 0
                local clamp = { getDockedName = function() return "Base Vessel" end, isDocked = function() return __docked end,
                  release = function() __docked = false print("released") return "RELEASED" end }
                local modem = { isWireless = function() return true end }
                local sensor = { scan = function() return table.remove(__scans, 1) or {} end }
                peripheral = {
                  find = function(kind) if kind == "void_reclaimer:docking_clamp" then return clamp elseif kind == "modem" then return modem
                    elseif kind == "void_reclaimer:vessel_sensor" then return sensor end end,
                  getName = function(p) if p == clamp then return "front" end return "top" end,
                }
                rednet = { open = function() end, host = function() end, send = function() end }
                redstone = { getSides = function() return { "front", "back", "left", "right", "top", "bottom" } end,
                  getInput = function(side) return __input[side] == true end,
                  setOutput = function(side, on) if side == "front" then print("clamp power " .. tostring(on)) elseif on then print("power " .. side) end end }
                os = os or {}
                function os.startTimer() __timers = __timers + 1 return __timers end
                local events = {
                """ + script + """
                }
                local next = 0
                function os.pullEvent()
                  next = next + 1
                  local step = events[next]
                  if not step then error("no more events") end
                  return step()
                end
                """, "dockmaster", BaseSceneComputer.DOCKMASTER);
        assertTrue(result.error() != null && result.error().contains("no more events"), "the dockmaster ends only when the events do: " + result.error());
        return result.out().stream().filter(line -> line.startsWith("clamp power") || line.startsWith("power") || line.equals("released") || line.startsWith("tick")).toList();
    }

    @Test
    void theReleaseButtonLetsGoAndTheClampIsPoweredOnceTheVesselIsAway() {
        assertEquals(List.of("clamp power true", "clamp power false", "released", "tick 1", "tick 2", "clamp power true"), dockmaster("""
                function() __input.left = true return "redstone" end,
                function() __input.left = false return "redstone" end,
                function() print("tick 1") __scans = { { { name = "Base Vessel", distance = 2 } }, { { name = "Base Vessel", distance = 7 } } } return "timer", 1 end,
                function() print("tick 2") return "timer", 2 end,
                """));
    }

    @Test
    void theDockmastersOwnSignalAtTheClampIsNoPress() {
        assertEquals(List.of("clamp power true"), dockmaster("""
                function() __input.front = true return "redstone" end,
                """));
    }

    @Test
    void itFindsBothByTheirPeripheralTypes() {
        assertTrue(BaseSceneComputer.PATROL.contains("peripheral.find(\"void_reclaimer:helm\")"), "finds the Helm by type");
        assertTrue(BaseSceneComputer.DOCKMASTER.contains("peripheral.find(\"void_reclaimer:docking_clamp\")"), "the dockmaster finds the clamp by type");
        assertTrue(BaseSceneComputer.PATROL.contains("rednet.lookup(\"base_dock\", \"dockmaster\")")
                && BaseSceneComputer.DOCKMASTER.contains("rednet.host(\"base_dock\", \"dockmaster\")"), "patrol looks up the host the dockmaster names");
    }

    @Test
    void startupFliesOnAfterTheNoteAndPatrolLeavesIt() {
        assertTrue(BaseSceneComputer.STARTUP.contains("fs.exists(\"" + BaseSceneComputer.NOTE + "\")"), "startup reads the note");
        assertTrue(BaseSceneComputer.PATROL.contains("fs.open(\"" + BaseSceneComputer.NOTE + "\", \"w\")"), "patrol leaves the note");
        assertTrue(BaseSceneComputer.STARTUP.contains("shell.run(\"" + BaseSceneComputer.PROGRAM_NAME + "\", \"fly\")"), "startup runs patrol");
    }
}
