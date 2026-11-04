package com.voidreclaimer.machine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/** A machine's lines come out plain, and only Create's goggles set them in, with the block's name on top when Create said nothing. */
class MachineGogglesTest {
    private static final MachineGoggles.Readout TWO_LINES = lines -> {
        MachineGoggles.say(lines, ChatFormatting.GRAY, "progress", 50);
        MachineGoggles.energy(lines, 10, 100);
    };

    @Test
    void aReadoutsLinesArePlain() {
        List<Component> lines = new ArrayList<>();
        TWO_LINES.addMachineLines(lines);
        assertEquals(2, lines.size());
        assertTrue(lines.get(0).getContents() instanceof TranslatableContents t && t.getKey().equals("goggles.void_reclaimer.progress"), "a line was wrapped: " + lines.get(0));
        assertTrue(lines.get(1).getContents() instanceof TranslatableContents t && t.getKey().equals("goggles.void_reclaimer.energy"), "a line was wrapped: " + lines.get(1));
    }

    @Test
    void theGogglesSetTheLinesInUnderCreates() {
        List<Component> tooltip = new ArrayList<>(List.of(Component.literal("Kinetic Stats:")));
        assertTrue(MachineGoggles.goggles(tooltip, true, Component.literal("Name"), TWO_LINES));
        assertEquals(3, tooltip.size(), "Create said something, so no name goes on top: " + tooltip);
        assertTrue(tooltip.get(1).getString().startsWith("    "), "a line was not set in: " + tooltip.get(1).getString());
    }

    @Test
    void jadeGetsOnlyWhatItDoesNotDrawItself() {
        List<Component> lines = MachineGoggles.forJade(lines1 -> {
            MachineGoggles.say(lines1, ChatFormatting.GRAY, "progress", 50);
            MachineGoggles.energy(lines1, 10, 100);
            MachineGoggles.say(lines1, ChatFormatting.GRAY, "tank", "Water", 1, 2);
            MachineGoggles.say(lines1, ChatFormatting.GRAY, "items", "Thread", 3);
        });
        assertEquals(1, lines.size(), "Jade draws energy, tanks and items itself: " + lines);
        assertTrue(lines.get(0).getContents() instanceof TranslatableContents t && t.getKey().equals("goggles.void_reclaimer.progress"));
    }

    @Test
    void theNameHeadsTheLinesWhenCreateSaidNothing() {
        List<Component> tooltip = new ArrayList<>();
        MachineGoggles.goggles(tooltip, false, Component.literal("Receiver"), TWO_LINES);
        assertEquals(3, tooltip.size());
        assertEquals("    Receiver", tooltip.get(0).getString());
    }
}
