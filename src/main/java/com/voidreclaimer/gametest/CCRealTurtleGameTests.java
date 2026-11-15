package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModBlocks;
import dan200.computercraft.api.ComputerCraftAPI;
import dan200.computercraft.api.filesystem.WritableMount;
import dan200.computercraft.api.turtle.ITurtleAccess;
import dan200.computercraft.api.turtle.ITurtleUpgrade;
import dan200.computercraft.api.turtle.TurtleSide;
import dan200.computercraft.api.upgrades.UpgradeData;
import java.io.IOException;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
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
        WritableMount folder = ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + id, 1_000_000L);
        if (folder.exists("out.txt")) {
            folder.delete("out.txt");
        }
        CCRealComputerGameTests.write(folder, "startup.lua", CCRealComputerGameTests.startup(command, 0));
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
        Holder.Reference<ITurtleUpgrade> prospector = upgrade(level, VoidReclaimer.id("ore_prospector"));
        Holder.Reference<ITurtleUpgrade> drill = upgrade(level, VoidReclaimer.id("mechanical_drill"));
        helper.assertTrue(prospector != null && drill != null, "CC has no turtle upgrade for the Ore Prospector or the Mechanical Drill: the datapack entries are not loaded");
        turtle.setUpgrade(TurtleSide.LEFT, UpgradeData.ofDefault(prospector));
        turtle.setUpgrade(TurtleSide.RIGHT, UpgradeData.ofDefault(drill));
        turtle.setDirection(facing);
        turtle.setFuelLevel(FUEL);
        helper.assertTrue(turtle.isFuelNeeded(), "the test turtle needs no fuel (CC's need_fuel is off), so the fuel the program counts cannot be seen");
        helper.assertTrue(turtle.getDirection() == facing, "the turtle faces " + turtle.getDirection() + ", not " + facing);
        return folder;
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
        NaniteGameTests.inLoadedArea(helper, at, 4, () -> {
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
                List<String> lines = CCRealComputerGameTests.printed(helper, folder);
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
     * A turtle that is not told which way it faces, facing west with the iron two blocks behind it (east), takes one step, scans again, works out its
     * compass from how the ore moved, turns round, digs the iron from the next cell and walks home to face west again. Three scans, four steps and one
     * dig. The turn is the part only a real turtle can say: a stand-in turns when it is asked, this one takes the game ticks CC gives it.
     */
    @GameTest(template = "empty", timeoutTicks = 800, batch = "cc_real_turtle")
    public static void aRealTurtleThatIsNotToldWorksOutWhichWayItFacesAndComesHome(GameTestHelper helper) {
        BlockPos at = new BlockPos(524_208, 80, 8);
        NaniteGameTests.inLoadedArea(helper, at, 4, () -> {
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
                List<String> lines = CCRealComputerGameTests.printed(helper, folder);
                helper.assertTrue(lines.size() == 2, "mine printed " + lines.size() + " lines, not what it dug and where it ended: " + lines);
                helper.assertTrue(lines.get(0).equals("Dug 1 block (1 asteroid_iron_ore) and turned for home: nothing more of it is in reach."), "what it dug: " + lines.get(0));
                int left = FUEL - 3 * scan - 5;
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
}
