package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.ship.ShipTickets;
import com.voidreclaimer.shipcam.ScreenJoin;
import com.voidreclaimer.shipcam.VideoScreenBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A joined Video Screen's feed and join through its ship's assembly and a restart (ship cameras PR 4, {@code cam-screen}): Sable lifts a
 * block as a piston moves one, so a screen it lifts is neither cut nor joined again, and loading joins nothing. Part of the Aeronautics
 * suite; the world's screen tests are {@code VideoScreenGameTests}.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class VideoScreenShipGameTests {
    private VideoScreenShipGameTests() {}

    private static final BlockPos RESTART_SPOT = new BlockPos(928_000, 200, 3_000);
    private static final UUID RESTART_HOLDER = new UUID(217L, 928L);
    /** The feed the screen is given: any id will do, the camera need not exist. */
    private static final int FEED = 42;

    /**
     * Before: two screens on a deck join into one 2 by 1 with a feed; the deck is assembled into a ship, kept loaded by a ticket, and the
     * two screens aboard are still one 2 by 1 screen with that feed, a moment after (when a screen whose neighbour changed looks).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aScreenKeepsItsFeedAndJoinThroughAssemblyAndARestartBeforeRestart(GameTestHelper helper) {
        BlockPos pos = RESTART_SPOT;
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = TestPlayers.deepSpace(helper);
        int chunkX = pos.getX() >> 4, chunkZ = pos.getZ() >> 4;
        space.setChunkForced(chunkX, chunkZ, true);
        helper.runAfterDelay(5, () -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            AeronauticsGameTests.command(server, space, pos, "fill " + x + " " + y + " " + z + " " + (x + 2) + " " + y + " " + (z + 2) + " minecraft:stone");
            BlockPos at = pos.above();
            VideoScreenGameTests.place(space, at, Direction.SOUTH);
            VideoScreenGameTests.place(space, at.east(), Direction.SOUTH);
            ScreenJoin.setFeed(VideoScreenGameTests.screen(space, at), FEED);
            List<String> log = new ArrayList<>(AeronauticsGameTests.command(server, space, pos, "sable assemble connected " + x + " " + y + " " + z));
            helper.runAfterDelay(1, () -> {
                AeronauticsGameTests.nameShip(server, space, pos);
                var ship = AeronauticsGameTests.shipNamed(space, pos);
                helper.assertTrue(ship != null, "the ship was not built: " + log);
                helper.assertTrue(ShipTickets.hold(space, ship, RESTART_HOLDER), "the ticket was refused");
                space.setChunkForced(chunkX, chunkZ, false);
                helper.runAfterDelay(5, () -> {
                    helper.assertTrue(space.getBlockState(at).isAir(), "the screen is still in the world: " + space.getBlockState(at));
                    String wrong = joinedAboard(space, "vr_test_" + x);
                    helper.assertTrue(wrong == null, "aboard the ship, " + wrong);
                    helper.succeed();
                });
            });
        });
    }

    /** After: the ship back, its two screens are still one 2 by 1 screen with the feed. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aScreenKeepsItsFeedAndJoinThroughAssemblyAndARestartAfterRestart(GameTestHelper helper) {
        BlockPos pos = RESTART_SPOT;
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = TestPlayers.deepSpace(helper);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        StationGameTests.whenShip(helper, space, "vr_test_" + pos.getX(), true, 40, () -> helper.runAfterDelay(5, () -> {
            var ship = AeronauticsGameTests.shipNamed(space, pos);
            String wrong = joinedAboard(space, "vr_test_" + pos.getX());
            space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false);
            ShipTickets.release(space, ship, RESTART_HOLDER);
            AeronauticsGameTests.removeShip(server, space, pos);
            helper.assertTrue(wrong == null, "after the restart, " + wrong);
            helper.succeed();
        }));
    }

    /** What is wrong with the screens aboard the ship named {@code name}, which should be one 2 by 1 screen showing {@link #FEED}; null if nothing. */
    private static String joinedAboard(ServerLevel space, String name) {
        List<VideoScreenBlockEntity> screens = new ArrayList<>();
        for (var ship : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
            if (!ship.isRemoved() && name.equals(ship.getName())) {
                for (BlockPos p : com.voidreclaimer.ship.Ships.blocksOf(space, ship)) {
                    if (space.getBlockEntity(p) instanceof VideoScreenBlockEntity screen) {
                        screens.add(screen);
                    }
                }
            }
        }
        if (screens.size() != 2) {
            return screens.size() + " screens are aboard, not 2";
        }
        int columns = 0;
        for (VideoScreenBlockEntity screen : screens) {
            if (screen.wide() != 2 || screen.high() != 1 || screen.row() != 0 || screen.feed() != FEED) {
                return "a screen is column " + screen.column() + ", row " + screen.row() + " of " + screen.wide() + " by " + screen.high()
                        + " with feed " + screen.feed() + ", not part of a 2 by 1 with feed " + FEED;
            }
            columns |= 1 << screen.column();
        }
        if (columns != 0b11) {
            return "the two screens do not hold columns 0 and 1: " + Integer.toBinaryString(columns);
        }
        // Each column where its joined screen says it is: a swapped or mirrored pair finds no partner there.
        int found = com.voidreclaimer.shipcam.ScreenJoin.screensOf(screens.get(0)).size();
        return found == 2 ? null : "from one screen its joined screen finds " + found + " screens where it counts them, not 2";
    }
}
