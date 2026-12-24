package com.voidreclaimer.gametest.held;

import com.mojang.authlib.GameProfile;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.WaitSpots;
import com.voidreclaimer.mixin.DistanceManagerAccessor;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.motion.ShipResume;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import com.voidreclaimer.space.hold.LoginLoad;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * A player who logged out aboard a vessel that flew on while they were away (multiplayer: another player kept it loaded and took it
 * elsewhere) lands aboard it at their next login, wherever it went: the login loads the vessel's last place for a short while
 * ({@code space/hold/LoginLoad}, hold-login-load), and nothing stays loaded once the player is aboard again. Held on its deck, and seated
 * at its Helm ({@code HelmSeat}: the seat waits for its vessel with the same ticket; the GameTest server finishes the chunk loads between
 * ticks, so the vessel is back a tick after the wait begins, too soon to see the seat's ticket, which is seen gone afterwards). A test
 * player's own chunks (view distance 3) are round the place it logged out at, 480 blocks from the deck, so only the ticket loads it; once
 * aboard, its own chunks follow it and keep the deck loaded. A login whose wait cannot end keeps its ticket as long as it waits and loses
 * it at once when the wait gives up; a pilot who gets up while the seat waits is set down at the seat, not in the vessel's plot.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HeldLoginGameTests {
    /** Blocks the vessel flies on (along z) while its player is away: well past a player's own chunks. */
    private static final int AWAY = 480;

    private HeldLoginGameTests() {}

    /** A player held on a deck logs out; the deck flies 480 blocks on and unloads; at login the player is held on it again, out there. */
    @GameTest(template = "empty", timeoutTicks = 700, batch = "held_login_load")
    public static void aPlayerHeldOnADeckThatFlewOnLandsOnItAtLogin(GameTestHelper helper) {
        BlockPos pos = new BlockPos(331_000, 230, 21_000);
        Vec3[] feet = new Vec3[1];
        away(helper, pos, (level, top) -> {}, (space, deck) -> {
            Vec3 local = deck.local(0.5, 0.0, 0.5);
            Vec3 at = deck.world(local);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
            HeldDecks.heldAt(space, deck, player, local);
            Hold hold = Holds.of(player);
            helper.assertTrue(hold != null, "the player was not held on the deck");
            feet[0] = hold.feet;
            return player;
        }, (back, flight) -> {
            Hold hold = Holds.of(back);
            SubLevel ship = Holds.ship(flight.space, flight.ship);
            String facts = String.format(Locale.ROOT, "held %s, feet %s (saved %s), at %s, %.1f from where it logged out, the deck at %s",
                    hold != null, hold == null ? null : hold.feet, feet[0], back.position(), back.position().distanceTo(flight.loggedOutAt),
                    ship == null ? null : ship.logicalPose().position());
            helper.assertTrue(hold != null && ship != null && hold.ship.equals(flight.ship) && hold.feet.distanceTo(feet[0]) < 0.1,
                    "the player was not held on its deck again at its saved feet: " + facts);
            helper.assertTrue(back.position().distanceTo(ship.logicalPose().transformPosition(feet[0])) < 0.1
                    && back.position().distanceTo(flight.loggedOutAt) > AWAY - 10, "the player is not on the deck where it flew to: " + facts);
            helper.assertTrue(Holds.loading(back) == null, "the player still loads the deck's last place once held: " + Holds.loading(back));
        }, Holds::loading);
    }

    /**
     * A pilot seated at the deck's Helm logs out; the deck flies on and unloads; at login the pilot is in the Helm's seat out there, and no
     * login ticket is left. Before, the seat went at once and the pilot floated where they logged out, the deck never loading. Its client
     * accepts the login's teleport late, once the seat has carried it to the Helm, as a real one does: right after that accept the server's
     * pilot must still be at its seat. In a real login, before the seat told it its new place, the accept put the pilot back at the logout
     * spot and its chunks with it, and on a still vessel nothing carried it back (the seat moves its rider only when it moves itself); the
     * seat's own tick here would put it back a tick later, so the check is made at once, before any tick.
     */
    @GameTest(template = "empty", timeoutTicks = 700, batch = "held_login_load_seat")
    public static void aPilotSeatedAtAHelmThatFlewOnSitsAtItAgainAtLogin(GameTestHelper helper) {
        BlockPos pos = new BlockPos(332_000, 230, 21_000);
        String[] pulledBack = new String[1];
        away(helper, pos, (level, top) -> level.setBlock(top, ModBlocks.HELM.get().defaultBlockState(), 3), (space, deck) -> {
            HelmBlockEntity helm = null;
            for (BlockPos block : Ships.blocksOf(space, deck.ship())) {
                if (space.getBlockEntity(block) instanceof HelmBlockEntity found) {
                    helm = found;
                }
            }
            helper.assertTrue(helm != null, "no Helm aboard");
            Vec3 spot = HelmSeat.worldSpot(space, helm.getBlockPos());
            ServerPlayer pilot = TestPlayers.survivalInDeepSpace(helper, spot.x, spot.y + 1, spot.z);
            helper.assertTrue(helm.seat(pilot), "the pilot could not sit at the Helm");
            return pilot;
        }, (back, flight) -> {
            HelmSeat seat = back.getVehicle() instanceof HelmSeat found ? found : null;
            Vec3 spot = seat == null ? null : HelmSeat.worldSpot(flight.space, seat.helmPos());
            String facts = String.format(Locale.ROOT, "seated %s, at %s, %.1f from where it logged out, its Helm in the world at %s", seat != null,
                    back.position(), back.position().distanceTo(flight.loggedOutAt), spot);
            helper.assertTrue(seat != null && spot != null, "the pilot is not in the Helm's seat: " + facts);
            helper.assertTrue(pulledBack[0] == null, "the client's late accept of its login's place moved the server's pilot off its seat: " + pulledBack[0]);
            helper.assertTrue(seat.position().distanceTo(spot.add(0, HelmSeat.SEAT_HEIGHT, 0)) < 0.01
                    && back.position().distanceTo(flight.loggedOutAt) > AWAY - 10, "the seat is not at the Helm where it flew to: " + facts);
        }, null, back -> {
            TestPlayers.clientTick(back);
            if (pulledBack[0] == null && back.getVehicle() instanceof HelmSeat seat && back.position().distanceTo(seat.position()) > 2.0) {
                pulledBack[0] = String.format(Locale.ROOT, "the pilot at %s, its seat at %s", back.position(), seat.position());
            }
        });
    }

    /**
     * A player in a Create seat aboard logs out; the deck flies on and unloads; at login they are in that seat out there, with a new seat
     * under them and no ticket left (seat-back-at-login). Before, the saved seat was made again in the plot, found no block and went, and
     * its rider was left in the plot, millions of blocks out.
     */
    @GameTest(template = "empty", timeoutTicks = 700, batch = "held_login_load_create_seat")
    public static void aPlayerInACreateSeatThatFlewOnSitsInItAgainAtLogin(GameTestHelper helper) {
        createSeat(helper, new BlockPos(336_000, 230, 21_000), false);
    }

    /**
     * The same for one Sable tracks to the vessel, as it does whoever stood on the deck before they sat down: it writes a place of its own
     * into their save, which would take the seat out of it at the login. It never does here: that place is kept in the data of the level they
     * left, and looked for in the overworld's, where every player is while their save is read.
     */
    @GameTest(template = "empty", timeoutTicks = 700, batch = "held_login_load_tracked_seat")
    public static void aPlayerWhoStoodOnTheDeckBeforeTheySatIsSeatedAgainAtLogin(GameTestHelper helper) {
        createSeat(helper, new BlockPos(350_100, 230, 21_000), true);
    }

    private static void createSeat(GameTestHelper helper, BlockPos pos, boolean tracked) {
        BlockPos[] seat = new BlockPos[1];
        String[] pulledBack = new String[1];
        away(helper, pos, (level, top) -> level.setBlock(top, com.simibubi.create.AllBlocks.SEATS.get(net.minecraft.world.item.DyeColor.WHITE).getDefaultState(), 3), (space, deck) -> {
            for (BlockPos block : com.voidreclaimer.station.StationAssembly.blocksOf(space, deck.ship())) {
                if (space.getBlockState(block).getBlock() instanceof com.simibubi.create.content.contraptions.actors.seat.SeatBlock) {
                    seat[0] = block.immutable();
                }
            }
            helper.assertTrue(seat[0] != null, "no seat aboard");
            Vec3 spot = deck.ship().logicalPose().transformPosition(Vec3.atBottomCenterOf(seat[0]));
            ServerPlayer rider = TestPlayers.survivalInDeepSpace(helper, spot.x, spot.y + 0.5, spot.z);
            com.simibubi.create.content.contraptions.actors.seat.SeatBlock.sitDown(space, seat[0], rider);
            helper.assertTrue(rider.isPassenger() && !Ships.inPlots(space, rider.blockPosition()), "the rider is not seated in the world: " + rider.position());
            if (tracked) {
                ((dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension) rider).sable$setTrackingSubLevel(deck.ship());
            }
            return rider;
        }, (back, flight) -> {
            SubLevel ship = Holds.ship(flight.space, flight.ship);
            Vec3 spot = ship == null ? null : ship.logicalPose().transformPosition(Vec3.atBottomCenterOf(seat[0]));
            String facts = String.format(Locale.ROOT, "riding %s, at %s, its seat in the world at %s", back.getVehicle(), back.position(), spot);
            helper.assertTrue(!Ships.inPlots(flight.space, back.blockPosition()), "the login left the rider in the vessel's plot: " + facts);
            helper.assertTrue(spot != null && back.getVehicle() instanceof com.simibubi.create.content.contraptions.actors.seat.SeatEntity cushion
                    && cushion.blockPosition().equals(seat[0]), "the rider is not in their seat: " + facts);
            helper.assertTrue(back.position().distanceTo(spot) < 1.5 && !com.voidreclaimer.ship.SeatBack.waiting(back.getUUID()),
                    "the rider is not at their seat where it flew to: " + facts);
            helper.assertTrue(back.getLastSectionPos().chunk().equals(new ChunkPos(back.blockPosition())), "the rider's chunks did not go to the seat with them: "
                    + back.getLastSectionPos().chunk() + ", " + facts);
            helper.assertTrue(pulledBack[0] == null, "the client's late accept of its login's place moved the server's rider off the seat: " + pulledBack[0]);
        }, null, back -> {
            Vec3 at = back.position();
            TestPlayers.clientTick(back);
            if (pulledBack[0] == null && back.position().distanceTo(at) > 2.0) {
                pulledBack[0] = String.format(Locale.ROOT, "from %s to %s", at, back.position());
            }
        });
    }

    /**
     * A player in a seat that a running bearing carries aboard logs out; the deck flies on and unloads. The contraption stays aboard with its
     * block, and the player comes back beside it out there. Before, vanilla wrote the contraption into the player's save and took it off the
     * vessel, and the login made both again in the plot, millions of blocks out (seat-on-contraption-login).
     */
    @GameTest(template = "empty", timeoutTicks = 700, batch = "held_login_load_contraption")
    public static void aPlayerOnAMovingContraptionLogsOutBesideIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(337_600, 230, 21_000);
        UUID[] moving = new UUID[1];
        away(helper, pos, (level, top) -> {
            // Driven: a bearing at rest sets its block down again as it loads.
            level.setBlock(top, com.simibubi.create.AllBlocks.CREATIVE_MOTOR.getDefaultState()
                    .setValue(com.simibubi.create.content.kinetics.motor.CreativeMotorBlock.FACING, net.minecraft.core.Direction.UP), 3);
            level.setBlock(top.above(), com.simibubi.create.AllBlocks.MECHANICAL_BEARING.getDefaultState()
                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, net.minecraft.core.Direction.UP), 3);
            level.setBlock(top.above(2), com.simibubi.create.AllBlocks.SEATS.get(net.minecraft.world.item.DyeColor.WHITE).getDefaultState(), 3);
        }, (space, deck) -> {
            for (BlockPos block : com.voidreclaimer.station.StationAssembly.blocksOf(space, deck.ship())) {
                if (space.getBlockEntity(block) instanceof com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity bearing && !bearing.isRunning()) {
                    bearing.assemble();
                }
            }
            AbstractContraptionEntity contraption = contraption(space, deck.ship());
            helper.assertTrue(contraption != null, "the bearing did not take its seat along");
            moving[0] = contraption.getUUID();
            Vec3 spot = deck.ship().logicalPose().transformPosition(contraption.position());
            ServerPlayer rider = TestPlayers.survivalInDeepSpace(helper, spot.x, spot.y + 0.5, spot.z);
            contraption.addSittingPassenger(rider, 0);
            helper.assertTrue(rider.getVehicle() == contraption && !Ships.inPlots(space, rider.blockPosition()), "the rider is not on it in the world: " + rider.position());
            return rider;
        }, (back, flight) -> {
            TestPlayers.clientTick(back);
            SubLevel ship = Holds.ship(flight.space, flight.ship);
            helper.assertTrue(ship instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel, "the deck is not back");
            AbstractContraptionEntity contraption = contraption(flight.space, (dev.ryanhcode.sable.sublevel.ServerSubLevel) ship);
            helper.assertTrue(contraption != null && contraption.getUUID().equals(moving[0]) && contraption.getContraption().getBlocks().size() == 1,
                    "the contraption did not stay aboard with its block: " + contraption + bearings(flight.space, (dev.ryanhcode.sable.sublevel.ServerSubLevel) ship));
            Vec3 spot = ship.logicalPose().transformPosition(contraption.position());
            helper.assertTrue(!back.isPassenger() && back.position().distanceTo(spot) < 4.0 && back.position().distanceTo(flight.loggedOutAt) > AWAY - 10, "the player is not beside it: riding " + back.getVehicle() + ", at " + back.position() + ", it is at " + spot);
        }, null);
    }

    /** The same in a minecart standing aboard: the cart stays on the vessel, and the player comes back beside it. */
    @GameTest(template = "empty", timeoutTicks = 700, batch = "held_login_load_cart")
    public static void aPlayerInAMinecartAboardLogsOutBesideIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(348_500, 230, 21_000);
        UUID[] cart = new UUID[1];
        away(helper, pos, (level, top) -> level.setBlock(top, net.minecraft.world.level.block.Blocks.RAIL.defaultBlockState(), 3), (space, deck) -> {
            BlockPos rail = null;
            for (BlockPos block : com.voidreclaimer.station.StationAssembly.blocksOf(space, deck.ship())) {
                rail = space.getBlockState(block).is(net.minecraft.world.level.block.Blocks.RAIL) ? block.immutable() : rail;
            }
            helper.assertTrue(rail != null, "no rail aboard");
            var made = new net.minecraft.world.entity.vehicle.Minecart(space, rail.getX() + 0.5, rail.getY() + 0.0625, rail.getZ() + 0.5);
            space.addFreshEntity(made);
            cart[0] = made.getUUID();
            Vec3 spot = deck.ship().logicalPose().transformPosition(made.position());
            ServerPlayer rider = TestPlayers.survivalInDeepSpace(helper, spot.x, spot.y + 0.5, spot.z);
            helper.assertTrue(rider.startRiding(made, true) && Ships.inPlots(space, made.blockPosition()), "the rider is not in a cart in the plot: " + made.position());
            // Where the cart has them once it has ticked: until then a new rider is in the plot.
            rider.setPos(spot);
            return rider;
        }, (back, flight) -> {
            TestPlayers.clientTick(back);
            SubLevel ship = Holds.ship(flight.space, flight.ship);
            net.minecraft.world.entity.Entity stayed = flight.space.getEntity(cart[0]);
            helper.assertTrue(ship != null && stayed != null && Ships.sameShipAt(flight.space, stayed.blockPosition(), flight.ship), "the cart did not stay aboard: " + stayed);
            Vec3 spot = ship.logicalPose().transformPosition(stayed.position());
            helper.assertTrue(!back.isPassenger() && back.position().distanceTo(spot) < 4.0 && back.position().distanceTo(flight.loggedOutAt) > AWAY - 10, "the player is not beside it: riding " + back.getVehicle() + ", at " + back.position() + ", it is at " + spot);
        }, null);
    }

    /** What the bearing aboard {@code ship} says of itself, and the block over it, for a failure's words. */
    private static String bearings(ServerLevel level, dev.ryanhcode.sable.sublevel.ServerSubLevel ship) {
        for (BlockPos block : com.voidreclaimer.station.StationAssembly.blocksOf(level, ship)) {
            if (level.getBlockEntity(block) instanceof com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity bearing) {
                return ", the bearing running " + bearing.isRunning() + ", over it " + level.getBlockState(block.above());
            }
        }
        return ", no bearing aboard";
    }

    /** The one contraption moving aboard {@code ship}, or null. */
    @javax.annotation.Nullable
    private static AbstractContraptionEntity contraption(ServerLevel level, dev.ryanhcode.sable.sublevel.ServerSubLevel ship) {
        for (BlockPos block : com.voidreclaimer.station.StationAssembly.blocksOf(level, ship)) {
            if (level.getBlockEntity(block) instanceof com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity) {
                List<AbstractContraptionEntity> found = level.getEntitiesOfClass(AbstractContraptionEntity.class, new net.minecraft.world.phys.AABB(block).inflate(3.0));
                return found.isEmpty() ? null : found.get(0);
            }
        }
        return null;
    }

    /**
     * A deck unloads under a held player who is here: it waits, loading nothing (no login). It logs out and in: its login's wait holds a
     * ticket at the deck's last place, and since that place's chunks are loaded already (the test's area), Sable does not bring the deck
     * back and the wait cannot end; 55 ticks on, past the ticket's own lifetime, the ticket is still there. Moved off where it waits, it
     * gives up, and the ticket is gone in that tick, not 40 ticks later.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "held_login_wait")
    public static void aLoginsTicketLastsAsLongAsItsWaitAndGoesWhenItGivesUp(GameTestHelper helper) {
        BlockPos pos = new BlockPos(333_000, 230, 21_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 3, new Quaterniond(), (level, top) -> {});
            UUID id = deck.ship().getUniqueId();
            ServerPlayer[] player = new ServerPlayer[1];
            GameProfile[] profile = new GameProfile[1];
            ChunkPos[] last = new ChunkPos[1];
            Runnable tidy = () -> {
                if (player[0] != null) {
                    TestPlayers.remove(player[0]);
                    player[0] = null;
                }
            };
            helper.startSequence()
                    .thenIdle(5)
                    .thenExecute(() -> {
                        Vec3 local = deck.local(0.5, 0.0, 0.5);
                        Vec3 at = deck.world(local);
                        player[0] = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
                        HeldDecks.heldAt(space, deck, player[0], local);
                        profile[0] = player[0].getGameProfile();
                    })
                    .thenIdle(10)
                    .thenExecute(() -> {
                        last[0] = LoginLoad.lastPlace(space, id);
                        if (last[0] == null) {
                            tidy.run();
                            helper.fail("the deck's last place was not remembered");
                        }
                        SubLevelContainer.getContainer(space).removeSubLevel(deck.ship(), SubLevelRemovalReason.UNLOADED);
                    })
                    .thenExecuteFor(3, () -> player[0].doTick())
                    .thenExecute(() -> {
                        boolean waits = !Holds.isHeld(player[0]) && player[0].hasData(ModAttachments.SAVED_HOLD);
                        ChunkPos loading = Holds.loading(player[0]);
                        int tickets = loginTickets(space);
                        if (!waits || loading != null || tickets != 0) {
                            tidy.run();
                            helper.fail("a deck unloaded under a player who is here: waits " + waits + ", loads " + loading + ", " + tickets + " login tickets");
                        }
                        TestPlayers.remove(player[0]);
                        player[0] = null;
                    })
                    .thenIdle(2)
                    .thenExecute(() -> {
                        player[0] = TestPlayers.joinAs(helper, profile[0].getId(), profile[0].getName());
                        player[0].doTick();
                    })
                    // Past the ticket's lifetime (40 ticks): only its renewal each tick of the wait keeps it.
                    .thenExecuteFor(55, () -> player[0].doTick())
                    .thenExecute(() -> {
                        ChunkPos loading = Holds.loading(player[0]);
                        int tickets = loginTickets(space);
                        boolean waits = !Holds.isHeld(player[0]) && player[0].hasData(ModAttachments.SAVED_HOLD) && Holds.ship(space, id) == null;
                        if (!waits || !last[0].equals(loading) || tickets != 1) {
                            tidy.run();
                            helper.fail("55 ticks into a login's wait that cannot end: waits " + waits + ", loads " + loading + " (the deck's last place "
                                    + last[0] + "), " + tickets + " login tickets");
                        }
                        // Pushed off where it waits: the wait gives up in the level's next tick of the player (EntityTickEvent).
                        player[0].setPos(player[0].position().add(Holds.MOST_MOVE + 1.0, 0.0, 0.0));
                    })
                    .thenIdle(1)
                    .thenExecute(() -> {
                        int after = loginTickets(space);
                        boolean stillWaits = player[0].hasData(ModAttachments.SAVED_HOLD);
                        tidy.run();
                        helper.assertTrue(!stillWaits, "the player pushed off still waits for its deck");
                        helper.assertTrue(after == 0, after + " login tickets are left in the tick the wait gave up");
                    })
                    .thenSucceed();
        });
    }

    /**
     * A pilot logs out seated at a deck's Helm and the deck unloads; at login the seat comes back and waits for the deck (which cannot come:
     * its place's chunks are loaded already), with the pilot in it, 20 ticks on. The pilot gets up: they are set down at the seat, not at
     * the Helm's place in the deck's plot, millions of blocks out; the seat goes, and its ticket with it.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "held_login_seat_wait")
    public static void aPilotWhoGetsUpWhileTheSeatWaitsIsSetDownAtTheSeat(GameTestHelper helper) {
        BlockPos pos = new BlockPos(335_000, 230, 21_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 3, new Quaterniond(), (level, top) -> level.setBlock(top, ModBlocks.HELM.get().defaultBlockState(), 3));
            ServerPlayer[] pilot = new ServerPlayer[1];
            GameProfile[] profile = new GameProfile[1];
            HelmSeat[] seat = new HelmSeat[1];
            Runnable tidy = () -> {
                if (pilot[0] != null) {
                    TestPlayers.remove(pilot[0]);
                    pilot[0] = null;
                }
            };
            helper.startSequence()
                    .thenIdle(5)
                    .thenExecute(() -> {
                        HelmBlockEntity helm = null;
                        for (BlockPos block : Ships.blocksOf(space, deck.ship())) {
                            if (space.getBlockEntity(block) instanceof HelmBlockEntity found) {
                                helm = found;
                            }
                        }
                        helper.assertTrue(helm != null, "no Helm aboard");
                        Vec3 spot = HelmSeat.worldSpot(space, helm.getBlockPos());
                        pilot[0] = TestPlayers.survivalInDeepSpace(helper, spot.x, spot.y + 1, spot.z);
                        helper.assertTrue(helm.seat(pilot[0]), "the pilot could not sit at the Helm");
                        profile[0] = pilot[0].getGameProfile();
                    })
                    .thenIdle(10)
                    .thenExecute(() -> {
                        TestPlayers.remove(pilot[0]);
                        pilot[0] = null;
                        SubLevelContainer.getContainer(space).removeSubLevel(deck.ship(), SubLevelRemovalReason.UNLOADED);
                    })
                    .thenIdle(2)
                    .thenExecute(() -> pilot[0] = TestPlayers.joinAs(helper, profile[0].getId(), profile[0].getName()))
                    .thenIdle(20)
                    .thenExecute(() -> {
                        seat[0] = pilot[0].getVehicle() instanceof HelmSeat found ? found : null;
                        int tickets = loginTickets(space);
                        if (seat[0] == null || tickets != 1) {
                            tidy.run();
                            helper.fail("20 ticks into the seat's wait: seated " + (seat[0] != null) + ", " + tickets + " login tickets");
                        }
                        Vec3 at = seat[0].position();
                        pilot[0].stopRiding();
                        Vec3 down = pilot[0].position();
                        if (down.distanceTo(at) > 3.0) {
                            tidy.run();
                            helper.fail("the pilot who got up was set down at " + down + ", not at the seat at " + at);
                        }
                    })
                    .thenIdle(2)
                    .thenExecute(() -> {
                        boolean gone = seat[0].isRemoved();
                        int tickets = loginTickets(space);
                        tidy.run();
                        helper.assertTrue(gone, "the empty seat did not go");
                        helper.assertTrue(tickets == 0, tickets + " login tickets are left once the seat went");
                    })
                    .thenSucceed();
        });
    }

    /** The test's vessel and where it went, for the checks. */
    private record Flight(ServerLevel space, UUID ship, Vec3 loggedOutAt) {}

    /** What a test sets aboard the deck and returns: the player who logs out aboard it. */
    private interface Aboard {
        ServerPlayer board(ServerLevel space, HeldDecks.Deck deck);
    }

    /**
     * Builds a deck at {@code pos} with {@code extra} on its top, puts a player aboard ({@code aboard}) and logs them out; flies the deck
     * {@link #AWAY} blocks on, in chunks forced only while it flies, and lets them go so it unloads; logs the player in again where they left,
     * ticking them as their connection would, checks that their login loads the deck's last place ({@code loading}; null for a path that
     * takes no ticket) and waits for them to be aboard ({@code landed}, which fails until they are). Then keeps the deck loaded itself and checks that no login ticket is left once
     * the last one has lapsed; then removes the player and the deck.
     */
    private static void away(GameTestHelper helper, BlockPos pos, BiConsumer<ServerLevel, BlockPos> extra, Aboard aboard,
            BiConsumer<ServerPlayer, Flight> landed, @javax.annotation.Nullable java.util.function.Function<ServerPlayer, ChunkPos> loading) {
        away(helper, pos, extra, aboard, landed, loading, null);
    }

    /**
     * {@link #away}, with {@code client} (or null) run for the player each tick once it is aboard again, as its client: a real client accepts
     * its login's teleport only after the server has put it aboard ({@link TestPlayers#clientTick}).
     */
    private static void away(GameTestHelper helper, BlockPos pos, BiConsumer<ServerLevel, BlockPos> extra, Aboard aboard,
            BiConsumer<ServerPlayer, Flight> landed, @javax.annotation.Nullable java.util.function.Function<ServerPlayer, ChunkPos> loading,
            @javax.annotation.Nullable Consumer<ServerPlayer> client) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos far = pos.offset(0, 0, AWAY);
        ChunkPos farChunk = new ChunkPos(far);
        WaitSpots.waitsOn(helper, space, far, "the deck's place after it flew on");
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 3, new Quaterniond(), extra);
            UUID id = deck.ship().getUniqueId();
            ServerPlayer[] player = new ServerPlayer[1];
            GameProfile[] profile = new GameProfile[1];
            Vec3[] loggedOutAt = new Vec3[1];
            boolean[] forced = new boolean[1];
            Runnable tidy = () -> {
                if (player[0] != null) {
                    Holds.release(player[0]);
                    TestPlayers.remove(player[0]);
                    player[0] = null;
                }
                SubLevel ship = Holds.ship(space, id);
                if (ship != null) {
                    SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                }
                if (forced[0]) {
                    force(space, farChunk, false);
                    forced[0] = false;
                }
            };
            Consumer<String> fail = why -> {
                tidy.run();
                helper.fail(why);
            };
            GameTestSequence steps = helper.startSequence();
            steps.thenIdle(5)
                    .thenExecute(() -> {
                        ServerPlayer leaving = aboard.board(space, deck);
                        profile[0] = leaving.getGameProfile();
                        loggedOutAt[0] = leaving.position();
                        TestPlayers.remove(leaving);
                        // Another player keeps the deck loaded where it flies to: here a forced 3 x 3, only while it flies.
                        force(space, farChunk, true);
                        forced[0] = true;
                    })
                    .thenWaitUntil(() -> helper.assertTrue(space.isPositionEntityTicking(far), "the deck's new place did not load"))
                    .thenExecute(() -> {
                        // Clear of whatever the world put there (an asteroid), so the deck lands in open space.
                        for (BlockPos at : BlockPos.betweenClosed(far.offset(-8, -8, -8), far.offset(8, 8, 8))) {
                            if (!space.getBlockState(at).isAir()) {
                                space.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                            }
                        }
                        RigidBodyHandle.of(deck.ship()).teleport(new Vector3d(far.getX() + 0.5, far.getY(), far.getZ() + 0.5), new Quaterniond());
                    })
                    .thenIdle(10)
                    .thenExecute(() -> {
                        var row = ShipResume.remembered(space, id);
                        if (row.isEmpty() || Math.abs(row.get().z() - far.getZ()) > 2.0) {
                            fail.accept("the deck's last place was not remembered out there: " + row);
                        }
                        force(space, farChunk, false);
                        forced[0] = false;
                    })
                    .thenWaitUntil(() -> helper.assertTrue(Holds.ship(space, id) == null, "the deck did not unload once its chunks were let go"))
                    // And its chunks with it: until then a look into its plot can bring it back from memory.
                    .thenWaitUntil(() -> helper.assertTrue(!space.getChunkSource().hasChunk(farChunk.x, farChunk.z), "the deck's chunk did not unload"))
                    .thenIdle(20)
                    .thenExecute(() -> {
                        player[0] = TestPlayers.joinAs(helper, profile[0].getId(), profile[0].getName());
                        if (player[0].position().distanceTo(loggedOutAt[0]) > 1.0) {
                            fail.accept("the player did not come back where it logged out: " + player[0].position() + ", not " + loggedOutAt[0]);
                        }
                    })
                    .thenWaitUntil(() -> {
                        // Its connection ticks a real player; a test player's must be asked.
                        player[0].doTick();
                        helper.assertTrue(loading == null || farChunk.equals(loading.apply(player[0])), "the login does not load the deck's last place, " + farChunk
                                + ": it loads " + (loading == null ? null : loading.apply(player[0])));
                    })
                    .thenWaitUntil(() -> {
                        player[0].doTick();
                        landed.accept(player[0], new Flight(space, id, loggedOutAt[0]));
                    })
                    // Past the ticket's lifetime (40 ticks): it is renewed only while the wait goes on. Nothing forces the deck's chunks now:
                    // only the player's own, which follow it out there as it lands, keep the deck loaded.
                    .thenExecuteFor(60, () -> {
                        if (client != null) {
                            client.accept(player[0]);
                        }
                    })
                    .thenExecute(() -> {
                        int left = loginTickets(space);
                        var tracked = player[0].getLastSectionPos();
                        boolean deckLoaded = Holds.ship(space, id) != null;
                        String facts = String.format(Locale.ROOT, "%d login tickets left; the player's chunks centred on chunk %d, %d (the deck's %d, %d); the deck loaded %s",
                                left, tracked.x(), tracked.z(), farChunk.x, farChunk.z, deckLoaded);
                        try {
                            helper.assertTrue(left == 0, "login tickets are left after the player was aboard again: " + facts);
                            helper.assertTrue(Math.abs(tracked.x() - farChunk.x) <= 1 && Math.abs(tracked.z() - farChunk.z) <= 1,
                                    "the player's chunks did not follow it to the deck: " + facts);
                            helper.assertTrue(deckLoaded, "the deck unloaded once the login's ticket lapsed: " + facts);
                            landed.accept(player[0], new Flight(space, id, loggedOutAt[0]));
                        } finally {
                            tidy.run();
                        }
                    })
                    .thenSucceed();
        });
    }

    /** How many chunks of {@code level} hold a login ticket ({@link LoginLoad#ticket}). */
    private static int loginTickets(ServerLevel level) {
        int count = 0;
        for (var entry : ((DistanceManagerAccessor) level.getChunkSource().chunkMap.getDistanceManager()).void_reclaimer$tickets().long2ObjectEntrySet()) {
            if (entry.getValue().stream().anyMatch(ticket -> ticket.getType() == LoginLoad.ticket())) {
                count++;
            }
        }
        return count;
    }

    /** Forces the 3 x 3 chunks round {@code middle}, or lets them go. */
    private static void force(ServerLevel level, ChunkPos middle, boolean on) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setChunkForced(middle.x + dx, middle.z + dz, on);
            }
        }
    }
}
