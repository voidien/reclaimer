package com.voidreclaimer.gametest.held;

import com.mojang.authlib.GameProfile;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.BodyCrash;
import com.voidreclaimer.flight.ShipFrame;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.Aboard;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * A body flying loose in a ship under way that touches the ship's own hull ({@code ThrusterFlight.hullSpeed}, hull-touch). Sable lets
 * a server's player through a ship's blocks, since its client has met them already, so the body here is a stub {@link Player} that answers
 * {@code isLocalPlayer}, in no level's list, as in {@link HeldClientSyncGameTests}. Each is pushed onto its deck's hull or another's.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HullContactGameTests {
    private HullContactGameTests() {}

    /** The deck's speed, blocks a tick. */
    private static final Vec3 DECK = new Vec3(0.0, 0.0, -0.4);

    private static Player stub(ServerLevel level, Vec3 at) {
        Player stub = new Player(level, BlockPos.containing(at), 0.0F, new GameProfile(UUID.randomUUID(), "hullcontact_stub")) {
            @Override
            public boolean isLocalPlayer() {
                return true;
            }

            @Override
            public boolean isSpectator() {
                return false;
            }

            @Override
            public boolean isCreative() {
                return false;
            }
        };
        stub.setPos(at);
        stub.setData(ModAttachments.FLIGHT_SETTINGS, stub.getData(ModAttachments.FLIGHT_SETTINGS).withDampener(false));
        return stub;
    }

    /** What the body did after it was let go: whether it met the hull, the most it was off the deck's speed, and the ticks it called a crash. */
    private static final class Flown {
        boolean met;
        double off;
        int crashes;
        int steps;
        /** The step of its first crash, 0 without one. */
        int crashedAt;
        Vec3 last = Vec3.ZERO;
        /** The deck's own speed at the end, by the physics engine: one stopped and set going again is not back at its old speed to the bit. */
        Vec3 deck = Vec3.ZERO;
        /** Its speed {@link #TOLD_WITHIN} ticks after the deck slowed. */
        Vec3 slowed = Vec3.ZERO;
    }

    /** What stands still ahead of the body, if anything: a second deck with a wall on it, or a wall of the world's own blocks. */
    private static final String NOTHING = "nothing", SHIP = "a ship", BLOCKS = "blocks";
    /** Another ship that flies along beside the deck, four blocks off it. */
    private static final String BESIDE = "beside";

    /** The step after which a deck that stops does. */
    private static final int STOPS_AT = 15;
    /** The most ticks after it the crash is told: the seven a hull's speed is looked back over, and two after. */
    private static final int TOLD_WITHIN = 9;
    /** The shares of its speed a deck goes at, tick by tick, after {@link #STOPS_AT}; the last one goes on. */
    private static final double[] ON = {1.0}, DEAD = {0.0}, HALF = {0.5};
    /** A dead stop as a client sees it, its copy of the ship blended from one snapshot to the next. */
    private static final double[] IN_STEPS = {0.66, 0.33, 0.0};
    /** What a client's copy of a ship does when the game hitches: stands still and flies on, or misses a tick and makes it up in the next. */
    private static final double[] HITCH = {0.0, 0.0, 0.0, 0.0, 1.0}, SKIP = {0.0, 2.0, 1.0};

    private interface After {
        void check(Flown flown);
    }

    /**
     * A deck turned by {@code turn} with a wall across it, going {@code going} blocks a tick, and a body {@code spot} off the deck's middle that is held in its
     * frame and then let go {@code over} faster for 40 ticks. After {@link #STOPS_AT} the deck goes on at {@code shares} of its speed. {@code other} stands still in the
     * way, over the deck and clear of it.
     */
    private static void fly(GameTestHelper helper, BlockPos pos, Quaterniond turn, Vec3 going, Vec3 spot, Vec3 over, double[] shares, String other, After after) {
        if (FMLEnvironment.dist.isClient()) {
            helper.succeed();
            return;
        }
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
            HeldDecks.Deck beside = !other.equals(BESIDE) ? null : HeldDecks.build(space, pos.offset(11, 0, 0), 3, 2, new Quaterniond(), (level, top) -> {});
            HeldDecks.Deck standing = !other.equals(SHIP) ? null : HeldDecks.build(space, pos.offset(0, 4, -14), 3, 6, new Quaterniond(), (level, top) -> {
                for (BlockPos at : BlockPos.betweenClosed(top.offset(-3, 0, 3), top.offset(3, 3, 3))) {
                    level.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 3);
                }
            });
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 3, !other.equals(NOTHING) ? 2 : 12, turn, (level, top) -> {
                for (BlockPos at : BlockPos.betweenClosed(top.offset(-3, 0, -3), top.offset(3, other.equals(SHIP) || other.equals(BLOCKS) ? 0 : 3, -3))) {
                    level.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 3);
                }
            });
            Iterable<BlockPos> wall = BlockPos.betweenClosed(pos.offset(-3, 5, -11), pos.offset(3, 8, -11));
            if (other.equals(BLOCKS)) {
                wall.forEach(at -> space.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 3));
            }
            Player[] body = new Player[1];
            Flown flown = new Flown();
            GameTestSequence steps = helper.startSequence();
            steps.thenIdle(5).thenExecute(() -> {
                HeldDecks.setMoving(deck, 0.0, going.scale(20.0));
                if (beside != null) {
                    HeldDecks.setMoving(beside, 0.0, going.scale(20.0));
                }
                body[0] = stub(space, deck.world(deck.local(spot.x, spot.y, spot.z)));
            }).thenExecuteFor(25, () -> {
                body[0].tickCount++;
                body[0].setPos(deck.world(deck.local(spot.x, spot.y, spot.z)));
                // Sable counts it as on the deck, as a body that just left it.
                var tracked = Aboard.trackedBy;
                Aboard.trackedBy = player -> player == body[0] ? deck.ship() : tracked.apply(player);
                try {
                    ShipFrame.tick(body[0], true);
                } finally {
                    Aboard.trackedBy = tracked;
                }
            }).thenExecute(() -> {
                helper.assertTrue(ShipFrame.ship(body[0]) == deck.ship() && ShipFrame.speed(body[0]).distanceTo(going) < 0.01,
                        "the body is not in the deck's frame: " + ShipFrame.readout(body[0]));
                body[0].setDeltaMovement(ShipFrame.speed(body[0]).add(over));
            }).thenExecuteFor(STOPS_AT, () -> step(body[0], flown, going, over));
            double was = 1.0;
            for (double share : shares) {
                double change = share - was;
                was = share;
                steps.thenExecute(() -> {
                    if (change != 0.0) {
                        HeldDecks.setMoving(deck, 0.0, going.scale(20.0 * change));
                    }
                }).thenExecuteFor(1, () -> step(body[0], flown, going, shares == ON ? over : Vec3.ZERO));
            }
            steps.thenExecuteFor(25 - shares.length, () -> step(body[0], flown, going, shares == ON ? over : Vec3.ZERO)).thenExecute(() -> {
                var real = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(deck.ship()).getLinearVelocity(new org.joml.Vector3d());
                flown.deck = new Vec3(real.x, real.y, real.z).scale(1.0 / 20.0);
                deck.remove(space);
                for (HeldDecks.Deck more : new HeldDecks.Deck[] {standing, beside}) {
                    if (more != null) {
                        more.remove(space);
                    }
                }
                if (other.equals(BLOCKS)) {
                    wall.forEach(at -> space.setBlock(at, Blocks.AIR.defaultBlockState(), 3));
                }
                after.check(flown);
                helper.succeed();
            });
        });
    }

    /** A flight tick; a body that lost its push over the deck gets a tenth of it back, as thrust held on would give. */
    private static void step(Player body, Flown flown, Vec3 going, Vec3 over) {
        body.tickCount++;
        flown.steps++;
        ShipFrame.tick(body, true);
        body.setDeltaMovement(body.getDeltaMovement().add(over.scale(0.1)));
        Vec3 before = body.getDeltaMovement();
        // Heard for this body's own flight only: the batch's other tests fly theirs in the same tick.
        var heard = ThrusterFlight.crashed;
        ThrusterFlight.crashed = lost -> {
            if (flown.crashes++ == 0) {
                flown.crashedAt = flown.steps;
            }
        };
        try {
            ThrusterFlight.travel(body);
        } finally {
            ThrusterFlight.crashed = heard;
        }
        flown.last = body.getDeltaMovement();
        if (flown.steps == STOPS_AT + TOLD_WITHIN) {
            flown.slowed = flown.last;
        }
        flown.met |= flown.last.distanceTo(before) > 0.02;
        flown.off = Math.max(flown.off, flown.last.distanceTo(going));
    }

    private static String facts(Flown flown) {
        return String.format(Locale.ROOT, "met the hull %s, at most %.2f b/s off the ship's 8 b/s, %d crashes, the first %d ticks after the stop, going %s b/s at the end, the ship %s", flown.met,
                flown.off * 20.0, flown.crashes, flown.crashedAt - STOPS_AT, flown.last.scale(20.0), flown.deck.scale(20.0));
    }

    /** Pushed onto the hull all the way, the body never goes more than its own push off the ship's speed, and nothing is a crash. */
    private static void keeps(GameTestHelper helper, BlockPos pos, Quaterniond turn, Vec3 going, Vec3 spot, Vec3 over, String other) {
        fly(helper, pos, turn, going, spot, over, ON, other, flown -> helper.assertTrue(
                flown.met && flown.off < over.length() * 2.0 && flown.last.distanceTo(going) < over.length() + 0.02 && flown.crashes == 0, facts(flown)));
    }

    private static Quaterniond pitched(double degrees) {
        return new Quaterniond().rotateAxis(Math.toRadians(degrees), 1.0, 0.0, 0.0);
    }

    /** The wall ahead takes only the speed a body has over the ship's: before, one touch cost a third of it all. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBodyThatTouchesTheWallAheadInAShipKeepsTheShipsSpeed(GameTestHelper helper) {
        keeps(helper, new BlockPos(337_000, 230, 21_000), new Quaterniond(), DECK, new Vec3(0.0, 0.8, -1.2), new Vec3(0.0, 0.0, -0.1), NOTHING);
    }

    /** Floor and wall in one tick: Sable tells only of the first it met. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBodyInTheCornerOfAShipKeepsTheShipsSpeed(GameTestHelper helper) {
        keeps(helper, new BlockPos(338_000, 230, 21_000), new Quaterniond(), DECK, new Vec3(0.0, 0.3, -1.6), new Vec3(0.0, -0.06, -0.08), NOTHING);
    }

    /** The floor of a ship pitched 30 degrees: vanilla stops a body on it along the world's up, not square to the floor. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBodyOnTheFloorOfAPitchedShipKeepsTheShipsSpeed(GameTestHelper helper) {
        keeps(helper, new BlockPos(339_000, 230, 21_000), pitched(-30.0), DECK, new Vec3(0.0, 0.4, 1.0), new Vec3(0.0, -0.1, 0.0), NOTHING);
    }

    /** The wall of a ship pitched 30 degrees, down which the body slides into the corner. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBodyThatTouchesALeaningWallInAShipKeepsTheShipsSpeed(GameTestHelper helper) {
        keeps(helper, new BlockPos(340_000, 230, 21_000), pitched(30.0), DECK, new Vec3(0.0, 0.8, -1.2), new Vec3(0.0, 0.0, -0.1), NOTHING);
    }

    /** Under a ship that sinks: the body moves down with it while it presses up on the hull. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBodyPressedUpUnderASinkingShipKeepsTheShipsSpeed(GameTestHelper helper) {
        keeps(helper, new BlockPos(344_000, 230, 21_000), new Quaterniond(), new Vec3(0.0, -0.4, 0.0), new Vec3(0.0, -3.2, 0.0), new Vec3(0.0, 0.1, 0.0), NOTHING);
    }

    /** Another ship that flies along four blocks off changes nothing. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShipBesideTheOneItIsInChangesNothing(GameTestHelper helper) {
        keeps(helper, new BlockPos(345_000, 230, 21_000), new Quaterniond(), DECK, new Vec3(0.0, 0.8, -1.2), new Vec3(0.0, 0.0, -0.1), BESIDE);
    }

    /** A ship that stops dead stops the body pressed on its wall too, and that is one crash told at once, not none, not one a tick, and not when the frame's slow speed comes down. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShipThatStopsDeadCrashesTheBodyInItOnce(GameTestHelper helper) {
        fly(helper, new BlockPos(341_000, 230, 21_000), new Quaterniond(), DECK, new Vec3(0.0, 0.8, -1.2), new Vec3(0.0, 0.0, -0.1), DEAD, NOTHING, flown -> helper.assertTrue(
                flown.met && flown.last.length() < 0.02 && flown.crashes == 1 && flown.crashedAt - STOPS_AT <= TOLD_WITHIN, facts(flown) + "; a crash counts from " + BodyCrash.reportedFrom() + " b/s"));
    }

    /** A ship that brakes hard to half its speed slows the body on its wall as soon, not when the frame's own speed has come down. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShipThatBrakesHardSlowsTheBodyOnItsWallAtOnce(GameTestHelper helper) {
        fly(helper, new BlockPos(346_000, 230, 21_000), new Quaterniond(), DECK, new Vec3(0.0, 0.8, -1.2), new Vec3(0.0, 0.0, -0.1), HALF, NOTHING, flown -> helper.assertTrue(
                flown.met && flown.slowed.distanceTo(DECK.scale(0.5)) < 0.03, facts(flown) + "; " + TOLD_WITHIN + " ticks after it braked it went " + flown.slowed.scale(20.0)));
    }

    /**
     * A hitch is no stop: the deck stands still for four ticks and flies on, as a client's copy of a ship does, and the body on its wall keeps the
     * ship's speed but for the 0.7 b/s its own top speed takes, measured from a frame whose fitted speed the hitch bends down (known issue
     * hitch-frame-speed). Before, it lost half of it, and the ship flew on without a pilot who had just got up (play run 52, 2026-12-23).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShipThatHitchesDoesNotStopTheBodyOnItsWall(GameTestHelper helper) {
        fly(helper, new BlockPos(347_000, 230, 21_000), new Quaterniond(), DECK, new Vec3(0.0, 0.8, -1.2), new Vec3(0.0, 0.0, -0.1), HITCH, NOTHING, flown -> helper.assertTrue(
                flown.met && flown.last.distanceTo(flown.deck) < 0.05 && flown.off < 0.2 && flown.crashes == 0, facts(flown)));
    }

    /** Nor is a tick missed and made up in the next, which moves the hull at twice its speed for one tick: the body its rear wall carries gains nothing by it. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShipThatSkipsATickDoesNotThrowTheBodyOnItsRearWall(GameTestHelper helper) {
        fly(helper, new BlockPos(348_000, 230, 21_000), new Quaterniond(), DECK.scale(-1.0), new Vec3(0.0, 0.8, -1.2), new Vec3(0.0, 0.0, -0.1), SKIP, NOTHING, flown -> helper.assertTrue(
                flown.met && flown.last.distanceTo(flown.deck) < 0.03 && flown.off < 0.2 && flown.crashes == 0, facts(flown)));
    }

    /** A dead stop as a client sees it, over three ticks, is one crash too, told two ticks later at most. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShipSeenToStopInStepsCrashesTheBodyInItOnce(GameTestHelper helper) {
        fly(helper, new BlockPos(351_000, 230, 21_000), new Quaterniond(), DECK, new Vec3(0.0, 0.8, -1.2), new Vec3(0.0, 0.0, -0.1), IN_STEPS, NOTHING, flown -> helper.assertTrue(
                flown.met && flown.last.length() < 0.02 && flown.crashes == 1 && flown.crashedAt - STOPS_AT <= TOLD_WITHIN + 2, facts(flown)));
    }

    private static void stopped(GameTestHelper helper, BlockPos pos, String other) {
        fly(helper, pos, new Quaterniond(), DECK, new Vec3(0.0, 4.5, 0.0), Vec3.ZERO, ON, other, flown -> helper.assertTrue(
                flown.off > 0.35 && flown.crashes > 0, facts(flown)));
    }

    /** Another ship that stands in the way is no hull that goes the body's way: it stops it, as ever. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anotherShipInTheWayStopsABodyThatFliesWithItsOwn(GameTestHelper helper) {
        stopped(helper, new BlockPos(342_000, 230, 21_000), SHIP);
    }

    /** So does a block of the world. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBlockInTheWayStopsABodyThatFliesWithItsShip(GameTestHelper helper) {
        stopped(helper, new BlockPos(343_000, 230, 21_000), BLOCKS);
    }
}
