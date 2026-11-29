package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ryanhcode.sable.companion.math.Pose3d;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/**
 * The deck ride's rules ({@link DeckRide}), held over any steady deck motion with no game running (the owner's answer
 * {@code n1129c-deck-ride-fuzz}): a body held to the world's blocks standing on a deck that slides, climbs, sinks or spins stays on its
 * spot, and one that hops lands back on it, a mob's step and a player's alike. The body's own tick is a small copy of a held mob's
 * ({@code Holds}): the deck's carry, then its pull along its frame's down, the ground's friction or the air's drag on its own speed, its
 * move onto the deck (a flat one, its top at the deck's y = 0), and what it notes of the deck under it. The two slips the reviewer found
 * in the first build are what this holds against: a hop's kept carry dragged by the air (it fell back by blocks), and a landing that kept
 * the deck's speed as its own (it slid on ahead).
 */
class DeckRideTest {
    private static final UUID DECK = new UUID(7L, 7L);
    private static final double PULL = 0.08;
    /** A player's walk on a plain block (vanilla's friction 0.6, its walk and air speeds); it pushes nothing here: no key is held. */
    private static final double FRICTION = 0.6;
    private static final double JUMP = 0.42;
    /** A player's longest carry (the most of a claim the server takes), and a mob's at the default ship speed limit (200 b/s). */
    private static final double PLAYER_MOST = Holds.MOST_MOVE;
    private static final double MOB_MOST = 2.0 * 200.0 / 20.0;
    /** The fastest climb, in blocks a tick, of a deck the hop runs jump from. */
    private static final double CLIMB_MOST = 0.29;

    /**
     * A deck flying steadily: {@code velocity} blocks a tick, turning {@code spin} radians a tick about the world's up through its middle.
     * Its pose is one live object that each {@link #at} moves, as a ship's {@code logicalPose()} is: a hold that kept that object, not a
     * copy, would see the deck never move.
     */
    private static final class Deck {
        final Vec3 start;
        final Vec3 velocity;
        final double spin;
        private final Pose3d live = new Pose3d();

        Deck(Vec3 start, Vec3 velocity, double spin) {
            this.start = start;
            this.velocity = velocity;
            this.spin = spin;
        }

        Pose3d at(int tick) {
            Vec3 at = start.add(velocity.scale(tick));
            live.set(new Pose3d(new Vector3d(at.x, at.y, at.z), new Quaterniond().rotateY(spin * tick), new Vector3d(), new Vector3d(1.0, 1.0, 1.0)));
            return live;
        }

        @Override
        public String toString() {
            return "Deck[start=" + start + ", velocity=" + velocity + ", spin=" + spin + "]";
        }
    }

    /** A body held to the world's blocks, standing on {@code deck} at its local {@code spot}, ticked as a held mob or player is. */
    private static final class Rider {
        final Deck deck;
        final Hold hold;
        final double most;
        final boolean own;
        final boolean player;
        int tick;

        Rider(Deck deck, Vec3 spot, boolean player, boolean own) {
            this.deck = deck;
            this.player = player;
            this.most = player ? PLAYER_MOST : MOB_MOST;
            this.own = own;
            this.hold = new Hold(Holds.WORLD, Direction.UP, PULL, deck.at(0).transformPosition(spot));
            // Already on the deck, not coming onto it: a body that came on would have its speed in the world, none, taken as its own.
            hold.grounded = true;
            hold.deck = DECK;
            hold.deckPose = new Pose3d(deck.at(0));
        }

        void tick() {
            tick++;
            Pose3d now = deck.at(tick);
            boolean riding = DeckRide.riding(hold, true);
            Vec3 moved = riding ? DeckRide.deckMoved(hold.deckPose, now, hold.feet) : null;
            Vec3 carry = DeckRide.carry(hold, true, moved, own, most);
            hold.feet = hold.feet.add(carry);
            DeckRide.carried(hold, riding, carry);
            Vec3 up = new Vec3(0.0, 1.0, 0.0);
            if (player) {
                // A player's step is HeldWalk's: the push (none), the move, then friction by whether it stood before, and the pull.
                boolean stood = hold.grounded;
                hold.velocity = HeldWalk.step(hold.velocity, Vec3.ZERO, up, stood, FRICTION, 0.1, 0.02, PULL, velocity -> move(now, velocity, up));
            } else {
                // A held mob's tick (Holds): the pull along down, the ground's friction across up when it stands, then the move.
                Vec3 velocity = hold.velocity.add(up.scale(-PULL));
                Vec3 normal = up.scale(velocity.dot(up));
                if (hold.grounded) {
                    velocity = normal.add(velocity.subtract(normal).scale(Holds.GROUND_FRICTION));
                }
                hold.velocity = move(now, velocity, up);
            }
            DeckRide.note(hold, hold.grounded ? DECK : null, hold.grounded ? now : null, own);
        }

        /** Moves the feet by {@code velocity} onto the deck at {@code now} (a flat one, its top at y = 0): returns the speed kept. */
        private Vec3 move(Pose3d now, Vec3 velocity, Vec3 up) {
            Vec3 feet = hold.feet.add(velocity);
            Vec3 local = now.transformPositionInverse(feet);
            hold.grounded = local.y <= 1.0e-9;
            if (hold.grounded) {
                // The deck stops its fall: on its top, with no speed into it. The deck turns only about the world's up, so stays level.
                feet = now.transformPosition(new Vec3(local.x, 0.0, local.z));
                velocity = velocity.subtract(up.scale(Math.min(0.0, velocity.dot(up))));
            }
            hold.feet = feet;
            return velocity;
        }

        /** A jump from the deck, a player's by HeldWalk's rule and a mob's as a held mob's is set. */
        void hop() {
            Vec3 up = new Vec3(0.0, 1.0, 0.0);
            hold.velocity = player ? HeldWalk.jump(hold.velocity, up, hold.grounded, JUMP, null, false) : hold.velocity.add(up.scale(JUMP));
        }

        Vec3 onDeck() {
            return deck.at(tick).transformPositionInverse(hold.feet);
        }

        /** Ticks until it is back on the deck, at most {@code limit} ticks; false if it never lands. */
        boolean landWithin(int limit) {
            for (int i = 0; i < limit; i++) {
                tick();
                if (hold.grounded) {
                    return true;
                }
            }
            return false;
        }
    }

    private static Vec3 randomVelocity(Random random, double most) {
        Vec3 way = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.5, random.nextGaussian()).normalize();
        return way.scale(random.nextDouble() * most * 0.9);
    }

    private static Vec3 randomSpot(Random random) {
        return new Vec3(random.nextDouble() * 20.0 - 10.0, 0.0, random.nextDouble() * 20.0 - 10.0);
    }

    @Test
    void aBodyStandingOnAnySteadyDeckStaysOnItsSpot() {
        Random random = new Random(1129L);
        for (int run = 0; run < 400; run++) {
            boolean player = run % 2 == 0;
            double most = player ? PLAYER_MOST : MOB_MOST;
            Vec3 spot = randomSpot(random);
            double spin = (random.nextDouble() - 0.5) * 0.04;
            // The rim's turn is part of the carry: keep the whole of it under the longest carry, or the ride is a jump by design.
            Vec3 velocity = randomVelocity(random, most - Math.abs(spin) * spot.length() - 0.01);
            Deck deck = new Deck(new Vec3(random.nextDouble() * 1000.0, 230.0, random.nextDouble() * 1000.0), velocity, spin);
            Rider rider = new Rider(deck, spot, player, true);
            for (int i = 0; i < 100; i++) {
                rider.tick();
                assertTrue(rider.hold.grounded, () -> "run " + deck + " " + spot + ": left the deck at tick " + rider.tick);
            }
            assertEquals(0.0, rider.onDeck().distanceTo(spot), 1.0e-6, () -> "run " + deck + ": moved off its spot " + spot);
            assertEquals(0.0, rider.hold.velocity.horizontalDistance(), 1.0e-6, () -> "run " + deck + ": its own speed over the deck");
        }
    }

    @Test
    void aBodyThatHopsOnASlidingClimbingOrSinkingDeckLandsBackOnItsSpot() {
        Random random = new Random(291129L);
        for (int run = 0; run < 400; run++) {
            boolean player = run % 2 == 0;
            double most = player ? PLAYER_MOST : MOB_MOST;
            Vec3 spot = randomSpot(random);
            // A climb under 0.3 b/t: in the game a deck climbing faster than about 0.34 b/t has its hull stop the carry a hop kept (the
            // reviewer's note, idea n1129d-climbing-deck-hop for a GameTest), so the fuzz holds only the climbs the game does.
            Vec3 velocity = randomVelocity(random, most);
            Vec3 climb = new Vec3(velocity.x, Math.min(velocity.y, CLIMB_MOST), velocity.z);
            Deck deck = new Deck(new Vec3(random.nextDouble() * 1000.0, 230.0, random.nextDouble() * 1000.0), climb, 0.0);
            Rider rider = new Rider(deck, spot, player, true);
            for (int i = 0; i < 5; i++) {
                rider.tick();
            }
            rider.hop();
            rider.tick();
            assertTrue(!rider.hold.grounded, () -> "run " + deck + ": the hop never left the deck");
            assertTrue(rider.landWithin(60), () -> "run " + deck + ": never landed");
            for (int i = 0; i < 10; i++) {
                rider.tick();
            }
            assertTrue(rider.hold.grounded, () -> "run " + deck + ": not on the deck after landing");
            assertEquals(0.0, rider.onDeck().distanceTo(spot), 1.0e-6, () -> "run " + deck + ": landed off its spot " + spot + " at " + rider.onDeck());
        }
    }

    @Test
    void aHopOffASpinningDeckFliesStraightAtTheSpeedItLeftWith() {
        // Off the deck it goes on as it left, with no frame's turn: the speed it kept is the rim's last carry, not dragged by the air.
        Deck deck = new Deck(new Vec3(100.0, 230.0, 100.0), Vec3.ZERO, 0.03);
        Rider rider = new Rider(deck, new Vec3(8.0, 0.0, 0.0), true, true);
        for (int i = 0; i < 5; i++) {
            rider.tick();
        }
        rider.hop();
        rider.tick();
        assertTrue(!rider.hold.grounded, "the hop left the deck");
        Vec3 rim = rider.hold.inherited;
        assertTrue(rim.horizontalDistance() > 0.2, "it kept the rim's carry: " + rim);
        Vec3 left = rider.hold.feet;
        rider.tick();
        rider.tick();
        assertTrue(!rider.hold.grounded, "still in the air");
        Vec3 across = rider.hold.feet.subtract(left);
        assertEquals(0.0, new Vec3(across.x, 0.0, across.z).distanceTo(new Vec3(rim.x * 2.0, 0.0, rim.z * 2.0)), 1.0e-6, "flew straight at the rim's speed");
    }

    @Test
    void aDeckThatJumpsFurtherThanTheLongestCarryLeavesTheBodyBehind() {
        Deck deck = new Deck(new Vec3(0.0, 230.0, 0.0), new Vec3(PLAYER_MOST + 0.5, 0.0, 0.0), 0.0);
        Rider rider = new Rider(deck, Vec3.ZERO, true, true);
        Vec3 before = rider.hold.feet;
        rider.tick();
        assertEquals(before.x, rider.hold.feet.x, 1.0e-9, "a jump is not carried");
        assertEquals(Vec3.ZERO, rider.hold.deckCarry);
    }

    @Test
    void theLongestCarryIsAPlayersClaimOrTwiceAShipAtTheSpeedLimit() {
        assertEquals(Holds.MOST_MOVE, DeckRide.most(true, 200.0, Holds.MOST_MOVE), 1.0e-12, "a player's: the most of a claim");
        assertEquals(20.0, DeckRide.most(false, 200.0, Holds.MOST_MOVE), 1.0e-12, "a mob's: twice 10 blocks a tick");
        assertEquals(Holds.MOST_MOVE, DeckRide.most(false, 20.0, Holds.MOST_MOVE), 1.0e-12, "a mob's under a low limit: the claim's most");
        assertEquals(Holds.MOST_MOVE, DeckRide.most(true, 2000.0, Holds.MOST_MOVE), 1.0e-12, "a player's is never the ship's");
    }

    @Test
    void aBodyOnADeckThatIsNotLoadedIsNotCarried() {
        // The deck it noted is gone from the loaded ships: no carry, and nothing kept of one, even just after it came on.
        Hold hold = new Hold(Holds.WORLD, Direction.UP, PULL, Vec3.ZERO);
        hold.grounded = true;
        hold.deck = DECK;
        hold.deckPose = new Pose3d();
        hold.deckArrived = true;
        hold.velocity = new Vec3(0.3, 0.0, 0.0);
        hold.inherited = new Vec3(0.4, 0.0, 0.0);
        hold.deckCarry = new Vec3(0.4, 0.0, 0.0);
        assertTrue(DeckRide.riding(hold, true));
        Vec3 carry = DeckRide.carry(hold, true, null, true, PLAYER_MOST);
        assertEquals(Vec3.ZERO, carry);
        assertEquals(Vec3.ZERO, hold.inherited);
        assertEquals(Vec3.ZERO, hold.deckCarry);
        assertTrue(!hold.deckArrived, "the arrival is spent");
        assertEquals(new Vec3(0.3, 0.0, 0.0), hold.velocity, "its own speed is left");
    }

    @Test
    void aClientsCopyRidesTheDeckButKeepsTheSpeedTheServerGaveIt() {
        // own false: a client's copy of a body the server moves. It lands on a deck with a speed of its own, which the deck's carry
        // leaves as the server gave it; only the server's move takes the first carry off it.
        Deck deck = new Deck(new Vec3(0.0, 230.0, 0.0), new Vec3(0.5, 0.0, 0.0), 0.0);
        Hold hold = new Hold(Holds.WORLD, Direction.UP, PULL, deck.at(0).transformPosition(Vec3.ZERO));
        hold.grounded = true;
        hold.velocity = new Vec3(0.2, 0.0, 0.0);
        hold.deckArrived = true;
        DeckRide.note(hold, DECK, deck.at(0), false);
        Vec3 carry = DeckRide.carry(hold, true, DeckRide.deckMoved(hold.deckPose, deck.at(1), hold.feet), false, PLAYER_MOST);
        assertEquals(0.5, carry.x, 1.0e-9, "rides the deck");
        assertEquals(0.2, hold.velocity.x, 1.0e-9, "its speed is the server's");
    }

    @Test
    void aBodyThatStepsOffADeckStraightOntoTheWorldsFloorKeepsNoneOfItsSpeed() {
        Hold hold = new Hold(Holds.WORLD, Direction.UP, PULL, Vec3.ZERO);
        hold.grounded = true;
        DeckRide.note(hold, DECK, new Deck(Vec3.ZERO, Vec3.ZERO, 0.0).at(0), true);
        hold.deckCarry = new Vec3(0.4, 0.0, 0.0);
        hold.inherited = new Vec3(0.4, 0.0, 0.0);
        DeckRide.note(hold, null, null, true);
        assertEquals(Vec3.ZERO, hold.inherited);
        assertEquals(Vec3.ZERO, hold.velocity);
        assertEquals(null, hold.deck);
    }
}
