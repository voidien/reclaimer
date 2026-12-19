package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.debug.RandomTickReadout;
import com.voidreclaimer.debug.RandomTickWatch;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Whether the blocks aboard a Sable vessel random tick (known issue L168: block wear runs only from a random tick, and so do crops grown
 * aboard a station). Vanilla's {@code ServerChunkCache.tickChunks} random ticks a chunk only when a player is near enough for mobs to
 * spawn there (within 128 blocks across), or when a ticket forces its ticks; a forced chunk ({@code setChunkForced}) is loaded but not
 * random ticked. Sable answers that question for a vessel's plot by whether the vessel has any player tracking it (one within its
 * {@code sub_level_tracking_range}, 320 blocks by default). So a vessel's blocks random tick as the world's do: with a player near, and
 * not without one.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class ShipRandomTickGameTests {
    private ShipRandomTickGameTests() {}

    /** The random tick speed changes every loaded chunk on the server, so the test has a batch of its own. */
    private static final String BATCH = "ship_random_ticks";
    /** A quarter of a section's blocks a tick, so one block is picked about every fourth tick (vanilla's default is 3 in 4,096). */
    private static final int SPEED = 1_024;
    /** How long each half watches: at {@link #SPEED} a block is missed for all of it about once in three million runs. */
    private static final int TICKS = 60;
    private static final BlockState WET = Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, FarmBlock.MAX_MOISTURE);

    /** A test that failed halfway left the fast random ticks on: put back vanilla's default. */
    @AfterBatch(batch = BATCH)
    public static void slowTheRandomTicksAgain(ServerLevel level) {
        GameRules.IntegerValue rule = level.getGameRules().getRule(GameRules.RULE_RANDOMTICKING);
        if (rule.get() == SPEED) {
            rule.set(3, level.getServer());
        }
        RandomTickWatch.stop();
    }

    /**
     * Wet farmland with no water near dries by one step each random tick, so its moisture counts the random ticks it was given, up to
     * eight (then it is dirt, which does not random tick). The same farmland stands in the world and on a vessel's deck in deep space.
     * The vessel's is counted by {@code debug randomtick watch} (the real count, any block; n1218h-idea-rtick-proxies, the owner's
     * Build it of 2026-12-18), its moisture kept only as a cross-check; the world's, the control, by its moisture (one watch at a time). With a test player a few blocks away both dry; with no
     * player near (the player logged out) neither does, the vessel's as the world's, though both stay loaded (the world's chunks are
     * forced and the vessel is still there). The rule is vanilla's, applied by Sable to the plot: crops aboard a station with no
     * player near grow nothing, as a farm in the world doesn't.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void aVesselsBlocksRandomTickWithAPlayerNearAndNotWithoutOneLikeTheWorlds(GameTestHelper helper) {
        BlockPos pos = new BlockPos(168_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        TestAreas.inEntityTickingArea(helper, pos, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            AeronauticsGameTests.clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            BlockPos ashore = pos.offset(6, 1, 0);
            // The vessel: a 3 x 3 stone deck with farmland in its middle. The control: the same farmland on a stone block in the world.
            AeronauticsGameTests.command(server, space, pos, "fill " + (x - 1) + " " + y + " " + (z - 1) + " " + (x + 1) + " " + y + " " + (z + 1) + " minecraft:stone");
            space.setBlock(pos.above(), WET, 3);
            space.setBlock(ashore.below(), Blocks.STONE.defaultBlockState(), 3);
            space.setBlock(ashore, WET, 3);
            helper.runAfterDelay(5, () -> {
                AeronauticsGameTests.command(server, space, pos, "sable assemble connected " + x + " " + y + " " + z);
                helper.runAfterDelay(1, () -> {
                    AeronauticsGameTests.nameShip(server, space, pos);
                    var ship = AeronauticsGameTests.shipNamed(space, pos);
                    BlockPos aboard = ship == null ? null : farmlandIn(space, ship);
                    if (aboard == null) {
                        AeronauticsGameTests.removeShip(server, space, pos);
                        space.setBlock(ashore, Blocks.AIR.defaultBlockState(), 3);
                        helper.fail("no farmland aboard the vessel " + ship);
                        return;
                    }
                    GameRules.IntegerValue rule = space.getGameRules().getRule(GameRules.RULE_RANDOMTICKING);
                    int speedBefore = rule.get();
                    rule.set(SPEED, server);
                    ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, x + 3.5, y + 3, z + 0.5);
                    space.setBlock(aboard, WET, 3);
                    space.setBlock(ashore, WET, 3);
                    // debug randomtick watch counts the same ticks, in the plot (backlog item n1201g-randomtick-count): read before it ends.
                    String watchRefused = RandomTickWatch.arm(space, aboard, TICKS * 2, result -> {});
                    helper.runAfterDelay(TICKS, () -> {
                        List<String> seen = new ArrayList<>();
                        int aboardNear = RandomTickWatch.countSoFar();
                        RandomTickWatch.stop();
                        int aboardNearDried = ticksSeen(space.getBlockState(aboard));
                        int ashoreNear = ticksSeen(space.getBlockState(ashore));
                        boolean tracked = ship.getTrackingPlayers().contains(player.getUUID());
                        seen.add("with a player near: debug randomtick watch counted " + aboardNear + " random ticks aboard"
                                + (watchRefused == null ? "" : " (refused: " + watchRefused + ")") + ", its farmland dried by " + aboardNearDried
                                + " (the player tracks the vessel: " + tracked + "), " + ashoreNear + " in the world");
                        // The readout (debug randomtick) on the same farmland, set wet again so it random ticks, while the player is near.
                        String name = player.getGameProfile().getName();
                        space.setBlock(aboard, WET, 3);
                        RandomTickReadout.Facts readNear = RandomTickReadout.read(space, aboard);
                        TestPlayers.remove(player);
                        helper.runAfterDelay(5, () -> {
                            space.setBlock(aboard, WET, 3);
                            space.setBlock(ashore, WET, 3);
                            String aloneRefused = RandomTickWatch.arm(space, aboard, TICKS * 2, result -> {});
                            helper.runAfterDelay(TICKS, () -> {
                                int aboardAlone = RandomTickWatch.countSoFar();
                                RandomTickWatch.stop();
                                int ashoreAlone = ticksSeen(space.getBlockState(ashore));
                                boolean stillThere = AeronauticsGameTests.shipNamed(space, pos) != null && !ship.isRemoved();
                                int trackers = ship.getTrackingPlayers().size();
                                // Still wet (nothing ticked it), so the readout says why not: the vessel has no tracker and nothing forces its ticks.
                                RandomTickReadout.Facts readAlone = RandomTickReadout.read(space, aboard);
                                seen.add("with no player near: debug randomtick watch counted " + aboardAlone + " random ticks aboard"
                                        + (aloneRefused == null ? "" : " (refused: " + aloneRefused + ")") + " (the vessel still there: " + stillThere + ", "
                                        + trackers + " players tracking it), " + ashoreAlone + " in the world");
                                // Clean up first, so a failed check leaves nothing for the next run.
                                rule.set(speedBefore, server);
                                AeronauticsGameTests.removeShip(server, space, pos);
                                space.setBlock(ashore, Blocks.AIR.defaultBlockState(), 3);
                                space.setBlock(ashore.below(), Blocks.AIR.defaultBlockState(), 3);
                                helper.assertTrue(aboardNear > 0, "the farmland aboard the vessel was never random ticked with a player near: " + seen);
                                // Exact, not capped: the eighth tick makes it dirt, which never random ticks, so the real count stops there too.
                                helper.assertTrue(aboardNearDried == aboardNear, "the farmland aboard did not dry by the watch's count: " + seen);
                                helper.assertTrue(ashoreNear > 0, "the world's farmland near a player was never random ticked, so the test shows nothing: " + seen);
                                helper.assertTrue(stillThere, "the vessel went while no player was near, so its farmland could not tick: " + seen);
                                helper.assertTrue(aloneRefused == null && aboardAlone == 0, "the farmland aboard the vessel was random ticked with no player near: " + seen);
                                helper.assertTrue(ashoreAlone == 0, "the world's farmland was random ticked with no player near: " + seen);
                                List<String> nearLines = RandomTickReadout.lines(readNear);
                                helper.assertTrue(readNear.where().contains("in the plot of ship \"vr_test_" + x + "\""),
                                        "the readout does not name the ship's plot: " + nearLines);
                                helper.assertTrue(readNear.ship() != null && readNear.ship().startsWith("1 player tracks the vessel (" + name + ")"),
                                        "the readout does not name the vessel's tracker: " + nearLines);
                                helper.assertTrue(RandomTickReadout.ticks(readNear) && readNear.playerNear(),
                                        "the farmland aboard with a player near does not read as random ticking: " + nearLines);
                                helper.assertTrue(readAlone.ship() != null && readAlone.ship().startsWith("0 players track the vessel,"),
                                        "the readout alone names a tracker: " + RandomTickReadout.lines(readAlone));
                                helper.assertTrue(RandomTickReadout.whyNot(readAlone).equals(List.of("no player tracks the vessel, and no ticket forces its ticks")),
                                        "the farmland aboard with no player near: " + RandomTickReadout.lines(readAlone));
                                helper.succeed();
                            });
                        });
                    });
                });
            });
        });
    }

    /** Where the farmland stands in the vessel's plot, or null. */
    private static BlockPos farmlandIn(ServerLevel space, dev.ryanhcode.sable.sublevel.ServerSubLevel ship) {
        var box = ship.getPlot().getBoundingBox();
        for (BlockPos at : BlockPos.betweenClosed(box.minX() - 1, box.minY() - 1, box.minZ() - 1, box.maxX() + 1, box.maxY() + 1, box.maxZ() + 1)) {
            if (space.getBlockState(at).is(Blocks.FARMLAND)) {
                return at.immutable();
            }
        }
        return null;
    }

    /**
     * How many random ticks farmland set down wet has had: each dries it one step, and the eighth turns it to dirt (it has no crop on
     * it), so dirt counts as 8. Anything else counts as -1.
     */
    private static int ticksSeen(BlockState state) {
        if (state.is(Blocks.FARMLAND)) {
            return FarmBlock.MAX_MOISTURE - state.getValue(FarmBlock.MOISTURE);
        }
        return state.is(Blocks.DIRT) ? FarmBlock.MAX_MOISTURE + 1 : -1;
    }
}
