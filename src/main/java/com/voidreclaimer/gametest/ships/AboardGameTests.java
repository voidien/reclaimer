package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.Config;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.Aboard;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.HoldRule;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * The one rule for the ship a player is on or seated at ({@link Aboard#shipOf}), which flight's frame and the Control Panel share: the
 * hold's ship, then a Helm seat's ship, then the ship Sable counts the body as on within {@code flight.shipFrameRange}. Each test says
 * what Sable would through {@link Aboard#trackedBy}, so the case under test is the only way the body could be on the ship.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class AboardGameTests {
    private AboardGameTests() {}

    private static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }

    /** Runs {@code body} with Sable saying {@code says} for {@code player} (every other body as Sable says), then puts Sable's answer back. */
    private static void withSable(Player player, @Nullable SubLevel says, Runnable body) {
        Function<Player, SubLevel> sables = Aboard.trackedBy;
        Aboard.trackedBy = who -> who == player ? says : sables.apply(who);
        try {
            body.run();
        } finally {
            Aboard.trackedBy = sables;
        }
    }

    private static String name(@Nullable SubLevel ship) {
        return ship == null ? "no ship" : String.valueOf(ship.getName());
    }

    /** A player held in a ship's frame is on that ship, though Sable, which never tracks a held body, counts it as on none. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPlayerHeldInAShipsFrameIsOnThatShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(671_000, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 at = deck.world(deck.local(0.0, 0.0, 0.0));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
                try {
                    Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                    Hold hold = Holds.of(player);
                    helper.assertTrue(hold != null && hold.ship.equals(deck.ship().getUniqueId()), "the player is not held in the deck's frame");
                    withSable(player, null, () -> helper.assertTrue(Aboard.shipOf(player) == deck.ship(),
                            "a player held in a ship's frame is on " + name(Aboard.shipOf(player)) + ", not the ship it is held in"));
                } finally {
                    Holds.release(player);
                    TestPlayers.remove(player);
                    deck.remove(space);
                }
                helper.succeed();
            });
        });
    }

    /** A Helm seat's rider is on the Helm's ship: the seat floats in the world beside it, and Sable counts its rider as on none. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aHelmSeatsRiderIsOnTheHelmsShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(672_000, 200, 13_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = space(helper);
        AeronauticsGameTests.helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            AeronauticsGameTests.nameShip(server, space, pos);
            var ship = StationGameTests.shipNamed(space, "vr_test_" + pos.getX());
            ServerPlayer player = AeronauticsGameTests.pilot(helper, space, pos, com.voidreclaimer.ship.PilotInput.NONE);
            try {
                helper.assertTrue(player.getVehicle() instanceof HelmSeat, "the pilot rides " + player.getVehicle() + ", not a Helm's seat");
                withSable(player, null, () -> helper.assertTrue(Aboard.shipOf(player) == ship,
                        "a Helm seat's rider is on " + name(Aboard.shipOf(player)) + ", not the Helm's ship " + name(ship)));
            } finally {
                player.stopRiding();
                TestPlayers.remove(player);
                AeronauticsGameTests.removeShip(server, space, pos);
            }
            helper.succeed();
        }));
    }

    /**
     * The Uplink asks the same rule ({@code BodyUplink.onMovingShip}; the owner's answer of 2026-12-03, row {@code n1203g-cp2-uplink-aboard}):
     * a Helm seat's rider is on the Helm's ship, so a moving one counts as moving under it, though Sable counts the rider as on none. (A
     * rider is refused by the Uplink as a rider anyway; this is the rule the refusal and the Control Panel's grid read alike.)
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theUplinkCountsAHelmSeatsRiderAsOnTheHelmsMovingShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(675_000, 200, 13_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = space(helper);
        AeronauticsGameTests.helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            AeronauticsGameTests.nameShip(server, space, pos);
            var ship = StationGameTests.shipNamed(space, "vr_test_" + pos.getX());
            ServerPlayer player = AeronauticsGameTests.pilot(helper, space, pos, com.voidreclaimer.ship.PilotInput.NONE);
            Runnable tidy = () -> {
                player.stopRiding();
                TestPlayers.remove(player);
                AeronauticsGameTests.removeShip(server, space, pos);
            };
            helper.assertTrue(player.getVehicle() instanceof HelmSeat, "the pilot rides " + player.getVehicle() + ", not a Helm's seat");
            com.voidreclaimer.debug.ShipSpeed.set(ship, new Vec3(0.0, 0.0, -1.0));
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(com.voidreclaimer.ship.motion.ShipHistory.pointVelocity(ship, player.position()).length() > 0.5,
                            "the Helm's ship did not get going"))
                    .thenExecute(() -> {
                        try {
                            helper.assertTrue(player.getVehicle() instanceof HelmSeat, "the pilot left the Helm's seat as the ship got going");
                            withSable(player, null, () -> helper.assertTrue(com.voidreclaimer.link.BodyUplink.onMovingShip(player),
                                    "a Helm seat's rider on a ship going " + com.voidreclaimer.ship.motion.ShipHistory.pointVelocity(ship, player.position()).length()
                                            + " b/s did not count as on a moving ship"));
                        } finally {
                            tidy.run();
                        }
                    })
                    .thenSucceed();
        }));
    }

    /**
     * The ship Sable counts a body as on is its ship within {@code flight.shipFrameRange} of it, and not beyond, however long Sable goes on
     * counting (replay finding 69, 2026-11-26: a rock that had brushed the body, sixty blocks off and tumbling).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aShipSableCountsABodyAsOnIsItsShipOnlyWithinRange(GameTestHelper helper) {
        BlockPos pos = new BlockPos(673_000, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                double range = Config.SHIP_FRAME_RANGE.get();
                Vec3 middle = deck.world(deck.local(0.0, 0.0, 0.0));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, middle.x + 2.5 + range * 0.5, middle.y + 1.0, middle.z);
                try {
                    withSable(player, deck.ship(), () -> {
                        double near = Aboard.distance(deck.ship().boundingBox(), player.position());
                        helper.assertTrue(near > 1.0 && near < range, "the near spot is " + near + " blocks off, not within the range " + range);
                        helper.assertTrue(Aboard.shipOf(player) == deck.ship(),
                                "a ship Sable counts the body as on, " + near + " blocks off, is not its ship: " + name(Aboard.shipOf(player)));
                        player.setPos(middle.x + 2.5 + range + 40.0, middle.y + 1.0, middle.z);
                        double far = Aboard.distance(deck.ship().boundingBox(), player.position());
                        helper.assertTrue(far > range, "the far spot is " + far + " blocks off, within the range " + range);
                        helper.assertTrue(Aboard.shipOf(player) == null,
                                "a ship " + far + " blocks off is still the body's ship because Sable counts the body as on it");
                    });
                } finally {
                    TestPlayers.remove(player);
                    deck.remove(space);
                }
                helper.succeed();
            });
        });
    }

    /**
     * A player held in the world's own frame ({@code Holds.WORLD}) is on no ship by its hold, even standing on a ship's deck that it rides
     * ({@code Holds.vesselOf} names that deck): flight's frame never took it as a ship, its ride comes from the deck's carry.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPlayerHeldInTheWorldsFrameIsOnNoShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(674_000, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 3, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 world = deck.world(deck.local(1.0, 0.0, 0.0));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, world.x, world.y, world.z);
                player.setData(ModAttachments.FLIGHT_INPUT, com.voidreclaimer.flight.FlightInput.NONE);
                Holds.holdInWorld(player, Direction.UP, HeldDecks.PULL, HoldRule.axis(Direction.UP));
                Vec3 spot = deck.ship().logicalPose().transformPositionInverse(world);
                // Its client's claims, standing on the deck's spot: the server notes the deck under it as it takes each one.
                Runnable claim = () -> {
                    player.doTick();
                    com.voidreclaimer.body.ShipMotion.watch(player);
                    Hold hold = Holds.of(player);
                    if (hold != null) {
                        Vec3 feet = deck.ship().logicalPose().transformPosition(spot);
                        Holds.acceptMove(player, new com.voidreclaimer.network.HeldMovePayload(hold.ship, hold.up, feet, Vec3.ZERO));
                    }
                };
                claims(helper, claim, 5, () -> {
                    try {
                        Hold hold = Holds.of(player);
                        helper.assertTrue(hold != null && Holds.isWorld(hold.ship), "the player is not held in the world's frame");
                        helper.assertTrue(Holds.vesselOf(player) == deck.ship(),
                                "the player held in the world's frame does not ride the deck: it rides " + name(Holds.vesselOf(player)));
                        withSable(player, null, () -> helper.assertTrue(Aboard.shipOf(player) == null,
                                "a player held in the world's frame is on " + name(Aboard.shipOf(player)) + " by its hold"));
                    } finally {
                        Holds.release(player);
                        TestPlayers.remove(player);
                        deck.remove(space);
                    }
                    helper.succeed();
                });
            });
        });
    }

    /** {@code claim} once a tick for {@code ticks} ticks, a new task each tick, then {@code done}. */
    private static void claims(GameTestHelper helper, Runnable claim, int ticks, Runnable done) {
        if (ticks <= 0) {
            done.run();
            return;
        }
        claim.run();
        helper.runAfterDelay(1, () -> claims(helper, claim, ticks - 1, done));
    }
}
