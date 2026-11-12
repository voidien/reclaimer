package com.voidreclaimer.gametest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TickReporterTest {
    /** The words tools and people grep for: "failed in game tick". */
    @Test
    void theLineNamesTheTestTheTickAndTheTime() {
        assertEquals("ashipdocks failed in game tick 4812, 350 ms into the test", TickReporter.line("ashipdocks", 4812L, 350L));
    }
}
