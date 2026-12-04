package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dust.DustCloud;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.dust.DustSpills;
import com.voidreclaimer.dust.DustTankBlockEntity;
import com.voidreclaimer.gametest.world.DustGameTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import dan200.computercraft.api.turtle.ITurtleAccess;
import dan200.computercraft.api.turtle.ITurtleUpgrade;
import dan200.computercraft.api.turtle.TurtleCommandResult;
import dan200.computercraft.api.turtle.TurtleSide;
import dan200.computercraft.api.turtle.TurtleVerb;
import dan200.computercraft.api.upgrades.UpgradeData;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * CC track, item 3: the Dust Collecting Turtle. A real CC: Tweaked turtle carries the Cloud Collector, and its attack scoops the cloud it sits in
 * into the Dust Tank it faces: the amount follows the density and the config, the scoop burns fuel, and each way it can fail says why and costs
 * nothing.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCDustCollectorTurtleGameTests {
    private CCDustCollectorTurtleGameTests() {}

    private static DustTankBlockEntity tank(ServerLevel level, BlockPos at) {
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(at, ModBlocks.DUST_TANK.get().defaultBlockState(), 3);
        return (DustTankBlockEntity) level.getBlockEntity(at);
    }

    private static TurtleCommandResult use(ITurtleAccess turtle, TurtleVerb verb, Direction direction) {
        ITurtleUpgrade upgrade = turtle.getUpgrade(TurtleSide.LEFT);
        return upgrade.useTool(turtle, TurtleSide.LEFT, verb, direction);
    }

    private static String refused(TurtleCommandResult result) {
        return result.isSuccess() ? "(it worked)" : String.valueOf(result.getErrorMessage());
    }

    private static void refusedWith(GameTestHelper helper, String reason, TurtleCommandResult result, String what) {
        helper.assertTrue(reason.equals(refused(result)), what + ": " + refused(result));
    }

    private static void done(GameTestHelper helper, TurtleCommandResult result, String what) {
        helper.assertTrue(result.isSuccess(), what + ": " + refused(result));
    }

    /**
     * A place inside the cloud where its density is well under 1 (at the centre it clamps to 1, where a scoop that ignored the density would pass
     * the test), searched along a line out from the centre.
     */
    private static BlockPos thinSpot(DustField field, DustCloud cloud) {
        for (int step = 1; step <= 40; step++) {
            BlockPos spot = BlockPos.containing(cloud.center().add(cloud.radius() * step / 40.0, 0, 0));
            DustField.Sample sample = field.sample(Vec3.atCenterOf(spot));
            if (sample.inCloud() && sample.cloud().kind().equals(cloud.kind()) && sample.density() > 0.1 && sample.density() < 0.8) {
                return spot;
            }
        }
        throw new IllegalStateException("no spot of the cloud has a density between 0.1 and 0.8");
    }

    /** A place no cloud reaches, searched along a line away from the origin. */
    private static BlockPos emptySpot(DustField field) {
        for (int step = 1; step < 64; step++) {
            BlockPos spot = new BlockPos(step * 1024 + 7, 80, 7);
            if (!field.sample(Vec3.atCenterOf(spot)).inCloud()) {
                return spot;
            }
        }
        throw new IllegalStateException("every spot along the line is in a cloud");
    }

    /**
     * A turtle with the Cloud Collector scoops the cloud's dust into the Dust Tank in front of it, above it and below it, as much as the cloud's
     * density at the turtle's place and the config say; each scoop burns the turtle's fuel; a dig does nothing; a turtle with no fuel, a side with
     * no tank and a tank with no room for the scoop are each refused with a reason and no change.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "cc_dust_collector_turtle")
    public static void aTurtleWithTheCloudCollectorScoopsTheCloudIntoTheTankItFaces(GameTestHelper helper) {
        DustCloud cloud = DustGameTests.findCloud(DustGameTests.field(helper));
        BlockPos pos = thinSpot(DustGameTests.field(helper), cloud);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var collector = CCTurtleGameTests.upgrade(level, VoidReclaimer.id("dust_collector"));
            helper.assertTrue(collector != null, "CC has no turtle upgrade void_reclaimer:dust_collector: the datapack entry is not loaded");
            helper.assertTrue(ItemStack.isSameItem(collector.value().getCraftingItem(), new ItemStack(ModItems.CLOUD_COLLECTOR.get())),
                    "the upgrade's item is not the Cloud Collector: " + collector.value().getCraftingItem());
            ITurtleAccess turtle;
            try {
                turtle = CCTurtleGameTests.turtle(level, pos);
            } catch (ReflectiveOperationException e) {
                helper.fail("no CC turtle to test with: " + e);
                return;
            }
            turtle.setUpgrade(TurtleSide.LEFT, UpgradeData.ofDefault(collector));
            DustTankBlockEntity front = tank(level, pos.north());
            DustTankBlockEntity above = tank(level, pos.above());
            ResourceLocation kind = cloud.kind();
            DustField.Sample sample = DustField.of(level).sample(Vec3.atCenterOf(pos));
            helper.assertTrue(sample.inCloud() && sample.cloud().kind().equals(kind), "the turtle is not in the cloud it was put in");
            float scoop = (float) (sample.density() * Config.DUST_COLLECTOR_TURTLE_SCOOP.get());
            int cost = Config.DUST_COLLECTOR_TURTLE_FUEL.get();
            helper.assertTrue(scoop > 0f && cost > 0 && turtle.isFuelNeeded(), "a scoop of " + scoop + " dust for " + cost + " fuel, with fuel needed: " + turtle.isFuelNeeded());

            refusedWith(helper, "Out of fuel", use(turtle, TurtleVerb.ATTACK, Direction.NORTH), "a turtle with no fuel was not refused");
            helper.assertTrue(front.held().get(kind) == 0f, "a refused scoop put dust in the tank");

            turtle.setFuelLevel(3 * cost + cost / 2);
            helper.assertTrue(!use(turtle, TurtleVerb.DIG, Direction.NORTH).isSuccess(), "the collector dug");
            helper.assertTrue(front.held().get(kind) == 0f && turtle.getFuelLevel() == 3 * cost + cost / 2,
                    "a dig scooped or burnt fuel: " + front.held().get(kind) + " in the tank, " + turtle.getFuelLevel() + " fuel left");
            done(helper, use(turtle, TurtleVerb.ATTACK, Direction.NORTH), "the scoop in front");
            helper.assertTrue(Math.abs(front.held().get(kind) - scoop) < 1.0E-4f, "the tank holds " + front.held().get(kind) + " of " + kind + ", not " + scoop);
            helper.assertTrue(turtle.getFuelLevel() == 2 * cost + cost / 2, "a scoop did not burn " + cost + " fuel: " + turtle.getFuelLevel() + " left");
            done(helper, use(turtle, TurtleVerb.ATTACK, Direction.UP), "the scoop above");
            helper.assertTrue(Math.abs(above.held().get(kind) - scoop) < 1.0E-4f, "the tank above holds " + above.held().get(kind) + ", not " + scoop);
            helper.assertTrue(front.held().get(kind) - scoop < 1.0E-4f, "the scoop above went into the tank in front");

            refusedWith(helper, "No Dust Tank there", use(turtle, TurtleVerb.ATTACK, Direction.EAST), "a side with no tank");
            helper.assertTrue(turtle.getFuelLevel() == cost + cost / 2, "a refused scoop burnt fuel: " + turtle.getFuelLevel() + " left");

            // A tank takes the whole scoop or none of it.
            helper.assertTrue(front.dustSource().give(Map.of(kind, DustTankBlockEntity.capacity() - front.held().get(kind)), false), "the tank could not be filled to the brim");
            refusedWith(helper, "The tank has no room for it", use(turtle, TurtleVerb.ATTACK, Direction.NORTH), "a full tank");
            helper.assertTrue(turtle.getFuelLevel() == cost + cost / 2, "a scoop into a full tank burnt fuel: " + turtle.getFuelLevel() + " left");

            level.removeBlock(pos.north(), false);
            level.removeBlock(pos.above(), false);
            level.removeBlock(pos, false);
            // A broken tank lets its dust out as a puff, and this cloud is the one the dust tests fly through: a brim-full puff left here
            // filled their players' reserves whenever this batch ran before theirs.
            Vec3 frontSpill = Vec3.atCenterOf(pos.north());
            Vec3 aboveSpill = Vec3.atCenterOf(pos.above());
            DustSpills.forget(level, frontSpill);
            DustSpills.forget(level, aboveSpill);
            double reach = DustSpills.radius();
            helper.assertTrue(DustSpills.of(level).stream().noneMatch(spill -> spill.holds(frontSpill, reach) || spill.holds(aboveSpill, reach)),
                    "the broken tanks' dust was left in the cloud: " + DustSpills.of(level));
            helper.succeed();
        });
    }

    /** Outside every cloud a scoop is refused, whatever fuel the turtle has, and costs nothing. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "cc_dust_collector_turtle")
    public static void aTurtleOutsideEveryCloudScoopsNothing(GameTestHelper helper) {
        BlockPos pos = emptySpot(DustGameTests.field(helper));
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var collector = CCTurtleGameTests.upgrade(level, VoidReclaimer.id("dust_collector"));
            helper.assertTrue(collector != null, "CC has no turtle upgrade void_reclaimer:dust_collector");
            ITurtleAccess turtle;
            try {
                turtle = CCTurtleGameTests.turtle(level, pos);
            } catch (ReflectiveOperationException e) {
                helper.fail("no CC turtle to test with: " + e);
                return;
            }
            turtle.setUpgrade(TurtleSide.LEFT, UpgradeData.ofDefault(collector));
            DustTankBlockEntity front = tank(level, pos.north());
            turtle.setFuelLevel(10);
            TurtleCommandResult result = use(turtle, TurtleVerb.ATTACK, Direction.NORTH);
            helper.assertTrue("Not in a dust cloud".equals(refused(result)), "outside a cloud: " + refused(result));
            helper.assertTrue(front.held().total() == 0f, "a scoop outside a cloud put dust in the tank");
            helper.assertTrue(turtle.getFuelLevel() == 10, "a scoop outside a cloud burnt fuel: " + turtle.getFuelLevel() + " left");
            level.removeBlock(pos.north(), false);
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /**
     * The numbers the owner chose (2026-11-16, Running page row {@code n1116d-numbers}, "0.4 dust and 1 fuel"): a scoop gives 0.4 dust at full
     * density and costs 1 fuel. Asks the config's defaults, which a world's own config file may change but a new one starts from.
     */
    @GameTest(template = "empty", timeoutTicks = 20, batch = "cc_dust_collector_turtle")
    public static void aScoopStartsAt04DustAndOneFuel(GameTestHelper helper) {
        helper.assertTrue(Math.abs(Config.DUST_COLLECTOR_TURTLE_SCOOP.getDefault() - 0.4) < 1.0E-9,
                "a scoop starts at " + Config.DUST_COLLECTOR_TURTLE_SCOOP.getDefault() + " dust, not 0.4");
        helper.assertTrue(Config.DUST_COLLECTOR_TURTLE_FUEL.getDefault() == 1, "a scoop starts at " + Config.DUST_COLLECTOR_TURTLE_FUEL.getDefault() + " fuel, not 1");
        helper.succeed();
    }
}
