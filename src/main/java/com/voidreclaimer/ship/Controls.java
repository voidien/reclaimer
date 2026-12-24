package com.voidreclaimer.ship;

import java.util.Objects;
import java.util.UUID;
import javax.annotation.Nullable;

/**
 * Who flies a vessel with Crew Stations, and what the controls key does (multi-seat bridges): pure, by ids. One person flies at a time.
 * Whoever sits in the Helm flies unless they let go; someone at a Crew Station flies only once they took the controls or were handed
 * them. Nobody takes them from someone who is flying: they ask, and the one flying hands them over with the same key. Nothing of it is
 * saved. {@link CrewControls} reads the seats and does what a press says.
 */
public final class Controls {
    /** How long an ask stands, in ticks: ten seconds. */
    public static final int ASK_TICKS = 200;
    /** An ask is still answered this long after its last line has gone from the screen, so a press made on reading it is no press for nobody. */
    public static final int ASK_GRACE = 20;
    /** Whoever has just come to fly by a press flies on through one more in this many ticks: a double press must not give the controls away again. */
    public static final int SETTLE_TICKS = 10;

    private Controls() {}

    /** What a press did. */
    public enum Did {
        /** Nobody flew: the one who pressed flies now. */
        TOOK,
        /** Somebody else flies: they are asked. */
        ASKED,
        /** Somebody else flies, and another's ask is before them. */
        ANOTHER_ASKS,
        /** The one flying handed the controls to the one who asked. */
        HANDED,
        /** The one flying at a Crew Station gave them back to the Helm's sitter. */
        GAVE_BACK,
        /** The one flying let go, and nobody flies. */
        LET_GO,
        /** Nothing. */
        NOTHING
    }

    /**
     * Who sits where.
     *
     * @param helm  who sits in the Helm, or null
     * @param letGo whether they let go of the controls
     * @param crew  who flies from a Crew Station, or null
     */
    public record Seats(@Nullable UUID helm, boolean letGo, @Nullable UUID crew) {
        /** Who flies, or null. */
        @Nullable
        public UUID flier() {
            return crew != null ? crew : letGo ? null : helm;
        }

        /** The same seats with {@code who} flying: the Helm's own sitter flies from the Helm, anyone else from their Crew Station. */
        Seats flownBy(UUID who) {
            return new Seats(helm, false, who.equals(helm) ? null : who);
        }
    }

    /** Somebody's ask for the controls, and the last tick it is answered at. */
    public record Ask(UUID who, long until) {}

    /** What came of a press: the seats and the ask after it, and the other one it is about (who was asked, or who has the controls now), if any. */
    public record Press(Did did, Seats seats, @Nullable Ask ask, @Nullable UUID other) {}

    /**
     * The controls key pressed by {@code who}, seated at this vessel's Helm or at a Crew Station of it.
     *
     * @param stations whether the vessel has a Crew Station: with none the Helm's sitter cannot let go, and the key does nothing
     * @param ask      the ask that stands, from someone still seated, or null
     * @param since    the tick the one flying came to fly by a press, or a long time ago
     */
    public static Press press(UUID who, boolean stations, Seats seats, @Nullable Ask ask, long now, long since) {
        UUID flier = seats.flier();
        Ask standing = ask != null && now <= ask.until() && !ask.who().equals(flier) ? ask : null;
        if (flier == null) {
            return new Press(Did.TOOK, seats.flownBy(who), null, null);
        }
        if (!flier.equals(who)) {
            if (standing != null && !standing.who().equals(who)) {
                return new Press(Did.ANOTHER_ASKS, seats, standing, standing.who());
            }
            return new Press(Did.ASKED, seats, new Ask(who, now + ASK_TICKS + ASK_GRACE), flier);
        }
        if (now - since < SETTLE_TICKS) {
            return new Press(Did.NOTHING, seats, standing, null);
        }
        if (standing != null) {
            return new Press(Did.HANDED, seats.flownBy(standing.who()), null, standing.who());
        }
        if (seats.crew() != null) {
            Seats after = new Seats(seats.helm(), false, null);
            return after.helm() == null ? new Press(Did.LET_GO, after, null, null) : new Press(Did.GAVE_BACK, after, null, after.helm());
        }
        return stations ? new Press(Did.LET_GO, new Seats(seats.helm(), true, null), null, null) : new Press(Did.NOTHING, seats, null, null);
    }

    /**
     * The controls given to {@code who}, seated aboard as for {@link #press}, by a computer (the Helm's {@code giveControls}): whoever flies has them no
     * more, and nobody is asked. An ask of somebody else stands, now to the new hand. NOTHING when they fly already.
     */
    public static Press give(UUID who, Seats seats, @Nullable Ask ask) {
        UUID flier = seats.flier();
        if (who.equals(flier)) {
            return new Press(Did.NOTHING, seats, ask, null);
        }
        return new Press(flier == null ? Did.TOOK : Did.HANDED, seats.flownBy(who), ask != null && ask.who().equals(who) ? null : ask, flier);
    }

    /** Whether two seatings have the same one flying. */
    static boolean sameFlier(Seats a, Seats b) {
        return Objects.equals(a.flier(), b.flier());
    }
}
