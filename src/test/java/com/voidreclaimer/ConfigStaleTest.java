package com.voidreclaimer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class ConfigStaleTest {
    @Test
    void aValueLeftAtAnOldDefaultIsNamedWithTheNewOne() {
        assertEquals("Config spin.spinThreshold is 0.1, its default before 2026-11-10; the default now is 0.25. Delete its line in"
                + " void_reclaimer-common.toml to take the new one.", ConfigStale.warning("spin.spinThreshold", 0.1, 0.1, 0.25, "2026-11-10"));
        assertEquals("Config station.coreChestSlots is 27, its default before 2026-11-11; the default now is 16. Delete its line in"
                + " void_reclaimer-common.toml to take the new one.", ConfigStale.warning("station.coreChestSlots", 27, 27, 16, "2026-11-11"));
        assertNull(ConfigStale.warning("spin.spinThreshold", 0.25, 0.1, 0.25, "2026-11-10"), "at today's default");
        assertNull(ConfigStale.warning("spin.spinThreshold", 0.5, 0.1, 0.25, "2026-11-10"), "a value of the player's own");
        assertNull(ConfigStale.warning("spin.spinThreshold", 0.1, 0.1, 0.1, "2026-11-10"), "a default changed back");
    }

    @Test
    void everyOldDefaultListedDiffersFromTodays() {
        for (ConfigStale.Changed changed : ConfigStale.changed()) {
            assertNotEquals(changed.was(), changed.option().getDefault().doubleValue(), String.join(".", changed.option().getPath()));
        }
    }
}
