package com.voidreclaimer.compat.crash;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class OtherCrashModsTest {
    @Test
    void destructiveIsFoundByItsModIdOnly() {
        assertEquals(List.of("Sable: Destructive"), OtherCrashMods.loaded(Set.of("sable", "sabledestructive")::contains));
        assertEquals(List.of(), OtherCrashMods.loaded(Set.of("sable", "create")::contains));
    }

    @Test
    void onlyAnOperatorIsToldAndOnlyOnce() {
        List<String> found = List.of("Sable: Destructive");
        assertTrue(OtherCrashMods.tells(true, found, false));
        assertFalse(OtherCrashMods.tells(false, found, false));
        assertFalse(OtherCrashMods.tells(true, found, true));
        assertFalse(OtherCrashMods.tells(true, List.of(), false));
    }
}
