package com.voidreclaimer.client.screen;

import com.voidreclaimer.client.ClientResets;
import javax.annotation.Nullable;

/**
 * Esc in a machine's screen opened from the Control tab goes back to the tab, as Space Engineers' terminal does (docs/design/ui.md, "The
 * Control Panel"); the flag's rules, with no game classes, so they are unit-tested ({@code ControlReturnEvents} wires them up). A row's
 * open is asked ({@link #asked}); the screen that opens next is kept only when it is a far machine's ({@link #opened}), and Esc on that
 * screen reopens the tab ({@link #returns}). Anything else ends it: the server's refusal on the action bar, another screen first (death's
 * among them), the kept screen closing any other way, a respawn or dimension change ({@link #clear}) and leaving the world (through
 * {@link ClientResets}). Screens are told apart by identity, so they are plain objects here.
 */
public final class ControlReturn {
    private ControlReturn() {}

    /** Whether a row's open was sent and its screen has not come yet. */
    private static boolean asked;
    /** The machine's screen that Esc leaves for the tab, or null. */
    @Nullable
    private static Object screen;

    static {
        ClientResets.register("control return", ControlReturn::held, ControlReturn::clear);
    }

    /** A Control row sent its machine's open: the next screen, if it is that machine's, goes back to the tab on Esc. */
    public static void asked() {
        asked = true;
        screen = null;
    }

    /**
     * A screen opens ({@code far}: a far machine's menu screen). Answering an ask, a far machine's screen is kept; the kept screen opened
     * again stays kept; any other screen ends it, so a refusal said only on the action bar can never hand the flag to a later screen.
     */
    public static void opened(Object next, boolean far) {
        if (asked && far) {
            asked = false;
            screen = next;
        } else if (next != screen) {
            clear();
        }
    }

    /** An action bar message came: an ask still waiting was refused (the server says why there), so nothing comes; a kept screen stays. */
    public static void refused() {
        if (asked) {
            clear();
        }
    }

    /** A screen closed: the kept one closing other than by Esc ({@link #returns}) ends it. */
    public static void closed(Object old) {
        if (old == screen) {
            clear();
        }
    }

    /** Whether Esc on {@code current} goes back to the Control tab. */
    public static boolean returns(@Nullable Object current) {
        return current != null && current == screen;
    }

    /** Forgets it all: respawn, dimension change, leaving the world, or the return taken. */
    public static void clear() {
        asked = false;
        screen = null;
    }

    /** 1 while an ask waits or a screen is kept, for {@code /vrclient statics}. */
    static int held() {
        return asked || screen != null ? 1 : 0;
    }
}
