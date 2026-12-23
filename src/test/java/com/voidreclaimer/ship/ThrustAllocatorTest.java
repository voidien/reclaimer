package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.ship.ThrustAllocator.Frame;
import com.voidreclaimer.ship.ThrustAllocator.Thruster;
import java.util.List;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class ThrustAllocatorTest {
    private static final double EPS = 1e-9;
    /** A ship facing -Z (north), right is +X... no: right of a ship facing north is east, +X. Up is +Y. */
    private static final Frame FRAME = new Frame(new Vector3d(0, 0, -1), new Vector3d(1, 0, 0), new Vector3d(0, 1, 0), new Vector3d(0, 0, 0));

    private static Thruster at(double x, double y, double z, double px, double py, double pz) {
        return new Thruster(new Vector3d(x, y, z), ThrustAllocator.unit(px, py, pz), 100);
    }

    private static PilotInput keys(String held) {
        return PilotInput.of(held.contains("W"), held.contains("S"), held.contains("D"), held.contains("A"), held.contains("space"),
                held.contains("shift"), held.contains("E"), held.contains("Q"), held.contains("up"), held.contains("down"),
                held.contains("left"), held.contains("right"));
    }

    @Test
    void nothingHeldOpensNothing() {
        List<Thruster> ship = List.of(at(0, 0, 2, 0, 0, -1), at(0, 0, -2, 0, 0, 1));
        assertArrayEquals(new double[] {0, 0}, ThrustAllocator.throttles(ship, FRAME, PilotInput.NONE));
    }

    @Test
    void forwardOpensTheRearThrusterOnly() {
        // One thruster at the stern pushing forward (-Z), one at the bow pushing back.
        List<Thruster> ship = List.of(at(0, 0, 2, 0, 0, -1), at(0, 0, -2, 0, 0, 1));
        assertArrayEquals(new double[] {1, 0}, ThrustAllocator.throttles(ship, FRAME, keys("W")), EPS);
        assertArrayEquals(new double[] {0, 1}, ThrustAllocator.throttles(ship, FRAME, keys("S")), EPS);
    }

    @Test
    void aThrusterAtAnAngleOpensInProportion() {
        // Pushing forward-and-right at 45 degrees: half-useful for forward, and W+D together use it fully.
        List<Thruster> ship = List.of(at(0, 0, 0, 1, 0, -1));
        assertEquals(Math.sqrt(0.5), ThrustAllocator.throttles(ship, FRAME, keys("W"))[0], EPS);
        assertEquals(1.0, ThrustAllocator.throttles(ship, FRAME, keys("W D"))[0], EPS);
        assertEquals(0.0, ThrustAllocator.throttles(ship, FRAME, keys("A"))[0], EPS, "it would push the wrong way");
    }

    @Test
    void yawUsesTheSideJetsAtTheEnds() {
        // Two RCS jets at the bow (z=-3): one pushes right, one pushes left. Yaw left = torque about +Y.
        // Lever (0,0,-3) x push (1,0,0) = (0*0-(-3)*0, (-3)*1-0*0, 0) = (0,-3,0): torque about -Y, that is yaw right.
        Thruster bowRight = at(0, 0, -3, 1, 0, 0);
        Thruster bowLeft = at(0, 0, -3, -1, 0, 0);
        List<Thruster> ship = List.of(bowRight, bowLeft);
        assertArrayEquals(new double[] {0, 1}, ThrustAllocator.throttles(ship, FRAME, keys("left")), EPS);
        assertArrayEquals(new double[] {1, 0}, ThrustAllocator.throttles(ship, FRAME, keys("right")), EPS);
    }

    @Test
    void pitchAndRollOpenTheJetsThatTurnTheShipThatWay() {
        // Pushing the bow up raises the nose, whatever the signs say. Pushing the right wing up rolls left.
        Thruster bowUp = at(0, 0, -3, 0, 1, 0);
        Thruster wingUp = at(3, 0, 0, 0, 1, 0);
        List<Thruster> ship = List.of(bowUp, wingUp);
        assertArrayEquals(new double[] {1, 0}, ThrustAllocator.throttles(ship, FRAME, keys("up")), EPS, "arrow up opens the jet under the bow");
        assertArrayEquals(new double[] {0, 0}, ThrustAllocator.throttles(ship, FRAME, keys("down")), EPS, "nothing here pushes the bow down");
        assertArrayEquals(new double[] {0, 1}, ThrustAllocator.throttles(ship, FRAME, keys("Q")), EPS, "Q opens the jet under the right wing");
        assertArrayEquals(new double[] {0, 0}, ThrustAllocator.throttles(ship, FRAME, keys("E")), EPS, "nothing here rolls right");
    }

    @Test
    void theHudSaysTheTurnsTheShipCanReallyMake() {
        double[] coverage = ThrustAllocator.rotationCoverage(List.of(at(0, 0, -3, 0, 1, 0), at(3, 0, 0, 0, 1, 0)), FRAME);
        assertEquals(1.0, coverage[1], EPS, "roll left");
        assertEquals(0.0, coverage[0], EPS, "roll right");
        assertEquals(1.0, coverage[2], EPS, "nose up");
        assertEquals(0.0, coverage[3], EPS, "nose down");
    }

    @Test
    void theCentreOfMassMattersForTurning() {
        // The same jet turns the other way when the centre of mass is on the other side of it.
        Thruster jet = at(0, 0, -3, 1, 0, 0);
        Frame behind = new Frame(FRAME.forward(), FRAME.right(), FRAME.up(), new Vector3d(0, 0, 3));
        Frame ahead = new Frame(FRAME.forward(), FRAME.right(), FRAME.up(), new Vector3d(0, 0, -6));
        boolean turnsRightWhenBehind = ThrustAllocator.throttles(List.of(jet), behind, keys("right"))[0] > 0;
        boolean turnsRightWhenAhead = ThrustAllocator.throttles(List.of(jet), ahead, keys("right"))[0] > 0;
        assertTrue(turnsRightWhenBehind != turnsRightWhenAhead);
    }

    @Test
    void coverageReportsWhatTheShipCannotDo() {
        List<Thruster> ship = List.of(at(0, 0, 2, 0, 0, -1));  // only a main engine
        double[] move = ThrustAllocator.translationCoverage(ship, FRAME);
        assertEquals(1.0, move[0], EPS, "forward");
        assertEquals(0.0, move[1], EPS, "no reverse");
        assertEquals(0.0, move[2] + move[3] + move[4] + move[5], EPS, "no strafe or lift");
        double[] turn = ThrustAllocator.rotationCoverage(ship, FRAME);
        assertEquals(0.0, turn[0] + turn[1] + turn[2] + turn[3] + turn[4] + turn[5], EPS, "a centred engine turns nothing");
    }

    @Test
    void theStrongestPushIsTheBestWayAllTogether() {
        // Two main engines forward, one weaker retro, one lift jet tilted half up and half forward.
        Thruster lift = new Thruster(new Vector3d(0, -1, 0), ThrustAllocator.unit(0, 1, -1), 60);
        List<Thruster> ship = List.of(at(1, 0, 2, 0, 0, -1), at(-1, 0, 2, 0, 0, -1), new Thruster(new Vector3d(0, 0, -2), ThrustAllocator.unit(0, 0, 1), 50), lift);
        assertEquals(200.0 + 60.0 * Math.sqrt(0.5), ThrustAllocator.strongestPush(ship, FRAME), EPS,
                "forward: both mains and the tilted jet's forward share, the retro adding nothing");
        assertEquals(50.0, ThrustAllocator.strongestPush(List.of(ship.get(2)), FRAME), EPS, "a retro alone pushes back");
        assertEquals(0.0, ThrustAllocator.strongestPush(List.of(), FRAME), EPS, "no thrusters, no push");
        assertEquals(0.0, ThrustAllocator.strongestPush(List.of(new Thruster(new Vector3d(), ThrustAllocator.unit(0, 0, -1), 0)), FRAME), EPS,
                "a dry thruster pushes nothing");
    }

    @Test
    void theReadoutsAccelerationIsThePushOverTheMass() {
        assertEquals(4.0, HelmBlockEntity.acceleration(200.0, 50.0), EPS);
        assertEquals(0.0, HelmBlockEntity.acceleration(200.0, 0.0), EPS, "no mass known: none");
        assertEquals(0.0, HelmBlockEntity.acceleration(200.0, Double.NaN), EPS, "a mass that is not a number: none");
    }

    @Test
    void inputCodecRoundTrips() {
        for (int bits = 0; bits < 1 << 12; bits += 37) {
            PilotInput in = new PilotInput((short) bits);
            io.netty.buffer.ByteBuf buf = io.netty.buffer.Unpooled.buffer();
            PilotInput.STREAM_CODEC.encode(buf, in);
            assertEquals(in, PilotInput.STREAM_CODEC.decode(buf));
        }
        PilotInput all = keys("W D space E up left");
        assertEquals(1, all.surge());
        assertEquals(1, all.sway());
        assertEquals(1, all.heave());
        assertEquals(1, all.roll());
        assertEquals(1, all.pitch());
        assertEquals(1, all.yaw());
        assertEquals(-1, keys("S A shift Q down right").yaw());
    }

    /** JOML's equals is exact, and a cross product can give -0.0: compare within a tolerance. */
    private static void assertVec(double x, double y, double z, Vector3d actual, String what) {
        assertTrue(actual.distance(x, y, z) < EPS, what + ": expected (" + x + ", " + y + ", " + z + ") but was " + actual);
    }

    @Test
    void theHelmsAxesFollowTheChair() {
        Vector3d[] north = HelmBlockEntity.axes(net.minecraft.core.Direction.NORTH);
        assertVec(0, 0, -1, north[0], "forward");
        assertVec(1, 0, 0, north[1], "right of north is east");
        assertVec(0, 1, 0, north[2], "up");
        assertVec(0, 0, 1, HelmBlockEntity.axes(net.minecraft.core.Direction.EAST)[1], "right of east is south (+Z)");
        assertVec(-1, 0, 0, HelmBlockEntity.axes(net.minecraft.core.Direction.SOUTH)[1], "right of south is west");
        assertVec(0, 0, -1, HelmBlockEntity.axes(net.minecraft.core.Direction.WEST)[1], "right of west is north");
    }

    @Test
    void swayOpensTheJetOnThePilotsRight() {
        // Chair north. A jet on the keel pushing east: D (sway right) opens it, A does not.
        Vector3d[] a = HelmBlockEntity.axes(net.minecraft.core.Direction.NORTH);
        Frame frame = new Frame(a[0], a[1], a[2], new Vector3d(0.5, 0.5, 0.5));
        Thruster eastJet = new Thruster(new Vector3d(0.5, 0.5, 0.5), new Vector3d(1, 0, 0), 40);
        assertEquals(1.0, ThrustAllocator.throttles(List.of(eastJet), frame, keys("D"))[0], EPS);
        assertEquals(0.0, ThrustAllocator.throttles(List.of(eastJet), frame, keys("A"))[0], EPS);
    }

    @Test
    void theTestShipsBowJetYawsRight() {
        // The Aeronautics test ship: chair north, an RCS jet 4 blocks ahead of the Helm pushing east (facing west).
        Vector3d[] a = HelmBlockEntity.axes(net.minecraft.core.Direction.NORTH);
        Frame frame = new Frame(a[0], a[1], a[2], new Vector3d(0.5, 0.5, 0.5));
        Thruster bowJet = new Thruster(new Vector3d(0.5, 0.5, -3.5), new Vector3d(1, 0, 0), 40);
        assertEquals(1.0, ThrustAllocator.throttles(List.of(bowJet), frame, keys("right"))[0], EPS, "yaw right opens it");
        assertEquals(0.0, ThrustAllocator.throttles(List.of(bowJet), frame, keys("left"))[0], EPS, "yaw left would turn the wrong way");
    }

    @Test
    void theDampenerAsksForTheOppositeOfTheVelocityWhereNoKeyIsHeld() {
        // Drifting forward (-Z) and up: ask for back and down. The pilot holds nothing.
        Vector3d[] hold = ThrustAllocator.holdRequest(FRAME, PilotInput.NONE, new Vector3d(0, 1, -2), new Vector3d(), true, true, 0.05, 1.0);
        assertEquals(new Vector3d(0, -1, 1), hold[0], "force against the drift");
        assertEquals(new Vector3d(0, 0, 0), hold[1], "no spin, no torque");
    }

    @Test
    void aHeldKeyOwnsItsAxisSoTheHoldLeavesItAlone() {
        // Drifting forward while holding W: no braking along forward, but a sideways drift is still countered.
        Vector3d[] hold = ThrustAllocator.holdRequest(FRAME, keys("W"), new Vector3d(1, 0, -2), new Vector3d(), true, true, 0.05, 1.0);
        assertEquals(new Vector3d(-1, 0, 0), hold[0]);
    }

    @Test
    void theRcsLockCountersSpinAndTheDeadbandIgnoresACrawl() {
        Vector3d[] hold = ThrustAllocator.holdRequest(FRAME, PilotInput.NONE, new Vector3d(), new Vector3d(0, 2, 0), true, true, 0.05, 1.0);
        assertEquals(new Vector3d(0, -1, 0), hold[1], "torque against a yaw spin");
        // Below the ramp the hold eases off: half the ramp spin asks for half the torque, and the throttle follows.
        Vector3d[] gentle = ThrustAllocator.holdRequest(FRAME, PilotInput.NONE, new Vector3d(), new Vector3d(0, 0.5, 0), true, true, 0.05, 1.0);
        assertEquals(new Vector3d(0, -0.5, 0), gentle[1], "half the ramp, half the torque");
        List<Thruster> bowJet = List.of(at(0, 0, -2, 1, 0, 0));
        assertArrayEquals(new double[] {0.5}, ThrustAllocator.throttles(bowJet, FRAME, gentle[0], gentle[1]), EPS);
        Vector3d[] still = ThrustAllocator.holdRequest(FRAME, PilotInput.NONE, new Vector3d(0.01, 0, 0), new Vector3d(0, 0.01, 0), true, true, 0.05, 1.0);
        assertEquals(new Vector3d(), still[0]);
        assertEquals(new Vector3d(), still[1]);
    }

    @Test
    void holdsOffAskForNothing() {
        Vector3d[] hold = ThrustAllocator.holdRequest(FRAME, PilotInput.NONE, new Vector3d(0, 0, -2), new Vector3d(0, 1, 0), false, false, 0.05, 1.0);
        assertEquals(new Vector3d(), hold[0]);
        assertEquals(new Vector3d(), hold[1]);
    }

    @Test
    void aHoldRequestOpensTheThrusterThatBrakes() {
        // Drifting forward (-Z); the stern thruster pushes forward, the bow thruster pushes back: braking opens the bow one.
        List<Thruster> ship = List.of(at(0, 0, 2, 0, 0, -1), at(0, 0, -2, 0, 0, 1));
        Vector3d[] hold = ThrustAllocator.holdRequest(FRAME, PilotInput.NONE, new Vector3d(0, 0, -2), new Vector3d(), true, false, 0.05, 1.0);
        assertArrayEquals(new double[] {0, 1}, ThrustAllocator.throttles(ship, FRAME, hold[0], hold[1]), EPS);
    }

    @Test
    void aJetThatBrakesTheDriftButFeedsTheSpinStaysShut() {
        // Drifting right (+X) and spinning +Y. Four side jets: at the bow (-Z) and the stern (+Z), pushing west (-X) and east.
        // A bow jet pushing west brakes the drift but its torque is +Y, the spin's own way; the stern jet pushing west
        // brakes the drift and turns -Y: only the stern one opens.
        List<Thruster> ship = List.of(at(1, 0, -2, -1, 0, 0), at(-1, 0, -2, 1, 0, 0), at(1, 0, 2, -1, 0, 0), at(-1, 0, 2, 1, 0, 0));
        Vector3d[] hold = ThrustAllocator.holdRequest(FRAME, PilotInput.NONE, new Vector3d(2, 0, 0), new Vector3d(0, 1, 0), true, true, 0.05, 1.0);
        assertArrayEquals(new double[] {0, 0, 1, 0}, ThrustAllocator.throttles(ship, FRAME, hold[0], hold[1]), EPS);
        // Once the drift is gone, the pure yaw pair opens: bow east and stern west.
        hold = ThrustAllocator.holdRequest(FRAME, PilotInput.NONE, new Vector3d(), new Vector3d(0, 1, 0), true, true, 0.05, 1.0);
        assertArrayEquals(new double[] {0, 1, 1, 0}, ThrustAllocator.throttles(ship, FRAME, hold[0], hold[1]), EPS);
    }

    @Test
    void atTheCapTheKeysStopAddingSpeedAndStillSteer() {
        Vector3d velocity = new Vector3d(0, 0, -100);
        Vector3d forward = new Vector3d(0, 0, -1);
        assertEquals(0.0, ThrustAllocator.underCap(forward, velocity, 100).length(), EPS);
        Vector3d sideways = ThrustAllocator.underCap(new Vector3d(1, 0, -1), velocity, 100);
        assertEquals(1.0, sideways.x, EPS);
        assertEquals(0.0, sideways.z, EPS);
        assertEquals(1.0, ThrustAllocator.underCap(new Vector3d(0, 0, 1), velocity, 100).z, EPS, "braking is always allowed");
        assertEquals(1.0, ThrustAllocator.underCap(forward, new Vector3d(0, 0, -99), 100).length(), EPS, "under the cap");
    }

    @Test
    void overTheCapThePushBackEasesOffOnTheWayDown() {
        assertEquals(0.0, ThrustAllocator.overCap(new Vector3d(0, 0, -100), 100, 1).length(), EPS);
        assertEquals(1.0, ThrustAllocator.overCap(new Vector3d(0, 0, -103), 100, 1).z, EPS);
        assertEquals(0.5, ThrustAllocator.overCap(new Vector3d(0, 0, -100.5), 100, 1).z, EPS);
    }

    @Test
    void aKeyFadesOutOverTheLastOfTheCap() {
        Vector3d forward = new Vector3d(0, 0, -1);
        assertEquals(1.0, ThrustAllocator.underCap(forward, new Vector3d(0, 0, -90), 100, 4).length(), 1e-9, "well under it, all of it");
        assertEquals(0.5, ThrustAllocator.underCap(forward, new Vector3d(0, 0, -98), 100, 4).length(), 1e-9, "half way up the ramp, half of it");
        assertEquals(0.0, ThrustAllocator.underCap(forward, new Vector3d(0, 0, -100), 100, 4).length(), 1e-9, "at the cap, none");
        assertEquals(1.0, ThrustAllocator.underCap(new Vector3d(0, 0, 1), new Vector3d(0, 0, -100), 100, 4).length(), 1e-9, "slowing is never held back");
    }

    private static final Vector3d NO_TURN = new Vector3d();

    /** Jets on all six sides at the ship's middle, the bow and stern engines {@code main} strong and the other four {@code side}. */
    private static List<Thruster> sixWays(double main, double side) {
        return List.of(new Thruster(new Vector3d(), new Vector3d(0, 0, -1), main), new Thruster(new Vector3d(), new Vector3d(0, 0, 1), main),
                new Thruster(new Vector3d(), new Vector3d(1, 0, 0), side), new Thruster(new Vector3d(), new Vector3d(-1, 0, 0), side),
                new Thruster(new Vector3d(), new Vector3d(0, 1, 0), side), new Thruster(new Vector3d(), new Vector3d(0, -1, 0), side));
    }

    private static double share(List<Thruster> ship, Vector3d key, Vector3d velocity, double cap, double ramp) {
        return ThrustAllocator.capShare(ship, FRAME, ThrustAllocator.underCap(key, velocity, cap, ramp), NO_TURN, new double[ship.size()], velocity, cap);
    }

    /** What the keys, held to their share, add along the drift over the throttles in {@code others}: the force the cap must not let through. */
    private static double added(List<Thruster> ship, Vector3d key, Vector3d velocity, double cap, double ramp, double[] others) {
        Vector3d keys = ThrustAllocator.underCap(key, velocity, cap, ramp);
        keys.mul(ThrustAllocator.capShare(ship, FRAME, keys, NO_TURN, others, velocity, cap));
        double[] throttles = ThrustAllocator.throttles(ship, FRAME, keys, NO_TURN);
        for (int i = 0; i < throttles.length; i++) {
            throttles[i] = Math.max(throttles[i], others[i]);
        }
        Vector3d drift = new Vector3d(velocity).normalize();
        return ThrustAllocator.along(ship, throttles, drift) - ThrustAllocator.along(ship, others, drift);
    }

    @Test
    void atTheCapAShipWithJetsAllRoundKeepsItsWholePushAcrossTheDrift() {
        List<Thruster> ship = sixWays(1, 1);
        Vector3d forward = new Vector3d(0, 0, -1);
        assertEquals(1.0, share(ship, forward, new Vector3d(100, 0, 0), 100, 1), EPS, "straight across the drift");
        assertEquals(1.0, share(ship, forward, new Vector3d(80, 0, -60), 100, 1), EPS, "the drift turned part of the way: the side jets take their share off");
        assertEquals(1.0, share(ship, forward, new Vector3d(0, 0, -50), 100, 1), EPS, "well under the cap");
    }

    @Test
    void atTheCapAShipThatCannotBrakeAcrossItsHeadingGetsNoPushThatAddsSpeed() {
        // Side jets dry: the push across the drift could only come out as more speed, north on top of east.
        List<Thruster> ship = sixWays(1, 0);
        Vector3d forward = new Vector3d(0, 0, -1);
        assertEquals(1.0, share(ship, forward, new Vector3d(100, 0, 0), 100, 1), EPS, "straight across the drift nothing lengthens it yet");
        // The drift has turned: the engine would only add to it. What share is left is under what a thruster opens for.
        org.junit.jupiter.api.Assertions.assertTrue(share(ship, forward, new Vector3d(80, 0, -60), 100, 1) < 0.1, "the engine is all but shut");
        assertEquals(0.0, added(ship, forward, new Vector3d(80, 0, -60), 100, 1, new double[6]), 1e-9, "at the cap nothing is added along the drift");
        assertEquals(0.0, added(ship, forward, new Vector3d(90, 0, -60), 100, 1, new double[6]), 1e-9, "over the cap too");
        assertEquals(1.0, share(ship, new Vector3d(0, 0, 1), new Vector3d(80, 0, -60), 100, 1), EPS, "braking is never held back");
        assertEquals(1.0, share(ship, forward, new Vector3d(40, 0, -30), 100, 1), EPS, "under the cap it flies as it likes");
    }

    @Test
    void atTheCapStrongEnginesAreHeldToWhatWeakSideJetsCanTurn() {
        // Engines ten times the side jets: of the push the keys ask for, the ship keeps what leaves the drift no longer.
        List<Thruster> ship = sixWays(10, 1);
        Vector3d velocity = new Vector3d(80, 0, -60);
        Vector3d keys = ThrustAllocator.underCap(new Vector3d(0, 0, -1), velocity, 100, 1);
        double share = ThrustAllocator.capShare(ship, FRAME, keys, NO_TURN, new double[6], velocity, 100);
        org.junit.jupiter.api.Assertions.assertTrue(share < 1.0, "the engine is held back: " + share);
        Vector3d drift = new Vector3d(velocity).normalize();
        double[] whole = ThrustAllocator.throttles(ship, FRAME, keys, NO_TURN);
        org.junit.jupiter.api.Assertions.assertTrue(ThrustAllocator.along(ship, whole, drift) > 0.1, "unheld, the push would lengthen the drift");
        double[] held = ThrustAllocator.throttles(ship, FRAME, new Vector3d(keys).mul(share), NO_TURN);
        org.junit.jupiter.api.Assertions.assertTrue(ThrustAllocator.along(ship, held, drift) <= 1e-6, "held, it does not: " + ThrustAllocator.along(ship, held, drift));
    }

    @Test
    void theBrakeOverTheCapIsNotUndoneByTheKeys() {
        // Over the cap the bow engine brakes its share of the drift; the key's stern engine may not outdo it.
        List<Thruster> ship = sixWays(1, 0);
        Vector3d velocity = new Vector3d(90, 0, -60);
        double[] brake = ThrustAllocator.throttles(ship, FRAME, ThrustAllocator.overCap(velocity, 100, 1), NO_TURN);
        org.junit.jupiter.api.Assertions.assertTrue(ThrustAllocator.along(ship, brake, new Vector3d(velocity).normalize()) < 0.0, "the bow engine brakes");
        assertEquals(0.0, added(ship, new Vector3d(0, 0, -1), velocity, 100, 1, brake), 1e-9);
    }

    @Test
    void atTheCapTheKeysAddNothingToWhatAYawTurnAlreadyPushesAlongTheDrift() {
        // Two stern engines a block either side of the middle: either one yaws the ship as it pushes forward, so a yaw turn alone opens
        // one of them and with it pushes along a forward drift. The share alone promises that the keys on top of the turn lengthen the
        // drift no further; holding the turn itself back is turnHold's (the tests after this one).
        List<Thruster> ship = sternEnginesAndBowBrake();
        Vector3d velocity = new Vector3d(80, 0, -60);
        Vector3d drift = new Vector3d(velocity).normalize();
        Vector3d keys = ThrustAllocator.underCap(new Vector3d(0, 0, -1), velocity, 100, 1);
        double[] none = new double[ship.size()];
        double withNoTurn = ThrustAllocator.capShare(ship, FRAME, keys, NO_TURN, none, velocity, 100);
        assertTrue(withNoTurn < 0.5, "with no turn the engines are mostly shut at the cap: " + withNoTurn);
        for (double yaw : new double[] {0.3, 1.0, -1.0}) {
            Vector3d turn = new Vector3d(0, yaw, 0);
            double share = ThrustAllocator.capShare(ship, FRAME, keys, turn, none, velocity, 100);
            double turnAlone = ThrustAllocator.along(ship, ThrustAllocator.throttles(ship, FRAME, new Vector3d(), turn), drift);
            double withKeys = ThrustAllocator.along(ship, ThrustAllocator.throttles(ship, FRAME, new Vector3d(keys).mul(share), turn), drift);
            assertTrue(turnAlone > 0.0, "the turn alone does push along the drift here: " + turnAlone);
            assertTrue(withKeys <= turnAlone + 1e-6, "the keys added to the turn's push along the drift at yaw " + yaw + ": " + withKeys + " over " + turnAlone);
        }
    }

    /** Two stern engines two blocks either side of the middle, pushing forward, ten times a bow engine pushing back. */
    private static List<Thruster> sternEnginesAndBowBrake() {
        return List.of(new Thruster(new Vector3d(2, 0, 3), ThrustAllocator.unit(0, 0, -1), 10), new Thruster(new Vector3d(-2, 0, 3), ThrustAllocator.unit(0, 0, -1), 10),
                new Thruster(new Vector3d(0, 0, -3), ThrustAllocator.unit(0, 0, 1), 1));
    }

    /**
     * {@link #sternEnginesAndBowBrake} with a yaw pair of jets across the engines: one at the bow pushing east, one at the stern pushing west.
     * Their order: the starboard and port engines, the two jets, the bow engine.
     */
    private static List<Thruster> sternEnginesAndYawJets() {
        return List.of(new Thruster(new Vector3d(2, 0, 3), ThrustAllocator.unit(0, 0, -1), 10), new Thruster(new Vector3d(-2, 0, 3), ThrustAllocator.unit(0, 0, -1), 10),
                new Thruster(new Vector3d(0, 0, -3), ThrustAllocator.unit(1, 0, 0), 1), new Thruster(new Vector3d(0, 0, 3), ThrustAllocator.unit(-1, 0, 0), 1),
                new Thruster(new Vector3d(0, 0, -3), ThrustAllocator.unit(0, 0, 1), 1));
    }

    /** The two stern engines of {@link #sternEnginesAndBowBrake} and nothing else: no jet against a forward drift, and no gyroscope. */
    private static List<Thruster> sternEnginesOnly() {
        return List.of(new Thruster(new Vector3d(2, 0, 3), ThrustAllocator.unit(0, 0, -1), 10), new Thruster(new Vector3d(-2, 0, 3), ThrustAllocator.unit(0, 0, -1), 10));
    }

    private static final Vector3d YAW_RIGHT = new Vector3d(0, -1, 0);

    @Test
    void atTheCapATurnWithTheMainEnginesAddsNoSpeed() {
        // The Helm cap line L87: a yaw at the cap opened one stern engine, and the ship gained speed over the cap as it turned.
        List<Thruster> ship = sternEnginesAndBowBrake();
        Vector3d forward = new Vector3d(0, 0, -1);
        for (Vector3d velocity : new Vector3d[] {new Vector3d(0, 0, -100), new Vector3d(80, 0, -60), new Vector3d(0, 0, -103)}) {
            Vector3d drift = new Vector3d(velocity).normalize();
            List<Vector3d> holds = velocity.length() > 100 ? List.of(ThrustAllocator.overCap(velocity, 100, 1)) : List.of();
            double held = ThrustAllocator.along(ship, ThrustAllocator.holding(ship, FRAME, holds, NO_TURN, ThrustAllocator.TurnHold.NONE), drift);
            for (double yaw : new double[] {0.3, 1.0, -1.0}) {
                for (Vector3d key : new Vector3d[] {new Vector3d(), forward}) {
                    double[] throttles = ThrustAllocator.capped(ship, FRAME, key, new Vector3d(0, yaw, 0), holds, velocity, 100, 1);
                    double along = ThrustAllocator.along(ship, throttles, drift);
                    assertTrue(along <= held + 1e-6, "at " + velocity + " the yaw " + yaw + " pushes " + along + " along the drift, over the " + held
                            + " of the holds alone");
                }
            }
        }
        // Over the last block a second up to the cap the engine fades out, as the keys do: half way up, half its push.
        double[] halfWay = ThrustAllocator.capped(ship, FRAME, new Vector3d(), YAW_RIGHT, List.of(), new Vector3d(0, 0, -99.5), 100, 1);
        assertEquals(5.0, ThrustAllocator.along(ship, halfWay, forward), 1e-3, "half way up the ramp");
        // A hair under the cap the forward key asks a hair of push, under what opens an engine, and the turn held to the edge of that
        // must not tip the engine open with it: the turn is held against the keys and the holds together.
        Vector3d hair = new Vector3d(0, 0, -99.9999);
        double keysAlone = ThrustAllocator.along(ship, ThrustAllocator.capped(ship, FRAME, forward, NO_TURN, List.of(), hair, 100, 1), forward);
        double keysAndTurn = ThrustAllocator.along(ship, ThrustAllocator.capped(ship, FRAME, forward, YAW_RIGHT, List.of(), hair, 100, 1), forward);
        assertTrue(keysAndTurn <= keysAlone + 10 * 1e-4 + 1e-6, "a hair under the cap the turn added " + (keysAndTurn - keysAlone) + " to the key's push");
        // Under the cap the turn opens its engine as before.
        assertArrayEquals(ThrustAllocator.throttles(ship, FRAME, new Vector3d(), YAW_RIGHT),
                ThrustAllocator.capped(ship, FRAME, new Vector3d(), YAW_RIGHT, List.of(), new Vector3d(0, 0, -50), 100, 1), EPS);
        assertEquals(1.0, ThrustAllocator.throttles(ship, FRAME, new Vector3d(), YAW_RIGHT)[1], EPS, "the port engine yaws the ship right");
    }

    @Test
    void atTheCapTheJetsAcrossTheDriftStillTurnTheShipInFull() {
        // A yaw right opens the port engine and both jets under the cap; at it, the engine would add speed and the jets would not.
        List<Thruster> ship = sternEnginesAndYawJets();
        assertArrayEquals(new double[] {0, 1, 1, 1, 0}, ThrustAllocator.capped(ship, FRAME, new Vector3d(), YAW_RIGHT, List.of(), new Vector3d(0, 0, -50), 100, 1), EPS,
                "under the cap");
        assertArrayEquals(new double[] {0, 0, 1, 1, 0}, ThrustAllocator.capped(ship, FRAME, new Vector3d(), YAW_RIGHT, List.of(), new Vector3d(0, 0, -100), 100, 1), EPS,
                "at the cap the engine is held back, the jets are not");
        // With the dampener's hold asking nothing more along a drift straight ahead, the same.
        assertArrayEquals(new double[] {0, 0, 1, 1, 0}, ThrustAllocator.capped(ship, FRAME, new Vector3d(), YAW_RIGHT, List.of(new Vector3d()), new Vector3d(0, 0, -100), 100, 1),
                EPS, "with the dampener on");
    }

    /**
     * Flies {@code ship} (mass 1, turning inertia 100) for {@code ticks} ticks from {@code cap} straight ahead, the pilot holding yaw right
     * with the dampener off, as the Helm does each tick; returns {the fastest it went, how far it turned in radians}. No forward key: a key
     * held across the drift just under the cap may still open an engine for a tick (the keys' share looks only at the cap and over it).
     */
    private static double[] flyTurningAtTheCap(List<Thruster> ship, double cap, int ticks) {
        double tick = 1.0 / 20.0;
        Vector3d velocity = new Vector3d(0, 0, -cap);
        double heading = 0.0;
        double spin = 0.0;
        double fastest = cap;
        for (int i = 0; i < ticks; i++) {
            org.joml.Quaterniond toWorld = new org.joml.Quaterniond().rotateY(heading);
            Vector3d inShip = new org.joml.Quaterniond(toWorld).conjugate().transform(new Vector3d(velocity));
            List<Vector3d> holds = inShip.length() > cap ? List.of(ThrustAllocator.overCap(inShip, cap, 1)) : List.of();
            double[] throttles = ThrustAllocator.capped(ship, FRAME, new Vector3d(), YAW_RIGHT, holds, inShip, cap, 1);
            Vector3d force = new Vector3d();
            Vector3d torque = new Vector3d();
            for (int t = 0; t < ship.size(); t++) {
                Vector3d push = new Vector3d(ship.get(t).push()).mul(throttles[t] * ship.get(t).maxForce());
                force.add(push);
                torque.add(new Vector3d(ship.get(t).at()).cross(push));
            }
            velocity.add(toWorld.transform(force).mul(tick));
            spin += torque.y / 100.0 * tick;
            heading += spin * tick;
            fastest = Math.max(fastest, velocity.length());
        }
        return new double[] {fastest, heading};
    }

    @Test
    void aShipAtItsCapTurningWithItsMainEnginesDoesNotGoOverIt() {
        // Engines and a bow engine to brake with: the turn could only come from a stern engine, which would push along the drift, so at the
        // cap it does not turn (it can brake to get under the cap first; a ship that cannot is the next test's).
        double[] engines = flyTurningAtTheCap(sternEnginesAndBowBrake(), 100, 200);
        assertTrue(engines[0] <= 100.0 + 1e-6, "ten seconds of yaw at the cap took the ship to " + engines[0]);
        // With yaw jets as well it turns on the jets, half way round and more, and its engine joins in only across the drift: a hundredth of
        // a block a second over is what a push straight across a drift adds, tick by tick, to its length.
        double[] jets = flyTurningAtTheCap(sternEnginesAndYawJets(), 100, 200);
        assertTrue(jets[0] <= 100.05, "ten seconds of yaw at the cap took the ship with jets to " + jets[0]);
        assertTrue(jets[1] < -3.0, "the jets turned the ship only " + jets[1] + " radians");
    }

    @Test
    void aShipWithNothingToBrakeItStillTurnsAtTheCapAndItsEnginesBringItBack() {
        // The owner's answer of 2026-12-01 ("Let the turn through"): held at the cap, a ship whose only thrusters push along its drift
        // could never turn again, and nothing could slow it either. So its turn is let through, and once turned round its engines brake.
        List<Thruster> engines = sternEnginesOnly();
        Vector3d ahead = new Vector3d(0, 0, -100);
        assertTrue(!ThrustAllocator.brakes(engines, new Vector3d(ahead).normalize()), "two stern engines cannot brake a forward drift");
        assertArrayEquals(new double[] {0, 1}, ThrustAllocator.capped(engines, FRAME, new Vector3d(), YAW_RIGHT, List.of(), ahead, 100, 1), EPS,
                "at the cap the port engine still yaws the ship");
        // A brake that is dry is no brake: the same.
        List<Thruster> dryBrake = List.of(engines.get(0), engines.get(1), new Thruster(new Vector3d(0, 0, -3), ThrustAllocator.unit(0, 0, 1), 0));
        assertArrayEquals(new double[] {0, 1, 0}, ThrustAllocator.capped(dryBrake, FRAME, new Vector3d(), YAW_RIGHT, List.of(), ahead, 100, 1), EPS,
                "a dry bow engine brakes nothing");
        // A working one holds the turn as before.
        assertArrayEquals(new double[] {0, 0, 0}, ThrustAllocator.capped(sternEnginesAndBowBrake(), FRAME, new Vector3d(), YAW_RIGHT, List.of(), ahead, 100, 1), EPS,
                "a ship with a brake is held");
        // Turned round, over the cap, its drift behind it: the brake over the cap opens both engines against the drift.
        Vector3d behind = new Vector3d(0, 0, 103);
        assertTrue(ThrustAllocator.brakes(engines, new Vector3d(behind).normalize()), "turned round, the engines brake");
        // A jet that pushes only a little against the drift is a brake once that is more than DEAD_ZONE of its push: 4% is not, 6% is.
        Vector3d forward = new Vector3d(0, 0, -1);
        assertTrue(!ThrustAllocator.brakes(List.of(new Thruster(new Vector3d(), new Vector3d(Math.sqrt(1 - 0.04 * 0.04), 0, 0.04), 1)), forward),
                "a jet 4% against the drift is no brake");
        assertTrue(ThrustAllocator.brakes(List.of(new Thruster(new Vector3d(), new Vector3d(Math.sqrt(1 - 0.06 * 0.06), 0, 0.06), 1)), forward),
                "a jet 6% against the drift is a brake");
        double[] braking = ThrustAllocator.capped(engines, FRAME, new Vector3d(), NO_TURN, List.of(ThrustAllocator.overCap(behind, 100, 1)), behind, 100, 1);
        assertArrayEquals(new double[] {1, 1}, braking, EPS, "both engines brake it back down to the cap");
        assertTrue(ThrustAllocator.along(engines, braking, new Vector3d(behind).normalize()) < 0.0, "the push is against the drift");
    }

    @Test
    void justUnderTheCapTheKeysAreNotHeldBackTwice() {
        // The request is already eased up to the cap; the share leaves it alone until the cap itself.
        assertEquals(1.0, share(sixWays(1, 0), new Vector3d(0, 0, -1), new Vector3d(79.84, 0, -59.88), 100, 4), EPS);
    }

    @Test
    void aDriftIsTakenOffOnlyAsFarAsTheJetsAgainstItCould() {
        Vector3d drift = new Vector3d(0.03, 0.0, -0.04);
        // A jet pushing west (against the east drift), strong enough; nothing pushes south against the north drift.
        Vector3d change = ThrustAllocator.stoppable(List.of(new Thruster(new Vector3d(), new Vector3d(-1, 0, 0), 100.0)), drift, 10.0, 0.05);
        assertEquals(-0.03, change.x, EPS);
        assertEquals(0.0, change.z, EPS);
        // A weak jet pushing south: 1 force on mass 10 for 0.05 s takes off 0.005 of the 0.04.
        change = ThrustAllocator.stoppable(List.of(new Thruster(new Vector3d(), new Vector3d(0, 0, 1), 1.0)), drift, 10.0, 0.05);
        assertEquals(0.005, change.z, EPS);
        assertEquals(0.0, change.x, EPS);
        // No jets, or dry ones: nothing.
        assertEquals(0.0, ThrustAllocator.stoppable(List.of(), drift, 10.0, 0.05).length(), EPS);
        assertEquals(0.0, ThrustAllocator.stoppable(List.of(new Thruster(new Vector3d(), new Vector3d(-1, 0, 0), 0.0)), drift, 10.0, 0.05).length(), EPS);
    }

    /** Engines at the stern and the bow, a hair above the centre line, and a pair of jets at the bow pushing up and down. */
    private static List<Thruster> enginesAndPitchJets(double jetForce) {
        return List.of(at(0, 0.043, 3, 0, 0, -1), at(0, 0.043, -3, 0, 0, 1),
                new Thruster(new Vector3d(0, 0, -3), new Vector3d(0, 1, 0), jetForce), new Thruster(new Vector3d(0, 0, -3), new Vector3d(0, -1, 0), jetForce));
    }

    @Test
    void anEngineAHairOffTheCentreLineLeavesATurnToTheJets() {
        // Nose down is a turn about -X. The stern engine's push passes 0.043 over the centre: it turns the ship that way too, barely.
        double[] throttles = ThrustAllocator.throttles(enginesAndPitchJets(100), FRAME, new Vector3d(), new Vector3d(-1, 0, 0));
        assertArrayEquals(new double[] {0, 0, 0, 1}, throttles, EPS, "the jet takes the turn, the engines stay shut");
        // And with the dampener asking the stern engine for a little: the turn neither opens the bow engine nor shuts the stern one.
        throttles = ThrustAllocator.throttles(enginesAndPitchJets(100), FRAME, new Vector3d(0, 0, -0.2), new Vector3d(0.2, 0, 0));
        assertEquals(0.2, throttles[0], 0.01);
        assertEquals(0.0, throttles[1], EPS);
        assertEquals(0.2, throttles[2], EPS);
    }

    @Test
    void anEngineThatIsAllTheShipHasForATurnStillTurnsIt() {
        // No jets at all, and then jets that are dry: the engines are the best lever there is, and count in full.
        List<Thruster> engines = List.of(at(0, 0.043, 3, 0, 0, -1), at(0, 0.043, -3, 0, 0, 1));
        assertArrayEquals(new double[] {1, 0}, ThrustAllocator.throttles(engines, FRAME, new Vector3d(), new Vector3d(-1, 0, 0)), EPS);
        double[] throttles = ThrustAllocator.throttles(enginesAndPitchJets(0), FRAME, new Vector3d(), new Vector3d(-1, 0, 0));
        assertEquals(1.0, throttles[0], EPS);
        assertEquals(0.0, throttles[1], EPS);
    }

    @Test
    void aThrusterWithHalfTheBestLeverCountsInFull() {
        // Jets pushing down at 3 blocks and at 1.5 blocks ahead of the centre: both take the whole of a nose-down turn. One at 0.75 takes a quarter.
        List<Thruster> jets = List.of(at(0, 0, -3, 0, -1, 0), at(0, 0, -1.5, 0, -1, 0), at(0, 0, -0.75, 0, -1, 0));
        assertArrayEquals(new double[] {0.4, 0.4, 0.1}, ThrustAllocator.throttles(jets, FRAME, new Vector3d(), new Vector3d(-0.4, 0, 0)), EPS);
    }

    @Test
    void aFullPitchLeavesMainEnginesNearTheMiddleShut() {
        // A pair of main engines a quarter of a block over the middle, jets three blocks out: they opened a sixth and shoved the ship ahead.
        List<Thruster> ship = List.of(new Thruster(new Vector3d(1, 0.25, 3), new Vector3d(0, 0, -1), 1000), new Thruster(new Vector3d(-1, 0.25, 3), new Vector3d(0, 0, -1), 1000),
                at(0, 0, -3, 0, -1, 0), at(0, 0, 3, 0, 1, 0));
        assertArrayEquals(new double[] {0, 0, 1, 1}, ThrustAllocator.throttles(ship, FRAME, new Vector3d(), new Vector3d(-1, 0, 0)), EPS);
    }

    /** The torque of {@code open} throttles about the ship's middle, in the ship frame. */
    private static Vector3d torque(List<Thruster> ship, double[] open) {
        Vector3d sum = new Vector3d();
        for (int i = 0; i < open.length; i++) {
            Thruster t = ship.get(i);
            sum.add(new Vector3d(t.at()).cross(new Vector3d(t.push())).mul(open[i] * t.maxForce()));
        }
        return sum;
    }

    @Test
    void enginesOffTheMiddleAreHeldBackSoTheJetsKeepTheShipStraight() {
        // Two engines of 400 half a block over the middle pull the nose down by 400; the pitch jets, four blocks out, give 320. With the forward
        // key held and the lock asking for all the nose-up there is, the engines have to give way for the ship to hold.
        List<Thruster> ship = List.of(new Thruster(new Vector3d(1, 0.5, 3), new Vector3d(0, 0, -1), 400), new Thruster(new Vector3d(-1, 0.5, 3), new Vector3d(0, 0, -1), 400),
                new Thruster(new Vector3d(0, 0, -4), new Vector3d(0, 1, 0), 40), new Thruster(new Vector3d(0, 0, 4), new Vector3d(0, -1, 0), 40),
                new Thruster(new Vector3d(0, 0, -4), new Vector3d(0, -1, 0), 40), new Thruster(new Vector3d(0, 0, 4), new Vector3d(0, 1, 0), 40));
        double[] open = ThrustAllocator.throttles(ship, FRAME, new Vector3d(0, 0, -1), new Vector3d(1, 0, 0));
        assertArrayEquals(new double[] {0.75, 0.75, 1, 1, 0, 0}, open, EPS);
        assertTrue(torque(ship, open).x > 0, "the nose goes down: " + torque(ship, open));
    }

    @Test
    void twoTurnsAskedAtOnceEachGetTheirJets() {
        // Pitch jets ten blocks out and roll jets one block off the middle: the pitch's long lever is no measure for the roll.
        List<Thruster> ship = List.of(at(0, 0, -10, 0, 1, 0), at(0, 0, 10, 0, -1, 0), at(-1, 0, 0, 0, 1, 0), at(1, 0, 0, 0, -1, 0));
        double part = Math.sqrt(0.5);
        assertArrayEquals(new double[] {part, part, part, part}, ThrustAllocator.throttles(ship, FRAME, new Vector3d(), new Vector3d(1, 0, -1)), EPS);
        // A ship that yaws only by its engines keeps its yaw while it pitches.
        List<Thruster> engines = List.of(at(0, 0, -8, 0, 1, 0), at(0, 0, 8, 0, -1, 0), at(1, 0, 3, 0, 0, -1), at(-1, 0, 3, 0, 0, -1));
        assertArrayEquals(new double[] {part, part, part, 0}, ThrustAllocator.throttles(engines, FRAME, new Vector3d(), new Vector3d(1, 1, 0)), EPS);
    }

    @Test
    void onlyTheSlowAxesOfADriftAreTakenOff() {
        // East is slow and so is up; north is still too fast, and its being fast does not keep the others waiting.
        Vector3d slow = ThrustAllocator.slowAxes(new Vector3d(0.04, -0.09, -0.3), 0.1);
        assertEquals(0.04, slow.x, EPS);
        assertEquals(-0.09, slow.y, EPS);
        assertEquals(0.0, slow.z, EPS);
        assertEquals(0.0, ThrustAllocator.slowAxes(new Vector3d(0.1, -0.1, 2), 0.1).length(), EPS, "at the band is not under it");
    }

    @Test
    void theTakeOffReachesUpToWhereTheHoldsPushForSure() {
        // At the edge of the take-off band the dampener asks a thruster for twice what it opens for, or more.
        assertTrue(HelmBlockEntity.TAKE_OFF_BAND / HelmBlockEntity.HOLD_RAMP >= 2 * ThrustAllocator.DEAD_ZONE);
        assertTrue(HelmBlockEntity.TAKE_OFF_BAND > HelmBlockEntity.HOLD_DEADBAND);
    }
}
