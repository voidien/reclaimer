package com.voidreclaimer.space.hold;

import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.world.phys.Vec3;

/**
 * How a body held to the world's blocks rides a ship's deck (the owner's answer of 2026-11-28, {@code n1128f-world-hold-on-deck}), as
 * pure rules over its {@link Hold}: what the deck carries it by at the start of its tick ({@link #carry}), what is kept of that carry
 * once the world's blocks have had their say ({@link #carried}), and what it notes of the deck under it after its own move
 * ({@link #note}). {@code Holds.rideDeck} and {@code Holds.noteDeck} find the ships and sweep the boxes; this decides the carries and the
 * speeds, so a fuzz holds them over any steady deck motion with no game running (the owner's answer {@code n1129c-deck-ride-fuzz},
 * {@code DeckRideTest}).
 */
final class DeckRide {
    private DeckRide() {
    }

    /** Whether a body rides a deck this tick: held to the world's blocks ({@code world}), standing, on a deck it noted after its last move. */
    static boolean riding(Hold hold, boolean world) {
        return hold.deck != null && hold.grounded && world;
    }

    /**
     * The longest carry a deck gives: twice what a ship at the speed limit ({@code shipSpeedLimit}, in blocks a second) flies in a tick
     * (a spinning hull's rim goes faster than its middle), or {@code mostMove} if that is more. A player's is {@code mostMove}, the most
     * of a claim the server takes. Further is a ship that jumped.
     */
    static double most(boolean player, double shipSpeedLimit, double mostMove) {
        return player ? mostMove : Math.max(mostMove, 2.0 * shipSpeedLimit / 20.0);
    }

    /**
     * How far the point of a deck under {@code feet} moved from the deck's pose {@code then} to its pose {@code now}: a deck that slides,
     * turns, rises or sinks takes the body along by this.
     */
    static Vec3 deckMoved(Pose3dc then, Pose3dc now, Vec3 feet) {
        return now.transformPosition(then.transformPositionInverse(feet)).subtract(feet);
    }

    /**
     * The carry a held body is swept by at the start of its tick. One riding a deck ({@link #riding}) is carried as the deck moved under
     * its feet ({@code deckMoved}, null when that deck isn't loaded); one held to the world's blocks off a deck in the air ({@code own}) by
     * the speed it kept leaving one ({@link Hold#inherited}), apart from its own speed, so the air's drag on its own speed takes none of
     * it (the reviewer's finding: a hop fell back by blocks). A carry over {@code most} is a ship that jumped, not one that flew, and none
     * is taken. One that came onto the deck in its last tick has this first carry taken off its speed, which from here on is its speed
     * over the deck, as friction on the deck makes it (the reviewer's finding: else it slid on ahead by its old speed). {@code own} false
     * is a client's copy of a body the server moves: it rides the deck, and its speed is left as the server last gave it.
     */
    static Vec3 carry(Hold hold, boolean world, @Nullable Vec3 deckMoved, boolean own, double most) {
        boolean riding = riding(hold, world);
        boolean arrived = hold.deckArrived;
        hold.deckArrived = false;
        Vec3 carry = Vec3.ZERO;
        if (riding) {
            if (deckMoved != null) {
                carry = deckMoved;
            }
        } else if (own && world) {
            carry = hold.inherited;
        }
        if (!Double.isFinite(carry.lengthSqr()) || carry.length() > most) {
            carry = Vec3.ZERO;
        }
        if (riding && arrived && own) {
            hold.velocity = hold.velocity.subtract(carry);
        }
        hold.deckCarry = Vec3.ZERO;
        if (carry.lengthSqr() == 0.0) {
            hold.inherited = Vec3.ZERO;
        }
        return carry;
    }

    /**
     * Keeps what the world's blocks let a carry move ({@code moved}): the deck's carry of one that rode ({@link Hold#deckCarry}), or the
     * speed kept off a deck ({@link Hold#inherited}); one a world wall stopped keeps none.
     */
    static void carried(Hold hold, boolean riding, Vec3 moved) {
        if (riding) {
            hold.deckCarry = moved;
        } else {
            hold.inherited = moved;
        }
    }

    /**
     * Has {@code hold}, a new hold in the world's frame, ride {@code deck} from its next tick, standing on it, as a body that stood where it
     * now stands did when the deck was at {@code then}: {@code velocity} is its speed over the deck, which the deck's carry adds to. With it
     * goes the tick of pull a standing body keeps, which presses it onto the deck: a player's move comes before that tick's pull, so without
     * it the first move met no deck, and the body was off it and slid.
     */
    static void goOn(Hold hold, UUID deck, Pose3dc then, Vec3 velocity) {
        hold.deck = deck;
        hold.deckPose = new Pose3d(then);
        hold.deckArrived = false;
        hold.inherited = Vec3.ZERO;
        hold.grounded = true;
        hold.velocity = velocity.subtract(hold.exactUp.scale(hold.pull));
    }

    /**
     * Notes the deck a body held to the world's blocks stands on after its move ({@code under}, with its pose now, {@code underPose};
     * both null for none), for {@link #carry} at its next tick. One that left a deck into the air (a jump, a walk off its edge) keeps the
     * deck's last carry ({@link Hold#inherited}), as a body jumping off a moving deck does. One that came onto a deck, from the air, the
     * world's floor or another deck, has its speed in the world as its own, the deck's next carry to be taken off it. One that landed on
     * the world's floor from the air has the speed it kept as its own, for the floor's friction to stop; one that stepped off a deck
     * straight onto the world's floor keeps none. {@code own} false only notes the deck.
     */
    static void note(Hold hold, @Nullable UUID under, @Nullable Pose3dc underPose, boolean own) {
        UUID now = underPose == null ? null : under;
        if (own) {
            if (!hold.grounded) {
                if (hold.deck != null) {
                    hold.inherited = hold.deckCarry;
                }
            } else if (now != null && !now.equals(hold.deck)) {
                hold.velocity = hold.velocity.add(hold.inherited).add(hold.deckCarry);
                hold.inherited = Vec3.ZERO;
                hold.deckArrived = true;
            } else if (now == null) {
                if (hold.deck == null) {
                    hold.velocity = hold.velocity.add(hold.inherited);
                }
                hold.inherited = Vec3.ZERO;
            }
        }
        hold.deck = now;
        if (now == null) {
            hold.deckPose = null;
        } else if (hold.deckPose == null) {
            hold.deckPose = new Pose3d(underPose);
        } else {
            hold.deckPose.set(underPose);
        }
    }
}
