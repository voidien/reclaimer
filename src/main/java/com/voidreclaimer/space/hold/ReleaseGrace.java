package com.voidreclaimer.space.hold;

/**
 * A short grace from vanilla's "moved too quickly" check after the server lets a held player go. While held, vanilla reads the player's move
 * packets as the server's own position ({@code mixin/HeldMovePacketMixin}), so the place it measures the first packet after the let-go from
 * is the server's copy, and the client's own place lags it by the frame's travel over the network's delay: about 15 blocks at 100 b/s with
 * 150 ms of lag, over vanilla's 10. For {@link #TICKS} server ticks after the let-go, a packet whose gap is at most the world speed the frame
 * carried the player at times {@link #TICKS} is not "too quick"; a bigger gap, a later packet or a let-go at no speed is checked as before.
 * Only the server starts and ends a hold, so a client cannot open the window itself. Pure.
 */
public final class ReleaseGrace {
    /** How many server ticks after a let-go the grace lasts, and how many ticks of the carried speed a gap may be: 500 ms of round trip. */
    public static final int TICKS = 10;

    /** When the server let a body go (its {@code getTickCount}) and the world speed the frame carried it at then, in blocks a tick. */
    public record Mark(long at, double speed) {}

    private ReleaseGrace() {}

    /** Whether a packet {@code gap} blocks from where vanilla measures it, at server tick {@code now}, is spared after the let-go {@code mark} (null for none). */
    static boolean allows(Mark mark, long now, double gap) {
        return mark != null && now >= mark.at() && now - mark.at() <= TICKS && gap <= mark.speed() * TICKS;
    }
}
