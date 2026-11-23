package com.voidreclaimer.client.hud;

/**
 * The number beside a dust bar: whole dust, and tenths under 1, so the first grains show. First Dust is granted as soon as any dust is
 * held, and a meter of whole numbers still read 0 then (the owner's Build it of 2026-11-22, n1121b-meter-tenths). Pure, for the test.
 */
final class DustMeterAmount {
    private DustMeterAmount() {}

    /** "0" for none, "0.1" to "0.9" under 1 (the least trace shows as 0.1, never as 0.0), and whole dust rounded down from 1 on. */
    static String text(float amount) {
        if (amount <= 0f) {
            return "0";
        }
        return amount >= 1f ? Integer.toString((int) Math.floor(amount)) : "0." + tenths(amount);
    }

    /** A number that changes exactly when {@link #text} does, for the meter's wake on a change. */
    static int step(float amount) {
        if (amount <= 0f) {
            return 0;
        }
        return amount >= 1f ? (int) Math.floor(amount) * 10 : tenths(amount);
    }

    private static int tenths(float amount) {
        return Math.max(1, Math.min(9, (int) Math.floor(amount * 10f + 1e-4f)));
    }
}
