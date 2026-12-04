package com.voidreclaimer.gametest;

import com.voidreclaimer.api.ship.ShipSample;
import com.voidreclaimer.ship.motion.ShipHistory;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;

/**
 * A test's own copy of one ship's history ({@code ship.motion.ShipHistory}) from a game tick on, however long the test runs. The history
 * keeps {@link ShipHistory#KEPT} ticks, and a test's tasks can take longer than they count: 20 watches took 42 game ticks under load, and
 * a peak right after a push had dropped out by the time the test read the history. A watch is filled after every level tick
 * ({@code TestEventListeners}), from the history itself, so it has every tick the history had, in order, with none twice.
 *
 * <p>{@link #of} starts one; read {@link #samples} whenever; {@link #close} ends it. A watch whose ship is gone ends by itself.
 */
public final class ShipWatch {
    private static final Set<ShipWatch> OPEN = ConcurrentHashMap.newKeySet();

    static {
        WarmRuns.onBegin(OPEN::clear);
    }

    private final ServerSubLevel ship;
    private final ServerLevel level;
    private final UUID id;
    private final long since;
    private final List<ShipSample> samples = new ArrayList<>();
    private volatile boolean closed;

    private ShipWatch(ServerSubLevel ship, ServerLevel level, long since) {
        this.ship = ship;
        this.level = level;
        this.id = ship.getUniqueId();
        this.since = since;
    }

    /** Watches {@code ship} from after game tick {@code since}: what its history still has of those ticks now, then every tick as it comes. */
    public static ShipWatch of(ServerSubLevel ship, long since) {
        if (!(ship.getLevel() instanceof ServerLevel level)) {
            throw new IllegalArgumentException("a watch needs a ship on the server");
        }
        ShipWatch watch = new ShipWatch(ship, level, since);
        watch.take();
        OPEN.add(watch);
        return watch;
    }

    /** Every sample from after the watch's first tick to now, or to when it was closed, oldest first; a copy. */
    public List<ShipSample> samples() {
        take();
        synchronized (samples) {
            return List.copyOf(samples);
        }
    }

    /** Ends the watch at this tick; what it has stays readable. */
    public void close() {
        take();
        closed = true;
        OPEN.remove(this);
    }

    /** After {@code level}'s tick and the history's own sample of it: fills every open watch there, and drops those whose ship is gone. */
    public static void afterTick(ServerLevel level) {
        for (ShipWatch watch : OPEN) {
            if (watch.level == level) {
                watch.take();
                if (watch.ship.isRemoved()) {
                    OPEN.remove(watch);
                }
            }
        }
    }

    private void take() {
        synchronized (samples) {
            if (closed) {
                return;
            }
            add(samples, ShipHistory.all(level, id), since);
        }
    }

    /**
     * Adds to {@code have} the samples of {@code kept} (a history's, oldest first) that are after tick {@code since} and after the last
     * one there. The history takes a tick's sample again when asked twice in a tick, so the last one there is replaced by the kept
     * sample of its tick. Returns how many were added.
     */
    static int add(List<ShipSample> have, List<ShipSample> kept, long since) {
        int added = 0;
        for (ShipSample sample : kept) {
            long last = have.isEmpty() ? since : have.get(have.size() - 1).tick();
            if (!have.isEmpty() && sample.tick() == last) {
                have.set(have.size() - 1, sample);
            } else if (sample.tick() > last) {
                have.add(sample);
                added++;
            }
        }
        return added;
    }
}
