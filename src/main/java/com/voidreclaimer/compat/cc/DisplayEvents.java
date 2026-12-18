package com.voidreclaimer.compat.cc;

import com.voidreclaimer.marks.display.DisplayPoints;
import dan200.computercraft.api.lua.IComputerSystem;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Hands {@link DisplayPoints}' events to the computers: each running computer's {@link IComputerSystem}, kept by id from the
 * {@code display} API ({@link DisplayApi#startup}, {@link DisplayApi#shutdown}), queues them. A computer that is off hears nothing.
 * The map is touched from the computers' threads, so it is concurrent.
 */
final class DisplayEvents {
    private static final Map<Integer, IComputerSystem> RUNNING = new ConcurrentHashMap<>();

    private DisplayEvents() {}

    /** Makes {@link DisplayPoints} queue here: called once as CC is found. */
    static void install() {
        DisplayPoints.sink = DisplayEvents::queue;
    }

    static void started(IComputerSystem system) {
        RUNNING.put(system.getID(), system);
    }

    static void stopped(IComputerSystem system) {
        RUNNING.remove(system.getID(), system);
    }

    private static void queue(int computer, String event, Object... arguments) {
        IComputerSystem system = RUNNING.get(computer);
        if (system != null) {
            system.queueEvent(event, arguments);
        }
    }
}
