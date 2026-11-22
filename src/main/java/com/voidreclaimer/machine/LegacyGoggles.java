package com.voidreclaimer.machine;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/**
 * The lines the goggles (and Jade) add to the two blocks left of the old Mass Driver, the Kinetic Drive Base and the Payload Chamber
 * ({@code goggles.void_reclaimer.legacy.*}). The Launch Complex replaced the driver and nothing in either block runs now, so the lines
 * say that, and what the block still holds. Plain text, so it can be unit-tested.
 */
public final class LegacyGoggles {
    private LegacyGoggles() {}

    /** The Kinetic Drive Base: that it is inert, and how many payloads it fired when it still worked (a count an old world kept). */
    public static void base(List<Component> tooltip, int launches) {
        inert(tooltip);
        if (launches > 0) {
            say(tooltip, "fired", launches);
        }
    }

    /** That the block is inert. */
    public static void inert(List<Component> tooltip) {
        say(tooltip, "inert");
    }

    /** For a Payload Chamber that holds payloads: that no driver takes them out now, so only breaking the block does. */
    public static void stuck(List<Component> tooltip, boolean holding) {
        if (holding) {
            say(tooltip, "stuck");
        }
    }

    private static void say(List<Component> tooltip, String key, Object... args) {
        MachineGoggles.say(tooltip, ChatFormatting.GRAY, "legacy." + key, args);
    }
}
