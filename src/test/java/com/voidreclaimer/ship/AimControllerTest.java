package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.ship.AimController.Aimed;
import com.voidreclaimer.ship.AimController.Authority;
import com.voidreclaimer.ship.AimController.Direct;
import com.voidreclaimer.ship.AimController.Request;
import com.voidreclaimer.ship.ThrustAllocator.Frame;
import com.voidreclaimer.ship.ThrustAllocator.Thruster;
import java.util.List;
import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.junit.jupiter.api.Test;

class AimControllerTest {
    private static final double EPS = 1e-9;
    /** A ship facing -Z: right is +X, up is +Y. */
    private static final Frame FRAME = new Frame(new Vector3d(0, 0, -1), new Vector3d(1, 0, 0), new Vector3d(0, 1, 0), new Vector3d());
    private static final Authority STRONG = new Authority(4, 4, 4);
    private static final Vector3d AHEAD = new Vector3d(0, 0, -1);
    private static final Vector3d STILL = new Vector3d();

    private static Thruster jet(double x, double y, double z, double px, double py, double pz) {
        return new Thruster(new Vector3d(x, y, z), ThrustAllocator.unit(px, py, pz), 100);
    }

    private static PilotInput keys(String held) {
        return PilotInput.of(false, false, false, false, false, false, held.contains("E"), held.contains("Q"), held.contains("up"),
                held.contains("down"), held.contains("left"), held.contains("right"));
    }

    private static Request mouse(double right, double up, Vector3dc spin, Authority authority) {
        return new Request(PilotInput.NONE, right, up, AHEAD, spin, true, authority);
    }

    private static Request looking(Vector3dc look, Vector3dc spin, Authority authority) {
        return new Request(PilotInput.NONE, 0, 0, look, spin, true, authority);
    }

    private static double[] opened(Vector3dc torque, Thruster... jets) {
        return ThrustAllocator.throttles(List.of(jets), FRAME, new Vector3d(), torque);
    }

    /** A ship in free space: a request acts on the tick after it, as it does through the Helm. */
    private static final class Sim {
        final Quaterniond orientation = new Quaterniond();
        final Vector3d spin = new Vector3d();
        Vector3d asked = new Vector3d();

        void step(AimController controller, Vector3dc lookInWorld, double mouseRight, double mouseUp, Authority authority) {
            spin.add(asked.x * authority.pitch() * AimController.TICK_SECONDS, asked.y * authority.yaw() * AimController.TICK_SECONDS,
                    asked.z * -authority.roll() * AimController.TICK_SECONDS);
            orientation.integrate(AimController.TICK_SECONDS, spin.x, spin.y, spin.z);
            Vector3d look = new Quaterniond(orientation).conjugate().transform(new Vector3d(lookInWorld));
            asked = controller.torque(FRAME, new Request(PilotInput.NONE, mouseRight, mouseUp, look.normalize(), spin, true, authority));
            assertTrue(Math.abs(asked.x) <= 1 + EPS && Math.abs(asked.y) <= 1 + EPS && Math.abs(asked.z) <= 1 + EPS, "more than the thrusters have: " + asked);
        }

        Vector3d nose() {
            return orientation.transform(new Vector3d(AHEAD));
        }
    }

    private static Vector3d yawed(double degrees) {
        double radians = Math.toRadians(degrees);
        return new Vector3d(-Math.sin(radians), 0, -Math.cos(radians));
    }

    @Test
    void movingTheMouseUpFiresTheJetThatRaisesTheNose() {
        Vector3d torque = Direct.DEFAULT.torque(FRAME, mouse(0, 2, STILL, STRONG));
        double[] throttles = opened(torque, jet(0, 0, -3, 0, 1, 0), jet(0, 0, -3, 0, -1, 0));
        assertTrue(throttles[0] > 0.0, "the jet under the bow stayed shut");
        assertEquals(0.0, throttles[1], EPS);
    }

    @Test
    void movingTheMouseRightFiresTheJetThatTurnsRight() {
        Vector3d torque = Direct.DEFAULT.torque(FRAME, mouse(2, 0, STILL, STRONG));
        double[] throttles = opened(torque, jet(0, 0, -3, 1, 0, 0), jet(0, 0, -3, -1, 0, 0));
        assertTrue(throttles[0] > 0.0, "the jet pushing the bow right stayed shut");
        assertEquals(0.0, throttles[1], EPS);
    }

    @Test
    void theRollKeyFiresTheJetThatRollsThatWay() {
        Vector3d torque = Direct.DEFAULT.torque(FRAME, new Request(keys("E"), 0, 0, AHEAD, STILL, true, STRONG));
        double[] throttles = opened(torque, jet(3, 0, 0, 0, -1, 0), jet(3, 0, 0, 0, 1, 0));
        assertTrue(throttles[0] > 0.0, "the jet pushing the right wing down stayed shut");
        assertEquals(0.0, throttles[1], EPS);
    }

    @Test
    void aStillMouseAsksTheShipToStop() {
        Vector3d spin = new Vector3d(0.1, -0.1, 0);
        Vector3d torque = Direct.DEFAULT.torque(FRAME, mouse(0, 0, spin, STRONG));
        assertEquals(-0.5, torque.x, EPS);
        assertEquals(0.5, torque.y, EPS);
    }

    @Test
    void aTurnEndsSoonAfterTheMouseStops() {
        Sim sim = new Sim();
        for (int i = 0; i < 20; i++) {
            sim.step(Direct.DEFAULT, AHEAD, 2.0, 0, STRONG);
        }
        assertEquals(Math.toRadians(40.0), -sim.spin.y, 0.01, "the ship follows the mouse's speed");
        for (int i = 0; i < 12; i++) {
            sim.step(Direct.DEFAULT, AHEAD, 0, 0, STRONG);
        }
        assertEquals(0.0, sim.spin.length(), 1e-6);
    }

    @Test
    void theTurnIsCappedAtMaxRate() {
        Sim sim = new Sim();
        for (int i = 0; i < 100; i++) {
            sim.step(new Direct(1.0, 0.5, 2.0), AHEAD, 90.0, 0, STRONG);
        }
        assertEquals(0.5, -sim.spin.y, 1e-6);
    }

    @Test
    void aWeakShipTurnsNoFasterThanItCanStop() {
        Authority weak = new Authority(0.1, 0.1, 0.1);
        Sim sim = new Sim();
        for (int i = 0; i < 200; i++) {
            sim.step(Direct.DEFAULT, AHEAD, 90.0, 0, weak);
        }
        assertEquals(0.2, -sim.spin.y, 1e-6, "0.1 radians per second squared stops 0.2 in the 2 seconds allowed");
        for (int i = 0; i < 41; i++) {
            sim.step(Direct.DEFAULT, AHEAD, 0, 0, weak);
        }
        assertEquals(0.0, sim.spin.length(), 1e-6);
    }

    @Test
    void aKeyBeatsTheMouseOnItsAxis() {
        for (AimController controller : new AimController[] {Direct.DEFAULT, Aimed.DEFAULT}) {
            Request request = new Request(keys("left"), 5, 0, yawed(-90), STILL, true, STRONG);
            assertEquals(1.0, controller.torque(FRAME, request).y, EPS);
            Request nose = new Request(keys("down"), 0, 5, new Vector3d(0, 1, 0), STILL, true, STRONG);
            assertEquals(-1.0, controller.torque(FRAME, nose).x, EPS);
        }
    }

    @Test
    void rollStopsOnlyWithTheLockOn() {
        Vector3d spin = new Vector3d(0, 0, -0.1);
        for (AimController controller : new AimController[] {Direct.DEFAULT, Aimed.DEFAULT}) {
            assertEquals(0.5, controller.torque(FRAME, new Request(PilotInput.NONE, 0, 0, AHEAD, spin, true, STRONG)).z, EPS);
            assertEquals(0.0, controller.torque(FRAME, new Request(PilotInput.NONE, 0, 0, AHEAD, spin, false, STRONG)).z, EPS);
        }
    }

    @Test
    void noThrustersAskNothing() {
        Authority none = new Authority(0, 0, 0);
        for (AimController controller : new AimController[] {Direct.DEFAULT, Aimed.DEFAULT}) {
            assertEquals(0.0, controller.torque(FRAME, new Request(PilotInput.NONE, 5, 5, yawed(90), new Vector3d(0.1, 0.1, 0.1), true, none)).length(), EPS);
        }
    }

    @Test
    void lookingDeadAheadOnAStillShipAsksNothing() {
        assertEquals(0.0, Aimed.DEFAULT.torque(FRAME, looking(AHEAD, STILL, STRONG)).length(), EPS);
    }

    @Test
    void lookingDeadAsternStillTurns() {
        assertTrue(Math.abs(Aimed.DEFAULT.torque(FRAME, looking(new Vector3d(0, 0, 1), STILL, STRONG)).y) > 0.5);
    }

    @Test
    void theNoseSwingsTowardTheLook() {
        assertTrue(Aimed.DEFAULT.torque(FRAME, looking(yawed(-30), STILL, STRONG)).y < 0.0, "a look to the right turns right");
        assertTrue(Aimed.DEFAULT.torque(FRAME, looking(new Vector3d(0, 1, -1).normalize(), STILL, STRONG)).x > 0.0, "a look up raises the nose");
    }

    @Test
    void theAimSettlesOnTheLookWithoutOvershootingWhateverTheShip() {
        for (double strength : new double[] {0.2, 1, 5, 40, 400}) {
            Authority authority = new Authority(strength, strength, strength);
            for (double degrees : new double[] {2, 30, 90, 170}) {
                Sim sim = new Sim();
                Vector3d look = yawed(degrees);
                double furthest = -1.0;
                for (int i = 0; i < 3000; i++) {
                    sim.step(Aimed.DEFAULT, look, 0, 0, authority);
                    Vector3d nose = sim.nose();
                    furthest = Math.max(furthest, Math.toDegrees(Math.atan2(-nose.x, -nose.z)) - degrees);
                }
                String ship = strength + " radians per second squared, " + degrees + " degrees: ";
                assertTrue(furthest < 0.25, ship + "overshot by " + furthest);
                assertTrue(sim.nose().angle(look) < Math.toRadians(0.5), ship + "stopped " + Math.toDegrees(sim.nose().angle(look)) + " degrees off");
                assertTrue(sim.spin.length() < 0.01, ship + "still turning at " + sim.spin.length());
            }
        }
    }

    @Test
    void theAimEasesOverTheLastOfTheWay() {
        double radians = 0.1;
        Authority strong = new Authority(400, 400, 400);
        Vector3d spin = new Vector3d(0, -Aimed.DEFAULT.settle() * radians, 0);
        Vector3d torque = Aimed.DEFAULT.torque(FRAME, looking(yawed(-Math.toDegrees(radians)), spin, strong));
        assertEquals(0.0, torque.y, 1e-6, "turning at settle times what is left is already enough");
    }

    @Test
    void theAimReachesALookOnTwoAxes() {
        Vector3d look = new Vector3d(-0.6, 0.5, -0.4).normalize();
        Sim sim = new Sim();
        for (int i = 0; i < 400; i++) {
            sim.step(Aimed.DEFAULT, look, 0, 0, STRONG);
        }
        assertTrue(sim.nose().angle(look) < Math.toRadians(0.5), "stopped " + Math.toDegrees(sim.nose().angle(look)) + " degrees off");
    }

    @Test
    void aimedTurnsNoFasterThanMaxRate() {
        Sim sim = new Sim();
        double fastest = 0.0;
        for (int i = 0; i < 200; i++) {
            sim.step(new Aimed(0.5, 3.0), yawed(170), 0, 0, new Authority(400, 400, 400));
            fastest = Math.max(fastest, sim.spin.length());
        }
        assertTrue(fastest <= 0.5 + 1e-6, "turned at " + fastest);
    }

    @Test
    void theStoppableRateReallyStopsInTime() {
        for (double authority : new double[] {0.2, 1, 5, 40}) {
            for (double radians : new double[] {0.01, 0.2, 1, 3}) {
                double rate = AimController.stoppableRate(radians, authority);
                double travelled = rate * AimController.TICK_SECONDS;
                double spin = rate;
                while (spin > 0.0) {
                    spin = Math.max(0.0, spin - authority * AimController.TICK_SECONDS);
                    travelled += spin * AimController.TICK_SECONDS;
                }
                assertTrue(travelled <= radians + 1e-9, "went " + travelled + " of " + radians);
                assertTrue(AimController.stoppableRate(radians * 2, authority) > rate, "more room allows more speed");
            }
        }
        assertEquals(0.0, AimController.stoppableRate(1, 0));
        assertEquals(0.0, AimController.stoppableRate(0, 5), EPS);
    }

    @Test
    void authorityIsTheWeakerWayRoundOverTheInertia() {
        List<Thruster> ship = List.of(jet(0, 0, -3, 0, 1, 0), jet(0, 0, -3, 0, -1, 0), jet(0, 0, 3, 0, 1, 0));
        Matrix3d inverseInertia = new Matrix3d().scaling(0.01, 0.02, 0.04);
        Authority authority = Authority.of(ship, FRAME, inverseInertia);
        // Nose up: the bow jet alone, 300. Nose down: the bow jet and the stern jet, 600. The weaker is 300.
        assertEquals(3.0, authority.pitch(), EPS);
        assertEquals(0.0, authority.yaw(), EPS);
        assertEquals(0.0, authority.roll(), EPS);
    }

    @Test
    void authorityCountsWhatTheAllocatorReallyOpens() {
        // One jet each way, its torque 60 degrees off the pitch axis: the allocator opens it halfway, and half of that torque is pitch.
        double side = Math.sqrt(3.0);
        List<Thruster> ship = List.of(jet(side, 0, -1, 0, 1, 0), jet(side, 0, -1, 0, -1, 0));
        Authority authority = Authority.of(ship, FRAME, new Matrix3d().scaling(0.01));
        assertEquals(0.5, authority.pitch(), 1e-6, "100 force, lever 1 along the axis, half open: 50 torque");
    }

    /** A ship of inertia 1 with these jets, turned by what they really give: the spin after {@code ticks}, and the fastest it spun the other way. */
    private static double[] rolled(double spinNow, String held, int ticks, Thruster... jets) {
        List<Thruster> all = List.of(jets);
        Vector3d spin = new Vector3d(0, 0, -spinNow);
        double back = 0.0;
        for (int i = 0; i < ticks; i++) {
            Authority authority = Authority.of(all, FRAME, new Matrix3d().scale(0.01));
            Vector3d torque = Direct.DEFAULT.torque(FRAME, new Request(keys(held), 0, 0, AHEAD, spin, true, authority, Math.toRadians(30.0)));
            double[] throttles = opened(torque, jets);
            for (int j = 0; j < jets.length; j++) {
                Vector3d turn = new Vector3d(jets[j].at()).cross(new Vector3d(jets[j].push())).mul(throttles[j] * jets[j].maxForce() * 0.01 * AimController.TICK_SECONDS);
                spin.z += turn.z;
            }
            back = Math.max(back, spin.z * Math.signum(spinNow));
        }
        return new double[] {-spin.z, back};
    }

    @Test
    void aRollIsStoppedByTheJetsLeftThatCan() {
        // Rolling right with only the pair that rolls the ship left still aboard.
        double[] end = rolled(0.5, "", 60, jet(3, 0, 0, 0, 1, 0), jet(-3, 0, 0, 0, -1, 0));
        assertEquals(0.0, end[0], 0.01, "the ship rolls on with the jet that stops it shut");
        assertEquals(0.0, end[1], 0.01, "it went past still, which nothing aboard can take back");
    }

    @Test
    void aLoneJetStopsARollOnlyWhereItsPushCanBeBraked() {
        double[] alone = rolled(0.5, "", 60, jet(3, 0, 0, 0, 1, 0));
        assertEquals(0.5, alone[0], EPS, "it sent the ship off for good to stop a roll");
        double[] braked = rolled(0.5, "", 60, jet(3, 0, 0, 0, 1, 0), jet(0, 0, 0, 0, -1, 0));
        assertEquals(0.0, braked[0], 0.01, "a jet aboard brakes what this one pushes, so it may stop the roll");
    }

    @Test
    void anEngineOffTheMiddleStaysShutWithNoKeyHeld() {
        // Pushing ahead a hair right of the middle, it turns the nose left, and nothing aboard brakes it.
        Authority authority = Authority.of(List.of(jet(0.2, 0, 3, 0, 0, -1)), FRAME, new Matrix3d().scale(0.01));
        assertTrue(authority.aboutUp().plus() > 0.0, "it does turn the ship");
        Vector3d torque = Direct.DEFAULT.torque(FRAME, new Request(keys(""), 0, 0, AHEAD, new Vector3d(0, -0.1, 0), true, authority, Math.toRadians(30.0)));
        assertEquals(0.0, torque.length(), EPS, "the ship flies off to stop a small spin");
        assertEquals(1, authority.oneWays().size());
        assertTrue(authority.oneWays().getFirst().startsWith("yaw ") && authority.oneWays().getFirst().endsWith("left only (shut with no key held)"), authority.oneWays().getFirst());
    }

    @Test
    void aJetThatPitchesMoreThanItRollsLeavesTheRoll() {
        // A lever of 3 to roll with and 4 to pitch with; the push can be braked, so only the pitch it leaves speaks against it.
        double[] end = rolled(0.5, "", 60, jet(3, 0, 4, 0, 1, 0), jet(0, 0, 0, 0, -1, 0));
        assertEquals(0.5, end[0], EPS, "it traded the roll for a faster pitch");
    }

    @Test
    void aSpinTooSlowForTheJetsIsTakenOffWhole() {
        // Four radians a second squared: 0.2 in a tick, so the jets stay shut under 0.01 and answer from there.
        assertEquals(new Vector3d(-0.009, 0.004, 0.019), STRONG.restSpin(new Vector3d(0.009, -0.004, -0.019), FRAME));
        assertEquals(new Vector3d(0, -0.004, 0), STRONG.restSpin(new Vector3d(0.021, 0.004, -0.5), FRAME), "a spin the jets answer was taken off for nothing");
        for (double spin = 0.0005; spin < 0.05; spin += 0.0005) {
            Vector3d turning = new Vector3d(0, 0, -spin);
            boolean taken = STRONG.restSpin(turning, FRAME).lengthSquared() > 0.0;
            double share = Direct.DEFAULT.torque(FRAME, new Request(keys(""), 0, 0, AHEAD, turning, true, STRONG, Math.toRadians(30.0))).length();
            assertTrue(taken || share > ThrustAllocator.DEAD_ZONE, "neither the jets nor the lock stop a spin of " + spin);
        }
    }

    @Test
    void aLongShipWithJetsAtItsCornersIsLeftNoSlowSpin() {
        for (int length = 1; length <= 8; length++) {
            List<ThrustAllocator.Thruster> jets = new java.util.ArrayList<>();
            for (int side : new int[] {-1, 1}) {
                for (int end : new int[] {-length, length}) {
                    jets.add(jet(side, 0, end, 0, 1, 0));
                    jets.add(jet(side, 0, end, 0, -1, 0));
                }
            }
            Authority authority = Authority.of(jets, FRAME, new Matrix3d().scale(0.01));
            for (int way : new int[] {-1, 1}) {
                for (double share = 0.005; share < 1.0; share += 0.005) {
                    Vector3d spin = new Vector3d(0, 0, way * share * authority.roll() / 20.0);
                    Vector3d torque = Direct.DEFAULT.torque(FRAME, new Request(keys(""), 0, 0, AHEAD, spin, true, authority, Math.toRadians(30.0)));
                    boolean opened = java.util.Arrays.stream(ThrustAllocator.throttles(jets, FRAME, new Vector3d(), torque)).anyMatch(t -> t > 0.0);
                    assertTrue(opened || authority.restSpin(spin, FRAME).lengthSquared() > 0.0, "length " + length + ": nothing stops a roll of " + spin.z);
                }
            }
        }
    }

    @Test
    void aSteeredNoseRestsTheRollAlone() {
        assertEquals(new Vector3d(0, 0, 0.004), STRONG.restRoll(new Vector3d(0.004, 0.004, -0.004), FRAME));
    }

    @Test
    void aSpinTheJetsCouldNotStopIsKept() {
        assertEquals(new Vector3d(), new Authority(0, 0, 0).restSpin(new Vector3d(0.001, 0.001, 0.001), FRAME), "a ship with no jets was stopped");
        Authority left = Authority.of(List.of(jet(3, 0, 0, 0, 1, 0), jet(-3, 0, 0, 0, -1, 0)), FRAME, new Matrix3d().scale(0.01));
        assertEquals(new Vector3d(0, 0, 0.001), left.restSpin(new Vector3d(0, 0, -0.001), FRAME), "rolling right, which its jets stop");
        assertEquals(new Vector3d(), left.restSpin(new Vector3d(0, 0, 0.001), FRAME), "rolling left, which nothing aboard stops");
        Authority alone = Authority.of(List.of(jet(3, 0, 0, 0, 1, 0)), FRAME, new Matrix3d().scale(0.01));
        assertEquals(new Vector3d(), alone.restSpin(new Vector3d(0, 0, -0.001), FRAME), "jets the lock leaves shut");
    }

    @Test
    void aShipWithJetsBothWaysNamesNoOneWay() {
        assertEquals(List.of(), STRONG.oneWays());
        Authority left = Authority.of(List.of(jet(3, 0, 0, 0, 1, 0), jet(-3, 0, 0, 0, -1, 0)), FRAME, new Matrix3d().scale(0.01));
        assertEquals(1, left.oneWays().size());
        assertTrue(left.oneWays().getFirst().startsWith("roll ") && left.oneWays().getFirst().endsWith("left only (stops a spin the other way)"), left.oneWays().getFirst());
    }

    @Test
    void theStrongerWayRoundDoesNotOvershoot() {
        Thruster weak = new Thruster(new Vector3d(3, 0, 0), ThrustAllocator.unit(0, -1, 0), 20);
        double[] end = rolled(0.5, "", 60, jet(3, 0, 0, 0, 1, 0), weak);
        assertEquals(0.0, end[0], 0.01);
        assertEquals(0.0, end[1], 0.01, "the jet that is five times as strong threw the ship round the other way");
    }

    @Test
    void aKeyOnAShipThatTurnsOneWayOnlyKeepsToTheKeysRate() {
        double[] end = rolled(0.0, "Q", 100, jet(3, 0, 0, 0, 1, 0));
        assertEquals(Math.toRadians(30.0), -end[0], 0.01, "it spins up for as long as the key is held");
    }

    @Test
    void aOneWayShipCannotStopSoItHasNoAuthority() {
        Authority authority = Authority.of(List.of(jet(0, 0, -3, 0, 1, 0)), FRAME, new Matrix3d().scaling(0.01));
        assertEquals(0.0, authority.pitch(), EPS);
    }

    @Test
    void aHeldKeyStopsSpeedingUpAtItsRate() {
        var frame = new ThrustAllocator.Frame(new org.joml.Vector3d(0, 0, -1), new org.joml.Vector3d(1, 0, 0), new org.joml.Vector3d(0, 1, 0), new org.joml.Vector3d());
        var authority = new AimController.Authority(1.0, 1.0, 1.0);
        PilotInput noseUp = PilotInput.of(false, false, false, false, false, false, false, false, true, false, false, false);
        double limit = Math.toRadians(90.0);
        var look = new org.joml.Vector3d(0, 0, -1);
        double below = AimController.Direct.DEFAULT.torque(frame, new AimController.Request(noseUp, 0.0, 0.0, look, new org.joml.Vector3d(), false, authority, limit)).dot(frame.right());
        org.junit.jupiter.api.Assertions.assertEquals(1.0, below, 1e-9, "a key from rest asks for all of it");
        double at = AimController.Direct.DEFAULT.torque(frame, new AimController.Request(noseUp, 0.0, 0.0, look, new org.joml.Vector3d(limit, 0, 0), false, authority, limit)).dot(frame.right());
        org.junit.jupiter.api.Assertions.assertEquals(0.0, at, 1e-9, "at the limit it asks for nothing more");
        double over = AimController.Direct.DEFAULT.torque(frame, new AimController.Request(noseUp, 0.0, 0.0, look, new org.joml.Vector3d(limit * 2.0, 0, 0), false, authority, limit)).dot(frame.right());
        org.junit.jupiter.api.Assertions.assertTrue(over < 0.0, "over the limit it brakes: " + over);
    }
}
