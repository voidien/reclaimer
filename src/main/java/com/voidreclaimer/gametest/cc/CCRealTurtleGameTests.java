package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.asteroid.AsteroidTugBlockEntity;
import com.voidreclaimer.asteroid.TowedRocks;
import com.voidreclaimer.gametest.world.AsteroidTugGameTests;
import com.voidreclaimer.gametest.ships.ShipSpeedLimitGameTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.machine.CloudSiphonBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.StationAssembly;
import dan200.computercraft.api.ComputerCraftAPI;
import dan200.computercraft.api.filesystem.WritableMount;
import dan200.computercraft.api.turtle.ITurtleAccess;
import dan200.computercraft.api.turtle.ITurtleUpgrade;
import dan200.computercraft.api.turtle.TurtleSide;
import dan200.computercraft.api.upgrades.UpgradeData;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.io.IOException;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * CC track, item 13: the {@code mine} program on a real turtle. {@code MineProgramTest} runs the program on CC's Lua VM in a stand-in world, and
 * {@code ShippedProgramsTest} checks what it may call; this runs it on CC's own Turtle block, with our Ore Prospector on its left and our
 * Mechanical Drill on its right, in asteroid rock and ore, where only the real {@code turtle.dig()}, {@code turtle.inspect()}, {@code turtle.forward()}
 * and the real prospector's marks can say whether what the program counts is what happens. Started as {@code CCRealComputerGameTests} starts a
 * computer: a {@code startup.lua} in the turtle's folder in the save, and the block entity loaded with {@code ComputerId} and {@code On}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCRealTurtleGameTests {
    private static final int TOLD_TURTLE = 5_227_000;
    private static final int UNTOLD_TURTLE = 5_227_001;
    /** Plenty for either run: a few scans (10 each by default), a dozen steps and two digs. */
    private static final int FUEL = 300;

    private CCRealTurtleGameTests() {}

    private static ITurtleAccess access(BlockEntity entity) throws ReflectiveOperationException {
        return (ITurtleAccess) entity.getClass().getMethod("getAccess").invoke(entity);
    }

    private static Holder.Reference<ITurtleUpgrade> upgrade(ServerLevel level, ResourceLocation id) {
        return level.registryAccess().registryOrThrow(ITurtleUpgrade.REGISTRY).getHolder(id).orElse(null);
    }

    private static Block turtleBlock() {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("computercraft", "turtle_normal"));
    }

    /**
     * A turtle at {@code at}, facing {@code facing}, with the prospector on its left, the drill on its right and fuel, running {@code command}
     * as its startup program. Returns the computer's folder, where its output lands.
     */
    private static WritableMount start(GameTestHelper helper, ServerLevel level, BlockPos at, Direction facing, int id, String command) throws IOException, ReflectiveOperationException {
        return startWith(helper, level, at, facing, id, CCRealComputerGameTests.startup(command), true);
    }

    /**
     * The same, with {@code startup} as the turtle's {@code startup.lua} ({@link CCRealComputerGameTests#startupUntil} for a program that never
     * ends, for one), with the prospector and the drill only if {@code tools} (a plain turtle otherwise), and with the found scripts at
     * {@code foundScripts} (paths under {@code found_scripts/}) copied into its folder.
     */
    private static WritableMount startWith(GameTestHelper helper, ServerLevel level, BlockPos at, Direction facing, int id, String startup, boolean tools, String... foundScripts)
            throws IOException, ReflectiveOperationException {
        return startWithFuel(helper, level, at, facing, id, startup, tools, FUEL, foundScripts);
    }

    /** The same with {@code fuel} in the turtle, for a program that decides by how much it has left. */
    private static WritableMount startWithFuel(GameTestHelper helper, ServerLevel level, BlockPos at, Direction facing, int id, String startup, boolean tools, int fuel,
            String... foundScripts) throws IOException, ReflectiveOperationException {
        WritableMount folder = ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + id, 1_000_000L);
        CCRealComputerGameTests.forgetWhole(folder, "out.txt");
        CCRealComputerGameTests.write(folder, "startup.lua", startup);
        for (String script : foundScripts) {
            CCRealComputerGameTests.copyFoundScript(level, folder, script);
        }
        helper.assertTrue(turtleBlock() != Blocks.AIR, "CC's Turtle block is not registered");
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(at, turtleBlock().defaultBlockState(), 3);
        BlockEntity entity = level.getBlockEntity(at);
        helper.assertTrue(entity != null, "the Turtle block has no block entity");
        CompoundTag saved = new CompoundTag();
        saved.putInt("ComputerId", id);
        saved.putBoolean("On", true);
        entity.loadWithComponents(saved, level.registryAccess());
        entity.setChanged();
        ITurtleAccess turtle = access(entity);
        if (tools) {
            Holder.Reference<ITurtleUpgrade> prospector = upgrade(level, VoidReclaimer.id("ore_prospector"));
            Holder.Reference<ITurtleUpgrade> drill = upgrade(level, VoidReclaimer.id("mechanical_drill"));
            helper.assertTrue(prospector != null && drill != null, "CC has no turtle upgrade for the Ore Prospector or the Mechanical Drill: the datapack entries are not loaded");
            turtle.setUpgrade(TurtleSide.LEFT, UpgradeData.ofDefault(prospector));
            turtle.setUpgrade(TurtleSide.RIGHT, UpgradeData.ofDefault(drill));
        }
        turtle.setDirection(facing);
        turtle.setFuelLevel(fuel);
        if (tools) {
            helper.assertTrue(turtle.isFuelNeeded(), "the test turtle needs no fuel (CC's need_fuel is off), so the fuel the program counts cannot be seen");
        }
        helper.assertTrue(turtle.getDirection() == facing, "the turtle faces " + turtle.getDirection() + ", not " + facing);
        return folder;
    }

    /**
     * What {@code mine} printed, once it has finished; until then a failure that says how far the turtle has got (where it stands from
     * {@code at}, its facing and fuel, whether its computer is on), so a wait that runs out tells a computer that never came on from a
     * program still on its way: red {@code main} on 1874ddc6c said only "has not written out.txt yet".
     */
    private static List<String> mined(GameTestHelper helper, ServerLevel level, BlockPos at, WritableMount folder) {
        boolean done;
        try {
            done = folder.exists("out.txt");
        } catch (IOException e) {
            done = false;
        }
        if (!done) {
            helper.fail("mine has not written out.txt yet: " + whereItIs(level, at));
        }
        return CCRealComputerGameTests.printed(helper, folder);
    }

    /** The turtle within the test's cleared cube round {@code at}: where, facing, fuel, and whether its computer is on. */
    private static String whereItIs(ServerLevel level, BlockPos at) {
        for (BlockPos spot : BlockPos.betweenClosed(at.offset(-4, -1, -4), at.offset(4, 1, 4))) {
            if (!level.getBlockState(spot).is(turtleBlock())) {
                continue;
            }
            BlockEntity entity = level.getBlockEntity(spot);
            if (entity == null) {
                return "the turtle at " + spot.subtract(at).toShortString() + " from its start has no block entity";
            }
            try {
                Object computer = entity.getClass().getMethod("getServerComputer").invoke(entity);
                Object on = computer == null ? "no computer made yet" : "on " + computer.getClass().getMethod("isOn").invoke(computer);
                ITurtleAccess turtle = access(entity);
                return "the turtle stands " + spot.subtract(at).toShortString() + " from its start, facing " + turtle.getDirection() + ", with "
                        + turtle.getFuelLevel() + " fuel of " + FUEL + ", its computer " + on;
            } catch (ReflectiveOperationException e) {
                return "the turtle at " + spot.subtract(at).toShortString() + " from its start: " + e;
            }
        }
        return "no turtle within 4 blocks of its start";
    }

    /** What the turtle at {@code at} holds, counting every item in every slot. */
    private static int held(ITurtleAccess turtle) {
        int count = 0;
        Container inventory = turtle.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            count += inventory.getItem(slot).getCount();
        }
        return count;
    }

    private static void clear(ServerLevel level, BlockPos at) {
        BlockPos.betweenClosed(at.offset(-4, -1, -4), at.offset(4, 1, 4)).forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
    }

    /**
     * A turtle told which way it faces ({@code mine iron north}) digs through the rock in its way, digs the iron beyond it, and walks back: with the
     * fuel the program counted, to the unit (two scans, two digs and four steps), the rock and the ore gone, both in its bag, and the turtle where
     * it began.
     */
    @GameTest(template = "empty", timeoutTicks = 800, batch = "cc_real_turtle")
    public static void aRealTurtleMinesTheOreItIsToldToFaceThroughRockAndComesHome(GameTestHelper helper) {
        BlockPos at = new BlockPos(524_008, 80, 8);
        TestAreas.inLoadedArea(helper, at, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(at.north(), ModBlocks.ASTEROID_SILICATE.get().defaultBlockState(), 3);
            level.setBlock(at.north(3), ModBlocks.ASTEROID_IRON_ORE.get().defaultBlockState(), 3);
            WritableMount folder;
            try {
                folder = start(helper, level, at, Direction.NORTH, TOLD_TURTLE, "mine iron north");
            } catch (IOException | ReflectiveOperationException e) {
                helper.fail("setting up the turtle: " + e);
                return;
            }
            int scan = Config.PROSPECTOR_TURTLE_FUEL.get();
            helper.succeedWhen(() -> {
                CCRealComputerGameTests.pace();
                List<String> lines = mined(helper, level, at, folder);
                helper.assertTrue(lines.size() == 2, "mine printed " + lines.size() + " lines, not what it dug and where it ended: " + lines);
                helper.assertTrue(lines.get(0).equals("Dug 1 block (1 asteroid_iron_ore) and turned for home: nothing more of it is in reach."), "what it dug: " + lines.get(0));
                int left = FUEL - 2 * scan - 6;
                helper.assertTrue(lines.get(1).equals("Back where it started, with " + left + " of fuel left."), "where it ended: " + lines.get(1) + " (expected " + left + " left)");
                helper.assertTrue(level.getBlockState(at.north()).isAir() && level.getBlockState(at.north(3)).isAir(), "the rock or the ore is still there");
                helper.assertTrue(level.getBlockState(at).is(turtleBlock()), "the turtle is not back where it began");
                try {
                    ITurtleAccess turtle = access(level.getBlockEntity(at));
                    helper.assertTrue(turtle.getFuelLevel() == left, "the turtle has " + turtle.getFuelLevel() + " fuel, not the " + left + " it said");
                    helper.assertTrue(turtle.getDirection() == Direction.NORTH, "the turtle ended facing " + turtle.getDirection());
                    helper.assertTrue(held(turtle) >= 2, "the turtle holds " + held(turtle) + " items, not the rock and the ore");
                } catch (ReflectiveOperationException e) {
                    helper.fail("the turtle's access: " + e);
                }
                clear(level, at);
            });
        });
    }

    /**
     * A turtle that is not told which way it faces (no word given to {@code mine}), facing west with the iron two blocks behind it (east), is told by
     * its Ore Prospector, which says west ({@code getFacing}, the owner's answer of 2026-11-16): it needs no step to find out, so it scans once,
     * turns round, takes one step, digs the iron from the next cell, scans again (nothing more) and walks home to face west again. Two scans, two
     * steps and one dig, where without the prospector's word it took a probe step and a third scan (the stand-in tests in {@code MineProgramTest}
     * keep that way). The turn is the part only a real turtle can say: a stand-in turns when it is asked, this one takes the game ticks CC gives it.
     */
    @GameTest(template = "empty", timeoutTicks = 800, batch = "cc_real_turtle")
    public static void aRealTurtleThatIsNotToldGoesByWhatItsProspectorSaysAndComesHome(GameTestHelper helper) {
        BlockPos at = new BlockPos(524_208, 80, 8);
        TestAreas.inLoadedArea(helper, at, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(at.east(2), ModBlocks.ASTEROID_IRON_ORE.get().defaultBlockState(), 3);
            WritableMount folder;
            try {
                folder = start(helper, level, at, Direction.WEST, UNTOLD_TURTLE, "mine iron");
            } catch (IOException | ReflectiveOperationException e) {
                helper.fail("setting up the turtle: " + e);
                return;
            }
            int scan = Config.PROSPECTOR_TURTLE_FUEL.get();
            helper.succeedWhen(() -> {
                CCRealComputerGameTests.pace();
                List<String> lines = mined(helper, level, at, folder);
                helper.assertTrue(lines.size() == 2, "mine printed " + lines.size() + " lines, not what it dug and where it ended: " + lines);
                helper.assertTrue(lines.get(0).equals("Dug 1 block (1 asteroid_iron_ore) and turned for home: nothing more of it is in reach."), "what it dug: " + lines.get(0));
                int left = FUEL - 2 * scan - 3;
                helper.assertTrue(lines.get(1).equals("Back where it started, with " + left + " of fuel left."), "where it ended: " + lines.get(1) + " (expected " + left + " left)");
                helper.assertTrue(level.getBlockState(at.east(2)).isAir(), "the ore is still there");
                helper.assertTrue(level.getBlockState(at).is(turtleBlock()), "the turtle is not back where it began");
                try {
                    ITurtleAccess turtle = access(level.getBlockEntity(at));
                    helper.assertTrue(turtle.getFuelLevel() == left, "the turtle has " + turtle.getFuelLevel() + " fuel, not the " + left + " it said");
                    helper.assertTrue(turtle.getDirection() == Direction.WEST, "the turtle ended facing " + turtle.getDirection() + ", not west as it began");
                    helper.assertTrue(held(turtle) >= 1, "the turtle holds nothing: the ore did not come to it");
                } catch (ReflectiveOperationException e) {
                    helper.fail("the turtle's access: " + e);
                }
                clear(level, at);
            });
        });
    }

    private static final int COUNTING_TURTLE = 5_227_002;

    /**
     * CC track, item 11: the found script {@code the-count} (the ship kind's first log), run as shipped by a plain turtle facing a real Cloud Siphon
     * with a real chest under it. The siphon's output is filled by hand: no shaft turns it, so what the program asks of the real peripheral
     * ({@code getItems}, {@code getDensity}, {@code getSpeed}) and what CC's own {@code turtle.suck} takes through the siphon's item capability and
     * {@code turtle.dropDown} gives the chest is what is tested. {@code the-count 1} is stopped once {@code /count.log} holds two counts: the first
     * has all of it, and each after it is empty because the shaft is still.
     *
     * <p>Stopped by what it has done, not after eight seconds (2026-11-15): CC's {@code sleep(8)} is 160 game ticks, and in a verify that ran
     * both suites at once those went by in about a tenth of a second, before the turtle's calls (each a tick and then a turn of CC's thread)
     * had made a second count ("the-count printed 2 lines"). The wait also paces the server ({@link CCRealComputerGameTests#pace}).
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "cc_real_count")
    public static void aRealTurtleCountsWhatACloudSiphonMadeIntoTheChestBelowIt(GameTestHelper helper) {
        BlockPos at = new BlockPos(525_008, 80, 8);
        TestAreas.inLoadedArea(helper, at, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(at.north(), ModBlocks.CLOUD_SIPHON.get().defaultBlockState(), 3);
            level.setBlock(at.below(), Blocks.CHEST.defaultBlockState(), 3);
            Item metallic = BuiltInRegistries.ITEM.get(VoidReclaimer.id("metallic_grains"));
            Item ice = BuiltInRegistries.ITEM.get(VoidReclaimer.id("raw_ice_shards"));
            helper.assertTrue(level.getBlockEntity(at.north()) instanceof CloudSiphonBlockEntity, "the siphon has no block entity");
            CloudSiphonBlockEntity siphon = (CloudSiphonBlockEntity) level.getBlockEntity(at.north());
            siphon.inventory().setStackInSlot(0, new ItemStack(metallic, 12));
            siphon.inventory().setStackInSlot(2, new ItemStack(ice, 3));
            WritableMount folder;
            try {
                folder = startWith(helper, level, at, Direction.NORTH, COUNTING_TURTLE, CCRealComputerGameTests.startupUntil("the-count 1", "lines(\"count.log\") >= 2"),
                        false, "void_reclaimer/ship/1/the-count.lua");
                if (folder.exists("count.log")) {
                    folder.delete("count.log");
                }
            } catch (IOException | ReflectiveOperationException e) {
                helper.fail("setting up the turtle: " + e);
                return;
            }
            helper.succeedWhen(() -> {
                CCRealComputerGameTests.pace();
                List<String> lines = CCRealComputerGameTests.printed(helper, folder);
                // Stopped at a yield once the ledger has two counts; a count prints and writes its line with no yield between, so the screen has
                // at least the start and two counts: the first with all of it and each after it empty with the shaft still.
                helper.assertTrue(lines.size() >= 3, "the-count printed " + lines.size() + " lines, not its start and at least two counts: " + lines);
                helper.assertTrue(lines.get(0).equals("The Count: every 1 second. Hold Ctrl+T to stop."), "its start: " + lines.get(0));
                helper.assertTrue(lines.get(1).startsWith("Count 1: 15 in 1 s (metallic_grains 12, raw_ice_shards 3). Density ") && lines.get(1).endsWith(", shaft 0 rpm."),
                        "the first count: " + lines.get(1));
                for (int count = 2; count < lines.size(); count++) {
                    helper.assertTrue(lines.get(count).startsWith("Count " + count + ": 0 in 1 s. Density ")
                            && lines.get(count).endsWith(", shaft 0 rpm. Nothing came in: the shaft is still."), "count " + count + ": " + lines.get(count));
                }
                Container chest = (Container) level.getBlockEntity(at.below());
                int metallicIn = 0;
                int iceIn = 0;
                for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                    ItemStack stack = chest.getItem(slot);
                    metallicIn += stack.is(metallic) ? stack.getCount() : 0;
                    iceIn += stack.is(ice) ? stack.getCount() : 0;
                }
                helper.assertTrue(metallicIn == 12 && iceIn == 3, "the chest holds " + metallicIn + " metallic grains and " + iceIn + " ice shards, not 12 and 3");
                for (int slot = 0; slot < siphon.inventory().getSlots(); slot++) {
                    helper.assertTrue(siphon.inventory().getStackInSlot(slot).isEmpty(), "the siphon still holds something in slot " + slot);
                }
                try {
                    helper.assertTrue(held(access(level.getBlockEntity(at))) == 0, "the turtle's bag is not empty: it kept some of what it took");
                    String ledger = CCRealComputerGameTests.read(folder, "count.log");
                    List<String> written = ledger.lines().toList();
                    helper.assertTrue(written.size() == lines.size() - 1 && written.stream().allMatch(line -> line.startsWith("Day ")) && written.get(0).endsWith(lines.get(1))
                            && written.get(1).endsWith(lines.get(2)), "/count.log reads: " + ledger);
                } catch (IOException | ReflectiveOperationException e) {
                    helper.fail("reading the ledger: " + e);
                }
                level.setBlock(at.below(), Blocks.AIR.defaultBlockState(), 3);
                clear(level, at);
            });
        });
    }

    private static final int TOW_TURTLE = 5_227_010;
    private static final BlockPos TOW_AREA = new BlockPos(527_000, 230, 3_500);

    /**
     * A real turtle with the drill, standing on a rock a tug holds, can't dig it: CC digs through the game's own break, whose event
     * {@code TowedRocks} cancels (the owner's answers on the tug: no mining while towed). Once the tug lets the rock go, the same turtle digs
     * the same block. The turtle stands on the rock's own ship, beside the middle of its far face, so what it faces is the rock and nothing else.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "cc_real_tow")
    public static void aRealTurtleCantDigARockATugHoldsTillItIsLetGo(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, TOW_AREA, 2, () -> {
            AsteroidTugGameTests.Rig rig = AsteroidTugGameTests.rig(helper, space, TOW_AREA, "vr_test_tow_turtle");
            helper.assertTrue(rig.tug().grab() == AsteroidTugBlockEntity.Status.HOLDING, "the grab: " + rig.tug().status());
            ServerSubLevel rock = (ServerSubLevel) SubLevelContainer.getContainer(space).getSubLevel(rig.tug().rock());
            List<BlockPos> blocks = StationAssembly.blocksOf(space, rock);
            helper.assertTrue(blocks.size() == 27, "the held rock has " + blocks.size() + " blocks, not 27");
            int east = blocks.stream().mapToInt(BlockPos::getX).max().orElseThrow();
            int middleY = (blocks.stream().mapToInt(BlockPos::getY).min().orElseThrow() + blocks.stream().mapToInt(BlockPos::getY).max().orElseThrow()) / 2;
            int middleZ = (blocks.stream().mapToInt(BlockPos::getZ).min().orElseThrow() + blocks.stream().mapToInt(BlockPos::getZ).max().orElseThrow()) / 2;
            BlockPos faced = new BlockPos(east, middleY, middleZ);
            BlockPos at = faced.east();
            helper.assertTrue(TowedRocks.isTowed(space, faced), "the block the turtle faces, " + faced + ", doesn't read as towed");
            BlockState rockBlock = space.getBlockState(faced);
            WritableMount folder;
            try {
                folder = ComputerCraftAPI.createSaveDirMount(space.getServer(), "computer/" + TOW_TURTLE, 1_000_000L);
                CCRealComputerGameTests.forgetWhole(folder, "held.txt", "free.txt", "go");
                // Each dig's answer goes to a file of its own, written whole under another name and then moved in: the test waits on the
                // file being there, and once read one that fs.open had made but not yet written (a red main, 2026-12-10). The second dig
                // waits for the test to say the tug has let go.
                folder = startWith(helper, space, at, Direction.WEST, TOW_TURTLE, CCRealComputerGameTests.WRITE_WHOLE + """
                        local function note(path, ok, why)
                          writeWhole(path, tostring(ok) .. " " .. tostring(why))
                        end
                        note("held.txt", turtle.dig())
                        repeat sleep(0.05) until fs.exists("go")
                        note("free.txt", turtle.dig())
                        """, true);
            } catch (IOException | ReflectiveOperationException e) {
                helper.fail("setting up the turtle: " + e);
                return;
            }
            WritableMount computer = folder;
            String[] held = {null};
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        CCRealComputerGameTests.pace();
                        helper.assertTrue(has(computer, "held.txt"), "the turtle has not dug yet");
                    })
                    .thenExecute(() -> {
                        try {
                            held[0] = CCRealComputerGameTests.read(computer, "held.txt");
                        } catch (IOException e) {
                            helper.fail("reading held.txt: " + e);
                        }
                        helper.assertTrue(space.getBlockState(faced).equals(rockBlock) && held[0].startsWith("false "),
                                "a turtle dug a towed rock: its dig said \"" + held[0] + "\", and the block is " + space.getBlockState(faced));
                        helper.assertTrue(rig.tug().release() == AsteroidTugBlockEntity.Status.RELEASED && !TowedRocks.isTowed(space, faced),
                                "let go, the rock still reads as towed");
                        try {
                            CCRealComputerGameTests.write(computer, "go", "");
                        } catch (IOException e) {
                            helper.fail("writing go: " + e);
                        }
                    })
                    .thenWaitUntil(() -> {
                        CCRealComputerGameTests.pace();
                        helper.assertTrue(has(computer, "free.txt"), "the turtle has not dug the rock let go");
                    })
                    .thenExecute(() -> {
                        String free;
                        try {
                            free = CCRealComputerGameTests.read(computer, "free.txt");
                        } catch (IOException e) {
                            helper.fail("reading free.txt: " + e);
                            return;
                        }
                        helper.assertTrue(free.startsWith("true ") && space.getBlockState(faced).isAir(), "let go, the rock can't be dug by a turtle: its dig said \""
                                + free + "\", and the block is " + space.getBlockState(faced) + " (held, it said \"" + held[0] + "\")");
                        com.voidreclaimer.VoidReclaimer.LOGGER.info("Towed rock: held, the turtle's dig said \"{}\"; let go, \"{}\"", held[0], free);
                        removeTowShips(space);
                    })
                    .thenSucceed();
        });
    }

    /** Whether the computer's folder holds {@code name} yet; a folder that can't be read doesn't. */
    private static boolean has(WritableMount folder, String name) {
        try {
            return folder.exists(name);
        } catch (IOException e) {
            return false;
        }
    }

    @AfterBatch(batch = "cc_real_tow")
    public static void afterTow(ServerLevel level) {
        ShipSpeedLimitGameTests.sweepRestore();
        removeTowShips(level.getServer().getLevel(com.voidreclaimer.space.ModDimensions.DEEP_SPACE));
    }

    /** Every ship near {@link #TOW_AREA}: the tug's and the rock it held, with the turtle on it. */
    private static void removeTowShips(ServerLevel space) {
        var ships = SubLevelContainer.getContainer(space);
        for (ServerSubLevel ship : List.copyOf(ships.getAllSubLevels())) {
            var where = ship.logicalPose().position();
            if (Math.abs(where.x() - TOW_AREA.getX()) < 200 && Math.abs(where.z() - TOW_AREA.getZ()) < 200) {
                ships.removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
            }
        }
    }

    private static final int LAST_BURN_FUEL_TURTLE = 5_227_020;
    private static final int LAST_BURN_ASKED_TURTLE = 5_227_021;
    private static final int LAST_BURN_ROCK_TURTLE = 5_227_022;
    private static final int LAST_BURN_BAG_TURTLE = 5_227_023;
    /** How far north of the turtle {@link #lastBurn} lays out the tunnel's cells, rock, one stopper and then air. */
    private static final int BURN_CELLS = 12;

    /**
     * The found script {@code last-burn} (ship kind, log 6 "Last Burn"), run as shipped by a real Drilling Turtle, the drill on its right, in a
     * straight tunnel of asteroid rock to the north. {@code LuaProgramsTest} runs it on CC's VM with a stand-in drill that costs one fuel a block
     * ({@code __digCost = 1}); here the real drill's fuel cost (the {@code fuelled_tool} upgrade's {@code "fuel": 1}), the real {@code turtle.detect},
     * {@code dig}, {@code forward}, {@code back} and {@code getItemCount} and the real fuel level say whether the program's count is what happens.
     * The turtle starts with {@code fuel}, is told {@code command}, and in a tunnel of {@code rock} blocks of rock and then {@code after}; it must
     * print {@code said}, dig exactly {@code dug} cells (and no more: the next is still what it was), stand where it began, facing as it began, with
     * {@code fuelLeft} fuel in the turtle, to the unit. With {@code bagFilled} slots 1 to 15 start with an item, so the first block dug fills the last.
     */
    private static void lastBurn(GameTestHelper helper, BlockPos at, int id, int fuel, String command, int rock, Block after, boolean bagFilled, int dug, int fuelLeft, String... said) {
        TestAreas.inLoadedArea(helper, at, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            for (int n = 1; n <= BURN_CELLS; n++) {
                Block block = n <= rock ? ModBlocks.ASTEROID_SILICATE.get() : n == rock + 1 ? after : Blocks.AIR;
                level.setBlock(at.north(n), block.defaultBlockState(), 3);
            }
            WritableMount folder;
            try {
                folder = startWithFuel(helper, level, at, Direction.NORTH, id, CCRealComputerGameTests.startup(command), true, fuel, "void_reclaimer/ship/6/last-burn.lua");
                if (bagFilled) {
                    Container bag = access(level.getBlockEntity(at)).getInventory();
                    for (int slot = 0; slot < 15; slot++) {
                        bag.setItem(slot, new ItemStack(Items.DIRT));
                    }
                }
            } catch (IOException | ReflectiveOperationException e) {
                helper.fail("setting up the turtle: " + e);
                return;
            }
            helper.succeedWhen(() -> {
                CCRealComputerGameTests.pace();
                List<String> lines = CCRealComputerGameTests.printed(helper, folder);
                helper.assertTrue(lines.equals(List.of(said)), "last-burn printed " + lines + ", not " + List.of(said));
                for (int n = 1; n <= dug; n++) {
                    helper.assertTrue(level.getBlockState(at.north(n)).isAir(), "the rock " + n + " blocks in is still there: it dug fewer than " + dug);
                }
                if (dug < rock) {
                    helper.assertTrue(level.getBlockState(at.north(dug + 1)).is(ModBlocks.ASTEROID_SILICATE.get()), "the rock " + (dug + 1) + " blocks in is gone: it dug more than " + dug);
                }
                helper.assertTrue(level.getBlockState(at).is(turtleBlock()), "the turtle is not back where it began");
                try {
                    ITurtleAccess turtle = access(level.getBlockEntity(at));
                    helper.assertTrue(turtle.getFuelLevel() == fuelLeft, "the turtle has " + turtle.getFuelLevel() + " fuel, not the " + fuelLeft + " it said");
                    helper.assertTrue(turtle.getDirection() == Direction.NORTH, "the turtle ended facing " + turtle.getDirection());
                } catch (ReflectiveOperationException e) {
                    helper.fail("the turtle's access: " + e);
                }
                for (int n = 1; n <= BURN_CELLS; n++) {
                    level.setBlock(at.north(n), Blocks.AIR.defaultBlockState(), 3);
                }
                clear(level, at);
            });
        });
    }

    /**
     * With 20 fuel and a long tunnel, the turtle keeps back what the way out costs. A block costs the drill one, the step in one, and the step out
     * one more, so after {@code k} blocks it has 20 - 2k and needs k + 3 to dig the next and still get out: it goes six in, turns round for fuel
     * with 8, and walks home with 2 left.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_lastburn")
    public static void aRealDrillingTurtleKeepsTheFuelToGetOutAndTurnsRoundWhenThatIsAllItHas(GameTestHelper helper) {
        lastBurn(helper, new BlockPos(526_108, 80, 14), LAST_BURN_FUEL_TURTLE, 20, "last-burn", BURN_CELLS, Blocks.AIR, false, 6, 2,
                "Went in 6 blocks and turned round: fuel for the way out was all that was left.", "Back where it started, with 2 of fuel left.");
    }

    /** Told a number of blocks, with fuel to spare, the turtle goes in that many and no more: 300 - 3 dug - 3 in - 3 out = 291. */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_lastburn")
    public static void aRealDrillingTurtleGoesInAsFarAsItIsAskedAndComesHomeWithTheFuelItCounted(GameTestHelper helper) {
        lastBurn(helper, new BlockPos(526_308, 80, 14), LAST_BURN_ASKED_TURTLE, FUEL, "last-burn 3", 5, Blocks.AIR, false, 3, FUEL - 9,
                "Went in 3 blocks, as far as asked.", "Back where it started, with " + (FUEL - 9) + " of fuel left.");
    }

    /** Bedrock, which the drill may not break, stops it with plenty of fuel: it digs the two blocks of rock before it, turns round and walks home. */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_lastburn")
    public static void aRealDrillingTurtleTurnsRoundAtRockItCannotBreak(GameTestHelper helper) {
        lastBurn(helper, new BlockPos(526_508, 80, 14), LAST_BURN_ROCK_TURTLE, FUEL, "last-burn", 2, Blocks.BEDROCK, false, 2, FUEL - 6,
                "Went in 2 blocks and turned round: something it cannot break is in the way.", "Back where it started, with " + (FUEL - 6) + " of fuel left.");
    }

    /** With slots 1 to 15 taken, the first block dug lands in the last, and the turtle turns round with one block dug: 300 - 1 dug - 1 in - 1 out. */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_lastburn")
    public static void aRealDrillingTurtleTurnsRoundWhenItsLastSlotIsTaken(GameTestHelper helper) {
        lastBurn(helper, new BlockPos(526_708, 80, 14), LAST_BURN_BAG_TURTLE, FUEL, "last-burn", 5, Blocks.AIR, true, 1, FUEL - 3,
                "Went in 1 block and turned round: its last slot is taken.", "Back where it started, with " + (FUEL - 3) + " of fuel left.");
    }

    private static final int MARKING_TURTLE = 5_227_030;

    /**
     * A turtle with three Markings paints the wall behind the empty space before it, once: again the same it takes none, over it another takes the second, and
     * with none left, or with nothing flat behind the space, it says why and changes nothing. What the Stencil painted
     * into the plate under it, it changes for the third. A computer has no {@code marking} at all.
     */
    @GameTest(template = "empty", timeoutTicks = 1200)
    public static void aTurtlePaintsAMarkingAndPaysForIt(GameTestHelper helper) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        BlockPos at = new BlockPos(1_910_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 4, () -> {
            BlockPos painted = at.north();
            level.setBlock(painted, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(at.north(2), Blocks.IRON_BLOCK.defaultBlockState(), 3);
            level.setBlock(at.above(), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(at.above(2), Blocks.AIR.defaultBlockState(), 3);
            BlockPos floor = at.below();
            level.setBlock(floor, ModBlocks.HULL.get("hull_plating").block().get().defaultBlockState(), 3);
            com.voidreclaimer.hull.StenciledPlateBlock.paint(level, floor, Direction.UP, com.voidreclaimer.hull.Marking.BUILT_IN.get("arrow"), Direction.NORTH);
            WritableMount folder;
            try {
                folder = startWith(helper, level, at, Direction.NORTH, MARKING_TURTLE, CCRealComputerGameTests.WRITE_WHOLE + """
                        local said = {}
                        local function note(ok, why)
                          said[#said + 1] = tostring(ok) .. " " .. tostring(why)
                        end
                        repeat sleep(0.05) until turtle.getItemCount(5) == 3
                        note(marking.placeUp("7"))
                        note(marking.place("7", "Lime"))
                        note(marking.place("7"))
                        note(marking.place("caution", "red"))
                        note(marking.place("a"))
                        note(marking.stencil("k"))
                        note(marking.stencilDown("caution", "red"))
                        note(marking.stencilDown("arrow"))
                        note(marking.stencilDown("k", "blue"))
                        note(marking.place("b"))
                        note(marking.stencilDown("b"))
                        note(pcall(marking.place, "pentagram"))
                        writeWhole("said.txt", table.concat(said, "\\n"))
                        """, false);
                CCRealComputerGameTests.forgetWhole(folder, "said.txt");
                access(level.getBlockEntity(at)).getInventory().setItem(4, new ItemStack(ModBlocks.MARKING.get(), 3));
            } catch (IOException | ReflectiveOperationException e) {
                helper.fail("setting up the turtle: " + e);
                return;
            }
            helper.succeedWhen(() -> {
                CCRealComputerGameTests.pace();
                helper.assertTrue(has(folder, "said.txt"), "the turtle has not finished: " + whereItIs(level, at));
                String said;
                int left;
                try {
                    said = CCRealComputerGameTests.read(folder, "said.txt");
                    left = access(level.getBlockEntity(at)).getInventory().getItem(4).getCount();
                } catch (IOException | ReflectiveOperationException e) {
                    helper.fail("reading the turtle: " + e);
                    return;
                }
                List<String> lines = said.strip().lines().toList();
                helper.assertTrue(lines.size() == 12 && lines.subList(0, 11).equals(List.of("false No flat side to paint", "true nil", "false It shows that already",
                        "false This marking takes no color", "true nil", "false Nothing is painted on that side", "false This marking takes no color", "false It shows that already", "true nil",
                        "false No Marking to use", "false No Marking to use")) && lines.get(11).startsWith("false ") && lines.get(11).contains("unknown marking"),
                        "the turtle was told " + lines);
                helper.assertTrue(left == 0, "it has " + left + " Markings left of three");
                helper.assertTrue(level.getBlockEntity(painted) instanceof com.voidreclaimer.hull.MarkingBlockEntity marking && marking.savedName().equals("a")
                        && marking.color() == net.minecraft.world.item.DyeColor.LIME && marking.getBlockState().getValue(com.voidreclaimer.hull.MarkingBlock.FACING) == Direction.SOUTH,
                        "the wall shows no lime a: " + level.getBlockState(painted));
                helper.assertTrue(level.getBlockState(at.above()).isAir(), "it painted on nothing above it");
                helper.assertTrue(level.getBlockEntity(floor) instanceof com.voidreclaimer.hull.StenciledPlateBlockEntity plate && plate.sides().size() == 1
                        && plate.on(Direction.UP).paint().savedName().equals("k") && plate.on(Direction.UP).paint().color() == net.minecraft.world.item.DyeColor.BLUE,
                        "the plate under it shows no blue k alone: " + level.getBlockState(floor));
                level.removeBlock(at, false);
                level.removeBlock(floor, false);
                level.removeBlock(painted, false);
                level.removeBlock(at.north(2), false);
            });
        });
    }

    private static final int SUIT_TURTLE = 5_227_031;

    /**
     * A turtle beside a Suit Rack changes its set for the one worn by a player who is still before it: hung up, then put on again. For nobody, for one flying
     * past, for a bare body with a bare rack, and where no rack is, it says why and changes nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 1200)
    public static void aTurtleChangesTheSetOfAPlayerStillBeforeTheRack(GameTestHelper helper) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        BlockPos at = new BlockPos(1_910_200, 80, 0), foot = at.north();
        TestAreas.inEntityTickingArea(helper, at, 4, () -> {
            BlockPos.betweenClosed(at.offset(-3, -1, -4), at.offset(3, 3, 3)).forEach(each -> level.setBlock(each, Blocks.AIR.defaultBlockState(), 2 | 16));
            BlockState rackState = ModBlocks.SUIT_RACK.get().defaultBlockState().setValue(com.voidreclaimer.hull.SuitRackBlock.FACING, Direction.NORTH);
            level.setBlock(foot, rackState, 2 | 16);
            level.setBlock(foot.above(), rackState.setValue(com.voidreclaimer.hull.SuitRackBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 2 | 16);
            // Still, but three blocks before the rack: too far for the turtle's first look.
            net.minecraft.server.level.ServerPlayer[] wearer = {TestPlayers.survivalInDeepSpace(helper, foot.getX() + 0.5, foot.getY() + 0.2, foot.getZ() - 3.5)};
            com.voidreclaimer.body.Bodies.store(wearer[0], com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.DIVER, true));
            com.voidreclaimer.body.BodyData[] worn = {com.voidreclaimer.body.Bodies.data(wearer[0])};
            WritableMount folder;
            try {
                folder = startWith(helper, level, at, Direction.NORTH, SUIT_TURTLE, CCRealComputerGameTests.WRITE_WHOLE + """
                        local said = {}
                        local function note(items, does)
                          repeat sleep(0.05) until turtle.getItemCount(1) >= items
                          local ok, why = does()
                          said[#said + 1] = tostring(ok) .. " " .. tostring(why)
                          writeWhole("said.txt", table.concat(said, "\\n"))
                        end
                        note(1, suit.swapUp)
                        note(1, suit.swapDown)
                        note(1, suit.swap)
                        note(2, suit.swap)
                        note(3, suit.swap)
                        note(4, suit.swap)
                        note(5, suit.swap)
                        """, false);
                CCRealComputerGameTests.forgetWhole(folder, "said.txt");
                ITurtleAccess turtle = access(level.getBlockEntity(at));
                turtle.getClass().getMethod("setOwningPlayer", com.mojang.authlib.GameProfile.class).invoke(turtle, wearer[0].getGameProfile());
                turtle.getInventory().setItem(0, new ItemStack(Items.STONE));
            } catch (IOException | ReflectiveOperationException e) {
                helper.fail("setting up the turtle: " + e);
                return;
            }
            // Someone else, still and right before the rack from the first: never this turtle's to change.
            net.minecraft.server.level.ServerPlayer other = TestPlayers.survivalInDeepSpace(helper, foot.getX() + 0.5, foot.getY() + 0.2, foot.getZ() - 0.5);
            com.voidreclaimer.body.Bodies.store(other, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.DIVER, true));
            com.voidreclaimer.body.BodyData others = com.voidreclaimer.body.Bodies.data(other);
            var rack = (com.voidreclaimer.hull.SuitRackBlockEntity) level.getBlockEntity(foot);
            int[] ticks = {0};
            helper.succeedWhen(() -> {
                CCRealComputerGameTests.pace();
                List<String> lines;
                Container slots;
                try {
                    lines = has(folder, "said.txt") ? CCRealComputerGameTests.read(folder, "said.txt").strip().lines().toList() : List.of();
                    slots = access(level.getBlockEntity(at)).getInventory();
                } catch (IOException | ReflectiveOperationException e) {
                    helper.fail("reading the turtle: " + e);
                    return;
                }
                int step = slots.getItem(0).getCount();
                var tracker = wearer[0].getData(com.voidreclaimer.registry.ModAttachments.FLIGHT_TRACKER);
                if (step == 1 && lines.size() == 3) {
                    // Up and down on the spot, faster than one who stands: the turtle asks once that is what the server sees. A test player has no tick of its own.
                    wearer[0].setPos(foot.getX() + 0.5, foot.getY() + (ticks[0]++ % 2 == 0 ? 0.1 : 0.4), foot.getZ() - 0.5);
                    wearer[0].doTick();
                    if (tracker.lastSpeed() > 0.2) {
                        slots.setItem(0, new ItemStack(Items.STONE, 2));
                    }
                }
                if (step == 2 && lines.size() == 4) {
                    wearer[0].doTick();
                    helper.assertTrue(tracker.lastSpeed() == 0, "standing it still goes " + tracker.lastSpeed());
                    helper.assertTrue(rack.set().isEmpty() && com.voidreclaimer.body.Bodies.data(wearer[0]).equals(worn[0]), "it changed the set of one flying past: " + lines);
                    slots.setItem(0, new ItemStack(Items.STONE, 3));
                }
                if (step == 3 && lines.size() == 5) {
                    helper.assertTrue(rack.set().size() > 3 && !com.voidreclaimer.body.Bodies.data(wearer[0]).equals(worn[0]), "told " + lines + ", " + rack.set().size() + " hang there");
                    slots.setItem(0, new ItemStack(Items.STONE, 4));
                }
                if (step == 4 && lines.size() == 6) {
                    helper.assertTrue(rack.set().isEmpty() && com.voidreclaimer.body.Bodies.data(wearer[0]).equals(worn[0]), "told " + lines + ", it wears " + com.voidreclaimer.body.Bodies.data(wearer[0]).modules());
                    // Its set gone from the rack, the body is bare and so is the rack.
                    rack.hang(com.voidreclaimer.body.Bodies.changeSet(wearer[0], List.of()).away());
                    rack.hang(List.of());
                    slots.setItem(0, new ItemStack(Items.STONE, 5));
                }
                helper.assertTrue(lines.size() == 7, "at step " + step + " the turtle was told " + lines + ", speed " + tracker.lastSpeed() + ": " + whereItIs(level, at));
                boolean kept = com.voidreclaimer.body.Bodies.data(other).equals(others);
                TestPlayers.remove(wearer[0]);
                TestPlayers.remove(other);
                helper.assertTrue(kept, "it changed what somebody else wears: " + lines);
                helper.assertTrue(lines.equals(List.of("false No Suit Rack there", "false No Suit Rack there", "false The player who placed this turtle does not stand before the rack", "false The player who placed this turtle does not stand before the rack",
                        "true nil", "true nil", "false The player wears no module to hang up")), "the turtle was told " + lines);
                level.removeBlock(at, false);
                level.setBlock(foot.above(), Blocks.AIR.defaultBlockState(), 2 | 16);
                level.setBlock(foot, Blocks.AIR.defaultBlockState(), 2 | 16);
            });
        });
    }
}
