package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.TickCost;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.space.hold.HoldRule;
import com.voidreclaimer.space.hold.Holds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** {@code /void_reclaimer debug tickcost}: a short measurement names every covered handler, and nothing is timed once it has ended. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TickCostGameTests {
    private static final int TICKS = 10;
    /** Where the test's Helm stands, two blocks west of the player. */
    private static final BlockPos HELM = new BlockPos(693_498, 80, 0);
    /** The stone the test's held pig stands on, two blocks south of the player. */
    private static final BlockPos FLOOR = new BlockPos(693_500, 79, 2);
    /** Ticks watched after the report, in which nothing may be timed. */
    private static final int AFTER = 5;

    private TickCostGameTests() {}

    /**
     * A player ticks (the body's energy) in an entity-ticking chunk of deep space beside a loose item (the field's pull), a Helm on no
     * ship (its own tick) and a pig held in the world's frame on a stone (its held travel), and the server and level ticks run the rest
     * (the jump spools' tick runs with none spooling), so every covered handler runs in the measurement and has a line of its own.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aMeasurementNamesEveryCoveredHandlerAndNothingIsTimedAfter(GameTestHelper helper) {
        BlockPos origin = new BlockPos(693_500, 80, 0);
        NaniteGameTests.inEntityTickingArea(helper, origin, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ItemEntity item = new ItemEntity(space, origin.getX() + 1.5, origin.getY(), origin.getZ() + 0.5, new ItemStack(Items.STONE));
            item.setNeverPickUp();
            space.addFreshEntity(item);
            space.setBlock(HELM, ModBlocks.HELM.get().defaultBlockState(), 3);
            space.setBlock(FLOOR, Blocks.STONE.defaultBlockState(), 3);
            Pig pig = EntityType.PIG.create(space);
            pig.moveTo(FLOOR.getX() + 0.5, FLOOR.getY() + 1.0, FLOOR.getZ() + 0.5, 0f, 0f);
            pig.goalSelector.removeAllGoals(goal -> true);
            space.addFreshEntity(pig);
            Holds.holdInWorld(pig, Direction.UP, 0.08, HoldRule.axis(Direction.UP));
            List<Entity> things = List.of(item, pig);
            MinecraftServer server = space.getServer();
            List<List<String>> reports = new ArrayList<>();
            String refused = TickCost.begin(server, TICKS, reports::add);
            if (refused != null) {
                done(player, things);
                helper.fail("the measurement didn't start: " + refused);
                return;
            }
            String second = TickCost.begin(server, TICKS, lines -> {});
            if (second == null) {
                done(player, things);
                helper.fail("a second measurement started beside the first");
                return;
            }
            untilReported(helper, player, things, reports, 0);
        });
    }

    /** Ticks the player each tick until the report comes, then checks it. */
    private static void untilReported(GameTestHelper helper, ServerPlayer player, List<Entity> things, List<List<String>> reports, int waited) {
        player.doTick();
        if (reports.isEmpty()) {
            if (waited > TICKS + 20) {
                done(player, things);
                helper.fail("no report after " + waited + " ticks");
                return;
            }
            helper.runAfterDelay(1, () -> untilReported(helper, player, things, reports, waited + 1));
            return;
        }
        List<String> lines = reports.get(0);
        String all = String.join("\n", lines);
        if (!lines.get(0).startsWith("Tick cost over " + TICKS + " ticks:")) {
            done(player, things);
            helper.fail("the report doesn't start with its ticks: " + all);
            return;
        }
        for (String name : TickCost.COVERED) {
            if (lines.stream().noneMatch(line -> line.startsWith("  " + name + ": "))) {
                done(player, things);
                helper.fail("the report has no line for " + name + ":\n" + all);
                return;
            }
        }
        long timed = TickCost.timed();
        helper.runAfterDelay(1, () -> afterReport(helper, player, things, reports, timed, 1));
    }

    /** With no measurement running, ticking the same handlers times nothing and no second report comes. */
    private static void afterReport(GameTestHelper helper, ServerPlayer player, List<Entity> things, List<List<String>> reports, long timed, int tick) {
        player.doTick();
        if (TickCost.timed() != timed || TickCost.running() || reports.size() != 1) {
            done(player, things);
            helper.fail("timing went on after the report: " + (TickCost.timed() - timed) + " more calls timed, " + reports.size() + " reports");
            return;
        }
        if (tick < AFTER) {
            helper.runAfterDelay(1, () -> afterReport(helper, player, things, reports, timed, tick + 1));
            return;
        }
        done(player, things);
        helper.succeed();
    }

    private static void done(ServerPlayer player, List<Entity> things) {
        ServerLevel space = player.serverLevel();
        for (Entity thing : things) {
            Holds.release(thing);
            thing.discard();
        }
        TestPlayers.remove(player);
        // Its top first, which a Helm grows over itself once a second.
        space.setBlock(HELM.above(), Blocks.AIR.defaultBlockState(), 3);
        space.setBlock(HELM, Blocks.AIR.defaultBlockState(), 3);
        space.setBlock(FLOOR, Blocks.AIR.defaultBlockState(), 3);
    }
}
