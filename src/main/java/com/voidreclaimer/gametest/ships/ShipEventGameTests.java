package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.ShipHitEvent;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.ship.motion.ShipSpeedLimit;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * The ship layer's events for addons ({@code api.event}), each through a test listener ({@link TestEventListeners}) that acts only on ships
 * with its test name. Fast ships use the sweep's own settings ({@link ShipSpeedLimitGameTests#sweepSetup}): the owner's 200 and crashes
 * breaking nothing, so a deck can't break up on what it hits.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShipEventGameTests {
    private ShipEventGameTests() {}

    @net.minecraft.gametest.framework.AfterBatch(batch = "ship_hit_event")
    public static void afterHits(ServerLevel level) {
        ShipSpeedLimitGameTests.sweepRestore();
    }

    /** The hits the test listener saw with {@code ship} on either side. */
    private static List<ShipHitEvent> hitsOf(UUID ship) {
        return TestEventListeners.SHIP_HITS.stream().filter(hit -> hit.getShip().equals(ship) || ship.equals(hit.getOther())).toList();
    }

    private static String describe(List<ShipHitEvent> hits) {
        return hits.stream().map(hit -> String.format(Locale.ROOT, "[%s hit %s at %s closing %.1f, bounce %.2f, share %.2f]",
                hit.getShip().toString().substring(0, 8), hit.getOther() == null ? "the world" : hit.getOther().toString().substring(0, 8),
                hit.getAt(), hit.getClosing(), hit.getBounce(), hit.getShare())).toList().toString();
    }

    private static void clear(ServerLevel level, BlockPos from, BlockPos to) {
        for (BlockPos at : BlockPos.betweenClosed(from, to)) {
            if (!level.getBlockState(at).isAir()) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    /**
     * An addon's full bounce ({@code ShipHitEvent}, a test listener on ships named {@link TestEventListeners#BOUNCE}): a deck at the limit
     * flown into a stone plate comes back as fast as it went, where on its own it stops dead at the plate. The event says it hit the world
     * at the plate, closing at the limit.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_hit_event")
    public static void anAddonCanMakeAShipBounceOffAWall(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = ShipSpeedLimitGameTests.space(helper);
        BlockPos pos = new BlockPos(5_000, 200, 2_400);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            clear(space, pos.offset(-6, -40, -6), pos.offset(6, 20, 6));
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {});
            deck.ship().setName(TestEventListeners.BOUNCE);
            helper.runAfterDelay(20, () -> {
                // A plate 11 blocks above the deck's top.
                for (BlockPos at : BlockPos.betweenClosed(pos.offset(-4, 12, -4), pos.offset(4, 12, 4))) {
                    space.setBlock(at, Blocks.STONE.defaultBlockState(), 2);
                }
                double limit = ShipSpeedLimit.limit(space);
                ShipSpeed.set(deck.ship(), new Vec3(0, limit, 0));
                RigidBodyHandle handle = RigidBodyHandle.of(deck.ship());
                double[] lowest = {Double.POSITIVE_INFINITY};
                double[] highest = {Double.NEGATIVE_INFINITY};
                watch(helper, 6, () -> {
                    if (!deck.ship().isRemoved()) {
                        lowest[0] = Math.min(lowest[0], handle.getLinearVelocity(new Vector3d()).y);
                        highest[0] = Math.max(highest[0], deck.world(deck.top()).y);
                    }
                }, () -> {
                    List<ShipHitEvent> hits = hitsOf(deck.ship().getUniqueId());
                    String facts = String.format(Locale.ROOT, "sent up at %.1f into a plate at y %d: slowest %.1f, top highest %.2f; hits %s", limit,
                            pos.getY() + 12, lowest[0], highest[0], describe(hits));
                    VoidReclaimer.LOGGER.info("SHIPEVENT bounce: {}", facts);
                    helper.assertTrue(lowest[0] < -0.85 * limit, "a deck that bounces comes back as fast as it went: " + facts);
                    helper.assertTrue(highest[0] < pos.getY() + 13, "the bouncing deck went through the plate: " + facts);
                    helper.assertTrue(hits.stream().anyMatch(hit -> hit.getOther() == null && hit.getShip().equals(deck.ship().getUniqueId())
                            && Math.abs(hit.getClosing() - limit) < 0.15 * limit && Math.abs(hit.getAt().y - (pos.getY() + 12)) < 1.0
                            && hit.getInto().y > 0.99 && hit.getOtherMass() == Double.POSITIVE_INFINITY && hit.getShare() == 1.0),
                            "the event tells of a hit against the world at the plate, closing at the limit: " + facts);
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * An addon changes how a hit is shared ({@code ShipHitEvent}, a test listener on ships named {@link TestEventListeners#UNSTOPPABLE}):
     * a deck at the limit rams an equal one sitting still and loses nothing, so both go on at the limit, where shared by their masses each
     * goes on at half ({@code ShipSpeedLimitGameTests.aFastShipRammingAStillOneSharesItsSpeed}). The event names the other deck.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_hit_event")
    public static void anAddonCanChangeHowAHitIsShared(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = ShipSpeedLimitGameTests.space(helper);
        BlockPos low = new BlockPos(5_000, 200, 2_600);
        BlockPos high = low.above(12);
        TestAreas.inEntityTickingArea(helper, space, low, 2, () -> {
            clear(space, low.offset(-6, -6, -6), high.offset(6, 6, 6));
            HeldDecks.Deck ram = HeldDecks.build(space, low, 2, new Quaterniond(), (level, top) -> {});
            HeldDecks.Deck hit = HeldDecks.build(space, high, 2, new Quaterniond(), (level, top) -> {});
            ram.ship().setName(TestEventListeners.UNSTOPPABLE);
            helper.runAfterDelay(20, () -> {
                double limit = ShipSpeedLimit.limit(space);
                ShipSpeed.set(ram.ship(), new Vec3(0, limit, 0));
                helper.runAfterDelay(3, () -> {
                    double ramSpeed = RigidBodyHandle.of(ram.ship()).getLinearVelocity(new Vector3d()).y;
                    double hitSpeed = RigidBodyHandle.of(hit.ship()).getLinearVelocity(new Vector3d()).y;
                    List<ShipHitEvent> hits = hitsOf(ram.ship().getUniqueId());
                    String facts = String.format(Locale.ROOT, "rammed at %.1f: the rammer goes %.2f, the one hit %.2f; hits %s", limit, ramSpeed, hitSpeed,
                            describe(hits));
                    VoidReclaimer.LOGGER.info("SHIPEVENT share: {}", facts);
                    helper.assertTrue(Math.abs(ramSpeed - limit) < 0.15 * limit && Math.abs(hitSpeed - limit) < 0.15 * limit,
                            "a rammer that loses nothing, and the one it hit taking it all: " + facts);
                    helper.assertTrue(hits.size() == 1 && hits.stream().allMatch(event -> event.getShip().equals(ram.ship().getUniqueId())
                            && hit.ship().getUniqueId().equals(event.getOther()) && Math.abs(event.getClosing() - limit) < 0.15 * limit
                            && Double.isFinite(event.getOtherMass()) && event.getShare() == 0.0),
                            "the event tells once of the rammer hitting the other deck, closing at the limit: " + facts);
                    ram.remove(space);
                    hit.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * Two equal decks part as fast as they closed when an addon gives the hit a full bounce ({@code ShipHitEvent}, ships named
     * {@link TestEventListeners#BOUNCE}): a deck at the limit rams a still one, stops dead and the other goes on at the limit, where a dead
     * stop leaves both at half. Asked once.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_hit_event")
    public static void twoShipsCanBounceOffEachOther(GameTestHelper helper) {
        ram(helper, new BlockPos(5_000, 200, 3_000), 2, TestEventListeners.BOUNCE, (ram, hit, limit) -> {
            double ramSpeed = RigidBodyHandle.of(ram.ship()).getLinearVelocity(new Vector3d()).y;
            double hitSpeed = RigidBodyHandle.of(hit.ship()).getLinearVelocity(new Vector3d()).y;
            List<ShipHitEvent> hits = hitsOf(ram.ship().getUniqueId());
            String facts = String.format(Locale.ROOT, "rammed at %.1f with a full bounce: the rammer goes %.2f, the one hit %.2f; hits %s", limit, ramSpeed,
                    hitSpeed, describe(hits));
            VoidReclaimer.LOGGER.info("SHIPEVENT two bounce: {}", facts);
            helper.assertTrue(Math.abs(ramSpeed) < 0.15 * limit && Math.abs(hitSpeed - limit) < 0.15 * limit,
                    "equal decks with a full bounce swap their speeds: " + facts);
            helper.assertTrue(hits.size() == 1 && hits.get(0).getBounce() == 1.0, "the hit is asked once: " + facts);
        });
    }

    /**
     * With no addon, a stop is shared by mass ({@code ShipHitEvent}'s default, ships named {@link TestEventListeners#WATCH_HIT} only
     * watched): a deck 7 square at the limit rams a still one 5 square, and the two go on together at the limit times the heavy one's mass
     * over both. The heavy one's share is the light one's mass over both.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_hit_event")
    public static void aHitIsSharedByMassByDefault(GameTestHelper helper) {
        ram(helper, new BlockPos(5_000, 200, 3_200), 3, TestEventListeners.WATCH_HIT, (ram, hit, limit) -> {
            double heavy = ram.ship().getMassTracker().getMass();
            double light = hit.ship().getMassTracker().getMass();
            double together = limit * heavy / (heavy + light);
            double ramSpeed = RigidBodyHandle.of(ram.ship()).getLinearVelocity(new Vector3d()).y;
            double hitSpeed = RigidBodyHandle.of(hit.ship()).getLinearVelocity(new Vector3d()).y;
            List<ShipHitEvent> hits = hitsOf(ram.ship().getUniqueId());
            String facts = String.format(Locale.ROOT, "masses %.1f and %.1f rammed at %.1f: the rammer goes %.2f, the one hit %.2f, together should be %.2f; hits %s",
                    heavy, light, limit, ramSpeed, hitSpeed, together, describe(hits));
            VoidReclaimer.LOGGER.info("SHIPEVENT by mass: {}", facts);
            helper.assertTrue(heavy > 1.5 * light, "the rammer is not much the heavier: " + facts);
            helper.assertTrue(Math.abs(ramSpeed - together) < 0.1 * limit && Math.abs(hitSpeed - together) < 0.1 * limit,
                    "a dead stop shared by mass leaves both at the heavy one's share: " + facts);
            helper.assertTrue(hits.size() == 1 && Math.abs(hits.get(0).getShare() - light / (heavy + light)) < 1.0E-6,
                    "the event's share is the other's mass over both: " + facts);
        });
    }

    /**
     * An armoured ram ({@link TestEventListeners#UNSTOPPABLE}, which loses nothing on either side of the event) pushes a deck into a
     * plate: the deck held against the plate counts as the plate, so the ram stops at it, and neither goes through.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_hit_event")
    public static void anArmouredRamPushingIntoAWallStillStops(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ShipSpeedLimitGameTests.pushIntoPlate(helper, 2_800, 2, TestEventListeners.UNSTOPPABLE, 2, null, "an armoured ram, or the deck it pushed, went through the wall");
    }

    /**
     * Every hit a full bounce ({@link TestEventListeners#BOUNCE} on both decks): a deck at the limit pushes another into a plate. The one
     * pushed bounces off the plate, back into the ram, and the two swap speeds again: the ram goes back at the limit and the other stops.
     * Neither ever goes faster than the limit, as one bounced off the wall and still counted as the wall once flung the ram back at twice it.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_hit_event")
    public static void aBouncingPushIntoAWallGainsNoSpeed(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ShipSpeedLimitGameTests.pushIntoPlate(helper, 3_600, 2, TestEventListeners.BOUNCE, 2, TestEventListeners.BOUNCE, "a bouncing push into a wall gained speed or went through");
    }

    /**
     * Every hit a full bounce: a deck 13 square pushes a single block, 169 times lighter, into a plate, as a big ship rams a rock fragment
     * into an asteroid. Bounced off the plate into the heavy deck still pressing it, the block is squeezed still and the deck bounces back.
     * Let bounce, the block would rattle between them faster each time until the sweep's passes ran out.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_hit_event")
    public static void aHeavyBouncingPushIntoAWallGainsNoSpeed(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ShipSpeedLimitGameTests.pushIntoPlate(helper, 4_000, 6, TestEventListeners.BOUNCE, 0, TestEventListeners.BOUNCE,
                "a heavy bouncing push into a wall gained speed or went through");
    }

    /**
     * Every hit a full bounce, set up so all three touch at once: a single block 0.005 into a plate above it, and a deck 13 square 0.005 into
     * the block from below, going up at the limit. In one step the deck throws the block at the plate, the block bounces back into the deck
     * still pressing it, and is squeezed still: the deck bounces back at the limit and the block stops. Unsqueezed, the block's bounce
     * counted twice and flung the deck back at about five times the limit for a step, which the trace's "set out at" shows.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_hit_event")
    public static void aShipSqueezedBetweenARamAndAWallLosesItsBounce(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = ShipSpeedLimitGameTests.space(helper);
        BlockPos low = new BlockPos(5_000, 200, 4_200);
        BlockPos high = low.above(12);
        TestAreas.inEntityTickingArea(helper, space, low, 2, () -> {
            clear(space, low.offset(-10, -6, -10), high.offset(10, 20, 10));
            HeldDecks.Deck ram = HeldDecks.build(space, low, 6, new Quaterniond(), (level, top) -> {});
            HeldDecks.Deck block = HeldDecks.build(space, high, 0, new Quaterniond(), (level, top) -> {});
            ram.ship().setName(TestEventListeners.BOUNCE);
            block.ship().setName(TestEventListeners.BOUNCE);
            helper.runAfterDelay(20, () -> {
                // The plate's bottom is at high + 12: the block's top 0.005 into it, the ram's top 0.005 into the block's bottom.
                for (BlockPos at : BlockPos.betweenClosed(high.offset(-4, 12, -4), high.offset(4, 12, 4))) {
                    space.setBlock(at, Blocks.STONE.defaultBlockState(), 2);
                }
                var blockPose = block.ship().logicalPose();
                RigidBodyHandle.of(block.ship()).teleport(new Vector3d(blockPose.position()).add(0, 11.005, 0), new Quaterniond(blockPose.orientation()));
                var ramPose = ram.ship().logicalPose();
                RigidBodyHandle.of(ram.ship()).teleport(new Vector3d(ramPose.position()).add(0, 22.010, 0), new Quaterniond(ramPose.orientation()));
                double limit = ShipSpeedLimit.limit(space);
                ShipSpeed.set(ram.ship(), new Vec3(0, limit, 0));
                helper.runAfterDelay(3, () -> {
                    double ramSpeed = RigidBodyHandle.of(ram.ship()).getLinearVelocity(new Vector3d()).y;
                    double blockSpeed = RigidBodyHandle.of(block.ship()).getLinearVelocity(new Vector3d()).y;
                    // The fastest either set out on a step once the sweep was done: the speed Sable moved it by, before the limit cut it back.
                    var trace = com.voidreclaimer.ship.motion.ShipSweeper.trace(block.ship());
                    var ramTrace = com.voidreclaimer.ship.motion.ShipSweeper.trace(ram.ship());
                    double fastest = java.util.stream.Stream.of(trace, ramTrace).filter(java.util.Objects::nonNull).flatMap(kept -> kept.steps().stream())
                            .mapToDouble(step -> Double.isNaN(step.after) ? 0.0 : step.after).max().orElse(0.0);
                    String facts = String.format(Locale.ROOT, "the ram goes %.2f, the block %.2f, the fastest either set out on a step %.2f; the block's trace %s", ramSpeed,
                            blockSpeed, fastest, trace == null ? "none" : String.join(" | ", trace.lines("block", 2)));
                    VoidReclaimer.LOGGER.info("SHIPEVENT squeezed: {}", facts);
                    helper.assertTrue(ramSpeed < -0.85 * limit && Math.abs(blockSpeed) < 0.1 * limit && fastest < limit * 1.05,
                            "a ship squeezed between a ram and a wall loses its bounce, and the ram bounces back no faster than it came: " + facts);
                    ram.remove(space);
                    block.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A deck with a full bounce ({@link TestEventListeners#BOUNCE}) between two plates two blocks above and below it: at the limit it bounces
     * off the top one, and on its way back meets the bottom one within the same step, which its first gather never looked at. It is swept
     * again after the bounce, so it never goes through, and goes on bouncing between them (sinking a little, see the check).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_hit_event")
    public static void aBounceIsSweptOnItsWayBack(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = ShipSpeedLimitGameTests.space(helper);
        BlockPos pos = new BlockPos(5_000, 200, 3_400);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            clear(space, pos.offset(-6, -40, -6), pos.offset(6, 40, 6));
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {});
            deck.ship().setName(TestEventListeners.BOUNCE);
            helper.runAfterDelay(20, () -> {
                // The deck fills y 200 to 201: one plate from 203 to 204, one from 199 to 200, after it is assembled so it isn't taken in.
                for (BlockPos at : BlockPos.betweenClosed(pos.offset(-4, 3, -4), pos.offset(4, 3, 4))) {
                    space.setBlock(at, Blocks.STONE.defaultBlockState(), 2);
                }
                for (BlockPos at : BlockPos.betweenClosed(pos.offset(-4, -1, -4), pos.offset(4, -1, 4))) {
                    space.setBlock(at, Blocks.STONE.defaultBlockState(), 2);
                }
                double limit = ShipSpeedLimit.limit(space);
                ShipSpeed.set(deck.ship(), new Vec3(0, limit, 0));
                double[] lowest = {Double.POSITIVE_INFINITY};
                double[] highest = {Double.NEGATIVE_INFINITY};
                watch(helper, 10, () -> {
                    if (!deck.ship().isRemoved()) {
                        double top = deck.world(deck.top()).y;
                        lowest[0] = Math.min(lowest[0], top);
                        highest[0] = Math.max(highest[0], top);
                    }
                }, () -> {
                    List<ShipHitEvent> hits = hitsOf(deck.ship().getUniqueId());
                    var sweeps = com.voidreclaimer.ship.motion.ShipSweeper.sweeps(deck.ship());
                    String facts = String.format(Locale.ROOT, "between plates at 200 and 203: the deck's top went from %.2f to %.2f, %d hits, passes ran out %d times",
                            lowest[0], highest[0], hits.size(), sweeps == null ? 0 : sweeps.ranOut);
                    var trace = com.voidreclaimer.ship.motion.ShipSweeper.trace(deck.ship());
                    VoidReclaimer.LOGGER.info("SHIPEVENT swept back: {}; hits {}; trace {}", facts, describe(hits),
                            trace == null ? "none" : String.join(" | ", trace.lines("deck", 2)));
                    // Sampled between ticks, after a bounce each way, so near the bottom plate. A box already in something may go as deep into
                    // anything else (for the seams of a wall), so bouncing between the two it sinks about 0.02 deeper a bounce; going through
                    // either plate puts its top past it.
                    helper.assertTrue(lowest[0] > pos.getY() + 0.5 && highest[0] < pos.getY() + 3.5, "a bouncing deck went through a plate: " + facts);
                    helper.assertTrue(hits.size() >= 2, "the deck bounced off both plates: " + facts);
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    /** What a ram test checks, once the rammer has had three ticks after being sent at the limit. */
    @FunctionalInterface
    private interface RamCheck {
        void check(HeldDecks.Deck ram, HeldDecks.Deck hit, double limit);
    }

    /**
     * A deck {@code 2 * half + 1} blocks square named {@code name} rams a still deck 5 square, 12 blocks above, at the limit; three ticks
     * later {@code check} runs, and the test ends.
     */
    private static void ram(GameTestHelper helper, BlockPos low, int half, String name, RamCheck check) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = ShipSpeedLimitGameTests.space(helper);
        BlockPos high = low.above(12);
        TestAreas.inEntityTickingArea(helper, space, low, 2, () -> {
            clear(space, low.offset(-half - 4, -6, -half - 4), high.offset(half + 4, 6, half + 4));
            HeldDecks.Deck ram = HeldDecks.build(space, low, half, new Quaterniond(), (level, top) -> {});
            HeldDecks.Deck hit = HeldDecks.build(space, high, 2, new Quaterniond(), (level, top) -> {});
            ram.ship().setName(name);
            helper.runAfterDelay(20, () -> {
                double limit = ShipSpeedLimit.limit(space);
                ShipSpeed.set(ram.ship(), new Vec3(0, limit, 0));
                helper.runAfterDelay(3, () -> {
                    check.check(ram, hit, limit);
                    ram.remove(space);
                    hit.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    /** Runs {@code each} every tick for {@code ticks} ticks, then {@code done}; a new task each tick, as {@code GameTestInfo} needs. */
    private static void watch(GameTestHelper helper, int ticks, Runnable each, Runnable done) {
        each.run();
        if (ticks == 0) {
            done.run();
            return;
        }
        helper.runAfterDelay(1, () -> watch(helper, ticks - 1, each, done));
    }
}
