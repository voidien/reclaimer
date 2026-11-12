package com.voidreclaimer.ship.motion;

import com.voidreclaimer.VoidReclaimer;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Posts the ship layer's events, which come in the middle of a physics step: an addon's handler that throws must not stop the step,
 * or every ship stops being swept, kept moving and held to its limit with it. A throw is logged once for each event and place it was
 * thrown, so one that throws every step doesn't fill the log, and the caller goes on as if no addon had answered.
 */
public final class ShipEvents {
    /** Where the handlers' exceptions already logged were thrown, by event. */
    private static final Set<String> THROWN = ConcurrentHashMap.newKeySet();

    private ShipEvents() {}

    /**
     * {@code event} as its handlers left it, or null if one threw. {@code afterwards} says what the caller does then, for the log: "the
     * hit stays a dead stop shared by mass".
     */
    @Nullable
    public static <E extends Event> E ask(E event, String afterwards) {
        try {
            return NeoForge.EVENT_BUS.post(event);
        } catch (RuntimeException | LinkageError | StackOverflowError thrown) {
            StackTraceElement[] trace = thrown.getStackTrace();
            String name = event.getClass().getSimpleName();
            if (THROWN.add(name + ": " + thrown.getClass().getName() + " at " + (trace.length == 0 ? "?" : trace[0].toString()))) {
                VoidReclaimer.LOGGER.error("A handler of {} threw; {}", name, afterwards, thrown);
            }
            return null;
        }
    }
}
