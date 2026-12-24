package com.voidreclaimer.gametest.held;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.RestartTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * What a player rides aboard a vessel, a minecart or a contraption a bearing moves, is the vessel's and not the player's: every save writes
 * it with the vessel ({@code SeatBack.staysAboard}), and a vessel that unloads leaves its rider in the world. The logouts are in
 * {@link HeldLoginGameTests}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RiddenAboardGameTests {
    private static final BlockPos CRASH = new BlockPos(1_862_000, 230, 21_000);
    private static final BlockPos UNLOAD = new BlockPos(1_863_000, 230, 21_000);
    private static final UUID ON_BEARING = UUID.fromString("5b1f0a52-6f0e-4a57-9f3e-0d4a1c9e7721");
    private static final UUID IN_CART = UUID.fromString("5b1f0a52-6f0e-4a57-9f3e-0d4a1c9e7722");

    private RiddenAboardGameTests() {}

    /** A driven bearing with a seat on it in the middle of the deck, and a rail beside it. */
    private static void rig(ServerLevel level, BlockPos top) {
        level.setBlock(top, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.UP), 3);
        level.setBlock(top.above(), AllBlocks.MECHANICAL_BEARING.getDefaultState().setValue(BlockStateProperties.FACING, Direction.UP), 3);
        level.setBlock(top.above(2), AllBlocks.SEATS.get(DyeColor.WHITE).getDefaultState(), 3);
        level.setBlock(top.east(3), Blocks.RAIL.defaultBlockState(), 3);
    }

    private static BlockPos rail(ServerLevel space, ServerSubLevel ship) {
        for (BlockPos block : StationAssembly.blocksOf(space, ship)) {
            if (space.getBlockState(block).is(Blocks.RAIL)) {
                return block.immutable();
            }
        }
        return null;
    }

    /** The minecarts standing round the rail aboard {@code ship}. */
    private static List<Minecart> carts(ServerLevel space, ServerSubLevel ship) {
        BlockPos rail = rail(space, ship);
        return rail == null ? List.of() : space.getEntitiesOfClass(Minecart.class, new AABB(rail).inflate(2.0));
    }

    /** Puts {@code rider} on a new minecart on the rail aboard {@code ship}, in the world where the cart is. */
    private static Minecart ride(GameTestHelper helper, ServerLevel space, ServerSubLevel ship, ServerPlayer rider) {
        BlockPos rail = rail(space, ship);
        helper.assertTrue(rail != null, "no rail aboard");
        Minecart cart = new Minecart(space, rail.getX() + 0.5, rail.getY() + 0.0625, rail.getZ() + 0.5);
        space.addFreshEntity(cart);
        Vec3 spot = ship.logicalPose().transformPosition(cart.position());
        rider.teleportTo(space, spot.x, spot.y + 0.5, spot.z, 0f, 0f);
        TestPlayers.acceptTeleports(rider);
        helper.assertTrue(rider.startRiding(cart, true) && Ships.inPlots(space, cart.blockPosition()), "the rider is not in a cart in the plot");
        rider.setPos(spot);
        return cart;
    }

    /** One rides a bearing's contraption and one a minecart as the world is saved, and the server crashes. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void whatIsRiddenAboardOutlivesACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, CRASH, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, CRASH, 4, new Quaterniond(), RiddenAboardGameTests::rig);
            helper.startSequence()
                    .thenIdle(5)
                    .thenExecute(() -> {
                        for (BlockPos block : StationAssembly.blocksOf(space, deck.ship())) {
                            if (space.getBlockEntity(block) instanceof MechanicalBearingBlockEntity bearing && !bearing.isRunning()) {
                                bearing.assemble();
                            }
                        }
                        AbstractContraptionEntity moving = HeldLoginGameTests.contraption(space, deck.ship());
                        helper.assertTrue(moving != null, "the bearing did not take its seat along");
                        ServerPlayer sits = TestPlayers.joinAs(helper, ON_BEARING, "vr_test_rides_bearing");
                        Vec3 spot = deck.ship().logicalPose().transformPosition(moving.position());
                        sits.teleportTo(space, spot.x, spot.y + 0.5, spot.z, 0f, 0f);
                        TestPlayers.acceptTeleports(sits);
                        moving.addSittingPassenger(sits, 0);
                        ServerPlayer drives = TestPlayers.joinAs(helper, IN_CART, "vr_test_rides_cart");
                        Minecart cart = ride(helper, space, deck.ship(), drives);
                        space.getServer().saveEverything(true, true, true);
                        helper.assertTrue(sits.getVehicle() == moving && drives.getVehicle() == cart, "a save took a rider off: " + sits.getVehicle() + ", " + drives.getVehicle());
                        RestartTests.saveLevelData(space);
                        RestartTests.saveLevelData(space.getServer().overworld());
                    })
                    .thenExecute(RestartTests::crash);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void whatIsRiddenAboardOutlivesACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                space.setChunkForced((CRASH.getX() >> 4) + dx, (CRASH.getZ() >> 4) + dz, true);
            }
        }
        ServerPlayer[] back = new ServerPlayer[2];
        ServerSubLevel[] ship = new ServerSubLevel[1];
        helper.startSequence()
                .thenWaitUntil(() -> {
                    List<ServerSubLevel> near = HeldDecks.shipsNear(space, CRASH, 16);
                    helper.assertTrue(near.size() == 1, near.size() + " decks are back");
                    ship[0] = near.get(0);
                })
                // Before anyone is back, so nothing here comes from a player's save.
                .thenWaitUntil(() -> {
                    AbstractContraptionEntity moving = HeldLoginGameTests.contraption(space, ship[0]);
                    helper.assertTrue(moving != null && moving.getContraption().getBlocks().size() == 1, "the contraption is not aboard with its block: " + moving);
                    helper.assertTrue(carts(space, ship[0]).size() == 1, "carts aboard: " + carts(space, ship[0]));
                })
                .thenExecute(() -> {
                    back[0] = TestPlayers.joinAs(helper, ON_BEARING, "vr_test_rides_bearing");
                    back[1] = TestPlayers.joinAs(helper, IN_CART, "vr_test_rides_cart");
                })
                .thenExecuteFor(60, () -> {
                    for (ServerPlayer player : back) {
                        player.doTick();
                        TestPlayers.clientTick(player);
                    }
                })
                .thenExecute(() -> {
                    AbstractContraptionEntity moving = HeldLoginGameTests.contraption(space, ship[0]);
                    List<Minecart> carts = carts(space, ship[0]);
                    helper.assertTrue(moving != null && moving.getContraption().getBlocks().size() == 1 && carts.size() == 1,
                            "once they were back: the contraption " + moving + ", carts " + carts);
                    beside(helper, space, ship[0], back[0], moving);
                    beside(helper, space, ship[0], back[1], carts.get(0));
                    for (ServerPlayer player : back) {
                        TestPlayers.remove(player);
                    }
                })
                .thenSucceed();
    }

    private static void beside(GameTestHelper helper, ServerLevel space, ServerSubLevel ship, ServerPlayer player, Entity ridden) {
        Vec3 spot = ship.logicalPose().transformPosition(ridden.position());
        helper.assertTrue(!player.isPassenger() && !Ships.inPlots(space, player.blockPosition()) && player.position().distanceTo(spot) < 4.0,
                player.getGameProfile().getName() + " is not beside what they rode: riding " + player.getVehicle() + ", at " + player.position() + ", it is at " + spot);
        helper.assertTrue(!com.voidreclaimer.ship.SeatBack.waiting(player.getUUID()), player.getGameProfile().getName() + " still waits to be put back");
    }

    /** A vessel unloads under a player in a minecart aboard: the player stays in the world, on nothing, and the cart comes back with it. */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "ridden_aboard_unload")
    public static void aVesselThatUnloadsLeavesItsRiderInTheWorld(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, UNLOAD, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, UNLOAD, 4, new Quaterniond(), RiddenAboardGameTests::rig);
            UUID id = deck.ship().getUniqueId();
            ServerPlayer[] rider = new ServerPlayer[1];
            Entity[] cart = new Entity[1];
            Vec3[] at = new Vec3[1];
            helper.startSequence()
                    .thenIdle(5)
                    .thenExecute(() -> {
                        rider[0] = TestPlayers.survivalInDeepSpace(helper, UNLOAD.getX(), UNLOAD.getY() + 3, UNLOAD.getZ());
                        cart[0] = ride(helper, space, deck.ship(), rider[0]);
                        at[0] = rider[0].position();
                        SubLevelContainer.getContainer(space).removeSubLevel(deck.ship(), SubLevelRemovalReason.UNLOADED);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(cart[0].isRemoved(), "the cart did not unload with the vessel " + id))
                    .thenExecute(() -> {
                        ServerPlayer player = rider[0];
                        String facts = "removed " + player.getRemovalReason() + ", riding " + player.getVehicle() + ", at " + player.position() + ", it rode at " + at[0];
                        boolean here = !player.isRemoved() && space.getEntity(player.getUUID()) == player && !player.isPassenger()
                                && player.position().distanceTo(at[0]) < 3.0;
                        TestPlayers.remove(player);
                        helper.assertTrue(here, "the rider was not left in the world: " + facts);
                        helper.assertTrue(cart[0].getRemovalReason() == Entity.RemovalReason.UNLOADED_TO_CHUNK, "the cart went as " + cart[0].getRemovalReason());
                    })
                    .thenSucceed();
        });
    }
}
