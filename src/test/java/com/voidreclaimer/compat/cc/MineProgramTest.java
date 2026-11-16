package com.voidreclaimer.compat.cc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The {@code mine} program we put in CC: Tweaked's ROM (CC track, item 13, the owner's "dead-reckoning mine program"), run on CC's own Lua VM
 * ({@link LuaRun}) in a stand-in world: stone and ore in a grid, a turtle that moves, digs and burns fuel as CC's does, and a prospector that gives the
 * nearest block of each ore as an offset in world axes (x east, y up, z south), as {@code ProspectorTurtleUpgrade} does. What the program may call
 * on the real peripheral is {@link ShippedProgramsTest}'s.
 *
 * <p>The one thing that must never fail is the way home: whatever the fuel, the turtle ends where it began.
 */
class MineProgramTest {
    private static final Path ROOT = root();
    private static final String PROGRAM = "src/main/resources/data/computercraft/lua/rom/programs/mine.lua";

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    /**
     * The world and the turtle. {@code __t} is the turtle's cell and its compass facing (0 north, 1 east, 2 south, 3 west); {@code __fuel},
     * {@code __scanFuel} and {@code __digFuel} are what it has and what a scan and a dig burn; {@code __bag} fills towards {@code __space}.
     * The prospector's {@code getFacing} names the compass way when {@code __facing} is set, and gives nil when not (a vessel turned off every
     * way); {@code __prospectorTable.getFacing = nil} takes the function away, as an older prospector had it.
     */
    private static final String WORLD = """
            __world, __hard, __dug = {}, {}, {}
            __t = { x = 0, y = 0, z = 0, c = 1 }
            __fuel, __scanFuel, __digFuel, __range = 1000, 10, 1, 128
            __bag, __space = 0, 100
            __tool, __prospector, __facing = true, true, false
            local DIRS = { [0] = { 0, -1 }, { 1, 0 }, { 0, 1 }, { -1, 0 } }
            local function key(x, y, z) return x .. "," .. y .. "," .. z end
            function __put(x, y, z, name) __world[key(x, y, z)] = name end
            function __hardAt(x, y, z) __hard[key(x, y, z)] = true end
            function __fill(x1, y1, z1, x2, y2, z2, name)
              for x = x1, x2 do for y = y1, y2 do for z = z1, z2 do __world[key(x, y, z)] = name end end end
              __world[key(__t.x, __t.y, __t.z)] = nil
            end
            local function cell(side)
              local t = __t
              if side == "up" then return t.x, t.y + 1, t.z end
              if side == "down" then return t.x, t.y - 1, t.z end
              local d = DIRS[t.c]
              return t.x + d[1], t.y, t.z + d[2]
            end
            local function spend(n)
              if __fuel == "unlimited" then return true end
              if __fuel < n then return false end
              __fuel = __fuel - n
              return true
            end
            local function dig(side)
              if not __tool then return false, "No tool to dig with" end
              local k = key(cell(side))
              local name = __world[k]
              if not name then return false, "Nothing to dig here" end
              if __hard[k] then return false, "Unbreakable block detected" end
              if not spend(__digFuel) then return false, "Out of fuel" end
              __world[k] = nil
              __bag = __bag + 1
              __dug[#__dug + 1] = name
              return true
            end
            local function inspect(side)
              local name = __world[key(cell(side))]
              if name then return true, { name = name } end
              return false, "No block to inspect"
            end
            local function move(side)
              local x, y, z = cell(side)
              if __world[key(x, y, z)] then return false, "Movement obstructed" end
              if not spend(1) then return false, "Out of fuel" end
              __t.x, __t.y, __t.z = x, y, z
              return true
            end
            turtle = {
              getFuelLevel = function() return __fuel end,
              getItemCount = function(slot) if slot == 16 and __bag >= __space then return 1 end return 0 end,
              turnRight = function() __t.c = (__t.c + 1) % 4 return true end,
              turnLeft = function() __t.c = (__t.c + 3) % 4 return true end,
              detect = function() return __world[key(cell("front"))] ~= nil end,
              detectUp = function() return __world[key(cell("up"))] ~= nil end,
              detectDown = function() return __world[key(cell("down"))] ~= nil end,
              inspect = function() return inspect("front") end,
              inspectUp = function() return inspect("up") end,
              inspectDown = function() return inspect("down") end,
              dig = function() return dig("front") end,
              digUp = function() return dig("up") end,
              digDown = function() return dig("down") end,
              forward = function() return move("front") end,
              up = function() return move("up") end,
              down = function() return move("down") end,
            }
            local prospector = {
              getScanFuel = function() return __scanFuel end,
              getRange = function() return __range end,
              getFacing = function()
                if __facing then return ({ [0] = "north", "east", "south", "west" })[__t.c] end
                return nil
              end,
              scan = function()
                if not spend(__scanFuel) then error("Out of fuel", 0) end
                local nearest = {}
                for k, name in pairs(__world) do
                  if name:find("_ore", 1, true) then
                    local x, y, z = k:match("^(-?%d+),(-?%d+),(-?%d+)$")
                    x, y, z = tonumber(x) - __t.x, tonumber(y) - __t.y, tonumber(z) - __t.z
                    local d = math.sqrt(x * x + y * y + z * z)
                    local best = nearest[name]
                    if d <= __range and (not best or d < best.distance or (d == best.distance and k < best.k)) then
                      nearest[name] = { x = x, y = y, z = z, block = name, distance = d, k = k }
                    end
                  end
                end
                local list = {}
                for _, mark in pairs(nearest) do list[#list + 1] = mark end
                table.sort(list, function(a, b)
                  if a.distance ~= b.distance then return a.distance < b.distance end
                  return a.k < b.k
                end)
                return list
              end,
            }
            __prospectorTable = prospector
            peripheral = { find = function(kind) if kind == "void_reclaimer:ore_prospector" and __prospector then return prospector end end }
            """;

    /** The program in a function of its own, so its top-level returns end the program and the state is reported after it. */
    private static String wrapped() throws IOException {
        return "local function __main(...)\n" + Files.readString(ROOT.resolve(PROGRAM)) + "\nend\n__main(...)\n"
                + "print(string.format(\"STATE %d %d %d %d %s %d %s\", __t.x, __t.y, __t.z, __t.c, tostring(__fuel), __bag, #__dug > 0 and table.concat(__dug, \",\") or \"-\"))\n";
    }

    /** What a run said, where the turtle ended, and what it dug (everything it took out, stone too, in order). */
    record Ran(List<String> said, int x, int y, int z, int facing, String fuel, int bag, List<String> dug) {
        boolean home() {
            return x == 0 && y == 0 && z == 0;
        }
    }

    private static Ran mine(String setup, String... args) throws IOException {
        LuaRun.Result result = LuaRun.run(WORLD + setup, "mine.lua", wrapped(), args);
        assertNull(result.error(), "the program ended with an error");
        List<String> out = new ArrayList<>(result.out());
        String[] state = out.remove(out.size() - 1).split(" ");
        assertEquals("STATE", state[0], "the state line the test adds");
        List<String> dug = state[7].equals("-") ? List.of() : List.of(state[7].split(","));
        return new Ran(out, Integer.parseInt(state[1]), Integer.parseInt(state[2]), Integer.parseInt(state[3]), Integer.parseInt(state[4]), state[5],
                Integer.parseInt(state[6]), dug);
    }

    /** A cube of stone round the turtle's cell, {@code r} each way, with the ore blocks the setup then puts in it. */
    private static String rock(int r) {
        return "__fill(-" + r + ", -" + r + ", -" + r + ", " + r + ", " + r + ", " + r + ", \"minecraft:stone\")\n";
    }

    private static String ore(int x, int y, int z, String name) {
        return "__put(" + x + ", " + y + ", " + z + ", \"minecraft:" + name + "\")\n";
    }

    private static int count(List<String> dug, String name) {
        return (int) dug.stream().filter(name::equals).count();
    }

    @Test
    void itDigsToTheOreAndBackAndCountsEveryFuelItBurns() throws IOException {
        // facing east, told so: a scan (10), three cells of stone ahead (a dig and a step each: 6), the ore itself (1) and three steps back
        Ran ran = mine(rock(6) + ore(4, 0, 0, "iron_ore"), "iron", "east", "1");
        assertEquals(List.of("Dug 1 block (1 iron_ore), as many as asked.", "Back where it started, with 980 of fuel left."), ran.said());
        assertTrue(ran.home() && ran.facing() == 1, "home, facing the way it began: " + ran);
        assertEquals(3, count(ran.dug(), "minecraft:stone"));
        assertEquals(1, count(ran.dug(), "minecraft:iron_ore"));
    }

    @Test
    void withoutBeingToldItWorksOutWhichWayItFacesFromTwoScansWhicheverWayThatIs() throws IOException {
        int[][] ores = { { 5, 0, 0 }, { -4, 0, 2 }, { 2, 3, -5 }, { 0, -3, 1 }, { 0, 0, 3 }, { -1, 2, -2 } };
        for (int facing = 0; facing < 4; facing++) {
            for (int[] at : ores) {
                Ran ran = mine("__t.c = " + facing + "\n" + rock(7) + ore(at[0], at[1], at[2], "iron_ore"), "iron", "1");
                String where = "facing " + facing + ", ore at " + java.util.Arrays.toString(at) + ": " + ran;
                assertEquals(1, count(ran.dug(), "minecraft:iron_ore"), "it dug the ore, and only it as ore: " + where);
                assertTrue(ran.home(), "back where it began: " + where);
                assertEquals(facing, ran.facing(), "facing the way it began: " + where);
                assertTrue(ran.said().get(0).startsWith("Dug 1 block (1 iron_ore)"), where);
            }
        }
    }

    @Test
    void itDoesNotTakeItsFirstStepIntoAnOreItCameFor() throws IOException {
        // the ore is right in front, and the turtle does not know which way that is: the step that tells it must go elsewhere
        for (int facing = 0; facing < 4; facing++) {
            int[][] ahead = { { 0, 0, -1 }, { 1, 0, 0 }, { 0, 0, 1 }, { -1, 0, 0 } };
            int[] at = ahead[facing];
            Ran ran = mine("__t.c = " + facing + "\n" + rock(4) + ore(at[0], at[1], at[2], "iron_ore") + ore(0, 3, 0, "gold_ore"), "iron", "1");
            assertEquals(1, count(ran.dug(), "minecraft:iron_ore"), "facing " + facing + ": " + ran);
            assertEquals(0, count(ran.dug(), "minecraft:gold_ore"), "the gold it was not sent for stays: " + ran);
            // dug by its own count, not eaten by the step that was to tell it which way it faces (that step would end the run as lost)
            assertTrue(ran.said().get(0).startsWith("Dug 1 block (1 iron_ore)"), "facing " + facing + ": " + ran);
            assertTrue(ran.home() && ran.facing() == facing, ran.toString());
        }
    }

    @Test
    void aWordKeepsItToTheOreItNames() throws IOException {
        String world = rock(6) + ore(2, 0, 0, "iron_ore") + ore(0, 0, 4, "gold_ore");
        Ran gold = mine("__t.c = 0\n" + world, "gold", "north", "5");
        assertEquals(1, count(gold.dug(), "minecraft:gold_ore"));
        assertEquals(0, count(gold.dug(), "minecraft:iron_ore"), "the nearer iron was not asked for");
        assertEquals("Dug 1 block (1 gold_ore) and turned for home: nothing more of it is in reach.", gold.said().get(0));
        Ran any = mine("__t.c = 2\n" + world, "south", "2");
        assertEquals("Dug 2 blocks (1 iron_ore, 1 gold_ore), as many as asked.", any.said().get(0), "no word: the nearest of any, nearest first");
        assertTrue(any.home());
    }

    @Test
    void itGoesOnAlongAVeinAndTakesWhatItCan() throws IOException {
        Ran ran = mine(rock(8) + ore(3, 0, 0, "iron_ore") + ore(4, 0, 0, "iron_ore") + ore(5, 0, 0, "iron_ore") + ore(5, 1, 0, "iron_ore"), "iron", "east", "9");
        assertEquals(4, count(ran.dug(), "minecraft:iron_ore"), ran.toString());
        assertEquals("Dug 4 blocks (4 iron_ore) and turned for home: nothing more of it is in reach.", ran.said().get(0));
        assertTrue(ran.home());
        // the first count is the nearest to the turtle: 8 is what it takes when nothing is said
        Ran eight = mine(rock(8) + ore(1, 0, 0, "iron_ore") + ore(2, 0, 0, "iron_ore") + ore(3, 0, 0, "iron_ore") + ore(4, 0, 0, "iron_ore")
                + ore(5, 0, 0, "iron_ore") + ore(6, 0, 0, "iron_ore") + ore(7, 0, 0, "iron_ore") + ore(8, 0, 0, "iron_ore") + ore(8, 1, 0, "iron_ore"), "iron", "east");
        assertEquals(8, count(eight.dug(), "minecraft:iron_ore"), "8 blocks when no number is given");
        assertEquals("Dug 8 blocks (8 iron_ore), as many as asked.", eight.said().get(0));
    }

    @Test
    void aWrongWayToldIsFoundOutBeforeAnythingIsDugOrCountedAndTheTurtleComesHome() throws IOException {
        // the turtle faces east (the stand-in's start), and is told north
        Ran ran = mine(rock(8) + ore(3, 0, 0, "iron_ore") + ore(0, 0, 4, "gold_ore"), "gold", "north", "5");
        assertEquals(0, count(ran.dug(), "minecraft:gold_ore"), ran.toString());
        assertTrue(ran.said().get(0).startsWith("Dug 0 blocks and turned for home: the ore was not where it should be"), ran.said().toString());
        assertTrue(ran.home() && ran.facing() == 1, ran.toString());
        assertTrue(Integer.parseInt(ran.fuel()) > 800, "it gave up after a try or two, not after wandering: " + ran);
    }

    @Test
    void whateverTheFuelItEndsWhereItBeganAndNeverPaysMoreThanItHas() throws IOException {
        for (int dig : new int[] { 0, 1, 3 }) {
            boolean everDug = false;
            boolean everTurnedBack = false;
            for (int fuel = 0; fuel <= 90; fuel++) {
                Ran ran = mine("__t.c = 0; __fuel = " + fuel + "; __digFuel = " + dig + "\n" + rock(8) + ore(6, 0, -2, "iron_ore") + ore(-3, 4, 1, "gold_ore"), "north", "2");
                String where = "fuel " + fuel + ", a dig costs " + dig + ": " + ran;
                assertTrue(ran.home(), "back where it began: " + where);
                assertTrue(Integer.parseInt(ran.fuel()) >= 0, where);
                int ores = count(ran.dug(), "minecraft:iron_ore") + count(ran.dug(), "minecraft:gold_ore");
                if (ores > 0) {
                    everDug = true;
                }
                if (ran.said().stream().anyMatch(line -> line.contains("fuel for the way home") || line.contains("not fuel enough"))) {
                    everTurnedBack = true;
                }
            }
            assertTrue(everDug, "with enough fuel it digs (a dig costs " + dig + ")");
            assertTrue(everTurnedBack, "with too little it says why it turned back (a dig costs " + dig + ")");
        }
    }

    @Test
    void aTurtleWithTooLittleFuelForTheNearestOreDoesNotSetOut() throws IOException {
        // a scan (10), then the ore is 6 cells of stone away: 12 for the way in, more for the way out
        Ran ran = mine("__fuel = 25\n" + rock(8) + ore(7, 0, 0, "iron_ore"), "iron", "east", "1");
        assertEquals(0, count(ran.dug(), "minecraft:iron_ore"));
        assertEquals(List.of("Did not set out: there is not fuel enough to go and come back."), ran.said());
        assertTrue(ran.home());
    }

    @Test
    void untilADigShowsWhatItCostsEightFuelIsHeldBackForIt() throws IOException {
        // the ore is the next cell: after a scan (10), 8 left is not 9 (a dig taken at 8, and a step of 1), and 9 is
        Ran tight = mine("__fuel = 18; __digFuel = 3\n" + rock(3) + ore(1, 0, 0, "iron_ore"), "iron", "east", "1");
        assertEquals(List.of("Did not set out: there is not fuel enough to go and come back."), tight.said(), tight.toString());
        assertEquals(0, count(tight.dug(), "minecraft:iron_ore"));
        Ran enough = mine("__fuel = 19; __digFuel = 3\n" + rock(3) + ore(1, 0, 0, "iron_ore"), "iron", "east", "1");
        assertEquals(1, count(enough.dug(), "minecraft:iron_ore"), enough.toString());
        assertTrue(enough.home(), enough.toString());
    }

    @Test
    void aTurtleThatNeedsNoFuelSaysNothingOfIt() throws IOException {
        Ran ran = mine("__fuel = \"unlimited\"\n" + rock(6) + ore(3, 0, 0, "iron_ore"), "iron", "east", "1");
        assertEquals(List.of("Dug 1 block (1 iron_ore), as many as asked.", "Back where it started."), ran.said());
        assertTrue(ran.home());
    }

    @Test
    void whenThereIsNothingToDigItSaysSoAndStaysPut() throws IOException {
        Ran empty = mine(rock(5), "east");
        assertEquals(List.of("Nothing in reach of the prospector."), empty.said());
        assertTrue(empty.home() && empty.dug().isEmpty());
        assertEquals("990", empty.fuel(), "a scan is all it spent");
        Ran other = mine(rock(5) + ore(2, 0, 0, "iron_ore"), "gold", "east");
        assertEquals(List.of("Nothing with \"gold\" in its name in reach of the prospector."), other.said());
        assertTrue(other.home() && other.dug().isEmpty());
    }

    @Test
    void aTurtleWithNothingToDigWithSaysSoAndComesHome() throws IOException {
        Ran ran = mine("__tool = false\n" + rock(6) + ore(3, 0, 0, "iron_ore"), "iron", "east");
        assertEquals(List.of("Did not set out: it has nothing to dig with."), ran.said());
        assertTrue(ran.home() && ran.dug().isEmpty());
    }

    @Test
    void somethingItCannotBreakStopsItAndItComesHome() throws IOException {
        Ran ran = mine(rock(6) + ore(4, 0, 0, "iron_ore") + "__hardAt(2, 0, 0)\n", "iron", "east");
        assertEquals("Dug 0 blocks and turned for home: something it cannot break is in the way.", ran.said().get(0));
        assertTrue(ran.home(), ran.toString());
    }

    @Test
    void aFullBagStopsItAfterTheBlockThatFilledIt() throws IOException {
        // one stone and one ore fill a bag of 2
        Ran ran = mine("__space = 2\n" + rock(6) + ore(2, 0, 0, "iron_ore") + ore(2, 1, 0, "iron_ore"), "iron", "east");
        assertEquals("Dug 1 block (1 iron_ore) and turned for home: its last slot is taken.", ran.said().get(0));
        assertTrue(ran.home());
    }

    @Test
    void anOreItCannotBreakIsLeftAndTheNextIsLookedFor() throws IOException {
        // the iron cannot be broken where it lies; the gold farther off can
        Ran ran = mine(rock(7) + ore(3, 0, 0, "iron_ore") + "__hardAt(3, 0, 0)\n" + ore(0, 0, 5, "gold_ore"), "east", "2");
        assertEquals(1, count(ran.dug(), "minecraft:gold_ore"), ran.toString());
        assertEquals(0, count(ran.dug(), "minecraft:iron_ore"));
        assertTrue(ran.home());
    }

    @Test
    void theGamesOwnFacingNeedsNeitherAWordNorAStepToFindItOut() throws IOException {
        int[][] ores = { { 5, 0, 0 }, { -4, 0, 2 }, { 2, 3, -5 }, { 0, 0, 3 } };
        for (int facing = 0; facing < 4; facing++) {
            for (int[] at : ores) {
                String world = "__t.c = " + facing + "\n" + rock(7) + ore(at[0], at[1], at[2], "iron_ore");
                Ran told = mine("__facing = true\n" + world, "iron", "1");
                String where = "facing " + facing + ", ore at " + java.util.Arrays.toString(at) + ": " + told;
                assertEquals(1, count(told.dug(), "minecraft:iron_ore"), where);
                assertTrue(told.home() && told.facing() == facing, where);
                assertEquals("Dug 1 block (1 iron_ore), as many as asked.", told.said().get(0), "no note when nothing was typed: " + where);
                // without it the turtle takes a step and scans again to learn the way: the game's word saves the second scan, and the step
                Ran guessed = mine(world, "iron", "1");
                assertTrue(Integer.parseInt(told.fuel()) > Integer.parseInt(guessed.fuel()), "it spent less fuel knowing: " + where + " against " + guessed);
            }
        }
    }

    @Test
    void theGamesFacingWinsOverAWordTypedAndTheTurtleSaysSo() throws IOException {
        // the turtle faces east and is told north: the ore east of it is found anyway, and the first thing said is why
        Ran ran = mine("__facing = true\n" + rock(6) + ore(4, 0, 0, "iron_ore"), "iron", "north", "1");
        assertEquals("It faces east, not as told: going by the game.", ran.said().get(0));
        assertEquals(1, count(ran.dug(), "minecraft:iron_ore"), ran.toString());
        assertTrue(ran.home() && ran.facing() == 1, ran.toString());
        // the same word as the game's says nothing
        Ran same = mine("__facing = true\n" + rock(6) + ore(4, 0, 0, "iron_ore"), "iron", "east", "1");
        assertTrue(same.said().get(0).startsWith("Dug 1 block"), same.said().toString());
    }

    @Test
    void aFacingTheGameCannotNameOrAPeripheralWithoutOneLeavesTheTypedWordAndTheStepAsTheyWere() throws IOException {
        // nil (the stand-in's default): the typed word is used
        Ran typed = mine("__t.c = 1\n" + rock(6) + ore(4, 0, 0, "iron_ore"), "iron", "east", "1");
        assertEquals(List.of("Dug 1 block (1 iron_ore), as many as asked.", "Back where it started, with 980 of fuel left."), typed.said());
        // no function at all, and no word: the step and the second scan
        for (int facing = 0; facing < 4; facing++) {
            Ran ran = mine("__prospectorTable.getFacing = nil\n__t.c = " + facing + "\n" + rock(7) + ore(5, 0, 0, "iron_ore"), "iron", "1");
            assertEquals(1, count(ran.dug(), "minecraft:iron_ore"), "facing " + facing + ": " + ran);
            assertTrue(ran.home() && ran.facing() == facing, ran.toString());
        }
    }

    @Test
    void badWordsAndPlacesAreSaidBeforeAnythingMoves() throws IOException {
        assertEquals(List.of("ERR: mine: one word at most. Use: mine [word] [count] [north|east|south|west]"), mine(rock(3), "iron", "gold").said());
        assertEquals(List.of("ERR: mine: this turtle has no Ore Prospector. Craft one into it, with a drill or pickaxe on the other side."),
                mine("__prospector = false\n" + rock(3), "iron").said());
        LuaRun.Result notTurtle = LuaRun.run(WORLD + "turtle = nil\n", "mine.lua", wrapped(), "iron");
        assertTrue(notTurtle.out().get(0).startsWith("ERR: mine: this is not a turtle."), notTurtle.out().toString());
    }
}
