package com.voidreclaimer.client.debug;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A ring of the last ticks of control input, for {@code /vrclient inputs} (the owner's ideas file, IDEA-001/003/004, row
 * {@code n1207a-physics-tools}): the movement and flight keys held each tick, the flight input the body was given, and the view's yaw,
 * pitch and roll, so a flight bug can be read back as "what was pressed and how the view moved" in the seconds before it. Fixed-size
 * primitive arrays, written in place: recording a tick allocates nothing. No game classes, so it is unit-tested;
 * {@link ControlHistoryClient} fills it each client tick and answers the command.
 */
public final class ControlHistory {
    /** Raw key bits, as {@link #record} takes them; {@link #KEY_NAMES} names them in this order. */
    public static final int FORWARD = 1;
    public static final int BACK = 1 << 1;
    public static final int LEFT = 1 << 2;
    public static final int RIGHT = 1 << 3;
    public static final int JUMP = 1 << 4;
    public static final int SNEAK = 1 << 5;
    public static final int SPRINT = 1 << 6;
    public static final int ROLL_LEFT = 1 << 7;
    public static final int ROLL_RIGHT = 1 << 8;
    public static final int FREE_LOOK = 1 << 9;
    /** Not a key: a screen was open, so the keys went to it, not to the body. */
    public static final int SCREEN = 1 << 10;

    static final String[] KEY_NAMES = {"fwd", "back", "left", "right", "jump", "sneak", "sprint", "rollL", "rollR", "freelook", "SCREEN"};
    /** Flight input bits as {@code flight/FlightInput} packs them. */
    static final String[] FLIGHT_NAMES = {"fwd", "back", "left", "right", "up", "down", "engaged", "boost"};

    /** A change of view smaller than this, in degrees, counts as none, so a still view folds into one line. */
    static final float STILL = 0.005f;

    private final long[] tick;
    private final short[] keys;
    private final byte[] flight;
    private final float[] yaw;
    private final float[] pitch;
    private final float[] roll;
    /** Where the next tick goes. */
    private int next;
    private int size;

    public ControlHistory(int capacity) {
        if (capacity < 2) {
            throw new IllegalArgumentException("capacity " + capacity);
        }
        tick = new long[capacity];
        keys = new short[capacity];
        flight = new byte[capacity];
        yaw = new float[capacity];
        pitch = new float[capacity];
        roll = new float[capacity];
    }

    public int capacity() {
        return tick.length;
    }

    public int size() {
        return size;
    }

    public void clear() {
        next = 0;
        size = 0;
    }

    /** Keeps one tick, dropping the oldest once full. */
    public void record(long gameTick, int keyBits, byte flightBits, float yawDeg, float pitchDeg, float rollDeg) {
        tick[next] = gameTick;
        keys[next] = (short) keyBits;
        flight[next] = flightBits;
        yaw[next] = yawDeg;
        pitch[next] = pitchDeg;
        roll[next] = rollDeg;
        next = (next + 1) % tick.length;
        if (size < tick.length) {
            size++;
        }
    }

    /** The array index of the i-th kept tick, oldest first. */
    private int index(int i) {
        return Math.floorMod(next - size + i, tick.length);
    }

    /** The game tick of the i-th kept tick, oldest first (for tests and the dump). */
    public long tickAt(int i) {
        if (i < 0 || i >= size) {
            throw new IndexOutOfBoundsException(i);
        }
        return tick[index(i)];
    }

    /**
     * The last {@code last} ticks (all kept when more), oldest first: a head line, then a line a tick with its age, keys, flight input,
     * and the view with its change since the tick before. A run of ticks that repeat the one before (same keys, same flight input, a
     * still view) is one line.
     */
    public List<String> lines(int last) {
        int count = Math.min(Math.max(last, 0), size);
        List<String> out = new ArrayList<>();
        if (count == 0) {
            out.add("Control input: nothing kept yet (it records while a world is open and not paused)");
            return out;
        }
        long newest = tickAt(size - 1);
        out.add(String.format(Locale.ROOT, "Control input, the last %d ticks (%.2f s) of %d kept, oldest first; ages in ticks before tick %d:",
                count, count / 20.0, size, newest));
        int from = size - count;
        int runStart = -1;
        for (int i = from; i < size; i++) {
            boolean repeat = i > from && repeats(i);
            if (repeat) {
                if (runStart < 0) {
                    runStart = i;
                }
                continue;
            }
            if (runStart >= 0) {
                out.add(runLine(runStart, i - 1, newest));
                runStart = -1;
            }
            out.add(tickLine(i, i > 0, newest));
        }
        if (runStart >= 0) {
            out.add(runLine(runStart, size - 1, newest));
        }
        return out;
    }

    /** Whether the i-th kept tick (i > 0) says nothing new over the one before. */
    private boolean repeats(int i) {
        int a = index(i - 1);
        int b = index(i);
        return keys[a] == keys[b] && flight[a] == flight[b] && Math.abs(wrap(yaw[b] - yaw[a])) < STILL
                && Math.abs(pitch[b] - pitch[a]) < STILL && Math.abs(wrap(roll[b] - roll[a])) < STILL;
    }

    private String runLine(int first, int last, long newest) {
        int n = last - first + 1;
        return String.format(Locale.ROOT, "  t-%d..t-%d: the same for %d tick%s", newest - tickAt(first), newest - tickAt(last), n, n == 1 ? "" : "s");
    }

    private String tickLine(int i, boolean hasBefore, long newest) {
        int b = index(i);
        StringBuilder line = new StringBuilder();
        line.append(String.format(Locale.ROOT, "t-%d: keys %s | flight %s | yaw %.2f", newest - tick[b], names(keys[b] & 0xFFFF, KEY_NAMES),
                names(flight[b] & 0xFF, FLIGHT_NAMES), yaw[b]));
        if (hasBefore) {
            int a = index(i - 1);
            line.append(String.format(Locale.ROOT, " (%+.2f) pitch %.2f (%+.2f) roll %.2f (%+.2f)", wrap(yaw[b] - yaw[a]), pitch[b],
                    pitch[b] - pitch[a], roll[b], wrap(roll[b] - roll[a])));
        } else {
            line.append(String.format(Locale.ROOT, " pitch %.2f roll %.2f", pitch[b], roll[b]));
        }
        return line.toString();
    }

    static String names(int bits, String[] names) {
        if (bits == 0) {
            return "-";
        }
        StringBuilder out = new StringBuilder();
        for (int bit = 0; bit < names.length; bit++) {
            if ((bits & (1 << bit)) != 0) {
                if (!out.isEmpty()) {
                    out.append('+');
                }
                out.append(names[bit]);
            }
        }
        return out.toString();
    }

    /** An angle change brought into [-180, 180). */
    static float wrap(float degrees) {
        float d = degrees % 360f;
        if (d >= 180f) {
            d -= 360f;
        } else if (d < -180f) {
            d += 360f;
        }
        return d;
    }
}
