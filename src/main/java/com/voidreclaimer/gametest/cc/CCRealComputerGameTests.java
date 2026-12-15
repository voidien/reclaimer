package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.BlackHoleFoundEvent;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.compat.cc.ChargingPadPeripheral;
import com.voidreclaimer.compat.cc.ListeningComputers;
import com.voidreclaimer.display.HoloProjectorBlockEntity;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.gametest.blackholes.BlackHoleKnownGameTests;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.control.HoloGameTests;
import com.voidreclaimer.gametest.ships.StationGameTests;
import com.voidreclaimer.gametest.PlotTicks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.helper.ChargingPadBlockEntity;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.hull.HullBatteryBlockEntity;
import com.voidreclaimer.hull.HullDoors;
import com.voidreclaimer.link.RelayBlockEntity;
import com.voidreclaimer.link.RelayPower;
import com.voidreclaimer.machine.CloudSiphonBlockEntity;
import com.voidreclaimer.railgun.CargoCrate;
import com.voidreclaimer.railgun.CargoRailgunBlockEntity;
import com.voidreclaimer.railgun.RailgunCatcherBlockEntity;
import com.voidreclaimer.railgun.RailgunFlights;
import com.voidreclaimer.railgun.SensorLink;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.OrbitMath;
import com.voidreclaimer.weather.SpaceWeatherTicker;
import com.voidreclaimer.weather.WeatherState;
import dan200.computercraft.api.ComputerCraftAPI;
import dan200.computercraft.api.filesystem.WritableMount;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * The programs we ship in CC: Tweaked's ROM, run by a real computer (the owner's answer of 2026-11-11: shipped Lua is tested in a GameTest
 * with a real computer, and in a unit test on CC's Lua VM with stand-in peripherals, {@code LuaProgramsTest}). CC has no public call that
 * makes a computer run, so the test does what a player's world does: it places CC's own Computer block, writes a {@code startup.lua} into
 * the computer's folder in the save (CC's public {@link ComputerCraftAPI#createSaveDirMount}), and loads the block entity with the same
 * NBT a saved computer has ({@code ComputerId}, and {@code On}, so it turns itself on). The startup file runs the program in the real shell
 * with the terminal redirected into a window, and writes what the window shows to {@code out.txt}, which the test reads back through the
 * same mount. The peripheral is the real block beside the computer, found by the real {@code peripheral.find}, and every table it returns
 * is converted to Lua by CC's own code. The old scripts found on data cores run the same way: the shipped file is copied from the data packs into the
 * computer's folder (the disk path is {@code CCDataDiskGameTests}'), and a program that never ends by itself is stopped once it has shown
 * what the test reads ({@link #startupUntil}).
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCRealComputerGameTests {
    /** The computers' ids: a computer's folder in the save is {@code computercraft/computer/<id>}. High, so they are no computers a player made. */
    private static final int SURVEY_COMPUTER = 5_226_000;
    private static final int VESSELS_COMPUTER = 5_226_001;
    private static final int ROLL_CALL_COMPUTER = 5_226_002;
    private static final int ADVISORY_COMPUTER = 5_226_003;
    private static final int DOCK_COMPUTER = 5_226_004;
    private static final int ORBIT_KEEPER_COMPUTER = 5_226_005;
    private static final int SHELTER_COMPUTER = 5_226_006;
    private static final int FURNACES_COMPUTER = 5_226_007;
    private static final int BURN_COMPUTER = 5_226_011;
    private static final int FORMATION_COMPUTER = 5_226_012;
    private static final int ROTA_COMPUTER = 5_226_013;
    private static final int STOWAGE_FOUND_COMPUTER = 5_226_014;
    private static final int STOWAGE_MENDED_COMPUTER = 5_226_015;
    private static final int STOKE_FOUND_COMPUTER = 5_226_090;
    private static final int STOKE_MENDED_COMPUTER = 5_226_091;
    private static final int DESK_FOUND_COMPUTER = 5_226_092;
    private static final int DESK_MENDED_COMPUTER = 5_226_093;
    private static final int WORTH_FOUND_COMPUTER = 5_226_094;
    private static final int WORTH_MENDED_COMPUTER = 5_226_095;
    private static final int WEATHER_FOUND_COMPUTER = 5_226_016;
    private static final int WEATHER_MENDED_COMPUTER = 5_226_017;
    private static final int FUEL_FOUND_COMPUTER = 5_226_018;
    private static final int FUEL_MENDED_COMPUTER = 5_226_019;
    private static final int MANIFEST_COMPUTER = 5_226_020;
    private static final int SQUARE_COMPUTER = 5_226_021;
    private static final int DISPATCH_COMPUTER = 5_226_022;
    private static final int DISPATCH_KNOCK_COMPUTER = 5_226_023;
    private static final int ROLL_CALL_TWO_COMPUTER = 5_226_026;
    private static final int GOTO_COMPUTER = 5_226_040;
    private static final int INTERCEPT_COMPUTER = 5_226_041;
    private static final int ASSIST_COMPUTER = 5_226_042;
    private static final int ASSIST_RUN_COMPUTER = 5_226_043;
    private static final int ASSIST_MONITOR_COMPUTER = 5_226_044;
    private static final int ASSIST_VOICE_COMPUTER = 5_226_045;
    private static final int ASSIST_BUDGET_COMPUTER = 5_226_046;
    /** The GameTest pack's storm: two seconds of warning, then three of storm. */
    private static final ResourceLocation STORM = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "test_storm");

    /**
     * Runs a program that ends on its own with the terminal redirected into a window, then writes the window's lines to {@code out.txt}, ending
     * with {@code END}. A program that never ends on its own (a monitor) goes through {@link #startupUntil}: there is no stop after so many
     * seconds, which raced the computer's own thread (2026-11-15).
     */
    public static String startup(String command) {
        return wrapped("shell.run(\"%s\")".formatted(command));
    }

    /**
     * The same, for a program that never ends on its own, stopped once the Lua condition {@code until} holds: asked each tick, whenever the
     * program yields. A stop after so many seconds counts game ticks (CC's timers do), which the GameTest server runs as fast as it can,
     * while the program runs on CC's own thread in real time: under load the ticks were gone before the program had done what the test
     * reads (2026-11-15). A stop on what the program has done waits for it, and the test's own timeout is the bound. The condition may call
     * {@code lines(path)}, how many lines a file holds (0 for none); {@code shows(text)}, whether a line of the window holds {@code text}; and
     * {@code heldFor(asks, ok)}, whether {@code ok} has held on more than {@code asks} asks (a tick each), so a program runs on a while after
     * it has shown its first lines.
     */
    public static String startupUntil(String command, String until) {
        return wrapped("""
                local function lines(path)
                  if not fs.exists(path) then return 0 end
                  local file, count = fs.open(path, "r"), 0
                  while file.readLine() do count = count + 1 end
                  file.close()
                  return count
                end
                local function shows(text)
                  for y = 1, 40 do
                    if window.getLine(y):find(text, 1, true) then return true end
                  end
                  return false
                end
                local held = 0
                local function heldFor(asks, ok)
                  if ok then held = held + 1 end
                  return held > asks
                end
                parallel.waitForAny(function() shell.run("%s") end, function() repeat sleep(0.05) until %s end)""".formatted(command, until));
    }

    /** How long each tick holds the server thread while a test waits on a real computer: see {@link #pace}. */
    private static final long PACE_MILLIS = 3;

    /**
     * Gives a real computer real time while a test waits on it: called once a tick from the test's wait, it holds the server thread
     * {@link #PACE_MILLIS}. The GameTest server ticks unthrottled (601 ticks in 418 ms beside a busy machine), and each call a turtle
     * makes waits for a tick and then for CC's thread, so a test's timeout in ticks can pass in less real time than the program needs.
     */
    public static void pace() {
        try {
            Thread.sleep(PACE_MILLIS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * The one way a test's Lua writes a file the Java side waits on and then reads: {@code writeWhole(path, text)} writes {@code path .. ".part"},
     * closes it, and only then moves it to {@code path}. CC's {@code fs.open(path, "w")} makes the file at once and the text lands at
     * {@code close()}, so a test that waited for the file to be there could read it empty (a red main, 2026-12-10, the towed-rock turtle test).
     * A program prepends it; prepending it twice is harmless. {@code GameTestWholeFilesTest} fails on any other {@code fs.open(..., "w")} in a
     * test's Lua but an empty marker ({@code fs.open(name, "w").close()}). Clear old files with {@link #forgetWhole}.
     */
    public static final String WRITE_WHOLE = """
            local function writeWhole(path, text)
              local part = fs.open(path .. ".part", "w")
              part.write(text)
              part.close()
              if fs.exists(path) then fs.delete(path) end
              fs.move(path .. ".part", path)
            end
            """;

    /** Deletes each file a test's Lua writes whole, and its {@code .part}, so what an earlier run left cannot stand for this one. */
    public static void forgetWhole(WritableMount folder, String... names) throws IOException {
        for (String name : names) {
            for (String file : List.of(name, name + ".part")) {
                if (folder.exists(file)) {
                    folder.delete(file);
                }
            }
        }
    }

    /**
     * Runs the Lua {@code run} with the terminal redirected into a window, then writes {@code out.txt} whole: a first line
     * {@code "<ok> <result>"} of the {@code pcall}, the window's 40 lines with trailing spaces cut, and {@code END}, the form {@link #printed}
     * and the other CC tests' readers expect. The one copy of this wrapper: every CC GameTest's startup goes through it.
     */
    public static String wrapped(String run) {
        return WRITE_WHOLE + """
                local window = window.create(term.current(), 1, 1, 100, 40, false)
                local previous = term.redirect(window)
                local ok, result = pcall(function() %s end)
                term.redirect(previous)
                local lines = { tostring(ok) .. " " .. tostring(result) }
                for y = 1, 40 do
                  lines[#lines + 1] = (window.getLine(y):gsub("%%s+$", ""))
                end
                lines[#lines + 1] = "END"
                writeWhole("out.txt", table.concat(lines, "\\n") .. "\\n")
                """.formatted(run);
    }

    private CCRealComputerGameTests() {}

    public static String read(WritableMount mount, String name) throws IOException {
        try (SeekableByteChannel channel = mount.openForRead(name)) {
            ByteBuffer into = ByteBuffer.allocate((int) channel.size());
            while (into.hasRemaining() && channel.read(into) >= 0) {
                // until the file is read
            }
            return new String(into.array(), StandardCharsets.UTF_8);
        }
    }

    public static void write(WritableMount folder, String name, String text) throws IOException {
        try (SeekableByteChannel out = folder.openFile(name, Set.of(StandardOpenOption.WRITE, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING))) {
            out.write(ByteBuffer.wrap(text.getBytes(StandardCharsets.UTF_8)));
        }
    }

    /** Copies the found script at {@code script} (a path under {@code found_scripts/} of ours) from the data packs into {@code folder}, under its own name. */
    public static void copyFoundScript(ServerLevel level, WritableMount folder, String script) throws IOException {
        ResourceLocation file = ResourceLocation.fromNamespaceAndPath(VoidReclaimer.MOD_ID, "found_scripts/" + script);
        try (var in = level.getServer().getResourceManager().getResourceOrThrow(file).open()) {
            write(folder, script.substring(script.lastIndexOf('/') + 1), new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    /** Puts the computer, with its program and its peripheral blocks around it, in place and turns it on. */
    private static WritableMount startComputer(GameTestHelper helper, ServerLevel level, BlockPos computerAt, int id, String command) throws IOException {
        return startComputerWith(helper, level, computerAt, id, startup(command));
    }

    /**
     * The same with the whole {@code startup.lua} given: {@link #startupUntil} for a program a test stops by what it has done. A test of
     * another class puts a real computer aboard its own rig with it ({@code AeronauticsGameTests.aRealComputerDockedHearsOfTheDockAfterItsRestart}).
     */
    public static WritableMount startComputerWith(GameTestHelper helper, ServerLevel level, BlockPos computerAt, int id, String startupLua, String... foundScripts) throws IOException {
        WritableMount folder = ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + id, 1_000_000L);
        forgetWhole(folder, "out.txt");
        write(folder, "startup.lua", startupLua);
        for (String script : foundScripts) {
            copyFoundScript(level, folder, script);
        }
        Block computer = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("computercraft", "computer_normal"));
        helper.assertTrue(computer != Blocks.AIR, "CC's Computer block is not registered");
        level.setBlock(computerAt, computer.defaultBlockState(), 3);
        BlockEntity entity = level.getBlockEntity(computerAt);
        helper.assertTrue(entity != null, "the Computer block has no block entity");
        CompoundTag saved = new CompoundTag();
        saved.putInt("ComputerId", id);
        saved.putBoolean("On", true);
        entity.loadWithComponents(saved, level.registryAccess());
        entity.setChanged();
        return folder;
    }

    /** Whether the computer's folder holds the marker file a test's own startup writes when the program has got so far. */
    private static boolean marked(GameTestHelper helper, WritableMount folder, String marker) {
        try {
            return folder.exists(marker);
        } catch (IOException e) {
            helper.fail("reading the computer's folder: " + e);
            return false;
        }
    }

    /** The lines the program printed, once the computer has finished; an assertion failure (and so a retry) until then. */
    public static List<String> printed(GameTestHelper helper, WritableMount folder) {
        try {
            helper.assertTrue(folder.exists("out.txt"), "the computer has not written out.txt yet: it is not on, or the program is still running");
            String text = read(folder, "out.txt");
            helper.assertTrue(text.endsWith("END\n"), "out.txt is not finished: " + text);
            List<String> lines = text.lines().toList();
            helper.assertTrue(lines.get(0).startsWith("true"), "the shell did not run the program: " + lines.get(0));
            return lines.subList(1, lines.size() - 1).stream().filter(line -> !line.isEmpty()).toList();
        } catch (IOException e) {
            helper.fail("reading the computer's folder: " + e);
            return List.of();
        }
    }

    /**
     * A computer with a Survey Scanner beside it runs {@code vr survey}: CC's shell finds {@code vr} in our ROM, {@code vr} runs the ROM's
     * {@code survey} by its path, {@code peripheral.find} finds the real scanner, and the two rocks in reach come out as the table the program
     * prints, nearest first.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "cc_real_computer")
    public static void aRealComputerRunsSurveyBesideARealScanner(GameTestHelper helper) {
        BlockPos computerAt = new BlockPos(522_600, 80, 0);
        TestAreas.inLoadedArea(helper, computerAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos scannerAt = computerAt.east();
            level.setBlock(scannerAt, ModBlocks.SURVEY_SCANNER.get().defaultBlockState(), 3);
            level.setBlock(scannerAt.above(3), ModBlocks.ASTEROID_IRON_ORE.get().defaultBlockState(), 3);
            level.setBlock(scannerAt.north(5), ModBlocks.RICH_ASTEROID_ICE.get().defaultBlockState(), 3);
            WritableMount folder;
            try {
                folder = startComputer(helper, level, computerAt, SURVEY_COMPUTER, "vr survey");
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            helper.succeedWhen(() -> {
                pace();
                List<String> lines = printed(helper, folder);
                helper.assertTrue(lines.size() == 4, "survey printed " + lines.size() + " lines, not the count, the heads and two rocks: " + lines);
                helper.assertTrue(lines.get(0).startsWith("2 of 2 blocks in reach (") && lines.get(0).endsWith(" blocks), nearest first"), "the count line: " + lines.get(0));
                helper.assertTrue(lines.get(1).startsWith("block") && lines.get(1).endsWith("away"), "the column heads: " + lines.get(1));
                helper.assertTrue(lines.get(2).equals(String.format("%-26s %+5d %+5d %+5d %7.1f", "asteroid_iron_ore", 0, 3, 0, 3.0).stripTrailing()), "the near rock: " + lines.get(2));
                helper.assertTrue(lines.get(3).equals(String.format("%-26s %+5d %+5d %+5d %7.1f", "rich_asteroid_ice", 0, 0, -5, 5.0).stripTrailing()), "the far rock: " + lines.get(3));
                level.setBlock(computerAt, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(scannerAt, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(scannerAt.above(3), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(scannerAt.north(5), Blocks.AIR.defaultBlockState(), 3);
            });
        });
    }

    /**
     * A real computer with no key runs {@code assist}: CC's shell finds it in our ROM, its {@code require "vr.assist"} finds our module (not the program itself, which a require looks beside first), and it
     * says how to set a key and sends nothing. CC's {@code help} finds the program's page and the reference's pages in the folder
     * {@code vr}, and the module reads the reference the daemon is sent from the ROM, and the CC sheet ({@code help vr/cc-api}) Haiku is
     * sent. An unlabelled computer is "unit" and its id.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "cc_real_computer")
    public static void aRealComputerWithNoKeyRunsAssistAndFindsItsHelpAndTheReference(GameTestHelper helper) {
        BlockPos computerAt = new BlockPos(527_400, 80, 0);
        TestAreas.inLoadedArea(helper, computerAt, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            WritableMount folder;
            try {
                folder = startComputerWith(helper, level, computerAt, ASSIST_COMPUTER, wrapped("""
                        shell.run("assist")
                        print("help " .. tostring(help.lookup("assist") ~= nil) .. " " .. tostring(help.lookup("vr/helm") ~= nil)
                          .. " " .. tostring(help.lookup("vr/index") ~= nil))
                        local assist = require "vr.assist"
                        local index = assist.index()
                        print("name " .. assist.name())
                        print("index " .. tostring(index ~= nil and index:find("# Void Reclaimer: CC functions", 1, true) ~= nil))
                        local sheet = assist.sheet()
                        print("sheet " .. tostring(help.lookup("vr/cc-api") ~= nil) .. " "
                          .. tostring(sheet ~= nil and sheet:find("# CC: Tweaked, in short", 1, true) ~= nil))
                        """));
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            helper.succeedWhen(() -> {
                pace();
                List<String> lines = printed(helper, folder);
                helper.assertTrue(lines.equals(List.of("> no key set. Run \"assist key\" to set one.", "help true true true",
                        "name unit " + ASSIST_COMPUTER, "index true", "sheet true true")), "what the computer printed: " + lines);
                level.setBlock(computerAt, Blocks.AIR.defaultBlockState(), 3);
            });
        });
    }

    /**
     * {@code assist voice} on a real computer: CC's own {@code settings} keep the voice the player picks, a voice it does not know is
     * refused and leaves it as it was, and the module builds a request with the chat voice from it. No key is needed, as nothing is sent.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "cc_real_computer")
    public static void aRealComputerKeepsTheAssistVoiceThePlayerPicks(GameTestHelper helper) {
        BlockPos computerAt = new BlockPos(528_000, 80, 0);
        TestAreas.inLoadedArea(helper, computerAt, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            WritableMount folder;
            try {
                folder = startComputerWith(helper, level, computerAt, ASSIST_VOICE_COMPUTER, wrapped("""
                        shell.run("assist", "voice")
                        shell.run("assist", "voice", "chat")
                        shell.run("assist", "voice", "pirate")
                        local assist = require "vr.assist"
                        local body = assist.body({}, assist.MODELS.haiku, "unit", nil, settings.get("assist.voice"))
                        local persona = body.system[#body.system].text
                        print("saved " .. tostring(settings.get("assist.voice")) .. " " .. tostring(persona:find("relaxed and friendly", 1, true) ~= nil))
                        settings.unset("assist.voice")
                        settings.save()
                        """));
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            helper.succeedWhen(() -> {
                pace();
                List<String> lines = printed(helper, folder);
                helper.assertTrue(lines.equals(List.of("> voice: log", "> voice: chat", "> no voice \"pirate\". Choose log or chat.", "saved chat true")),
                        "what the computer printed: " + lines);
                level.setBlock(computerAt, Blocks.AIR.defaultBlockState(), 3);
            });
        });
    }

    /**
     * {@code assist budget} on a real computer: CC's own {@code settings} keep the cap as a number of tokens, the count of what the
     * conversation used is read from the session file the module saves, a cap it cannot read is refused, and {@code off} removes it.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "cc_real_computer")
    public static void aRealComputerKeepsTheAssistBudgetAndItsCount(GameTestHelper helper) {
        BlockPos computerAt = new BlockPos(528_200, 80, 0);
        TestAreas.inLoadedArea(helper, computerAt, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            WritableMount folder;
            try {
                folder = startComputerWith(helper, level, computerAt, ASSIST_BUDGET_COMPUTER, wrapped("""
                        local assist = require "vr.assist"
                        assist.save({}, nil, 12345)
                        shell.run("assist", "budget", "1.5m")
                        print("kept " .. tostring(settings.get("assist.budget")))
                        shell.run("assist", "budget", "lots")
                        shell.run("assist", "budget", "off")
                        print("kept " .. tostring(settings.get("assist.budget")))
                        fs.delete(assist.SESSION)
                        """));
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            helper.succeedWhen(() -> {
                pace();
                List<String> lines = printed(helper, folder);
                helper.assertTrue(lines.equals(List.of("> budget: 1.5m tokens a conversation. 12.3k used.", "kept 1500000",
                        "> no budget \"lots\". Give tokens, such as 300k or 1.5m, or off.", "> budget: off. 12.3k tokens used in this conversation.",
                        "kept nil")), "what the computer printed: " + lines);
                level.setBlock(computerAt, Blocks.AIR.defaultBlockState(), 3);
            });
        });
    }

    /**
     * The daemon's {@code run_program} on a real computer, with a yes: a program that prints a line runs on the screen and its line comes
     * back, and one that sleeps longer than the seconds given is stopped and says so (CC has no {@code echo} or {@code sleep} program,
     * so the test writes the two first). Real {@code shell.run}, {@code parallel}, {@code window}
     * and terminal underneath, which the unit tests stand in for.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "cc_real_computer")
    public static void aRealComputerRunsAProgramForTheDaemonAndReadsBackWhatItPrinted(GameTestHelper helper) {
        BlockPos computerAt = new BlockPos(527_600, 80, 0);
        TestAreas.inLoadedArea(helper, computerAt, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            WritableMount folder;
            try {
                WritableMount programs = ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + ASSIST_RUN_COMPUTER, 1_000_000L);
                write(programs, "hi.lua", "print(\"from the daemon\")\n");
                write(programs, "wait.lua", "sleep(30)\n");
                folder = startComputerWith(helper, level, computerAt, ASSIST_RUN_COMPUTER, wrapped("""
                        local assist = require "vr.assist"
                        local yes = function() return true end
                        local echo = assist.use({ id = "a", name = "run_program", input = { command = "hi" } }, yes)
                        local slow = assist.use({ id = "b", name = "run_program", input = { command = "wait", seconds = 1 } }, yes)
                        term.clear()
                        term.setCursorPos(1, 1)
                        local function flat(text) return (text:gsub("\\n$", ""):gsub("\\n", " | ")) end
                        print("echo " .. flat(echo.content))
                        print("slow " .. flat(slow.content) .. " " .. tostring(slow.is_error))
                        """));
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            helper.succeedWhen(() -> {
                pace();
                List<String> lines = printed(helper, folder);
                helper.assertTrue(lines.equals(List.of("echo hi: ended | from the daemon", "slow wait: stopped after 1s nil")),
                        "what the computer printed: " + lines);
                level.setBlock(computerAt, Blocks.AIR.defaultBlockState(), 3);
            });
        });
    }

    /**
     * The daemon's {@code run_program} on a real computer with CC's own Monitor beside it: a program that finds the monitor and writes on
     * it runs, and what it drew comes back after what it printed, under the monitor's own name. Real {@code peripheral.find},
     * {@code peripheral.wrap} and monitor underneath, whose calls the unit tests stand in for; and the real {@code peripheral.call} is
     * back once the run ends.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "cc_real_computer")
    public static void aRealComputerReadsBackWhatTheDaemonsProgramDrewOnARealMonitor(GameTestHelper helper) {
        BlockPos computerAt = new BlockPos(527_800, 80, 0);
        TestAreas.inLoadedArea(helper, computerAt, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Block monitor = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("computercraft", "monitor_normal"));
            helper.assertTrue(monitor != Blocks.AIR, "CC's Monitor block is not registered");
            level.setBlock(computerAt.east(), monitor.defaultBlockState(), 3);
            WritableMount folder;
            try {
                WritableMount programs = ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + ASSIST_MONITOR_COMPUTER, 1_000_000L);
                write(programs, "wall.lua", """
                        local m = peripheral.find("monitor")
                        m.clear()
                        m.setCursorPos(2, 2)
                        m.write("on the wall")
                        print("drawn")
                        """);
                folder = startComputerWith(helper, level, computerAt, ASSIST_MONITOR_COMPUTER, wrapped("""
                        local assist = require "vr.assist"
                        local call = peripheral.call
                        local result = assist.use({ id = "m", name = "run_program", input = { command = "wall" } }, function() return true end)
                        term.clear()
                        term.setCursorPos(1, 1)
                        local name = peripheral.getName(peripheral.find("monitor"))
                        local said, drawn = result.content:match("^(.-)\\n\\nmonitor " .. name .. ":\\n(.*)$")
                        print("said " .. tostring(said and (said:gsub("\\n", " | "))))
                        print("drawn [" .. tostring(drawn) .. "]")
                        print("back " .. tostring(peripheral.call == call))
                        """));
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            helper.succeedWhen(() -> {
                pace();
                List<String> lines = printed(helper, folder);
                // A lone monitor is 7 characters wide at its first scale: the copy keeps what the monitor itself could show.
                helper.assertTrue(lines.equals(List.of("said wall: ended | drawn", "drawn [ on the]", "back true")),
                        "what the computer printed: " + lines);
                level.setBlock(computerAt, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(computerAt.east(), Blocks.AIR.defaultBlockState(), 3);
            });
        });
    }

    /**
     * A computer with a Vessel Sensor beside it runs {@code vessels}: with no vessel within reach it says so, with the range the sensor reports,
     * which only a real {@code peripheral.find} and a real {@code getRange()} can have given it.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "cc_real_computer")
    public static void aRealComputerRunsVesselsBesideARealSensor(GameTestHelper helper) {
        BlockPos computerAt = new BlockPos(522_800, 80, 0);
        TestAreas.inLoadedArea(helper, computerAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos sensorAt = computerAt.west();
            level.setBlock(sensorAt, ModBlocks.VESSEL_SENSOR.get().defaultBlockState(), 3);
            helper.assertTrue(CCVesselSensorGameTests.charge(level, sensorAt), "the Vessel Sensor takes no Forge Energy");
            WritableMount folder;
            try {
                folder = startComputer(helper, level, computerAt, VESSELS_COMPUTER, "vessels");
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            helper.succeedWhen(() -> {
                pace();
                List<String> lines = printed(helper, folder);
                helper.assertTrue(lines.size() == 1, "vessels printed " + lines.size() + " lines, not the count alone: " + lines);
                helper.assertTrue(lines.get(0).startsWith("0 vessels in reach (") && lines.get(0).endsWith(" blocks), nearest first"), "the count line: " + lines.get(0));
                level.setBlock(computerAt, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(sensorAt, Blocks.AIR.defaultBlockState(), 3);
            });
        });
    }

    /**
     * The found script {@code roll-call} (the mind kind's second log), run as shipped by a real computer with a real Relay beside it and a real
     * Uplink Seat on its other side: the roll names the Relay, which has no power, and says it is dark and unshielded; then the seat, free and
     * unshielded. The script never ends by itself, so the computer stops it once it says it listens.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "cc_real_computer")
    public static void aRealComputerRunsRollCallBesideARealRelayAndARealSeat(GameTestHelper helper) {
        BlockPos computerAt = new BlockPos(523_000, 80, 0);
        TestAreas.inLoadedArea(helper, computerAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos relayAt = computerAt.east();
            BlockPos seatAt = computerAt.west();
            level.setBlock(relayAt, ModBlocks.RELAY.get().defaultBlockState(), 3);
            level.setBlock(seatAt, ModBlocks.UPLINK_SEAT.get().defaultBlockState(), 3);
            WritableMount folder;
            try {
                folder = startComputerWith(helper, level, computerAt, ROLL_CALL_COMPUTER, startupUntil("roll-call", "shows('Listening.')"), "void_reclaimer/mind/2/roll-call.lua");
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            helper.succeedWhen(() -> {
                pace();
                List<String> lines = printed(helper, folder);
                helper.assertTrue(lines.size() == 6, "roll-call printed " + lines.size() + " lines, not the roll, the Relay, the count, the seat and the listening line: " + lines);
                helper.assertTrue(lines.get(0).equals("Roll call: 1 relay."), "the roll: " + lines.get(0));
                helper.assertTrue(lines.get(1).matches("\\w+ \\([0-9a-f]{8}\\): dark, unshielded, 0 of \\d+ FE"), "the Relay's line: " + lines.get(1));
                helper.assertTrue(lines.get(2).equals("0 of 1 answer."), "the count: " + lines.get(2));
                helper.assertTrue(lines.get(3).equals("1 Uplink Seat on the network:"), "the seats' heading: " + lines.get(3));
                helper.assertTrue(lines.get(4).matches("\\w+ \\([0-9a-f]{8}\\): free, reaches \\d+ blocks, unshielded"), "the seat's line: " + lines.get(4));
                helper.assertTrue(lines.get(5).equals("Listening. Hold Ctrl+T to stop."), "the listening line: " + lines.get(5));
                level.setBlock(computerAt, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(relayAt, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(seatAt, Blocks.AIR.defaultBlockState(), 3);
            });
        });
    }

    /**
     * The found script {@code roll-call} again, with two real Relays that change in the same tick (the owner's answer of 2026-11-14, n1113v, and the
     * dispatch finding of 2026-11-18, t1118a-events-lost-in-block-calls: a call to a block is a call into the game, answered on its next tick, and CC
     * drops an event that comes while a program waits for one). Both Relays are charged in one tick, so each lights and, a few ticks on, goes dark
     * in one tick; the program calls the seat each time one changes, and a program that heard events in the same thread that calls the seat lost the
     * second of every pair. The roll must say each Relay answers again and each goes dark, and count down to none.
     */
    @GameTest(template = "empty", timeoutTicks = 800, batch = "cc_real_computer")
    public static void aRealComputerRunsRollCallBesideTwoRelaysThatChangeInTheSameTickAndHearsBoth(GameTestHelper helper) {
        BlockPos computerAt = new BlockPos(523_800, 80, 0);
        TestAreas.inLoadedArea(helper, computerAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos firstAt = computerAt.east();
            BlockPos secondAt = computerAt.north();
            BlockPos seatAt = computerAt.west();
            level.setBlock(firstAt, ModBlocks.RELAY.get().defaultBlockState(), 3);
            level.setBlock(secondAt, ModBlocks.RELAY.get().defaultBlockState(), 3);
            level.setBlock(seatAt, ModBlocks.UPLINK_SEAT.get().defaultBlockState(), 3);
            helper.assertTrue(level.getBlockEntity(firstAt) instanceof RelayBlockEntity && level.getBlockEntity(secondAt) instanceof RelayBlockEntity, "a Relay has no block entity");
            RelayBlockEntity first = (RelayBlockEntity) level.getBlockEntity(firstAt);
            RelayBlockEntity second = (RelayBlockEntity) level.getBlockEntity(secondAt);
            int perTick = Config.LINK_RELAY_FE_PER_TICK.get();
            WritableMount folder;
            try {
                // Stopped once the window has said a Relay went dark and has had a while to say the second: a program that lost it ends the same way.
                folder = startComputerWith(helper, level, computerAt, ROLL_CALL_TWO_COMPUTER, startupUntil("roll-call", "heldFor(80, shows('went dark'))"), "void_reclaimer/mind/2/roll-call.lua");
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        pace();
                        helper.assertTrue(ListeningComputers.count(level, firstAt) == 1 && ListeningComputers.count(level, secondAt) == 1, "the computer does not listen to both Relays yet");
                    })
                    .thenIdle(10)
                    .thenExecute(() -> {
                        // Both in one tick, so both events are in CC's queue together; each is lit for a few ticks and then runs out.
                        first.energy().receiveEnergy(perTick * (RelayPower.RESTART_TICKS + 4), false);
                        second.energy().receiveEnergy(perTick * (RelayPower.RESTART_TICKS + 4), false);
                    })
                    .thenWaitUntil(() -> {
                        pace();
                        List<String> lines = printed(helper, folder);
                        helper.assertTrue(lines.size() == 11, "roll-call printed " + lines.size() + " lines, not the roll (6), the listening line and four changes: " + lines);
                    })
                    .thenExecute(() -> {
                        List<String> lines;
                        try {
                            lines = printed(helper, folder);
                        } finally {
                            for (BlockPos at : new BlockPos[] {computerAt, firstAt, secondAt, seatAt}) {
                                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                            }
                        }
                        helper.assertTrue(lines.get(0).equals("Roll call: 2 relays.") && lines.get(3).equals("0 of 2 answer.") && lines.get(6).equals("Listening. Hold Ctrl+T to stop."),
                                "the roll and the listening line: " + lines);
                        java.util.regex.Pattern on = java.util.regex.Pattern.compile("(front|left) answers again\\. (\\d) of 2 answer\\.");
                        java.util.regex.Pattern off = java.util.regex.Pattern.compile("(front|left) went dark \\(unpowered\\)\\. (\\d) of 2 answer\\.");
                        List<java.util.regex.Matcher> changes = lines.subList(7, 11).stream().map(line -> on.matcher(line).matches() ? on.matcher(line) : off.matcher(line)).toList();
                        helper.assertTrue(changes.stream().allMatch(java.util.regex.Matcher::matches), "the four changes are not two Relays answering and two going dark: " + lines);
                        helper.assertTrue(lines.get(7).contains("answers again") && lines.get(8).contains("answers again") && lines.get(9).contains("went dark") && lines.get(10).contains("went dark"),
                                "the Relays did not both answer, then both go dark: " + lines);
                        helper.assertTrue(changes.get(0).group(2).equals("1") && changes.get(1).group(2).equals("2") && changes.get(2).group(2).equals("1") && changes.get(3).group(2).equals("0"),
                                "the count did not go up to two and down to none: " + lines);
                        helper.assertTrue(!changes.get(0).group(1).equals(changes.get(1).group(1)) && !changes.get(2).group(1).equals(changes.get(3).group(1)), "one Relay was heard twice: " + lines);
                    })
                    .thenSucceed();
        });
    }

    /**
     * The found script {@code advisory} (the mind kind's first log), run as shipped beside a real energy store (a Relay is one, which CC offers as
     * {@code energy_storage}): it counts the store, and each measurement says the store is steady. An interval of one second and a stop after
     * three give it two.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "cc_real_computer")
    public static void aRealComputerRunsAdvisoryBesideARealEnergyStore(GameTestHelper helper) {
        BlockPos computerAt = new BlockPos(523_200, 80, 0);
        TestAreas.inLoadedArea(helper, computerAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos relayAt = computerAt.east();
            level.setBlock(relayAt, ModBlocks.RELAY.get().defaultBlockState(), 3);
            WritableMount folder;
            try {
                folder = startComputerWith(helper, level, computerAt, ADVISORY_COMPUTER, startupUntil("advisory 1", "shows('steady')"), "void_reclaimer/mind/1/advisory.lua");
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            helper.succeedWhen(() -> {
                pace();
                List<String> lines = printed(helper, folder);
                helper.assertTrue(lines.size() >= 3, "advisory printed " + lines.size() + " lines: " + lines);
                helper.assertTrue(lines.get(0).equals("Counting 1 store. Hold Ctrl+T to stop."), "the first line: " + lines.get(0));
                helper.assertTrue(lines.get(1).matches("0 of [0-9,]+ FE\\."), "the first measurement: " + lines.get(1));
                helper.assertTrue(lines.get(2).matches("0 of [0-9,]+ FE, steady\\."), "the next measurement: " + lines.get(2));
                level.setBlock(computerAt, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(relayAt, Blocks.AIR.defaultBlockState(), 3);
            });
        });
    }

    private static final int INHERITED_COMPUTER = 5_226_160;

    /**
     * Peripherals a block has from its parent's class, called by a real computer (n1201a-x-cc-coverage-tests): the Bio Engine's functions are the
     * Chemical Thruster's and the Solar Tracker Mk II's the Solar Tracker's, and no other test calls them through CC, whose own match of a
     * block entity's class to its generic sources is what would stop finding a subclass. The computer finds each block by its id, reads the
     * engine's fuel tank and whether it fires, and the tracker's sunlight and speed, and every answer is the block's own. A batch of its own,
     * as the other real computers' tests have.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "cc_real_inherited")
    public static void aRealComputerCallsWhatTheBioEngineAndTheSolarTrackerMk2HaveFromTheirParents(GameTestHelper helper) {
        BlockPos computerAt = new BlockPos(537_000, 80, 0);
        TestAreas.inLoadedArea(helper, computerAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos engineAt = computerAt.east();
            BlockPos trackerAt = computerAt.west();
            level.setBlock(engineAt, ModBlocks.BIO_ENGINE.get().defaultBlockState(), 3);
            level.setBlock(trackerAt, ModBlocks.SOLAR_TRACKER_MK2.get().defaultBlockState(), 3);
            if (!(level.getBlockEntity(engineAt) instanceof com.voidreclaimer.ship.BioEngineBlockEntity engine)
                    || !(level.getBlockEntity(trackerAt) instanceof com.voidreclaimer.machine.SolarTrackerMk2BlockEntity tracker)) {
                helper.fail("the Bio Engine or the Solar Tracker Mk II has no block entity");
                return;
            }
            engine.tank().fill(new net.neoforged.neoforge.fluids.FluidStack(com.voidreclaimer.registry.ModFluids.PURIFIED_WATER.source().get(), 500),
                    net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            tracker.refresh();
            WritableMount folder;
            try {
                folder = startComputerWith(helper, level, computerAt, INHERITED_COMPUTER, wrapped("""
                        local engine = peripheral.find("void_reclaimer:bio_engine")
                        local tracker = peripheral.find("void_reclaimer:solar_tracker_mk2")
                        assert(engine, "no void_reclaimer:bio_engine peripheral")
                        assert(tracker, "no void_reclaimer:solar_tracker_mk2 peripheral")
                        local tank = engine.getTanks()[1]
                        print("engine " .. tank.name .. " " .. tank.amount .. " " .. tank.capacity .. " " .. tostring(engine.isFiring()))
                        print("tracker " .. tracker.getSunlight() .. " " .. tracker.getSpeed())
                        """));
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            helper.succeedWhen(() -> {
                pace();
                List<String> lines = printed(helper, folder);
                helper.assertTrue(lines.size() == 2, "the program printed " + lines);
                String[] tank = lines.get(0).split(" ");
                helper.assertTrue(tank.length == 5 && tank[0].equals("engine"), "the engine's line: " + lines.get(0));
                helper.assertTrue(tank[1].equals("void_reclaimer:purified_water") && Double.parseDouble(tank[2]) == 500
                        && Double.parseDouble(tank[3]) == engine.tank().getCapacity(), "the Bio Engine's getTanks, with 500 mB of Purified Water in a tank of "
                        + engine.tank().getCapacity() + ": " + lines.get(0));
                helper.assertTrue(tank[4].equals("false"), "the Bio Engine's isFiring, off Earth and unpowered: " + lines.get(0));
                String[] sun = lines.get(1).split(" ");
                helper.assertTrue(sun.length == 3 && sun[0].equals("tracker"), "the tracker's line: " + lines.get(1));
                helper.assertTrue(Double.parseDouble(sun[1]) == tracker.light(), "the Solar Tracker Mk II's getSunlight, where its sunlight is " + tracker.light() + ": " + lines.get(1));
                helper.assertTrue(Double.parseDouble(sun[2]) == tracker.getGeneratedSpeed(),
                        "the Solar Tracker Mk II's getSpeed, where it turns at " + tracker.getGeneratedSpeed() + " RPM: " + lines.get(1));
                for (BlockPos at : new BlockPos[] {computerAt, engineAt, trackerAt}) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
            });
        });
    }

    private static final int REBOOT_COMPUTER = 5_226_161;

    /**
     * A real computer's held thruster power ends with its boot (the review of cc-thruster-power, 2026-12-14): CC's reboot keeps the
     * peripheral attached, so only the boot count tells the computer that started again from the one that set the power. The computer sets
     * an Ion Thruster under a redstone block to 0, writes what it reads and reboots; started again, it sets nothing and reads the thruster
     * back on redstone's full 15, held by no one, and
     * {@code ComputerBoots} has counted the start, the stop and the start again (a tick of the server while the computer was detached may
     * end the hold on its own, so the count is what shows CC tells us). A batch of its own, as the other real computers' tests have.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "cc_real_reboot")
    public static void aRealComputersThrusterPowerEndsWhenItReboots(GameTestHelper helper) {
        BlockPos computerAt = new BlockPos(539_000, 80, 0);
        TestAreas.inLoadedArea(helper, computerAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos thrusterAt = computerAt.east();
            level.setBlock(thrusterAt, ModBlocks.ION_THRUSTER.get().defaultBlockState(), 3);
            level.setBlock(thrusterAt.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            if (!(level.getBlockEntity(thrusterAt) instanceof com.voidreclaimer.ship.IonThrusterBlockEntity thruster)) {
                helper.fail("the Ion Thruster has no block entity");
                return;
            }
            long bootsBefore = com.voidreclaimer.compat.cc.ComputerBoots.of(REBOOT_COMPUTER);
            WritableMount folder;
            try {
                folder = ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + REBOOT_COMPUTER, 1_000_000L);
                forgetWhole(folder, "before.txt", "after.txt");
                folder = startComputerWith(helper, level, computerAt, REBOOT_COMPUTER, WRITE_WHOLE + """
                        local engine = peripheral.find("void_reclaimer:ion_thruster")
                        assert(engine, "no void_reclaimer:ion_thruster peripheral")
                        if not fs.exists("before.txt") then
                          engine.setPower(0)
                          writeWhole("before.txt", tostring(engine.getPower()))
                          os.reboot()
                        else
                          writeWhole("after.txt", tostring(engine.getPower()))
                        end
                        """);
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            WritableMount written = folder;
            helper.succeedWhen(() -> {
                pace();
                String before;
                String after;
                try {
                    helper.assertTrue(written.exists("after.txt"), "the computer has not started again yet");
                    before = read(written, "before.txt").strip();
                    after = read(written, "after.txt").strip();
                } catch (IOException e) {
                    helper.fail("reading the computer's folder: " + e);
                    return;
                }
                helper.assertTrue(Double.parseDouble(before) == 0.0, "setPower(0) under a redstone block read back " + before);
                long boots = com.voidreclaimer.compat.cc.ComputerBoots.of(REBOOT_COMPUTER) - bootsBefore;
                helper.assertTrue(boots >= 3, "a start, a stop and a start again counted " + boots + ": CC is not telling ComputerBoots");
                helper.assertTrue(Double.parseDouble(after) == 15.0 && !thruster.computerHeld(),
                        "after its reboot the computer's power 0 still holds the thruster: it reads " + after + ", held " + thruster.computerHeld());
                for (BlockPos at : new BlockPos[] {computerAt, thrusterAt, thrusterAt.above()}) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
            });
        });
    }

    /**
     * The ROM's {@code dock}, run by a real computer aboard a real vessel (the owner's answer of 2026-11-14, n1113v): the test ship of
     * {@code AeronauticsGameTests.holdShip}, its pilot up, stands with its bow four blocks south of a station's powered Docking Clamp, the
     * rig of {@code approachDock}'s tests but lined up already. The computer is set on the ship beside the Helm and turned on with
     * {@code dock} as its startup: nothing else gives the Helm a command, so the dock is the program's. When the clamp takes the vessel the
     * computer moves into the station with the Helm, CC starts it again, and its startup runs {@code dock} once more, which now finds the
     * Helm docked and says at which station: that is the line the test reads, and the game bus was told {@code approachDock docked} once.
     */
    @GameTest(template = "empty", timeoutTicks = 1_000, batch = "cc_real_computer")
    public static void aRealComputerAboardDocksItsVesselAndSaysWhereWhenItStartsAgain(GameTestHelper helper) {
        BlockPos pos = new BlockPos(372_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        String station = "vr_test_" + pos.getX() + "_dock";
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        WritableMount[] folder = new WritableMount[1];
        java.util.UUID[] ship = new java.util.UUID[1];
        String[] failed = new String[1];
        AeronauticsGameTests.holdShip(helper, pos, false, 8000, 600, (player, sub) -> {
            var seat = (com.voidreclaimer.ship.HelmSeat) player.getVehicle();
            BlockPos helmAt = seat.helmPos().immutable();
            ship[0] = sub.getUniqueId();
            TestEventListeners.AUTOPILOTS_ENDED.removeIf(event -> ship[0].equals(event.getShip()));
            player.stopRiding();
            // The bow's face is at z - 4: the clamp at z - 9 looks south at the cell z - 8, as in approachDock's rig.
            AeronauticsGameTests.command(server, space, pos, "setblock " + x + " " + y + " " + (z - 11) + " void_reclaimer:station_core[facing=north]");
            AeronauticsGameTests.command(server, space, pos, "setblock " + x + " " + y + " " + (z - 10) + " minecraft:stone");
            AeronauticsGameTests.command(server, space, pos, "setblock " + x + " " + y + " " + (z - 9) + " void_reclaimer:docking_clamp[facing=south]");
            AeronauticsGameTests.command(server, space, pos, "setblock " + x + " " + (y + 1) + " " + (z - 9) + " minecraft:redstone_block");
            var core = (com.voidreclaimer.station.StationCoreBlockEntity) space.getBlockEntity(pos.north(11));
            core.setStationName(station);
            if (com.voidreclaimer.station.StationAssembly.assemble(core) != com.voidreclaimer.station.StationAssembly.Result.ASSEMBLED) {
                failed[0] = "the station did not assemble";
                return;
            }
            // On the ship, in front of the Helm: the cell above the hull's second block, which the rig leaves empty. Started only once the
            // new station's plot ticks, so its clamp is looking when the vessel comes (PlotTicks).
            PlotTicks.whenAboardTicks(helper, () -> StationGameTests.shipNamed(space, station), 0, () -> {
                try {
                    folder[0] = startComputer(helper, space, helmAt.north(), DOCK_COMPUTER, "dock");
                } catch (IOException e) {
                    failed[0] = "setting up the computer: " + e;
                }
            });
        }, log -> {
            var clamp = StationGameTests.clampOf(space, station);
            boolean docked = clamp != null && clamp.isDocked();
            List<String> ended = TestEventListeners.AUTOPILOTS_ENDED.stream().filter(event -> ship[0] != null && ship[0].equals(event.getShip()))
                    .map(event -> event.getCommand() + " " + event.getReason()).toList();
            TestEventListeners.AUTOPILOTS_ENDED.removeIf(event -> ship[0] != null && ship[0].equals(event.getShip()));
            String out = null;
            try {
                out = folder[0] != null && folder[0].exists("out.txt") ? read(folder[0], "out.txt") : null;
            } catch (IOException e) {
                failed[0] = "reading the computer's folder: " + e;
            }
            StationGameTests.remove(server, space, pos, station);
            if (failed[0] != null) {
                helper.fail(failed[0]);
            } else if (!docked || !ended.equals(List.of("approachDock docked"))) {
                helper.fail("the clamp took the vessel " + docked + ", the game bus was told " + ended + "; the computer wrote " + out);
            } else if (out == null || !out.endsWith("END\n")) {
                helper.fail("docked, the computer started again has not finished dock: " + out);
            } else {
                List<String> lines = out.lines().toList();
                List<String> printed = lines.subList(1, lines.size() - 1).stream().filter(line -> !line.isEmpty()).toList();
                if (!lines.get(0).startsWith("true")) {
                    helper.fail("the shell did not run dock: " + lines.get(0));
                } else if (!printed.equals(List.of("Docked at " + station + "."))) {
                    helper.fail("dock, run again on the docked vessel, printed " + printed);
                } else {
                    helper.succeed();
                }
            }
        });
    }

    /**
     * The found script {@code orbit-keeper} (the mind kind's third log), run as shipped by a real computer beside a real Helm on a real vessel
     * (the owner's answer of 2026-11-14, n1113v: the real-computer tests extend to the found scripts). {@code HeldDecks}' ship stands still
     * half of a found black hole's reach out, so it falls straight in (a ship sent round at the speed of a circle leaves the few chunks a
     * test keeps loaded within a second, and its computer stops ticking), a computer is set on it beside the Helm and turned on with
     * {@code orbit-keeper 1}, which looks every second and is stopped once it has warned. What the real Helm reads, the real computer's Lua gets through
     * CC's own conversion, and the keeper says it: the black hole's kind, a closest pass of nothing, a farthest pass where the vessel is,
     * and the warning that the closest pass is inside the edge.
     *
     * <p>It has a batch of its own (2026-11-15): a computer's program runs in real time, but a test's timeout counts game ticks, and the GameTest
     * server ticks as fast as it can (800 ticks in three seconds). Beside the dock test's computer, which keeps CC's computer thread busy for
     * longer, this one did not finish its four seconds before its 800 ticks were gone, three runs in three when the real-computer tests were run
     * alone (the full suite, whose other tests slow the ticks, passed); alone it takes 150 ticks. Since then it is stopped by what it has
     * said, not after four seconds, and each tick of its wait gives the computer real time ({@link #pace}).
     */
    @GameTest(template = "empty", timeoutTicks = 800, batch = "cc_real_orbit")
    public static void aRealComputerRunsTheOrbitKeeperAboardAVesselRoundAFoundBlackHole(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = null;
        for (int regions = 41; regions <= 49 && hole == null; regions += 2) {
            hole = BlackHoleKnownGameTests.eastOfSpawn(space, regions);
        }
        helper.assertTrue(hole != null, "no black hole 41 to 49 regions east of spawn");
        BlackHoles.Hole found = hole;
        BlockPos pos = BlockPos.containing(found.centre().add(found.reach() / 2, 0, 0));
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
            BlackHoles.forget(space, found.spot());
            helper.assertTrue(BlackHoles.find(space, found, BlackHoleFoundEvent.DECODED, null), "the black hole was found already");
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(),
                    (level, above) -> level.setBlock(above, ModBlocks.HELM.get().defaultBlockState(), 3));
            var middle = deck.ship().logicalPose().position();
            double distance = found.centre().distanceTo(new Vec3(middle.x(), middle.y(), middle.z()));
            BlockPos helmAt = null;
            for (BlockPos block : Ships.blocksOf(space, deck.ship())) {
                if (space.getBlockEntity(block) instanceof HelmBlockEntity) {
                    helmAt = block.immutable();
                }
            }
            helper.assertTrue(helmAt != null, "no Helm aboard");
            BlockPos computerAt = helmAt.north();
            WritableMount folder;
            try {
                folder = startComputerWith(helper, space, computerAt, ORBIT_KEEPER_COMPUTER, startupUntil("orbit-keeper 1", "shows('Careful:')"), "void_reclaimer/mind/3/orbit-keeper.lua");
            } catch (IOException e) {
                deck.remove(space);
                BlackHoles.forget(space, found.spot());
                helper.fail("setting up the computer: " + e);
                return;
            }
            helper.succeedWhen(() -> {
                pace();
                List<String> lines = printed(helper, folder);
                helper.assertTrue(lines.get(0).equals("Watching the orbit every 1 second. Hold Ctrl+T to stop."), "the first line: " + lines);
                // The lines are longer than the test's 100-column window, so CC's print wraps them at a space: they are joined to read whole.
                String said = String.join(" ", lines);
                java.util.regex.Matcher orbit = java.util.regex.Pattern.compile(
                        "Round the (small|medium|large) black hole: closest pass (\\d+) blocks \\((\\d+) (?:clear of|inside) the (?:edge|inner band)\\), farthest (\\d+), a lap in").matcher(said);
                helper.assertTrue(orbit.find(), "the keeper did not say the orbit a real Helm reads (a vessel at rest half a reach out): " + lines);
                double closest = Double.parseDouble(orbit.group(2));
                double farthest = Double.parseDouble(orbit.group(4));
                helper.assertTrue(closest < 0.3 * distance, "a vessel falling straight in has a closest pass near nothing, not " + closest + " of " + distance + " blocks: " + lines);
                helper.assertTrue(farthest > 0.75 * distance && farthest < 1.25 * distance, "the farthest pass " + farthest + " is not near the " + distance + " blocks the vessel stands out: " + lines);
                helper.assertTrue(said.contains("Careful: the closest pass is inside the edge"), "the keeper did not warn of a closest pass inside the edge: " + lines);
                deck.remove(space);
                BlackHoles.forget(space, found.spot());
                space.setBlock(computerAt, Blocks.AIR.defaultBlockState(), 3);
            });
        });
    }

    /**
     * The one thing the keeper does that no test had seen on a real Helm (n1116z-ap, "a GameTest of the orbit keeper's burn on a real ship"):
     * {@code orbit-keeper burn}, run by a real computer beside the Helm of a real vessel with thrusters, fuel and nobody at the Helm, lifts
     * the closest pass of its orbit. The ship is {@code AeronauticsGameTests.holdHull}'s, a found black hole's pull ten edge radii out, sent
     * sideways at the speed that gives a closest pass at the edge itself (vis-viva, from the hole's own strength), so the keeper finds it
     * near, waits for the far side, which it is on, and burns forward with the nose along the way it goes. The test reads what the keeper
     * says: its first orbit's closest pass, and "Closest pass lifted from A to B blocks", with B past A and up to the burn's target, 0.6 edge radii
     * outside the black hole's inner band.
     *
     * <p>A burn flies the Helm by game time while the computer runs on its own thread in real time, and the GameTest server ticks as fast as
     * it can, so the test holds each tick to a twentieth of a second ({@link #paceRealTime}) for as long as it waits, and it has a batch of
     * its own so no other test is slowed by it.
     */
    @GameTest(template = "empty", timeoutTicks = 700, batch = "cc_real_burn")
    public static void aRealComputerBurnsTheOrbitKeeperToLiftAVesselsClosestPassRoundAFoundBlackHole(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        MinecraftServer server = space.getServer();
        BlackHoles.Hole hole = null;
        for (int regions = 51; regions <= 59 && hole == null; regions += 2) {
            hole = BlackHoleKnownGameTests.eastOfSpawn(space, regions);
        }
        helper.assertTrue(hole != null, "no black hole 51 to 59 regions east of spawn");
        BlackHoles.Hole found = hole;
        double edge = found.edge();
        double out = 10 * edge;
        BlockPos pos = BlockPos.containing(found.centre().add(out, 0, 0));
        // The vessel goes north along a lap's first stretch: its column and ten chunks of its way are kept, and a few either side.
        for (int across = -2; across <= 2; across++) {
            for (int along = -10; along <= 2; along++) {
                space.setChunkForced((pos.getX() >> 4) + across, (pos.getZ() >> 4) + along, true);
            }
        }
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
            BlackHoles.forget(space, found.spot());
            helper.assertTrue(BlackHoles.find(space, found, BlackHoleFoundEvent.DECODED, null), "the black hole was found already");
            AeronauticsGameTests.holdHull(server, space, pos, 8000, new java.util.ArrayList<>());
            var gathered = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.gatherConnectedBlocks(pos, space, 4000, null);
            dev.ryanhcode.sable.sublevel.ServerSubLevel ship = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(space, pos, gathered.blocks(), gathered.boundingBox());
            helper.assertTrue(ship != null, "the vessel did not assemble");
            ship.setName("vr_test_" + pos.getX());
            BlockPos helmAt = null;
            for (BlockPos block : Ships.blocksOf(space, ship)) {
                if (space.getBlockEntity(block) instanceof HelmBlockEntity helm) {
                    helmAt = block.immutable();
                    helm.setParked(false);
                }
            }
            helper.assertTrue(helmAt != null, "no Helm aboard");
            BlockPos computerAt = helmAt.north();
            // Sent sideways at the speed whose closest pass is the edge: v^2 = 2 GM (1/rp - 1/d) / (d^2/rp^2 - 1), with rp = edge, d = out.
            double speed = Math.sqrt(2 * found.strength() * (1 / edge - 1 / out) / (out * out / (edge * edge) - 1));
            WritableMount folder;
            try {
                folder = startComputerWith(helper, space, computerAt, BURN_COMPUTER,
                        WRITE_WHOLE + "fs.open('up.txt', 'w').close()\n" + """
                        local asks = 0
                        function vrDump()
                          asks = asks + 1
                          if asks % 10 == 0 then
                            local lines = {}
                            for y = 1, 40 do lines[y] = term.current().getLine(y) end
                            writeWhole("win.txt", table.concat(lines, "\\n") .. "\\n")
                          end
                          return false
                        end
                        """ + startupUntil("orbit-keeper burn 1", "vrDump() or shows('Closest pass lifted') or shows('The burn stopped')"),
                        "void_reclaimer/mind/3/orbit-keeper.lua");
            } catch (IOException e) {
                SubLevelContainer.getContainer(space).removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
                BlackHoles.forget(space, found.spot());
                helper.fail("setting up the computer: " + e);
                return;
            }
            int[] waited = {0};
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        paceRealTime();
                        helper.assertTrue(has(folder, "up.txt"), "the computer has not started the program yet");
                    })
                    .thenExecute(() -> dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship)
                            .addLinearAndAngularVelocity(new org.joml.Vector3d(0, 0, -speed), new org.joml.Vector3d()))
                    .thenWaitUntil(() -> {
                        paceRealTime();
                        var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
                        if (++waited[0] % 100 == 0 && !ship.isRemoved() && body != null && body.isValid()) {
                            var at = ship.logicalPose().position();
                            var moving = body.getLinearVelocity(new org.joml.Vector3d());
                            String window = "";
                            try {
                                window = has(folder, "win.txt") ? read(folder, "win.txt").lines().filter(line -> !line.isBlank()).map(String::strip).collect(java.util.stream.Collectors.joining(" | ")) : "(no window yet)";
                            } catch (IOException e) {
                                window = "(" + e + ")";
                            }
                            VoidReclaimer.LOGGER.info("Burn test, tick {}: vessel {} {} {} (removed {}), {} blocks from the hole's middle, moving {} {} {}; window: {}", waited[0],
                                    (int) at.x(), (int) at.y(), (int) at.z(), ship.isRemoved(), (int) found.centre().distanceTo(new Vec3(at.x(), at.y(), at.z())),
                                    String.format("%.1f", moving.x), String.format("%.1f", moving.y), String.format("%.1f", moving.z), window);
                        }
                        helper.assertTrue(has(folder, "out.txt"), "the keeper has not finished: it has not lifted the closest pass or stopped");
                    })
                    .thenExecute(() -> {
                        List<String> lines;
                        try {
                            lines = printed(helper, folder);
                        } finally {
                            SubLevelContainer.getContainer(space).removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
                            BlackHoles.forget(space, found.spot());
                            space.setBlock(computerAt, Blocks.AIR.defaultBlockState(), 3);
                        }
                        // The lines are longer than the test's 100-column window, so CC's print wraps them at a space: they are joined to read whole.
                        String said = String.join(" ", lines);
                        java.util.regex.Matcher first = java.util.regex.Pattern.compile("Round the (?:small|medium|large) black hole: closest pass (\\d+) blocks").matcher(said);
                        java.util.regex.Matcher lifted = java.util.regex.Pattern.compile("Closest pass lifted from (\\d+) to (\\d+) blocks in").matcher(said);
                        helper.assertTrue(first.find(), "the keeper did not say the orbit of a vessel sent sideways: " + lines);
                        // Near is under 0.3 edge radii outside the black hole's inner band (the keeper reads it from getOrbit), the burn's target 0.6.
                        double near = found.innerBand() + 0.3 * edge, target = found.innerBand() + 0.6 * edge;
                        helper.assertTrue(Double.parseDouble(first.group(1)) < near, "the closest pass was not near the inner band (" + found.innerBand() + "): " + lines);
                        helper.assertTrue(lifted.find(), "the burn did not lift the closest pass: " + lines);
                        double from = Double.parseDouble(lifted.group(1));
                        double to = Double.parseDouble(lifted.group(2));
                        helper.assertTrue(to > from && to >= target - 1, "the closest pass went from " + from + " to " + to + " blocks, not up to the burn's target of "
                                + target + " (0.6 edge radii outside the inner band, " + found.innerBand() + "): " + lines);
                        helper.assertTrue(said.contains("The Helm is let go."), "the keeper did not let go of the Helm: " + lines);
                        helper.succeed();
                    });
        });
    }

    /**
     * The found script {@code formation} (ship kind, log 6) on a real Helm: a real computer beside the Helm of {@code AeronauticsGameTests.holdHull}'s
     * vessel (ion engines and RCS jets, charged, nobody at the Helm) runs {@code formation 1} with a second vessel, named and sent north at 2
     * blocks a second, nine blocks east. The script says it keeps pace with that vessel, and the Helm's own thrusters bring the follower's speed to
     * the lead's; then the lead is removed and the script says it lost it. The unit tests in {@code LuaProgramsTest} run the same program against a
     * stand-in Helm, which cannot show that {@code matchVelocity()} on a Helm nobody flies is given or that its thrusters do the work.
     *
     * <p>The match flies by game time while the computer runs on its own thread in real time, so the test holds each tick to a twentieth of a
     * second ({@link #paceRealTime}) and has a batch of its own, as the burn test does.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_formation")
    public static void aRealComputerKeepsPaceWithTheNearestVesselWithTheScriptFormationAndSaysWhenItLosesIt(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        MinecraftServer server = space.getServer();
        BlockPos pos = new BlockPos(429_000, 200, 3_000);
        BlockPos leadAt = pos.east(9);
        String leadName = "vr_test_" + pos.getX() + "_lead";
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
            AeronauticsGameTests.holdHull(server, space, pos, 8000, new java.util.ArrayList<>());
            var gathered = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.gatherConnectedBlocks(pos, space, 4000, null);
            dev.ryanhcode.sable.sublevel.ServerSubLevel ship = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(space, pos, gathered.blocks(), gathered.boundingBox());
            helper.assertTrue(ship != null, "the follower did not assemble");
            ship.setName("vr_test_" + pos.getX());
            space.setBlock(leadAt, Blocks.STONE.defaultBlockState(), 3);
            var leadBlocks = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.gatherConnectedBlocks(leadAt, space, 100, null);
            dev.ryanhcode.sable.sublevel.ServerSubLevel lead = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(space, leadAt, leadBlocks.blocks(), leadBlocks.boundingBox());
            helper.assertTrue(lead != null, "the lead did not assemble");
            lead.setName(leadName);
            BlockPos helmAt = null;
            for (BlockPos block : Ships.blocksOf(space, ship)) {
                if (space.getBlockEntity(block) instanceof HelmBlockEntity helm) {
                    helmAt = block.immutable();
                    helm.setParked(false);
                }
            }
            helper.assertTrue(helmAt != null, "no Helm aboard");
            BlockPos computerAt = helmAt.north();
            WritableMount folder;
            try {
                folder = startComputerWith(helper, space, computerAt, FORMATION_COMPUTER,
                        WRITE_WHOLE + "fs.open('up.txt', 'w').close()\n" + """
                        local asks = 0
                        function vrDump()
                          asks = asks + 1
                          if asks % 10 == 0 then
                            local lines = {}
                            for y = 1, 40 do lines[y] = term.current().getLine(y) end
                            writeWhole("win.txt", table.concat(lines, "\\n") .. "\\n")
                          end
                          return false
                        end
                        """ + startupUntil("formation 1", "vrDump() or shows('Lost')"),
                        "void_reclaimer/ship/6/formation.lua");
            } catch (IOException e) {
                SubLevelContainer.getContainer(space).removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
                SubLevelContainer.getContainer(space).removeSubLevel(lead, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
                helper.fail("setting up the computer: " + e);
                return;
            }
            double leadSpeed = 2.0;
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        paceRealTime();
                        helper.assertTrue(has(folder, "up.txt"), "the computer has not started the program yet");
                    })
                    .thenExecute(() -> dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(lead)
                            .addLinearAndAngularVelocity(new org.joml.Vector3d(0, 0, -leadSpeed), new org.joml.Vector3d()))
                    .thenWaitUntil(() -> {
                        paceRealTime();
                        String window = "";
                        try {
                            window = has(folder, "win.txt") ? read(folder, "win.txt") : "";
                        } catch (IOException e) {
                            helper.fail("reading the window: " + e);
                        }
                        helper.assertTrue(window.contains("Keeping pace with " + leadName + "."), "the script has not said it keeps pace with the lead: " + window.lines().filter(line -> !line.isBlank()).toList());
                        var mine = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).getLinearVelocity(new org.joml.Vector3d());
                        var theirs = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(lead).getLinearVelocity(new org.joml.Vector3d());
                        helper.assertTrue(mine.distance(theirs) < 0.5, "the follower's speed " + mine + " is not the lead's " + theirs + " yet");
                    })
                    .thenExecute(() -> {
                        SubLevelContainer.getContainer(space).removeSubLevel(lead, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
                    })
                    .thenWaitUntil(() -> {
                        paceRealTime();
                        helper.assertTrue(has(folder, "out.txt"), "the script has not said it lost the lead");
                    })
                    .thenExecute(() -> {
                        List<String> lines;
                        try {
                            lines = printed(helper, folder);
                        } finally {
                            SubLevelContainer.getContainer(space).removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
                            space.setBlock(computerAt, Blocks.AIR.defaultBlockState(), 3);
                        }
                        String said = String.join(" ", lines);
                        helper.assertTrue(lines.get(0).equals("Keeping pace with the nearest vessel, looking every 1 second. Hold Ctrl+T to stop."), "the first line: " + lines);
                        helper.assertTrue(said.contains("Keeping pace with " + leadName + "."), "the script did not name its lead: " + lines);
                        helper.assertTrue(said.contains("Lost " + leadName + ": it is out of range or gone."), "the script did not say it lost the lead: " + lines);
                        helper.succeed();
                    });
        });
    }

    /** The Helm aboard a test vessel, let off its park so a script flies it. */
    private static BlockPos unparkedHelm(GameTestHelper helper, ServerLevel space, dev.ryanhcode.sable.sublevel.ServerSubLevel ship) {
        BlockPos helmAt = null;
        for (BlockPos block : Ships.blocksOf(space, ship)) {
            if (space.getBlockEntity(block) instanceof HelmBlockEntity helm) {
                helmAt = block.immutable();
                helm.setParked(false);
            }
        }
        helper.assertTrue(helmAt != null, "no Helm aboard");
        return helmAt;
    }

    private static void removeShips(ServerLevel space, dev.ryanhcode.sable.sublevel.ServerSubLevel... ships) {
        for (var ship : ships) {
            if (!ship.isRemoved()) {
                SubLevelContainer.getContainer(space).removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
            }
        }
    }

    /**
     * The ROM's {@code goto} (n1214w-idea-vr-goto-intercept), run as {@code vr goto x y z} by a real computer beside the Helm of
     * {@code AeronauticsGameTests.holdHull}'s vessel (ion engines fore and aft, RCS jets, charged, nobody at the Helm): the spot is five
     * blocks north of where the Helm is. The program says it is there, and the Helm the real {@code getPosition()} reads is within half a
     * block of the spot. Paced to real time with a batch of its own, as the formation test is: the hold flies by game time while the
     * computer runs in real time.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_goto")
    public static void aRealComputerFliesItsVesselToASpotWithVrGotoAndSaysItIsThere(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        MinecraftServer server = space.getServer();
        BlockPos pos = new BlockPos(701_000, 200, 3_000);
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
            AeronauticsGameTests.holdHull(server, space, pos, 8000, new java.util.ArrayList<>());
            var gathered = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.gatherConnectedBlocks(pos, space, 4000, null);
            dev.ryanhcode.sable.sublevel.ServerSubLevel ship = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(space, pos, gathered.blocks(), gathered.boundingBox());
            helper.assertTrue(ship != null, "the vessel did not assemble");
            ship.setName("vr_test_" + pos.getX());
            BlockPos helmAt = unparkedHelm(helper, space, ship);
            HelmBlockEntity helm = (HelmBlockEntity) space.getBlockEntity(helmAt);
            Vec3 from = helm.worldSpot();
            helper.assertTrue(from != null, "the Helm reads no place in the world");
            Vec3 spot = from.add(0, 0, -5);
            String command = String.format(java.util.Locale.ROOT, "vr goto %.2f %.2f %.2f", spot.x, spot.y, spot.z);
            BlockPos computerAt = helmAt.north();
            WritableMount folder;
            try {
                folder = startComputer(helper, space, computerAt, GOTO_COMPUTER, command);
            } catch (IOException e) {
                removeShips(space, ship);
                helper.fail("setting up the computer: " + e);
                return;
            }
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        paceRealTime();
                        helper.assertTrue(has(folder, "out.txt"), "goto has not said it is there");
                    })
                    .thenExecute(() -> {
                        List<String> lines;
                        Vec3 at;
                        try {
                            lines = printed(helper, folder);
                            at = helm.worldSpot();
                        } finally {
                            removeShips(space, ship);
                            space.setBlock(computerAt, Blocks.AIR.defaultBlockState(), 3);
                        }
                        helper.assertTrue(lines.get(0).startsWith("Flying to ") && lines.get(0).endsWith(". Hold Ctrl+T to stop."), "the first line: " + lines);
                        helper.assertTrue(lines.contains("There: within half a block of the spot."), "goto did not say it is there: " + lines);
                        helper.assertTrue(at != null && at.distanceTo(spot) < 0.5, "the Helm is at " + at + ", not within half a block of " + spot + " (it started at " + from + ")");
                        helper.succeed();
                    });
        });
    }

    /**
     * The ROM's {@code intercept} (n1214w-idea-vr-goto-intercept), run as {@code vr intercept} by a real computer aboard
     * {@code AeronauticsGameTests.holdHull}'s vessel, beside its Helm and a charged Vessel Sensor built in ahead of it. A second vessel, named,
     * waits ten blocks east and is sent north at a block a second. The program scans, casts its ray, turns the nose east (the Helm's
     * {@code faceDirection}, read as reached) and says it keeps pace with that vessel, whose speed the follower's comes to; the lead is then
     * removed and the program says it is out of range or gone. Paced to real time with a batch of its own, as the formation test is.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_intercept")
    public static void aRealComputerTurnsTowardTheNearestVesselAndKeepsPaceWithVrIntercept(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        MinecraftServer server = space.getServer();
        BlockPos pos = new BlockPos(702_000, 200, 3_000);
        BlockPos leadAt = pos.east(10);
        String leadName = "vr_test_" + pos.getX() + "_lead";
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
            AeronauticsGameTests.holdHull(server, space, pos, 8000, new java.util.ArrayList<>());
            // The sensor stands on the keel two blocks ahead of the Helm, so it is beside the computer set just ahead of the Helm.
            space.setBlock(pos.above().north(2), ModBlocks.VESSEL_SENSOR.get().defaultBlockState(), 3);
            var gathered = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.gatherConnectedBlocks(pos, space, 4000, null);
            dev.ryanhcode.sable.sublevel.ServerSubLevel ship = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(space, pos, gathered.blocks(), gathered.boundingBox());
            helper.assertTrue(ship != null, "the follower did not assemble");
            ship.setName("vr_test_" + pos.getX());
            space.setBlock(leadAt, Blocks.STONE.defaultBlockState(), 3);
            var leadBlocks = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.gatherConnectedBlocks(leadAt, space, 100, null);
            dev.ryanhcode.sable.sublevel.ServerSubLevel lead = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(space, leadAt, leadBlocks.blocks(), leadBlocks.boundingBox());
            helper.assertTrue(lead != null, "the lead did not assemble");
            lead.setName(leadName);
            BlockPos helmAt = unparkedHelm(helper, space, ship);
            BlockPos sensorAt = helmAt.north(2);
            helper.assertTrue(space.getBlockState(sensorAt).is(ModBlocks.VESSEL_SENSOR.get()), "the Vessel Sensor is not two blocks ahead of the Helm aboard");
            helper.assertTrue(CCVesselSensorGameTests.charge(space, sensorAt), "the Vessel Sensor takes no Forge Energy");
            BlockPos computerAt = helmAt.north();
            WritableMount folder;
            try {
                folder = startComputerWith(helper, space, computerAt, INTERCEPT_COMPUTER,
                        WRITE_WHOLE + "fs.open('up.txt', 'w').close()\n" + """
                        local asks = 0
                        function vrDump()
                          asks = asks + 1
                          if asks % 10 == 0 then
                            local lines = {}
                            for y = 1, 40 do lines[y] = term.current().getLine(y) end
                            writeWhole("win.txt", table.concat(lines, "\\n") .. "\\n")
                          end
                          return false
                        end
                        """ + startupUntil("vr intercept", "vrDump()"));
            } catch (IOException e) {
                removeShips(space, ship, lead);
                helper.fail("setting up the computer: " + e);
                return;
            }
            String[] lastSpeeds = {"none read"};
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        paceRealTime();
                        helper.assertTrue(has(folder, "up.txt"), "the computer has not started the program yet");
                    })
                    .thenExecute(() -> dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(lead)
                            .addLinearAndAngularVelocity(new org.joml.Vector3d(0, 0, -1.0), new org.joml.Vector3d()))
                    .thenWaitUntil(() -> {
                        paceRealTime();
                        String window = "";
                        try {
                            window = has(folder, "win.txt") ? read(folder, "win.txt") : "";
                        } catch (IOException e) {
                            helper.fail("reading the window: " + e);
                        }
                        helper.assertTrue(!has(folder, "out.txt"), "intercept ended before it kept pace: " + window.lines().filter(line -> !line.isBlank()).toList());
                        helper.assertTrue(window.contains("Facing " + leadName + ". Keeping pace with " + leadName + "."),
                                "intercept has not said it faces the lead and keeps pace with it: " + window.lines().filter(line -> !line.isBlank()).toList());
                        // The lead flies out of the loaded chunks in under a minute: a follower that never kept pace is said so, not as a removed body.
                        helper.assertTrue(!lead.isRemoved(), "the lead left the loaded chunks before the follower kept pace with it; last: " + lastSpeeds[0]);
                        var mine = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).getLinearVelocity(new org.joml.Vector3d());
                        var theirs = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(lead).getLinearVelocity(new org.joml.Vector3d());
                        lastSpeeds[0] = "the follower's speed " + mine + ", the lead's " + theirs;
                        helper.assertTrue(mine.distance(theirs) < 0.5, "the follower's speed " + mine + " is not the lead's " + theirs + " yet");
                    })
                    .thenExecute(() -> {
                        // The nose (north on the built ship) now points east, at where the lead was when the sensor saw it.
                        org.joml.Vector3d nose = new Quaterniond(ship.logicalPose().orientation()).transform(new org.joml.Vector3d(0, 0, -1));
                        helper.assertTrue(nose.x > 0.9, "the nose did not turn east toward the lead: " + nose);
                        removeShips(space, lead);
                    })
                    .thenWaitUntil(() -> {
                        paceRealTime();
                        helper.assertTrue(has(folder, "out.txt"), "intercept has not said it lost the lead");
                    })
                    .thenExecute(() -> {
                        List<String> lines;
                        try {
                            lines = printed(helper, folder);
                        } finally {
                            removeShips(space, ship, lead);
                            space.setBlock(computerAt, Blocks.AIR.defaultBlockState(), 3);
                        }
                        helper.assertTrue(lines.get(0).equals("Turning toward " + leadName + ". Hold Ctrl+T to stop."), "the first line: " + lines);
                        helper.assertTrue(lines.contains("It is out of range now, or gone."), "intercept did not say it lost the lead: " + lines);
                        helper.succeed();
                    });
        });
    }

    private static final int CORE_CHEST_COMPUTER = 5_226_025;

    /**
     * A real computer beside a Station Core reads the Core's chest the two ways a script can: with the Core's own {@code getChestSize()} and
     * {@code list()}, and with CC: Tweaked's inventory methods ({@code size()}, {@code getItemDetail()}), which the Core is also given because its chest
     * is an item handler. Both the Core's peripheral and CC's generic inventory one name a method {@code list}, and the known issue was that two
     * of them might be reached by a script, which a computer had never seen (the unit-style GameTest calls the Lua class directly). A real
     * computer sees exactly one method called {@code list}, and it is CC's: the Core's own is never reached (a fault that made it return nothing left this
     * test green), and the two answer in the same shape, so the test pins that one {@code list} and the items it gives,
     * asks both sizes ({@code getChestSize()} is the slots open now, {@code size()} every slot the chest can ever have, 512) and reads two stacks,
     * so a script gets the right items from the {@code list} it reaches.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "cc_real_computer")
    public static void aRealComputerReadsTheStationCoresChestWithItsOwnMethodsAndCCsInventoryMethods(GameTestHelper helper) {
        BlockPos computerAt = new BlockPos(523_600, 80, 0);
        TestAreas.inLoadedArea(helper, computerAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos coreAt = computerAt.east();
            level.setBlock(coreAt, ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
            var core = (com.voidreclaimer.station.StationCoreBlockEntity) level.getBlockEntity(coreAt);
            helper.assertTrue(core != null, "the Station Core has no block entity");
            core.clearContent();
            core.setItem(2, new ItemStack(Items.DIAMOND, 4));
            core.setItem(5, new ItemStack(Items.IRON_INGOT, 7));
            int open = core.chestSlots();
            WritableMount folder;
            try {
                folder = startComputerWith(helper, level, computerAt, CORE_CHEST_COMPUTER, wrapped("""
                        local core = peripheral.wrap("left")
                        print("types " .. table.concat({ peripheral.getType("left") }, " "))
                        local lists = 0
                        for _, method in ipairs(peripheral.getMethods("left")) do
                          if method == "list" then lists = lists + 1 end
                        end
                        print("methods named list " .. lists)
                        print("chest " .. core.getChestSize())
                        print("size " .. core.size())
                        print("filled " .. core.getFilledSlots())
                        local items = core.list()
                        for slot = 1, core.size() do
                          if items[slot] then print("slot " .. slot .. " " .. items[slot].name .. " " .. items[slot].count) end
                        end
                        local detail = core.getItemDetail(3)
                        print("detail " .. detail.name .. " " .. detail.count)"""));
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            helper.succeedWhen(() -> {
                pace();
                List<String> lines = printed(helper, folder);
                helper.assertTrue(lines.get(0).startsWith("types void_reclaimer:station_core"), "the Core's first type: " + lines);
                helper.assertTrue(lines.get(1).equals("methods named list 1"), "the methods named list: " + lines);
                helper.assertTrue(lines.get(2).equals("chest " + open), "getChestSize is the slots open now, " + open + ": " + lines);
                helper.assertTrue(lines.get(3).equals("size " + com.voidreclaimer.station.StationCoreBlockEntity.SLOTS), "CC's size() is every slot the chest can have: " + lines);
                helper.assertTrue(lines.get(4).equals("filled 2"), "getFilledSlots: " + lines);
                helper.assertTrue(lines.get(5).equals("slot 3 minecraft:diamond 4") && lines.get(6).equals("slot 6 minecraft:iron_ingot 7"), "the stacks list() gives: " + lines);
                helper.assertTrue(lines.get(7).equals("detail minecraft:diamond 4"), "getItemDetail(3): " + lines);
                helper.assertTrue(lines.size() == 8, "more printed than expected: " + lines);
                core.clearContent();
                level.setBlock(computerAt, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(coreAt, Blocks.AIR.defaultBlockState(), 3);
            });
        });
    }

    private static final int ANCHOR_CHEST_COMPUTER = 5_226_027;

    /**
     * The twin of the Station Core test, for the Station Anchor (the Anchor's own {@code getChestSize()} and {@code list()}, and CC: Tweaked's
     * inventory {@code size()} and {@code getItemDetail()}): a real computer beside a fresh Anchor, whose chest holds a diamond stack and an
     * iron stack in two open slots, and an emerald stack left in a slot that is closed now (what a bigger station left behind). It pins what a
     * real computer sees: the types (the Anchor's own, then CC's generic inventory and energy ones), how many methods are named {@code list}, the slots open now ({@code getChestSize()}, three on a fresh
     * Anchor), CC's {@code size()} (every slot the chest can ever have, 128), and the stacks {@code list()} gives, closed slot included,
     * which is what a hopper's side and the screen do too (a closed slot gives up what it holds). The GameTest that calls the Lua class
     * ({@code AnchorChestGameTests}) cannot show which {@code list} a script reaches, or what CC's {@code size()} says of the closed slots.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "cc_real_computer")
    public static void aRealComputerReadsTheStationAnchorsChestWithItsOwnMethodsAndCCsInventoryMethods(GameTestHelper helper) {
        BlockPos computerAt = new BlockPos(525_800, 80, 0);
        TestAreas.inLoadedArea(helper, computerAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos anchorAt = computerAt.east();
            level.setBlock(anchorAt, ModBlocks.STATION_ANCHOR.get().defaultBlockState(), 3);
            var anchor = (com.voidreclaimer.station.StationAnchorBlockEntity) level.getBlockEntity(anchorAt);
            helper.assertTrue(anchor != null, "the Station Anchor has no block entity");
            for (int slot = 0; slot < com.voidreclaimer.station.StationAnchorBlockEntity.CHEST_LIMIT; slot++) {
                anchor.chest().setStackInSlot(slot, ItemStack.EMPTY);
            }
            anchor.chest().setStackInSlot(0, new ItemStack(Items.DIAMOND, 4));
            anchor.chest().setStackInSlot(2, new ItemStack(Items.IRON_INGOT, 7));
            anchor.chest().setStackInSlot(100, new ItemStack(Items.EMERALD, 2));
            int open = anchor.chestSlots();
            helper.assertTrue(open == com.voidreclaimer.Config.ANCHOR_CHEST_SLOTS.get() && open < 100,
                    "a fresh Anchor opens its first slots only, so slot 100 is closed: " + open + " slots are open");
            WritableMount folder;
            try {
                folder = startComputerWith(helper, level, computerAt, ANCHOR_CHEST_COMPUTER, wrapped("""
                        local anchor = peripheral.wrap("left")
                        print("types " .. table.concat({ peripheral.getType("left") }, " "))
                        local lists = 0
                        for _, method in ipairs(peripheral.getMethods("left")) do
                          if method == "list" then lists = lists + 1 end
                        end
                        print("methods named list " .. lists)
                        print("chest " .. anchor.getChestSize())
                        print("size " .. anchor.size())
                        local items = anchor.list()
                        for slot = 1, anchor.size() do
                          if items[slot] then print("slot " .. slot .. " " .. items[slot].name .. " " .. items[slot].count) end
                        end
                        local detail = anchor.getItemDetail(1)
                        print("detail " .. detail.name .. " " .. detail.count)"""));
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            helper.succeedWhen(() -> {
                pace();
                List<String> lines = printed(helper, folder);
                // Its own type first; CC's additional ones in no set order, the settings functions' among them (control-cc-settings).
                List<String> types = List.of(lines.get(0).split(" "));
                helper.assertTrue(types.size() == 5 && types.subList(0, 2).equals(List.of("types", "void_reclaimer:station_anchor"))
                                && java.util.Set.copyOf(types.subList(2, 5)).equals(java.util.Set.of("inventory", "energy_storage", "void_reclaimer:control_settings")),
                        "the Anchor's types: " + lines);
                helper.assertTrue(lines.get(1).equals("methods named list 1"), "the methods named list: " + lines);
                helper.assertTrue(lines.get(2).equals("chest " + open), "getChestSize is the slots open now, " + open + ": " + lines);
                helper.assertTrue(lines.get(3).equals("size " + com.voidreclaimer.station.StationAnchorBlockEntity.CHEST_LIMIT), "CC's size() is every slot the chest can have: " + lines);
                helper.assertTrue(lines.get(4).equals("slot 1 minecraft:diamond 4") && lines.get(5).equals("slot 3 minecraft:iron_ingot 7"), "the stacks list() gives: " + lines);
                helper.assertTrue(lines.get(6).equals("slot 101 minecraft:emerald 2"), "the stack in a closed slot: " + lines);
                helper.assertTrue(lines.get(7).equals("detail minecraft:diamond 4"), "getItemDetail(1): " + lines);
                helper.assertTrue(lines.size() == 8, "more printed than expected: " + lines);
                for (int slot = 0; slot < com.voidreclaimer.station.StationAnchorBlockEntity.CHEST_LIMIT; slot++) {
                    anchor.chest().setStackInSlot(slot, ItemStack.EMPTY);
                }
                level.setBlock(computerAt, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(anchorAt, Blocks.AIR.defaultBlockState(), 3);
            });
        });
    }

    private static final int BRAKING_COMPUTER = 5_226_024;

    /**
     * The found script {@code braking} (ship kind, log 6, one of the four broken scripts a player is to mend) on a real Helm: a real computer
     * beside the Helm of {@code AeronauticsGameTests.holdHull}'s vessel (ion engines and RCS jets, charged, nobody at the Helm) runs it twice,
     * as shipped: once with the vessel at rest, where it says there is nothing to stop, and once with the vessel sent north at two blocks a
     * second, where it reads the Helm's real {@code getVelocity().speed} and {@code getAcceleration()} and prints a speed, a push and a time and
     * distance to stop. The unit tests run the same program against a stand-in Helm with the speed and the push written into it, which cannot
     * show that the Helm's own table has a {@code speed} in it, that {@code getAcceleration} answers on a Helm nobody flies, or that the script finds
     * the Helm by the type a real computer lists. The test pins the numbers as the script works them out: the push as the Helm's acceleration
     * over twenty (the step the log tells the player to find), the time and the distance from that push.
     *
     * <p>The Helm is idle: nobody pilots it, no script drives it and no parking hold holds it, so its readout is the one an idle Helm makes. Until
     * {@code idle-helm-velocity} that readout carried a zero velocity, {@code braking} said "At rest" of a drifting vessel, and this test had the
     * computer take the Helm first ({@code setDampener(false)}) to read a speed; now the idle Helm reads the vessel's real velocity and the computer
     * only waits a few ticks for the Helm to look (the readout is a field set on its own tick).
     *
     * <p>The vessel flies by game time while the computer runs on its own thread in real time, so each tick of the test's wait is held to a
     * twentieth of a second ({@link #paceRealTime}), and the test has a batch of its own, as the formation and burn tests do.
     */
    @GameTest(template = "empty", timeoutTicks = 700, batch = "cc_real_braking")
    public static void aRealComputerRunsBrakingBesideTheHelmOfAVesselAtRestAndUnderWayAndSaysWhatItReads(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        MinecraftServer server = space.getServer();
        BlockPos pos = new BlockPos(438_000, 200, 3_000);
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
            AeronauticsGameTests.holdHull(server, space, pos, 8000, new java.util.ArrayList<>());
            var gathered = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.gatherConnectedBlocks(pos, space, 4000, null);
            dev.ryanhcode.sable.sublevel.ServerSubLevel ship = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(space, pos, gathered.blocks(), gathered.boundingBox());
            helper.assertTrue(ship != null, "the vessel did not assemble");
            ship.setName("vr_test_" + pos.getX());
            BlockPos helmAt = null;
            HelmBlockEntity helmEntity = null;
            for (BlockPos block : Ships.blocksOf(space, ship)) {
                if (space.getBlockEntity(block) instanceof HelmBlockEntity helm) {
                    helmAt = block.immutable();
                    helmEntity = helm;
                    helm.setParked(false);
                }
            }
            helper.assertTrue(helmAt != null, "no Helm aboard");
            BlockPos computerAt = helmAt.north();
            HelmBlockEntity helm = helmEntity;
            WritableMount folder;
            try {
                forgetFlag(ComputerCraftAPI.createSaveDirMount(server, "computer/" + BRAKING_COMPUTER, 1_000_000L), "go1");
                forgetFlag(ComputerCraftAPI.createSaveDirMount(server, "computer/" + BRAKING_COMPUTER, 1_000_000L), "go2");
                forgetWhole(ComputerCraftAPI.createSaveDirMount(server, "computer/" + BRAKING_COMPUTER, 1_000_000L), "rest.txt");
                folder = startComputerWith(helper, space, computerAt, BRAKING_COMPUTER, wrapped("""
                        local function brake()
                          sleep(0.3)
                          shell.run("braking")
                        end
                        repeat sleep(0.05) until fs.exists("go1")
                        brake()
                        local lines = {}
                        for y = 1, 40 do lines[y] = (term.current().getLine(y):gsub("%s+$", "")) end
                        writeWhole("rest.txt", table.concat(lines, "\\n") .. "\\n")
                        term.clear()
                        term.setCursorPos(1, 1)
                        repeat sleep(0.05) until fs.exists("go2")
                        brake()"""), "void_reclaimer/ship/6/braking.lua");
            } catch (IOException e) {
                SubLevelContainer.getContainer(space).removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
                helper.fail("setting up the computer: " + e);
                return;
            }
            double sent = 2.0;
            double[] push = new double[1];
            helper.startSequence()
                    .thenExecute(() -> {
                        try {
                            write(folder, "go1", "");
                        } catch (IOException e) {
                            helper.fail("writing the go file: " + e);
                        }
                    })
                    .thenWaitUntil(() -> {
                        paceRealTime();
                        helper.assertTrue(has(folder, "rest.txt"), "braking has not run on the vessel at rest yet");
                    })
                    .thenExecute(() -> {
                        push[0] = helm.acceleration() / 20;
                        dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship)
                                .addLinearAndAngularVelocity(new org.joml.Vector3d(0, 0, -sent), new org.joml.Vector3d());
                    })
                    .thenWaitUntil(() -> {
                        paceRealTime();
                        var moving = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).getLinearVelocity(new org.joml.Vector3d());
                        helper.assertTrue(Math.abs(moving.length() - sent) < 0.1, "the vessel is not at " + sent + " blocks a second yet: " + moving);
                    })
                    .thenExecute(() -> {
                        try {
                            write(folder, "go2", "");
                        } catch (IOException e) {
                            helper.fail("writing the go file: " + e);
                        }
                    })
                    .thenWaitUntil(() -> {
                        paceRealTime();
                        helper.assertTrue(has(folder, "out.txt"), "braking has not run on the vessel under way yet");
                    })
                    .thenExecute(() -> {
                        List<String> lines;
                        String atRest;
                        try {
                            lines = printed(helper, folder);
                            atRest = read(folder, "rest.txt");
                        } catch (IOException e) {
                            helper.fail("reading the computer's folder: " + e);
                            return;
                        } finally {
                            SubLevelContainer.getContainer(space).removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
                            space.setBlock(computerAt, Blocks.AIR.defaultBlockState(), 3);
                        }
                        helper.assertTrue(atRest.lines().filter(line -> !line.isBlank()).map(String::strip).toList().equals(List.of("At rest: nothing to stop.")),
                                "braking, on the vessel at rest, said " + atRest.lines().filter(line -> !line.isBlank()).toList());
                        helper.assertTrue(push[0] > 0, "the Helm of a vessel with engines gives no acceleration: " + push[0]);
                        // The last line is longer than the test's 100-column window, so CC's print wraps it at a space: the lines are joined to read whole.
                        String said = String.join(" ", lines);
                        java.util.regex.Matcher speed = java.util.regex.Pattern.compile("Speed: (\\d+\\.\\d) blocks per second\\.").matcher(said);
                        java.util.regex.Matcher pushed = java.util.regex.Pattern.compile("Push: (\\d+\\.\\d) blocks per second, each second, at the most\\.").matcher(said);
                        java.util.regex.Matcher stop = java.util.regex.Pattern.compile("To stop: (\\d+\\.\\d) seconds and (\\d+) blocks? at best\\.").matcher(said);
                        helper.assertTrue(speed.find() && pushed.find() && stop.find(), "braking did not say a speed, a push and a stop: " + lines);
                        helper.assertTrue(Math.abs(Double.parseDouble(speed.group(1)) - sent) <= 0.1, "the speed said is not the " + sent + " the vessel was sent at: " + lines);
                        helper.assertTrue(pushed.group(1).equals(String.format("%.1f", push[0])), "the push said is not the Helm's acceleration over twenty (" + push[0] + "): " + lines);
                        double seconds = sent / push[0];
                        double blocks = Math.ceil(sent * sent / (2 * push[0]));
                        helper.assertTrue(Math.abs(Double.parseDouble(stop.group(1)) - seconds) <= 0.05 * seconds + 0.1,
                                "the time to stop is not near " + seconds + " seconds: " + lines);
                        helper.assertTrue(Math.abs(Integer.parseInt(stop.group(2)) - blocks) <= 0.05 * blocks + 1, "the distance to stop is not near " + blocks + " blocks: " + lines);
                        helper.succeed();
                    });
        });
    }

    private static boolean has(WritableMount folder, String name) {
        try {
            return folder.exists(name);
        } catch (IOException e) {
            return false;
        }
    }

    /** One tick in real time: held to a twentieth of a second, so a program on CC's thread has the real seconds its game seconds are. */
    private static void paceRealTime() {
        try {
            Thread.sleep(50);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * The found script {@code shelter} (the ship kind's fourth log, "The Rain"), run as shipped by a real computer beside a real Sky Sensor and
     * two real Hull Doors, one open and one shut (the owner's answer of 2026-11-14, n1113v: the real-computer tests extend to the found scripts,
     * and {@code shelter} to a Sky Sensor). The doors stand against the computer's own sides, so no wired modems are needed. Once the computer
     * listens ({@link ListeningComputers#count}) the test starts the GameTest pack's storm: the warning reaches the real program as
     * {@code vr_weather_warning} through CC's own event queue, and the program shuts the door it finds open and leaves the shut one alone. The
     * storm is run to its end, and the program opens again the one door it shut, not the other. The test has a batch of its own, as the Sky
     * Sensor's weather test has, since a storm belongs to the level and every test of a batch lives in it.
     */
    @GameTest(template = "empty", timeoutTicks = 800, batch = "cc_real_shelter")
    public static void aRealComputerRunsShelterShutsTheOpenDoorForAStormAndOpensItWhenItEnds(GameTestHelper helper) {
        BlockPos computerAt = new BlockPos(524_800, 80, 0);
        TestAreas.inLoadedArea(helper, computerAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setData(ModAttachments.WEATHER, WeatherState.NONE);
            BlockPos skyAt = computerAt.east();
            BlockPos openDoor = computerAt.west();
            BlockPos shutDoor = computerAt.north();
            level.setBlock(skyAt, ModBlocks.SKY_SENSOR.get().defaultBlockState(), 3);
            for (BlockPos lower : new BlockPos[] {openDoor, shutDoor}) {
                level.setBlock(lower.below(), Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(lower, ModBlocks.HULL_DOOR.get().defaultBlockState(), 3);
                level.setBlock(lower.above(), ModBlocks.HULL_DOOR.get().defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);
            }
            helper.assertTrue(HullDoors.setOpen(level, openDoor, true), "the first door would not open");
            WritableMount folder;
            try {
                folder = startComputerWith(helper, level, computerAt, SHELTER_COMPUTER, startupUntil("shelter", "shows('Clear:')"), "void_reclaimer/ship/4/shelter.lua");
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        pace();
                        helper.assertTrue(ListeningComputers.count(level, skyAt) == 1, "the computer does not listen to the Sky Sensor yet");
                    })
                    // The program reads the weather just after it listens: a warning inside that gap would be heard twice.
                    .thenIdle(20)
                    .thenExecute(() -> {
                        helper.assertTrue(HullDoors.isOpen(level, openDoor) && !HullDoors.isOpen(level, shutDoor),
                                "the doors are not as the test set them: the first open " + HullDoors.isOpen(level, openDoor) + ", the second open " + HullDoors.isOpen(level, shutDoor));
                        helper.assertTrue(SpaceWeatherTicker.start(level, STORM), "no such weather");
                    })
                    .thenWaitUntil(() -> {
                        pace();
                        helper.assertTrue(!HullDoors.isOpen(level, openDoor), "the program has not shut the open door for the warning");
                    })
                    .thenExecute(() -> {
                        helper.assertTrue(!HullDoors.isOpen(level, shutDoor), "the door that was shut before the warning stands open");
                        // The warning's two seconds and the storm's three; the server's own clock may have run some of them.
                        for (int second = 0; second < 5; second++) {
                            SpaceWeatherTicker.second(level);
                        }
                        helper.assertTrue(SpaceWeatherTicker.of(level).weather().isEmpty(), "the storm did not end: " + SpaceWeatherTicker.of(level));
                    })
                    .thenWaitUntil(() -> {
                        pace();
                        helper.assertTrue(HullDoors.isOpen(level, openDoor), "the program has not opened the door it shut when the storm ended");
                    })
                    .thenExecute(() -> helper.assertTrue(!HullDoors.isOpen(level, shutDoor), "the program opened the door that was shut before the storm"))
                    // The program is stopped once it has said the sky is clear; then the computer writes what its window shows.
                    .thenWaitUntil(() -> {
                        pace();
                        List<String> lines = printed(helper, folder);
                        helper.assertTrue(lines.equals(List.of("Watching the sky. Hold Ctrl+T to stop.", "Sheltering: 1 door shut", "Clear: 1 door open")),
                                "shelter printed " + lines);
                    })
                    .thenExecute(() -> {
                        level.setData(ModAttachments.WEATHER, WeatherState.NONE);
                        for (BlockPos at : new BlockPos[] {computerAt, skyAt, openDoor, openDoor.above(), shutDoor, shutDoor.above()}) {
                            level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        }
                    })
                    .thenSucceed();
        });
    }

    /**
     * The found script {@code furnaces} (the ship kind's second log, "The Furnaces"), run as shipped by a real computer with a real Cloud Siphon,
     * Electrolyzer and Spinner and a real Holo Projector beside it. Only the siphon's shaft is given a speed (a lone block has no network to turn
     * it) and its output is filled by hand: what the program asks of the three real peripherals ({@code getSpeed}, {@code getDensity},
     * {@code getItems}, {@code getProgress}) comes back through CC's own calls, and the board it writes is read from the real projector. It looks
     * every second, and the computer stops it 60 ticks after its first line, so it looks again after the first board and must say no change.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "cc_real_furnaces")
    public static void aRealComputerRunsFurnacesBesideRealMachinesAndWritesTheBoardOnARealProjector(GameTestHelper helper) {
        BlockPos computerAt = new BlockPos(525_208, 80, 0);
        TestAreas.inLoadedArea(helper, computerAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos siphonAt = computerAt.east();
            BlockPos electrolyzerAt = computerAt.west();
            BlockPos spinnerAt = computerAt.north();
            BlockPos projectorAt = computerAt.south();
            level.setBlock(siphonAt, ModBlocks.CLOUD_SIPHON.get().defaultBlockState(), 3);
            level.setBlock(electrolyzerAt, ModBlocks.ELECTROLYZER.get().defaultBlockState(), 3);
            level.setBlock(spinnerAt, ModBlocks.SPINNER.get().defaultBlockState(), 3);
            HoloProjectorBlockEntity projector = HoloGameTests.place(level, projectorAt);
            helper.assertTrue(level.getBlockEntity(siphonAt) instanceof CloudSiphonBlockEntity, "the siphon has no block entity");
            CloudSiphonBlockEntity siphon = (CloudSiphonBlockEntity) level.getBlockEntity(siphonAt);
            siphon.tick(); // Create attaches a block to the kinetic network on its first tick, which resets its speed
            siphon.setSpeed(64f);
            siphon.inventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 12));
            siphon.inventory().setStackInSlot(2, new ItemStack(Items.ICE, 3));
            WritableMount folder;
            try {
                folder = startComputerWith(helper, level, computerAt, FURNACES_COMPUTER, startupUntil("furnaces 1", "heldFor(60, shows('The Furnaces:'))"), "void_reclaimer/ship/2/furnaces.lua");
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            helper.succeedWhen(() -> {
                pace();
                siphon.setSpeed(64f); // a block with no source may lose its speed, so it is given again each tick
                List<String> lines = printed(helper, folder);
                helper.assertTrue(lines.equals(List.of("The Furnaces: 3 machines, 1 turning. Writing the board every 1 second. Hold Ctrl+T to stop.")),
                        "furnaces printed " + lines + ": no change should have been said once, and the first line says what it found");
                List<String> board = projector.display().texts();
                helper.assertTrue(board.size() == 5, "the board is not the heading, the count and three machines: " + board);
                helper.assertTrue(board.get(0).equals("THE FURNACES") && board.get(1).equals("1 of 3 turning"), "the board's heading and count: " + board);
                // A siphon inside a cloud makes more in the seconds the test runs, so the 15 put there are the least it holds.
                java.util.regex.Matcher siphonLine = java.util.regex.Pattern.compile("Siphon 1  64 rpm, density \\d\\.\\d\\d, (\\d+) waiting").matcher(board.get(2));
                helper.assertTrue(siphonLine.matches() && Integer.parseInt(siphonLine.group(1)) >= 15, "the siphon's line: " + board.get(2));
                helper.assertTrue(board.get(3).equals("Electrolyzer 1  still") && board.get(4).equals("Spinner 1  still"), "the other two stand still: " + board);
                for (BlockPos at : new BlockPos[] {computerAt, siphonAt, electrolyzerAt, spinnerAt, projectorAt}) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
            });
        });
    }

    private static final int LEDGER_COMPUTER = 5_226_009;

    /** The test's own wrapper for {@code ledger}: it runs the program as it is and drops a file when the program prints its header, so a test knows the first look is over. */
    private static final String LEDGER_FLAGGED = """
            local say = print
            _G.print = function(...)
              say(...)
              if not fs.exists("looked") then fs.open("looked", "w").close() end
            end
            shell.run("ledger", ...)
            """;

    private static void fill(ServerLevel level, BlockPos at, ItemStack... stacks) {
        ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(at);
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            chest.setItem(slot, slot < stacks.length ? stacks[slot] : ItemStack.EMPTY);
        }
    }

    /**
     * CC track, item 11 (ship log 3, The Forest Trade): a computer with a real chest on each side runs {@code ledger}. CC's own {@code inventory}
     * peripheral lists both chests, the program says what it found, and once the first look is over the test trades the east chest's emeralds for logs
     * in the west one and moves the sticks from one chest to the other in the same moment: the book says the trade and says nothing of the sticks. A
     * wrapper (the program's, not the mod's) drops a file when the header is printed, so the change comes after the first look however long the boot takes.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_ledger")
    public static void aRealComputerRunsLedgerBesideTwoRealChestsAndWritesTheTradeInTheBook(GameTestHelper helper) {
        BlockPos computerAt = new BlockPos(525_608, 80, 0);
        TestAreas.inLoadedArea(helper, computerAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos eastAt = computerAt.east();
            BlockPos westAt = computerAt.west();
            level.setBlock(eastAt, Blocks.CHEST.defaultBlockState(), 3);
            level.setBlock(westAt, Blocks.CHEST.defaultBlockState(), 3);
            fill(level, eastAt, new ItemStack(Items.EMERALD, 64));
            fill(level, westAt, new ItemStack(Items.STICK, 10));
            WritableMount folder;
            try {
                // The folder is the computer's own, kept in the world: what an earlier run left in it is cleared before the computer is on.
                WritableMount before = ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + LEDGER_COMPUTER, 1_000_000L);
                for (String stale : List.of("looked", "ledger.log")) {
                    if (before.exists(stale)) {
                        before.delete(stale);
                    }
                }
                write(before, "flagged.lua", LEDGER_FLAGGED);
                // Stopped by what it has done, not by seconds: the ticks of the GameTest server run faster than the computer's own thread.
                folder = startComputerWith(helper, level, computerAt, LEDGER_COMPUTER, startupUntil("flagged 1", "lines('ledger.log') >= 1"), "void_reclaimer/ship/3/ledger.lua");
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        pace();
                        try {
                            helper.assertTrue(folder.exists("looked"), "ledger has not printed its header yet");
                        } catch (IOException e) {
                            helper.fail("reading the computer's folder: " + e);
                        }
                    })
                    .thenExecute(() -> {
                        fill(level, eastAt, ItemStack.EMPTY, new ItemStack(Items.STICK, 10));
                        fill(level, westAt, new ItemStack(Items.OAK_LOG, 12));
                    })
                    // The program is stopped once its book holds a line; then the computer writes what its window shows.
                    .thenWaitUntil(() -> {
                        pace();
                        List<String> lines = printed(helper, folder);
                        helper.assertTrue(lines.equals(List.of("The Ledger: 2 stores, 74 items of 2 kinds. Looking every 1 second. Hold Ctrl+T to stop.",
                                "Traded. Out: emerald 64. In: oak_log 12.")), "ledger printed " + lines);
                        try {
                            String book = read(folder, "ledger.log");
                            helper.assertTrue(book.matches("Day \\d+\\. Traded\\. Out: emerald 64\\. In: oak_log 12\\.\\s*"), "/ledger.log reads: " + book);
                        } catch (IOException e) {
                            helper.fail("reading /ledger.log: " + e);
                        }
                    })
                    .thenExecute(() -> {
                        for (BlockPos at : new BlockPos[] {computerAt, eastAt, westAt}) {
                            level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        }
                    })
                    .thenSucceed();
        });
    }

    private static final int BRIDGE_COMPUTER = 5_226_010;

    /**
     * The found script {@code bridge} (the ship kind's fifth log, "The Lots"), run as shipped by a real computer beside a real Helm aboard a
     * real vessel and a real Holo Projector, a vessel at rest half a reach out from a found black hole (the orbit keeper's test). The program
     * loads the {@code vr} library the way it does in the game, with {@code require "vr"}, which CC finds in its ROM, where the mod's data pack
     * mounts the file: this is the first proof that the module is found by a real computer. What the real Helm reads, the real computer's Lua gets
     * through CC's own conversion, and the board is read from the real projector: the heading, the state with nobody at the Helm, a vessel with
     * no thruster, the black hole and the orbit with its closest pass inside the edge. It looks every second, and is stopped once the board has
     * its first line.
     */
    @GameTest(template = "empty", timeoutTicks = 800, batch = "cc_real_bridge")
    public static void aRealComputerRunsBridgeBesideARealHelmAndWritesTheBoardOnARealProjector(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = null;
        for (int regions = 41; regions <= 49 && hole == null; regions += 2) {
            hole = BlackHoleKnownGameTests.eastOfSpawn(space, regions);
        }
        helper.assertTrue(hole != null, "no black hole 41 to 49 regions east of spawn");
        BlackHoles.Hole found = hole;
        BlockPos pos = BlockPos.containing(found.centre().add(found.reach() / 2, 0, 0));
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
            BlackHoles.forget(space, found.spot());
            helper.assertTrue(BlackHoles.find(space, found, BlackHoleFoundEvent.DECODED, null), "the black hole was found already");
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(),
                    (level, above) -> level.setBlock(above, ModBlocks.HELM.get().defaultBlockState(), 3));
            BlockPos helmAt = null;
            for (BlockPos block : Ships.blocksOf(space, deck.ship())) {
                if (space.getBlockEntity(block) instanceof HelmBlockEntity) {
                    helmAt = block.immutable();
                }
            }
            helper.assertTrue(helmAt != null, "no Helm aboard");
            BlockPos computerAt = helmAt.north();
            BlockPos projectorAt = computerAt.north();
            HoloProjectorBlockEntity projector = HoloGameTests.place(space, projectorAt);
            WritableMount folder;
            try {
                // Stopped by what it has done, not by seconds: the ticks of the GameTest server run faster than the computer's own thread.
                folder = startComputerWith(helper, space, computerAt, BRIDGE_COMPUTER,
                        startupUntil("bridge 1", "peripheral.find(\"void_reclaimer:holo_projector\").getLine(1) ~= \"\""),
                        "void_reclaimer/ship/5/bridge.lua");
            } catch (IOException e) {
                deck.remove(space);
                BlackHoles.forget(space, found.spot());
                helper.fail("setting up the computer: " + e);
                return;
            }
            helper.succeedWhen(() -> {
                pace();
                List<String> lines = printed(helper, folder);
                helper.assertTrue(lines.equals(List.of("Writing the board every 1 second. Hold Ctrl+T to stop.")),
                        "bridge printed " + lines + ": the first line is what it does, and nothing else should have been said");
                List<String> board = projector.display().texts();
                helper.assertTrue(board.size() >= 5, "the board is not the heading, the state, the speed, the thrusters and the black hole: " + board);
                helper.assertTrue(board.get(0).startsWith("THE BRIDGE"), "the board's heading: " + board);
                // Nobody sits at this Helm and no program flies it: which of the two idle states it reads is the Helm's own to say.
                String state = board.get(1).toLowerCase();
                helper.assertTrue(state.contains("nobody at the helm") || state.startsWith("holding still"), "the state line: " + board);
                helper.assertTrue(board.get(2).matches("Speed \\d+\\.\\d blocks/s, heading \\d+ \\(\\w+\\)"), "the speed line: " + board);
                helper.assertTrue(board.get(3).equals("No thrusters"), "a held deck has no thruster: " + board);
                String rest = String.join(" | ", board.subList(4, board.size()));
                helper.assertTrue(rest.matches(".*Black hole: (small|medium|large), \\d+ blocks? off, reach [\\d,]+.*"), "the black hole line: " + board);
                helper.assertTrue(rest.contains("Orbit: ") && rest.contains("INSIDE edge "),
                        "a vessel falling straight in passes inside the edge, and the board says so: " + board);
                deck.remove(space);
                BlackHoles.forget(space, found.spot());
                space.setBlock(computerAt, Blocks.AIR.defaultBlockState(), 3);
                space.setBlock(projectorAt, Blocks.AIR.defaultBlockState(), 3);
            });
        });
    }

    private static final int COMPLETION_COMPUTER = 5_226_008;

    /**
     * CC runs every file in {@code /rom/autorun} as a computer starts, and ours sets the Tab completion of {@code vr} and {@code mine}: a real
     * computer starts with the ROM it mounts, and its own shell answers {@code shell.complete} with what the autorun file set.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "cc_real_completion")
    public static void aRealComputerCompletesVrAndMineWithTab(GameTestHelper helper) {
        BlockPos computerAt = new BlockPos(525_408, 80, 0);
        TestAreas.inLoadedArea(helper, computerAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            WritableMount folder;
            try {
                folder = startComputer(helper, level, computerAt, COMPLETION_COMPUTER, "ask");
                write(folder, "ask.lua", """
                        local function show(list)
                          local parts = {}
                          for i, text in ipairs(list or {}) do parts[i] = '"' .. text .. '"' end
                          return "{" .. table.concat(parts, ",") .. "}"
                        end
                        for _, line in ipairs({ "vr s", "vr mine e", "vr survey e", "mine iron 20 w" }) do
                          print(line .. " => " .. show(shell.complete(line)))
                        end
                        """);
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            helper.succeedWhen(() -> {
                pace();
                List<String> lines = printed(helper, folder);
                helper.assertTrue(lines.equals(List.of(
                        "vr s => {\"urvey \",\"tatus \"}",
                        "vr mine e => {\"ast \"}",
                        "vr survey e => {}",
                        "mine iron 20 w => {\"est \"}")), "the shell completed " + lines);
                level.setBlock(computerAt, Blocks.AIR.defaultBlockState(), 3);
            });
        });
    }

    /** Whether a table a real pad gives a script ({@code x}, {@code y}, {@code z}, whole numbers) is the block at {@code pos}. */
    private static boolean isAt(Object table, BlockPos pos) {
        return table instanceof Map<?, ?> map && ((Number) map.get("x")).intValue() == pos.getX() && ((Number) map.get("y")).intValue() == pos.getY()
                && ((Number) map.get("z")).intValue() == pos.getZ();
    }

    /**
     * The found script {@code rota} (the ship kind's last log, "Manifest", beside {@code manifest}), run as shipped by a real computer beside a real
     * Charging Pad with a real helper drone in reach and two real chests. The plan file holds one ferry. The program reads the real pad's drone table
     * through CC's own conversion, gives the idle drone the ferry through the pad's real {@code setFerry}, says so, and looks again every second:
     * the drone's own links now name the job, so it must not be given again (the test lets it look at least twice more). The pad then says the
     * drone's job is a ferry between the two chests, and the program printed exactly the order and nothing else.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_rota")
    public static void aRealComputerRunsRotaBesideARealChargingPadAndGivesARealDroneItsFerry(GameTestHelper helper) {
        BlockPos computerAt = new BlockPos(430_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, computerAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.getEntitiesOfClass(HelperDrone.class, new AABB(computerAt).inflate(60)).forEach(HelperDrone::discard);
            BlockPos padAt = computerAt.east();
            BlockPos from = padAt.east(3);
            BlockPos to = padAt.east(6);
            level.setBlock(padAt, ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3);
            helper.assertTrue(level.getBlockEntity(padAt) instanceof ChargingPadBlockEntity, "the Charging Pad has no block entity");
            ChargingPadBlockEntity pad = (ChargingPadBlockEntity) level.getBlockEntity(padAt);
            for (BlockPos at : new BlockPos[] {from, to}) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(at, Blocks.CHEST.defaultBlockState(), 3);
            }
            fill(level, from, new ItemStack(Items.STONE, 20));
            fill(level, to);
            HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(padAt.above(2)), HelperLinks.EMPTY, null);
            String id = drone.getUUID().toString().substring(0, 8);
            String places = "%d %d %d to %d %d %d".formatted(from.getX(), from.getY(), from.getZ(), to.getX(), to.getY(), to.getZ());
            WritableMount folder;
            try {
                write(ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + ROTA_COMPUTER, 1_000_000L), "rota.txt", "# one ferry, written by the test\nferry " + places + "\n");
                folder = startComputerWith(helper, level, computerAt, ROTA_COMPUTER, startupUntil("rota rota.txt 1", "heldFor(60, shows(': ferry '))"), "void_reclaimer/ship/7/rota.lua");
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            ChargingPadPeripheral lua = new ChargingPadPeripheral();
            helper.succeedWhen(() -> {
                pace();
                List<String> lines = printed(helper, folder);
                helper.assertTrue(lines.equals(List.of(
                        "Rota: 1 job in rota.txt, 1 drone in reach.",
                        "Watching. Hold Ctrl+T to stop.",
                        id + ": ferry " + places + ".")), "rota printed " + lines + ": the one order, once, and nothing at the later looks");
                Map<String, Object> seen = lua.getDrones(pad).stream().filter(row -> drone.getUUID().toString().equals(row.get("id"))).findFirst().orElse(null);
                helper.assertTrue(seen != null, "the pad does not list the drone");
                helper.assertTrue("ferry".equals(seen.get("job")) && isAt(seen.get("source"), from) && isAt(seen.get("destination"), to),
                        "the drone's job is not the ferry between the two chests: " + seen);
                drone.discard();
                for (BlockPos at : new BlockPos[] {computerAt, padAt, from, to}) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
            });
        });
    }

    /** A real chest at {@code at} holding stone and diamonds in its first two slots and seeds in its last one, nothing else (the unit test's three stacks). */
    private static void stowageChest(ServerLevel level, BlockPos at) {
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(at, Blocks.CHEST.defaultBlockState(), 3);
        ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(at);
        fill(level, at, new ItemStack(Items.STONE, 64), new ItemStack(Items.DIAMOND, 3));
        chest.setItem(chest.getContainerSize() - 1, new ItemStack(Items.WHEAT_SEEDS, 8));
    }

    /**
     * The found script {@code stowage}, broken on purpose (ship log 7), run by two real computers, each beside a real chest holding the same three
     * stacks, one of them in the chest's last slot. CC's own {@code inventory} peripheral gives the program the chest's {@code size()} and
     * {@code list()}: the file as found leaves the seeds in the last slot off the count (2 of 27 slots, 67 items), and the same file with its one
     * line mended, {@code size - 1} to {@code size}, counts them (3 of 27, 75 items). That is the break and the mend the unit test runs on CC's VM,
     * here on CC's real one with a real peripheral, so the shipped file is known to be broken the way the player will find it and mendable by
     * the one edit the header points at.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "cc_real_stowage")
    public static void aRealComputerRunsStowageAsFoundAndMendedBesideARealChestAndOnlyTheMendedOneCountsTheLastSlot(GameTestHelper helper) {
        BlockPos foundAt = new BlockPos(431_000, 80, 0);
        BlockPos mendedAt = foundAt.south(6);
        TestAreas.inLoadedArea(helper, foundAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            stowageChest(level, foundAt.east());
            stowageChest(level, mendedAt.east());
            WritableMount found;
            WritableMount mended;
            try {
                // The mended computer's file is mended before the computer is on, so it can never run the file as found.
                WritableMount before = ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + STOWAGE_MENDED_COMPUTER, 1_000_000L);
                copyFoundScript(level, before, "void_reclaimer/ship/7/stowage.lua");
                String broken = "for slot = 1, size - 1 do";
                String text = read(before, "stowage.lua");
                helper.assertTrue(text.contains(broken), "the shipped file has no line for the test to mend");
                write(before, "stowage.lua", text.replace(broken, "for slot = 1, size do"));
                found = startComputerWith(helper, level, foundAt, STOWAGE_FOUND_COMPUTER, startup("stowage"), "void_reclaimer/ship/7/stowage.lua");
                mended = startComputerWith(helper, level, mendedAt, STOWAGE_MENDED_COMPUTER, startup("stowage"));
            } catch (IOException e) {
                helper.fail("setting up the computers: " + e);
                return;
            }
            helper.succeedWhen(() -> {
                pace();
                List<String> asFound = printed(helper, found);
                List<String> counted = printed(helper, mended);
                helper.assertTrue(asFound.size() == 3 && asFound.get(0).matches("\\w+: 2 of 27 slots in use, 67 items\\.")
                        && asFound.subList(1, 3).equals(List.of("  64 minecraft:stone", "  3 minecraft:diamond")),
                        "the file as found did not leave the seeds in the last slot off the count: " + asFound);
                helper.assertTrue(counted.size() == 4 && counted.get(0).matches("\\w+: 3 of 27 slots in use, 75 items\\.")
                        && counted.subList(1, 4).equals(List.of("  64 minecraft:stone", "  8 minecraft:wheat_seeds", "  3 minecraft:diamond")),
                        "the mended file did not count every slot: " + counted);
                for (BlockPos at : new BlockPos[] {foundAt, foundAt.east(), mendedAt, mendedAt.east()}) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
            });
        });
    }

    /** A real chest at {@code at} holding oak logs and diamonds in its first two slots and seeds in its last one, nothing else (the unit test's three stacks). */
    private static void worthChest(ServerLevel level, BlockPos at) {
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(at, Blocks.CHEST.defaultBlockState(), 3);
        ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(at);
        fill(level, at, new ItemStack(Items.OAK_LOG, 64), new ItemStack(Items.DIAMOND, 3));
        chest.setItem(chest.getContainerSize() - 1, new ItemStack(Items.WHEAT_SEEDS, 8));
    }

    /**
     * The found script {@code worth}, broken on purpose (ship log 3, "The Forest Trade"), run by two real computers, each beside a real chest holding the
     * same three stacks. CC's own {@code inventory} peripheral gives the program the chest's {@code list()}: the file as found prints every line of the
     * list, oak logs, diamonds and the seeds that are not on its price list, and then stops with CC's own error for calling a name nobody defined
     * ({@code pluarl}) where it should say what the stock is worth. The same file with the two letters put right says "Worth: 100 emeralds." That is the
     * break and the mend the unit test runs on CC's VM, here on CC's real one with a real peripheral, so the shipped file is known to be broken the way
     * the player will find it and mendable by the one edit the header points at.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "cc_real_worth")
    public static void aRealComputerRunsWorthAsFoundAndMendedBesideARealChestAndOnlyTheMendedOneSaysWhatItIsWorth(GameTestHelper helper) {
        BlockPos foundAt = new BlockPos(440_000, 80, 0);
        BlockPos mendedAt = foundAt.south(6);
        TestAreas.inLoadedArea(helper, foundAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            worthChest(level, foundAt.east());
            worthChest(level, mendedAt.east());
            WritableMount found;
            WritableMount mended;
            try {
                // The mended computer's file is mended before the computer is on, so it can never run the file as found.
                WritableMount before = ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + WORTH_MENDED_COMPUTER, 1_000_000L);
                copyFoundScript(level, before, "void_reclaimer/ship/3/worth.lua");
                String broken = "pluarl(total, \"emerald\")";
                String text = read(before, "worth.lua");
                helper.assertTrue(text.contains(broken), "the shipped file has no call for the test to mend");
                write(before, "worth.lua", text.replace(broken, "plural(total, \"emerald\")"));
                found = startComputerWith(helper, level, foundAt, WORTH_FOUND_COMPUTER, startup("worth"), "void_reclaimer/ship/3/worth.lua");
                mended = startComputerWith(helper, level, mendedAt, WORTH_MENDED_COMPUTER, startup("worth"));
            } catch (IOException e) {
                helper.fail("setting up the computers: " + e);
                return;
            }
            helper.succeedWhen(() -> {
                pace();
                List<String> asFound = printed(helper, found);
                List<String> said = printed(helper, mended);
                List<String> list = List.of("  64 minecraft:oak_log at 1 each: 64 emeralds", "  3 minecraft:diamond at 12 each: 36 emeralds", "  8 minecraft:wheat_seeds: not on the list");
                helper.assertTrue(asFound.size() >= 4 && asFound.subList(0, 3).equals(list)
                        && asFound.get(3).matches("/?worth\\.lua:\\d+: attempt to call global 'pluarl' \\(a nil value\\)")
                        && asFound.stream().noneMatch(line -> line.startsWith("Worth:")),
                        "the file as found did not print its list and stop with an error naming the misspelt global, before it said what the stock is worth: " + asFound);
                helper.assertTrue(said.equals(List.of(list.get(0), list.get(1), list.get(2), "Worth: 100 emeralds.")),
                        "the mended file did not say what the three stacks are worth: " + said);
                for (BlockPos at : new BlockPos[] {foundAt, foundAt.east(), mendedAt, mendedAt.east()}) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
            });
        });
    }

    /**
     * The found script {@code stoke}, broken on purpose (ship log 2, "The Furnaces"), run by two real computers beside a signal that comes and goes
     * (a redstone block put in place and taken away every fourth tick, from the computers' east). The file as found looks at the sides again and again
     * and never waits for anything, so CC stops it for going too long without yielding, as the header says it does: the real limit is seven seconds,
     * which the unit test's stand-in only imitates. The same file with one line added, a wait for the {@code redstone} event at the top of the loop,
     * counts the strokes and stops at the third ({@code stoke 3}), every stroke from the one side the signal is on. The mended computer's file is
     * mended before it is on. The test holds each tick to a twentieth of a second ({@link #paceRealTime}), because the limit is real time, and has a
     * batch of its own as the burn test does.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_stoke")
    public static void aRealComputerRunsStokeAsFoundAndMendedBesideASignalAndOnlyTheMendedOneCountsIt(GameTestHelper helper) {
        BlockPos foundAt = new BlockPos(438_000, 80, 0);
        BlockPos mendedAt = foundAt.south(6);
        TestAreas.inLoadedArea(helper, foundAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            WritableMount found;
            WritableMount mended;
            try {
                // The mended computer's file is mended before the computer is on, so it can never run the file as found.
                WritableMount before = ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + STOKE_MENDED_COMPUTER, 1_000_000L);
                copyFoundScript(level, before, "void_reclaimer/ship/2/stoke.lua");
                String loop = "while not limit or count < limit do\n";
                String text = read(before, "stoke.lua");
                helper.assertTrue(text.contains(loop), "the shipped file has no loop for the test to mend");
                write(before, "stoke.lua", text.replace(loop, loop + "  os.pullEvent(\"redstone\")\n"));
                found = startComputerWith(helper, level, foundAt, STOKE_FOUND_COMPUTER, startup("stoke"), "void_reclaimer/ship/2/stoke.lua");
                mended = startComputerWith(helper, level, mendedAt, STOKE_MENDED_COMPUTER, startup("stoke 3"));
            } catch (IOException e) {
                helper.fail("setting up the computers: " + e);
                return;
            }
            int[] ticks = {0};
            helper.succeedWhen(() -> {
                paceRealTime();
                // The signal: on for four ticks, off for four, beside both computers, for as long as the test waits.
                boolean on = (ticks[0]++ / 4) % 2 == 0;
                for (BlockPos computerAt : new BlockPos[] {foundAt, mendedAt}) {
                    level.setBlock(computerAt.east(), on ? Blocks.REDSTONE_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
                }
                List<String> asFound = printed(helper, found);
                List<String> counted = printed(helper, mended);
                // As found it counts what it sees, as the header says, and then CC stops it: the start line, any strokes numbered from 1, then
                // CC's own "Too long without yielding" (CC adds the file and line before it and a traceback after it).
                int stopped = -1;
                for (int i = 1; i < asFound.size() && stopped < 0; i++) {
                    if (asFound.get(i).contains("Too long without yielding")) {
                        stopped = i;
                    }
                }
                boolean tallied = stopped > 0 && asFound.get(0).equals("Stoke: counting strokes. Hold Ctrl+T to stop.");
                for (int i = 1; tallied && i < stopped; i++) {
                    tallied = asFound.get(i).matches("Stroke " + i + ", from the \\w+\\.");
                }
                helper.assertTrue(tallied, "the file as found was not stopped for going too long without yielding: " + asFound);
                helper.assertTrue(counted.size() == 5 && counted.get(0).equals("Stoke: counting 3 strokes. Hold Ctrl+T to stop.")
                        && counted.get(4).equals("Done: 3 strokes.")
                        && counted.get(1).matches("Stroke 1, from the \\w+\\.")
                        && counted.get(2).equals(counted.get(1).replace("Stroke 1", "Stroke 2"))
                        && counted.get(3).equals(counted.get(1).replace("Stroke 1", "Stroke 3")),
                        "the mended file did not count three strokes from one side and stop: " + counted);
                for (BlockPos computerAt : new BlockPos[] {foundAt, mendedAt}) {
                    level.setBlock(computerAt, Blocks.AIR.defaultBlockState(), 3);
                    level.setBlock(computerAt.east(), Blocks.AIR.defaultBlockState(), 3);
                }
            });
        });
    }

    /**
     * The found script {@code desk}, broken on purpose (ship log 7, "Manifest"), run by two real computers, each beside a real disk drive. A Data Core
     * with no kind (a disk with the README alone) is put into each drive and taken out again. The file as found waits for an event called
     * {@code disk_insert} for a disk going in, and CC's drive sends {@code disk}, so it says nothing of the disk going in and does say when it
     * comes out; the same file with that one name mended says what the disk is, the side it is in, its label and its one file, and then that it came
     * out. The mended computer's file is mended before it is on. Each computer writes a marker file when its drive is on its network ({@code up.txt}) and
     * when its window shows the disk in ({@code in.txt}), which the test waits for before it puts the disk in and takes it out, so no event comes before
     * the program is waiting; the test is held to a real-time pace ({@link #pace}) and has a batch of its own, as the other real computers' tests have.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_desk")
    public static void aRealComputerRunsDeskAsFoundAndMendedBesideARealDiskDriveAndOnlyTheMendedOneSaysTheDiskIn(GameTestHelper helper) {
        BlockPos foundAt = new BlockPos(439_000, 80, 0);
        BlockPos mendedAt = foundAt.south(6);
        TestAreas.inLoadedArea(helper, foundAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Block driveBlock = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("computercraft", "disk_drive"));
            helper.assertTrue(driveBlock != Blocks.AIR, "CC's Disk Drive block is not registered");
            for (BlockPos computerAt : new BlockPos[] {foundAt, mendedAt}) {
                level.setBlock(computerAt.east(), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(computerAt.east(), driveBlock.defaultBlockState(), 3);
            }
            // The program runs beside a second job that marks what the window shows: the drive is on the network, then the disk is said, then it is said out.
            String startup = wrapped("""
                    local function shows(text)
                      for y = 1, 40 do
                        if window.getLine(y):find(text, 1, true) then return true end
                      end
                      return false
                    end
                    local function mark(name) fs.open(name, "w").close() end
                    parallel.waitForAny(function() shell.run("desk") end, function()
                      repeat sleep(0.05) until peripheral.find("drive")
                      mark("up.txt")
                      local said = false
                      repeat
                        sleep(0.05)
                        if not said and shows("Disk in ") then
                          said = true
                          mark("in.txt")
                        end
                      until shows("Disk out of ")
                    end)""");
            WritableMount found;
            WritableMount mended;
            try {
                // The mended computer's file is mended before the computer is on, so it can never run the file as found.
                WritableMount before = ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + DESK_MENDED_COMPUTER, 1_000_000L);
                copyFoundScript(level, before, "void_reclaimer/ship/7/desk.lua");
                String text = read(before, "desk.lua");
                helper.assertTrue(text.contains("event == \"disk_insert\""), "the shipped file has no wrong name for the test to mend");
                write(before, "desk.lua", text.replace("event == \"disk_insert\"", "event == \"disk\""));
                // Markers of an earlier run are gone before either computer is on: the world keeps a computer's folder between runs.
                for (WritableMount folder : new WritableMount[] {before, ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + DESK_FOUND_COMPUTER, 1_000_000L)}) {
                    for (String marker : new String[] {"up.txt", "in.txt"}) {
                        if (folder.exists(marker)) {
                            folder.delete(marker);
                        }
                    }
                }
                found = startComputerWith(helper, level, foundAt, DESK_FOUND_COMPUTER, startup, "void_reclaimer/ship/7/desk.lua");
                mended = startComputerWith(helper, level, mendedAt, DESK_MENDED_COMPUTER, startup);
            } catch (IOException e) {
                helper.fail("setting up the computers: " + e);
                return;
            }
            int[] stage = {0};
            helper.succeedWhen(() -> {
                pace();
                if (stage[0] == 0) {
                    helper.assertTrue(marked(helper, found, "up.txt") && marked(helper, mended, "up.txt"), "a computer has not found its drive yet");
                    for (BlockPos computerAt : new BlockPos[] {foundAt, mendedAt}) {
                        ((net.minecraft.world.Container) level.getBlockEntity(computerAt.east())).setItem(0, new ItemStack(com.voidreclaimer.registry.ModItems.DATA_CORE.get()));
                    }
                    stage[0] = 1;
                }
                if (stage[0] == 1) {
                    // The mended computer says the disk in; the one as found never will, so the test waits on the mended one and takes the disk out then:
                    // the computers hear their events in order, so the one as found has had the disk going in before it has the disk coming out.
                    helper.assertTrue(marked(helper, mended, "in.txt"), "the mended computer has not said the disk in yet");
                    for (BlockPos computerAt : new BlockPos[] {foundAt, mendedAt}) {
                        ((net.minecraft.world.Container) level.getBlockEntity(computerAt.east())).setItem(0, ItemStack.EMPTY);
                    }
                    stage[0] = 2;
                }
                List<String> asFound = printed(helper, found);
                List<String> described = printed(helper, mended);
                helper.assertTrue(asFound.size() == 2 && asFound.get(0).equals("Desk: watching the drives. Hold Ctrl+T to stop.") && asFound.get(1).matches("Disk out of the \\w+ drive\\."),
                        "the file as found did not say only that the disk came out: " + asFound);
                helper.assertTrue(described.size() == 3 && described.get(0).equals("Desk: watching the drives. Hold Ctrl+T to stop.")
                        && described.get(1).matches("Disk in the \\w+ drive: \"[^\"]+\", 1 file\\.") && described.get(2).matches("Disk out of the \\w+ drive\\.")
                        && described.get(1).replaceFirst("^Disk in the (\\w+) drive.*$", "$1").equals(described.get(2).replaceFirst("^Disk out of the (\\w+) drive\\.$", "$1")),
                        "the mended file did not say the disk in, with its label and its one file, and then out of the same drive: " + described);
                for (BlockPos computerAt : new BlockPos[] {foundAt, mendedAt}) {
                    level.setBlock(computerAt, Blocks.AIR.defaultBlockState(), 3);
                    level.setBlock(computerAt.east(), Blocks.AIR.defaultBlockState(), 3);
                }
            });
        });
    }

    /**
     * The found script {@code weather-note}, broken on purpose (ship log 4, "The Rain"), run by two real computers, each beside a real Sky Sensor
     * under a calm sky. The file as found looks for a peripheral called {@code void_reclaimer:sky-sensor}, and CC's real peripheral type is
     * {@code void_reclaimer:sky_sensor}: it says no Sky Sensor is found with one standing against it, as the header says it does. The same file
     * with the one name mended finds the real sensor, asks it for the weather through CC's own call and says the sky is calm. That is the break and
     * the mend the unit test runs on CC's VM with a stand-in sensor, here with the real type name, so the shipped file is known to be broken the
     * way the player will find it, and to be mended by the one letter the header points at. The test has a batch of its own: it sets the level's
     * weather, which belongs to the level and to every test of a batch.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "cc_real_weather_note")
    public static void aRealComputerRunsWeatherNoteAsFoundAndMendedBesideARealSkySensorAndOnlyTheMendedOneFindsIt(GameTestHelper helper) {
        BlockPos foundAt = new BlockPos(432_000, 80, 0);
        BlockPos mendedAt = foundAt.south(6);
        TestAreas.inLoadedArea(helper, foundAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setData(ModAttachments.WEATHER, WeatherState.NONE);
            for (BlockPos computerAt : new BlockPos[] {foundAt, mendedAt}) {
                level.setBlock(computerAt.east(), ModBlocks.SKY_SENSOR.get().defaultBlockState(), 3);
            }
            WritableMount found;
            WritableMount mended;
            try {
                // The mended computer's file is mended before the computer is on, so it can never run the file as found.
                WritableMount before = ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + WEATHER_MENDED_COMPUTER, 1_000_000L);
                copyFoundScript(level, before, "void_reclaimer/ship/4/weather-note.lua");
                String broken = "peripheral.find(\"void_reclaimer:sky-sensor\")";
                String text = read(before, "weather-note.lua");
                helper.assertTrue(text.contains(broken), "the shipped file has no line for the test to mend");
                write(before, "weather-note.lua", text.replace(broken, "peripheral.find(\"void_reclaimer:sky_sensor\")"));
                found = startComputerWith(helper, level, foundAt, WEATHER_FOUND_COMPUTER, startup("weather-note"), "void_reclaimer/ship/4/weather-note.lua");
                mended = startComputerWith(helper, level, mendedAt, WEATHER_MENDED_COMPUTER, startup("weather-note"));
            } catch (IOException e) {
                helper.fail("setting up the computers: " + e);
                return;
            }
            helper.succeedWhen(() -> {
                pace();
                List<String> asFound = printed(helper, found);
                List<String> noted = printed(helper, mended);
                helper.assertTrue(asFound.equals(List.of("weather-note: no Sky Sensor found. Put this computer beside one, or on its wired network.")),
                        "the file as found did not say there is no Sky Sensor beside a real one: " + asFound);
                helper.assertTrue(noted.equals(List.of("Calm: nothing in the sky.")), "the mended file did not find the real sensor and say the sky is calm: " + noted);
                level.setData(ModAttachments.WEATHER, WeatherState.NONE);
                for (BlockPos computerAt : new BlockPos[] {foundAt, mendedAt}) {
                    level.setBlock(computerAt, Blocks.AIR.defaultBlockState(), 3);
                    level.setBlock(computerAt.east(), Blocks.AIR.defaultBlockState(), 3);
                }
            });
        });
    }

    /**
     * The found script {@code fuel-gauge}, broken on purpose (ship log 6, "Last Burn"), run by two real computers aboard a real vessel, each against
     * the same real Helm (a held deck at rest, no thruster aboard). The file as found reads the Helm's {@code getSupplies} as if it were a table:
     * it is a function, a Helm's functions are things you call, and the program stops with an error that names the supplies and the function.
     * The same file with its one line mended, {@code helm.getSupplies} to {@code helm.getSupplies()}, calls the real Helm through CC's own
     * conversion, reads its four keys ({@code fuel}, {@code fuelCapacity}, {@code energy} and {@code energyCapacity}) and says that nothing is
     * aboard to burn or to charge. That is the break and the mend the unit test runs on CC's VM with a stand-in Helm, here with the real Helm
     * and its real table, so the shipped file is known to be broken the way the player will find it and mended by the one pair of brackets.
     */
    @GameTest(template = "empty", timeoutTicks = 800, batch = "cc_real_fuel_gauge")
    public static void aRealComputerRunsFuelGaugeAsFoundAndMendedAgainstARealHelmAndOnlyTheMendedOneReadsTheTanks(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(433_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(),
                    (level, above) -> level.setBlock(above, ModBlocks.HELM.get().defaultBlockState(), 3));
            BlockPos helmAt = null;
            for (BlockPos block : Ships.blocksOf(space, deck.ship())) {
                if (space.getBlockEntity(block) instanceof HelmBlockEntity) {
                    helmAt = block.immutable();
                }
            }
            helper.assertTrue(helmAt != null, "no Helm aboard");
            BlockPos foundAt = helmAt.north();
            BlockPos mendedAt = helmAt.south();
            WritableMount found;
            WritableMount mended;
            try {
                // The mended computer's file is mended before the computer is on, so it can never run the file as found.
                WritableMount before = ComputerCraftAPI.createSaveDirMount(space.getServer(), "computer/" + FUEL_MENDED_COMPUTER, 1_000_000L);
                copyFoundScript(space, before, "void_reclaimer/ship/6/fuel-gauge.lua");
                String broken = "local supplies = helm.getSupplies\n";
                String text = read(before, "fuel-gauge.lua");
                helper.assertTrue(text.contains(broken), "the shipped file has no line for the test to mend");
                write(before, "fuel-gauge.lua", text.replace(broken, "local supplies = helm.getSupplies()\n"));
                found = startComputerWith(helper, space, foundAt, FUEL_FOUND_COMPUTER, startup("fuel-gauge"), "void_reclaimer/ship/6/fuel-gauge.lua");
                mended = startComputerWith(helper, space, mendedAt, FUEL_MENDED_COMPUTER, startup("fuel-gauge"));
            } catch (IOException e) {
                deck.remove(space);
                helper.fail("setting up the computers: " + e);
                return;
            }
            helper.succeedWhen(() -> {
                pace();
                List<String> asFound = printed(helper, found);
                List<String> read = printed(helper, mended);
                // CC prints the error, then the line of the program it came from.
                helper.assertTrue(!asFound.isEmpty() && asFound.get(0).matches("/fuel-gauge\\.lua:\\d+: attempt to index local 'supplies' \\(a function value\\)")
                        && asFound.stream().noneMatch(line -> line.startsWith("Fuel:") || line.startsWith("Energy:")),
                        "the file as found did not stop with an error naming the supplies and the function, before it said anything of the tanks: " + asFound);
                helper.assertTrue(read.equals(List.of("Fuel: none aboard.", "Energy: none aboard.")),
                        "the mended file did not read the real Helm's four keys and say nothing is aboard: " + read);
                deck.remove(space);
            });
        });
    }

    /** The test's own wrapper for {@code manifest}: it runs the program as it is and drops a file when the program says it is watching, so a test knows the first count is over. */
    private static final String MANIFEST_FLAGGED = """
            local say = print
            _G.print = function(...)
              say(...)
              if tostring((...)):find("Watching", 1, true) and not fs.exists("looked") then fs.open("looked", "w").close() end
            end
            shell.run("manifest", ...)
            """;

    /**
     * The found script {@code manifest} (the ship kind's last log, "Manifest", beside {@code rota}), run as shipped by a real computer beside a real
     * Charging Pad with a real helper drone in reach and two real chests. The program counts the drones through the real pad's {@code getDrones}
     * and CC's own conversion of its table: the count, and the drone's row with the start of its id, its battery, its status and "no job". Once it
     * says it is watching (a wrapper drops a file, so the change comes after the first count however long the boot takes) the test gives the drone a
     * ferry through the real pad's {@code setFerry}, and at its next look the program says the drone's job changed, from "no job" to "ferry". The
     * program is stopped by the computer once its window shows that line.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_manifest")
    public static void aRealComputerRunsManifestBesideARealChargingPadCountsARealDroneAndSaysWhenItsJobChanges(GameTestHelper helper) {
        BlockPos computerAt = new BlockPos(434_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, computerAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.getEntitiesOfClass(HelperDrone.class, new AABB(computerAt).inflate(60)).forEach(HelperDrone::discard);
            BlockPos padAt = computerAt.east();
            BlockPos from = padAt.east(3);
            BlockPos to = padAt.east(6);
            level.setBlock(padAt, ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3);
            helper.assertTrue(level.getBlockEntity(padAt) instanceof ChargingPadBlockEntity, "the Charging Pad has no block entity");
            ChargingPadBlockEntity pad = (ChargingPadBlockEntity) level.getBlockEntity(padAt);
            for (BlockPos at : new BlockPos[] {from, to}) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(at, Blocks.CHEST.defaultBlockState(), 3);
            }
            fill(level, from, new ItemStack(Items.STONE, 20));
            fill(level, to);
            HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(padAt.above(2)), HelperLinks.EMPTY, null);
            String id = drone.getUUID().toString();
            String start = id.substring(0, 8);
            WritableMount folder;
            try {
                WritableMount before = ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + MANIFEST_COMPUTER, 1_000_000L);
                if (before.exists("looked")) {
                    before.delete("looked");
                }
                write(before, "flagged.lua", MANIFEST_FLAGGED);
                // Stopped by what it has done, not by seconds: the ticks of the GameTest server run faster than the computer's own thread.
                folder = startComputerWith(helper, level, computerAt, MANIFEST_COMPUTER, startupUntil("flagged 1", "shows('Was ')"), "void_reclaimer/ship/7/manifest.lua");
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            ChargingPadPeripheral lua = new ChargingPadPeripheral();
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        pace();
                        try {
                            helper.assertTrue(folder.exists("looked"), "manifest has not counted the drones yet");
                        } catch (IOException e) {
                            helper.fail("reading the computer's folder: " + e);
                        }
                    })
                    .thenExecute(() -> {
                        try {
                            lua.setFerry(pad, id, from.getX(), from.getY(), from.getZ(), to.getX(), to.getY(), to.getZ());
                        } catch (dan200.computercraft.api.lua.LuaException e) {
                            helper.fail("setFerry: " + e.getMessage());
                        }
                    })
                    // The program is stopped once its window shows the change; then the computer writes what its window shows.
                    .thenWaitUntil(() -> {
                        pace();
                        List<String> lines = printed(helper, folder);
                        helper.assertTrue(lines.size() == 4 && lines.get(0).equals("Manifest: 1 drone in reach.") && lines.get(2).equals("Watching. Hold Ctrl+T to stop.")
                                && lines.get(3).matches(start + ": \\w+, ferry\\. Was \\w+, no job\\."),
                                "manifest printed " + lines + ": the count, the drone with no job, and the change to a ferry");
                        // The drone's battery as the program says it (a charge may have moved a point or two since).
                        java.util.regex.Matcher row = java.util.regex.Pattern.compile(start + " +(\\d+)% +\\w+ +no job").matcher(lines.get(1));
                        helper.assertTrue(row.matches() && Math.abs(Integer.parseInt(row.group(1)) - Math.round(drone.battery() * 100)) <= 5,
                                "the drone's row is not its id, its battery (" + Math.round(drone.battery() * 100) + "%), its status and no job: " + lines.get(1));
                    })
                    .thenExecute(() -> {
                        drone.discard();
                        for (BlockPos at : new BlockPos[] {computerAt, padAt, from, to}) {
                            level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        }
                    })
                    .thenSucceed();
        });
    }

    /** A number as {@code square} writes it, with a comma between thousands. */
    private static String grouped(int n) {
        return String.format(java.util.Locale.ROOT, "%,d", n);
    }

    /**
     * The found script {@code square} (ship log 5, "The Lots"), run as shipped by a real computer with all four of its real neighbours around it: a
     * Hull Battery (CC's {@code energy_storage}), a Charging Pad with a real helper drone in reach, a Sky Sensor, and a Holo Projector that takes the
     * board. The program's stand-ins in the unit tests say a store gives {@code getEnergy}, the pad's drones have a {@code status} of {@code "working"} and
     * the sky's table has {@code state}, {@code id} and {@code secondsLeft}; here each comes from the real block through CC's own call. The store is a
     * battery because it holds a number still: a Relay spends its charge as it burns and a Heater superheats on 40 FE a tick. The pad is an energy store too
     * (it charges its drones), so the board adds its capacity to the battery's. The test reads the board off the real projector and changes one thing at a
     * time: the battery's charge, then a ferry for the drone (a drone at work), then a storm on the level. Each must come to the board in its own line, and nothing else on it may move. The program is stopped by a file the test
     * drops into the computer's folder once the last change has shown, not by seconds. The test has a batch of its own: it sets the level's weather.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_square")
    public static void aRealComputerRunsSquareBesideARealBatteryPadAndSkySensorAndWritesTheBoardOnARealProjectorAgainWhenEachOneChanges(GameTestHelper helper) {
        BlockPos computerAt = new BlockPos(435_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, computerAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.getEntitiesOfClass(HelperDrone.class, new AABB(computerAt).inflate(60)).forEach(HelperDrone::discard);
            level.setData(ModAttachments.WEATHER, WeatherState.NONE);
            BlockPos batteryAt = computerAt.east();
            BlockPos padAt = computerAt.north();
            BlockPos skyAt = computerAt.west();
            BlockPos projectorAt = computerAt.south();
            BlockPos from = padAt.north(3);
            BlockPos to = padAt.north(6);
            level.setBlock(batteryAt, ModBlocks.HULL_BATTERY.get().defaultBlockState(), 3);
            level.setBlock(padAt, ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3);
            level.setBlock(skyAt, ModBlocks.SKY_SENSOR.get().defaultBlockState(), 3);
            HoloProjectorBlockEntity projector = HoloGameTests.place(level, projectorAt);
            helper.assertTrue(level.getBlockEntity(batteryAt) instanceof HullBatteryBlockEntity, "the Hull Battery has no block entity");
            helper.assertTrue(level.getBlockEntity(padAt) instanceof ChargingPadBlockEntity, "the Charging Pad has no block entity");
            HullBatteryBlockEntity battery = (HullBatteryBlockEntity) level.getBlockEntity(batteryAt);
            ChargingPadBlockEntity pad = (ChargingPadBlockEntity) level.getBlockEntity(padAt);
            for (BlockPos at : new BlockPos[] {from, to}) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(at, Blocks.CHEST.defaultBlockState(), 3);
            }
            // A full chest to take from, so the drone has work for longer than the board is read: 27 stacks of their own. (One stack object in all
            // 27 slots, as `Arrays.fill` made, empties every slot when the drone takes from one: the work was over in 20 ticks, the drone sat at
            // "waiting" with a one-tick "working" every 41, and the board caught a working drone only when a write fell on one: the CI's full run
            // of 2026-11-26 never did, in 900 ticks.)
            ItemStack[] stone = new ItemStack[27];
            for (int slot = 0; slot < stone.length; slot++) {
                stone[slot] = new ItemStack(Items.STONE, 64);
            }
            fill(level, from, stone);
            fill(level, to);
            HelperDrone drone = HelperDrone.spawn(level, Vec3.atCenterOf(padAt.above(2)), HelperLinks.EMPTY, null);
            String id = drone.getUUID().toString();
            // The pad is an energy store too (it charges its drones), so CC lists it beside the battery and the board adds the two.
            String capacity = grouped(battery.energyCapacity() + pad.energyCapacity());
            List<String> first = List.of("THE SQUARE", "Power  0 of " + capacity + " FE", "Drones 1 in reach, 0 working", "Sky    calm");
            WritableMount folder;
            try {
                WritableMount before = ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + SQUARE_COMPUTER, 1_000_000L);
                if (before.exists("stop")) {
                    before.delete("stop");
                }
                folder = startComputerWith(helper, level, computerAt, SQUARE_COMPUTER, startupUntil("square 1", "fs.exists('stop')"), "void_reclaimer/ship/5/square.lua");
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            ChargingPadPeripheral lua = new ChargingPadPeripheral();
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        pace();
                        List<String> board = projector.display().texts();
                        helper.assertTrue(board.equals(first), "the first board is " + board + ", not " + first);
                    })
                    .thenExecute(() -> battery.changeStored(1_234))
                    .thenWaitUntil(() -> {
                        pace();
                        List<String> board = projector.display().texts();
                        helper.assertTrue(board.equals(List.of("THE SQUARE", "Power  1,234 of " + capacity + " FE", first.get(2), first.get(3))),
                                "the battery's charge is not the only line that changed on the board: " + board);
                    })
                    .thenExecute(() -> {
                        try {
                            lua.setFerry(pad, id, from.getX(), from.getY(), from.getZ(), to.getX(), to.getY(), to.getZ());
                        } catch (dan200.computercraft.api.lua.LuaException e) {
                            helper.fail("setFerry: " + e.getMessage());
                        }
                    })
                    .thenWaitUntil(() -> {
                        pace();
                        List<String> board = projector.display().texts();
                        boolean atWork = board.equals(List.of("THE SQUARE", "Power  1,234 of " + capacity + " FE", "Drones 1 in reach, 1 working", first.get(3)));
                        // Once the CI's full run timed out here with "0 working" and the same test passed alone (2026-11-26, 9e8569328), with nothing to say
                        // what the drone was doing: its own table from the pad (status, job, battery, what it carries) is in the message now.
                        helper.assertTrue(atWork, "a drone at work is not the only line that changed on the board: " + board
                                + (atWork ? "" : "; the pad's drones read " + lua.getDrones(pad)));
                        helper.assertFalse(((ChestBlockEntity) level.getBlockEntity(from)).isEmpty(),
                                "the drone was seen at work with its source chest already empty: nothing is left for it to ferry, and the board caught a one-tick flicker");
                    })
                    .thenExecute(() -> level.setData(ModAttachments.WEATHER, new WeatherState(Optional.of(STORM), 0, 110, 0.5f, -1)))
                    .thenWaitUntil(() -> {
                        pace();
                        List<String> board = projector.display().texts();
                        helper.assertTrue(board.size() == 4 && board.get(3).equals("Sky    test storm active, 1 minute left") && board.get(0).equals("THE SQUARE")
                                && board.get(1).equals("Power  1,234 of " + capacity + " FE") && board.get(2).startsWith("Drones 1 in reach, "),
                                "a storm is not the only line that changed on the board: " + board);
                    })
                    .thenExecute(() -> {
                        try {
                            write(folder, "stop", "");
                        } catch (IOException e) {
                            helper.fail("writing the stop file: " + e);
                        }
                    })
                    .thenWaitUntil(() -> {
                        pace();
                        List<String> lines = printed(helper, folder);
                        helper.assertTrue(lines.equals(List.of("Writing the board every 1 second. Hold Ctrl+T to stop.")), "square printed " + lines);
                    })
                    .thenExecute(() -> {
                        drone.discard();
                        level.setData(ModAttachments.WEATHER, WeatherState.NONE);
                        for (BlockPos at : new BlockPos[] {computerAt, batteryAt, padAt, skyAt, projectorAt, from, to}) {
                            level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        }
                    })
                    .thenSucceed();
        });
    }

    /** A computer's folder with its file {@code name} gone: a flag from the last run must not stand for this one. */
    private static void forgetFlag(WritableMount folder, String name) throws IOException {
        if (folder.exists(name)) {
            folder.delete(name);
        }
    }

    /** Takes a {@code dispatch} test's rig away: its flights, crates, contents and blocks. */
    private static void clearDispatch(ServerLevel level, BlockPos computerAt) {
        BlockPos gunAt = computerAt.west();
        BlockPos catcherAt = computerAt.east();
        RailgunFlights.of(level).stream().filter(flight -> flight.link().catcher().pos().equals(catcherAt)).toList()
                .forEach(flight -> RailgunFlights.forget(level, flight.id()));
        level.getEntitiesOfClass(CargoCrate.class, new AABB(computerAt).inflate(16)).forEach(CargoCrate::discard);
        for (BlockPos at : new BlockPos[] {gunAt, catcherAt, computerAt}) {
            if (level.getBlockEntity(at) instanceof net.minecraft.world.Clearable holds) {
                holds.clearContent();
            }
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        }
    }

    /**
     * The found script {@code dispatch} (ship log 7, "Manifest"'s other half), run as shipped by a real computer with a real Cargo Railgun on its west
     * and a real Railgun Catcher on its east, a block apart from each other. The program tells a gun from a Catcher by {@code fire} on the real
     * peripheral, asks the gun {@code canFire} and fires it, and hears the Catcher through the real {@code vr_railgun_arrived} that {@code listen()}
     * asked for. The gun holds iron and has no energy: the program says so once however often it asks (its window shows the line for a hundred
     * ticks first, then a file tells the test), the test gives the gun its energy, and the program fires, hears that the Catcher caught the crate,
     * counts it, and then says the hold is empty. The Catcher ends holding the iron, the gun nothing and less energy by one shot. The test has a
     * batch of its own: its program runs for seconds.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_dispatch")
    public static void aRealComputerRunsDispatchBesideARealRailgunAndCatcherSaysOnceWhenTheGunHasNoEnergyThenFiresAndHearsItCaught(GameTestHelper helper) {
        BlockPos computerAt = new BlockPos(436_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, computerAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clearDispatch(level, computerAt);
            BlockPos catcherAt = computerAt.east();
            CargoRailgunBlockEntity gun = placeRailgun(level, computerAt.west());
            RailgunCatcherBlockEntity catcher = placeCatcher(level, catcherAt);
            gun.setTarget(new SensorLink(GlobalPos.of(level.dimension(), catcherAt), Vec3.atCenterOf(catcherAt)), null);
            catcher.energy().receiveEnergy(Integer.MAX_VALUE, false);
            gun.crate().setItem(0, new ItemStack(Items.IRON_INGOT, 40));
            helper.assertTrue("no_energy".equals(gun.blocked()), "the gun is not short of energy only: " + gun.blocked());
            String stop = "(function() if heldFor(100, shows('it has no energy')) and not fs.exists('asked') then fs.open('asked', 'w').close() end"
                    + " return shows('its hold is empty') end)()";
            WritableMount folder;
            try {
                forgetFlag(ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + DISPATCH_COMPUTER, 1_000_000L), "asked");
                folder = startComputerWith(helper, level, computerAt, DISPATCH_COMPUTER, startupUntil("dispatch 1", stop), "void_reclaimer/ship/7/dispatch.lua");
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            int[] charged = {0};
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        pace();
                        try {
                            helper.assertTrue(folder.exists("asked"), "dispatch has not shown the gun's want of energy for long enough yet"
                                    + (folder.exists("out.txt") ? ": the program ended and the window held " + read(folder, "out.txt").replace("\n", " | ") : ""));
                        } catch (IOException e) {
                            helper.fail("reading the computer's folder: " + e);
                        }
                    })
                    .thenExecute(() -> {
                        gun.energy().receiveEnergy(Integer.MAX_VALUE, false);
                        charged[0] = gun.storedEnergy();
                    })
                    .thenWaitUntil(() -> {
                        pace();
                        List<String> lines = printed(helper, folder);
                        helper.assertTrue(lines.size() == 5 && lines.get(0).equals("Dispatching from 1 gun to 1 catcher. Hold Ctrl+T to stop.")
                                && lines.get(1).equals("right waits: it has no energy.")
                                && lines.get(2).equals("right fired at %d, %d, %d.".formatted(catcherAt.getX(), catcherAt.getY(), catcherAt.getZ()))
                                && lines.get(3).equals("left caught it. 1 sent, 1 caught.") && lines.get(4).equals("right waits: its hold is empty."),
                                "dispatch printed " + lines + ": the want of energy once, the shot, the catch and the empty hold");
                    })
                    .thenExecute(() -> {
                        int held = catcher.load();
                        int loaded = gun.load();
                        int spent = charged[0] - gun.storedEnergy();
                        clearDispatch(level, computerAt);
                        helper.assertTrue(held == 1, "the Catcher holds " + held + " stacks, not the one crate");
                        helper.assertTrue(loaded == 0, "the gun still holds " + loaded + " stacks");
                        helper.assertTrue(spent == Config.RAILGUN_SHOT_FE.get(), "the shot cost " + spent + " FE, not " + Config.RAILGUN_SHOT_FE.get());
                    })
                    .thenSucceed();
        });
    }

    /**
     * {@code dispatch} when a crate does not arrive: the same rig with a charged gun, and the crate slowed (two blocks a second, so its two blocks
     * take twenty ticks) so the test can knock it off course on the way ({@code RailgunFlights.knock}, what a storm does). The program must say the
     * crate came down beside the Catcher, count one sent and none caught, and ask on (the hold is empty). The speed is a config value, so the test has
     * a batch of its own and puts it back, in an {@code @AfterBatch} too.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_dispatch_knock")
    public static void aRealComputerRunsDispatchBesideARealRailgunAndCatcherAndSaysWhenTheCrateIsKnockedOffCourse(GameTestHelper helper) {
        BlockPos computerAt = new BlockPos(437_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, computerAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clearDispatch(level, computerAt);
            BlockPos catcherAt = computerAt.east();
            CargoRailgunBlockEntity gun = placeRailgun(level, computerAt.west());
            RailgunCatcherBlockEntity catcher = placeCatcher(level, catcherAt);
            gun.setTarget(new SensorLink(GlobalPos.of(level.dimension(), catcherAt), Vec3.atCenterOf(catcherAt)), null);
            gun.energy().receiveEnergy(Integer.MAX_VALUE, false);
            catcher.energy().receiveEnergy(Integer.MAX_VALUE, false);
            gun.crate().setItem(0, new ItemStack(Items.IRON_INGOT, 40));
            Config.RAILGUN_SPEED.set(2.0);
            WritableMount folder;
            try {
                folder = startComputerWith(helper, level, computerAt, DISPATCH_KNOCK_COMPUTER, startupUntil("dispatch 1", "shows('its hold is empty')"), "void_reclaimer/ship/7/dispatch.lua");
            } catch (IOException e) {
                Config.RAILGUN_SPEED.set(Config.RAILGUN_SPEED.getDefault());
                helper.fail("setting up the computer: " + e);
                return;
            }
            UUID[] crate = new UUID[1];
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        pace();
                        var flight = RailgunFlights.of(level).stream().filter(each -> each.link().catcher().pos().equals(catcherAt)).findFirst();
                        helper.assertTrue(flight.isPresent(), "dispatch has not fired yet");
                        crate[0] = flight.get().id();
                    })
                    .thenExecute(() -> RailgunFlights.knock(level, crate[0]))
                    .thenWaitUntil(() -> {
                        pace();
                        List<String> lines = printed(helper, folder);
                        helper.assertTrue(lines.size() == 4 && lines.get(0).equals("Dispatching from 1 gun to 1 catcher. Hold Ctrl+T to stop.")
                                && lines.get(1).equals("right fired at %d, %d, %d.".formatted(catcherAt.getX(), catcherAt.getY(), catcherAt.getZ()))
                                && lines.get(2).equals("It came down beside left, or was knocked off course. 1 sent, 0 caught.")
                                && lines.get(3).equals("right waits: its hold is empty."),
                                "dispatch printed " + lines + ": the shot, the crate coming down beside the Catcher, and the empty hold");
                    })
                    .thenExecute(() -> {
                        int held = catcher.load();
                        boolean drifting = level.getEntity(crate[0]) instanceof CargoCrate;
                        Config.RAILGUN_SPEED.set(Config.RAILGUN_SPEED.getDefault());
                        clearDispatch(level, computerAt);
                        helper.assertTrue(held == 0, "the Catcher holds " + held + " stacks of a crate knocked off course");
                        helper.assertTrue(drifting, "no crate drifts from where it was hit");
                    })
                    .thenSucceed();
        });
    }

    /** The crates' speed put back to the config's default, which {@link #aRealComputerRunsDispatchBesideARealRailgunAndCatcherAndSaysWhenTheCrateIsKnockedOffCourse} slows. */
    @net.minecraft.gametest.framework.AfterBatch(batch = "cc_real_dispatch_knock")
    public static void afterDispatchKnock(ServerLevel level) {
        Config.RAILGUN_SPEED.set(Config.RAILGUN_SPEED.getDefault());
    }

    private static CargoRailgunBlockEntity placeRailgun(ServerLevel level, BlockPos at) {
        level.setBlock(at, ModBlocks.CARGO_RAILGUN.get().defaultBlockState(), 3);
        return (CargoRailgunBlockEntity) level.getBlockEntity(at);
    }

    private static RailgunCatcherBlockEntity placeCatcher(ServerLevel level, BlockPos at) {
        level.setBlock(at, ModBlocks.RAILGUN_CATCHER.get().defaultBlockState(), 3);
        return (RailgunCatcherBlockEntity) level.getBlockEntity(at);
    }

    private static final int SHORT_FOUND_COMPUTER = 5_226_096;
    private static final int SHORT_MENDED_COMPUTER = 5_226_097;
    private static final int SHARE_FOUND_COMPUTER = 5_226_098;
    private static final int SHARE_MENDED_COMPUTER = 5_226_099;
    private static final int STOCK_FOUND_COMPUTER = 5_226_100;
    private static final int STOCK_MENDED_COMPUTER = 5_226_101;

    /** A real chest at {@code at} holding logs, iron and diamonds in its first three slots and seeds in its last one, nothing else (the unit test's four stacks). */
    private static void shortChest(ServerLevel level, BlockPos at) {
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(at, Blocks.CHEST.defaultBlockState(), 3);
        ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(at);
        fill(level, at, new ItemStack(Items.OAK_LOG, 64), new ItemStack(Items.IRON_INGOT, 12), new ItemStack(Items.DIAMOND, 3));
        chest.setItem(chest.getContainerSize() - 1, new ItemStack(Items.WHEAT_SEEDS, 8));
    }

    /**
     * The found script {@code short}, broken on purpose (ship log 1, "The Count"), run by two real computers, each beside a real chest holding the same
     * four stacks and each told {@code short 50}. A program's arguments are text, and the file as found checks that the number is digits and then keeps
     * the digits as text: it prints its first line and stops at the first comparison of a count with it, with CC's own error ("attempt to compare number
     * with string") and none of the list. The same file with the one name wrapped in {@code tonumber} lists the three kinds there are fewer than fifty of,
     * the fewest first. That is the break and the mend the unit test runs on CC's VM, here on CC's real one with a real peripheral and real arguments, so
     * the shipped file is known to be broken the way the player will find it and mendable by the one edit the header points at.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "cc_real_short")
    public static void aRealComputerRunsShortAsFoundAndMendedBesideARealChestAndOnlyTheMendedOneListsWhatIsShort(GameTestHelper helper) {
        BlockPos foundAt = new BlockPos(443_000, 80, 0);
        BlockPos mendedAt = foundAt.south(6);
        TestAreas.inLoadedArea(helper, foundAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            shortChest(level, foundAt.east());
            shortChest(level, mendedAt.east());
            WritableMount found;
            WritableMount mended;
            try {
                // The mended computer's file is mended before the computer is on, so it can never run the file as found.
                WritableMount before = ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + SHORT_MENDED_COMPUTER, 1_000_000L);
                copyFoundScript(level, before, "void_reclaimer/ship/1/short.lua");
                String broken = "  limit = (...)\n";
                String text = read(before, "short.lua");
                helper.assertTrue(text.contains(broken), "the shipped file has no line for the test to mend");
                write(before, "short.lua", text.replace(broken, "  limit = tonumber((...))\n"));
                found = startComputerWith(helper, level, foundAt, SHORT_FOUND_COMPUTER, startup("short 50"), "void_reclaimer/ship/1/short.lua");
                mended = startComputerWith(helper, level, mendedAt, SHORT_MENDED_COMPUTER, startup("short 50"));
            } catch (IOException e) {
                helper.fail("setting up the computers: " + e);
                return;
            }
            helper.succeedWhen(() -> {
                pace();
                List<String> asFound = printed(helper, found);
                List<String> said = printed(helper, mended);
                helper.assertTrue(asFound.size() >= 2 && asFound.get(0).equals("Short of 50:")
                        && asFound.get(1).matches("/?short\\.lua:\\d+: attempt to compare number with string")
                        && asFound.stream().noneMatch(line -> line.startsWith("  ") || line.contains("kinds short")),
                        "the file as found did not say what it counts short of and stop with an error that compares a number with a string, before it listed anything: " + asFound);
                helper.assertTrue(said.equals(List.of("Short of 50:", "  3 minecraft:diamond, 47 short", "  8 minecraft:wheat_seeds, 42 short",
                        "  12 minecraft:iron_ingot, 38 short", "3 kinds short of 50.")),
                        "the mended file did not list the three kinds there are fewer than fifty of, the fewest first: " + said);
                for (BlockPos at : new BlockPos[] {foundAt, foundAt.east(), mendedAt, mendedAt.east()}) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
            });
        });
    }

    /**
     * The found script {@code share}, broken on purpose (ship log 5, "The Lots"), run by two real computers, each beside a real chest holding the
     * same four stacks as {@code short}'s and each told {@code share 5}. The file as found adds what is over to a total on a line that says
     * {@code local} again, inside the loop, so the total its last line reads is never added to: it lists every kind right and ends "Nothing left
     * over." under lines that say twelve are. The same file with that one word taken out ends "12 items left over." That is the break and the mend
     * the unit test runs on CC's VM, here on CC's real one with a real peripheral and real arguments.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "cc_real_share")
    public static void aRealComputerRunsShareAsFoundAndMendedBesideARealChestAndOnlyTheMendedOneAddsUpWhatIsOver(GameTestHelper helper) {
        BlockPos foundAt = new BlockPos(449_000, 80, 0);
        BlockPos mendedAt = foundAt.south(6);
        TestAreas.inLoadedArea(helper, foundAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            shortChest(level, foundAt.east());
            shortChest(level, mendedAt.east());
            WritableMount found;
            WritableMount mended;
            try {
                // The mended computer's file is mended before the computer is on, so it can never run the file as found.
                WritableMount before = ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + SHARE_MENDED_COMPUTER, 1_000_000L);
                copyFoundScript(level, before, "void_reclaimer/ship/5/share.lua");
                String broken = "  local over = over + left\n";
                String text = read(before, "share.lua");
                helper.assertTrue(text.contains(broken), "the shipped file has no line for the test to mend");
                write(before, "share.lua", text.replace(broken, "  over = over + left\n"));
                found = startComputerWith(helper, level, foundAt, SHARE_FOUND_COMPUTER, startup("share 5"), "void_reclaimer/ship/5/share.lua");
                mended = startComputerWith(helper, level, mendedAt, SHARE_MENDED_COMPUTER, startup("share 5"));
            } catch (IOException e) {
                helper.fail("setting up the computers: " + e);
                return;
            }
            List<String> lines = List.of("Split 5 ways:", "  minecraft:diamond: 0 each, 3 over", "  minecraft:iron_ingot: 2 each, 2 over",
                    "  minecraft:oak_log: 12 each, 4 over", "  minecraft:wheat_seeds: 1 each, 3 over");
            helper.succeedWhen(() -> {
                pace();
                List<String> asFound = printed(helper, found);
                List<String> said = printed(helper, mended);
                List<String> foundWants = new java.util.ArrayList<>(lines);
                foundWants.add("Nothing left over.");
                List<String> mendedWants = new java.util.ArrayList<>(lines);
                mendedWants.add("12 items left over.");
                helper.assertTrue(asFound.equals(foundWants),
                        "the file as found did not list every kind right and then say nothing is left over: " + asFound);
                helper.assertTrue(said.equals(mendedWants), "the mended file did not add up the twelve items that are over: " + said);
                for (BlockPos at : new BlockPos[] {foundAt, foundAt.east(), mendedAt, mendedAt.east()}) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
            });
        });
    }

    /** A real chest at {@code at} holding logs and iron in its first two slots, nothing in the third, diamonds in the fourth and seeds in the last (the unit test's chest). */
    private static void stockChest(ServerLevel level, BlockPos at) {
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(at, Blocks.CHEST.defaultBlockState(), 3);
        ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(at);
        chest.setItem(0, new ItemStack(Items.OAK_LOG, 64));
        chest.setItem(1, new ItemStack(Items.IRON_INGOT, 12));
        chest.setItem(3, new ItemStack(Items.DIAMOND, 3));
        chest.setItem(chest.getContainerSize() - 1, new ItemStack(Items.WHEAT_SEEDS, 8));
    }

    /**
     * The found script {@code stock}, broken on purpose (mind log 2, "Handover"), run by two real computers, each beside a real chest with an empty
     * slot between its first two stacks and its last two. The file as found walks what a chest's {@code list()} gives with {@code ipairs}, which stops
     * at the first empty slot, so it counts the logs and the iron and never the diamonds or the seeds: "In all: 76 items in 2 stacks." The same file
     * with {@code ipairs} made {@code pairs} counts all four: "In all: 87 items in 4 stacks." That is the break and the mend the unit test runs on CC's
     * VM with a stand-in store, here on CC's real one, so the real {@code list()} is known to have the hole the whole break rests on.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "cc_real_stock")
    public static void aRealComputerRunsStockAsFoundAndMendedBesideARealChestWithAGapAndOnlyTheMendedOneCountsPastIt(GameTestHelper helper) {
        BlockPos foundAt = new BlockPos(450_000, 80, 0);
        BlockPos mendedAt = foundAt.south(6);
        TestAreas.inLoadedArea(helper, foundAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            stockChest(level, foundAt.east());
            stockChest(level, mendedAt.east());
            WritableMount found;
            WritableMount mended;
            try {
                // The mended computer's file is mended before the computer is on, so it can never run the file as found.
                WritableMount before = ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + STOCK_MENDED_COMPUTER, 1_000_000L);
                copyFoundScript(level, before, "void_reclaimer/mind/2/stock.lua");
                String broken = "  for _, stack in ipairs(store.list()) do\n";
                String text = read(before, "stock.lua");
                helper.assertTrue(text.contains(broken), "the shipped file has no line for the test to mend");
                write(before, "stock.lua", text.replace(broken, "  for _, stack in pairs(store.list()) do\n"));
                found = startComputerWith(helper, level, foundAt, STOCK_FOUND_COMPUTER, startup("stock"), "void_reclaimer/mind/2/stock.lua");
                mended = startComputerWith(helper, level, mendedAt, STOCK_MENDED_COMPUTER, startup("stock"));
            } catch (IOException e) {
                helper.fail("setting up the computers: " + e);
                return;
            }
            List<String> foundWants = List.of("1 store, 2 of 27 slots full.", "  12 minecraft:iron_ingot in 1 stack", "  64 minecraft:oak_log in 1 stack",
                    "In all: 76 items in 2 stacks.");
            List<String> mendedWants = List.of("1 store, 4 of 27 slots full.", "  3 minecraft:diamond in 1 stack", "  12 minecraft:iron_ingot in 1 stack",
                    "  64 minecraft:oak_log in 1 stack", "  8 minecraft:wheat_seeds in 1 stack", "In all: 87 items in 4 stacks.");
            helper.succeedWhen(() -> {
                pace();
                List<String> asFound = printed(helper, found);
                List<String> said = printed(helper, mended);
                helper.assertTrue(asFound.equals(foundWants), "the file as found did not stop counting at the chest's empty slot: " + asFound);
                helper.assertTrue(said.equals(mendedWants), "the mended file did not count the stacks after the chest's empty slot: " + said);
                for (BlockPos at : new BlockPos[] {foundAt, foundAt.east(), mendedAt, mendedAt.east()}) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
            });
        });
    }
}
