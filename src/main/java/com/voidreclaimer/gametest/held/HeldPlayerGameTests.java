package com.voidreclaimer.gametest.held;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.ShipMotion;
import com.voidreclaimer.flight.FlightInput;
import com.voidreclaimer.flight.ShipFrame;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.gametest.GameTestPack;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestBodies;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.network.HeldMovePayload;
import com.voidreclaimer.network.HeldStatePayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.FrameLook;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.HeldWalk;
import com.voidreclaimer.space.hold.Holds;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * A player on foot in a ship's frame (Phase 2.1): who is held, walking and jumping with vanilla's numbers along a wall, and the server
 * taking a held player's moves in the ship's coordinates through its own sweep.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HeldPlayerGameTests {
    private HeldPlayerGameTests() {}

    private static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }

    private static ServerPlayer playerAt(GameTestHelper helper, HeldDecks.Deck deck, Vec3 local) {
        Vec3 at = deck.world(local);
        return TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
    }

    /** On a wall with a field, a Mech that hasn't engaged is held and walks; engaged it flies, and so does a Drone, as anywhere. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_who")
    public static void aBodyThatWalksIsHeldAndOneThatFliesIsNot(GameTestHelper helper) {
        BlockPos pos = new BlockPos(313_600, 230, 3_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(90)),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(-3, 0, -3), 8));
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(1.5, 0.2, 1.5));
                try {
                    Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
                    Holds.decide(player);
                    helper.assertTrue(Holds.isHeld(player), "a Mech on foot in the wall's field is not held");
                    helper.assertTrue(!ThrusterFlight.isActive(player), "a held Mech is on thrusters");
                    player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.NONE.withEngaged(true));
                    Holds.decide(player);
                    helper.assertTrue(!Holds.isHeld(player), "an engaged Mech is still held");
                    player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.NONE);
                    Bodies.store(player, Bodies.preset(BuiltinBodies.DRONE, true));
                    Holds.decide(player);
                    helper.assertTrue(!Holds.isHeld(player), "a Drone is held: it flies in a frame");
                    helper.succeed();
                } finally {
                    Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                    Holds.release(player);
                    TestPlayers.remove(player);
                    deck.remove(space);
                }
            });
        });
    }

    /**
     * An engaged Mech in a vessel's wall field is not in zero-G for its thrusters (held bodies, plan step 2.9): in the air it stays engaged,
     * resting on the wall along the pull with Space let go it drops back to walking and is held, and with Space held it keeps flying.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_land")
    public static void anEngagedMechLandsOnAWallAndIsHeld(GameTestHelper helper) {
        BlockPos pos = new BlockPos(318_600, 230, 3_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(90)),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(-3, 0, -3), 8));
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(1.5, 2.5, 1.5));
                try {
                    Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
                    player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.NONE.withEngaged(true));
                    Vec3 down = ThrusterFlight.down(player);
                    helper.assertTrue(com.voidreclaimer.space.ZeroGravity.isZeroG(player) && down.lengthSqr() > 0.5,
                            "the wall's field does not pull the Mech sideways: " + down);
                    helper.assertTrue(Holds.wouldHoldWalking(player), "the wall's field would not hold the Mech on foot");
                    helper.assertTrue(ThrusterFlight.engagedNext(player, false), "an engaged Mech in the air over the wall dropped out of the air");
                    helper.assertTrue(!com.voidreclaimer.body.BoxCollision.restsAlong(player, down, ThrusterFlight.LANDED_DEPTH),
                            "a Mech in the air rests on the wall");

                    // Down onto the wall, its face toward the pull 0.05 above it.
                    var box = player.getBoundingBox();
                    Vec3 face = box.getCenter().add(down.scale(com.voidreclaimer.flight.Landers.reachToward(box, down)));
                    double gap = deck.ship().logicalPose().transformPositionInverse(face).y - deck.top().y;
                    helper.assertTrue(gap > 0.5 && gap < 3.0, "the Mech is not over the wall: " + gap + " to it");
                    Vec3 at = player.position().add(down.scale(gap - 0.05));
                    player.setPos(at.x, at.y, at.z);
                    VoidReclaimer.LOGGER.info("HOLD land: {} blocks to the wall, moved down onto it", String.format(Locale.ROOT, "%.4f", gap));
                    helper.assertTrue(com.voidreclaimer.body.BoxCollision.restsAlong(player, down, ThrusterFlight.LANDED_DEPTH),
                            "a Mech 0.05 off the wall does not rest on it");
                    helper.assertTrue(ThrusterFlight.engagedNext(player, true), "a Mech on the wall holding Space stopped flying");
                    helper.assertTrue(!ThrusterFlight.engagedNext(player, false), "a Mech landed on the wall stays engaged");

                    player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.NONE);
                    Holds.decide(player);
                    helper.assertTrue(Holds.isHeld(player), "a Mech that landed on the wall is not held");
                    helper.succeed();
                } finally {
                    Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                    Holds.release(player);
                    TestPlayers.remove(player);
                    deck.remove(space);
                }
            });
        });
    }

    /**
     * As {@link #anEngagedMechLandsOnAWallAndIsHeld}, with an addon refusing the hold ({@code BodyHoldEvent.Enter} cancelled for a body
     * tagged {@link TestEventListeners#REFUSE_HOLD}): the Mech landed on the wall counts as down from the air, but it is not held, and it
     * stays on its thrusters ({@code ThrusterFlight.isActive}, left alone on purpose, held bodies 2.9c), so nothing is stuck: it can fly off
     * the wall. Known issue L34 said this was untested.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_land")
    public static void aMechAnAddonWontLetBeHeldStaysOnItsThrustersOnAWall(GameTestHelper helper) {
        BlockPos pos = new BlockPos(494_000, 230, 18_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(90)),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(-3, 0, -3), 8));
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(1.5, 2.5, 1.5));
                try {
                    player.addTag(TestEventListeners.REFUSE_HOLD);
                    Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
                    player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.NONE.withEngaged(true));
                    Vec3 down = ThrusterFlight.down(player);
                    helper.assertTrue(com.voidreclaimer.space.ZeroGravity.isZeroG(player) && down.lengthSqr() > 0.5,
                            "the wall's field does not pull the Mech sideways: " + down);

                    // Down onto the wall, its face toward the pull 0.05 above it.
                    var box = player.getBoundingBox();
                    Vec3 face = box.getCenter().add(down.scale(com.voidreclaimer.flight.Landers.reachToward(box, down)));
                    double gap = deck.ship().logicalPose().transformPositionInverse(face).y - deck.top().y;
                    helper.assertTrue(gap > 0.5 && gap < 3.0, "the Mech is not over the wall: " + gap + " to it");
                    Vec3 at = player.position().add(down.scale(gap - 0.05));
                    player.setPos(at.x, at.y, at.z);
                    helper.assertTrue(!ThrusterFlight.engagedNext(player, false), "a Mech landed on the wall stays engaged");

                    player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.NONE);
                    Holds.decide(player);
                    helper.assertFalse(Holds.isHeld(player), "a Mech an addon refuses was held on the wall");
                    helper.assertTrue(ThrusterFlight.isActive(player), "a Mech an addon refuses, landed on the wall and not held, is off its thrusters");
                    helper.succeed();
                } finally {
                    Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                    player.removeTag(TestEventListeners.REFUSE_HOLD);
                    Holds.release(player);
                    TestPlayers.remove(player);
                    deck.remove(space);
                }
            });
        });
    }

    /**
     * The owner's report of 2026-11-09, the tour's gravity deck: a Mech standing still on a deck turned 30 degrees, held by its generator's
     * field with its thrusters not engaged, stays where it stands, as on a floor.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_slant")
    public static void aMechStandsStillOnASlantedDeck(GameTestHelper helper) {
        BlockPos pos = new BlockPos(323_800, 230, 3_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(30)),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(3, 0, -3), 8));
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(0.0, 0.5, 0.0));
                Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
                player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.NONE);
                StringBuilder trace = new StringBuilder();
                Vec3[] first = new Vec3[1];
                for (int tick = 0; tick < 60; tick++) {
                    // The rule runs in the entity tick event, which a test player's own tick doesn't post.
                    Holds.decide(player);
                    player.doTick();
                    // A player's move is its client's; here the server runs it, as a client would.
                    Holds.travel(player);
                    Hold hold = Holds.of(player);
                    if (tick % 5 == 4) {
                        trace.append(String.format(Locale.ROOT, "%n  t%d held %s%s", tick, hold != null,
                                hold == null ? " at " + player.position() : String.format(Locale.ROOT, " %s feet %s standing %s speed %.4f", hold.up, hold.feet, hold.grounded, hold.velocity.length())));
                    }
                    if (tick == 30 && hold != null) {
                        first[0] = hold.feet;
                    }
                }
                Hold hold = Holds.of(player);
                double moved = hold == null || first[0] == null ? Double.NaN : hold.feet.distanceTo(first[0]);
                VoidReclaimer.LOGGER.info("HOLD slant: moved {} over the last 30 ticks{}", moved, trace);
                Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                Holds.release(player);
                TestPlayers.remove(player);
                deck.remove(space);
                helper.assertTrue(hold != null && hold.grounded && moved < 0.01, "the Mech did not stand still on the slanted deck: moved " + moved + trace);
                helper.succeed();
            });
        });
    }

    /**
     * The owner's report of 2026-11-09: a Mech flying straight down onto the tour's deck turned 30 degrees stops where it lands. In its last
     * flying tick vanilla's collision stops its fall into the slope one axis at a time and leaves the rest of its approach as a shove along
     * the slope; the frame takes the speed it asked for instead ({@code ThrusterFlight.askedSpeed}), which is straight into the deck. (A
     * test player's flight doesn't meet a ship as a client's does, so the bend is made by hand here; the client check is in the progress
     * notes.)
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_land_slide")
    public static void aBodyTheFrameTakesFromFlightKeepsTheSpeedItAskedFor(GameTestHelper helper) {
        BlockPos pos = new BlockPos(324_200, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(-30)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(0.0, 1.5, 0.0));
                Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
                // Looking 30 degrees up, so the view's down is the deck's, thrusting down onto it.
                player.setYRot(0f);
                player.setXRot(-30f);
                player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.of(false, false, false, false, false, true).withEngaged(true));
                Vec3 normal = deck.ship().logicalPose().transformNormal(new Vec3(0, 1, 0)).normalize();
                player.setDeltaMovement(normal.scale(-0.25));
                ThrusterFlight.travel(player);
                Vec3 asked = ThrusterFlight.askedSpeed(player);
                // What vanilla's collision leaves of it on the slope: the fall stopped, the rest of the approach kept.
                Vec3 bent = new Vec3(asked.x, 0.0, asked.z);
                player.setDeltaMovement(bent);
                Hold hold = Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                String facts = String.format(Locale.ROOT, "asked %s, bent to %s, taken as %s in the frame", asked, bent, hold.velocity);
                VoidReclaimer.LOGGER.info("HOLD taken from flight: {}", facts);
                Holds.release(player);
                TestPlayers.remove(player);
                deck.remove(space);
                helper.assertTrue(asked.dot(normal) < -0.2, "the Mech did not fly into the deck: " + facts);
                helper.assertTrue(Math.hypot(hold.velocity.x, hold.velocity.z) < 1.0E-6 && hold.velocity.y < -0.2,
                        "the frame took a shove along the deck, not the speed asked for: " + facts);
                helper.succeed();
            });
        });
    }

    /** The same landing on the tour's deck turned 30 degrees (the owner's report of 2026-11-09). */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_land_slant")
    public static void anEngagedMechLandsOnASlantedDeckAndIsHeld(GameTestHelper helper) {
        BlockPos pos = new BlockPos(324_000, 230, 3_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(30)),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(-3, 0, -3), 8));
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(1.5, 2.5, 1.5));
                try {
                    Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
                    player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.NONE.withEngaged(true));
                    Vec3 down = ThrusterFlight.down(player);
                    helper.assertTrue(com.voidreclaimer.space.ZeroGravity.isZeroG(player) && down.lengthSqr() > 0.5,
                            "the wall's field does not pull the Mech sideways: " + down);
                    helper.assertTrue(Holds.wouldHoldWalking(player), "the wall's field would not hold the Mech on foot");
                    helper.assertTrue(ThrusterFlight.engagedNext(player, false), "an engaged Mech in the air over the wall dropped out of the air");
                    helper.assertTrue(!com.voidreclaimer.body.BoxCollision.restsAlong(player, down, ThrusterFlight.LANDED_DEPTH),
                            "a Mech in the air rests on the wall");

                    // Down onto the wall, its face toward the pull 0.05 above it.
                    var box = player.getBoundingBox();
                    Vec3 face = box.getCenter().add(down.scale(com.voidreclaimer.flight.Landers.reachToward(box, down)));
                    double gap = deck.ship().logicalPose().transformPositionInverse(face).y - deck.top().y;
                    helper.assertTrue(gap > 0.5 && gap < 3.0, "the Mech is not over the wall: " + gap + " to it");
                    Vec3 at = player.position().add(down.scale(gap - 0.05));
                    player.setPos(at.x, at.y, at.z);
                    VoidReclaimer.LOGGER.info("HOLD land: {} blocks to the wall, moved down onto it", String.format(Locale.ROOT, "%.4f", gap));
                    helper.assertTrue(com.voidreclaimer.body.BoxCollision.restsAlong(player, down, ThrusterFlight.LANDED_DEPTH),
                            "a Mech 0.05 off the wall does not rest on it");
                    helper.assertTrue(ThrusterFlight.engagedNext(player, true), "a Mech on the wall holding Space stopped flying");
                    helper.assertTrue(!ThrusterFlight.engagedNext(player, false), "a Mech landed on the wall stays engaged");

                    player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.NONE);
                    Holds.decide(player);
                    helper.assertTrue(Holds.isHeld(player), "a Mech that landed on the wall is not held");
                    helper.succeed();
                } finally {
                    Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                    Holds.release(player);
                    TestPlayers.remove(player);
                    deck.remove(space);
                }
            });
        });
    }

    /** A held player on a wall walks across it at vanilla's pace, the way it looks laid flat on the wall, and jumps as high as vanilla's. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_walk")
    public static void aHeldPlayerWalksAndJumpsOnAWallAsOnTheGround(GameTestHelper helper) {
        BlockPos pos = new BlockPos(313_800, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 8, new Quaterniond().rotateX(Math.toRadians(90)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(-7.0, 0.5, 0.5));
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                // The wall's up is the world's south. Looking south-east and level, half the look is along the wall's up: laid flat on the
                // wall, the way on is the wall's own +x (turning about the world's x keeps x).
                // A living thing looks the way its head turns.
                player.setYRot(-60f);
                player.setYHeadRot(-60f);
                player.setXRot(0f);
                double[] across = new double[41];
                double[] height = {0.0};
                tick(helper, 0, 120, at -> {
                    Hold hold = Holds.of(player);
                    if (at >= 10 && at <= 50) {
                        player.zza = 0.98f;
                        across[at - 10] = hold.feet.x;
                    } else {
                        player.zza = 0f;
                    }
                    if (at == 70) {
                        player.jumpFromGround();
                    }
                    if (at > 70) {
                        height[0] = Math.max(height[0], deck.above(player));
                    }
                    Holds.travel(player);
                }, () -> {
                    Hold hold = Holds.of(player);
                    double pace = (across[40] - across[20]) / 20.0;
                    String facts = String.format(Locale.ROOT, "walked %.4f a tick, %.3f in all, %.4f off the wall at the end, jumped %.3f, standing %s",
                            pace, across[40] - across[0], deck.above(player), height[0], hold.grounded);
                    VoidReclaimer.LOGGER.info("HOLD walk: {}", facts);
                    helper.assertTrue(Math.abs(pace - 0.2158) <= 0.004, "not vanilla's pace: " + facts);
                    helper.assertTrue(Math.abs(hold.feet.z - deck.local(0, 0, 0.5).z) <= 0.01, "it did not walk the way it looks: " + facts);
                    helper.assertTrue(Math.abs(height[0] - 1.2522) <= 0.03, "not vanilla's jump: " + facts);
                    helper.assertTrue(hold.grounded && Math.abs(deck.above(player)) <= 0.01, "it did not land on the wall: " + facts);
                    Holds.release(player);
                    TestPlayers.remove(player);
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * The server takes a held player's moves in the ship's coordinates: forty along a deck at 45° land where they claim with nothing sent
     * back. A claim into the deck, for another frame, or too far is taken short and sent back. A world move packet doesn't move it in the
     * frame: the ship's motion as the client saw it would count twice.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_moves")
    public static void theServerTakesAHeldPlayersMovesThroughItsOwnSweep(GameTestHelper helper) {
        BlockPos pos = new BlockPos(314_000, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(45)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(-1.5, 0.0, -3.5));
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                TestPlayers.Recorder told = TestPlayers.record(player, HeldStatePayload.TYPE);
                Hold hold = Holds.of(player);
                Vec3 along = new Vec3(0, 0, 0.175);
                for (int i = 1; i <= 40; i++) {
                    Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, deck.local(-1.5, 0.0, -3.5 + i * 0.175), along));
                }
                Vec3 last = deck.local(-1.5, 0.0, -3.5 + 40 * 0.175);
                // The player's own ticks on the server, as the game runs them between moves: they leave its feet to the client's moves.
                for (int i = 0; i < 5; i++) {
                    player.doTick();
                }
                double off = hold.feet.distanceTo(last);
                double worldOff = player.position().distanceTo(deck.world(last));
                int sentBack = told.count(HeldStatePayload.class);
                boolean stood = hold.grounded;

                Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, last.add(0, -0.5, 0), Vec3.ZERO));
                double afterCheat = deck.above(player);
                int afterCheatBack = told.count(HeldStatePayload.class) - sentBack;
                Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.NORTH, last.add(0, 0, 0.1), Vec3.ZERO));
                Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, last.add(0, 0, 6.0), Vec3.ZERO));
                double afterRefused = hold.feet.distanceTo(last);
                Vec3 feetAfterRefused = hold.feet;
                int refusedBack = told.count(HeldStatePayload.class) - sentBack - afterCheatBack;

                Vec3 elsewhere = deck.world(last.add(0, 0, -2.0));
                TestPlayers.acceptTeleports(player);
                player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(elsewhere.x, elsewhere.y, elsewhere.z, true));
                double afterPacket = hold.feet.distanceTo(last);
                helper.runAfterDelay(1, () -> {
                    double backOn = player.position().distanceTo(deck.world(last));
                    HeldStatePayload correction = told.lastSent(HeldStatePayload.class);
                    String facts = String.format(Locale.ROOT, "after forty moves and five of its own ticks %.4f off the claim (%.4f in the world), standing %s, %d sent back; a claim into "
                            + "the deck leaves the feet %.4f off it, %d sent back; another frame's and a long claim leave them %.4f off, %d sent back; a world "
                            + "move packet %.4f off, and a tick later %.4f from the deck in the world; last sent back %s",
                            off, worldOff, stood, sentBack, afterCheat, afterCheatBack, afterRefused, refusedBack, afterPacket, backOn, correction);
                    VoidReclaimer.LOGGER.info("HOLD moves: {}", facts);
                    helper.assertTrue(off <= 1.0E-6 && worldOff <= 0.01 && stood && sentBack == 0, "the moves along the deck were not taken: " + facts);
                    helper.assertTrue(Math.abs(afterCheat) <= 0.01 && afterCheatBack == 1, "a claim into the deck was taken: " + facts);
                    helper.assertTrue(afterRefused <= 0.01 && refusedBack == 2, "a refused claim was taken: " + facts);
                    helper.assertTrue(correction != null && correction.held() && correction.feet().distanceTo(feetAfterRefused) <= 1.0E-9,
                            "what was sent back is not where the server has it: " + facts);
                    helper.assertTrue(afterPacket <= 0.01 && backOn <= 0.01, "a world move packet moved the held player: " + facts);
                    Holds.release(player);
                    TestPlayers.remove(player);
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A held player's client places it by its own copy of the ship's pose, which lags the server's by the network's delay, so the world
     * position in its move packets is off the server's by the ship's travel in that time: 12 blocks is 100 b/s with about a hundred
     * milliseconds' lag. The server takes no world position from a held player (its moves come in the ship's coordinates): it neither pulls
     * it back ("moved too quickly", "moved wrongly") nor moves it there. The same packet from a player flying near it is pulled back as
     * vanilla pulls back anyone, so the check stays for everyone the server doesn't hold.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "held_world_packet")
    public static void aHeldPlayersWorldPositionIsNeverPulledBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(394_000, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 feet = deck.local(0.5, 0.0, 0.5);
                ServerPlayer player = playerAt(helper, deck, feet);
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                // One tick of its connection, as the server gives a real one: before its first, vanilla measures each packet from where
                // the player is then.
                player.connection.tick();
                TestPlayers.acceptTeleports(player);
                Vec3 at = player.position();
                StringBuilder facts = new StringBuilder();
                boolean pulled = false;
                double moved = 0.0;
                for (Vec3 off : new Vec3[] {new Vec3(0, 0, -12.0), new Vec3(0, 0, -2.0), new Vec3(0.6, 0, 0)}) {
                    Vec3 claim = at.add(off);
                    player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(claim.x, claim.y, claim.z, true));
                    boolean back = TestPlayers.pulledBack(player);
                    double away = player.position().distanceTo(at);
                    facts.append(String.format(Locale.ROOT, "%.1f off: %s, %.3f moved (Sable tracks it: %s, changing dimension: %s); ", off.length(),
                            back ? "pulled back" : "not pulled back", away, dev.ryanhcode.sable.Sable.HELPER.getTrackingSubLevel(player) != null,
                            player.isChangingDimension()));
                    pulled |= back;
                    moved = Math.max(moved, away);
                    TestPlayers.acceptTeleports(player);
                }
                // A ship over 10 blocks a tick: the frame has placed the player 12 blocks from where the tick began, and its packet
                // (read as that placing) is measured from there. A new tick first: vanilla allows 10 blocks for each packet of a tick.
                player.connection.tick();
                player.connection.resetPosition();
                Vec3 placed = at.add(0, 0, -12.0);
                player.setPos(placed);
                player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(placed.x, placed.y, placed.z + 1.0, true));
                boolean fastPulled = TestPlayers.pulledBack(player);
                double fastMoved = player.position().distanceTo(placed);
                facts.append(String.format(Locale.ROOT, "placed 12.0 on in a tick: %s, %.3f moved; ", fastPulled ? "pulled back" : "not pulled back", fastMoved));
                TestPlayers.acceptTeleports(player);
                player.setPos(at);
                boolean stillHeld = Holds.isHeld(player);
                Holds.release(player);
                // Off the deck, where Sable carries no one: a player standing on a ship is Sable's, which lets it off the same check.
                Vec3 above = deck.world(feet).add(0, 30.0, 0);
                ServerPlayer flyer = TestPlayers.survivalInDeepSpace(helper, above.x, above.y, above.z);
                flyer.connection.tick();
                TestPlayers.acceptTeleports(flyer);
                Vec3 free = flyer.position().add(0, 0, -12.0);
                flyer.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(free.x, free.y, free.z, true));
                boolean freePulled = TestPlayers.pulledBack(flyer);
                facts.append("a player not held, 12.0 off: ").append(freePulled ? "pulled back" : "not pulled back");
                TestPlayers.acceptTeleports(flyer);
                TestPlayers.remove(flyer);
                VoidReclaimer.LOGGER.info("HOLD world packet: {}", facts);
                TestPlayers.remove(player);
                deck.remove(space);
                helper.assertTrue(stillHeld, "a world move packet let the held player go: " + facts);
                helper.assertTrue(!pulled && moved <= 1.0E-6, "a held player's world position was checked: " + facts);
                helper.assertTrue(!fastPulled && fastMoved <= 1.0E-6, "a held player was pulled back from the frame's own placing: " + facts);
                helper.assertTrue(freePulled, "a player not held was not pulled back 12 blocks: " + facts);
                helper.succeed();
            });
        });
    }

    /**
     * Just after the server lets a held player go, its client's next packet was placed by its lagging copy of the pose, off the server's copy
     * by the frame's travel over the network's delay: 12 blocks at 30 b/s is 400 ms. Vanilla measures that packet from the server's copy, so
     * without a grace it pulled the player back once at the let-go. Back along the frame's carry, within {@code ReleaseGrace.TICKS} of it and
     * the config's slack ({@code gravity.letGoSlack}) more, it is taken, with the other packets of that tick; a gap the other way, one over that reach, or a
     * packet of a later tick is pulled back as before.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "held_world_packet")
    public static void aPlayerLetGoFromAFastDeckIsNotPulledBackByItsLaggingPacket(GameTestHelper helper) {
        BlockPos pos = new BlockPos(394_000, 230, 3_200);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(0.5, 0.0, 0.5));
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                player.connection.tick();
                TestPlayers.acceptTeleports(player);
                Vec3 lagging = player.position();
                // The frame carries it at 1.5 blocks a tick (30 b/s), and the server's copy is 12 blocks on as the tick begins.
                Holds.carry(player, new Vec3(0, 0, -1.5));
                player.setPos(lagging.add(0, 0, -12.0));
                player.connection.tick();
                player.connection.resetPosition();
                Holds.release(player);
                boolean letGo = !Holds.isHeld(player);
                StringBuilder facts = new StringBuilder();
                player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(lagging.x, lagging.y, lagging.z, true));
                boolean firstPulled = TestPlayers.pulledBack(player);
                double firstOff = player.position().distanceTo(lagging);
                facts.append(String.format(Locale.ROOT, "the lagging packet 12 back at the let-go: %s, %.3f off it; ",
                        firstPulled ? "pulled back" : "taken", firstOff));
                TestPlayers.acceptTeleports(player);
                // The same tick, 16 the other way (ahead along the carry): checked as before.
                boolean aheadPulled = pulledBy(player, new Vec3(0, 0, -16.0));
                facts.append("16 ahead in the same tick: ").append(aheadPulled ? "pulled back" : "taken").append("; ");
                // The same tick, back along the carry but over its reach (15) and the slack: checked as before.
                double over = 15.0 + Config.HOLD_LET_GO_SLACK.get() + 1.0;
                boolean farPulled = pulledBy(player, new Vec3(0, 0, over));
                var farCounted = player.getData(com.voidreclaimer.registry.ModAttachments.FLIGHT_TRACKER).stats().lastVanilla();
                facts.append(String.format(Locale.ROOT, "%.1f back in the same tick: ", over)).append(farPulled ? "pulled back" : "taken")
                        .append(", counted ").append(farCounted).append("; ");
                helper.runAfterDelay(1, () -> {
                    // The next tick, within the reach: the grace was used up by the tick that took a packet.
                    boolean nextPulled = pulledBy(player, new Vec3(0, 0, 12.0));
                    var stats = player.getData(com.voidreclaimer.registry.ModAttachments.FLIGHT_TRACKER).stats();
                    var nextCounted = stats.lastVanilla();
                    facts.append("12 back the next tick: ").append(nextPulled ? "pulled back" : "taken").append(", counted ").append(nextCounted)
                            .append(", too quick ").append(stats.tooQuick()).append(", near a let-go ").append(stats.vanillaNearLetGo());
                    VoidReclaimer.LOGGER.info("HOLD release grace: {}", facts);
                    TestPlayers.remove(player);
                    deck.remove(space);
                    helper.assertTrue(letGo, "the player was not let go: " + facts);
                    helper.assertTrue(!firstPulled && firstOff <= 1.0E-6, "the lagging packet at the let-go was pulled back: " + facts);
                    helper.assertTrue(aheadPulled, "a packet ahead along the carry was spared: " + facts);
                    helper.assertTrue(farPulled, "a packet over the carry's reach was spared: " + facts);
                    helper.assertTrue(nextPulled, "a packet of the tick after the grace was used was spared: " + facts);
                    // debug speedcheck counts each as vanilla's "moved too quickly", a let-go a few ticks before each and the player not held.
                    helper.assertTrue(farCounted != null && farCounted.tooQuick() && !farCounted.held() && farCounted.sinceLetGo() >= 0
                            && farCounted.sinceLetGo() <= com.voidreclaimer.space.hold.ReleaseGrace.TICKS && Math.abs(farCounted.gap() - over) < 1.0E-6,
                            "the pull back over the reach was not counted as one just after a let-go: " + facts);
                    helper.assertTrue(nextCounted != null && nextCounted.tooQuick() && nextCounted.sinceLetGo() >= 1
                            && stats.tooQuick() == 3 && stats.vanillaNearLetGo() == 3 && stats.vanillaHeld() == 0,
                            "the pull backs after the let-go were not counted: " + facts);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A player held on a deck that isn't moving walks 1.5 blocks a tick in it, so its speed in the world is that walk; let go, a packet 12
     * back along the walk is pulled back. The grace is bounded by the frame's own carry at the feet, which is none here: a client's claimed
     * walk can't widen it (the old bound, the world speed times {@code ReleaseGrace.TICKS}, spared it).
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "held_world_packet")
    public static void aPlayerLetGoFromAStillDeckGetsNoGraceForItsWalk(GameTestHelper helper) {
        BlockPos pos = new BlockPos(394_400, 230, 3_200);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(0.5, 0.0, -3.0));
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                player.connection.tick();
                TestPlayers.acceptTeleports(player);
                walkThenLetGo(helper, deck, space, player, 1);
            });
        });
    }

    /**
     * Sable places a player it carries on a ship by the server's pose, its client by its own lagging copy, and turns vanilla's "moved too
     * quickly" check off meanwhile; as the player leaves the ship the check comes back with the server's copy ahead by the ship's travel
     * over the round trip (18 blocks at 55 b/s with 150 ms each way, the play test's runs of 2026-12-12). Just after a tick Sable carried it
     * ({@code ShipLeave.noteTracked}, the seam each such tick calls), a packet 12 back along the ship's carry of 1.5 blocks a tick is taken;
     * one that was never carried, one ahead, and one the tick after the grace was used are pulled back as before.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "held_world_packet")
    public static void theShipLeaveGraceSparesOneLaggingTickAfterTheLastCarriedOne(GameTestHelper helper) {
        BlockPos pos = new BlockPos(394_800, 230, 3_200);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            player.connection.tick();
            TestPlayers.acceptTeleports(player);
            StringBuilder facts = new StringBuilder();
            boolean neverCarried = pulledBy(player, new Vec3(0, 0, 12.0));
            facts.append("12 back, never carried: ").append(neverCarried ? "pulled back" : "taken").append("; ");
            com.voidreclaimer.space.hold.ShipLeave.noteTracked(player, new Vec3(0, 0, -1.5));
            boolean ahead = pulledBy(player, new Vec3(0, 0, -16.0));
            facts.append("16 ahead just after: ").append(ahead ? "pulled back" : "taken").append("; ");
            Vec3 before = player.position();
            boolean back = pulledBy(player, new Vec3(0, 0, 12.0));
            double moved = player.position().distanceTo(before);
            facts.append(String.format(Locale.ROOT, "12 back just after: %s, moved %.2f; ", back ? "pulled back" : "taken", moved));
            helper.runAfterDelay(1, () -> {
                boolean next = pulledBy(player, new Vec3(0, 0, 12.0));
                facts.append("12 back the next tick: ").append(next ? "pulled back" : "taken");
                VoidReclaimer.LOGGER.info("HOLD ship leave grace: {}", facts);
                com.voidreclaimer.space.hold.ShipLeave.forget(player);
                TestPlayers.remove(player);
                helper.assertTrue(neverCarried, "a player Sable never carried was spared: " + facts);
                helper.assertTrue(ahead, "a packet ahead along the ship's carry was spared: " + facts);
                helper.assertTrue(!back && Math.abs(moved - 12.0) < 1.0E-6, "the lagging packet just after the ship was pulled back: " + facts);
                helper.assertTrue(next, "a packet of the tick after the grace was used was spared: " + facts);
                helper.succeed();
            });
        });
    }

    /**
     * The real path of {@code theShipLeaveGraceSparesOneLaggingTickAfterTheLastCarriedOne}: a player beside a deck moving at 20 b/s sends a
     * move packet in the deck's own coordinates, so Sable tracks it on the deck ({@code sable$handle}) and its tick marks the deck's carry
     * ({@code ShipLeave}); then a packet in the world's, 12 blocks back along the deck's motion, as a lagging client sends on leaving it: Sable
     * stops tracking it and the packet is taken, not pulled back.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "held_world_packet")
    public static void aPlayerLeavingAMovingDeckSableCarriedIsNotPulledBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(395_200, 230, 3_200);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            HeldDecks.setMoving(deck, 0.0, new Vec3(20.0, 0.0, 0.0));
            helper.runAfterDelay(5, () -> {
                Vec3 local = deck.local(0.5, 0.0, 0.5);
                ServerPlayer player = playerAt(helper, deck, local);
                player.connection.tick();
                TestPlayers.acceptTeleports(player);
                StringBuilder facts = new StringBuilder();
                // The client claims the deck: its packet is in the deck's coordinates, which Sable turns into the world's by its pose.
                player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(local.x, local.y, local.z, true));
                boolean claimPulled = TestPlayers.pulledBack(player);
                TestPlayers.acceptTeleports(player);
                boolean tracked = dev.ryanhcode.sable.Sable.HELPER.getTrackingSubLevel(player) != null;
                player.connection.tick();
                var mark = com.voidreclaimer.space.hold.ShipLeave.mark(player);
                Vec3 along = deck.speed().normalize();
                facts.append(String.format(Locale.ROOT, "claim in the deck's coordinates: %s, tracked %s, mark %s, deck at %s b/s; ",
                        claimPulled ? "pulled back" : "taken", tracked, mark, deck.speed().length()));
                Vec3 before = player.position();
                Vec3 lagging = before.subtract(along.scale(12.0));
                player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(lagging.x, lagging.y, lagging.z, true));
                boolean back = TestPlayers.pulledBack(player);
                boolean stillTracked = dev.ryanhcode.sable.Sable.HELPER.getTrackingSubLevel(player) != null;
                double off = player.position().distanceTo(lagging);
                facts.append(String.format(Locale.ROOT, "12 back in the world's: %s, %.3f off it, tracked after %s", back ? "pulled back" : "taken",
                        off, stillTracked));
                VoidReclaimer.LOGGER.info("HOLD ship leave, real path: {}", facts);
                com.voidreclaimer.space.hold.ShipLeave.forget(player);
                TestPlayers.remove(player);
                deck.remove(space);
                helper.assertTrue(!claimPulled && tracked, "Sable did not track the player on the deck: " + facts);
                helper.assertTrue(mark != null && mark.carry().length() > 0.5, "its tick did not mark the deck's carry: " + facts);
                helper.assertTrue(!stillTracked, "Sable still tracks the player after a packet in the world's coordinates: " + facts);
                helper.assertTrue(!back && off <= 0.3, "the lagging packet on leaving the deck was pulled back: " + facts);
                helper.succeed();
            });
        });
    }

    /** One claim a tick, 1.5 on along the deck from where {@code step} left it; after the fourth, the let-go and the packet back. */
    private static void walkThenLetGo(GameTestHelper helper, HeldDecks.Deck deck, ServerLevel space, ServerPlayer player, int step) {
        helper.runAfterDelay(1, () -> {
            Vec3 along = new Vec3(0, 0, 1.5);
            Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, deck.local(0.5, 0.0, -3.0 + step * 1.5), along));
            if (step < 4) {
                walkThenLetGo(helper, deck, space, player, step + 1);
                return;
            }
            Hold hold = Holds.of(player);
            double walk = hold == null ? 0.0 : hold.worldSpeed().length();
            TestPlayers.acceptTeleports(player);
            player.connection.resetPosition();
            Holds.release(player);
            Vec3 at = player.position();
            Vec3 back = at.add(0, 0, -12.0);
            player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(back.x, back.y, back.z, true));
            boolean pulled = TestPlayers.pulledBack(player);
            String facts = String.format(Locale.ROOT, "walking at %.3f in the world; a packet 12 back along the walk: %s", walk,
                    pulled ? "pulled back" : "taken");
            VoidReclaimer.LOGGER.info("HOLD release walk: {}", facts);
            TestPlayers.acceptTeleports(player);
            TestPlayers.remove(player);
            deck.remove(space);
            helper.assertTrue(walk >= 1.4, "the walk was not the player's speed in the world, so the test proves nothing: " + facts);
            helper.assertTrue(pulled, "a packet back along a claimed walk on a still deck was spared: " + facts);
            helper.succeed();
        });
    }

    /**
     * How far off the line back along the frame's carry a packet just after a let-go may be is the config's {@code gravity.letGoSlack}: 6
     * blocks across it (and 12 back, over vanilla's 10 in all) is taken at a slack of 8 and pulled back at 2, in the same tick.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "held_let_go_slack")
    public static void theLetGoSlackIsTheConfigs(GameTestHelper helper) {
        BlockPos pos = new BlockPos(394_800, 230, 3_200);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(0.5, 0.0, 0.5));
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                player.connection.tick();
                TestPlayers.acceptTeleports(player);
                Holds.carry(player, new Vec3(0, 0, -1.5));
                player.connection.resetPosition();
                Holds.release(player);
                Vec3 off = new Vec3(6.0, 0, 12.0);
                Config.HOLD_LET_GO_SLACK.set(8.0);
                boolean wide = pulledBy(player, off);
                Config.HOLD_LET_GO_SLACK.set(2.0);
                boolean narrow = pulledBy(player, off);
                Config.HOLD_LET_GO_SLACK.set(Config.HOLD_LET_GO_SLACK.getDefault());
                String facts = "6 across and 12 back at a slack of 8: " + (wide ? "pulled back" : "taken") + "; at 2: "
                        + (narrow ? "pulled back" : "taken");
                VoidReclaimer.LOGGER.info("HOLD release slack: {}", facts);
                TestPlayers.remove(player);
                deck.remove(space);
                helper.assertTrue(!wide, "a packet within a slack of 8 was pulled back: " + facts);
                helper.assertTrue(narrow, "a packet over a slack of 2 was spared: " + facts);
                helper.succeed();
            });
        });
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = "held_let_go_slack")
    public static void afterLetGoSlack(ServerLevel level) {
        Config.HOLD_LET_GO_SLACK.set(Config.HOLD_LET_GO_SLACK.getDefault());
    }

    /** Whether a move packet {@code gap} off where the player stands as a tick begins is pulled back; a pull-back is then accepted. */
    private static boolean pulledBy(ServerPlayer player, Vec3 gap) {
        player.connection.tick();
        TestPlayers.acceptTeleports(player);
        Vec3 to = player.position().add(gap);
        player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(to.x, to.y, to.z, true));
        boolean pulled = TestPlayers.pulledBack(player);
        TestPlayers.acceptTeleports(player);
        return pulled;
    }

    /**
     * A held player's client pushes it out of a world block before it moves ({@code Holds.worldSweep}), so its claim is from where the push
     * left it. The server pushes its own copy before it measures the claim: the push counts once, the claim is taken as it came and
     * nothing is sent back. Counted twice, the feet would end a push further out and every tick beside a world block would be corrected.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "held_player_world_push")
    public static void theServerPushesAHeldPlayerOutOfTheWorldBeforeItMeasuresItsClaim(GameTestHelper helper) {
        BlockPos pos = new BlockPos(325_400, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(3.5, 0.0, 0.0));
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                TestPlayers.Recorder told = TestPlayers.record(player, HeldStatePayload.TYPE);
                Hold hold = Holds.of(player);
                // The world's block will stand just off the deck's edge, on its level: the player walks up to where its box is 0.1 into it.
                double deep = 0.1;
                Vec3 beside = deck.local(4.5 + deep - player.getBbWidth() / 2.0, 0.0, 0.0);
                Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, beside, Vec3.ZERO));
                double walkedOff = hold.feet.distanceTo(beside);
                int walkedBack = told.count(HeldStatePayload.class);

                BlockPos block = pos.offset(5, 1, 0);
                space.setBlock(block, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
                Vec3 pushed = beside.add(-deep, 0.0, 0.0);
                Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, pushed, Vec3.ZERO));
                double off = hold.feet.distanceTo(pushed);
                double out = beside.x - hold.feet.x;
                int back = told.count(HeldStatePayload.class) - walkedBack;
                // The next tick's claim, a step away from the block: nothing is left to push.
                Vec3 on = pushed.add(-0.1, 0.0, 0.0);
                Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, on, new Vec3(-0.1, 0.0, 0.0)));
                double onOff = hold.feet.distanceTo(on);
                int onBack = told.count(HeldStatePayload.class) - walkedBack - back;
                space.setBlock(block, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);

                String facts = String.format(Locale.ROOT, "the walk to the edge ended %.4f off its claim, %d sent back; with its box %.2f in a world block, the claim from "
                        + "where the push left it ended %.4f off, %.4f out of the block, %d sent back; the next step %.4f off, %d sent back; %d corrections",
                        walkedOff, walkedBack, deep, off, out, back, onOff, onBack, hold.corrections);
                VoidReclaimer.LOGGER.info("HOLD world push: {}", facts);
                Holds.release(player);
                TestPlayers.remove(player);
                deck.remove(space);
                helper.assertTrue(walkedOff <= 1.0E-6 && walkedBack == 0, "the walk to the deck's edge was not taken: " + facts);
                helper.assertTrue(Math.abs(out - deep) <= 0.005, "the player was not pushed out of the world's block once: " + facts);
                helper.assertTrue(off <= 0.005 && back == 0, "the claim from where the push left it was not taken as it came: " + facts);
                helper.assertTrue(onOff <= 0.005 && onBack == 0, "the step after the push was not taken as it came: " + facts);
                helper.succeed();
            });
        });
    }

    /**
     * A body deeper in a world block than one tick's push ({@code BodyBoxes.MOST_PUSH}) is pushed that much a tick on its client before it
     * moves, so its claim is that much out. The server pushes it once before it measures the claim and not again in the sweep: pushed twice
     * its feet would end a push further out than the claim, and the move be sent back every tick until the overlap was worked off.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "held_player_world_push_deep")
    public static void aHeldPlayerDeeperInAWorldBlockThanOnePushIsPushedOneTicksPushByItsClaim(GameTestHelper helper) {
        BlockPos pos = new BlockPos(325_600, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(3.5, 0.0, 0.0));
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                TestPlayers.Recorder told = TestPlayers.record(player, HeldStatePayload.TYPE);
                Hold hold = Holds.of(player);
                // The world's block will stand just off the deck's edge: the player walks up to where its box is 0.4 into it, more than a push.
                double deep = 0.4;
                double push = com.voidreclaimer.body.BodyBoxes.MOST_PUSH;
                Vec3 beside = deck.local(4.5 + deep - player.getBbWidth() / 2.0, 0.0, 0.0);
                Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, beside, Vec3.ZERO));
                double walkedOff = hold.feet.distanceTo(beside);
                int walkedBack = told.count(HeldStatePayload.class);

                BlockPos block = pos.offset(5, 1, 0);
                space.setBlock(block, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
                // What its client does: one tick's push out of the block, then no move of its own.
                Vec3 pushed = beside.add(-push, 0.0, 0.0);
                Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, pushed, Vec3.ZERO));
                double off = hold.feet.distanceTo(pushed);
                int back = told.count(HeldStatePayload.class) - walkedBack;
                space.setBlock(block, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);

                String facts = String.format(Locale.ROOT, "the walk to the edge ended %.4f off its claim, %d sent back; with its box %.2f in a world block, a claim one push (%.2f) out "
                        + "ended %.4f off, %d sent back; %d corrections", walkedOff, walkedBack, deep, push, off, back, hold.corrections);
                VoidReclaimer.LOGGER.info("HOLD deep world push: {}", facts);
                Holds.release(player);
                TestPlayers.remove(player);
                deck.remove(space);
                helper.assertTrue(walkedOff <= 1.0E-6 && walkedBack == 0, "the walk to the deck's edge was not taken: " + facts);
                helper.assertTrue(off <= 0.005 && back == 0, "a body deeper than one push was pushed more than its client pushed it: " + facts);
                helper.succeed();
            });
        });
    }

    /**
     * {@link #aHeldPlayerDeeperInAWorldBlockThanOnePushIsPushedOneTicksPushByItsClaim} for a parked big body, whose boxes have a sweep
     * of their own ({@code Holds.bigSweep}): a skiff parked with its nacelles 0.4 past the deck's front edge, where two world blocks
     * then stand, deeper than one tick's push, claims what its client does, one push back out. The server pushes it once before it
     * measures the claim and not again in the sweep, so the claim is taken as it came and nothing is sent back.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "held_big_world_push_deep")
    public static void aParkedBigBodyDeeperInAWorldBlockThanOnePushIsPushedOneTicksPushByItsClaim(GameTestHelper helper) {
        BlockPos pos = new BlockPos(339_600, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            int half = 8;
            HeldDecks.Deck deck = HeldDecks.build(space, pos, half, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                double deep = 0.4;
                // A parked skiff's nacelles end 2.1 ahead of its feet (aParkedSkiffRestsAndStopsOnItsOwnBoxes); the deck's front edge is half + 0.5 from its middle.
                double ahead = half + 0.5 + deep - 2.1;
                ServerPlayer player = playerAt(helper, deck, deck.local(0.0, 2.0, ahead));
                Bodies.store(player, TestBodies.of(helper, TestBodies.SKIFF, true));
                player.setYRot(0f);
                player.setYHeadRot(0f);
                player.setXRot(0f);
                Hold taken = Holds.holdParked(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                tick(helper, 0, 40, at -> Holds.travel(player), () -> {
                    Hold hold = Holds.of(player);
                    Vec3 rest = hold.feet;
                    // Two world blocks off the deck's front edge, three wide and two high, where each nacelle stands.
                    List<BlockPos> posts = new java.util.ArrayList<>();
                    for (int x = -6; x <= 6; x++) {
                        for (int y = 1; y <= 2; y++) {
                            if (Math.abs(x) >= 4) {
                                posts.add(pos.offset(x, y, half + 1));
                            }
                        }
                    }
                    posts.forEach(at -> space.setBlock(at, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3));
                    TestPlayers.Recorder told = TestPlayers.record(player, HeldStatePayload.TYPE);
                    // What its client does: one tick's push out of the blocks, then no move of its own.
                    double push = com.voidreclaimer.body.BodyBoxes.MOST_PUSH;
                    Vec3 pushed = rest.add(0.0, 0.0, -push);
                    Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, pushed, Vec3.ZERO));
                    double off = hold.feet.distanceTo(pushed);
                    int back = told.count(HeldStatePayload.class);
                    posts.forEach(at -> space.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3));
                    String facts = String.format(Locale.ROOT, "big %s, yaw %.2f; it rested %.4f along the deck (put at %.4f), standing %s; with its nacelles %.2f in "
                            + "world blocks, a claim one push (%.2f) out ended %.4f off, %d sent back; %d corrections", taken.big(), taken.yaw, rest.z - deck.top().z,
                            ahead, hold.grounded, deep, push, off, back, hold.corrections);
                    VoidReclaimer.LOGGER.info("HOLD deep world push, parked: {}", facts);
                    Holds.release(player);
                    TestPlayers.remove(player);
                    deck.remove(space);
                    helper.assertTrue(taken.big() && Math.abs(taken.yaw) <= 0.5, "not taken as a big body pointing along the deck: " + facts);
                    helper.assertTrue(Math.abs(rest.z - deck.top().z - ahead) <= 0.02, "it did not rest where it was put: " + facts);
                    helper.assertTrue(off <= 0.005 && back == 0, "a parked body deeper than one push was pushed more than its client pushed it: " + facts);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * Plan step 3.2c: a held player whose exact up leans further off its face's axis each move, as walking out from a point field's middle
     * does, claims feet its client pushed up as its box turned (a corner would dip into the deck). The server turns its own box before it
     * measures the claim, so each push counts once: every claim is taken as it came, none is sent back, and the box ends on the deck.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "held_player_turned_claims")
    public static void theServerTakesClaimsOfABoxTurningOffItsAxis(GameTestHelper helper) {
        BlockPos pos = new BlockPos(323_600, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 start = deck.local(0.0, 0.0, 0.0);
                ServerPlayer player = playerAt(helper, deck, start);
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                TestPlayers.Recorder told = TestPlayers.record(player, HeldStatePayload.TYPE);
                Hold hold = Holds.of(player);
                double width = player.getBbWidth();
                double height = player.getBbHeight();
                // A move on the axis first, standing still, as a client sends one each tick.
                Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, start, Vec3.ZERO));
                Vec3 feet = start;
                Vec3 up = new Vec3(0, 1, 0);
                double pushed = 0.0;
                boolean allTurned = true;
                for (int i = 1; i <= 12; i++) {
                    double lean = 0.05 * i;
                    Vec3 next = new Vec3(0.0, Math.cos(lean), Math.sin(lean));
                    // What the client does before it moves: its box turned to the new up and pushed clear of the deck.
                    net.minecraft.world.phys.AABB around = com.voidreclaimer.space.hold.TurnedSweep.bodyBox(up, feet, width, height).bounds()
                            .minmax(com.voidreclaimer.space.hold.TurnedSweep.bodyBox(next, feet, width, height).bounds()).inflate(0.5);
                    java.util.Optional<Vec3> push = com.voidreclaimer.space.hold.TurnedSweep.turnPush(up, next, feet, width, height,
                            Holds.parts(space, around));
                    if (push.isEmpty()) {
                        allTurned = false;
                        break;
                    }
                    feet = feet.add(push.get());
                    pushed += push.get().length();
                    up = next;
                    hold.exactUp = next;
                    Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, feet, Vec3.ZERO));
                }
                double off = hold.feet.distanceTo(feet);
                double bottom = com.voidreclaimer.space.hold.TurnedSweep.bodyBox(up, hold.feet, width, height).bounds().minY - deck.top().y;
                String facts = String.format(Locale.ROOT, "turned each time %s, pushed %.4f in all; the server's feet %.6f off the last claim, its box's "
                        + "bottom %.4f above the deck, standing %s, %d sent back", allTurned, pushed, off, bottom, hold.grounded, told.count(HeldStatePayload.class));
                VoidReclaimer.LOGGER.info("HOLD turned claims: {}", facts);
                helper.assertTrue(allTurned && pushed > 0.1, "the client's box did not turn as the test meant: " + facts);
                helper.assertTrue(off <= 1.0E-6 && told.count(HeldStatePayload.class) == 0, "the server did not take the turned claims as they came: " + facts);
                helper.assertTrue(bottom > -0.01 && bottom < 0.01 && hold.grounded, "the server's box does not stand on the deck: " + facts);
                Holds.release(player);
                TestPlayers.remove(player);
                deck.remove(space);
                helper.succeed();
            });
        });
    }

    /**
     * Moves that come bunched (a server stall): the server's own exact up is from its last tick, behind the up the client's box turned
     * to for the later moves. Each move says which up that was ({@code HeldMovePayload.sweptUp}), and the server turns to it, so every
     * claim is taken as it came and none is sent back. An up too far from the server's own is not taken: its box turns to its own.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "held_player_swept_up")
    public static void theServerTurnsItsBoxToTheUpABunchedMoveSays(GameTestHelper helper) {
        BlockPos pos = new BlockPos(326_200, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 start = deck.local(0.0, 0.0, 0.0);
                ServerPlayer player = playerAt(helper, deck, start);
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                TestPlayers.Recorder told = TestPlayers.record(player, HeldStatePayload.TYPE);
                Hold hold = Holds.of(player);
                double width = player.getBbWidth();
                double height = player.getBbHeight();
                Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, start, Vec3.ZERO));
                Vec3 feet = start;
                Vec3 up = new Vec3(0, 1, 0);
                double pushed = 0.0;
                boolean allTurned = true;
                for (int i = 1; i <= 12; i++) {
                    double lean = 0.05 * i;
                    Vec3 next = new Vec3(0.0, Math.cos(lean), Math.sin(lean));
                    net.minecraft.world.phys.AABB around = com.voidreclaimer.space.hold.TurnedSweep.bodyBox(up, feet, width, height).bounds()
                            .minmax(com.voidreclaimer.space.hold.TurnedSweep.bodyBox(next, feet, width, height).bounds()).inflate(0.5);
                    java.util.Optional<Vec3> push = com.voidreclaimer.space.hold.TurnedSweep.turnPush(up, next, feet, width, height,
                            Holds.parts(space, around));
                    if (push.isEmpty()) {
                        allTurned = false;
                        break;
                    }
                    feet = feet.add(push.get());
                    pushed += push.get().length();
                    up = next;
                    // The server ticks once for every three of the client's moves: its exact up is up to two turns behind.
                    if (i % 3 == 1) {
                        hold.exactUp = next;
                    }
                    Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, feet, Vec3.ZERO, up));
                }
                double off = hold.feet.distanceTo(feet);
                String facts = String.format(Locale.ROOT, "turned each time %s, pushed %.4f in all; the server's feet %.6f off the last claim, standing %s, "
                        + "%d sent back", allTurned, pushed, off, hold.grounded, told.count(HeldStatePayload.class));
                boolean taken = off <= 1.0E-6 && told.count(HeldStatePayload.class) == 0 && hold.grounded;
                // An up 30 degrees from the server's own: not taken.
                Vec3 far = new Vec3(0.0, Math.cos(lean(hold.exactUp) + 0.52), Math.sin(lean(hold.exactUp) + 0.52));
                Vec3 exact = hold.exactUp;
                Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, hold.feet, Vec3.ZERO, far));
                double kept = Holds.boxUp(hold).distanceTo(exact);
                facts += String.format(Locale.ROOT, "; after an up 30 degrees off, its box's up %.6f from its own exact up", kept);
                // A move still on its way from the frame the body just left (another face here): its up must not touch the new hold's box.
                Holds.release(player);
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                Hold fresh = Holds.of(player);
                Vec3 own = new Vec3(0.0, Math.cos(0.3), Math.sin(0.3));
                fresh.exactUp = own;
                Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.NORTH, fresh.feet, Vec3.ZERO,
                        new Vec3(0.0, Math.cos(0.2), Math.sin(0.2))));
                double stale = Holds.boxUp(fresh).distanceTo(own);
                facts += String.format(Locale.ROOT, "; after a move for another face, a new hold's box %.6f from its own exact up", stale);
                VoidReclaimer.LOGGER.info("HOLD swept up: {}", facts);
                Holds.release(player);
                TestPlayers.remove(player);
                deck.remove(space);
                helper.assertTrue(allTurned && pushed > 0.1, "the client's box did not turn as the test meant: " + facts);
                helper.assertTrue(taken, "the server did not take the bunched claims as they came: " + facts);
                helper.assertTrue(kept < 1.0E-9, "the server took an up far from its own: " + facts);
                helper.assertTrue(stale < 1.0E-9, "a move for another frame turned the new hold's box: " + facts);
                helper.succeed();
            });
        });
    }

    /** The angle of an up in the Y-Z plane off Y, in radians. */
    private static double lean(Vec3 up) {
        return Math.atan2(up.z, up.y);
    }

    /**
     * Plan step 2.4: on a deck that spins and drifts, a held player's walk, claimed tick by tick in the ship's coordinates, is taken
     * whole and never sent back, whatever the deck did in the world between claims; the server places it on the deck by its own pose;
     * and a claim into the deck while it moves still stops at the deck.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_moving_deck")
    public static void aHeldPlayerWalksOnAMovingDeckWithNothingSentBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(315_200, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 3, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(45)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(-1.5, 0.0, -3.5));
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                TestPlayers.Recorder told = TestPlayers.record(player, HeldStatePayload.TYPE);
                Hold hold = Holds.of(player);
                Vec3 startWorld = player.position();
                Quaterniond startTurn = new Quaterniond(deck.ship().logicalPose().orientation());
                org.joml.Vector3d deckStart = new org.joml.Vector3d(deck.ship().logicalPose().position());
                HeldDecks.setMoving(deck, 1.0, new Vec3(3.0, 0.0, 1.5));
                int ticks = 40;
                int cheatAt = 20;
                double step = 0.175;
                double[] worst = new double[3];
                int[] cheat = new int[2];
                double[] cheatAbove = {Double.NaN};
                // One tick at a time, each scheduling the next: many tasks added from inside a running one can grow vanilla's task map
                // as it is walked, which crashed the server.
                int[] tick = {0};
                Runnable[] next = new Runnable[1];
                Runnable finish = () -> {
                    double carried = player.position().distanceTo(startWorld);
                    double turned = HeldDecks.turnedSince(deck, startTurn);
                    double drifted = deck.ship().logicalPose().position().distance(deckStart);
                    String facts = String.format(Locale.ROOT, "the deck turned %.1f° and drifted %.2f blocks, and the player went %.2f blocks in the world for a %.2f-block walk; "
                            + "the feet at most %.6f off a claim; in the world at most %.4f off the deck's pose after the move and %.4f after its own tick; "
                            + "%d walking claims sent back; a claim into the moving deck left the feet %.4f above it, %d sent back; %d corrections",
                            turned, drifted, carried, ticks * step, worst[0], worst[1], worst[2], cheat[1], cheatAbove[0], cheat[0], hold.corrections);
                    VoidReclaimer.LOGGER.info("HOLD moving deck: {}", facts);
                    helper.assertTrue(turned > 45.0 && drifted > 3.0, "the deck did not move enough to test anything: " + facts);
                    helper.assertTrue(worst[0] <= 1.0E-6 && cheat[1] == 0, "a walk on the moving deck was not taken whole: " + facts);
                    helper.assertTrue(worst[1] <= 0.01 && worst[2] <= 0.01, "the server did not place the player on the deck by its pose: " + facts);
                    helper.assertTrue(Math.abs(cheatAbove[0]) <= 0.01 && cheat[0] == 1, "a claim into the moving deck was taken: " + facts);
                    Holds.release(player);
                    TestPlayers.remove(player);
                    deck.remove(space);
                    helper.succeed();
                };
                next[0] = () -> {
                    int n = ++tick[0];
                    Vec3 claim = deck.local(-1.5, 0.0, -3.5 + n * step);
                    HeldMovePayload walk = new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, claim, new Vec3(0, 0, step));
                    if (n == cheatAt) {
                        int before = told.count(HeldStatePayload.class);
                        Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, hold.feet.add(0, -0.5, 0), Vec3.ZERO));
                        cheatAbove[0] = deck.above(player);
                        cheat[0] = told.count(HeldStatePayload.class) - before;
                    }
                    int before = told.count(HeldStatePayload.class);
                    Holds.acceptMove(player, walk);
                    cheat[1] += told.count(HeldStatePayload.class) - before;
                    worst[0] = Math.max(worst[0], hold.feet.distanceTo(claim));
                    worst[1] = Math.max(worst[1], player.position().distanceTo(deck.world(hold.feet)));
                    // The player's own tick on the server, as the game runs it between moves.
                    player.doTick();
                    worst[2] = Math.max(worst[2], player.position().distanceTo(deck.world(hold.feet)));
                    // A new task each time: vanilla keys its tasks by the Runnable, so the same one again would be dropped as it finishes.
                    helper.runAfterDelay(1, n < ticks ? () -> next[0].run() : finish);
                };
                helper.runAfterDelay(1, next[0]);
            });
        });
    }

    /**
     * A held player's moving is banked: claims just under the most a tick allows, all in one tick, are taken until the bank runs dry, and
     * the bank fills again with the ticks. The speed it claims is capped too.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_bank")
    public static void aHeldPlayersMovingIsBanked(GameTestHelper helper) {
        BlockPos pos = new BlockPos(314_600, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(0.5, 0.0, 0.5));
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                Hold hold = Holds.of(player);
                double step = Holds.MOST_MOVE - 0.1;
                int taken = 0;
                for (int i = 1; i <= 6; i++) {
                    Vec3 claim = hold.feet.add(0, 0, step);
                    Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, claim, new Vec3(0, 0, 100)));
                    if (hold.feet.distanceTo(claim) <= 1.0E-6) {
                        taken++;
                    }
                }
                double speed = hold.velocity.length();
                int takenNow = taken;
                helper.runAfterDelay(2, () -> {
                    Vec3 claim = hold.feet.add(0, 0, step);
                    Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, claim, Vec3.ZERO));
                    boolean takenLater = hold.feet.distanceTo(claim) <= 1.0E-6;
                    String facts = String.format(Locale.ROOT, "%d of 6 long claims taken in one tick, one more taken two ticks later: %s; speed kept %.2f",
                            takenNow, takenLater, speed);
                    helper.assertTrue(takenNow == (int) (Holds.MOST_BANKED / step), "the bank did not run dry where it should: " + facts);
                    helper.assertTrue(takenLater, "the bank did not fill again: " + facts);
                    helper.assertTrue(speed <= Holds.MOST_MOVE + 1.0E-9, "the claimed speed was not capped: " + facts);
                    Holds.release(player);
                    TestPlayers.remove(player);
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A held player's claim with NaN or infinity in it is not taken: the body stays put, its speed stays finite, and the bank still runs dry
     * where it should (NaN passes every "longer than" check, so a spoiled bank would take every claim after it).
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_finite")
    public static void aHeldPlayersClaimThatIsNotFiniteIsRefused(GameTestHelper helper) {
        BlockPos pos = new BlockPos(314_800, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(0.5, 0.0, 0.5));
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                Hold hold = Holds.of(player);
                Vec3 before = hold.feet;
                Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, new Vec3(Double.NaN, before.y, before.z), Vec3.ZERO));
                Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, before.add(0, 0, 0.5),
                        new Vec3(0, 0, Double.POSITIVE_INFINITY)));
                String facts = "feet " + hold.feet + " (were " + before + "), speed " + hold.velocity;
                helper.assertTrue(hold.feet.equals(before), "a claim that is not finite moved the body: " + facts);
                helper.assertTrue(Double.isFinite(hold.velocity.lengthSqr()), "a claim that is not finite set the speed: " + facts);
                double step = Holds.MOST_MOVE - 0.1;
                int taken = 0;
                for (int i = 1; i <= 6; i++) {
                    Vec3 claim = hold.feet.add(0, 0, step);
                    Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, claim, Vec3.ZERO));
                    if (hold.feet.distanceTo(claim) <= 1.0E-6) {
                        taken++;
                    }
                }
                helper.assertTrue(taken == (int) (Holds.MOST_BANKED / step), taken + " of 6 long claims taken in one tick after the refused ones");
                Holds.release(player);
                TestPlayers.remove(player);
                deck.remove(space);
                helper.succeed();
            });
        });
    }

    /** A held player falling ten blocks along a wall's down, as its client claims tick by tick, is hurt on the server when it lands. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_player_fall")
    public static void aHeldPlayersFallHurtsWhenTheServerTakesItsLanding(GameTestHelper helper) {
        BlockPos pos = new BlockPos(314_200, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(90)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(0.5, 10.0, 0.5));
                TestPlayers.endSpawnProtection(player);
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                Vec3 up = new Vec3(0, 1, 0);
                Vec3 feet = deck.local(0.5, 10.0, 0.5);
                Vec3 velocity = Vec3.ZERO;
                float before = player.getHealth();
                // The client's fall: vanilla's pull and drag each tick; it lands where the deck stops it, which the server's sweep finds too.
                for (int i = 0; i < 60; i++) {
                    velocity = HeldWalk.afterMove(velocity, up, false, 0.6, HeldDecks.PULL);
                    feet = feet.add(velocity);
                    if (feet.y < deck.top().y) {
                        feet = new Vec3(feet.x, deck.top().y, feet.z);
                        velocity = Vec3.ZERO;
                    }
                    Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, feet, velocity));
                }
                String facts = String.format(Locale.ROOT, "health %.1f before, %.1f after; %.4f off the wall, standing %s", before, player.getHealth(),
                        deck.above(player), Holds.of(player).grounded);
                helper.assertTrue(Holds.of(player).grounded && Math.abs(deck.above(player)) <= 0.01, "it did not land: " + facts);
                helper.assertTrue(player.getHealth() <= before - 5.0f, "a ten-block fall at full pull did too little: " + facts);
                Holds.release(player);
                TestPlayers.remove(player);
                deck.remove(space);
                helper.succeed();
            });
        });
    }

    /**
     * A held player that comes into a ship's field already falling and lands hard wakes and pushes the deck, the way it fell, by the
     * speed it came with (the owner's answers of 2026-11-11): the deck has sat still for three seconds, so Sable has put it to sleep,
     * and after the landing it moves along its own down. Before that, on the same deck, three landings push nothing: one at a jump's
     * speed; a ten-block fall claimed all in one tick, begun at 6 blocks a second, which the pull had no time to make into a hard one; and a ten-block fall from rest inside the
     * field, since the field pulled the deck toward the body all the way down, so walking off a ledge drives no ship.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_player_landing_push")
    public static void aHardLandingWakesAndPushesTheDeckAndAJumpDoesNot(GameTestHelper helper) {
        BlockPos pos = new BlockPos(317_000, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond().rotateX(Math.toRadians(90)), (level, top) -> {});
            helper.runAfterDelay(60, () -> {
                Vec3 down = deck.ship().logicalPose().transformNormal(new Vec3(0, -1, 0));
                landOn(helper, deck, 1.0, 1, 0.0, () -> {
                    double afterJump = speedAlong(deck, down);
                    landOn(helper, deck, 10.0, 60, 0.3, () -> {
                        double afterBunch = speedAlong(deck, down);
                        landOn(helper, deck, 10.0, 1, 0.0, () -> {
                            double afterFall = speedAlong(deck, down);
                            landOn(helper, deck, 10.0, 1, 0.5, () -> {
                                double afterEntry = speedAlong(deck, down);
                                String facts = String.format(Locale.ROOT, "the deck's speed along its down: %.4f b/s after a 1-block landing, %.4f after a "
                                        + "10-block fall claimed in one tick, %.4f after a 10-block fall from rest, %.4f after one begun at 10 b/s",
                                        afterJump, afterBunch, afterFall, afterEntry);
                                // debug landing keeps the hard ones (p1116-debug-batch): the last pushed, the ones before it pushed nothing.
                                List<com.voidreclaimer.ship.ShipPush.Landing> landings = com.voidreclaimer.ship.ShipPush.landings(deck.ship());
                                List<String> lines = com.voidreclaimer.ship.ShipPush.landingLines(deck.ship(), space.getGameTime());
                                deck.remove(space);
                                // The fall from rest in the field is a hard landing too, with a zero push (it posts its event).
                                helper.assertTrue(landings.size() >= 2, "debug landing kept no landing that pushed nothing: " + landings + "; " + facts);
                                var last = landings.get(landings.size() - 1);
                                helper.assertTrue(last.pushed() > 0.0 && last.impulse() > 0.0 && last.deckChange() > 0.0 && last.fell() >= last.pushed()
                                        && last.surface().equals("minecraft:iron_block"), "debug landing does not read the hard landing's push: " + landings);
                                helper.assertTrue(landings.subList(0, landings.size() - 1).stream().allMatch(landing -> landing.pushed() == 0.0 && landing.impulse() == 0.0),
                                        "debug landing reads a push where none was: " + landings);
                                helper.assertTrue(lines.get(0).startsWith("Hard landings on ") && lines.get(1).contains(" fell at ") && lines.get(1).contains("pushed at ")
                                        && lines.stream().skip(2).allMatch(line -> line.endsWith("pushed nothing")), "debug landing's lines: " + lines);
                                helper.assertTrue(Math.abs(afterJump) < 1.0e-4, "a jump's landing pushed the deck: " + facts);
                                helper.assertTrue(Math.abs(afterBunch) < 1.0e-4, "a fall with no time to fall pushed the deck: " + facts);
                                helper.assertTrue(Math.abs(afterFall) < 1.0e-4, "a fall from rest inside the field pushed the deck: " + facts);
                                helper.assertTrue(afterEntry > 0.01, "a hard landing at the speed it came with did not push the deck: " + facts);
                                helper.succeed();
                            });
                        });
                    });
                });
            });
        });
    }

    /**
     * A held player let go and taken again on the same deck within two seconds brings in only what its first hold did (known issue L62,
     * the owner's answers of 2026-12-01): held at rest ten blocks over a sleeping deck, it falls for six ticks, to about half a block a tick,
     * is let go and is taken again at once at that speed, as across a gap between two fields; its hard landing pushes nothing. The same
     * fall begun at 10 b/s by a player with no hold before it pushes, so the test can see a push.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_player_gap")
    public static void aPlayerTakenAgainOnTheSameDeckBringsInOnlyWhatItFirstDid(GameTestHelper helper) {
        BlockPos pos = new BlockPos(345_200, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond().rotateX(Math.toRadians(90)), (level, top) -> {});
            helper.runAfterDelay(60, () -> {
                Vec3 down = deck.ship().logicalPose().transformNormal(new Vec3(0, -1, 0));
                landOn(helper, deck, 10.0, 1, 0.0, true, () -> {
                    double again = speedAlong(deck, down);
                    landOn(helper, deck, 10.0, 1, 0.5, () -> {
                        double fresh = speedAlong(deck, down);
                        deck.remove(space);
                        String facts = String.format(Locale.ROOT, "the deck's speed along its down: %.4f b/s after a 10-block fall from rest by a "
                                + "player let go and taken again after six ticks of it, %.4f after a fall begun at 10 b/s by one with no hold before it", again, fresh);
                        helper.assertTrue(Math.abs(again) < 1.0e-4, "a player taken again on the same deck pushed it with speed it did not bring in: " + facts);
                        helper.assertTrue(fresh - again > 0.01, "a fresh hold's hard landing did not push the deck, so the test shows nothing: " + facts);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * The record of what a body brought in is the server's body's own (the review of ledge-drive-hold): an entity's {@code equals} compares
     * its id, and a singleplayer host's own client player has its server player's id, so a record kept by {@code equals} was written over
     * by the client's copy letting go of its hold. Here a second cow with the first one's id stands in for that copy: held and let go at
     * rest in the world's own frame, it starts from nothing, as the copy's hold (made from the server's word) does. The first cow is held at
     * rest eight blocks over a deck, falls for eight ticks and is let go; the copy is held and let go; the first cow is then taken again at
     * the speed it fell at. Going on from its own hold it brings in nothing and its landing pushes nothing; with the copy's record in place of
     * its own, it would bring in all of its fall.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_brought_twin")
    public static void aBodysRecordIsItsOwnNotItsTwinsWithTheSameId(GameTestHelper helper) {
        BlockPos pos = new BlockPos(345_400, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(20, () -> {
                TestEventListeners.SHIP_PUSH_LOG.clear();
                var cow = net.minecraft.world.entity.EntityType.COW.create(space);
                cow.setInvulnerable(true);
                cow.addTag(TestEventListeners.LOG_SHIP_PUSH);
                HeldDecks.heldAt(space, deck, cow, deck.local(0.5, 8.0, 0.5));
                helper.runAfterDelay(8, () -> {
                    double fell = -Holds.of(cow).velocity.y;
                    Holds.release(cow);
                    var twin = net.minecraft.world.entity.EntityType.COW.create(space);
                    twin.setId(cow.getId());
                    twin.moveTo(cow.getX(), cow.getY(), cow.getZ(), 0f, 0f);
                    twin.setDeltaMovement(Vec3.ZERO);
                    Holds.holdInWorld(twin, Direction.UP, HeldDecks.PULL, new Vec3(0.0, 1.0, 0.0));
                    Holds.release(twin);
                    Holds.hold(cow, deck.ship(), Direction.UP, HeldDecks.PULL);
                    helper.runAfterDelay(60, () -> {
                        boolean landed = Holds.of(cow) != null && Holds.of(cow).grounded;
                        List<double[]> pushes = List.copyOf(TestEventListeners.SHIP_PUSH_LOG);
                        Holds.release(cow);
                        cow.discard();
                        deck.remove(space);
                        String facts = String.format(Locale.ROOT, "fell at %.3f b/t before it was let go; its landing posted %s", fell,
                                pushes.stream().map(java.util.Arrays::toString).toList());
                        helper.assertTrue(landed && fell > 0.3, "the cow did not fall and land, so the test shows nothing: " + facts);
                        helper.assertTrue(pushes.stream().allMatch(each -> each[0] < 1.0e-6),
                                "the cow went on from its twin's record and brought in the fall its first hold gave it: " + facts);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * Kept as a velocity, what a body brought in counts along the new hold's down exactly (the owner's answer of 2026-12-01, "Keep it as a
     * velocity"; the review of ledge-drive-hold): a cow held at rest a block over a deck (it brings in nothing) is let go, sent east at half
     * a block a tick, as a thrust would, and taken at once by the wall that stands on the deck's east edge, whose down is east. All of that
     * speed is its own, brought in along the wall's down, and its landing on the wall pushes. Kept as a number along the deck's down, it
     * brought in nothing and pushed nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_brought_wall")
    public static void aBodyThatThrustsOntoAWallOfTheSameShipBringsInItsThrust(GameTestHelper helper) {
        BlockPos pos = new BlockPos(345_800, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {
                for (int up = 0; up < 4; up++) {
                    for (int across = -2; across <= 2; across++) {
                        level.setBlock(top.offset(2, up, across), net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState(), 3);
                    }
                }
            });
            helper.runAfterDelay(20, () -> {
                TestEventListeners.SHIP_PUSH_LOG.clear();
                var cow = net.minecraft.world.entity.EntityType.COW.create(space);
                cow.setInvulnerable(true);
                cow.addTag(TestEventListeners.LOG_SHIP_PUSH);
                cow.setDeltaMovement(Vec3.ZERO);
                HeldDecks.heldAt(space, deck, cow, deck.local(-1.0, 1.0, 0.0));
                Holds.release(cow);
                // The deck is not turned, so east in the world is east in its frame.
                cow.setDeltaMovement(0.5, 0.0, 0.0);
                Holds.hold(cow, deck.ship(), Direction.WEST, HeldDecks.PULL);
                helper.runAfterDelay(40, () -> {
                    var hold = Holds.of(cow);
                    boolean landed = hold != null && hold.grounded && hold.up == Direction.WEST;
                    List<double[]> pushes = List.copyOf(TestEventListeners.SHIP_PUSH_LOG);
                    Holds.release(cow);
                    cow.discard();
                    deck.remove(space);
                    String facts = "its landing on the wall posted " + pushes.stream().map(java.util.Arrays::toString).toList();
                    helper.assertTrue(landed, "the cow did not land on the wall, so the test shows nothing: " + facts);
                    helper.assertTrue(pushes.stream().anyMatch(each -> each[0] > 0.3),
                            "the cow's own thrust onto the wall was not brought in: " + facts);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A body that has stood brings in nothing when taken again (the review of ledge-drive-hold): a cow comes into a deck's field at half a
     * block a tick and lands on a step four blocks high, which pushes the deck; once it stands it walks east off the step's edge, and a
     * block and a half down it is let go and taken again at once, as across a gap between two fields. What its first hold brought in ended
     * when it stood, so its second landing pushes nothing; kept, it would push by the speed it first came in with.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_brought_stood")
    public static void aBodyThatStoodBringsInNothingWhenTakenAgain(GameTestHelper helper) {
        BlockPos pos = new BlockPos(346_600, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {
                for (int x = -2; x <= 0; x++) {
                    for (int up = 0; up < STEP; up++) {
                        for (int z = -2; z <= 2; z++) {
                            level.setBlock(top.offset(x, up, z), net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState(), 3);
                        }
                    }
                }
            });
            helper.runAfterDelay(20, () -> {
                TestEventListeners.SHIP_PUSH_LOG.clear();
                var cow = net.minecraft.world.entity.EntityType.COW.create(space);
                cow.setInvulnerable(true);
                cow.addTag(TestEventListeners.LOG_SHIP_PUSH);
                cow.setDeltaMovement(deck.ship().logicalPose().transformNormal(new Vec3(0, -0.5, 0)));
                HeldDecks.heldAt(space, deck, cow, deck.local(-1.0, STEP + 4.0, 0.0));
                helper.runAfterDelay(40, () -> {
                    boolean stood = Holds.of(cow) != null && Holds.of(cow).grounded;
                    List<double[]> first = List.copyOf(TestEventListeners.SHIP_PUSH_LOG);
                    TestEventListeners.SHIP_PUSH_LOG.clear();
                    Holds.walk(cow, new Vec3(0.15, 0.0, 0.0));
                    offTheStep(helper, cow, deck, 40, () -> helper.runAfterDelay(40, () -> {
                        boolean landed = Holds.of(cow) != null && Holds.of(cow).grounded && deck.above(cow) < 0.1;
                        List<double[]> second = List.copyOf(TestEventListeners.SHIP_PUSH_LOG);
                        Holds.release(cow);
                        cow.discard();
                        deck.remove(space);
                        String facts = "its landing on the step posted " + first.stream().map(java.util.Arrays::toString).toList() + ", its landing on the deck "
                                + second.stream().map(java.util.Arrays::toString).toList() + "; stood on the step " + stood + ", landed on the deck " + landed;
                        helper.assertTrue(stood && landed && first.stream().anyMatch(each -> each[0] > 0.3),
                                "the cow did not land hard on the step and then on the deck, so the test shows nothing: " + facts);
                        helper.assertTrue(second.stream().allMatch(each -> each[0] < 1.0e-6),
                                "the cow brought in again the speed it came onto the step with, after it had stood: " + facts);
                        helper.succeed();
                    }));
                });
            });
        });
    }

    /** How high {@link #aBodyThatStoodBringsInNothingWhenTakenAgain}'s step is, in blocks. */
    private static final int STEP = 4;

    /**
     * Once {@code cow} has walked off the step and fallen a block and a half, lets it go and takes it again at once, then runs {@code then};
     * checks once a tick for {@code ticks} ticks.
     */
    private static void offTheStep(GameTestHelper helper, net.minecraft.world.entity.Entity cow, HeldDecks.Deck deck, int ticks, Runnable then) {
        Hold hold = Holds.of(cow);
        if (hold != null && !hold.grounded && deck.above(cow) < STEP - 1.5) {
            Holds.release(cow);
            Holds.hold(cow, deck.ship(), Direction.UP, HeldDecks.PULL);
            then.run();
        } else if (ticks <= 0) {
            helper.fail("the cow never walked off the step");
        } else {
            helper.runAfterDelay(1, () -> offTheStep(helper, cow, deck, ticks - 1, then));
        }
    }

    /**
     * Climbing and dropping back, over and over, drives no ship (the reviewer agent's idea of 2026-11-11, p1116-debug-batch): a held
     * player dropped from rest eight times from 2 to 9 blocks above a sleeping deck, inside its field, pushes it by nothing in all, so no
     * small push adds up into a drive. Each drop is a hard landing that wakes the deck; its speed along its own down and how far it has
     * gone that way after them all must both be next to nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "held_player_drop_loop")
    public static void climbingAndDroppingOverAndOverDrivesNoShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(342_400, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond().rotateX(Math.toRadians(90)), (level, top) -> {});
            helper.runAfterDelay(60, () -> {
                Vec3 down = deck.ship().logicalPose().transformNormal(new Vec3(0, -1, 0));
                Vec3 from = deck.world(deck.top());
                dropLoop(helper, deck, 0, () -> {
                    double speed = speedAlong(deck, down);
                    double gone = deck.world(deck.top()).subtract(from).dot(down);
                    deck.remove(space);
                    String facts = String.format(Locale.ROOT, "after eight drops from rest the deck goes %.6f b/s along its down and has gone %.6f blocks that way", speed, gone);
                    helper.assertTrue(Math.abs(speed) < 1.0e-4 && Math.abs(gone) < 1.0e-3, "climbing and dropping drove the ship: " + facts);
                    helper.succeed();
                });
            });
        });
    }

    /** Drop {@code done} of eight: from rest, 2 blocks up and one more each time. */
    private static void dropLoop(GameTestHelper helper, HeldDecks.Deck deck, int done, Runnable then) {
        if (done == 8) {
            then.run();
            return;
        }
        landOn(helper, deck, 2.0 + done, 1, 0.0, () -> dropLoop(helper, deck, done + 1, then));
    }

    /**
     * A mob that comes into a ship's field already falling and lands hard pushes the deck too, with a mass by its size (the owner's
     * answers of 2026-11-11): a cow's landing moves a sleeping deck along its own down, and a calf's, an eighth of the cow's box, far
     * less. Before that, on the same deck, three landings push nothing: an armour stand's, since only mobs and bodies have a mass here;
     * a cow's whose {@code ShipPushedEvent} a listener cancels; and a cow's ten-block fall from rest inside the field, which the
     * field's pull on the deck cancels. That last landing still posts its event, with a zero push and the speed it landed with
     * (the owner's answer of 2026-11-12).
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "held_mob_landing_push")
    public static void aMobsHardLandingPushesTheDeckByItsSize(GameTestHelper helper) {
        BlockPos pos = new BlockPos(318_800, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond().rotateX(Math.toRadians(90)), (level, top) -> {});
            helper.runAfterDelay(60, () -> {
                Vec3 down = deck.ship().logicalPose().transformNormal(new Vec3(0, -1, 0));
                double[] after = new double[5];
                var quiet = net.minecraft.world.entity.EntityType.COW.create(space);
                quiet.addTag(TestEventListeners.NO_SHIP_PUSH);
                var calf = net.minecraft.world.entity.EntityType.COW.create(space);
                calf.setBaby(true);
                var fromRest = net.minecraft.world.entity.EntityType.COW.create(space);
                fromRest.addTag(TestEventListeners.LOG_SHIP_PUSH);
                TestEventListeners.SHIP_PUSH_LOG.clear();
                mobLandsOn(helper, space, deck, net.minecraft.world.entity.EntityType.ARMOR_STAND.create(space), 0.5, () -> {
                    after[0] = speedAlong(deck, down);
                    mobLandsOn(helper, space, deck, quiet, 0.5, () -> {
                        after[1] = speedAlong(deck, down);
                        mobLandsOn(helper, space, deck, fromRest, 0.0, () -> {
                            after[2] = speedAlong(deck, down);
                            List<double[]> posted = List.copyOf(TestEventListeners.SHIP_PUSH_LOG);
                            mobLandsOn(helper, space, deck, calf, 0.5, () -> {
                                after[3] = speedAlong(deck, down);
                                // The last cow's listener throws, as a broken addon's would: its landing pushes all the same.
                                var broken = net.minecraft.world.entity.EntityType.COW.create(space);
                                broken.addTag(TestEventListeners.SHIP_PUSH_THROWS);
                                mobLandsOn(helper, space, deck, broken, 0.5, () -> {
                                    after[4] = speedAlong(deck, down);
                                    double byCalf = after[3] - after[2];
                                    double byCow = after[4] - after[3];
                                    String facts = String.format(Locale.ROOT, "the deck's speed along its down: %.4f b/s after an armour stand's 10-block "
                                            + "fall begun at 10 b/s, %.4f after a cow's with its event cancelled, %.4f after a cow's from rest, then %.4f "
                                            + "more from a calf's begun at 10 b/s and %.4f more from a cow's", after[0], after[1], after[2], byCalf, byCow);
                                    deck.remove(space);
                                    helper.assertTrue(Math.abs(after[0]) < 1.0e-4, "an armour stand's landing pushed the deck: " + facts);
                                    helper.assertTrue(Math.abs(after[1]) < 1.0e-4, "a cancelled landing pushed the deck: " + facts);
                                    helper.assertTrue(Math.abs(after[2]) < 1.0e-4, "a fall from rest inside the field pushed the deck: " + facts);
                                    helper.assertTrue(posted.size() == 1 && posted.get(0)[2] == 1.0 && posted.get(0)[0] == 0.0
                                            && posted.get(0)[1] * 20.0 >= Config.BODY_LAND_SPEED.get(), "a fall from rest should post one landing with a zero push "
                                            + "and its landing speed; posted " + posted.stream().map(java.util.Arrays::toString).toList());
                                    helper.assertTrue(byCalf > 1.0e-4, "a calf's hard landing did not push the deck: " + facts);
                                    helper.assertTrue(byCow > 0.01 && byCow > 3.0 * byCalf, "a cow did not push far harder than a calf: " + facts);
                                    helper.succeed();
                                });
                            });
                        });
                    });
                });
            });
        });
    }

    /**
     * A mob that brakes its own fall lands as slowly as it really came down (the review of 2026-11-11, {@code Hold.sweptDown}): a chicken
     * flaps, and vanilla takes four tenths off its speed down each tick it is in the air, along the world's up, which is the deck's up
     * here. Its ten-block fall begun at 10 b/s posts no hard landing, or one far slower than a cow's on the same fall, which posts one.
     * Without the cap the landing speed would be worked out from the fall's height and air time alone, as for a client's claim, and the
     * chicken would land as hard as the cow.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_mob_braking_push")
    public static void aMobThatBrakesItsFallLandsAsSlowlyAsItCame(GameTestHelper helper) {
        BlockPos pos = new BlockPos(318_800, 230, 9_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(60, () -> {
                TestEventListeners.SHIP_PUSH_LOG.clear();
                var chicken = net.minecraft.world.entity.EntityType.CHICKEN.create(space);
                chicken.addTag(TestEventListeners.LOG_SHIP_PUSH);
                mobLandsOn(helper, space, deck, chicken, 0.5, () -> {
                    List<double[]> byChicken = List.copyOf(TestEventListeners.SHIP_PUSH_LOG);
                    TestEventListeners.SHIP_PUSH_LOG.clear();
                    var cow = net.minecraft.world.entity.EntityType.COW.create(space);
                    cow.addTag(TestEventListeners.LOG_SHIP_PUSH);
                    mobLandsOn(helper, space, deck, cow, 0.5, () -> {
                        List<double[]> byCow = List.copyOf(TestEventListeners.SHIP_PUSH_LOG);
                        TestEventListeners.SHIP_PUSH_LOG.clear();
                        deck.remove(space);
                        String facts = "a chicken's 10-block fall begun at 10 b/s posted " + byChicken.stream().map(java.util.Arrays::toString).toList()
                                + ", a cow's " + byCow.stream().map(java.util.Arrays::toString).toList() + " (pushing speed, landing speed, 1 for a landing, in blocks a tick)";
                        VoidReclaimer.LOGGER.info("Braking mob: {}", facts);
                        helper.assertTrue(byCow.size() == 1 && byCow.get(0)[2] == 1.0, "the cow's hard landing posted no one landing, so the test shows nothing: " + facts);
                        double cowSpeed = byCow.get(0)[1];
                        helper.assertTrue(byChicken.isEmpty() || (byChicken.size() == 1 && byChicken.get(0)[1] < 0.5 * cowSpeed),
                                "a chicken that braked its fall landed nearly as hard as a cow that did not: " + facts);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * A shell parked in a ship's field lands hard as a mob does, and pushes the deck with its body's mass (the owner's answers of
     * 2026-11-11): a shell is a {@code BodyHost}, which lives but is no mob, so without a rule of its own in {@code ShipPush.landingMass}
     * it would weigh nothing, as an armour stand does. A Drone shell's ten-block fall begun at 10 b/s moves a sleeping deck along its own
     * down, and a cow's after it moves it on by as much as the cow's mass against the Drone's says.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_shell_landing_push")
    public static void aShellsHardLandingPushesTheDeckByItsBodysMass(GameTestHelper helper) {
        BlockPos pos = new BlockPos(319_200, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond().rotateX(Math.toRadians(90)), (level, top) -> {});
            helper.runAfterDelay(60, () -> {
                Vec3 down = deck.ship().logicalPose().transformNormal(new Vec3(0, -1, 0));
                double before = speedAlong(deck, down);
                var shell = com.voidreclaimer.link.BodyHost.spawn(space, deck.world(deck.local(0.5, 10.0, 0.5)), com.voidreclaimer.link.HostRole.SHELL,
                        Bodies.preset(BuiltinBodies.DRONE), null);
                double shellMass = Bodies.stats(shell).mass();
                mobLandsOn(helper, space, deck, shell, 0.5, () -> {
                    double afterShell = speedAlong(deck, down);
                    var cow = net.minecraft.world.entity.EntityType.COW.create(space);
                    double cowMass = com.voidreclaimer.ship.ShipPushMath.mobMass(cow.getBbWidth(), cow.getBbHeight(), Config.MOB_PUSH_MASS.get());
                    mobLandsOn(helper, space, deck, cow, 0.5, () -> {
                        double afterCow = speedAlong(deck, down);
                        double deckMass = deck.ship().getMassTracker().getMass();
                        double byShell = afterShell - before;
                        double byCow = afterCow - afterShell;
                        // The pushes' masses as ShipPush gives them: the same fall, so the same push speed, and the deck's speed goes by the mass.
                        double shellPush = com.voidreclaimer.ship.ShipPushMath.pushMass(shellMass * Config.BODY_PUSH_MASS.get(), deckMass, Config.BODY_PUSH_MOST.get());
                        double cowPush = com.voidreclaimer.ship.ShipPushMath.pushMass(cowMass * Config.BODY_PUSH_MASS.get(), deckMass, Config.BODY_PUSH_MOST.get());
                        double ratio = byCow > 0.0 ? byShell / byCow : Double.NaN;
                        String facts = String.format(Locale.ROOT, "the deck's speed along its down: %.4f b/s more after a Drone shell's 10-block fall begun at 10 b/s "
                                + "(mass %.3f, push mass %.3f), %.4f more after a cow's (mass %.3f, push mass %.3f), a ratio of %.3f where the masses say %.3f; "
                                + "the deck's mass %.1f", byShell, shellMass, shellPush, byCow, cowMass, cowPush, ratio, shellPush / cowPush, deckMass);
                        VoidReclaimer.LOGGER.info("HOLD shell landing: {}", facts);
                        deck.remove(space);
                        helper.assertTrue(shellMass > 0.0 && cowPush > 0.0, "nothing to weigh: " + facts);
                        helper.assertTrue(byShell > 1.0e-4, "a shell's hard landing did not push the deck: " + facts);
                        helper.assertTrue(byCow > 1.0e-4, "a cow's hard landing did not push the deck: " + facts);
                        helper.assertTrue(ratio > 0.5 * shellPush / cowPush && ratio < 2.0 * shellPush / cowPush,
                                "a shell did not push by its body's mass: " + facts);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * {@code body} falls ten blocks onto {@code deck} through its own ticks, already going down at {@code entry} blocks a tick as it
     * is held, and is taken away once it has landed; {@code then} runs after.
     */
    private static void mobLandsOn(GameTestHelper helper, ServerLevel space, HeldDecks.Deck deck, net.minecraft.world.entity.LivingEntity body, double entry,
            Runnable then) {
        body.setInvulnerable(true);
        body.setDeltaMovement(deck.ship().logicalPose().transformNormal(new Vec3(0, -entry, 0)));
        HeldDecks.heldAt(space, deck, body, deck.local(0.5, 10.0, 0.5));
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(Holds.of(body) != null && Holds.of(body).grounded, "the test's " + body.getType().toShortString() + " did not land");
            Holds.release(body);
            body.discard();
            helper.runAfterDelay(3, then);
        });
    }

    /**
     * A test player falls {@code height} blocks onto {@code deck} as its client would claim it, {@code aTick} claims each tick for 60
     * claims, already going down at {@code entry} blocks a tick as it is held, and is taken away; {@code then} runs three ticks later, once Sable has stepped.
     */
    private static void landOn(GameTestHelper helper, HeldDecks.Deck deck, double height, int aTick, double entry, Runnable then) {
        landOn(helper, deck, height, aTick, entry, false, then);
    }

    /**
     * {@link #landOn(GameTestHelper, HeldDecks.Deck, double, int, double, Runnable)}; with {@code heldBefore} the player falls for its first
     * {@link #FIRST_FIELD_TICKS} claims and is then let go and held again where it is, at the speed it has, as a gap between two fields of one
     * ship does.
     */
    private static void landOn(GameTestHelper helper, HeldDecks.Deck deck, double height, int aTick, double entry, boolean heldBefore, Runnable then) {
        ServerPlayer player = playerAt(helper, deck, deck.local(0.5, height, 0.5));
        TestPlayers.endSpawnProtection(player);
        player.setInvulnerable(true);
        Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
        Vec3[] fall = {deck.local(0.5, height, 0.5), new Vec3(0.0, -entry, 0.0)};
        Runnable land = () -> claims(helper, deck, player, fall, 60, aTick, () -> {
            helper.assertTrue(Holds.of(player) != null && Holds.of(player).grounded, "the test's body did not land from " + height);
            Holds.release(player);
            TestPlayers.remove(player);
            helper.runAfterDelay(3, then);
        });
        if (heldBefore) {
            claims(helper, deck, player, fall, FIRST_FIELD_TICKS, aTick, () -> {
                Holds.release(player);
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                land.run();
            });
        } else {
            land.run();
        }
    }

    /** How many claims a player taken again ({@code landOn}'s {@code heldBefore}) falls for in its first hold: about half a block a tick by then. */
    private static final int FIRST_FIELD_TICKS = 6;

    private static void claims(GameTestHelper helper, HeldDecks.Deck deck, ServerPlayer player, Vec3[] fall, int left, int aTick, Runnable then) {
        Vec3 up = new Vec3(0, 1, 0);
        for (int i = 0; i < aTick && i < left; i++) {
            fall[1] = HeldWalk.afterMove(fall[1], up, false, 0.6, HeldDecks.PULL);
            fall[0] = fall[0].add(fall[1]);
            if (fall[0].y < deck.top().y) {
                fall[0] = new Vec3(fall[0].x, deck.top().y, fall[0].z);
                fall[1] = Vec3.ZERO;
            }
            Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, fall[0], fall[1]));
        }
        if (left - aTick <= 0) {
            then.run();
        } else {
            helper.runAfterDelay(1, () -> claims(helper, deck, player, fall, left - aTick, aTick, then));
        }
    }

    /** {@code deck}'s speed along {@code way}, in blocks a second, from Sable's own handle. */
    private static double speedAlong(HeldDecks.Deck deck, Vec3 way) {
        return deck.speed().dot(way);
    }

    /**
     * Plan step 2.2: on a wall turning about its own up, a Mech's mouse turns its look about the wall's up, 180° of yaw that pass the
     * world's straight up (vanilla's pitch would stop there), and every tick its world yaw and pitch point where it looks in the frame,
     * so the look turns with the ship and vanilla's raycasts stay right; with the mouse still, the ship's turn alone carries the view.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_look")
    public static void aHeldLookTurnsAboutItsFrameAndWithItsShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(314_600, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            // The wall's up is the world's south; its +z is the world's down, so a yaw of 180 about it looks straight up in the world.
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(90)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(0.5, 0.5, 0.5));
                Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                // Looking west and level: the wall's own -x, a yaw of 90 about its up. A living thing looks the way its head turns.
                player.setYRot(90f);
                player.setYHeadRot(90f);
                player.setXRot(0f);
                HeldDecks.setMoving(deck, 0.5, Vec3.ZERO);
                Quaterniond before = new Quaterniond(deck.ship().logicalPose().orientation());
                double[] most = {0.0, 0.0};
                Vec3[] last = {null};
                boolean[] straightUp = {false};
                // 36 ticks of turning, then 20 with the mouse still, in which only the ship's turn moves the view.
                tick(helper, 0, 56, at -> {
                    if (at < 36) {
                        helper.assertTrue(Holds.turnLook(player, 5.0, 0.0), "a Mech on foot on the wall did not turn in its frame");
                    }
                    Holds.travel(player);
                    Hold hold = Holds.of(player);
                    Vec3 meant = deck.ship().logicalPose().transformNormal(FrameLook.look(Direction.UP, hold.look.yaw(), hold.look.pitch()));
                    Vec3 view = player.getViewVector(1.0f);
                    most[0] = Math.max(most[0], degreesBetween(view, meant));
                    if (last[0] != null) {
                        most[1] = Math.max(most[1], degreesBetween(view, last[0]));
                    }
                    straightUp[0] |= view.y > 0.99;
                    last[0] = view;
                }, () -> {
                    Hold hold = Holds.of(player);
                    double turned = HeldDecks.turnedSince(deck, before);
                    String facts = String.format(Locale.ROOT, "local yaw %.2f pitch %.2f, view off its look by %.3f° at most, %.2f° between ticks at most, "
                            + "the ship turned %.1f°, straight up %s", hold.look.yaw(), hold.look.pitch(), most[0], most[1], Math.min(turned, 360 - turned), straightUp[0]);
                    VoidReclaimer.LOGGER.info("HOLD look: {}", facts);
                    helper.assertTrue(Math.abs(hold.look.yaw() - 270.0f) < 1.0e-3 && hold.look.pitch() == 0.0f, "the mouse did not turn the look 180° about the wall's up: " + facts);
                    helper.assertTrue(most[0] < 0.1, "the world yaw and pitch did not point where it looks in the frame: " + facts);
                    helper.assertTrue(straightUp[0], "the look never passed the world's straight up: " + facts);
                    helper.assertTrue(most[1] < 7.0, "the view jumped: " + facts);
                    helper.assertTrue(Math.min(turned, 360 - turned) > 20.0, "the ship hardly turned, so its turn carrying the look was not tested: " + facts);
                    Holds.release(player);
                    TestPlayers.remove(player);
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * Plan steps 3.2d and 3.2e: a held Mech whose up leans off its face's axis looks about that up, so a level look lies across it, and
     * as its up swings from one lean to another the look is carried with it by the least turn, not left at the same yaw in the new basis.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_look_lean")
    public static void aLeaningLookIsLevelAcrossItsUpAndCarriedAsItTurns(GameTestHelper helper) {
        BlockPos pos = new BlockPos(331_000, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(30)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 from = new Vec3(0.6, 1.0, 0.0).normalize();
                Vec3 to = new Vec3(0.0, 1.0, 0.6).normalize();
                ServerPlayer player = playerAt(helper, deck, deck.local(0.5, 0.5, 0.5));
                Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL, from);
                Hold hold = Holds.of(player);
                hold.look = new FrameLook.Angles(0f, 0f);
                helper.assertTrue(Holds.turnLook(player, 0.0, 0.0), "a Mech on foot on the deck did not look in its frame");
                Vec3 began = FrameLook.look(FrameLook.basis(Direction.UP, from), 0f, 0f);
                double[] offLevel = {0.0};
                int swing = 40;
                tick(helper, 0, swing + 10, at -> {
                    double part = Math.min(1.0, (at + 1) / (double) swing);
                    hold.exactUp = from.scale(1.0 - part).add(to.scale(part)).normalize();
                    Holds.travel(player);
                    Vec3 worldUp = deck.ship().logicalPose().transformNormal(Holds.boxUp(hold)).normalize();
                    offLevel[0] = Math.max(offLevel[0], Math.abs(90.0 - degreesBetween(player.getViewVector(1.0f), worldUp)));
                }, () -> {
                    var pose = deck.ship().logicalPose();
                    Vec3 carried = pose.transformNormal(com.voidreclaimer.space.hold.FrameUp.carry(from, to, began));
                    Vec3 sameYaw = pose.transformNormal(FrameLook.look(FrameLook.basis(Direction.UP, to), 0f, 0f));
                    Vec3 view = player.getViewVector(1.0f);
                    String facts = String.format(Locale.ROOT, "its box's up %s (exact %s), view %.3f° from the carried look and %.3f° from the same yaw about "
                            + "the new up (those two %.2f° apart), %.3f° off level at most, local yaw %.2f pitch %.2f", Holds.boxUp(hold), hold.exactUp,
                            degreesBetween(view, carried), degreesBetween(view, sameYaw), degreesBetween(carried, sameYaw), offLevel[0], hold.look.yaw(),
                            hold.look.pitch());
                    VoidReclaimer.LOGGER.info("HOLD lean look: {}", facts);
                    Holds.release(player);
                    TestPlayers.remove(player);
                    deck.remove(space);
                    helper.assertTrue(Holds.boxUp(hold).distanceTo(to) < 1.0e-6, "its box did not turn to its new up: " + facts);
                    helper.assertTrue(degreesBetween(carried, sameYaw) > 5.0, "carrying and keeping the yaw are too alike to tell apart: " + facts);
                    helper.assertTrue(offLevel[0] < 0.1, "a level look did not stay across its leaning up: " + facts);
                    helper.assertTrue(degreesBetween(view, carried) < 1.0, "the look was not carried with its up: " + facts);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * Plan step 2.5 on a ceiling: a held Mech hangs from a deck turned upside down, its world-upright eyes deep in a second layer of the
     * deck. Its eyes are along its frame's up, so it never suffocates there, its eyes are where {@link Holds#eyes} has them, and it reaches
     * the pillar in front of it, not the layer behind its world-upright eyes. Put inside the pillar, it is in a wall.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_ceiling")
    public static void aHeldBodyOnACeilingSeesReachesAndBreathesInItsFrame(GameTestHelper helper) {
        BlockPos pos = new BlockPos(315_800, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            // A pillar three high at +2 along the deck's x, and a second layer under the deck except under the pillar, so the pillar's
            // world-upright eyes are in nothing.
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond().rotateX(Math.toRadians(180)), (level, top) -> {
                for (int y = 0; y < 3; y++) {
                    level.setBlock(top.offset(2, y, 0), net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState(), 3);
                }
                for (BlockPos at : BlockPos.betweenClosed(top.offset(-2, -2, -2), top.offset(1, -2, 2))) {
                    level.setBlock(at, net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState(), 3);
                }
            });
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(-1.0, 0.0, 0.0));
                Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                Hold hold = Holds.of(player);
                // Looking level along the deck's +x, at the pillar: a yaw of 270 about its up.
                hold.look = new FrameLook.Angles(270f, 0f);
                helper.assertTrue(Holds.turnLook(player, 0.0, 0.0), "a Mech on foot on the ceiling did not look in its frame");
                float health = player.getHealth();
                int[] inWall = {0};
                double[] eyesOff = {0.0};
                tick(helper, 0, 80, at -> {
                    player.doTick();
                    if (player.isInWall()) {
                        inWall[0]++;
                    }
                    eyesOff[0] = Math.max(eyesOff[0], player.getEyePosition().distanceTo(Holds.eyes(player)));
                    eyesOff[0] = Math.max(eyesOff[0], player.getEyePosition(1.0f).distanceTo(Holds.eyes(player)));
                }, () -> {
                    Vec3 eyes = deck.ship().logicalPose().transformPositionInverse(Holds.eyes(player));
                    net.minecraft.world.phys.HitResult hit = player.pick(5.0, 1.0f, false);
                    // Sable hands a hit on a ship back in the ship's plot coordinates; one far from the eyes in the world is read as one.
                    Vec3 hitLocal = hit.getLocation().distanceTo(Holds.eyes(player)) <= 10.0 ? deck.ship().logicalPose().transformPositionInverse(hit.getLocation())
                            : hit.getLocation();
                    double reach = hitLocal.distanceTo(eyes);
                    // In the pillar: its eyes in its upper blocks.
                    hold.feet = deck.local(2.0, 0.0, 0.0);
                    Vec3 inPillar = deck.world(hold.feet);
                    player.setPos(inPillar.x, inPillar.y, inPillar.z);
                    boolean wallInPillar = player.isInWall();
                    String facts = String.format(Locale.ROOT, "in a wall %d ticks of 80, health %.1f of %.1f, eyes %.6f off at most; the look hit %s %.3f from the eyes "
                            + "(at %.3f %.3f %.3f on the deck); in the pillar in a wall %s",
                            inWall[0], player.getHealth(), health, eyesOff[0], hit.getType(), reach, hitLocal.x - deck.top().x, hitLocal.y - deck.top().y,
                            hitLocal.z - deck.top().z, wallInPillar);
                    VoidReclaimer.LOGGER.info("HOLD ceiling: {}", facts);
                    helper.assertTrue(inWall[0] == 0 && player.getHealth() >= health, "it suffocated on the ceiling: " + facts);
                    helper.assertTrue(eyesOff[0] <= 1.0E-6, "its eyes are not along its frame's up: " + facts);
                    // The pillar's face is at +1.5 on the deck, 2.5 from eyes at -1.0, and the look meets it at the eyes' height.
                    double eyeHeight = player.getEyeHeight();
                    helper.assertTrue(hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK && Math.abs(reach - 2.5) <= 0.01
                            && Math.abs(hitLocal.y - deck.top().y - eyeHeight) <= 0.01,
                            "it did not reach the pillar in front of it: " + facts);
                    helper.assertTrue(wallInPillar, "inside the pillar it is not in a wall: " + facts);
                    Holds.release(player);
                    TestPlayers.remove(player);
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * Plan step 2.5 on a wall: a held body's box stands along its frame's up, its height along the wall's up and its width across, from
     * its feet; let go, it is world-upright again.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_box")
    public static void aHeldBodysBoxStandsAlongItsFrame(GameTestHelper helper) {
        BlockPos pos = new BlockPos(316_000, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond().rotateX(Math.toRadians(90)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(0.0, 0.0, 0.0));
                Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                player.doTick();
                // Its frame places it every tick in play, which sets its box; nothing here does, and a Mech's size is the one a player starts at.
                player.setPos(player.position());
                double width = player.getBbWidth();
                double height = player.getBbHeight();
                Vec3 up = deck.ship().logicalPose().transformNormal(new Vec3(0, 1, 0)).normalize();
                net.minecraft.world.phys.AABB held = player.getBoundingBox();
                Vec3 middle = player.position().add(up.scale(height / 2.0));
                Vec3 heldSize = new Vec3(held.getXsize(), held.getYsize(), held.getZsize());
                Vec3 wantSize = new Vec3(Math.abs(up.x), Math.abs(up.y), Math.abs(up.z)).scale(height - width).add(width, width, width);
                Holds.release(player);
                net.minecraft.world.phys.AABB free = player.getBoundingBox();
                String facts = String.format(Locale.ROOT, "up %.3f %.3f %.3f; held box %.3f x %.3f x %.3f (wanted %.3f x %.3f x %.3f), its middle %.4f off; "
                        + "let go %.3f x %.3f x %.3f", up.x, up.y, up.z, heldSize.x, heldSize.y, heldSize.z, wantSize.x, wantSize.y, wantSize.z,
                        held.getCenter().distanceTo(middle), free.getXsize(), free.getYsize(), free.getZsize());
                VoidReclaimer.LOGGER.info("HOLD box: {}", facts);
                helper.assertTrue(heldSize.distanceTo(wantSize) <= 1.0E-3 && held.getCenter().distanceTo(middle) <= 1.0E-3,
                        "the held box does not stand along the wall's up: " + facts);
                helper.assertTrue(Math.abs(free.getYsize() - height) <= 1.0E-6 && Math.abs(free.getXsize() - width) <= 1.0E-6,
                        "let go, the box is not world-upright: " + facts);
                TestPlayers.remove(player);
                deck.remove(space);
                helper.succeed();
            });
        });
    }

    /**
     * The angle between two directions in degrees, by atan2, which stays exact for small angles: vanilla's view vector comes from a sine
     * table and is a little short of unit length, which an acos of the dot product would read as a few tenths of a degree.
     */
    private static double degreesBetween(Vec3 a, Vec3 b) {
        return Math.toDegrees(Math.atan2(a.cross(b).length(), a.dot(b)));
    }

    /**
     * Held bodies teleported go where they were sent, out of their frame, rather than being put back on the deck: a player by {@code /tp},
     * a player by {@code teleportTo} as a tether's recall and a link do it, and a pig.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_teleport")
    public static void aTeleportTakesAHeldBodyOutOfItsFrame(GameTestHelper helper) {
        BlockPos pos = new BlockPos(314_400, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(90)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                ServerPlayer commanded = playerAt(helper, deck, deck.local(0.5, 0.0, 0.5));
                ServerPlayer recalled = playerAt(helper, deck, deck.local(-1.5, 0.0, 0.5));
                var pig = HeldDecks.heldAt(space, deck, net.minecraft.world.entity.EntityType.PIG.create(space), deck.local(2.5, 0.0, 0.5));
                Holds.hold(commanded, deck.ship(), Direction.UP, HeldDecks.PULL);
                Holds.hold(recalled, deck.ship(), Direction.UP, HeldDecks.PULL);
                Vec3 to = Vec3.atBottomCenterOf(pos).add(0, 0, -6);
                Vec3 toRecalled = to.add(2, 0, 0);
                Vec3 toPig = to.add(4, 0, 0);
                var server = space.getServer();
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                        String.format(Locale.ROOT, "execute in void_reclaimer:deep_space run tp %s %.2f %.2f %.2f", commanded.getStringUUID(), to.x, to.y, to.z));
                recalled.teleportTo(space, toRecalled.x, toRecalled.y, toRecalled.z, 0f, 0f);
                pig.teleportTo(toPig.x, toPig.y, toPig.z);
                helper.runAfterDelay(2, () -> {
                    String facts = String.format(Locale.ROOT, "by /tp at %s (held %s), by teleportTo at %s (held %s), the pig at %s (held %s)",
                            commanded.position(), Holds.isHeld(commanded), recalled.position(), Holds.isHeld(recalled), pig.position(), Holds.isHeld(pig));
                    helper.assertTrue(!Holds.isHeld(commanded) && commanded.position().distanceTo(to) <= 0.01, "/tp did not take: " + facts);
                    helper.assertTrue(!Holds.isHeld(recalled) && recalled.position().distanceTo(toRecalled) <= 0.01, "teleportTo did not take: " + facts);
                    helper.assertTrue(!Holds.isHeld(pig) && pig.position().distanceTo(toPig) <= 0.01, "the pig's teleport did not take: " + facts);
                    TestPlayers.remove(commanded);
                    TestPlayers.remove(recalled);
                    pig.discard();
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * The server marks the word that starts a hold it placed itself (n1201f-held-server-bit), and no other: on a level deck in a field,
     * six Mechs come down from twenty blocks over it, out of the field, onto six spots on it. One is put there as its own flight puts it
     * (no word to its client of where it is), one teleported there and taken by the rule a tick later (as a body woken on a level deck is),
     * one pulled back there (vanilla's answer to a move it refuses), one stood there as a wake stands it ({@code Holds.standOn}), one
     * teleported on the spot over the deck {@code ServerPlaced.TICKS} + 1 ticks before it is put there as the first is, and one held there
     * again from its save (its saved hold resumed, which places it). Only the words of the second, third, fourth and sixth to their own
     * clients are marked; each is held.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_placed")
    public static void theServerMarksTheHoldWordOfABodyItPlaced(GameTestHelper helper) {
        BlockPos pos = new BlockPos(349_400, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(-3, 0, -3), 8));
            String[] ways = {"put there by its flight", "teleported there", "pulled back there", "stood there by a wake", "teleported long before",
                    "held again from its save"};
            boolean[] marked = {false, true, true, true, false, true};
            ServerPlayer[] players = new ServerPlayer[ways.length];
            Vec3[] spots = new Vec3[ways.length];
            @SuppressWarnings("unchecked")
            TestPlayers.Recorder[] told = new TestPlayers.Recorder[ways.length];
            helper.startSequence()
                    .thenIdle(5)
                    .thenExecute(() -> {
                        for (int i = 0; i < ways.length; i++) {
                            spots[i] = deck.world(deck.local(i - 1.5, 0.0, 1.5));
                            players[i] = playerAt(helper, deck, deck.local(i - 1.5, 20.0, 1.5));
                            Bodies.store(players[i], Bodies.preset(BuiltinBodies.MECH, true));
                        }
                    })
                    // Past the window of the teleport that made each test player.
                    .thenIdle(Holds.SERVER_PLACED_TICKS + 3)
                    .thenExecute(() -> {
                        Vec3 over = players[4].position();
                        players[4].teleportTo(over.x, over.y, over.z);
                    })
                    .thenIdle(Holds.SERVER_PLACED_TICKS + 1)
                    .thenExecute(() -> {
                        for (int i = 0; i < ways.length; i++) {
                            helper.assertTrue(!Holds.isHeld(players[i]), "the Mech " + ways[i] + " was held over the deck, out of the field");
                            told[i] = TestPlayers.record(players[i], HeldStatePayload.TYPE);
                        }
                        players[0].setPos(spots[0]);
                        Holds.decide(players[0]);
                        players[1].teleportTo(spots[1].x, spots[1].y, spots[1].z);
                        players[2].connection.teleport(spots[2].x, spots[2].y, spots[2].z, players[2].getYRot(), players[2].getXRot());
                        Holds.decide(players[2]);
                        players[3].setPos(spots[3]);
                        Holds.standOn(players[3], deck.ship(), Direction.UP);
                        players[4].setPos(spots[4]);
                        Holds.decide(players[4]);
                        players[5].setData(ModAttachments.SAVED_HOLD, new com.voidreclaimer.space.hold.SavedHold(deck.ship().getUniqueId(), Direction.UP,
                                HeldDecks.PULL, deck.local(5 - 1.5, 0.0, 1.5), Vec3.ZERO, true, false, 0.0, false));
                        Holds.decide(players[5]);
                    })
                    .thenIdle(1)
                    .thenExecute(() -> Holds.decide(players[1]))
                    .thenExecute(() -> {
                        try {
                            StringBuilder facts = new StringBuilder();
                            for (int i = 0; i < ways.length; i++) {
                                int id = players[i].getId();
                                List<HeldStatePayload> words = told[i].all(HeldStatePayload.class).stream()
                                        .filter(word -> word.entity() == id && word.held() && !word.markOnly()).toList();
                                facts.append(String.format(Locale.ROOT, "%n  %s: held %s, %d hold words, marked %s", ways[i], Holds.isHeld(players[i]),
                                        words.size(), words.stream().map(HeldStatePayload::placed).toList()));
                            }
                            VoidReclaimer.LOGGER.info("HOLD placed by the server: {}", facts);
                            for (int i = 0; i < ways.length; i++) {
                                int id = players[i].getId();
                                List<HeldStatePayload> words = told[i].all(HeldStatePayload.class).stream()
                                        .filter(word -> word.entity() == id && word.held() && !word.markOnly()).toList();
                                helper.assertTrue(Holds.isHeld(players[i]) && !words.isEmpty(), "the Mech " + ways[i] + " was not held: " + facts);
                                boolean want = marked[i];
                                helper.assertTrue(words.stream().allMatch(word -> word.placed() == want),
                                        "the Mech " + ways[i] + "'s hold word was " + (want ? "not " : "") + "marked as the server's placing: " + facts);
                            }
                            helper.succeed();
                        } finally {
                            for (ServerPlayer player : players) {
                                if (player != null) {
                                    TestPlayers.stopRecording(player);
                                    Holds.release(player);
                                    TestPlayers.remove(player);
                                }
                            }
                            deck.remove(space);
                        }
                    });
        });
    }

    /**
     * A respawned player is marked as placed by the server in the tick of its respawn (n1201f-held-server-bit): vanilla tells the client its
     * new place while the connection still names the body that died, so the mark of that packet goes on the old body, and
     * {@code Holds.onRespawn} marks the new one. Before the death, past the window of the teleport that made it, it is not marked.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "held_placed")
    public static void aRespawnedPlayerIsPlacedByTheServer(GameTestHelper helper) {
        BlockPos pos = new BlockPos(349_600, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            ServerPlayer[] respawned = new ServerPlayer[1];
            helper.startSequence()
                    .thenIdle(Holds.SERVER_PLACED_TICKS + 3)
                    .thenExecute(() -> {
                        try {
                            helper.assertTrue(!Holds.placedByServer(player), "a player left alone past the window is still marked as placed by the server");
                            TestPlayers.endSpawnProtection(player);
                            player.hurt(space.damageSources().genericKill(), Float.MAX_VALUE);
                            helper.assertTrue(player.isDeadOrDying(), "the body did not die");
                            respawned[0] = player.server.getPlayerList().respawn(player, false, net.minecraft.world.entity.Entity.RemovalReason.KILLED);
                            helper.assertTrue(respawned[0] != player, "the respawn kept the same body");
                            helper.assertTrue(Holds.placedByServer(respawned[0]), "the respawned body is not marked as placed by the server");
                            helper.succeed();
                        } finally {
                            TestPlayers.remove(respawned[0] != null ? respawned[0] : player);
                        }
                    });
        });
    }

    /**
     * {@code debug held} says what a hold brought in and whether the server placed it (n1201d-debug-held-brought,
     * n1201g-held-placed-readout). A pig coming down at 0.3 blocks a tick is held over a deck: its hold brought that in, all of it down,
     * and is one of its own; let go and held again three ticks later on the same deck, the new hold went on from the first, as many ticks
     * after it ended as the test waited, and that the server's mark is not one a pig takes. Of two Mechs come onto the deck, the one
     * teleported there and taken a tick later says the server placed it, by its move a tick before, and the one put there as its flight
     * puts it says it did not, its last move by the server the teleport that made it.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "held_placed")
    public static void debugHeldSaysWhatAHoldBroughtAndWhetherTheServerPlacedIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(349_800, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(-3, 0, -3), 8));
            ServerPlayer[] players = new ServerPlayer[2];
            Vec3[] spots = new Vec3[2];
            net.minecraft.world.entity.Entity[] pig = new net.minecraft.world.entity.Entity[1];
            long[] letGo = new long[1];
            Vec3[] over = new Vec3[1];
            Vec3[] away = new Vec3[1];
            String[] lines = new String[5];
            helper.startSequence()
                    .thenIdle(5)
                    .thenExecute(() -> {
                        for (int i = 0; i < players.length; i++) {
                            spots[i] = deck.world(deck.local(i - 1.5, 0.0, 1.5));
                            players[i] = playerAt(helper, deck, deck.local(i - 1.5, 20.0, 1.5));
                            Bodies.store(players[i], Bodies.preset(BuiltinBodies.MECH, true));
                        }
                        // Kept out of the field until the test holds it, so the hold rule never takes it on a tick of its own.
                        pig[0] = net.minecraft.world.entity.EntityType.PIG.create(space);
                        over[0] = deck.world(deck.local(1.5, 2.0, -1.5));
                        away[0] = deck.world(deck.local(1.5, 20.0, -1.5));
                        pig[0].moveTo(away[0].x, away[0].y, away[0].z);
                        space.addFreshEntity(pig[0]);
                    })
                    // Past the window of the teleport that made each test player.
                    .thenIdle(Holds.SERVER_PLACED_TICKS + 3)
                    .thenExecute(() -> {
                        pig[0].setPos(over[0]);
                        pig[0].setDeltaMovement(0.0, -0.3, 0.0);
                        Holds.hold(pig[0], deck.ship(), Direction.UP, HeldDecks.PULL);
                        lines[0] = heldLine(pig[0], "  brought in");
                        Holds.release(pig[0]);
                        letGo[0] = space.getGameTime();
                        pig[0].setPos(away[0]);
                        pig[0].setDeltaMovement(Vec3.ZERO);
                        players[0].setPos(spots[0]);
                        Holds.decide(players[0]);
                        players[1].teleportTo(spots[1].x, spots[1].y, spots[1].z);
                    })
                    .thenIdle(1)
                    .thenExecute(() -> Holds.decide(players[1]))
                    .thenIdle(2)
                    .thenExecute(() -> {
                        try {
                            helper.assertTrue(!Holds.isHeld(pig[0]), "the pig was held out of the field");
                            pig[0].setPos(over[0]);
                            Holds.hold(pig[0], deck.ship(), Direction.UP, HeldDecks.PULL);
                            long after = space.getGameTime() - letGo[0];
                            lines[1] = heldLine(pig[0], "  brought in");
                            lines[2] = heldLine(players[0], "  placed by the server");
                            lines[3] = heldLine(players[1], "  placed by the server");
                            lines[4] = heldLine(pig[0], "  placed by the server");
                            String facts = String.join(" | ", lines);
                            VoidReclaimer.LOGGER.info("debug held, brought and placed: {}", facts);
                            helper.assertTrue(lines[0] != null && lines[0].contains("0.3000 b/t of it down its frame") && lines[0].contains("a hold of its own"),
                                    "the pig's first hold does not say it brought 0.3 b/t down, of its own: " + facts);
                            String name = deck.ship().getName() != null ? deck.ship().getName() : deck.ship().getUniqueId().toString();
                            helper.assertTrue(lines[1] != null && lines[1].contains(String.format(Locale.ROOT, "went on from its hold on %s, %d %s after that one ended",
                                    name, after, after == 1L ? "tick" : "ticks")), "the pig held again does not say it went on from its first hold, "
                                    + after + " ticks after: " + facts);
                            helper.assertTrue(Holds.isHeld(players[0]) && Holds.isHeld(players[1]), "a Mech was not held: " + facts);
                            // Its last move by the server is the teleport that made it, the test's idle after that before it began.
                            int sinceMade = Holds.SERVER_PLACED_TICKS + 3;
                            helper.assertTrue(lines[2] != null && lines[2].startsWith("  placed by the server: no, it began at server tick ")
                                    && lines[2].contains(String.format(Locale.ROOT, ", %d ticks before it began", sinceMade)),
                                    "the Mech put there by its flight does not say the server did not place it, its last move " + sinceMade
                                    + " ticks before: " + facts);
                            // Teleported on one tick and taken on the next.
                            helper.assertTrue(lines[3] != null && lines[3].startsWith("  placed by the server: yes, its word went out marked placed")
                                    && lines[3].contains("; the server's last own move of it at tick ") && lines[3].endsWith(", 1 tick before it began"),
                                    "the teleported Mech does not say the server placed it, by its move a tick before: " + facts);
                            helper.assertTrue(com.voidreclaimer.space.hold.HoldReadout.NOT_MARKED.equals(lines[4]),
                                    "the pig, no player, does not say its hold is not marked: " + facts);
                            helper.succeed();
                        } finally {
                            for (ServerPlayer player : players) {
                                if (player != null) {
                                    Holds.release(player);
                                    TestPlayers.remove(player);
                                }
                            }
                            Holds.release(pig[0]);
                            pig[0].discard();
                            deck.remove(space);
                        }
                    });
        });
    }

    /** The first line of {@code debug held} for {@code entity} that begins {@code start}, or null. */
    private static String heldLine(net.minecraft.world.entity.Entity entity, String start) {
        return com.voidreclaimer.space.hold.HoldReadout.lines(entity).stream().filter(line -> line.startsWith(start)).findFirst().orElse(null);
    }

    /**
     * A held player sneaking on a wall stops at its edge as vanilla's does, with its box still over the wall (plan step 2.8), and not
     * sneaking walks off it.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_edges")
    public static void aSneakingHeldPlayerStopsAtTheEdgeOfAWall(GameTestHelper helper) {
        BlockPos pos = new BlockPos(318_000, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            // Five blocks square: the wall's top runs from -2.5 to 2.5 across, and its up is the world's south.
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond().rotateX(Math.toRadians(90)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(0.0, 0.0, 0.5));
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                // Looking south-east and level walks the wall's own +x, as in the walking test above.
                player.setYRot(-60f);
                player.setYHeadRot(-60f);
                player.setXRot(0f);
                double[] stopped = new double[2];
                tick(helper, 0, 120, at -> {
                    // A sneak's walk is vanilla's 0.3 of a walk.
                    player.setShiftKeyDown(at < 80);
                    player.zza = at < 80 ? 0.98f * 0.3f : 0.98f;
                    if (at == 79) {
                        stopped[0] = Holds.of(player).feet.x - deck.top().x;
                        stopped[1] = deck.above(player);
                    }
                    Holds.travel(player);
                }, () -> {
                    Hold hold = Holds.of(player);
                    double offAfter = hold == null ? Double.NaN : deck.above(player);
                    String facts = String.format(Locale.ROOT, "sneaking stopped at %.4f across, %.4f off the wall; walking on, %.3f off it, held %s",
                            stopped[0], stopped[1], offAfter, hold != null);
                    VoidReclaimer.LOGGER.info("HOLD edge: {}", facts);
                    // The box is 0.6 wide: its back edge stays short of the wall's edge, within one sneaking step of it.
                    helper.assertTrue(stopped[0] - 0.3 < 2.5 && stopped[0] > 2.6, "it did not stop at the edge: " + facts);
                    helper.assertTrue(Math.abs(stopped[1]) <= 0.01, "it did not stay on the wall: " + facts);
                    helper.assertTrue(hold == null || offAfter < -0.5, "it did not walk off once it stopped sneaking: " + facts);
                    Holds.release(player);
                    TestPlayers.remove(player);
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * The same edge with a block of the world beside it: level with the deck past its edge, 0.2 from the player's side and under nothing on
     * its way. A sneaking player held on the deck still stops at the edge, and walks off it once it stops sneaking. The stop was off
     * wherever the world's blocks were near (known issue {@code ship-meets-walker}).
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_edges")
    public static void aSneakingHeldPlayerStopsAtTheDecksEdgeWithAWorldBlockBesideIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_619_000, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            // Five blocks square, not turned: its top runs from -2.5 to 2.5 across.
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {});
            // After the deck is assembled, so it is the world's.
            BlockPos beside = pos.offset(3, 0, 1);
            space.setBlock(beside, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(0.0, 0.0, 0.0));
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                sneakToAnEdge(helper, player, deck.top(), () -> {
                    TestPlayers.remove(player);
                    space.setBlock(beside, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                    deck.remove(space);
                });
            });
        });
    }

    /**
     * Where the world's floor lies flush against the deck's edge there is no edge: a player held on the deck sneaks over onto it, and is not
     * held still once the deck is behind it.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_edges")
    public static void aSneakingHeldPlayerWalksOffTheDeckOntoTheWorldsFloor(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_622_000, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {});
            Iterable<BlockPos> floor = BlockPos.betweenClosed(pos.offset(3, 0, -1), pos.offset(6, 0, 1));
            floor.forEach(at -> space.setBlock(at, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3));
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(0.0, 0.0, 0.0));
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                player.setYRot(-90f);
                player.setYHeadRot(-90f);
                player.setXRot(0f);
                tick(helper, 0, 70, at -> {
                    player.setShiftKeyDown(true);
                    player.zza = 0.98f * 0.3f;
                    Holds.travel(player);
                }, () -> {
                    Hold hold = Holds.of(player);
                    Vec3 now = hold == null ? null : hold.feet.subtract(deck.top());
                    String facts = "sneaking it came to " + now + " from the deck's middle, standing " + (hold != null && hold.grounded);
                    VoidReclaimer.LOGGER.info("HOLD sneak onto the world's floor: {}", facts);
                    Holds.release(player);
                    TestPlayers.remove(player);
                    floor.forEach(at -> space.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3));
                    deck.remove(space);
                    // Past 2.8 nothing of its 0.6 wide box is over the deck.
                    helper.assertTrue(now != null && now.x > 3.2 && Math.abs(now.y) <= 0.01, "it did not walk over onto the world's floor: " + facts);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * Walks {@code player}, held with up its frame's {@code UP} on the middle of a floor five blocks square whose top's middle is {@code top}
     * there, along +x: 80 ticks sneaking, by when it must have stopped at the edge and still be on the floor, then 40 not, by when it must
     * have walked off. {@code tidy} runs before the checks, once the hold has been read and let go.
     */
    static void sneakToAnEdge(GameTestHelper helper, ServerPlayer player, Vec3 top, Runnable tidy) {
        player.setYRot(-90f);
        player.setYHeadRot(-90f);
        player.setXRot(0f);
        Vec3[] stopped = {null};
        tick(helper, 0, 120, at -> {
            // A sneak's walk is vanilla's 0.3 of a walk.
            player.setShiftKeyDown(at < 80);
            player.zza = at < 80 ? 0.98f * 0.3f : 0.98f;
            if (at == 79 && Holds.of(player) != null) {
                stopped[0] = Holds.of(player).feet.subtract(top);
            }
            Holds.travel(player);
        }, () -> {
            Hold hold = Holds.of(player);
            Vec3 after = hold == null ? null : hold.feet.subtract(top);
            String facts = "sneaking it came to " + stopped[0] + " from the floor's middle, and walking on to " + after;
            VoidReclaimer.LOGGER.info("HOLD edge beside the other frame's block: {}", facts);
            Holds.release(player);
            tidy.run();
            // The box is 0.6 wide: its back edge stays short of the floor's edge, within one sneaking step of it.
            helper.assertTrue(stopped[0] != null && stopped[0].x - 0.3 < 2.5 && stopped[0].x > 2.6, "it did not stop at the edge: " + facts);
            helper.assertTrue(Math.abs(stopped[0].y) <= 0.01 && Math.abs(stopped[0].z) <= 0.05, "it did not stay on the floor, on its lane: " + facts);
            helper.assertTrue(after != null && after.y < -0.5, "it did not walk off once it stopped sneaking: " + facts);
            helper.succeed();
        });
    }

    /**
     * A held player on a wall climbs a ladder standing on it at vanilla's pace while it pushes into it, holds on sneaking, and slides down
     * no faster than vanilla's cap (plan step 2.8). Vanilla's own check looks for the ladder at the world block where the body is drawn,
     * which on a turned ship never has one.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_edges")
    public static void aHeldPlayerClimbsALadderInItsFrame(GameTestHelper helper) {
        BlockPos pos = new BlockPos(318_200, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond().rotateX(Math.toRadians(90)), (level, top) -> {
                // A pillar six high just +x of the middle, and a ladder up its -x face.
                for (int k = 0; k < 6; k++) {
                    level.setBlock(top.offset(1, k, 0), net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState(), 3);
                    level.setBlock(top.above(k), net.minecraft.world.level.block.Blocks.LADDER.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.LadderBlock.FACING, Direction.WEST), 3);
                }
            });
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(0.0, 0.0, 0.0));
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                // Looking south-east and level walks the wall's own +x, into the pillar.
                player.setYRot(-60f);
                player.setYHeadRot(-60f);
                player.setXRot(0f);
                double[] above = new double[60];
                tick(helper, 0, 60, at -> {
                    player.zza = at < 15 ? 0.98f : 0f;
                    player.setShiftKeyDown(at >= 15 && at < 30);
                    Holds.travel(player);
                    above[at] = deck.above(player);
                }, () -> {
                    Hold hold = Holds.of(player);
                    double pace = (above[14] - above[4]) / 10.0;
                    double fastest = 0.0;
                    for (int i = 31; i < 60; i++) {
                        fastest = Math.max(fastest, above[i - 1] - above[i]);
                    }
                    String facts = String.format(Locale.ROOT, "climbed %.4f a tick to %.3f, held at %.4f then %.4f, slid at most %.4f a tick, at %.4f, standing %s",
                            pace, above[14], above[20], above[29], fastest, above[59], hold != null && hold.grounded);
                    VoidReclaimer.LOGGER.info("HOLD ladder: {}", facts);
                    // Vanilla's climb: 0.2 up after each move, less the pull and drag, is 0.1176 a tick.
                    helper.assertTrue(Math.abs(pace - 0.1176) <= 0.005, "not vanilla's climb: " + facts);
                    helper.assertTrue(above[20] > 1.0 && Math.abs(above[29] - above[20]) <= 1.0E-6, "it did not hold on sneaking: " + facts);
                    helper.assertTrue(fastest > 0.14 && fastest <= HeldWalk.CLIMB_CAP + 1.0E-6, "not vanilla's slide: " + facts);
                    helper.assertTrue(hold != null && hold.grounded && Math.abs(above[59]) <= 0.01, "it did not slide to the wall: " + facts);
                    Holds.release(player);
                    TestPlayers.remove(player);
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A held player climbs Hull Rungs that run up its frame, and a Grab Rail on the wall whichever way it lies, as the ladder above; rungs
     * turned a quarter and a rail on the floor carry nobody up (the owner's answers of 2026-12-24).
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_edges")
    public static void aHeldPlayerClimbsRungsAndARail(GameTestHelper helper) {
        BlockPos pos = new BlockPos(318_200, 230, 3_600);
        ServerLevel space = space(helper);
        var rungs = com.voidreclaimer.registry.ModBlocks.HULL_RUNGS.get().defaultBlockState().setValue(com.voidreclaimer.hull.FacePieceBlock.FACING, Direction.WEST);
        var rail = com.voidreclaimer.registry.ModBlocks.GRAB_RAIL.get().defaultBlockState().setValue(com.voidreclaimer.hull.FacePieceBlock.FACING, Direction.WEST);
        var across = com.voidreclaimer.hull.FacePieceBlock.ACROSS;
        var pieces = java.util.List.of(rungs, rail, rail.setValue(across, true), rungs.setValue(across, true),
                rail.setValue(com.voidreclaimer.hull.FacePieceBlock.FACING, Direction.UP));
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            // Lanes two apart, each a pillar six high just +x of the middle with its piece up the pillar's -x face.
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 5, new Quaterniond().rotateX(Math.toRadians(90)), (level, top) -> {
                for (int lane = 0; lane < pieces.size(); lane++) {
                    for (int k = 0; k < 6; k++) {
                        level.setBlock(top.offset(1, k, 2 * lane - 4), net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState(), 3);
                        level.setBlock(top.offset(0, k, 2 * lane - 4), pieces.get(lane), 3);
                    }
                }
            });
            helper.runAfterDelay(5, () -> {
                double[] climbed = new double[pieces.size()];
                java.util.List<ServerPlayer> players = new java.util.ArrayList<>();
                for (int lane = 0; lane < pieces.size(); lane++) {
                    ServerPlayer player = playerAt(helper, deck, deck.local(0.0, 0.0, 2.0 * lane - 4.0));
                    Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                    // Straight at the pillar.
                    player.setYRot(-90f);
                    player.setYHeadRot(-90f);
                    player.setXRot(0f);
                    players.add(player);
                }
                tick(helper, 0, 20, at -> {
                    for (int lane = 0; lane < players.size(); lane++) {
                        players.get(lane).zza = 0.98f;
                        Holds.travel(players.get(lane));
                        climbed[lane] = deck.above(players.get(lane));
                    }
                }, () -> {
                    players.forEach(player -> {
                        Holds.release(player);
                        TestPlayers.remove(player);
                    });
                    deck.remove(space);
                    String facts = "rungs, rail, rail across, rungs across, rail on the floor: " + java.util.Arrays.toString(climbed);
                    helper.assertTrue(climbed[0] > 1.0 && climbed[1] > 1.0 && climbed[2] > 1.0, "a held player did not climb: " + facts);
                    helper.assertTrue(climbed[3] < 0.1 && climbed[4] < 0.1, "a held player climbed what is no ladder: " + facts);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A held mob climbs a ladder in its frame as a held player does and as vanilla's mobs do (known issue L38: it stood at the ladder's
     * foot, as only a player's walk ran the climb): a pig walking into the pillar rises up the ladder on it, and stopped it slides down
     * no faster than vanilla's cap, back to the wall.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_mob_ladder")
    public static void aHeldMobClimbsALadderInItsFrame(GameTestHelper helper) {
        BlockPos pos = new BlockPos(492_000, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond().rotateX(Math.toRadians(90)), (level, top) -> {
                // A pillar six high just +x of the middle, and a ladder up its -x face, as for the player.
                for (int k = 0; k < 6; k++) {
                    level.setBlock(top.offset(1, k, 0), net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState(), 3);
                    level.setBlock(top.above(k), net.minecraft.world.level.block.Blocks.LADDER.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.LadderBlock.FACING, Direction.WEST), 3);
                }
            });
            helper.runAfterDelay(5, () -> {
                net.minecraft.world.entity.Mob pig = net.minecraft.world.entity.EntityType.PIG.create(space);
                pig.goalSelector.removeAllGoals(goal -> true);
                // Beside the ladder, not in its block as the player starts: a pig is 0.9 wide, so standing at the block's middle its box
                // would be inside the ladder's slab (the block's east 3/16) and stop at the next ladder up. It walks in as a vanilla mob does.
                HeldDecks.heldAt(space, deck, pig, deck.local(-0.6, 0.0, 0.0));
                double[] above = new double[70];
                // Its climb sounds as vanilla's does, a ladder step a block (L38): counted near the pig, in a batch of its own.
                int[] ladderSteps = {0};
                java.util.function.Consumer<net.neoforged.neoforge.event.PlayLevelSoundEvent.AtPosition> listen = event -> {
                    if (event.getLevel() == space && event.getSound() != null && event.getSound().is(net.minecraft.sounds.SoundEvents.LADDER_STEP.getLocation())
                            && event.getPosition().distanceTo(pig.position()) < 2.0) {
                        ladderSteps[0]++;
                    }
                };
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(listen);
                helper.runAfterDelay(10, () -> {
                    Holds.walk(pig, new Vec3(0.1, 0.0, 0.0));
                    tick(helper, 0, 70, at -> {
                        if (at == 25) {
                            Holds.walk(pig, Vec3.ZERO);
                        }
                        above[at] = deck.above(pig);
                    }, () -> {
                        Hold hold = Holds.of(pig);
                        double pace = (above[20] - above[10]) / 10.0;
                        double fastest = 0.0;
                        for (int i = 27; i < 70; i++) {
                            fastest = Math.max(fastest, above[i - 1] - above[i]);
                        }
                        String facts = String.format(Locale.ROOT, "climbed %.4f a tick to %.3f, then slid at most %.4f a tick, at %.4f, standing %s",
                                pace, above[24], fastest, above[69], hold != null && hold.grounded);
                        VoidReclaimer.LOGGER.info("HOLD mob ladder: {}", facts);
                        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(listen);
                        helper.assertTrue(ladderSteps[0] >= 1, "the pig climbed " + facts + " with " + ladderSteps[0] + " ladder step sounds, not one or more");
                        if (hold != null) {
                            Holds.release(pig);
                        }
                        pig.discard();
                        deck.remove(space);
                        // Vanilla's climb, 0.2 up after each move less the pull: about 0.12 a tick (a held mob has no air drag).
                        helper.assertTrue(pace > 0.09 && pace < 0.15 && above[24] > 1.5, "the pig did not climb the ladder: " + facts);
                        helper.assertTrue(fastest > 0.1 && fastest <= HeldWalk.CLIMB_CAP + 1.0E-6, "not vanilla's slide: " + facts);
                        helper.assertTrue(hold != null && hold.grounded && Math.abs(above[69]) <= 0.01, "the pig did not slide to the wall: " + facts);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * A held wall climber climbs a bare wall in its frame as vanilla's spider climbs the world's (known issue L38: {@code Holds.climbing} asked
     * only for a ladder): a spider ({@code #void_reclaimer:held_wall_climbers} by default) and a sheep (which the GameTest pack adds to the
     * tag) walking into a pillar with no ladder rise up it, and a pig beside them stays on the floor.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_wall_climb")
    public static void aHeldWallClimberClimbsABareWallInItsFrame(GameTestHelper helper) {
        BlockPos pos = new BlockPos(492_000, 230, 9_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 3, new Quaterniond().rotateX(Math.toRadians(90)), (level, top) -> {
                // A bare wall six high and seven across just +x of the middle.
                for (int k = 0; k < 6; k++) {
                    for (int across = -3; across <= 3; across++) {
                        level.setBlock(top.offset(1, k, across), net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState(), 3);
                    }
                }
            });
            helper.runAfterDelay(5, () -> {
                // Apart along the wall: a spider is 1.4 wide, a sheep and a pig 0.9.
                net.minecraft.world.entity.EntityType<?>[] kinds = {net.minecraft.world.entity.EntityType.SPIDER,
                        net.minecraft.world.entity.EntityType.SHEEP, net.minecraft.world.entity.EntityType.PIG};
                double[] along = {-2.0, 0.0, 2.0};
                net.minecraft.world.entity.Mob[] mobs = new net.minecraft.world.entity.Mob[kinds.length];
                for (int i = 0; i < kinds.length; i++) {
                    mobs[i] = (net.minecraft.world.entity.Mob) kinds[i].create(space);
                    mobs[i].goalSelector.removeAllGoals(goal -> true);
                    mobs[i].targetSelector.removeAllGoals(goal -> true);
                    // A spider is a monster: vanilla's checkDespawn discards one at once while any player is in the dimension over 128
                    // blocks off, as a test player an earlier batch left in space can be (the full CI of a36bc86cf, shuffled seed 586555849).
                    mobs[i].setPersistenceRequired();
                    HeldDecks.heldAt(space, deck, mobs[i], deck.local(-0.8, 0.0, along[i]));
                }
                double[][] above = new double[kinds.length][30];
                helper.runAfterDelay(10, () -> {
                    for (net.minecraft.world.entity.Mob mob : mobs) {
                        Holds.walk(mob, new Vec3(0.1, 0.0, 0.0));
                    }
                    tick(helper, 0, 30, at -> {
                        for (int i = 0; i < kinds.length; i++) {
                            above[i][at] = deck.above(mobs[i]);
                        }
                    }, () -> {
                        String facts = String.format(Locale.ROOT, "a tick from 10 to 20 and up at 29: spider %.4f to %.3f, sheep %.4f to %.3f, pig %.4f to %.3f",
                                (above[0][20] - above[0][10]) / 10.0, above[0][29], (above[1][20] - above[1][10]) / 10.0, above[1][29],
                                (above[2][20] - above[2][10]) / 10.0, above[2][29]);
                        VoidReclaimer.LOGGER.info("HOLD wall climb: {}", facts);
                        boolean despawned = mobs[0].isRemoved();
                        for (net.minecraft.world.entity.Mob mob : mobs) {
                            if (Holds.of(mob) != null) {
                                Holds.release(mob);
                            }
                            mob.discard();
                        }
                        deck.remove(space);
                        helper.assertTrue(!despawned, "the spider was gone before the climb ended (despawned?): " + facts);
                        // Vanilla's climb, 0.2 up after each move less the pull, as on a ladder: about 0.12 a tick.
                        helper.assertTrue(above[0][29] > 1.5, "the spider did not climb the wall: " + facts);
                        helper.assertTrue(above[1][29] > 1.5, "the sheep the GameTest pack adds to #void_reclaimer:held_wall_climbers did not climb the wall: " + facts);
                        helper.assertTrue(Math.abs(above[2][29]) < 0.1, "the pig climbed the wall: " + facts);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * A parked big body climbs no ladder in its frame, a shell's as a player's: it falls to its deck and rides. Since a held mob's move runs
     * the climb (held-mob-climbs), a parked shell with its feet in a ladder's block would have had its fall capped there and been sent up
     * the ladder pressed against anything. A skiff shell parked at a ladder reads "no climb" in {@code debug held}; the same shell held as
     * a body of one box reads that it climbs it.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "held_park_ladder")
    public static void aParkedBodyClimbsNoLadder(GameTestHelper helper) {
        BlockPos pos = new BlockPos(494_000, 230, 6_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {
                level.setBlock(top.east(), net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState(), 3);
                level.setBlock(top, net.minecraft.world.level.block.Blocks.LADDER.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.LadderBlock.FACING, Direction.WEST), 3);
            });
            helper.runAfterDelay(5, () -> {
                Vec3 at = deck.world(deck.local(0.0, 0.0, 0.0));
                var shell = com.voidreclaimer.link.BodyHost.spawn(space, at, com.voidreclaimer.link.HostRole.SHELL, TestBodies.of(helper, TestBodies.SKIFF), null);
                Hold parked = Holds.holdParked(shell, deck.ship(), Direction.UP, HeldDecks.PULL);
                boolean big = parked.big();
                String whileParked = ladderLine(shell);
                Holds.release(shell);
                // Let go, it was lifted clear: back to the ladder's block, held as a body of one box.
                shell.moveTo(at.x, at.y, at.z, 0f, 0f);
                Hold walking = Holds.hold(shell, deck.ship(), Direction.UP, HeldDecks.PULL);
                boolean small = !walking.big();
                String asOneBox = ladderLine(shell);
                VoidReclaimer.LOGGER.info("HOLD parked ladder: parked (big {}) {} / one box (small {}) {}", big, whileParked, small, asOneBox);
                Holds.release(shell);
                shell.discard();
                deck.remove(space);
                helper.assertTrue(big && whileParked != null && whileParked.endsWith(": no climb: a parked big body climbs nothing"),
                        "a parked skiff at a ladder: " + whileParked);
                helper.assertTrue(small && asOneBox != null && asOneBox.endsWith(": it climbs it"), "the skiff held as one box: " + asOneBox);
                helper.succeed();
            });
        });
    }

    /** {@code debug held}'s ladder line for {@code entity}, or null. */
    private static String ladderLine(net.minecraft.world.entity.Entity entity) {
        return com.voidreclaimer.space.hold.HoldReadout.lines(entity).stream().filter(line -> line.startsWith("  on a ladder in its frame: "))
                .findFirst().orElse(null);
    }

    /**
     * A held player's ship frame is the ship it is held on (held bodies, plan step 2.9): Sable never tracks a held body, so without this a
     * body taking off from a moving deck would lose the deck's speed. Let go, it keeps the deck and the speed of the deck where it is.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "held_take_off")
    public static void aBodyTakingOffFromAMovingDeckKeepsItsFrame(GameTestHelper helper) {
        BlockPos pos = new BlockPos(318_400, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 3, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(45)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(-1.5, 0.0, -2.5));
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                HeldDecks.setMoving(deck, 0.5, new Vec3(3.0, 0.0, 1.5));
                tick(helper, 0, 20, at -> {
                    Holds.travel(player);
                    ShipFrame.tick(player);
                }, () -> {
                    ShipFrame.tick(player);
                    Vec3 deckSpeed = ShipMotion.speedAt(space, deck.ship(), player.position());
                    Vec3 heldFrame = ShipFrame.speed(player);
                    boolean heldOnDeck = ShipFrame.ship(player) == deck.ship();
                    Holds.release(player);
                    ShipFrame.tick(player);
                    Vec3 offFrame = ShipFrame.speed(player);
                    Vec3 offDeck = ShipMotion.speedAt(space, deck.ship(), player.position());
                    String facts = String.format(Locale.ROOT, "the deck goes %.4f a tick where the player is; held, its frame is %s at %.4f off; let go, %s at %.4f off",
                            deckSpeed.length(), heldOnDeck ? "the deck" : "another", heldFrame.distanceTo(deckSpeed),
                            ShipFrame.ship(player) == deck.ship() ? "the deck" : "another", offFrame.distanceTo(offDeck));
                    VoidReclaimer.LOGGER.info("HOLD take-off: {}", facts);
                    helper.assertTrue(deckSpeed.length() > 0.05, "the deck did not move enough to test anything: " + facts);
                    helper.assertTrue(heldOnDeck && heldFrame.distanceTo(deckSpeed) <= 1.0E-6, "a held body did not fly in its deck's frame: " + facts);
                    helper.assertTrue(ShipFrame.ship(player) == deck.ship() && offFrame.distanceTo(offDeck) <= 1.0E-6, "a body let go lost its deck's frame: " + facts);
                    TestPlayers.remove(player);
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    public static void tick(GameTestHelper helper, int at, int ticks, java.util.function.IntConsumer each, Runnable done) {
        if (at >= ticks) {
            done.run();
            return;
        }
        each.accept(at);
        helper.runAfterDelay(1, () -> tick(helper, at + 1, ticks, each, done));
    }

    /**
     * The step-up off the axis, as the server sees it: a held player who steps a block high (as a Mech does), leaning toward a row of
     * blocks, comes down from a little hop beside them and climbs them in the same move ({@code TurnedSweep.sweep} with a step), and
     * claims that move whole, the climb in it. The server, which had the player in the air and so knows no face it stood on, walks the
     * claim as a step goes and takes it as it came: nothing is sent back, and it has the player standing on the blocks.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "held_claim_step")
    public static void theServerTakesAClaimThatClimbsAStepOffTheAxis(GameTestHelper helper) {
        BlockPos pos = new BlockPos(333_200, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {
                for (int x = -2; x <= 2; x++) {
                    level.setBlock(top.offset(x, 0, 2), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
                }
            });
            helper.runAfterDelay(5, () -> {
                Vec3 start = deck.local(0.0, 0.0, 0.0);
                ServerPlayer player = playerAt(helper, deck, start);
                player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.STEP_HEIGHT).setBaseValue(1.2);
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                TestPlayers.Recorder told = TestPlayers.record(player, HeldStatePayload.TYPE);
                Hold hold = Holds.of(player);
                double width = player.getBbWidth();
                double height = player.getBbHeight();
                Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, start, Vec3.ZERO));
                Vec3 feet = start;
                Vec3 up = new Vec3(0, 1, 0);
                // The box leans toward the blocks, a little at a time, as a client turns it.
                for (int i = 1; i <= 5; i++) {
                    Vec3 next = new Vec3(0.0, Math.cos(0.05 * i), Math.sin(0.05 * i));
                    net.minecraft.world.phys.AABB around = com.voidreclaimer.space.hold.TurnedSweep.bodyBox(up, feet, width, height).bounds()
                            .minmax(com.voidreclaimer.space.hold.TurnedSweep.bodyBox(next, feet, width, height).bounds()).inflate(0.5);
                    feet = feet.add(com.voidreclaimer.space.hold.TurnedSweep.turnPush(up, next, feet, width, height, Holds.parts(space, around)).orElseThrow());
                    up = next;
                    hold.exactUp = next;
                    Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, feet, Vec3.ZERO));
                }
                double worst = hold.feet.distanceTo(feet);
                Vec3 deckUp = new Vec3(0, 1, 0);
                // Up to the blocks with no step, as far as they let it.
                boolean met = false;
                for (int i = 0; i < 20 && !met; i++) {
                    Vec3 walk = new Vec3(0.0, -0.02, 0.15);
                    net.minecraft.world.phys.AABB around = com.voidreclaimer.space.hold.TurnedSweep.bodyBox(up, feet, width, height).bounds()
                            .expandTowards(walk).inflate(0.1);
                    Vec3 moved = com.voidreclaimer.space.hold.TurnedSweep.sweep(up, feet, width, height, Holds.parts(space, around), List.of(), walk).move();
                    met = moved.z < 0.01;
                    feet = feet.add(moved);
                    Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, feet, Vec3.ZERO));
                    worst = Math.max(worst, hold.feet.distanceTo(feet));
                }
                // A little hop, so the server has it in the air: it knows no face the player stands on.
                feet = feet.add(0.0, 0.2, 0.0);
                Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, feet, Vec3.ZERO));
                worst = Math.max(worst, hold.feet.distanceTo(feet));
                boolean inAir = !hold.grounded;
                // It lands and steps in the one move, as a client's sweep does: the claim is that whole move, the climb in it.
                double highest = 0.0;
                Vec3 stood = null;
                for (int i = 0; i < 5; i++) {
                    Vec3 walk = new Vec3(0.0, i == 0 ? -0.25 : -0.02, 0.15);
                    net.minecraft.world.phys.AABB around = com.voidreclaimer.space.hold.TurnedSweep.bodyBox(up, feet, width, height).bounds()
                            .expandTowards(walk).inflate(player.maxUpStep() + 0.1);
                    Vec3 moved = com.voidreclaimer.space.hold.TurnedSweep.sweep(up, feet, width, height, Holds.parts(space, around), List.of(), walk,
                            player.maxUpStep(), stood, false).move();
                    stood = deckUp;
                    highest = Math.max(highest, moved.y);
                    feet = feet.add(moved);
                    Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, feet, Vec3.ZERO));
                    worst = Math.max(worst, hold.feet.distanceTo(feet));
                }
                double bottom = com.voidreclaimer.space.hold.TurnedSweep.bodyBox(up, hold.feet, width, height).bounds().minY - deck.top().y;
                String facts = String.format(Locale.ROOT, "met the blocks %s, in the air to the server before the step %s, the client's highest move rose "
                        + "%.3f; the server's feet at most %.6f off a claim, now %s, its box's bottom %.4f above the deck, standing %s, %d sent back", met,
                        inAir, highest, worst, hold.feet.subtract(deck.top()), bottom, hold.grounded, told.count(HeldStatePayload.class));
                VoidReclaimer.LOGGER.info("HOLD step claims: {}", facts);
                helper.assertTrue(met && inAir && highest > 0.7, "the client's walk did not land and climb the step in one move as the test meant: " + facts);
                helper.assertTrue(worst <= 1.0E-6 && told.count(HeldStatePayload.class) == 0, "the server did not take the claims up the step as they came: " + facts);
                helper.assertTrue(bottom > 0.99 && bottom < 1.01 && hold.grounded, "the server's box does not stand on the blocks: " + facts);
                Holds.release(player);
                TestPlayers.remove(player);
                deck.remove(space);
                helper.succeed();
            });
        });
    }

    /**
     * A big body aboard (plan step 6.1b): a skiff parked on a tilted deck falls onto its own hit boxes, its hull, and not its one
     * small entity box; and pushed along the deck it is stopped by two posts its nacelles meet, which its entity box, its hull and its
     * nose all pass between. It never walks: keys held the whole time move it nowhere.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_big_boxes")
    public static void aParkedSkiffRestsAndStopsOnItsOwnBoxes(GameTestHelper helper) {
        BlockPos pos = new BlockPos(337_400, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 14, new Quaterniond().rotateX(Math.toRadians(20)), (level, top) -> {
                for (int x : new int[] {-5, 5}) {
                    for (int y = 0; y < 2; y++) {
                        level.setBlock(top.offset(x, y, 6), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
                    }
                }
            });
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(0.0, 2.0, 0.0));
                Bodies.store(player, TestBodies.of(helper, TestBodies.SKIFF, true));
                player.setYRot(0f);
                player.setYHeadRot(0f);
                player.setXRot(0f);
                Hold taken = Holds.holdParked(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                double[] rest = new double[2];
                double[] walked = {0.0};
                tick(helper, 0, 110, at -> {
                    Hold hold = Holds.of(player);
                    // Keys held throughout: a parked body doesn't walk.
                    player.xxa = 0.98f;
                    if (at == 40) {
                        rest[0] = lowest(player, hold) - deck.top().y;
                        rest[1] = deck.above(player);
                        walked[0] = Math.hypot(hold.feet.x - deck.top().x, hold.feet.z - deck.top().z);
                    }
                    if (at >= 40) {
                        // Shoved along the deck, toward the posts.
                        hold.velocity = new Vec3(0.0, hold.velocity.y, 0.25);
                    }
                    Holds.travel(player);
                }, () -> {
                    Hold hold = Holds.of(player);
                    // The posts' near faces are 5.5 ahead of the deck's middle; a nacelle's front is 2.1 ahead of the skiff's feet.
                    double ahead = hold.feet.z - deck.top().z;
                    String facts = String.format(Locale.ROOT,
                            "yaw %.2f, big %s; at rest its lowest box %.4f over the deck, its feet %.4f, %.4f from where it fell; then %.4f along, %.4f across, standing %s",
                            taken.yaw, taken.big(), rest[0], rest[1], walked[0], ahead, hold.feet.x - deck.top().x, hold.grounded);
                    VoidReclaimer.LOGGER.info("HOLD parked skiff: {}", facts);
                    // A real player's moves reach the server as claims, which it measures with the same boxes: four back from the posts
                    // are taken as they come, four toward them end against them, and a fifth, through them, is cut short and sent back.
                    TestPlayers.Recorder told = TestPlayers.record(player, HeldStatePayload.TYPE);
                    Vec3 from = hold.feet;
                    for (int i = 1; i <= 4; i++) {
                        Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, from.add(0, 0, -0.175 * i), Vec3.ZERO));
                    }
                    double back = hold.feet.z - from.z;
                    int backTold = told.count(HeldStatePayload.class);
                    boolean backStood = hold.grounded;
                    for (int i = 1; i <= 5; i++) {
                        Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, from.add(0, 0, -0.7 + 0.175 * i), Vec3.ZERO));
                    }
                    double again = hold.feet.z - from.z;
                    int againTold = told.count(HeldStatePayload.class) - backTold;
                    HeldStatePayload word = told.lastSent(HeldStatePayload.class);
                    String claims = String.format(Locale.ROOT, "four claims back took it %.4f, %d sent back, standing %s; five toward the posts left it %.4f from "
                            + "them, %d sent back, standing %s, the word's yaw %s", back, backTold, backStood, again, againTold, hold.grounded,
                            word == null ? "none" : word.yaw());
                    VoidReclaimer.LOGGER.info("HOLD parked skiff claims: {}", claims);
                    Holds.release(player);
                    TestPlayers.remove(player);
                    deck.remove(space);
                    helper.assertTrue(taken.big() && Math.abs(taken.yaw) <= 0.5, "not taken as a big body pointing along the deck: " + facts);
                    helper.assertTrue(Math.abs(rest[0]) <= 0.01, "its boxes do not rest on the deck: " + facts);
                    // Its hull is its lowest box, 0.23125 under its feet at scale 2.
                    helper.assertTrue(Math.abs(rest[1] - 0.4625) <= 0.01, "its feet are not where its hull leaves them: " + facts);
                    helper.assertTrue(walked[0] <= 0.01, "a parked body walked: " + facts);
                    helper.assertTrue(Math.abs(ahead - 3.4) <= 0.02, "the posts did not stop its nacelles: " + facts);
                    helper.assertTrue(hold.grounded, "it does not stand at the end: " + facts + "; " + claims);
                    helper.assertTrue(Math.abs(back + 0.7) <= 1.0E-6 && backTold == 0 && backStood, "its claims along the deck were not taken: " + claims);
                    helper.assertTrue(Math.abs(again) <= 0.01 && againTold == 1, "a claim through the posts was not cut short at them: " + claims);
                    helper.assertTrue(word != null && Math.abs(word.yaw() - taken.yaw) <= 1.0E-6, "the word sent back does not say it is parked: " + claims);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * The rule for a big body aboard (plan step 6.1b): a skiff flies in a deck's plane field while its thrusters are on; switched off
     * (X) where two posts stand in its nacelles it is not taken, as it doesn't fit; switched off where it fits whole it is parked, falls
     * onto the deck on its own boxes and rides; switched on again it is let go and flies. A body of the test pack's {@code barge}, a size
     * class with a hit box but no {@code parks_aboard}, is never taken: the pack's {@code skiff}, {@code freighter} and {@code leviathan} all park.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_big_rule")
    public static void aSwitchedOffSkiffParksWhereItFits(GameTestHelper helper) {
        BlockPos pos = new BlockPos(337_600, 230, 3_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 14, new Quaterniond().rotateX(Math.toRadians(20)), (level, top) -> {
                HeldDecks.generatorOn(level, top, new BlockPos(0, 0, -10), 24);
                for (int x : new int[] {-5, 5}) {
                    for (int y = 0; y < 2; y++) {
                        level.setBlock(top.offset(x, y, 6), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
                    }
                }
            });
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(0.0, 1.0, 0.0));
                var toggle = new com.voidreclaimer.network.ToggleFlightSettingPayload(com.voidreclaimer.network.ToggleFlightSettingPayload.Setting.THRUSTERS);
                boolean[] seen = new boolean[5];
                Bodies.store(player, TestBodies.of(helper, TestBodies.SKIFF, true));
                player.setYRot(0f);
                player.setYHeadRot(0f);
                Holds.decide(player);
                seen[0] = Holds.isHeld(player);
                com.voidreclaimer.network.ToggleFlightSettingPayload.toggle(player, toggle);
                // Among the posts: its nacelles would stand in them.
                Vec3 among = deck.world(deck.local(0.0, 1.0, 5.0));
                player.setPos(among.x, among.y, among.z);
                Holds.decide(player);
                seen[1] = Holds.isHeld(player);
                Vec3 clear = deck.world(deck.local(0.0, 1.0, 0.0));
                player.setPos(clear.x, clear.y, clear.z);
                Holds.decide(player);
                Hold taken = Holds.of(player);
                seen[2] = taken != null && taken.big() && taken.byRule;
                tick(helper, 0, 50, at -> {
                    if (Holds.isHeld(player)) {
                        Holds.decide(player);
                        Holds.travel(player);
                    }
                }, () -> {
                    try {
                        Hold hold = Holds.of(player);
                        boolean rests = hold != null && hold.big() && hold.grounded;
                        double feet = hold == null ? Double.NaN : deck.above(player);
                        com.voidreclaimer.network.ToggleFlightSettingPayload.toggle(player, toggle);
                        Holds.decide(player);
                        seen[3] = Holds.isHeld(player);
                        boolean flies = ThrusterFlight.isActive(player);
                        // A barge (the test pack's: one hit box, a size class that doesn't park), in the same field with its thrusters off,
                        // well over the posts.
                        com.voidreclaimer.api.body.Chassis barge = player.registryAccess().registryOrThrow(com.voidreclaimer.api.VoidReclaimerRegistries.CHASSIS)
                                .get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "barge"));
                        com.voidreclaimer.body.BodyData bargeBody = barge == null ? null : Bodies.basic(barge);
                        helper.assertTrue(bargeBody != null, "the test pack's barge has no basic body");
                        Bodies.store(player, bargeBody);
                        Vec3 high = deck.world(deck.local(0.0, 6.0, 0.0));
                        player.setPos(high.x, high.y, high.z);
                        com.voidreclaimer.network.ToggleFlightSettingPayload.toggle(player, toggle);
                        Holds.decide(player);
                        seen[4] = Holds.isHeld(player);
                        String facts = String.format(Locale.ROOT, "held flying %s, among the posts %s, parked where it fits %s, resting %s with its feet %.4f "
                                + "over the deck, held switched on again %s (flying %s), a barge held %s", seen[0], seen[1], seen[2], rests, feet, seen[3], flies, seen[4]);
                        VoidReclaimer.LOGGER.info("HOLD park rule: {}", facts);
                        helper.assertTrue(!seen[0], "a skiff with its thrusters on was held: " + facts);
                        helper.assertTrue(!seen[1], "a skiff that doesn't fit was held: " + facts);
                        helper.assertTrue(seen[2], "a switched-off skiff that fits was not parked: " + facts);
                        helper.assertTrue(rests && Math.abs(feet - 0.4625) <= 0.01, "it did not come to rest on its hull: " + facts);
                        helper.assertTrue(!seen[3] && flies, "switched on again it was not let go to fly: " + facts);
                        helper.assertTrue(!seen[4], "a barge, whose size class doesn't park aboard, was held: " + facts);
                        helper.succeed();
                    } finally {
                        Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                        Holds.release(player);
                        TestPlayers.remove(player);
                        deck.remove(space);
                    }
                });
            });
        });
    }

    /**
     * Held bodies 6.2, the test pack's {@code freighter}: it parks aboard by the skiff's rule. In a deck's plane field with its
     * thrusters off it is not taken where a post stands in its keel; where it fits whole it is parked and comes to rest on its own boxes,
     * its lowest one on the deck; switched on again it is let go and flies.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_big_rule_freighter")
    public static void aSwitchedOffFreighterParksWhereItFits(GameTestHelper helper) {
        BlockPos pos = new BlockPos(338_000, 230, 3_400);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            // About 18 blocks wide, 21 long and 8 tall at scale 3: a deck 41 square, and a field that holds it whole over the post too,
            // so the post alone is what keeps it from being taken there.
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 20, new Quaterniond().rotateX(Math.toRadians(20)), (level, top) -> {
                HeldDecks.generatorOn(level, top, new BlockPos(0, 0, -12), 40);
                for (int y = 0; y < 4; y++) {
                    level.setBlock(top.offset(8, y, 8), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
                }
            });
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(0.0, 1.0, 0.0));
                var toggle = new com.voidreclaimer.network.ToggleFlightSettingPayload(com.voidreclaimer.network.ToggleFlightSettingPayload.Setting.THRUSTERS);
                boolean[] seen = new boolean[4];
                Bodies.store(player, TestBodies.of(helper, TestBodies.FREIGHTER, true));
                player.setYRot(0f);
                player.setYHeadRot(0f);
                Holds.decide(player);
                seen[0] = Holds.isHeld(player);
                com.voidreclaimer.network.ToggleFlightSettingPayload.toggle(player, toggle);
                // Over the post: it would stand in its keel.
                Vec3 among = deck.world(deck.local(8.0, 1.0, 8.0));
                player.setPos(among.x, among.y, among.z);
                Holds.decide(player);
                seen[1] = Holds.isHeld(player);
                Vec3 clear = deck.world(deck.local(-6.0, 1.0, -6.0));
                player.setPos(clear.x, clear.y, clear.z);
                Holds.decide(player);
                Hold taken = Holds.of(player);
                seen[2] = taken != null && taken.big() && taken.byRule;
                tick(helper, 0, 50, at -> {
                    if (Holds.isHeld(player)) {
                        Holds.decide(player);
                        Holds.travel(player);
                    }
                }, () -> {
                    try {
                        Hold hold = Holds.of(player);
                        boolean rests = hold != null && hold.big() && hold.grounded;
                        double feet = hold == null ? Double.NaN : deck.above(player);
                        // How far its lowest box is under its feet, by its own boxes (the ventral fin's, when it has one).
                        double under = hold == null ? Double.NaN : hold.feet.y - lowest(player, hold);
                        com.voidreclaimer.network.ToggleFlightSettingPayload.toggle(player, toggle);
                        Holds.decide(player);
                        seen[3] = Holds.isHeld(player);
                        boolean flies = ThrusterFlight.isActive(player);
                        String facts = String.format(Locale.ROOT, "held flying %s, over the post %s, parked where it fits %s, resting %s with its feet "
                                + "%.4f over the deck and its lowest box %.4f under them, held switched on again %s (flying %s)", seen[0], seen[1], seen[2],
                                rests, feet, under, seen[3], flies);
                        VoidReclaimer.LOGGER.info("HOLD freighter park rule: {}", facts);
                        helper.assertTrue(!seen[0], "a freighter with its thrusters on was held: " + facts);
                        helper.assertTrue(!seen[1], "a freighter that doesn't fit was held: " + facts);
                        helper.assertTrue(seen[2], "a switched-off freighter that fits was not parked: " + facts);
                        helper.assertTrue(rests && under > 0.1 && Math.abs(feet - under) <= 0.01, "it did not come to rest on its lowest box: " + facts);
                        helper.assertTrue(!seen[3] && flies, "switched on again it was not let go to fly: " + facts);
                        helper.succeed();
                    } finally {
                        Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                        Holds.release(player);
                        TestPlayers.remove(player);
                        deck.remove(space);
                    }
                });
            });
        });
    }

    /**
     * Held bodies 6.2, the test pack's {@code leviathan}: it parks aboard by the skiff's rule. It is 32 blocks wide, 61 long and 22 tall at scale 8, and only
     * its neck reaches down to its feet, so a deck 61 blocks square holds it, with a field of radius 56 round it. With its thrusters on
     * it is not held; switched off where a post stands in its neck it is not taken; switched off where it fits whole it is parked and
     * comes to rest on its own boxes, its lowest one on the deck; switched on again it is let go and flies. The deck is not turned: a
     * turned one would swing the leviathan's far corners out of the cube {@code HeldDecks.build} clears.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_big_rule_leviathan")
    public static void aSwitchedOffLeviathanParksWhereItFits(GameTestHelper helper) {
        BlockPos pos = new BlockPos(338_000, 230, 3_800);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 30, new Quaterniond(), (level, top) -> {
                HeldDecks.generatorOn(level, top, new BlockPos(7, 0, -2), 56);
                for (int y = 0; y < 3; y++) {
                    level.setBlock(top.offset(12, y, 12), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
                }
            });
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(0.0, 1.0, 0.0));
                var toggle = new com.voidreclaimer.network.ToggleFlightSettingPayload(com.voidreclaimer.network.ToggleFlightSettingPayload.Setting.THRUSTERS);
                boolean[] seen = new boolean[4];
                Bodies.store(player, TestBodies.of(helper, TestBodies.LEVIATHAN, true));
                player.setYRot(0f);
                player.setYHeadRot(0f);
                Holds.decide(player);
                seen[0] = Holds.isHeld(player);
                com.voidreclaimer.network.ToggleFlightSettingPayload.toggle(player, toggle);
                // Over the post: it would stand in its neck.
                Vec3 among = deck.world(deck.local(12.0, 1.0, 12.0));
                player.setPos(among.x, among.y, among.z);
                Holds.decide(player);
                seen[1] = Holds.isHeld(player);
                Vec3 clear = deck.world(deck.local(0.0, 1.0, 0.0));
                player.setPos(clear.x, clear.y, clear.z);
                Holds.decide(player);
                Hold taken = Holds.of(player);
                seen[2] = taken != null && taken.big() && taken.byRule;
                // A field this wide runs the generator's buffer down in about 60 ticks: filled again, it lasts the fall.
                var generator = HeldDecks.generatorAboard(space, deck);
                if (generator != null) {
                    generator.energy().receiveEnergy(generator.energyCapacity(), false);
                }
                tick(helper, 0, 50, at -> {
                    if (Holds.isHeld(player)) {
                        Holds.decide(player);
                        Holds.travel(player);
                    }
                }, () -> {
                    try {
                        Hold hold = Holds.of(player);
                        boolean rests = hold != null && hold.big() && hold.grounded;
                        double feet = hold == null ? Double.NaN : deck.above(player);
                        double lowest = hold == null ? Double.NaN : lowest(player, hold) - deck.top().y;
                        com.voidreclaimer.network.ToggleFlightSettingPayload.toggle(player, toggle);
                        Holds.decide(player);
                        seen[3] = Holds.isHeld(player);
                        boolean flies = ThrusterFlight.isActive(player);
                        String facts = String.format(Locale.ROOT, "held flying %s, over the post %s, parked where it fits %s, resting %s with its feet "
                                + "%.4f and its lowest box %.4f over the deck, held switched on again %s (flying %s), a generator aboard %s", seen[0],
                                seen[1], seen[2], rests, feet, lowest, seen[3], flies, generator != null);
                        VoidReclaimer.LOGGER.info("HOLD leviathan park rule: {}", facts);
                        helper.assertTrue(!seen[0], "a leviathan with its thrusters on was held: " + facts);
                        helper.assertTrue(!seen[1], "a leviathan that doesn't fit was held: " + facts);
                        helper.assertTrue(seen[2], "a switched-off leviathan that fits was not parked: " + facts);
                        // Its neck is its lowest box, level with its feet.
                        helper.assertTrue(rests && Math.abs(lowest) <= 0.01 && Math.abs(feet) <= 0.01, "it did not come to rest on its neck: " + facts);
                        helper.assertTrue(!seen[3] && flies, "switched on again it was not let go to fly: " + facts);
                        helper.succeed();
                    } finally {
                        Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                        Holds.release(player);
                        TestPlayers.remove(player);
                        deck.remove(space);
                    }
                });
            });
        });
    }

    /**
     * A Mech docks into a skiff parked on a deck ({@code Holds.parkSpotFor}, the first rules to try of item 12 of {@code
     * docs/design/hit-boxes.md}): with a block where the skiff's top stands there is no place for the two and the dock is refused, the skiff
     * left as it is; with the block gone they take the skiff's place, parked, its lowest box on the deck.
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "held_big_dock_room")
    public static void aDockIntoAParkedSkiffNeedsRoomForTheTwo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(338_000, 230, 4_200);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 14, new Quaterniond(),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(0, 0, -10), 24));
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(0.0, 1.0, 0.0));
                var toggle = new com.voidreclaimer.network.ToggleFlightSettingPayload(com.voidreclaimer.network.ToggleFlightSettingPayload.Setting.THRUSTERS);
                Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true).withModule(
                        new com.voidreclaimer.body.BodyData.Mount("torso", com.voidreclaimer.api.body.ModuleKind.CORE, 0),
                        new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.CORE_MK3.get())));
                com.voidreclaimer.network.ToggleFlightSettingPayload.toggle(player, toggle);
                var skiff = com.voidreclaimer.link.BodyHost.spawn(space, player.position(), com.voidreclaimer.link.HostRole.SHELL,
                        TestBodies.of(helper, TestBodies.SKIFF, true), player.getUUID());
                skiff.setOldPosAndRot();
                Holds.decide(skiff);
                Hold parked = Holds.of(skiff);
                boolean skiffParked = parked != null && parked.big();
                Vec3 top = parked == null ? null : topBox(skiff, parked);
                BlockPos inTheWay = top == null ? null : BlockPos.containing(deck.world(top));
                if (inTheWay != null) {
                    space.setBlock(inTheWay, net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState(), 3);
                }
                var blocked = com.voidreclaimer.link.Docks.dock(player, skiff);
                boolean stayed = !skiff.isRemoved();
                if (inTheWay != null) {
                    space.setBlock(inTheWay, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
                var docked = com.voidreclaimer.link.Docks.dock(player, skiff);
                tick(helper, 0, 30, at -> {
                    if (Holds.isHeld(player)) {
                        Holds.decide(player);
                        Holds.travel(player);
                    }
                }, () -> {
                    try {
                        Hold two = Holds.of(player);
                        double lowest = two == null ? Double.NaN : lowest(player, two) - deck.top().y;
                        String facts = String.format(Locale.ROOT, "the skiff parked %s, a block at %s; with it %s (the skiff stayed %s); without %s; held %s (big %s), "
                                + "lowest box %.4f over the deck", skiffParked, inTheWay, blocked, stayed, docked, two != null, two != null && two.big(), lowest);
                        VoidReclaimer.LOGGER.info("HOLD dock room: {}", facts);
                        helper.assertTrue(skiffParked, "the skiff was not parked: " + facts);
                        helper.assertTrue(blocked == com.voidreclaimer.link.Links.Result.NO_ROOM && stayed, "a dock with no room for the two was not refused: " + facts);
                        helper.assertTrue(docked == com.voidreclaimer.link.Links.Result.DOCKED && skiff.isRemoved(), "they did not dock with the block gone: " + facts);
                        helper.assertTrue(two != null && two.big() && Math.abs(lowest) <= 0.01, "the two did not take the skiff's place, parked on the deck: " + facts);
                        helper.succeed();
                    } finally {
                        Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                        Holds.release(player);
                        skiff.discard();
                        player.setData(com.voidreclaimer.registry.ModAttachments.LINK, com.voidreclaimer.link.LinkState.NONE);
                        TestPlayers.remove(player);
                        deck.remove(space);
                    }
                });
            });
        });
    }

    /**
     * Held bodies 6.1b, part three: a parked skiff points where its frame carries it. On a tilted deck, with its view turned away
     * since it was taken, the boxes everything else meets ({@code BodyTurning.of}) are the ones it stands by in its frame, carried out
     * by the ship's pose; and let go, the server takes that heading as the last word heard, so it turns to its view from there.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_big_heading")
    public static void aParkedSkiffPointsWhereItsDeckCarriesIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(337_800, 230, 3_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 14, new Quaterniond().rotateX(Math.toRadians(20)).rotateY(Math.toRadians(35)),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(0, 0, -10), 24));
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(0.0, 1.0, 0.0));
                var toggle = new com.voidreclaimer.network.ToggleFlightSettingPayload(com.voidreclaimer.network.ToggleFlightSettingPayload.Setting.THRUSTERS);
                try {
                    Bodies.store(player, TestBodies.of(helper, TestBodies.SKIFF, true));
                    player.setYRot(40f);
                    player.setYHeadRot(40f);
                    com.voidreclaimer.network.ToggleFlightSettingPayload.toggle(player, toggle);
                    Holds.decide(player);
                    Hold hold = Holds.of(player);
                    helper.assertTrue(hold != null && hold.big(), "the skiff was not parked");
                    // Its view turns away: a parked body stays as it stands.
                    player.setYRot(130f);
                    player.setXRot(-25f);
                    com.voidreclaimer.body.BodyView view = Bodies.view(player);
                    com.voidreclaimer.body.BodyHeading heading = com.voidreclaimer.body.BodyTurning.of(player);
                    List<com.voidreclaimer.body.BodyBoxes.Box> framed = com.voidreclaimer.space.hold.BigBoxes.stand(view.chassis(),
                            socket -> !view.data().section(socket).isEmpty(), FrameLook.basis(hold.up), hold.feet, hold.yaw, view.stats().scale());
                    List<com.voidreclaimer.body.BodyBoxes.Box> met = com.voidreclaimer.body.BodyBoxes.place(view.chassis(),
                            socket -> !view.data().section(socket).isEmpty(), deck.world(hold.feet), heading.rotation(), view.stats().scale());
                    double worst = 0.0;
                    for (int i = 0; i < framed.size(); i++) {
                        List<Vec3> there = com.voidreclaimer.body.BodyBoxes.corners(framed.get(i));
                        List<Vec3> here = com.voidreclaimer.body.BodyBoxes.corners(met.get(i));
                        for (int c = 0; c < there.size(); c++) {
                            worst = Math.max(worst, deck.world(there.get(c)).distanceTo(here.get(c)));
                        }
                    }
                    com.voidreclaimer.network.ToggleFlightSettingPayload.toggle(player, toggle);
                    Holds.decide(player);
                    com.voidreclaimer.body.BodyTurning.Heard heard = player.getData(com.voidreclaimer.registry.ModAttachments.BODY_HEARD);
                    double off = heading.degreesTo(new com.voidreclaimer.body.BodyHeading(heard.yaw(), heard.pitch(), heard.roll()));
                    String facts = String.format(Locale.ROOT, "%d boxes, heading yaw %.2f pitch %.2f roll %.2f, corners off by up to %.5f; let go: held %s, "
                            + "lagging %s, %.4f degrees from where it stood", framed.size(), heading.yaw(), heading.pitch(), heading.roll(), worst,
                            Holds.isHeld(player), heard.lagging(), off);
                    VoidReclaimer.LOGGER.info("HOLD parked heading: {}", facts);
                    helper.assertTrue(framed.size() > 1 && framed.size() == met.size(), "the skiff has no boxes to compare: " + facts);
                    helper.assertTrue(worst < 1.0E-3, "what meets a parked skiff is not where it stands: " + facts);
                    helper.assertTrue(Math.abs(heading.roll()) > 1f, "the deck's tilt is not in its heading, so this proves nothing: " + facts);
                    helper.assertTrue(!Holds.isHeld(player) && heard.lagging() && off < 0.01, "let go, it did not keep pointing where it stood: " + facts);
                    helper.succeed();
                } finally {
                    Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                    Holds.release(player);
                    TestPlayers.remove(player);
                    deck.remove(space);
                }
            });
        });
    }

    /**
     * The park rule at a field's edge (the known issue of the park rule, 2026-11-11): a big body is parked only where every corner of
     * its boxes is inside the plane field ({@code Holds.parkLift}). A switched-off skiff whose middle stands half a block inside a
     * deck's field, its nose pointing out past the field's edge, is pulled by the field and not parked; set down where all of it is
     * inside, on the same clear deck, it is.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "held_big_rule")
    public static void aSwitchedOffSkiffReachingPastItsFieldsEdgeIsNotParked(GameTestHelper helper) {
        BlockPos pos = new BlockPos(338_600, 230, 3_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 18, new Quaterniond(),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(0, 0, -14), 24));
            helper.runAfterDelay(5, () -> {
                Vec3 inside = deck.local(0.0, 1.0, -4.0);
                ServerPlayer player = playerAt(helper, deck, inside);
                try {
                    Bodies.store(player, TestBodies.of(helper, TestBodies.SKIFF, true));
                    player.setYRot(0f);
                    player.setYHeadRot(0f);
                    com.voidreclaimer.network.ToggleFlightSettingPayload.toggle(player,
                            new com.voidreclaimer.network.ToggleFlightSettingPayload(com.voidreclaimer.network.ToggleFlightSettingPayload.Setting.THRUSTERS));
                    List<com.voidreclaimer.space.GravityFields.Field> fields = com.voidreclaimer.space.GravityFields.at(space, Holds.centre(player));
                    helper.assertTrue(fields.size() == 1, "the deck's one field was not found at the skiff: " + fields.size() + " fields");
                    com.voidreclaimer.space.GravityFields.Field field = fields.get(0);
                    com.voidreclaimer.body.BodyView view = Bodies.view(player);
                    double reach = com.voidreclaimer.body.BodyBoxes.reach(view.chassis()) * view.stats().scale();
                    // At the edge: its feet on the deck's middle line, moved out along it (the way its nose points, away from the
                    // generator) until its middle is half a block inside the field. The deck is not turned, so its z is the world's.
                    Vec3 d = deck.world(deck.local(0.0, 1.0, 0.0)).add(Holds.centre(player).subtract(player.position())).subtract(field.centre());
                    double reachIn = field.radius() - 0.5;
                    double out = Math.sqrt(reachIn * reachIn - d.x * d.x - d.y * d.y) - d.z;
                    Vec3 at = deck.world(deck.local(0.0, 1.0, out));
                    player.setPos(at.x, at.y, at.z);
                    double edgeDistance = Holds.centre(player).distanceTo(field.centre());
                    boolean pulled = !com.voidreclaimer.space.GravityFields.at(space, Holds.centre(player)).isEmpty();
                    Holds.decide(player);
                    boolean parkedAtEdge = Holds.isHeld(player);
                    Holds.release(player);
                    at = deck.world(inside);
                    player.setPos(at.x, at.y, at.z);
                    double insideFurthest = player.position().distanceTo(field.centre()) + reach;
                    Holds.decide(player);
                    Hold taken = Holds.of(player);
                    boolean parkedInside = taken != null && taken.big() && taken.byRule;
                    String facts = String.format(Locale.ROOT, "field radius %.1f; the skiff reaches %.3f from its feet; at the edge (z %.3f on the "
                            + "deck) its middle %.3f from the field's centre, pulled %s, parked %s; inside, its furthest corner at most %.3f off, parked %s",
                            field.radius(), reach, out, edgeDistance, pulled, parkedAtEdge, insideFurthest, parkedInside);
                    VoidReclaimer.LOGGER.info("HOLD park edge: {}", facts);
                    helper.assertTrue(pulled && edgeDistance < field.radius(), "the edge spot is not in the field, so it tests nothing: " + facts);
                    helper.assertTrue(insideFurthest <= field.radius(), "the inside spot reaches past the field: " + facts);
                    helper.assertTrue(!parkedAtEdge, "a skiff reaching past its field's edge was parked: " + facts);
                    helper.assertTrue(parkedInside, "a skiff all inside the field was not parked: " + facts);
                    helper.succeed();
                } finally {
                    Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                    Holds.release(player);
                    TestPlayers.remove(player);
                    deck.remove(space);
                }
            });
        });
    }

    /** The middle of the highest hit box of {@code host}'s body, parked by {@code hold}, in the frame's coordinates. */
    private static Vec3 topBox(com.voidreclaimer.link.BodyHost host, Hold hold) {
        com.voidreclaimer.body.BodyView view = Bodies.view(host);
        Vec3 top = null;
        double highest = -Double.MAX_VALUE;
        for (com.voidreclaimer.body.BodyBoxes.Box box : com.voidreclaimer.space.hold.BigBoxes.stand(view.chassis(),
                socket -> !view.data().section(socket).isEmpty(), FrameLook.basis(Direction.UP), hold.feet, hold.yaw, view.stats().scale())) {
            Vec3 middle = Vec3.ZERO;
            double up = -Double.MAX_VALUE;
            List<Vec3> corners = com.voidreclaimer.body.BodyBoxes.corners(box);
            for (Vec3 corner : corners) {
                middle = middle.add(corner.scale(1.0 / corners.size()));
                up = Math.max(up, corner.y);
            }
            if (up > highest) {
                highest = up;
                top = middle;
            }
        }
        return top;
    }

    /** The lowest point of a parked big body's hit boxes, along its deck's up, in the ship's coordinates. */
    private static double lowest(ServerPlayer player, Hold hold) {
        com.voidreclaimer.body.BodyView view = Bodies.view(player);
        double lowest = Double.MAX_VALUE;
        for (com.voidreclaimer.body.BodyBoxes.Box box : com.voidreclaimer.space.hold.BigBoxes.stand(view.chassis(),
                socket -> !view.data().section(socket).isEmpty(), FrameLook.basis(Direction.UP), hold.feet, hold.yaw, view.stats().scale())) {
            for (Vec3 corner : com.voidreclaimer.body.BodyBoxes.corners(box)) {
                lowest = Math.min(lowest, corner.y);
            }
        }
        return lowest;
    }

    /**
     * {@code debug hold <targets> park} (the owner's answer of 2026-11-11): a skiff over a deck is held parked, as a big body, in that
     * deck's frame, with its thrusters still on; plain {@code debug hold} then holds it as a small body is held, and {@code release}
     * lets it go.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "held_big_park_command")
    public static void debugHoldParkParksABigBody(GameTestHelper helper) {
        BlockPos pos = new BlockPos(338_000, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 14, new Quaterniond().rotateX(Math.toRadians(20)), (level, top) -> { });
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(0.0, 2.0, 0.0));
                Bodies.store(player, TestBodies.of(helper, TestBodies.SKIFF, true));
                var source = player.createCommandSourceStack().withPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS).withSuppressedOutput();
                String name = player.getGameProfile().getName();
                player.server.getCommands().performPrefixedCommand(source, "void_reclaimer debug hold " + name + " park");
                Hold parked = Holds.of(player);
                String first = parked == null ? "not held" : "big " + parked.big() + ", ship " + parked.ship + ", up " + parked.up;
                player.server.getCommands().performPrefixedCommand(source, "void_reclaimer debug hold " + name);
                Hold plain = Holds.of(player);
                String second = plain == null ? "not held" : "big " + plain.big();
                player.server.getCommands().performPrefixedCommand(source, "void_reclaimer debug hold " + name + " release");
                boolean let = !Holds.isHeld(player);
                TestPlayers.remove(player);
                deck.remove(space);
                helper.assertTrue(parked != null && parked.big() && parked.ship.equals(deck.ship().getUniqueId()) && parked.up == Direction.UP,
                        "debug hold park did not park the skiff on the deck: " + first);
                helper.assertTrue(plain != null && !plain.big(), "plain debug hold after park did not hold it as a small body: " + second);
                helper.assertTrue(let, "debug hold release left it held");
                helper.succeed();
            });
        });
    }

    /**
     * {@code debug held} counts the ups a held player's client claimed with its moves (the reviewer's count of refused ups,
     * p1116-debug-batch): one 10 degrees off its exact up is within 20, two at 30 and 40 are over, and the widest is 40; a move with
     * none counts nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "held_claimed_ups")
    public static void debugHeldCountsTheUpsAClientClaimed(GameTestHelper helper) {
        BlockPos pos = new BlockPos(333_000, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = playerAt(helper, deck, deck.local(0.5, 0.0, 0.5));
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                Hold hold = Holds.of(player);
                Vec3 feet = hold.feet;
                Vec3 exact = hold.exactUp;
                java.util.function.DoubleFunction<Vec3> off = degrees -> new Vec3(0, Math.cos(Math.toRadians(degrees)), Math.sin(Math.toRadians(degrees)));
                Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, feet, Vec3.ZERO));
                Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, feet, Vec3.ZERO, off.apply(10)));
                Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, feet, Vec3.ZERO, off.apply(30)));
                Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, feet, Vec3.ZERO, off.apply(40)));
                List<String> lines = com.voidreclaimer.space.hold.HoldReadout.lines(player);
                TestPlayers.remove(player);
                deck.remove(space);
                helper.assertTrue(exact.distanceTo(new Vec3(0, 1, 0)) < 1.0E-6, "the deck's exact up is not straight up: " + exact);
                helper.assertTrue(lines.stream().anyMatch(line -> line.equals("  ups its client claimed: 1 within 20° of its exact up, 2 over (refused where its box turns), the widest 40.0°")),
                        "debug held does not count the claimed ups: " + lines);
                helper.succeed();
            });
        });
    }
}
