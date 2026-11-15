package com.voidreclaimer.energy;

import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * The goggles' Forge Energy line, "Energy: 15,000 / 20,000 FE", written the same way on every block that shows one and the same as our
 * screens write it (the owner, 2026-11-15). Common code: the goggles' lines are built on both sides.
 */
public final class EnergyLine {
    /** The line's lang key: "Energy: %s / %s FE". Jade draws its own energy bar, so {@code MachineGoggles} leaves this line out there. */
    public static final String KEY = "goggles.void_reclaimer.energy";

    private EnergyLine() {
    }

    /** Whole Forge Energy with thousands separators, the same in every locale: 98,765,432. */
    public static String grouped(long amount) {
        return String.format(Locale.ROOT, "%,d", amount);
    }

    /** A block's buffer as its grey goggles line. */
    public static MutableComponent goggles(long stored, long capacity) {
        return Component.translatable(KEY, grouped(stored), grouped(capacity)).withStyle(ChatFormatting.GRAY);
    }
}
