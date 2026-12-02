package com.voidreclaimer.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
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
 * The flying client's side of a portal crossing (idea n1201f-flyer-roll-crossing), its state driven as the client drives it
 * ({@code client/input/ClientFlightRoll}): ticks while it flies, a turn told, the set-down's teleport into a new dimension (a new player,
 * its roll 0), ticks, the hull's exact turn told, its relative teleport, and any move after.
 */
class CrossingRollTest {
    /** How far the view may end from where the turns take it, as the distance between unit vectors (about 0.06°). */
    private static final double EPS = 1e-3;

    /** A view as the client holds it: the server's yaw and pitch (the client's yaw where it turned it), its own roll. */
    private record View(float yaw, float pitch, float roll) {
        FlightAttitude attitude() {
            return new FlightAttitude(yaw, pitch, roll);
        }
    }

    /**
     * {@code client} moved by a teleport whose look the server turned by {@code turn} from its own copy ({@code server}, updated): set
     * absolutely ({@code relative} false, the set-down, on a new player with no roll) or added to the client's own look. The view after,
     * as the client sets it from what {@link CrossingRoll#moved} gave, or as vanilla's teleport left it with nothing given.
     */
    private static View teleported(CrossingRoll client, View before, float[] server, boolean relative, Quaterniondc turn) {
        FlightAttitude look = FlightAttitude.level(server[0], server[1]).levelTurnedBy(turn);
        float yaw = relative ? before.yaw + (look.yaw() - server[0]) : look.yaw();
        float pitch = relative ? Math.max(-90f, Math.min(90f, before.pitch + (look.pitch() - server[1]))) : look.pitch();
        float roll = relative ? before.roll : 0f;
        server[0] = look.yaw();
        server[1] = look.pitch();
        FlightAttitude view = client.moved(yaw, pitch);
        return view == null ? new View(yaw, pitch, roll) : new View(view.yaw(), pitch, view.roll());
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
     * 300 flyers through 300 crossings, the client's state driven through the whole of each (ships yawed any way and tilted up to about
     * 30°, gates any way, a third of the flyers looking straight down or up, a quarter with no roll): each comes out with its whole view
     * turned by the gate's turn alone, one with no roll with none, and a move after the crossing (the client's next teleport, anything)
     * leaves its view as vanilla sets it.
     */
    @Test
    void aCrossingDrivenThroughTheClientsStateTurnsTheWholeView() {
        Random random = new Random(47);
        for (int i = 0; i < 300; i++) {
            Quaterniond orientation = new Quaterniond().rotateY(random.nextDouble() * 6.3).rotateX(random.nextDouble() - 0.5).rotateZ(random.nextDouble() - 0.5);
            int gate = random.nextInt(4);
            int turns = Math.floorMod(StationMath.quarterTurns(orientation) + gate, 4);
            float yaw = (float) (random.nextDouble() * 720.0 - 360.0);
            float pitch = i % 3 == 0 ? (random.nextBoolean() ? 90f : -90f) : (float) (random.nextDouble() * 180.0 - 90.0);
            float roll = i % 4 == 0 ? 0f : (float) (random.nextDouble() * 360.0 - 180.0);
            View start = new View(yaw, pitch, roll);
            CrossingRoll client = new CrossingRoll();
            for (int t = 0; t < 5; t++) {
                client.tick();
            }
            float[] server = {yaw, pitch};
            assertTrue(client.told(ShipGate.setDown(orientation, turns), true, start.attitude(), true, false), "a flyer did not take the set-down's turn");
            View setDown = teleported(client, start, server, false, ShipGate.setDown(orientation, turns));
            for (int t = 0; t < 3; t++) {
                client.tick();
            }
            Quaterniond exact = ShipGate.between(new Quaterniond(), ShipGate.exact(gate, orientation, turns));
            assertTrue(client.told(exact, false, setDown.attitude(), true, false), "a flyer did not take the exact turn");
            View out = teleported(client, setDown, server, true, exact);
            FlightAttitude.Basis was = start.attitude().basis();
            Quaterniond gated = ShipGate.turn(gate);
            FlightAttitude.Basis want = new FlightAttitude.Basis(turned(gated, was.forward()), turned(gated, was.up()), turned(gated, was.right()));
            String seen = "flyer " + start + " through gate " + gate + " in a ship at " + orientation + " came out " + out + ": "
                    + off(out.attitude().basis(), want);
            assertTrue(same(out.attitude().basis(), want), seen);
            if (roll == 0f) {
                assertEquals(0f, out.roll(), "a flyer with no roll came out with one: " + seen);
            }
            assertNull(client.moved(out.yaw() + 40f, 10f), "a move after the crossing turned the view again: " + seen);
        }
    }

    /**
     * Looking straight down with a roll of 30, the set-down's new player has none: the crossing gives the roll the flyer had as it began,
     * not the new player's, and its yaw takes the turn.
     */
    @Test
    void lookingStraightDownTheNewPlayerGetsTheRollItHadBefore() {
        CrossingRoll client = new CrossingRoll();
        Quaterniond quarter = new Quaterniond().rotateY(Math.toRadians(90));
        View start = new View(10f, 90f, 30f);
        float[] server = {10f, 90f};
        client.told(quarter, true, start.attitude(), true, false);
        View out = teleported(client, start, server, false, quarter);
        assertEquals(30f, out.roll(), "the kept roll was lost with the old player: came out " + out);
        assertTrue(same(out.attitude().basis(), start.attitude().turnedBy(quarter).basis()), "came out " + out);
    }

    /** A client not on thrusters (nor a tick ago), or seated or held, takes no turn: the teleport leaves its view as vanilla sets it. */
    @Test
    void aClientNotFlyingOrSeatedOrHeldTakesNoTurn() {
        Quaterniond pitched = new Quaterniond().rotateX(Math.toRadians(20));
        FlightAttitude now = new FlightAttitude(30f, 10f, 0f);
        CrossingRoll walking = new CrossingRoll();
        assertFalse(walking.told(pitched, true, now, false, false), "a client not flying took the turn");
        assertNull(walking.moved(30f, 30f), "a client not flying had its view rolled");
        assertFalse(walking.waiting());
        CrossingRoll seated = new CrossingRoll();
        assertFalse(seated.told(pitched, true, now, true, true), "a seated or held client took the turn");
        assertNull(seated.moved(30f, 30f), "a seated or held client had its view rolled");
        assertFalse(seated.waiting());
    }

    /** A told turn no teleport follows waits {@link CrossingRoll#TURN_TICKS} ticks for one, and then goes, the kept roll with it. */
    @Test
    void aTurnNoTeleportFollowsGoes() {
        Quaterniond pitched = new Quaterniond().rotateX(Math.toRadians(20));
        CrossingRoll client = new CrossingRoll();
        client.told(pitched, true, new FlightAttitude(30f, 10f, 15f), true, false);
        for (int t = 0; t < CrossingRoll.TURN_TICKS; t++) {
            client.tick();
        }
        assertTrue(client.waiting(), "a told turn went before its time");
        client.tick();
        assertFalse(client.waiting(), "a told turn no teleport followed was kept");
        assertNull(client.moved(30f, 30f), "a stale turn rolled the next teleport's view");
    }

    /**
     * The flying state can change between a crossing's two turns, which come 2 server ticks apart to different players (the set-down's to
     * the old one, the exact turn to the one on the far side): a body held on a tilted deck in deep space hovers on Earth, one standing on
     * Earth flies in zero-G. 200 such crossings with no roll (ships tilted up to about 30°), each not taking the set-down's turn (not
     * flying, or held) but flying when the exact turn comes: the exact turn is dropped, and the view comes out turned by the gate alone, as
     * the server's teleports turn its yaw and pitch, with no roll; taken alone it would tip the roll by the ship's tilt.
     */
    @Test
    void aLaterTurnWithoutTheCrossingsFirstIsDropped() {
        Random random = new Random(53);
        for (int i = 0; i < 200; i++) {
            Quaterniond orientation = new Quaterniond().rotateY(random.nextDouble() * 6.3).rotateX(random.nextDouble() - 0.5).rotateZ(random.nextDouble() - 0.5);
            int gate = random.nextInt(4);
            int turns = Math.floorMod(StationMath.quarterTurns(orientation) + gate, 4);
            float yaw = (float) (random.nextDouble() * 720.0 - 360.0);
            float pitch = (float) (random.nextDouble() * 170.0 - 85.0);
            View start = new View(yaw, pitch, 0f);
            boolean held = i % 2 == 0;
            CrossingRoll client = new CrossingRoll();
            float[] server = {yaw, pitch};
            assertFalse(client.told(ShipGate.setDown(orientation, turns), true, start.attitude(), held, held), "a client not flying or held took the set-down's turn");
            View setDown = teleported(client, start, server, false, ShipGate.setDown(orientation, turns));
            for (int t = 0; t < 2; t++) {
                client.tick();
            }
            Quaterniond exact = ShipGate.between(new Quaterniond(), ShipGate.exact(gate, orientation, turns));
            String what = (held ? "held" : "not flying") + " at the set-down, " + start + " through gate " + gate + " in a ship at " + orientation;
            boolean taken = client.told(exact, false, setDown.attitude(), true, false);
            View out = teleported(client, setDown, server, true, exact);
            FlightAttitude.Basis was = start.attitude().basis();
            Quaterniond gated = ShipGate.turn(gate);
            FlightAttitude.Basis want = new FlightAttitude.Basis(turned(gated, was.forward()), turned(gated, was.up()), turned(gated, was.right()));
            String seen = what + " came out " + out + ": " + off(out.attitude().basis(), want);
            assertEquals(0f, out.roll(), "a flyer with no roll came out with one: " + seen);
            assertTrue(same(out.attitude().basis(), want), seen);
            assertFalse(taken, "the exact turn was taken alone: " + seen);
        }
    }

    /**
     * A crossing's first turn starts afresh: one flown through (its roll kept) followed, within {@link CrossingRoll#TURN_TICKS}, by a
     * crossing whose set-down finds the client not flying leaves nothing for that crossing's later turn to go on.
     */
    @Test
    void aFirstTurnForgetsTheCrossingBefore() {
        Quaterniond pitched = new Quaterniond().rotateX(Math.toRadians(20));
        CrossingRoll client = new CrossingRoll();
        assertTrue(client.told(pitched, true, new FlightAttitude(30f, 10f, 15f), true, false));
        assertNotNull(client.moved(30f, 30f));
        assertFalse(client.told(pitched, true, new FlightAttitude(30f, 10f, 0f), false, false), "a client not flying took the set-down's turn");
        assertFalse(client.waiting(), "a set-down not taken kept the crossing before's roll");
        assertFalse(client.told(pitched, false, new FlightAttitude(30f, 10f, 0f), true, false), "a later turn went on the crossing before's");
        assertNull(client.moved(30f, 30f));
    }

    /**
     * A crossing ends with its later turn's view (the final review of 12-02): a flyer that took both turns, then within
     * {@link CrossingRoll#TURN_TICKS} sits at a Helm whose seat cannot be placed on the next crossing, is told that crossing's later turn
     * with no first (a pilot gets no set-down turn). It is dropped, not taken on the finished crossing's kept roll.
     */
    @Test
    void aCrossingEndsWithItsLaterTurn() {
        Quaterniond pitched = new Quaterniond().rotateX(Math.toRadians(20));
        CrossingRoll client = new CrossingRoll();
        assertTrue(client.told(pitched, true, new FlightAttitude(30f, 10f, 15f), true, false));
        assertNotNull(client.moved(30f, 30f), "the set-down's view");
        assertTrue(client.told(pitched, false, new FlightAttitude(30f, 30f, 15f), true, false), "the exact turn after the set-down's");
        assertNotNull(client.moved(30f, 50f), "the exact turn's view");
        assertFalse(client.waiting(), "a crossing's kept roll outlived its later turn");
        for (int t = 0; t < 5; t++) {
            client.tick();
        }
        assertFalse(client.told(pitched, false, new FlightAttitude(30f, 50f, 0f), true, false), "a later turn with no first went on the crossing before's");
        assertNull(client.moved(30f, 70f));
    }
}
