package com.voidreclaimer.space.hold;

/**
 * Whether a hold the server starts is one it placed itself, so its word to the body's own client is marked ({@code HeldStatePayload.placed}),
 * and what that client does with such a word. The server notes the server tick it moved a body itself ({@link Holds#serverMoved}: every
 * position it tells a player, a teleport, a park in another's place or a pull-back of a move; a wake's stand); a hold it starts that tick
 * or within {@link #TICKS} after is the server's (the hold rule takes a body woken on a level deck a tick after the wake's teleport), and so
 * is a hold resumed from a save. Pure.
 */
final class ServerPlaced {
    /** How many ticks after the server moved a body a hold it starts there is still one it placed. */
    static final int TICKS = 2;
    /** No move noted. */
    static final long NEVER = Long.MIN_VALUE;

    private ServerPlaced() {}

    /** Whether a hold started at server tick {@code now} follows the server's own move of the body at {@code movedAt} ({@link #NEVER} for none). */
    static boolean within(long movedAt, long now) {
        return movedAt != NEVER && now >= movedAt && now - movedAt <= TICKS;
    }

    /**
     * Whether a client's own player taken into a new frame keeps its own place there, read through its copy of the ship, rather than the
     * word's feet and speed: only when the server did not place the hold ({@code placed}) and did not just move the body with its word
     * ({@code movedByServer}, a teleport heard this client tick or the last). One that landed by its own flight is where it sees itself.
     */
    static boolean ownPlace(boolean placed, boolean movedByServer) {
        return !placed && !movedByServer;
    }
}
