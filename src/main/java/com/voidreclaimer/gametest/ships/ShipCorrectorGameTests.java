package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.ship.motion.ShipHistory;
import com.voidreclaimer.space.ModDimensions;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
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
 * The precision corrector ({@code ship.motion.ShipPrecision}), 315,000 blocks from the origin, where Sable alone moves no ship slower
 * than 8 blocks a second (`shipPrecisionBench`): a slow ship goes its whole way in even steps, still stops against a wall, keeps pace
 * while it speeds up, and keeps its spin.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShipCorrectorGameTests {
    private ShipCorrectorGameTests() {}

    private static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }

    /** Builds a deck at {@code pos}, lets it rest, then runs {@code test} with it. */
    private static void withDeck(GameTestHelper helper, BlockPos pos, java.util.function.Consumer<HeldDecks.Deck> test) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 3, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(20, () -> test.accept(deck));
        });
    }

    private static void ticks(GameTestHelper helper, int at, int count, IntConsumer each, Runnable done) {
        if (at >= count) {
            done.run();
            return;
        }
        each.accept(at);
        helper.runAfterDelay(1, () -> ticks(helper, at + 1, count, each, done));
    }

    private static String stepsOf(List<Double> along) {
        double min = Double.MAX_VALUE, max = 0.0;
        for (int i = 1; i < along.size(); i++) {
            double step = along.get(i) - along.get(i - 1);
            min = Math.min(min, step);
            max = Math.max(max, step);
        }
        return String.format(Locale.ROOT, "steps %.5f to %.5f", min, max);
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_corrector_slow")
    public static void aSlowShipFarOutGoesItsWholeWay(GameTestHelper helper) {
        withDeck(helper, new BlockPos(315_000, 230, 0), deck -> {
            ShipSpeed.set(deck.ship(), new Vec3(0.5, 0, 0));
            List<Double> along = new ArrayList<>();
            ticks(helper, 0, 101, tick -> along.add(deck.world(deck.top()).x), () -> {
                double went = along.get(along.size() - 1) - along.get(0);
                double min = Double.MAX_VALUE, max = 0.0;
                for (int i = 1; i < along.size(); i++) {
                    min = Math.min(min, along.get(i) - along.get(i - 1));
                    max = Math.max(max, along.get(i) - along.get(i - 1));
                }
                String facts = String.format(Locale.ROOT, "went %.4f of 2.5000, %s (should be 0.025)", went, stepsOf(along));
                VoidReclaimer.LOGGER.info("CORRECTOR slow: {}", facts);
                helper.assertTrue(Math.abs(went - 2.5) <= 0.025, "a slow ship far out did not go its whole way: " + facts);
                helper.assertTrue(min >= 0.9 * 0.025 && max <= 1.1 * 0.025, "a slow ship far out went in uneven steps: " + facts);
                deck.remove(space(helper));
                helper.succeed();
            });
        });
    }

    private static final int WALL = 8;

    /** A wall of stone in the ship's way: the corrector keeps the place a contact gives, so the ship stops at the wall, not in it. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_corrector_wall")
    public static void aShipFarOutStillStopsAtAWall(GameTestHelper helper) {
        BlockPos pos = new BlockPos(315_200, 230, 0);
        ServerLevel space = space(helper);
        // Eight blocks out: the deck's own building clears six around it.
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(WALL, -3, -3), pos.offset(WALL, 3, 3))) {
            space.setBlock(at, Blocks.STONE.defaultBlockState(), 3);
        }
        withDeck(helper, pos, deck -> {
            ShipSpeed.set(deck.ship(), new Vec3(1.0, 0, 0));
            ticks(helper, 0, 160, tick -> {}, () -> {
                // The deck's east edge is 2.5 blocks east of its middle block's centre; the wall's face is at the block's west side.
                double edge = deck.world(deck.top()).x + 2.5;
                double face = pos.getX() + WALL;
                String facts = String.format(Locale.ROOT, "the deck's edge is at %.3f, the wall's face at %.1f", edge, face);
                VoidReclaimer.LOGGER.info("CORRECTOR wall: {}", facts);
                helper.assertTrue(edge <= face + 0.05, "the ship went into the wall: " + facts);
                helper.assertTrue(edge >= face - 0.5, "the ship never reached the wall: " + facts);
                deck.remove(space);
                for (BlockPos at : BlockPos.betweenClosed(pos.offset(WALL, -3, -3), pos.offset(WALL, 3, 3))) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
                helper.succeed();
            });
        });
    }

    /** Speeding up by a block a second, each second: it goes as far as its speeds add up to. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_corrector_accel")
    public static void anAcceleratingShipFarOutKeepsItsPace(GameTestHelper helper) {
        withDeck(helper, new BlockPos(315_400, 230, 0), deck -> {
            double startX = deck.world(deck.top()).x;
            double[] expected = {0.0};
            ticks(helper, 0, 100, tick -> {
                double speed = (tick + 1) / 20.0;
                ShipSpeed.set(deck.ship(), new Vec3(speed, 0, 0));
                expected[0] += speed / 20.0;
            }, () -> helper.runAfterDelay(1, () -> {
                // The last speed set ran for the tick this waited too.
                expected[0] += 100 / 20.0 / 20.0;
                double went = deck.world(deck.top()).x - startX;
                String facts = String.format(Locale.ROOT, "went %.4f of %.4f", went, expected[0]);
                VoidReclaimer.LOGGER.info("CORRECTOR accel: {}", facts);
                helper.assertTrue(Math.abs(went - expected[0]) <= 0.02 * expected[0], "a ship speeding up far out lost pace: " + facts);
                deck.remove(space(helper));
                helper.succeed();
            }));
        });
    }

    /** A drifting ship sent fifty blocks on (a command, a mod) stays where it was sent: the corrector starts again from there. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_corrector_sent")
    public static void aShipSentElsewhereStaysThere(GameTestHelper helper) {
        withDeck(helper, new BlockPos(315_800, 230, 0), deck -> {
            ShipSpeed.set(deck.ship(), new Vec3(0.5, 0, 0));
            helper.runAfterDelay(10, () -> {
                var pose = deck.ship().logicalPose();
                var at = pose.position();
                RigidBodyHandle.of(deck.ship()).teleport(new Vector3d(at.x(), at.y(), at.z() + 20.0), new Quaterniond(pose.orientation()));
                Vec3 sent = deck.world(deck.top());
                helper.runAfterDelay(20, () -> {
                    Vec3 now = deck.world(deck.top());
                    String facts = String.format(Locale.ROOT, "sent to z %.3f, now at z %.3f and x %.3f on from %.3f", sent.z, now.z, now.x, sent.x);
                    VoidReclaimer.LOGGER.info("CORRECTOR sent: {}", facts);
                    helper.assertTrue(Math.abs(now.z - sent.z) <= 0.01, "the corrector pulled a ship back from where it was sent: " + facts);
                    helper.assertTrue(Math.abs(now.x - sent.x - 0.5) <= 0.02, "the ship lost its drift after it was sent: " + facts);
                    deck.remove(space(helper));
                    helper.succeed();
                });
            });
        });
    }

    /** Drifting at a block a second and turning at half a radian a second: both kept, and the turning untouched by the corrector. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_corrector_spin")
    public static void aDriftingSpinningShipFarOutKeepsBoth(GameTestHelper helper) {
        withDeck(helper, new BlockPos(315_600, 230, 0), deck -> {
            ShipSpeed.set(deck.ship(), new Vec3(1.0, 0, 0));
            RigidBodyHandle.of(deck.ship()).addLinearAndAngularVelocity(new Vector3d(), new Vector3d(0, 0.5, 0));
            Vec3 start = ShipHistory.centreOfMass(deck.ship());
            Quaterniond turn = new Quaterniond(deck.ship().logicalPose().orientation());
            ticks(helper, 0, 100, tick -> {}, () -> {
                double went = ShipHistory.centreOfMass(deck.ship()).subtract(start).length();
                double turned = Math.toRadians(HeldDecks.turnedSince(deck, turn));
                var spin = RigidBodyHandle.of(deck.ship()).getAngularVelocity().length();
                String facts = String.format(Locale.ROOT, "the centre went %.4f of 5.0000, turned %.4f of 2.5000 rad, spinning at %.4f rad/s", went, turned, spin);
                VoidReclaimer.LOGGER.info("CORRECTOR spin: {}", facts);
                helper.assertTrue(Math.abs(went - 5.0) <= 0.05, "a drifting, spinning ship far out lost its drift: " + facts);
                helper.assertTrue(Math.abs(turned - 2.5) <= 0.05 && Math.abs(spin - 0.5) <= 0.01, "the corrector upset its turning: " + facts);
                deck.remove(space(helper));
                helper.succeed();
            });
        });
    }
}
