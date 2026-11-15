package com.voidreclaimer.client.screen;

import java.util.function.ToIntFunction;
import net.minecraft.network.chat.Component;

/**
 * Forge Energy amounts as our screens write them: whole numbers with thousands separators, or millions where a line has no room for
 * them (a config can let a buffer hold nine digits). Shared by the Station Anchor's and the Artificial Mass block's screens; the goggles'
 * line groups the same way ({@link com.voidreclaimer.energy.EnergyLine}).
 */
public final class EnergyText {
    private EnergyText() {
    }

    /** Whole Forge Energy with thousands separators, the same in every locale: 98,765,432. */
    public static String grouped(int amount) {
        return com.voidreclaimer.energy.EnergyLine.grouped(amount);
    }

    /**
     * An amount short enough for a tight line: whole under a million, then millions with a decimal under a hundred and without over, so
     * 98,765,432 is "98.8M" and 100,000,000 "100M".
     */
    public static String compact(int amount) {
        if (amount < 1_000_000) {
            return grouped(amount);
        }
        long tenths = Math.round(amount / 100_000.0);
        return tenths < 1000 ? (tenths / 10) + "." + (tenths % 10) + "M" : grouped((int) Math.round(amount / 1_000_000.0)) + "M";
    }

    /**
     * {@code key} with {@code stored} and {@code capacity} grouped ("15,000 / 20,000 FE"), or in millions ("98.8M / 100M FE") when the
     * grouped line is wider than {@code room} pixels by {@code width} (a screen passes {@code font::width}).
     */
    public static Component fitted(ToIntFunction<Component> width, String key, int stored, int capacity, int room) {
        Component exact = Component.translatable(key, grouped(stored), grouped(capacity));
        return width.applyAsInt(exact) <= room ? exact : Component.translatable(key, compact(stored), compact(capacity));
    }
}
