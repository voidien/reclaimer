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
        // The rangefinder lands in its own branch; patrol checks for it before calling (theRangefinderIsOptional). Once
        // VesselSensorPeripheral offers range, this line changes nothing.
        missing.remove("range");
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

    @Test
    void aRayIsTheWaysDirectionAndLength() {
        assertEquals(List.of("3 -4 12 13"), route("print(string.format('%g %g %g %g', route.ray({ x = 1, y = 4, z = -2 }, { x = 4, y = 0, z = 10 })))"));
    }

    private static final String SHOW_BOX = """
            local function box(b)
              if not b then print("none") return end
              print(string.format("%g %g %g | %g %g %g / %s, keep %g", b.min.x, b.min.y, b.min.z, b.max.x, b.max.y, b.max.z, b.name, b.keep))
            end
            """;

    @Test
    void aHitBeforeTheEndBecomesABoxRoundIt() {
        assertEquals(List.of("8 -2 -2 | 12 2 2 / a drifting rock at 10 0 0, keep 6.5", "18 -2 -2 | 22 2 2 / minecraft:stone at 20 0 0, keep 26.4", "1 -2 -2 | 5 2 2 / minecraft:stone at 3 0 0, keep 1"), route(SHOW_BOX + """
                box(route.obstacle({ distance = 10, x = 10, y = 0, z = 0, vessel = "void_reclaimer:drifting_rock" }, 30, {}, 2))
                box(route.obstacle({ distance = 29.9, x = 20, y = 0, z = 0, block = "minecraft:stone" }, 30, {}, 2))
                box(route.obstacle({ distance = 3, x = 3, y = 0, z = 0, block = "minecraft:stone" }, 30, {}, 2))
                """));
    }

    @Test
    void aNearFindIsGrownOnlySoFarThatTheVesselIsOutsideIt() {
        // A rock 9 blocks ahead, half 2: grown by the clearance of 9 it would hold the vessel and the way would count as clear;
        // grown by its keep of 5.5 it tops out at 7.5, so over it at 8.5.
        assertEquals(List.of("0 8.5 0 | 0 8.5 -18 | 0 0 -18 / a drifting rock at 0 0 -9"), route("""
                local rock = route.obstacle({ distance = 9, x = 0, y = 0, z = -9, vessel = "void_reclaimer:drifting_rock" }, 18, {}, 2)
                show(route.plan({ x = 0, y = 0, z = 0 }, { x = 0, y = 0, z = -18 }, { rock }, 9))
                """));
    }

    @Test
    void aHitPastTheEndOrInAKnownBoxOrNoneIsNothing() {
        // The station's skin is at x = 5: a hit on it, a hair outside from rounding, is the scan's box already.
        assertEquals(List.of("none", "none", "none", "none"), route(SHOW_BOX + """
                box(route.obstacle(nil, 30, { station }, 2))
                box(route.obstacle({ distance = 30, x = 40, y = 0, z = 0, block = "minecraft:stone" }, 30, {}, 2))
                box(route.obstacle({ distance = 34, x = 44, y = 0, z = 0, block = "minecraft:stone" }, 30, {}, 2))
                box(route.obstacle({ distance = 15, x = 5.2, y = 0, z = 0, vessel = "Base Station" }, 30, { station }, 2))
                """));
    }

    /**
     * Flies {@code patrol} from the first leg's point with stand-ins for the Helm (each hold puts the vessel there at once), files and a
     * Vessel Sensor whose scan finds nothing; {@code range} is the sensor's {@code range} field in Lua, or nil for none. What it said and
     * flew, one "fly x y z" for each hold.
     */
    private static List<String> patrol(String range) {
        LuaRun.Result result = LuaRun.run("""
                __pos = { x = 14, y = 0, z = 0 }
                local helm = {
                  getPosition = function() return { x = __pos.x, y = __pos.y, z = __pos.z } end,
                  holdPosition = function(x, y, z) __pos = { x = x, y = y, z = z } print(string.format("fly %g %g %g", x, y, z)) return true end,
                  isDocked = function() return false end, isOnShip = function() return true end, getPilot = function() return nil end,
                  getVesselName = function() return "Base Vessel" end, getDockedTo = function() return nil end, hasControl = function() return true end,
                  getSupplies = function() return { energy = 0, energyCapacity = 0, fuel = 0 } end, clearAutopilot = function() end,
                }
                local sensor = { scan = function() return {} end, range = """ + range + """
                 }
                peripheral = { find = function(kind)
                  if kind == "void_reclaimer:helm" then return helm elseif kind == "void_reclaimer:vessel_sensor" then return sensor end
                end }
                local file = { writeLine = function() end, write = function() end, close = function() end, readAll = function() return "home" end }
                fs = { open = function() return file end, exists = function(name) return name == "patrol.home" end }
                textutils.unserialize = function() return { x = 0, y = 0, z = 0 } end
                function sleep() end
                shell = { run = function(name) print("run " .. name) end }
                """, "patrol", BaseSceneComputer.PATROL);
        assertNull(result.error(), "patrol flies to the end: " + result.out());
        assertEquals("run dock", result.out().get(result.out().size() - 1), "patrol ends by docking: " + result.out());
        return result.out();
    }

    private static List<String> flown(List<String> out) {
        return out.stream().filter(line -> line.startsWith("fly ")).toList();
    }

    private static final List<String> THE_LOOP = List.of("fly 14 0 0", "fly 14 0 -18", "fly -30 4 -18", "fly -30 4 18", "fly 14 0 18", "fly 14 0 0");

    @Test
    void theRangefinderIsOptional() {
        List<String> out = patrol("nil");
        assertEquals(THE_LOOP, flown(out));
        assertEquals(1, out.stream().filter(line -> line.contains("no rangefinder")).count(), "one line says so: " + out);
    }

    @Test
    void aRangefinderThatErrsIsLeftAloneAndTheLoopFlown() {
        List<String> out = patrol("function() __rays = (__rays or 0) + 1 error('not enough FE', 0) end");
        assertEquals(THE_LOOP, flown(out));
        assertEquals(List.of("ERR: The rangefinder would not look (not enough FE): routing round what the scan finds alone."),
                out.stream().filter(line -> line.contains("rangefinder")).toList());
    }

    @Test
    void aRockTheScanMissesIsFlownOver() {
        // The first ray, north along leg 2 (18 blocks, reaching 9 past), hits a rock 9 blocks out; every later ray is clear.
        List<String> out = patrol("""
                function(dx, dy, dz, reach)
                  print(string.format("ray %g %g %g %g", dx, dy, dz, reach))
                  __rays = (__rays or 0) + 1
                  if __rays == 1 then return { distance = 9, x = 14, y = 0, z = -9, vessel = "void_reclaimer:drifting_rock" } end
                  return nil
                end""");
        // Grown by its keep of 5.5, the rock's box tops out at 7.5: over it at 8.5.
        assertEquals(List.of("fly 14 0 0", "fly 14 8.5 0", "fly 14 8.5 -18", "fly 14 0 -18", "fly -30 4 -18", "fly -30 4 18", "fly 14 0 18", "fly 14 0 0"),
                flown(out));
        assertEquals("ray 0 0 -18 27", out.stream().filter(line -> line.startsWith("ray ")).findFirst().orElseThrow());
        assertTrue(out.contains("  The rangefinder sees a drifting rock at 14 0 -9, which the scan does not list: planning the leg again."), "says what it saw: " + out);
        assertTrue(out.contains("  Detour round a drifting rock at 14 0 -9: 2 extra waypoints."), "and the detour: " + out);
        // One ray a way: leg 2's first look, its 3 detour ways, and the 4 legs after it (leg 1 starts at its end).
        assertEquals(8, out.stream().filter(line -> line.startsWith("ray ")).count(), "one ray a way: " + out);
    }

    @Test
    void aWallOfFindsStopsLookingAfterTheCap() {
        List<String> out = patrol("""
                function(dx, dy, dz, reach)
                  print("ray")
                  __rays = (__rays or 0) + 1
                  local here, len = __pos, math.sqrt(dx * dx + dy * dy + dz * dz)
                  return { distance = 3, x = here.x + 3 * dx / len, y = here.y + 3 * dy / len + 10 * __rays, z = here.z + 3 * dz / len, block = "minecraft:stone" }
                end""");
        // Every ray of 5 legs (leg 1 starts at its end) finds stone, each time somewhere new (off the way, so the plan stays straight):
        // 3 finds and 3 rays a leg, then flown without looking.
        assertEquals(15, out.stream().filter(line -> line.startsWith("  The rangefinder sees")).count(), "3 finds a leg: " + out);
        assertEquals(5, out.stream().filter(line -> line.contains("3 finds this leg")).count(), "the cap, each leg: " + out);
        assertEquals(15, out.stream().filter(line -> line.equals("ray")).count(), "no ray past the cap: " + out);
        assertEquals(THE_LOOP, flown(out));
        assertTrue(out.contains("ERR:   3 finds this leg: the rest of it is flown without looking again."), "says it stops looking: " + out);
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
