package com.voidreclaimer.client.debug;

import java.util.ArrayList;
import java.util.List;

/**
 * The queue behind {@code /vrclient holdack} ({@link AckHold}): while armed, the first teleport confirmation handed in opens a window of
 * {@link #ticks} client ticks; it and every confirmation after it in that window are held, then all go out together, in the order they
 * came, when the window ends. Held 21 ticks or more, the server's vanilla resend of the teleport (sent after 20 ticks with no
 * confirmation) happens every time, and the last confirmation, the resend's, is the one the server takes. Turning it off (0) sends
 * everything held at once. No game classes, so it is unit-tested ({@code AckHoldQueueTest}).
 */
public final class AckHoldQueue<P> {
    private final int cap;
    private final List<P> held = new ArrayList<>();
    private int ticks;
    /** Client ticks since the window opened, or -1 with nothing held. */
    private int age = -1;

    public AckHoldQueue(int cap) {
        this.cap = Math.max(0, cap);
    }

    /** Sets the hold, kept to 0 to the cap; 0 turns it off and returns everything held, oldest first, to send now. */
    public List<P> setTicks(int wanted) {
        ticks = Math.max(0, Math.min(cap, wanted));
        return ticks == 0 ? releaseAll() : List.of();
    }

    public int ticks() {
        return ticks;
    }

    public int cap() {
        return cap;
    }

    /** How many confirmations are held. */
    public int held() {
        return held.size();
    }

    /** True if {@code ack} is held (the caller must not send it now); false with the hold off, so the caller sends it. */
    public boolean offer(P ack) {
        if (ticks == 0) {
            return false;
        }
        if (held.isEmpty()) {
            age = 0;
        }
        held.add(ack);
        return true;
    }

    /** One client tick: everything held, oldest first, once the window has lasted {@link #ticks}; else nothing. */
    public List<P> tick() {
        if (held.isEmpty()) {
            return List.of();
        }
        age++;
        return age >= ticks ? releaseAll() : List.of();
    }

    /** Forgets everything held without sending it (leaving the world: the connection is gone). */
    public void clear() {
        held.clear();
        age = -1;
    }

    private List<P> releaseAll() {
        List<P> out = List.copyOf(held);
        clear();
        return out;
    }
}
