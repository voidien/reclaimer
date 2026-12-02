package com.voidreclaimer.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.earth.ShipGate;
import com.voidreclaimer.station.StationMath;
import java.util.Locale;
import java.util.Random;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/**
 * A flyer's roll carried through a portal crossing (idea n1201f-flyer-roll-crossing), played as the server and the client play it: the
 * server turns vanilla's look ({@link FlightAttitude#levelTurnedBy}), first absolutely as it sets the crew down by the grid-aligned hull
 * in the far dimension (the client's new player starts with no roll), then by a relative teleport as the hull gets its exact turn; before
 * each it tells the client the turn, and the client rolls the view about its new look to carry the top of its screen ({@link CarriedRoll}).
 */
class CarriedRollTest {
    /** How far the view may end from where the turn takes it, as the distance between unit vectors (about 0.06°). */
    private static final double EPS = 1e-3;

    /** A view as the client holds it after the crossing: the server's yaw and pitch, its own roll. */
    private record View(float yaw, float pitch, float roll) {
        FlightAttitude attitude() {
            return new FlightAttitude(yaw, pitch, roll);
        }
    }

    /** The client told {@code turn}, then given the server's look turned by it; {@code rollNow} the roll it holds as it is told. */
    private static View told(View before, float rollNow, Quaterniondc turn) {
        Vec3 up = CarriedRoll.upAfter(null, before.attitude(), turn);
        FlightAttitude look = FlightAttitude.level(before.yaw, before.pitch).levelTurnedBy(turn);
        return new View(look.yaw(), look.pitch(), CarriedRoll.rollAt(look.yaw(), look.pitch(), up, rollNow));
    }

    private static Vec3 turned(Quaterniondc turn, Vec3 v) {
        Vector3d t = turn.transform(new Vector3d(v.x, v.y, v.z));
        return new Vec3(t.x, t.y, t.z);
    }

    private static String off(FlightAttitude.Basis is, FlightAttitude.Basis want) {
        return String.format(Locale.ROOT, "look %.5f off, top of the screen %.5f off", is.forward().distanceTo(want.forward()), is.up().distanceTo(want.up()));
    }

    private static boolean same(FlightAttitude.Basis is, FlightAttitude.Basis want) {
        return is.forward().distanceTo(want.forward()) < EPS && is.up().distanceTo(want.up()) < EPS;
    }

    /**
     * 400 flyers through 400 crossings (ships yawed any way, pitched and rolled up to about 30°, through gates facing any way; a third of
     * the flyers looking straight down or up, a quarter with no roll): each comes out with its whole view, look and top of the screen,
     * turned by the gate's turn alone, as the ship's frame is; and one with no roll comes out with none.
     */
    @Test
    void aFlyersWholeViewCrossesTurnedByTheGateAlone() {
        Random random = new Random(41);
        for (int i = 0; i < 400; i++) {
            Quaterniond orientation = new Quaterniond().rotateY(random.nextDouble() * 6.3).rotateX(random.nextDouble() - 0.5).rotateZ(random.nextDouble() - 0.5);
            int gate = random.nextInt(4);
            int turns = Math.floorMod(StationMath.quarterTurns(orientation) + gate, 4);
            float yaw = (float) (random.nextDouble() * 720.0 - 360.0);
            float pitch = i % 3 == 0 ? (random.nextBoolean() ? 90f : -90f) : (float) (random.nextDouble() * 180.0 - 90.0);
            float roll = i % 4 == 0 ? 0f : (float) (random.nextDouble() * 360.0 - 180.0);
            View start = new View(yaw, pitch, roll);
            // The set-down: a new player in the far dimension, its roll 0 until the told turn gives it one.
            View setDown = told(start, 0f, ShipGate.setDown(orientation, turns));
            View out = told(setDown, setDown.roll(), ShipGate.between(new Quaterniond(), ShipGate.exact(gate, orientation, turns)));
            FlightAttitude.Basis was = start.attitude().basis();
            Quaterniond gated = ShipGate.turn(gate);
            FlightAttitude.Basis want = new FlightAttitude.Basis(turned(gated, was.forward()), turned(gated, was.up()), turned(gated, was.right()));
            String seen = "flyer " + start + " through gate " + gate + " in a ship at " + orientation + " came out " + out + ": "
                    + off(out.attitude().basis(), want);
            assertTrue(same(out.attitude().basis(), want), seen);
            if (roll == 0f) {
                assertEquals(0f, out.roll(), "a flyer with no roll came out with one: " + seen);
            }
        }
    }

    /**
     * Each turn alone carries the whole view: told one turn, a flyer's view after the teleport is its view before turned by it, the top of
     * its screen too, so between the set-down and the hull's exact turn it already looks at the ship as it did aboard.
     */
    @Test
    void oneToldTurnTurnsTheWholeView() {
        Random random = new Random(43);
        for (int i = 0; i < 300; i++) {
            Quaterniond turn = new Quaterniond().rotateY(random.nextDouble() * 6.3).rotateX(random.nextDouble() * 2.0 - 1.0).rotateZ(random.nextDouble() * 2.0 - 1.0);
            View start = new View((float) (random.nextDouble() * 360.0 - 180.0), i % 3 == 0 ? 90f : (float) (random.nextDouble() * 170.0 - 85.0),
                    (float) (random.nextDouble() * 360.0 - 180.0));
            View out = told(start, start.roll(), turn);
            FlightAttitude.Basis want = start.attitude().turnedBy(turn).basis();
            assertTrue(same(out.attitude().basis(), want), "flyer " + start + " turned by " + turn + " came out " + out + ": " + off(out.attitude().basis(), want));
        }
    }

    /** Two turns told before one teleport (its look turned by both) add up: the second turns the top of the screen the first gave. */
    @Test
    void twoToldTurnsBeforeOneTeleportAddUp() {
        Quaterniond first = new Quaterniond().rotateX(Math.toRadians(20));
        Quaterniond second = new Quaterniond().rotateZ(Math.toRadians(-35));
        View start = new View(60f, 10f, 30f);
        Vec3 up = CarriedRoll.upAfter(CarriedRoll.upAfter(null, start.attitude(), first), new FlightAttitude(0f, 0f, 0f), second);
        Quaterniond both = new Quaterniond(second).mul(first);
        FlightAttitude look = FlightAttitude.level(start.yaw, start.pitch).levelTurnedBy(both);
        FlightAttitude out = new FlightAttitude(look.yaw(), look.pitch(), CarriedRoll.rollAt(look.yaw(), look.pitch(), up, 0f));
        FlightAttitude.Basis want = start.attitude().turnedBy(both).basis();
        assertTrue(same(out.basis(), want), "came out " + out + ": " + off(out.basis(), want));
    }

    /** A roll within a hundredth of a degree of level is level, so a turn that ends level leaves exactly none. */
    @Test
    void aRollAllButLevelIsLevel() {
        FlightAttitude.Basis level = FlightAttitude.level(30f, 20f).basis();
        Vec3 nearlyUp = FlightAttitude.level(30f, 20f).roll(0.005).basis().up();
        assertEquals(0f, CarriedRoll.rollAt(30f, 20f, nearlyUp, 5f));
        assertEquals(0f, CarriedRoll.rollAt(30f, 20f, level.up(), 5f));
        Vec3 rolled = FlightAttitude.level(30f, 20f).roll(12.0).basis().up();
        assertEquals(12f, CarriedRoll.rollAt(30f, 20f, rolled, 5f), 1e-3);
    }
}
