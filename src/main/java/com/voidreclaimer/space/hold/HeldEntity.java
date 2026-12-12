package com.voidreclaimer.space.hold;

import javax.annotation.Nullable;

/** Every entity can be held (mixed into {@code Entity} by {@code HeldEntityMixin}); this reads and sets its hold. */
public interface HeldEntity {
    @Nullable
    Hold void_reclaimer$hold();

    void void_reclaimer$setHold(@Nullable Hold hold);

    /** The server tick ({@code getTickCount}) the server last moved this body itself ({@link Holds#serverMoved}), {@link ServerPlaced#NEVER} for none. Server only. */
    long void_reclaimer$serverMoved();

    void void_reclaimer$setServerMoved(long gameTime);

    /** The server's last let-go of this body from a hold ({@link ReleaseGrace}), null for none. Server only, never saved. */
    @Nullable
    ReleaseGrace.Mark void_reclaimer$released();

    void void_reclaimer$setReleased(@Nullable ReleaseGrace.Mark mark);
}
