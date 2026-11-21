package com.voidreclaimer.machine;

import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/**
 * The line a Cloud Siphon's goggles (and Jade) add to say what it makes and how fast, or why it stands still
 * ({@code goggles.void_reclaimer.siphon.<state>}). Plain text of a {@link CloudSiphonMath#state}, so it can be unit-tested.
 */
public final class SiphonGoggles {
    private SiphonGoggles() {}

    /**
     * The status line for {@code state}. {@code item} is what the cloud's dust becomes (null when it is in no cloud), {@code perSecond}
     * the rate it makes it at, {@code minDensity} the thinnest dust it works in, from 0 to 1.
     */
    public static void status(List<Component> tooltip, String state, Component item, float perSecond, double minDensity) {
        switch (state) {
            case CloudSiphonMath.MAKING -> {
                if (item != null) {
                    say(tooltip, state, item, perMinute(perSecond));
                }
            }
            case CloudSiphonMath.THIN -> say(tooltip, state, Math.round(minDensity * 100.0));
            case CloudSiphonMath.NO_CLOUD, CloudSiphonMath.NO_POWER, CloudSiphonMath.FULL -> say(tooltip, state);
            default -> { }
        }
    }

    private static void say(List<Component> tooltip, String state, Object... args) {
        MachineGoggles.say(tooltip, ChatFormatting.GRAY, "siphon." + state, args);
    }

    /** Items a minute, as the text says them: whole from 10 up, with a tenth below that, so a slow siphon never reads "0 a minute". */
    static String perMinute(float perSecond) {
        double minute = perSecond * 60.0;
        if (minute >= 10.0) {
            return Long.toString(Math.round(minute));
        }
        String tenth = String.format(Locale.ROOT, "%.1f", minute);
        return tenth.endsWith(".0") ? tenth.substring(0, tenth.length() - 2) : tenth;
    }
}
