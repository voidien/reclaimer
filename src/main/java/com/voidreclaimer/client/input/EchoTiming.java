package com.voidreclaimer.client.input;

/**
 * How long a pulse's echo stays on the HUD, and how bright: until the next pulse is ready, at full brightness until its last two
 * seconds (the owner's answer of 2026-11-24, row {@code n1123q-far-echo-stays}; a far echo used to be nearly gone as it came).
 * Pure, so it is tested without a client.
 */
public final class EchoTiming {
    /** The least an echo stays, whatever the cooldown: what it stayed before 2026-11-24. */
    public static final int MIN_DISPLAY_TICKS = 120;
    /** The most an echo stays: its heading is from where the pulse was sent, and goes stale as the body flies on. */
    public static final int MAX_DISPLAY_TICKS = 600;
    /** The last ticks of an echo, over which it fades out. */
    public static final int FADE_TICKS = 40;

    private EchoTiming() {}

    /** Ticks an echo stays for a pulse cooldown in seconds: the cooldown, so it lasts until the next pulse can be sent. */
    public static int displayTicks(int cooldownSeconds) {
        return Math.clamp(cooldownSeconds * 20L, MIN_DISPLAY_TICKS, MAX_DISPLAY_TICKS);
    }

    /** 0..1 brightness of an echo {@code age} ticks old that stays {@code displayTicks}: full, then falling to none over the last {@link #FADE_TICKS}. */
    public static float fade(int age, int displayTicks) {
        int left = displayTicks - age;
        if (left <= 0) {
            return 0f;
        }
        return left >= FADE_TICKS ? 1f : (float) left / FADE_TICKS;
    }
}
