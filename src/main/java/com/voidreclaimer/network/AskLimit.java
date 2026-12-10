package com.voidreclaimer.network;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * At most one answer per player in any {@code window} ticks, for a client that may ask often (the far screens list, which the Control
 * tab asks for again every 2 s while open, the owner's answer {@code cp-live-rows}). An ask is never dropped: one inside the window is
 * answered as the window ends ({@link #due}), and every other ask before then shares that one answer. An ask in the very tick an answer
 * went out is that answer's: the world has not ticked since, so it reads the same rows. "The tick" is the server's tick count, which
 * goes up only as a tick starts, so it takes in the packets handled after that tick's end too: one of them that changed the rows before
 * such an ask (no client sends that pair today) shows at the player's next ask, not in this answer.
 *
 * <p>Pure: players are UUIDs and time is the server's tick count, so it is unit tested ({@code AskLimitTest}). A player is held only
 * while its window is open or an answer waits; {@link #forget} drops one at once (at logout), and {@link #clear} all (at a server's stop).
 * One thread only, the server's.
 */
public final class AskLimit {
    /** A player's last answer, on which tick, and whether an ask waits for the window's end. */
    private static final class Gate {
        long answered;
        boolean waiting;

        Gate(long answered) {
            this.answered = answered;
        }
    }

    private final int window;
    private final Map<UUID, Gate> gates = new HashMap<>();

    /** A limit of one answer per player in any {@code window} ticks; {@code window} at least 1. */
    public AskLimit(int window) {
        if (window < 1) {
            throw new IllegalArgumentException("window " + window + " is under 1 tick");
        }
        this.window = window;
    }

    /**
     * {@code player} asks on tick {@code now}: true to answer now, which counts as answered on {@code now}. False when the answer goes
     * out as the window ends ({@link #due}, {@link #waiting}), or when one that covers this ask went out this tick or already waits.
     */
    public boolean ask(UUID player, long now) {
        Gate gate = gates.get(player);
        if (gate == null || closed(gate, now)) {
            if (gate == null) {
                gates.put(player, new Gate(now));
            } else {
                gate.answered = now;
                gate.waiting = false;
            }
            return true;
        }
        if (gate.answered != now) {
            gate.waiting = true;
        }
        return false;
    }

    /**
     * Every player whose waiting ask is answered on tick {@code now}, as its window has ended; each counts as answered on {@code now}.
     * Players whose window has ended with nothing waiting are let go here, so the map holds only open windows.
     */
    public List<UUID> due(long now) {
        if (gates.isEmpty()) {
            return List.of();
        }
        List<UUID> due = new ArrayList<>();
        for (Iterator<Map.Entry<UUID, Gate>> it = gates.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Gate> entry = it.next();
            Gate gate = entry.getValue();
            if (!closed(gate, now)) {
                continue;
            }
            if (gate.waiting) {
                gate.waiting = false;
                gate.answered = now;
                due.add(entry.getKey());
            } else {
                it.remove();
            }
        }
        return due;
    }

    /** Whether {@code gate}'s window has ended by {@code now}; a tick count that went back (another world) ends it too. */
    private boolean closed(Gate gate, long now) {
        return now - gate.answered >= window || now < gate.answered;
    }

    /** Drops {@code player}, waiting ask and all: a player who logged out is owed nothing. */
    public void forget(UUID player) {
        gates.remove(player);
    }

    /** Drops every player. */
    public void clear() {
        gates.clear();
    }

    /** Whether {@code player} is held: its window is open or an ask waits. */
    public boolean holds(UUID player) {
        return gates.containsKey(player);
    }

    /** Whether an ask of {@code player}'s waits for its window's end. */
    public boolean waiting(UUID player) {
        Gate gate = gates.get(player);
        return gate != null && gate.waiting;
    }

    /** How many players are held. */
    public int size() {
        return gates.size();
    }

    /**
     * A write budget: at most {@code perTick} writes per player in one server tick, for a client that sends writes (a Control Panel
     * setting, {@code ControlSettingPayload}). Unlike an ask, a write cannot share another's answer, so one past the budget is refused,
     * never kept for later. Pure, as the limit is: players are UUIDs and time is the server's tick count ({@code AskLimitTest}). A player
     * is held from its first write until {@link #forget} (at logout) or {@link #clear} (at a server's stop): one small entry each. One
     * thread only, the server's.
     */
    public static final class Budget {
        /** The tick a player last wrote on, and how many writes it made in it. */
        private static final class Spent {
            long tick;
            int count;

            Spent(long tick) {
                this.tick = tick;
            }
        }

        private final int perTick;
        private final Map<UUID, Spent> spent = new HashMap<>();

        /** A budget of {@code perTick} writes per player per tick; {@code perTick} at least 1. */
        public Budget(int perTick) {
            if (perTick < 1) {
                throw new IllegalArgumentException("a budget of " + perTick + " writes a tick is under 1");
            }
            this.perTick = perTick;
        }

        /** {@code player} writes on tick {@code now}: true when the budget takes it, false when its {@code perTick} writes of this tick are spent. */
        public boolean take(UUID player, long now) {
            Spent mine = spent.computeIfAbsent(player, any -> new Spent(now));
            if (mine.tick != now) {
                mine.tick = now;
                mine.count = 0;
            }
            if (mine.count >= perTick) {
                return false;
            }
            mine.count++;
            return true;
        }

        /** Drops {@code player}'s count. */
        public void forget(UUID player) {
            spent.remove(player);
        }

        /** Drops every player's count. */
        public void clear() {
            spent.clear();
        }

        /** Whether {@code player} has written since it was last dropped. */
        public boolean holds(UUID player) {
            return spent.containsKey(player);
        }
    }
}
