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
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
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
import org.joml.Vector3d;

/**
 * What a player rides aboard a vessel, a minecart or a contraption a bearing moves, is the vessel's and not the player's: every save writes
 * it with the vessel ({@code SeatBack.staysAboard}), and a vessel that unloads leaves its rider in the world. The logouts are in
 * {@link HeldLoginGameTests}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RiddenAboardGameTests {
    private static final BlockPos CRASH = new BlockPos(1_862_000, 230, 21_000);
    private static final BlockPos UNLOAD = new BlockPos(1_863_000, -300, 21_000);
    private static final BlockPos PIG = new BlockPos(1_863_200, 230, 21_000);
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

    /** Starts the bearing aboard {@code ship} and puts {@code rider} in the seat it carries. */
    private static AbstractContraptionEntity sit(GameTestHelper helper, ServerLevel space, ServerSubLevel ship, ServerPlayer rider) {
        for (BlockPos block : StationAssembly.blocksOf(space, ship)) {
            if (space.getBlockEntity(block) instanceof MechanicalBearingBlockEntity bearing && !bearing.isRunning()) {
                bearing.assemble();
            }
        }
        AbstractContraptionEntity moving = HeldLoginGameTests.contraption(space, ship);
        helper.assertTrue(moving != null, "the bearing did not take its seat along");
        Vec3 spot = ship.logicalPose().transformPosition(moving.position());
        rider.teleportTo(space, spot.x, spot.y + 0.5, spot.z, 0f, 0f);
        TestPlayers.acceptTeleports(rider);
        moving.addSittingPassenger(rider, 0);
        return moving;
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
                        ServerPlayer sits = TestPlayers.joinAs(helper, ON_BEARING, "vr_test_rides_bearing");
                        AbstractContraptionEntity moving = sit(helper, space, deck.ship(), sits);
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
                // Flown on meanwhile, as another player's ship may: only the place aboard in their saves can put them beside what they rode.
                .thenExecute(() -> {
                    var at = ship[0].logicalPose().position();
                    RigidBodyHandle.of(ship[0]).teleport(new Vector3d(at.x(), at.y() + 40, at.z()), new Quaterniond(ship[0].logicalPose().orientation()));
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    back[0] = TestPlayers.joinAs(helper, ON_BEARING, "vr_test_rides_bearing");
                    back[1] = TestPlayers.joinAs(helper, IN_CART, "vr_test_rides_cart");
                    for (ServerPlayer player : back) {
                        helper.assertTrue(com.voidreclaimer.ship.SeatBack.waiting(player.getUUID()), player.getGameProfile().getName() + "'s save does not hold their place aboard");
                    }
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

    /**
     * A vessel far below the middle of its plot unloads under a player in a minecart and one on a bearing's contraption: both stay in the
     * world, on nothing, where they were, and what they rode goes with the vessel.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "ridden_aboard_unload")
    public static void aVesselThatUnloadsLeavesItsRidersInTheWorld(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, UNLOAD, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, UNLOAD, 4, new Quaterniond(), RiddenAboardGameTests::rig);
            ServerPlayer[] riders = new ServerPlayer[2];
            Entity[] ridden = new Entity[2];
            Vec3[] at = new Vec3[2];
            helper.startSequence()
                    .thenIdle(5)
                    .thenExecute(() -> {
                        riders[0] = TestPlayers.survivalInDeepSpace(helper, UNLOAD.getX(), UNLOAD.getY() + 3, UNLOAD.getZ());
                        ridden[0] = ride(helper, space, deck.ship(), riders[0]);
                        riders[1] = TestPlayers.survivalInDeepSpace(helper, UNLOAD.getX(), UNLOAD.getY() + 3, UNLOAD.getZ());
                        ridden[1] = sit(helper, space, deck.ship(), riders[1]);
                        for (int i = 0; i < 2; i++) {
                            at[i] = riders[i].position();
                        }
                        SubLevelContainer.getContainer(space).removeSubLevel(deck.ship(), SubLevelRemovalReason.UNLOADED);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(ridden[0].isRemoved() && ridden[1].isRemoved(), "what they rode did not unload with the vessel"))
                    .thenExecute(() -> {
                        StringBuilder wrong = new StringBuilder();
                        for (int i = 0; i < 2; i++) {
                            ServerPlayer player = riders[i];
                            boolean here = !player.isRemoved() && space.getEntity(player.getUUID()) == player && !player.isPassenger()
                                    && player.position().distanceTo(at[i]) < 3.0;
                            if (!here || ridden[i].getRemovalReason() != Entity.RemovalReason.UNLOADED_TO_CHUNK) {
                                wrong.append(" the rider of ").append(ridden[i].getType()).append(": removed ").append(player.getRemovalReason()).append(", riding ")
                                        .append(player.getVehicle()).append(", at ").append(player.position()).append(", rode at ").append(at[i])
                                        .append("; it went as ").append(ridden[i].getRemovalReason()).append(';');
                            }
                            TestPlayers.remove(player);
                        }
                        helper.assertTrue(wrong.isEmpty(), "not left in the world:" + wrong);
                    })
                    .thenSucceed();
        });
    }

    /** What the save asks: a seat with a player in it goes with them, and one a ridden pig sits in stays with the vessel. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ridden_aboard_unload")
    public static void aSeatAboardWithARiddenPigInItStaysWithTheVessel(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, PIG, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, PIG, 4, new Quaterniond(), RiddenAboardGameTests::rig);
            BlockPos rail = rail(space, deck.ship());
            var seat = new com.simibubi.create.content.contraptions.actors.seat.SeatEntity(com.simibubi.create.AllEntityTypes.SEAT.get(), space);
            seat.setPos(rail.getX() + 0.5, rail.getY(), rail.getZ() + 0.5);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, PIG.getX(), PIG.getY() + 3, PIG.getZ());
            player.startRiding(seat, true);
            boolean own = seat.shouldBeSaved();
            player.stopRiding();
            var pig = new net.minecraft.world.entity.animal.Pig(net.minecraft.world.entity.EntityType.PIG, space);
            pig.setPos(seat.position());
            boolean both = pig.startRiding(seat, true) && player.startRiding(pig, true);
            boolean vessels = seat.shouldBeSaved();
            TestPlayers.remove(player);
            SubLevelContainer.getContainer(space).removeSubLevel(deck.ship(), SubLevelRemovalReason.REMOVED);
            helper.assertTrue(both, "the player does not ride a pig in the seat");
            helper.assertTrue(!own && vessels, "a seat is written with the vessel: with a player in it " + own + ", with a ridden pig in it " + vessels);
            helper.succeed();
        });
    }
}
