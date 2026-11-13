package com.voidreclaimer.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Milestone toasts wait while a screen is open (i175, 2026-11-13): a toast draws at the top right, over a block screen's right side (the
 * Probe Launcher's Blind and Map buttons, the Fabricator's queue, the Journal's text), so one reached with a screen open is held and shown
 * as it closes, in the order reached. The chat doesn't count as a screen here: a toast doesn't cover it. No game classes, so it is
 * unit-tested; {@code client/input/ClientReplicatorController} hands toasts in and lets them out each tick.
 */
public final class ToastWait<T> {
    private final List<T> held = new ArrayList<>();

    /** Shows {@code toast} through {@code show} now, after any held before it, or holds it while {@code screenOpen}. */
    public void offer(T toast, boolean screenOpen, Consumer<T> show) {
        held.add(toast);
        release(screenOpen, show);
    }

    /** Shows every held toast, in the order they came, once no screen is open. */
    public void release(boolean screenOpen, Consumer<T> show) {
        if (screenOpen || held.isEmpty()) {
            return;
        }
        List<T> out = new ArrayList<>(held);
        held.clear();
        out.forEach(show);
    }

    public int held() {
        return held.size();
    }

    /** Forgets every held toast, as on leaving a world. */
    public void clear() {
        held.clear();
    }
}
