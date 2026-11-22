package com.voidreclaimer.body.part;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

/** A section's mounts line puts commas between its kinds, as the bonuses line above it does. */
class SectionMountsLineTest {
    @Test
    void theKindsHaveCommasBetween() {
        assertEquals("Mounts: 1 Core, 2 Storage, 1 Cosmetic, 1 Utility",
                SectionItem.listed(Component.literal("Mounts:"), List.of(Component.literal("1 Core"), Component.literal("2 Storage"),
                        Component.literal("1 Cosmetic"), Component.literal("1 Utility"))).getString());
    }

    @Test
    void oneKindHasNoComma() {
        assertEquals("Mounts: 2 Tool", SectionItem.listed(Component.literal("Mounts:"), List.of(Component.literal("2 Tool"))).getString());
    }
}
