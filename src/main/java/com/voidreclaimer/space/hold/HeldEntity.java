package com.voidreclaimer.space.hold;

import javax.annotation.Nullable;

/** Every entity can be held (mixed into {@code Entity} by {@code HeldEntityMixin}); this reads and sets its hold. */
public interface HeldEntity {
    @Nullable
    Hold void_reclaimer$hold();

    void void_reclaimer$setHold(@Nullable Hold hold);
}
