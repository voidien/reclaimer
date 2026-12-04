package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.space.ModDimensions;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import java.util.ArrayList;
import java.util.List;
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
 * How Sable moves a slow ship, before asteroids drift as ships (the owner's call of 2026-11-05). SpaceSimulation's notes claimed slow
 * motion is lost to single precision. Measured here (results in PROGRESS.md, "Sable precision"): a ship's move along a line is rounded to
 * steps that grow with its distance from the world's origin, so far out a slow ship doesn't move at all; its turning is not affected; and a
 * ship slower than about a tenth of a block or a radian a second falls asleep after two seconds. The bench drifts a small ship at a range of
 * speeds at each of several distances, and spins one far out, one at a time (built, left to rest, pushed, as ships are in play), and logs
 * for each how far it went against how far it should have and how even its steps were. Runs only when named, or with the term
 * {@code bench}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShipPrecisionGameTests {
    private ShipPrecisionGameTests() {}

    private static final int REST = 20;
    private static final int TICKS = 100;
    /** Distances from the origin along x, in blocks; z is 0. */
    private static final int[] DISTANCES = {1_000, 5_000, 50_000, 315_000};
    /** Drifts in blocks a second, as Sable takes speeds. */
    /** The fastest goes 40 blocks in the run, inside the area kept ticking: a ship removed beyond it is not there to remove. */
    private static final double[] DRIFTS = {0.1, 0.5, 1.0, 4.0, 8.0};
    /** Spins in radians a second, at the farthest distance; each stays under half a turn. */
    private static final double[] SPINS = {0.05, 0.2, 0.5};

    private record Case(BlockPos at, double drift, double spin) {}

    private static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }

    @GameTest(template = "empty", timeoutTicks = 6000, batch = "ship_precision_bench")
    public static void shipPrecisionBench(GameTestHelper helper) {
        ServerLevel space = space(helper);
        List<Case> cases = new ArrayList<>();
        for (int distance : DISTANCES) {
            for (double drift : DRIFTS) {
                cases.add(new Case(new BlockPos(distance, 230, 0), drift, 0.0));
            }
        }
        BlockPos far = new BlockPos(DISTANCES[DISTANCES.length - 1], 230, 0);
        for (double spin : SPINS) {
            cases.add(new Case(far, 0.0, spin));
        }
        held(helper, space, 0, () -> run(helper, space, cases, 0, new ArrayList<>()));
    }

    /** Keeps an area ticking at each distance for the whole bench, one inside the next. */
    private static void held(GameTestHelper helper, ServerLevel space, int index, Runnable body) {
        if (index >= DISTANCES.length) {
            body.run();
            return;
        }
        TestAreas.inEntityTickingArea(helper, space, new BlockPos(DISTANCES[index], 230, 0), 3, () -> held(helper, space, index + 1, body));
    }

    private static void run(GameTestHelper helper, ServerLevel space, List<Case> cases, int index, List<String> lines) {
        if (index >= cases.size()) {
            lines.forEach(line -> VoidReclaimer.LOGGER.info("PRECISION {}", line));
            helper.succeed();
            return;
        }
        Case each = cases.get(index);
        HeldDecks.Deck deck = HeldDecks.build(space, each.at(), 2, new Quaterniond(), (level, top) -> {});
        helper.runAfterDelay(REST, () -> {
            RigidBodyHandle handle = RigidBodyHandle.of(deck.ship());
            if (each.drift() > 0) {
                // As `debug shipspeed` does it: an impulse through the centre of mass.
                com.voidreclaimer.debug.ShipSpeed.set(deck.ship(), new Vec3(each.drift(), 0, 0));
            } else {
                handle.addLinearAndAngularVelocity(new Vector3d(), new Vector3d(0, each.spin(), 0));
            }
            List<Double> along = new ArrayList<>();
            Quaterniond start = new Quaterniond(deck.ship().logicalPose().orientation());
            sample(helper, 0, deck, each.drift() > 0, start, along, () -> {
                boolean drifting = each.drift() > 0;
                double expected = (drifting ? each.drift() : each.spin()) / 20.0;
                double min = Double.MAX_VALUE;
                double max = 0.0;
                for (int i = 1; i < along.size(); i++) {
                    double step = along.get(i) - along.get(i - 1);
                    min = Math.min(min, step);
                    max = Math.max(max, step);
                }
                double went = along.get(along.size() - 1) - along.get(0);
                boolean gone = deck.ship().isRemoved();
                lines.add(String.format(Locale.ROOT, "%s %.2f %s at %d blocks out: went %.4f of %.4f (%.0f%%), steps %.6f to %.6f a tick (should be %.6f)%s",
                        drifting ? "drift" : "spin", drifting ? each.drift() : each.spin(), drifting ? "b/s" : "rad/s", each.at().getX(), went,
                        expected * TICKS, 100.0 * went / (expected * TICKS), min, max, expected, gone ? "; the ship was gone by the end" : ""));
                // A ship that went past the loaded ground may be gone already, and isn't there to remove.
                if (!gone) {
                    deck.remove(space);
                }
                helper.runAfterDelay(5, () -> run(helper, space, cases, index + 1, lines));
            });
        });
    }

    /** Samples the ship once a tick, for {@link #TICKS} ticks: how far a block of it has gone along x, or how far it has turned. */
    private static void sample(GameTestHelper helper, int tick, HeldDecks.Deck deck, boolean drifting, Quaterniond start, List<Double> along, Runnable done) {
        along.add(drifting ? deck.world(deck.top()).x : Math.toRadians(HeldDecks.turnedSince(deck, start)));
        if (tick >= TICKS) {
            done.run();
            return;
        }
        helper.runAfterDelay(1, () -> sample(helper, tick + 1, deck, drifting, start, along, done));
    }
}
