package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.station.DockFill.State;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** What the goggles say of a pipe or cable that fills or charges a held vessel: a line for each state, in the lang file. */
class DockFillGogglesTextTest {
    private static final String PREFIX = "goggles.void_reclaimer.";

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    @Test
    void eachStateHasALineEitherWayAndOnlyWhatGoesAcrossSaysHowFast() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(root().resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json"))).getAsJsonObject();
        for (boolean out : new boolean[] {false, true}) {
            for (State state : State.values()) {
                String line = PREFIX + state.line(out);
                assertTrue(lang.has(line), "no line for " + state + ", turned round: " + out);
                assertEquals(state == State.FILLING || state == State.UNLOADING, lang.get(line).getAsString().contains("%2$s"), "whether the line for " + state + " takes a rate");
            }
            for (DockCharge.State state : DockCharge.State.values()) {
                if (state == DockCharge.State.STOPPED) {
                    // The line of the one stop, above, tells of both.
                    assertNull(state.line(out));
                    continue;
                }
                String line = PREFIX + state.line(out);
                assertTrue(lang.has(line), "no line for " + state + ", turned round: " + out);
                assertEquals(state == DockCharge.State.CHARGING || state == DockCharge.State.UNLOADING, lang.get(line).getAsString().contains("%s"), "whether the line for " + state + " takes a rate");
            }
        }
        assertTrue(lang.get(PREFIX + State.STOPPED.line(false)).getAsString().contains("charging"));
        assertTrue(lang.has(PREFIX + "dock_fill.aboard") && lang.has(PREFIX + "dock_charge.aboard") && lang.has(PREFIX + "dock_fill.out"));
    }

    /** What stands still is told of by the way it is turned: a pipe is to push in one way and to pull the other. */
    @Test
    void aHolderTurnedRoundHasLinesOfItsOwn() {
        assertEquals("dock_fill.idle", State.IDLE.line(false));
        assertEquals("dock_fill.idle_out", State.IDLE.line(true));
        assertEquals("dock_fill.stopped_out", State.STOPPED.line(true));
        assertEquals("dock_charge.idle_out", DockCharge.State.IDLE.line(true));
        assertEquals("dock_charge.no_battery_out", DockCharge.State.NO_BATTERY.line(true));
        assertEquals("dock_charge.no_battery", DockCharge.State.NO_BATTERY.line(false));
    }
}
