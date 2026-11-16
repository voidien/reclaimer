package com.voidreclaimer.compat.cc;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The channels one computer has open on a Relay modem, with CC: Tweaked's own modem limits: a channel is 0 to 65535 and a modem keeps 128
 * open at once. No CC class in it, so it is unit tested. Lua functions run on CC's threads and a message is delivered on the server's, so
 * the set is a concurrent one.
 */
public final class ChannelSet {
    public static final int MAX_CHANNEL = 65535;
    public static final int MAX_OPEN = 128;

    private final Set<Integer> open = ConcurrentHashMap.newKeySet();

    /** Whether {@code channel} is one a modem has; a script's wrong number is a Lua error, as it is on CC's own modem. */
    public static boolean valid(int channel) {
        return channel >= 0 && channel <= MAX_CHANNEL;
    }

    /** Opens {@code channel}, or does nothing if it is open already. Throws {@link IllegalStateException} with {@link #MAX_OPEN} open. */
    public void open(int channel) {
        if (!valid(channel)) {
            throw new IllegalArgumentException("channel " + channel);
        }
        if (!open.contains(channel) && open.size() >= MAX_OPEN) {
            throw new IllegalStateException("Too many open channels");
        }
        open.add(channel);
    }

    public boolean isOpen(int channel) {
        return open.contains(channel);
    }

    public void close(int channel) {
        open.remove(channel);
    }

    public void closeAll() {
        open.clear();
    }

    public int size() {
        return open.size();
    }

    public boolean isEmpty() {
        return open.isEmpty();
    }
}
