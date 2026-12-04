package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.ShipWatch;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.ship.motion.ShipHistory;
import com.voidreclaimer.space.ModDimensions;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * The ship layer's history ({@code ship.motion.ShipHistory}): each ship's exact motion every tick. Run near the origin, where Sable's
 * single-precision physics moves a ship smoothly (`shipPrecisionBench`), so the measured motion can be held up against it.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShipHistoryGameTests {
    private ShipHistoryGameTests() {}

    /** A deck drifting at 1 block a second and turning at half a radian a second: the history has both, and a corner's speed is right. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "ship_history")
    public static void theHistoryHasAShipsExactMotion(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2_400, 230, 2_400);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(20, () -> {
                com.voidreclaimer.debug.ShipSpeed.set(deck.ship(), new Vec3(1.0, 0, 0));
                RigidBodyHandle.of(deck.ship()).addLinearAndAngularVelocity(new Vector3d(), new Vector3d(0, 0.5, 0));
                helper.runAfterDelay(20, () -> {
                    var latest = ShipHistory.latest(deck.ship());
                    var before = ShipHistory.ago(deck.ship(), 1);
                    helper.assertTrue(latest != null && before != null && ShipHistory.size(deck.ship()) >= 20, "too little history: " + ShipHistory.size(deck.ship()));
                    // A corner of the deck: how far it went in the last tick, against the speed the history gives for it.
                    Vec3 cornerLocal = deck.local(2.5, 0, 2.5);
                    var nowPose = deck.ship().logicalPose();
                    Vec3 corner = nowPose.transformPosition(cornerLocal);
                    Vec3 speed = ShipHistory.pointVelocity(deck.ship(), corner);
                    // The pose a tick ago: this one, with that tick's place and turn.
                    var then = new dev.ryanhcode.sable.companion.math.Pose3d(nowPose);
                    then.position().set(before.position().x, before.position().y, before.position().z);
                    then.orientation().set(before.orientation());
                    Vec3 went = corner.subtract(then.transformPosition(cornerLocal));
                    String facts = String.format(Locale.ROOT, "linear %s, angular %s; the corner went %s in a tick, the history says %s a second", latest.linear(),
                            latest.angular(), went, speed);
                    helper.assertTrue(latest.linear().distanceTo(new Vec3(1, 0, 0)) < 0.01 && latest.angular().distanceTo(new Vec3(0, 0.5, 0)) < 0.01,
                            "the history's speeds are wrong: " + facts);
                    helper.assertTrue(went.scale(20.0).distanceTo(speed) < 0.05 * speed.length(), "the corner's speed is wrong: " + facts);
                    helper.assertTrue(ShipHistory.acceleration(deck.ship()).length() < 0.05, "a coasting ship accelerates: " + facts);
                    // An addon's read through the API, by the ship's id: the same ticks, oldest first, and the same speeds.
                    java.util.UUID id = deck.ship().getUniqueId();
                    var all = com.voidreclaimer.api.ship.ShipMotion.history(space, id);
                    var read = com.voidreclaimer.api.ship.ShipMotion.latest(space, id);
                    var readBefore = com.voidreclaimer.api.ship.ShipMotion.ago(space, id, 1);
                    boolean oldestFirst = true;
                    for (int i = 1; i < all.size(); i++) {
                        oldestFirst &= all.get(i).tick() == all.get(i - 1).tick() + 1;
                    }
                    String api = String.format(Locale.ROOT, "the API read %d ticks (%s to %s), latest %s, one before %s, the corner %s",
                            all.size(), all.isEmpty() ? "-" : all.get(0).tick(), all.isEmpty() ? "-" : all.get(all.size() - 1).tick(),
                            read.map(sample -> sample.tick() + " " + sample.linear()).orElse("none"), readBefore.map(sample -> String.valueOf(sample.tick())).orElse("none"),
                            com.voidreclaimer.api.ship.ShipMotion.pointVelocity(space, id, corner));
                    VoidReclaimer.LOGGER.info("SHIPHISTORY api: {}", api);
                    helper.assertTrue(all.size() == ShipHistory.size(deck.ship()) && oldestFirst && read.isPresent() && read.get().equals(latest)
                            && readBefore.isPresent() && readBefore.get().equals(before) && all.get(all.size() - 1).equals(latest)
                            && com.voidreclaimer.api.ship.ShipMotion.pointVelocity(space, id, corner).equals(speed)
                            && com.voidreclaimer.api.ship.ShipMotion.acceleration(space, id).equals(ShipHistory.acceleration(deck.ship()))
                            && com.voidreclaimer.api.ship.ShipMotion.latest(space, java.util.UUID.randomUUID()).isEmpty(),
                            "an addon's read of the history differs from the history: " + api + "; " + facts);
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A watch ({@link ShipWatch}) has every tick of a drifting deck over more ticks than the history keeps, in order, and ends when
     * closed: what a test that runs longer than {@link ShipHistory#KEPT} ticks reads the history through.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_history")
    public static void aWatchHasEveryTickLongerThanTheHistoryKeeps(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2_600, 230, 2_400);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(20, () -> {
                com.voidreclaimer.debug.ShipSpeed.set(deck.ship(), new Vec3(1.0, 0, 0));
                long since = space.getGameTime();
                ShipWatch watch = ShipWatch.of(deck.ship(), since);
                int ticks = ShipHistory.KEPT + 20;
                helper.runAfterDelay(ticks, () -> {
                    var samples = watch.samples();
                    long now = space.getGameTime();
                    boolean everyTick = !samples.isEmpty() && samples.get(0).tick() == since + 1 && samples.get(samples.size() - 1).tick() == now;
                    for (int i = 1; i < samples.size(); i++) {
                        everyTick &= samples.get(i).tick() == samples.get(i - 1).tick() + 1;
                    }
                    double went = samples.isEmpty() ? 0.0 : samples.get(samples.size() - 1).centreOfMass().x - samples.get(0).centreOfMass().x;
                    String facts = String.format(Locale.ROOT, "%d samples over %d game ticks (%s to %s), the history keeps %d; the deck went %.2f",
                            samples.size(), now - since, samples.isEmpty() ? "-" : samples.get(0).tick(), samples.isEmpty() ? "-" : samples.get(samples.size() - 1).tick(),
                            ShipHistory.size(deck.ship()), went);
                    helper.assertTrue(now - since >= ticks && samples.size() == now - since && everyTick, "the watch missed ticks: " + facts);
                    helper.assertTrue(ShipHistory.size(deck.ship()) == ShipHistory.KEPT && samples.size() > ShipHistory.KEPT,
                            "the watch has no more than the history: " + facts);
                    helper.assertTrue(Math.abs(went - (samples.size() - 1) / 20.0) < 0.1, "the watch's samples are not the deck's motion: " + facts);
                    watch.close();
                    helper.runAfterDelay(5, () -> {
                        helper.assertTrue(watch.samples().equals(samples) && ShipHistory.latest(deck.ship()).tick() > now,
                                "a closed watch went on: " + watch.samples().size() + " samples, " + samples.size() + " when it was closed");
                        deck.remove(space);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * A body forgets a ship that has gone (i055): {@code body.ShipMotion.watch}, which every body runs each tick, first drops every ship
     * not seen within its 20-tick window. A player beside a still deck watches it for 10 ticks and has its poses; the deck removed, it
     * watches 25 ticks more and has none. The server's map is one for the whole run, so the test asks only after this one ship.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "ship_history")
    public static void aBodyForgetsAShipThatHasGone(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2_800, 230, 2_400);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 at = deck.world(deck.local(0.0, 2.0, 0.0));
                var player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
                watch(helper, player, 10, () -> {
                    int seen = com.voidreclaimer.body.ShipMotion.history(space, deck.ship());
                    deck.remove(space);
                    long gone = space.getGameTime();
                    watch(helper, player, 25, () -> {
                        int after = com.voidreclaimer.body.ShipMotion.history(space, deck.ship());
                        String facts = String.format(Locale.ROOT, "%d ticks of history while it stood; %d ticks %d game ticks after it went",
                                seen, after, space.getGameTime() - gone);
                        TestPlayers.remove(player);
                        helper.assertTrue(seen > 0, "the watching body never saw the deck, so this tests nothing: " + facts);
                        helper.assertTrue(after == 0, "a body kept a gone ship's poses: " + facts);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * A deck moved 600 blocks in one step (a jump, an orbit catch-up, {@code debug shipjump}) keeps the speed a body reads from the poses it
     * has seen of it (known issue ship-move-frame-spike): drifting at 1 block a second, it read the move spread over the window, 30 blocks a
     * tick, for a second after. The test reads the speed each tick, as a body beside the deck would, before and after the move.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "ship_history")
    public static void aDeckMovedInOneStepKeepsItsSpeed(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3_200, 230, 2_400);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(20, () -> {
                com.voidreclaimer.debug.ShipSpeed.set(deck.ship(), new Vec3(1.0, 0, 0));
                readSpeed(helper, space, deck, 25, () -> {
                    Vec3 before = readSpeed(space, deck);
                    com.voidreclaimer.debug.ShipJump.jumpBy(deck.ship(), new Vec3(600.0, 0.0, 0.0));
                    readSpeed(helper, space, deck, 3, () -> {
                        Vec3 after = readSpeed(space, deck);
                        String facts = String.format(Locale.ROOT, "%.3f %.3f %.3f blocks a tick before the move, %.3f %.3f %.3f three ticks after",
                                before.x, before.y, before.z, after.x, after.y, after.z);
                        deck.remove(space);
                        helper.assertTrue(Math.abs(before.x - 0.05) < 0.02, "the deck's drift was not read before the move, so this tests nothing: " + facts);
                        helper.assertTrue(after.distanceTo(before) < 0.02, "the move read as the deck's speed: " + facts);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** What a body reads of {@code deck}'s speed at its middle, in blocks a tick; reading it also notes the deck's pose this tick. */
    private static Vec3 readSpeed(ServerLevel space, HeldDecks.Deck deck) {
        return com.voidreclaimer.body.ShipMotion.speedAt(space, deck.ship(), deck.world(deck.local(0.0, 0.0, 0.0)));
    }

    /** Reads {@code deck}'s speed once a tick for {@code ticks} ticks, as a body beside it would see it, then {@code done}. */
    private static void readSpeed(GameTestHelper helper, ServerLevel space, HeldDecks.Deck deck, int ticks, Runnable done) {
        if (ticks <= 0) {
            done.run();
            return;
        }
        readSpeed(space, deck);
        helper.runAfterDelay(1, () -> readSpeed(helper, space, deck, ticks - 1, done));
    }

    /** {@code body.ShipMotion.watch} for {@code player} once a tick for {@code ticks} ticks, then {@code done}; a new task each tick. */
    private static void watch(GameTestHelper helper, net.minecraft.server.level.ServerPlayer player, int ticks, Runnable done) {
        if (ticks <= 0) {
            done.run();
            return;
        }
        com.voidreclaimer.body.ShipMotion.watch(player);
        helper.runAfterDelay(1, () -> watch(helper, player, ticks - 1, done));
    }
}
