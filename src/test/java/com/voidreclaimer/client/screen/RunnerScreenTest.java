package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.body.runner.RunnerMenu;
import com.voidreclaimer.body.runner.RunnerStatus;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** The Runner's screen: what its strip says, and that nothing on it lies over anything else. */
class RunnerScreenTest {
    @Test
    void theStripSaysWhetherItWaitsIsNotSetOrIsStopped() {
        assertEquals("waiting", RunnerScreen.word(null, RunnerStatus.IDLE));
        assertEquals("waiting", RunnerScreen.word(null, RunnerStatus.READY));
        assertEquals("not_set", RunnerScreen.word(null, RunnerStatus.NO_FILTERS));
        assertEquals("not_set", RunnerScreen.word(null, RunnerStatus.NO_HOME));
        assertEquals("stopped", RunnerScreen.word(null, RunnerStatus.NO_POWER));
        assertEquals(StatusStrip.STOPPED, RunnerScreen.state(null, RunnerStatus.HOME_GONE));
        assertEquals(StatusStrip.OFF, RunnerScreen.state(null, RunnerStatus.NO_HOME));
    }

    @Test
    void everyStatusHasItsText() throws Exception {
        try (var in = RunnerScreenTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json")) {
            JsonObject lang = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            for (RunnerStatus status : RunnerStatus.values()) {
                assertTrue(lang.has(status.key()), status.key());
                assertTrue(lang.has("screen.void_reclaimer.runner.state." + RunnerScreen.word(null, status)), status + "'s word");
            }
            for (String word : new String[] {"out", "back", "full"}) {
                assertTrue(lang.has("screen.void_reclaimer.runner.state." + word), word);
            }
        }
    }

    @Test
    void theFiltersTheNoteAndTheInventoryStandClear() {
        assertTrue(RunnerScreen.STRIP_Y + StatusStrip.HEIGHT <= RunnerScreen.PANE_TOP, "the strip over the pane");
        assertTrue(RunnerScreen.PANE_TOP < RunnerMenu.FILTER_Y - 1, "the pane over the first slot");
        assertTrue(RunnerMenu.FILTER_STEP >= 19, "a slot under a slot");
        assertTrue(RunnerScreen.NOTE_Y >= RunnerMenu.FILTER_Y + RunnerMenu.FILTER_STEP + 18, "the note under the second slot");
        assertEquals(2, RunnerScreen.NOTE_ROWS, "rows of the note");
        assertTrue(RunnerScreen.PANE_BOTTOM < RunnerMenu.INVENTORY_Y - 1, "the pane over the inventory");
        assertTrue(RunnerMenu.HOTBAR_Y + 18 <= RunnerScreen.HEIGHT, "the hotbar in the panel");
        assertTrue(RunnerScreen.HEIGHT <= 230, "it fits a 720p window at GUI scale 3");
    }
}
