package com.voidreclaimer.machine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/** The goggles lines of the old Mass Driver's two blocks (t1121a-late-machine-goggles): they say the block is inert, and not a wind-up it no longer has. */
class LegacyGogglesTest {
    private static List<String> keys(List<Component> lines) {
        return lines.stream().map(line -> ((TranslatableContents) line.getContents()).getKey()).toList();
    }

    @Test
    void theBaseSaysItIsInertAndNothingElseWhenItNeverFired() {
        List<Component> lines = new ArrayList<>();
        LegacyGoggles.base(lines, 0);
        assertEquals(List.of("goggles.void_reclaimer.legacy.inert"), keys(lines));
    }

    @Test
    void theBaseSaysHowManyPayloadsAnOldWorldKeptWhenItHasAny() {
        for (int launches : new int[] {1, 7}) {
            List<Component> lines = new ArrayList<>();
            LegacyGoggles.base(lines, launches);
            assertEquals(List.of("goggles.void_reclaimer.legacy.inert", "goggles.void_reclaimer.legacy.fired"), keys(lines), "a count of " + launches);
            assertEquals(launches, ((TranslatableContents) lines.get(1).getContents()).getArgs()[0], "the count is not the line's argument");
        }
    }

    @Test
    void theBaseNeverSaysAWindUpOrANegativeCount() {
        List<Component> lines = new ArrayList<>();
        LegacyGoggles.base(lines, -3);
        assertEquals(1, lines.size(), "a count below nothing was said: " + lines);
        assertTrue(keys(lines).stream().noneMatch(key -> key.contains("progress")), "the base says it winds up: " + keys(lines));
    }

    @Test
    void theChamberSaysNothingTakesPayloadsOutOnlyWhenItHoldsSome() {
        List<Component> empty = new ArrayList<>();
        LegacyGoggles.stuck(empty, false);
        assertTrue(empty.isEmpty(), "an empty chamber said payloads are stuck: " + empty);
        List<Component> full = new ArrayList<>();
        LegacyGoggles.stuck(full, true);
        assertEquals(List.of("goggles.void_reclaimer.legacy.stuck"), keys(full));
    }
}
