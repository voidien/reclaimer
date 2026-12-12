package com.voidreclaimer.link;

import java.util.Locale;

/**
 * The numbers behind a dock's "Can't: ..." on the action bar (dock-refusal-number, the owner's Build it of 2026-12-11): what the gate
 * measured and the most it allows, as {@link Docks#say} shows them, "3.5 of 2.0". Pure.
 */
public final class DockNumbers {
    private DockNumbers() {}

    /**
     * {@code measured} and {@code most} as the message shows them: one decimal each, or two where one decimal would show a refused
     * {@code measured} no higher than {@code most} (1.04 of 1.0 reads "1.04 of 1.00", never "1.0 of 1.0").
     */
    public static String[] shown(double measured, double most) {
        String a = String.format(Locale.ROOT, "%.1f", measured);
        String b = String.format(Locale.ROOT, "%.1f", most);
        if (measured > most && Double.parseDouble(a) <= Double.parseDouble(b)) {
            a = String.format(Locale.ROOT, "%.2f", measured);
            b = String.format(Locale.ROOT, "%.2f", most);
        }
        return new String[] {a, b};
    }
}
