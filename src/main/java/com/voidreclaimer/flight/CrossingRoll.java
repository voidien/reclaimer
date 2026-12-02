package com.voidreclaimer.flight;

import javax.annotation.Nullable;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniondc;

/**
 * What a flying client keeps of its roll through a portal crossing's turns (idea n1201f-flyer-roll-crossing), as plain state the client
 * drives ({@code client/input/ClientFlightRoll}) so the whole sequence can be unit tested: the server tells a turn
 * ({@code network/CrewTurnPayload}, {@link #told}), the teleport that follows gives the new look ({@link #moved}, which says the view to
 * take), the client ticks between ({@link #tick}). Kept by the client, not on its player, so it outlives the new player a crossing into
 * another dimension makes, whose roll starts at 0. Only a flyer on thrusters (or one a tick ago: the new player is not yet seen flying)
 * that nothing seats or holds takes a turn; anyone else's view has no roll of its own.
 */
public final class CrossingRoll {
    /** How long a told turn waits for its teleport, in client ticks: a crossing's set-down into a new dimension takes a few. */
    public static final int TURN_TICKS = 100;

    /** Where the top of the screen goes once the next teleport has turned the view ({@link CarriedRoll#upAfter}); null with none told. */
    @Nullable
    private Vec3 turnedUp;
    /**
     * The roll as the first of a crossing's told turns came, NaN with none: a view the turns leave looking straight down or up keeps it,
     * its yaw taking the rest ({@link CarriedRoll#view}), so a flyer with no roll still has none.
     */
    private float keptRoll = Float.NaN;
    /** Ticks since a turn was last told or applied: after {@link #TURN_TICKS} a turn no teleport followed, and the kept roll, go. */
    private int age;
    /** Whether the turn told is a crossing's later one: a crossing has exactly one, so once its view is taken the crossing is over. */
    private boolean later;

    /**
     * The server's next teleport turns this client's view by {@code turn}, the crossing's {@code first} turn (the set-down) or a later one
     * (the hull's exact turn); its view is {@code now}. Noted, and true, only for a client {@code flying} on thrusters (now or a tick ago)
     * and not {@code aboard} (seated or held: such a view has no roll of its own, and a pilot seated again straight after the set-down is not
     * yet a passenger, so the server tells it nothing either). A first turn starts the crossing afresh, whatever an earlier one left; a
     * later one is taken only if this crossing's first was: the exact turn undoes the set-down's tilt, so taken alone it would tip the roll
     * by the ship's tilt (a body held on the deck in deep space that hovers on Earth when the exact turn comes, or one standing on Earth
     * that flies in zero-G). A view that took neither keeps the turn the server's teleports give its yaw and pitch, the gate's alone.
     */
    public boolean told(Quaterniondc turn, boolean first, FlightAttitude now, boolean flying, boolean aboard) {
        if (first) {
            reset();
        }
        if (!flying || aboard || (!first && Float.isNaN(keptRoll))) {
            return false;
        }
        turnedUp = CarriedRoll.upAfter(turnedUp, now, turn);
        if (first) {
            keptRoll = now.roll();
        }
        later = !first;
        age = 0;
        return true;
    }

    /**
     * The server moved this client, giving it the look {@code yaw} and {@code pitch}: with a turn told before, the view to take, that
     * look rolled to bring the top of the screen where the turns took it (its yaw turned instead, straight down or up); null with none,
     * and null for every move after until a turn is told again. The view a later turn gives ends its crossing: the kept roll goes too, so
     * a later turn of the next crossing told without that crossing's first (a pilot whose seat could not be placed) is not taken on it.
     */
    @Nullable
    public FlightAttitude moved(float yaw, float pitch) {
        if (turnedUp == null) {
            return null;
        }
        FlightAttitude view = CarriedRoll.view(yaw, pitch, turnedUp, keptRoll);
        if (later) {
            reset();
        } else {
            turnedUp = null;
            age = 0;
        }
        return view;
    }

    /** A client tick: a turn told, or the kept roll, more than {@link #TURN_TICKS} ago goes. */
    public void tick() {
        if (waiting() && ++age > TURN_TICKS) {
            reset();
        }
    }

    /** Whether a turn or a kept roll is held. */
    public boolean waiting() {
        return turnedUp != null || !Float.isNaN(keptRoll);
    }

    /** Forgets everything: leaving a world. */
    public void reset() {
        turnedUp = null;
        keptRoll = Float.NaN;
        age = 0;
        later = false;
    }
}
