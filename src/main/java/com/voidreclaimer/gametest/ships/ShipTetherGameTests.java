package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.Config;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.StationAssembly;
import com.voidreclaimer.tether.Tether;
import com.voidreclaimer.tether.TetherData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A Tether Anchor built into a ship (Aeronautics suite). Its place is in the ship's own coordinates, far off in the ship's plot, so the
 * leash, the winch and the recall teleport go through the ship's pose to where it is in the world.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class ShipTetherGameTests {
    private ShipTetherGameTests() {}

    private static void assertOutOfReach(GameTestHelper helper, net.minecraft.world.entity.player.Player player, GlobalPos anchor, String why) {
        player.setData(ModAttachments.TETHER, TetherData.NONE.withClip(anchor).withClipped(false));
        helper.assertTrue(why.equals(Tether.outOfReach(player)), "a recall to " + anchor + " says " + Tether.outOfReach(player) + ", not " + why);
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aTetherAnchorAboardAShipRecallsToTheShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(114_500, 200, 3_000);
        String name = "vr_test_" + pos.getX();
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        int chunkX = pos.getX() >> 4, chunkZ = pos.getZ() >> 4;
        space.setChunkForced(chunkX, chunkZ, true);
        helper.runAfterDelay(5, () -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            AeronauticsGameTests.command(server, space, pos, "fill " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + pos.getX() + " " + pos.getY() + " " + (pos.getZ() + 2) + " minecraft:stone");
            AeronauticsGameTests.command(server, space, pos, "sable assemble connected " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos.south());
                var ship = StationGameTests.shipNamed(space, name);
                helper.assertTrue(ship != null, "the ship was not built");
                BlockPos anchor = StationAssembly.blocksOf(space, ship).get(0).above();
                space.setBlock(anchor, ModBlocks.TETHER_ANCHOR.get().defaultBlockState(), 3);
                Vec3 inWorld = ship.logicalPose().transformPosition(Vec3.atCenterOf(anchor));
                double far = Config.RECALL_PULL_RANGE.get() + 50;
                var player = TestPlayers.survivalInDeepSpace(helper, inWorld.x + far, inWorld.y, inWorld.z);
                try {
                    player.setData(ModAttachments.TETHER, TetherData.NONE.withClip(GlobalPos.of(space.dimension(), anchor)).withClipped(false));
                    Vec3 point = Tether.anchorPoint(player);
                    helper.assertTrue(point != null && point.distanceTo(inWorld) < 0.01,
                            "the anchor's point is " + point + ", not where the ship has it, " + inWorld + " (its place aboard is " + anchor + ")");
                    helper.assertTrue(Tether.outOfReach(player) == null, "an anchor on a loaded ship is out of reach: " + Tether.outOfReach(player));
                    // Its ship unloaded: the same cell of a plot no ship is in. It is in this dimension, so the line must not name another.
                    BlockPos away = anchor;
                    while (com.voidreclaimer.ship.Ships.shipAt(space, away) != null) {
                        away = away.east(1_024);
                    }
                    helper.assertTrue(com.voidreclaimer.ship.Ships.inPlots(space, away), "the test's empty plot is outside the plots: " + away);
                    assertOutOfReach(helper, player, GlobalPos.of(space.dimension(), away), "ship_away");
                    assertOutOfReach(helper, player, GlobalPos.of(net.minecraft.world.level.Level.NETHER, away), "other_dimension");
                    player.setData(ModAttachments.TETHER, TetherData.NONE.withClip(GlobalPos.of(space.dimension(), anchor)).withClipped(false));
                    Tether.setRecallHeld(player, true);
                    for (int i = 0; i < Tether.TELEPORT_HOLD_TICKS; i++) {
                        player.doTick();
                    }
                    Tether.setRecallHeld(player, false);
                    double distance = player.position().distanceTo(inWorld);
                    helper.assertTrue(distance < 3, "the recall teleport did not bring the player to the ship's anchor: " + distance + " away, at " + player.position());
                } finally {
                    TestPlayers.remove(player);
                    StationGameTests.remove(server, space, pos, name);
                }
                helper.succeed();
            });
        });
    }
}
