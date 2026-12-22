package com.voidreclaimer.gametest.machines;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dyson.Dyson;
import com.voidreclaimer.dyson.DysonSphereData;
import com.voidreclaimer.dyson.SwarmDishBlockEntity;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.earth.SpireGameTests;
import com.voidreclaimer.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Swarm Dish takes its share of the Dyson swarm's power while it sees the sun. The swarm is world-wide: a batch of its own. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SwarmDishGameTests {
    private SwarmDishGameTests() {}

    private static final BlockPos FIRST = new BlockPos(191_508, 80, 8);
    private static final BlockPos SECOND = FIRST.east(3);

    private static void clear(ServerLevel level) {
        BlockPos.betweenClosed(FIRST.offset(-2, 0, -2), SECOND.offset(2, 3, 2)).forEach(p -> level.setBlock(p.immutable(), Blocks.AIR.defaultBlockState(), 3));
    }

    /**
     * 51 satellites at tier 2 beam 153 FE a tick (2 a satellite, x1.5 for the tier): two dishes in the sun take 76 each; with a block on
     * one, the other takes all 153; with no satellites, nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "swarm_dish")
    public static void twoDishesShareTheSwarmsPowerAndADarkOneTakesNone(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        DysonSphereData saved = DysonSphereData.of(server);
        TestAreas.inLoadedArea(helper, FIRST.east(1), 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level);
            Dyson.set(server, new DysonSphereData(51, 0, 0, 0));
            level.setBlock(FIRST, ModBlocks.SWARM_DISH.get().defaultBlockState(), 3);
            level.setBlock(SECOND, ModBlocks.SWARM_DISH.get().defaultBlockState(), 3);
            SwarmDishBlockEntity first = (SwarmDishBlockEntity) level.getBlockEntity(FIRST);
            SwarmDishBlockEntity second = (SwarmDishBlockEntity) level.getBlockEntity(SECOND);
            Runnable tidy = () -> {
                clear(level);
                Dyson.set(server, saved);
            };
            SpireGameTests.until(helper, 100, () -> first.seesSun() && second.seesSun() && first.generation() == 76, () -> {
                helper.assertTrue(second.generation() == 76, "the second dish took " + second.generation() + ", not half of 153");
                helper.assertTrue(first.readout().getString().contains("shared among 2 dishes"), "two dishes in the sun say: " + first.readout().getString());
                helper.assertTrue(first.storedEnergy() > 0 && first.storedEnergy() <= first.energyCapacity(), "the first dish holds " + first.storedEnergy());
                level.setBlock(FIRST.above(), Blocks.STONE.defaultBlockState(), 3);
                SpireGameTests.until(helper, 100, () -> !first.seesSun() && second.generation() == 153, () -> {
                    helper.assertTrue(first.generation() == 0, "a dish in the dark took " + first.generation());
                    String alone = second.readout().getString();
                    helper.assertTrue(alone.startsWith("Swarm Dish: taking 153 FE a tick, holding "), "the only dish in the sun says: " + alone);
                    Dyson.set(server, new DysonSphereData(0, 0, 0, 0));
                    SpireGameTests.until(helper, 20, () -> second.generation() == 0, () -> {
                        tidy.run();
                        helper.succeed();
                    }, () -> {
                        tidy.run();
                        helper.fail("with no satellites the dish still takes " + second.generation());
                    });
                }, () -> {
                    tidy.run();
                    helper.fail("with the first dish covered: it sees the sun " + first.seesSun() + ", the second takes " + second.generation());
                });
            }, () -> {
                tidy.run();
                helper.fail("two dishes in the sun: they see it " + first.seesSun() + "/" + second.seesSun() + " and take " + first.generation() + "/" + second.generation());
            });
        });
    }

    private static final BlockPos HALF = new BlockPos(192_508, 80, 8);

    /**
     * With half the swarm mapping, 51 satellites at tier 2 keep 26 beaming light: one dish takes 78 FE a tick, not 153. A batch of its
     * own: beside the two-dish test the two set the world-wide swarm over each other, and its dish took a share of theirs.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "swarm_dish_split")
    public static void halfTheSwarmMappingHalvesADish(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        DysonSphereData saved = DysonSphereData.of(server);
        TestAreas.inLoadedArea(helper, HALF, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos.betweenClosed(HALF.offset(-1, 0, -1), HALF.offset(1, 2, 1)).forEach(p -> level.setBlock(p.immutable(), Blocks.AIR.defaultBlockState(), 3));
            Dyson.set(server, new DysonSphereData(51, 0, 0, 0).withMappingShare(0.5));
            level.setBlock(HALF, ModBlocks.SWARM_DISH.get().defaultBlockState(), 3);
            SwarmDishBlockEntity dish = (SwarmDishBlockEntity) level.getBlockEntity(HALF);
            Runnable tidy = () -> {
                level.setBlock(HALF, Blocks.AIR.defaultBlockState(), 3);
                Dyson.set(server, saved);
            };
            SpireGameTests.until(helper, 100, () -> dish.seesSun() && dish.generation() > 0, () -> {
                int taken = dish.generation();
                tidy.run();
                helper.assertTrue(taken == 78, "with half the swarm mapping the dish took " + taken + ", not 26 satellites' 78");
                helper.succeed();
            }, () -> {
                tidy.run();
                helper.fail("the dish never took anything: it sees the sun " + dish.seesSun());
            });
        });
    }
}
