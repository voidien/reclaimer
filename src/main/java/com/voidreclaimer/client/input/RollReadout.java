package com.voidreclaimer.client.input;

/**
 * The flying body's roll as a number to read (idea n1120z-roll-readout): where it is, how fast it turns now and the fastest it has
 * turned in the last {@link #WINDOW} ticks, so the roll keys' rate and a gyro's can be read from the debug facts and not judged by eye.
 * Fed the roll once a tick while the body is on thrusters ({@link ClientFlightRoll}); pure, so its sums are unit tested.
 */
public final class RollReadout {
    /** How many ticks back the fastest rate looks: five seconds. */
    public static final int WINDOW = 100;
    private static final float TICKS_PER_SECOND = 20f;

    /** Degrees turned in each of the last {@link #WINDOW} ticks, by absolute value. */
    private final float[] turned = new float[WINDOW];
    private int next;
    private float roll;
    private float lastTurn;
    private boolean flying;

    /** One tick on thrusters with the roll at {@code now} degrees. The first tick after {@link #stop} turns nothing. */
    public void tick(float now) {
        lastTurn = flying ? wrap(now - roll) : 0f;
        turned[next] = Math.abs(lastTurn);
        next = (next + 1) % WINDOW;
        roll = now;
        flying = true;
    }

    /** Off thrusters: the roll is let go, and the rates with it. */
    public void stop() {
        if (!flying) {
            return;
        }
        java.util.Arrays.fill(turned, 0f);
        next = 0;
        roll = 0f;
        lastTurn = 0f;
        flying = false;
    }

    /** Whether a roll is being read at all. */
    public boolean flying() {
        return flying;
    }

    /** The roll at the last tick, in degrees. */
    public float roll() {
        return roll;
    }

    /** How fast the roll turned in the last tick, in degrees a second; negative to the left. */
    public float perSecond() {
        return lastTurn * TICKS_PER_SECOND;
    }

    /** The fastest the roll has turned in the last {@link #WINDOW} ticks, in degrees a second, either way. */
    public float fastestPerSecond() {
        float most = 0f;
        for (float turn : turned) {
            most = Math.max(most, turn);
        }
        return most * TICKS_PER_SECOND;
    }

    /** The line for the debug facts. */
    public String line() {
        if (!flying) {
            return "Client: body roll: none, thrusters off";
        }
        return String.format(java.util.Locale.ROOT, "Client: body roll %.1f degrees, turning %.1f a second, fastest %.1f a second in the last %d s",
                roll, perSecond(), fastestPerSecond(), WINDOW / (int) TICKS_PER_SECOND);
    }

    /** The short way round from one roll to another: 179 to -179 is 2 degrees, not 358. */
    private static float wrap(float degrees) {
        float wrapped = degrees % 360f;
        if (wrapped >= 180f) {
            wrapped -= 360f;
        }
        if (wrapped < -180f) {
            wrapped += 360f;
        }
        return wrapped;
    }
}
