package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.space.ModDimensions;
import dev.ryanhcode.sable.network.packets.tcp.ClientboundStartTrackingSubLevelPacket;
import dev.ryanhcode.sable.network.packets.tcp.ClientboundStopTrackingSubLevelPacket;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A client that has gone to another level is not told to forget the vessels of the one it left ({@code ship/ShipsLeftBehind}). Sable names
 * them by their plot's number alone, which may by then be another vessel's: in the two-player run of 2026-12-24 both clients dropped the
 * ship they had just come through the portal on, and its deck was neither seen nor solid.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class ShipsLeftBehindGameTests {
    private ShipsLeftBehindGameTests() {}

    /** Two vessels, one of which goes in the very tick the traveller does, as a ship through the portal goes from the side it leaves. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void oneWhoWentToAnotherLevelIsNotToldToForgetItsShips(GameTestHelper helper) {
        BlockPos goes = new BlockPos(1_865_000, 200, 3_000), stays = goes.east(8);
        MinecraftServer server = helper.getLevel().getServer();
        TestAreas.inEntityTickingArea(helper, goes, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            AeronauticsGameTests.clearArea(server, space, goes);
            deck(server, space, goes);
            deck(server, space, stays);
            ServerPlayer traveller = TestPlayers.survivalInDeepSpace(helper, goes.getX() + 4, 203, 3_000);
            ServerPlayer stayer = TestPlayers.survivalInDeepSpace(helper, goes.getX() + 4, 203, 3_002);
            ServerSubLevel[] ships = new ServerSubLevel[2];
            TestPlayers.Recorder[] told = new TestPlayers.Recorder[2];
            helper.startSequence().thenIdle(2).thenExecute(() -> {
                AeronauticsGameTests.nameShip(server, space, goes);
                AeronauticsGameTests.nameShip(server, space, stays);
                ships[0] = AeronauticsGameTests.shipNamed(space, goes);
                ships[1] = AeronauticsGameTests.shipNamed(space, stays);
                helper.assertTrue(ships[0] != null && ships[1] != null && ships[0] != ships[1], "not two ships");
            }).thenWaitUntil(() -> {
                for (ServerSubLevel ship : ships) {
                    helper.assertTrue(ship.getTrackingPlayers().contains(traveller.getUUID()) && ship.getTrackingPlayers().contains(stayer.getUUID()), "the ships are not shown to both yet");
                }
            }).thenExecute(() -> {
                told[0] = TestPlayers.record(traveller, ClientboundStopTrackingSubLevelPacket.TYPE);
                told[1] = TestPlayers.record(stayer, ClientboundStopTrackingSubLevelPacket.TYPE);
                traveller.teleportTo(server.getLevel(RuinedEarth.DIMENSION), 1_865_000, 260, 3_000, 0, 0);
                AeronauticsGameTests.removeShip(server, space, goes);
            }).thenIdle(5).thenExecute(() -> {
                int away = told[0].everySent().size(), here = told[1].everySent().size();
                boolean listed = ships[1].getTrackingPlayers().contains(traveller.getUUID()), still = ships[1].getTrackingPlayers().contains(stayer.getUUID());
                TestPlayers.stopRecording(traveller);
                TestPlayers.stopRecording(stayer);
                TestPlayers.remove(traveller);
                // One who comes back in the same level keeps its ships, client and all, so the list has to hold them until Sable looks again.
                ServerPlayer back = server.getPlayerList().respawn(stayer, false, Entity.RemovalReason.KILLED);
                boolean same = back.level() == space, kept = ships[1].getTrackingPlayers().contains(back.getUUID());
                TestPlayers.remove(back);
                AeronauticsGameTests.removeShip(server, space, stays);
                helper.assertTrue(here == 1 && still, "one who stayed is told of the ship that went, and is shown the other still: told " + here + ", shown " + still);
                helper.assertTrue(away == 0 && !listed, "one in another level was told to forget " + away + " ships, listed still: " + listed);
                helper.assertTrue(same && kept, "one back in the same level (" + same + ") is off the list of its ships: " + !kept);
            }).thenSucceed();
        });
    }

    /** One who dies beside a ship comes back in deep space, which fires no change of dimension. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void oneWhoRespawnsInAnotherLevelIsNotToldToForgetItsShips(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_865_400, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel level = server.getLevel(RuinedEarth.DIMENSION);
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                level.setChunkForced((pos.getX() >> 4) + x, (pos.getZ() >> 4) + z, true);
            }
        }
        ServerPlayer player = TestPlayers.survivalOnRuinedEarth(helper, pos.getX() + 4, 203, pos.getZ());
        ServerSubLevel[] ship = new ServerSubLevel[1];
        TestPlayers.Recorder[] told = new TestPlayers.Recorder[1];
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(level.isPositionEntityTicking(pos), "the area does not tick")).thenIdle(2).thenExecute(() -> {
            AeronauticsGameTests.clearArea(server, level, pos);
            deck(server, level, pos);
        }).thenIdle(2).thenExecute(() -> {
            AeronauticsGameTests.nameShip(server, level, pos);
            ship[0] = AeronauticsGameTests.shipNamed(level, pos);
            helper.assertTrue(ship[0] != null, "no ship");
        }).thenWaitUntil(() -> helper.assertTrue(ship[0].getTrackingPlayers().contains(player.getUUID()), "the ship is not shown yet")).thenExecute(() -> {
            told[0] = TestPlayers.record(player, ClientboundStopTrackingSubLevelPacket.TYPE, ClientboundStartTrackingSubLevelPacket.TYPE);
            server.getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
        }).thenIdle(5).thenExecute(() -> {
            ServerPlayer reborn = server.getPlayerList().getPlayer(player.getUUID());
            boolean elsewhere = reborn != null && reborn.level().dimension() == ModDimensions.DEEP_SPACE, listed = ship[0].getTrackingPlayers().contains(player.getUUID());
            long stops = told[0].all(ClientboundStopTrackingSubLevelPacket.class).size();
            if (reborn != null) {
                TestPlayers.stopRecording(reborn);
                TestPlayers.remove(reborn);
            }
            AeronauticsGameTests.removeShip(server, level, pos);
            helper.assertTrue(elsewhere, "they did not come back in deep space");
            helper.assertTrue(stops == 0 && !listed, "one back in another level was told to forget " + stops + " ships, listed still: " + listed);
        }).thenSucceed();
    }

    private static void deck(MinecraftServer server, ServerLevel level, BlockPos at) {
        int x = at.getX(), y = at.getY(), z = at.getZ();
        AeronauticsGameTests.command(server, level, at, "fill " + (x - 1) + " " + y + " " + (z - 1) + " " + (x + 1) + " " + y + " " + (z + 1) + " minecraft:stone");
        AeronauticsGameTests.command(server, level, at, "sable assemble connected " + x + " " + y + " " + z);
    }
}
