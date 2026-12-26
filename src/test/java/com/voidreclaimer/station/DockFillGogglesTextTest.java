package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.station.DockFill.State;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** What the goggles say of a pipe that fills a held vessel: a line for each state, in the lang file. */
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
    void eachStateHasALineAndOnlyFillingSaysHowFast() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(root().resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json"))).getAsJsonObject();
        for (State state : State.values()) {
            assertTrue(lang.has(PREFIX + state.line()), "no line for " + state);
            assertEquals(state == State.FILLING, lang.get(PREFIX + state.line()).getAsString().contains("%2$s"), "whether the line for " + state + " takes a rate");
        }
        assertTrue(lang.has(PREFIX + "dock_fill.aboard"));
    }
}
