package com.voidreclaimer.blackhole;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.dust.DustBend;
import com.voidreclaimer.network.BlackHoleNearPayload;
import com.voidreclaimer.space.OrbitMath;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** What a black hole pulls a body by each tick (black holes Phase 2), on the starting numbers of a small one: edge 8, reach 20 edges. */
class BlackHoleGravityTest {
    private static final double EPS = 1.0E-9;
    private static final double EDGE = 8.0;
    private static final double GM = OrbitMath.strength(EDGE);
    private static final double REACH = OrbitMath.REACH * EDGE;

    @Test
    void itIsTheOrbitPullOverOneTickInBlocksATick() {
        Vec3 at = new Vec3(40, 3, -20);
        Vec3 expected = OrbitMath.pull(Vec3.ZERO, at, GM, REACH, 1.0 / 20.0).scale(1.0 / 20.0);
        Vec3 pull = BlackHoleGravity.perTick(Vec3.ZERO, EDGE, GM, REACH, at);
        assertEquals(expected.x, pull.x, EPS);
        assertEquals(expected.y, pull.y, EPS);
        assertEquals(expected.z, pull.z, EPS);
    }

    @Test
    void atThePointOfNoReturnItIsAStarterDronesThrust() {
        Vec3 pull = BlackHoleGravity.perTick(Vec3.ZERO, EDGE, GM, REACH, new Vec3(OrbitMath.NO_RETURN * EDGE, 0, 0));
        assertEquals(-OrbitMath.ESCAPE_THRUST / 400.0, pull.x, EPS, "12 blocks a second squared, in blocks a tick each tick");
        assertEquals(0.0, pull.y, EPS);
        assertEquals(0.0, pull.z, EPS);
    }

    /**
     * The client's dust bend gives a state equal between two holes it was told of only when it answers alike for every point, so the
     * scanner's kept cloud meshes are made again whenever the bend changes: a hole that bends nowhere (not near, the made-up one, no reach)
     * gives {@code NONE}.
     */
    @Test
    void theClientsBendStateIsEqualOnlyWhileItsAnswersAre() {
        List<BlackHoleNearPayload> holes = new ArrayList<>();
        for (Vec3 centre : new Vec3[] {new Vec3(0, 0, 0), new Vec3(120, -40, 0)}) {
            for (double reach : new double[] {0.0, 160.0, 240.0}) {
                for (double edge : new double[] {0.0, EDGE}) {
                    for (double strength : new double[] {GM, 2 * GM}) {
                        holes.add(new BlackHoleNearPayload(centre.x, centre.y, centre.z, edge, strength, reach, 2.0));
                    }
                }
            }
        }
        Random random = new Random(11L);
        List<Vec3> points = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            points.add(new Vec3(random.nextDouble() * 600 - 240, random.nextDouble() * 600 - 340, random.nextDouble() * 600 - 300));
        }
        Supplier<BlackHoleNearPayload> wasHole = BlackHoleGravity.clientHole;
        BooleanSupplier wasMadeUp = BlackHoleGravity.clientHoleMadeUp;
        DustBend.Source source = BlackHoleGravity.bendSource(true);
        try {
            List<Object> states = new ArrayList<>();
            List<List<DustBend.Hole>> answers = new ArrayList<>();
            for (BlackHoleNearPayload hole : holes) {
                for (boolean madeUp : new boolean[] {false, true}) {
                    BlackHoleGravity.clientHole = () -> hole;
                    BlackHoleGravity.clientHoleMadeUp = () -> madeUp;
                    states.add(source.state());
                    answers.add(points.stream().map(source::at).toList());
                    if (states.getLast() == DustBend.Source.NONE) {
                        assertTrue(answers.getLast().stream().allMatch(java.util.Objects::isNull), "NONE, yet it bends: " + hole + ", made up " + madeUp);
                    }
                }
            }
            for (int a = 0; a < states.size(); a++) {
                for (int b = 0; b < states.size(); b++) {
                    if (states.get(a).equals(states.get(b))) {
                        assertEquals(answers.get(a), answers.get(b), "equal states " + states.get(a) + ", yet the bends differ");
                    }
                }
            }
        } finally {
            BlackHoleGravity.clientHole = wasHole;
            BlackHoleGravity.clientHoleMadeUp = wasMadeUp;
        }
    }

    @Test
    void noneInsideTheEdgeOrBeyondTheReach() {
        assertEquals(Vec3.ZERO, BlackHoleGravity.perTick(Vec3.ZERO, EDGE, GM, REACH, new Vec3(EDGE - 0.1, 0, 0)));
        assertEquals(Vec3.ZERO, BlackHoleGravity.perTick(Vec3.ZERO, EDGE, GM, REACH, new Vec3(0, 0, REACH + 0.1)));
    }
}
