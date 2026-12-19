package com.voidreclaimer.ship;

/**
 * The collision warning's rules (crash damage PR 4; the owner's answer of 2026-12-18), pure for the tests: how far ahead a vessel looks,
 * how soon it meets what is there, whether it is closing fast enough to break a block, and when the alarm sounds.
 */
public final class ClosingMath {
    private ClosingMath() {}

    /** The longest look ahead, in seconds of flight. */
    public static final double LOOK_SECONDS = 10.0;
    /** The longest look ahead, in blocks, however fast. */
    public static final double MOST_REACH = 640.0;
    /** Under this many seconds to impact the alarm sounds for everyone aboard. */
    public static final double ALARM_SECONDS = 3.0;

    /** How far ahead a vessel going {@code speed} blocks a second looks. */
    public static double reach(double speed) {
        return Math.min(MOST_REACH, Math.max(0.0, speed) * LOOK_SECONDS);
    }

    /** Seconds to cover {@code distance} at {@code speed}; infinite when not moving. */
    public static double secondsTo(double distance, double speed) {
        return speed <= 0.0 ? Double.POSITIVE_INFINITY : Math.max(0.0, distance) / speed;
    }

    /**
     * Whether a vessel closing at {@code speed} warns about meeting blocks that break at {@code breakSpeed} {@code seconds} from now: it
     * would break one, and it is within the look ahead.
     */
    public static boolean warns(double speed, double breakSpeed, double seconds) {
        return speed > breakSpeed && seconds <= LOOK_SECONDS;
    }

    /** Ticks between the alarm's beeps. */
    public static final int BEEP_TICKS = 10;

    /** Whether the alarm beeps on a tick {@code sinceFirst} ticks into it: the first tick under three seconds, then every half second. */
    public static boolean beeps(int sinceFirst) {
        return sinceFirst % BEEP_TICKS == 0;
    }

    /** Whether a warning of {@code seconds} to impact sounds the alarm. */
    public static boolean alarms(double seconds) {
        return seconds >= 0.0 && seconds < ALARM_SECONDS;
    }
}
