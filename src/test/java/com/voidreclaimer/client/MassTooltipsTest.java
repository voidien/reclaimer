package com.voidreclaimer.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

/** Where the advanced tooltip's mass line goes ({@link MassTooltips#idLine}): just above the item's id, else at the end. */
class MassTooltipsTest {
    @Test
    void theLineGoesAboveTheId() {
        List<Component> tooltip = List.of(Component.literal("Stone"), Component.literal("minecraft:stone"), Component.literal("1 component(s)"));
        assertEquals(1, MassTooltips.idLine(tooltip, "minecraft:stone"));
    }

    @Test
    void withNoIdItGoesLast() {
        List<Component> tooltip = List.of(Component.literal("Stone"), Component.literal("Placed by hand"));
        assertEquals(2, MassTooltips.idLine(tooltip, "minecraft:stone"));
    }
}
