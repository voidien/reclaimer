package com.voidreclaimer.client.input;

import javax.annotation.Nullable;

/**
 * Whose a press of the use key is, from its first click to its release. Held, the key clicks again every few ticks: a drill swept over a
 * parked body would climb its player into it, one held after a climb would climb straight back into the body just left, now in view, and a
 * sneaking one held would answer its own question whether to scrap the body.
 * So a parked body takes only a press that began on it, and that press then does nothing more. Pure: the client asks and does.
 */
public final class UsePress {
    /** What a click is for. */
    public enum Answer {
        /** The parked body in view takes it. */
        BODY,
        /** Not a body's: a tool, a block or a held item goes on as it does. */
        AS_USUAL,
        /** Nothing: the press was a parked body's. */
        SPENT
    }

    /** What a repeat of the press now down answers; null while the key is up. */
    @Nullable
    private Answer repeats;

    /** A click of the use key, the first of its press or a repeat, with a parked body that wants it in view or not. */
    public Answer click(boolean onBody) {
        if (repeats != null) {
            return repeats;
        }
        repeats = onBody ? Answer.SPENT : Answer.AS_USUAL;
        return onBody ? Answer.BODY : Answer.AS_USUAL;
    }

    /** The key is up: the next click begins a press. */
    public void released() {
        repeats = null;
    }
}
