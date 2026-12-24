package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.ship.AimController.Authority;
import com.voidreclaimer.ship.AimController.Request;
import com.voidreclaimer.ship.ThrustAllocator.Frame;
import com.voidreclaimer.ship.ThrustAllocator.Thruster;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.junit.jupiter.api.Test;

/**
 * Two thousand ships that lost jets, each left spinning on the spot with the RCS lock and the dampener on and nobody at the keys: how many
 * come to rest, and how many the stopping itself sends away. A change to the steering that helps the ship it was made for can hurt others; the ships here are the ones nobody drew up
 * (n1223e-idea-ship-simulator, from the model {@code one-way-turn} was checked with).
 *
 * <p>The ship is the ship scene's ({@code TestScenes.buildShip}): a keel, an engine astern, a jet each way at the bow and the stern and one
 * over and under each stub wing. The tick is the Helm's ({@code HelmBlockEntity}), on a free rigid body with every block as heavy.
 */
class DamagedShipsTest {
    private static final int SHIPS = 2_000;
    private static final int LOST = 4;
    private static final int TICKS = 600;
    private static final double TICK = AimController.TICK_SECONDS;
    /** The forces of an RCS Thruster and a Chemical Thruster by the config's defaults,. A block weighs 1. */
    private static final double JET = 40.0, ENGINE = 400.0;
    private static final double CAP = 200.0;
    /** Spinning or drifting still, in radians and blocks a second. */
    private static final double SPINS = Math.toRadians(3.0), DRIFTS = 1.0;

    /**
     * The most of the {@link #SHIPS} that may end so: 502 spun and 482 drifted when this was written (665 and 524 with the steering from
     * before {@code one-way-turn}), and ten more for another machine's rounding. Lower them when the steering gets better.
     */
    private static final int MOST_SPINNING = 512, MOST_DRIFTING = 492;

    private static final List<Vector3d> BLOCKS = new ArrayList<>();
    private static final List<Thruster> JETS = new ArrayList<>();
    private static final Thruster MAIN;

    static {
        for (int z = -3; z <= 1; z++) {
            BLOCKS.add(new Vector3d(0, 0, z));
        }
        // The Helm, the motor, the engine and the two stub wings.
        BLOCKS.addAll(List.of(new Vector3d(0, 1, 0), new Vector3d(0, 0, 2), new Vector3d(0, 0, 3), new Vector3d(-1, 0, -1), new Vector3d(1, 0, -1)));
        MAIN = new Thruster(new Vector3d(0, 0, 3), new Vector3d(0, 0, -1), ENGINE);
        for (int z : new int[] {-3, 1}) {
            jet(0, 0, z, -1, 0);
            jet(0, 0, z, 1, 0);
            jet(0, 0, z, 0, 1);
            jet(0, 0, z, 0, -1);
        }
        for (int side : new int[] {-1, 1}) {
            jet(side, 0, -1, 0, 1);
            jet(side, 0, -1, 0, -1);
        }
    }

    /** A jet on the {@code x, y} side of a block, pushing the ship the other way. */
    private static void jet(int blockX, int blockY, int blockZ, int x, int y) {
        JETS.add(new Thruster(new Vector3d(blockX + x, blockY + y, blockZ), new Vector3d(-x, -y, 0), JET));
    }

    /** One ship: what is left of it, and how it moves, in its own frame but for the drift. */
    private static final class Ship {
        final List<Thruster> thrusters;
        final Frame frame;
        final Matrix3d inverseInertia;
        final double mass;
        final Authority authority;
        final Quaterniond turned = new Quaterniond();
        final Vector3d spin;
        final Vector3d drift;

        Ship(List<Thruster> thrusters, Vector3d spin, Vector3d drift) {
            this.thrusters = thrusters;
            this.spin = spin;
            this.drift = drift;
            List<Vector3dc> blocks = new ArrayList<>(BLOCKS);
            thrusters.stream().filter(at -> at != MAIN).forEach(at -> blocks.add(at.at()));
            mass = blocks.size();
            Vector3d centre = new Vector3d();
            blocks.forEach(centre::add);
            centre.div(mass);
            double xx = 0, yy = 0, zz = 0, xy = 0, xz = 0, yz = 0;
            for (Vector3dc block : blocks) {
                Vector3d at = new Vector3d(block).sub(centre);
                xx += at.y * at.y + at.z * at.z + 1.0 / 6.0;
                yy += at.x * at.x + at.z * at.z + 1.0 / 6.0;
                zz += at.x * at.x + at.y * at.y + 1.0 / 6.0;
                xy -= at.x * at.y;
                xz -= at.x * at.z;
                yz -= at.y * at.z;
            }
            inverseInertia = new Matrix3d(xx, xy, xz, xy, yy, yz, xz, yz, zz).invert();
            frame = new Frame(new Vector3d(0, 0, -1), new Vector3d(1, 0, 0), new Vector3d(0, 1, 0), centre);
            authority = Authority.of(thrusters, frame, inverseInertia);
        }

        /** A tick with nobody at the keys, the lock and the dampener on, as {@code HelmBlockEntity} runs it. */
        void tick() {
            Vector3d along = new Quaterniond(turned).conjugate().transform(new Vector3d(drift));
            Vector3d slow = ThrustAllocator.slowAxes(along, HelmBlockEntity.TAKE_OFF_BAND);
            if (slow.lengthSquared() > 0.0) {
                Vector3d off = ThrustAllocator.stoppable(thrusters, slow, mass, TICK);
                along.add(off);
                drift.add(turned.transform(off));
            }
            spin.add(authority.restSpin(spin, frame));
            Vector3d turn = AimController.Direct.DEFAULT.torque(frame, new Request(PilotInput.NONE, 0, 0, frame.forward(), spin, true, authority));
            List<Vector3d> holds = List.of(ThrustAllocator.holdRequest(frame, PilotAxes.NONE, along, spin, true, false,
                    HelmBlockEntity.HOLD_DEADBAND, HelmBlockEntity.HOLD_RAMP)[0]);
            double[] open = ThrustAllocator.capped(thrusters, frame, new Vector3d(), turn, holds, along, CAP, HelmBlockEntity.HOLD_RAMP);
            Vector3d force = new Vector3d();
            Vector3d torque = new Vector3d();
            for (int i = 0; i < open.length; i++) {
                Vector3d push = new Vector3d(thrusters.get(i).push()).mul(open[i] * thrusters.get(i).maxForce());
                force.add(push);
                torque.add(new Vector3d(thrusters.get(i).at()).sub(frame.centreOfMass()).cross(push));
            }
            drift.add(turned.transform(force.mul(TICK / mass)));
            spin.add(inverseInertia.transform(torque).mul(TICK));
            turned.integrate(TICK, spin.x, spin.y, spin.z).normalize();
        }
    }

    private static Vector3d any(Random random, double most) {
        return new Vector3d(random.nextDouble() * 2 - 1, random.nextDouble() * 2 - 1, random.nextDouble() * 2 - 1).mul(most);
    }

    @Test
    void aShipThatLostJetsComesToRestAsOftenAsItDid() {
        Random random = new Random(20_261_223L);
        int spinning = 0;
        int drifting = 0;
        for (int n = 0; n < SHIPS; n++) {
            List<Thruster> left = new ArrayList<>(JETS);
            Collections.shuffle(left, random);
            left = new ArrayList<>(left.subList(LOST, left.size()));
            left.add(MAIN);
            Ship ship = new Ship(left, any(random, 1.0), new Vector3d());
            for (int i = 0; i < TICKS; i++) {
                ship.tick();
            }
            assertTrue(ship.spin.isFinite() && ship.drift.isFinite(), "ship " + n + " is out of numbers");
            spinning += ship.spin.length() > SPINS ? 1 : 0;
            drifting += ship.drift.length() > DRIFTS ? 1 : 0;
        }
        String found = "of " + SHIPS + " ships with " + LOST + " jets lost, after 30 s " + spinning + " spin and " + drifting + " drift; at most "
                + MOST_SPINNING + " and " + MOST_DRIFTING + " did";
        assertTrue(spinning <= MOST_SPINNING, found);
        assertTrue(drifting <= MOST_DRIFTING, found);
    }
}
