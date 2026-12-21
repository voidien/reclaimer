package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** {@code /void_reclaimer debug pace}'s counting: dust off the gathered record, pickups and breaks by id, laps, rates and the file. */
class PaceTallyTest {
    private static final String METALLIC = "void_reclaimer:metallic";
    private static final String ICE = "void_reclaimer:ice";

    /** Two minutes of play: 60 metallic dust gathered, 24 raw iron picked up in two goes, 3 rock broken, a lap at one minute. */
    private static PaceTally twoMinutes() {
        PaceTally run = new PaceTally(1000, 50_000, Map.of(METALLIC, 100f, ICE, 5f));
        run.pickedUp("minecraft:raw_iron", 20);
        run.broke("void_reclaimer:asteroid_silicate");
        run.lap("first", 1000 + 1200, Map.of(METALLIC, 120f, ICE, 5f));
        run.pickedUp("minecraft:raw_iron", 4);
        run.pickedUp("minecraft:raw_iron", 0);
        run.broke("void_reclaimer:asteroid_silicate");
        run.broke("void_reclaimer:asteroid_ice");
        return run;
    }

    @Test
    void countsDustOffTheRecordAndPickupsAndBreaksById() {
        PaceTally run = twoMinutes();
        assertEquals(Map.of(METALLIC, 60.0), run.dust(Map.of(METALLIC, 160f, ICE, 5f)), "dust is what the record rose by, an unchanged kind left out");
        assertEquals(Map.of("minecraft:raw_iron", 24L), run.items());
        assertEquals(Map.of("void_reclaimer:asteroid_silicate", 2L, "void_reclaimer:asteroid_ice", 1L), run.blocks());
    }

    @Test
    void aLapHoldsOnlyWhatCameSinceTheLastOne() {
        PaceTally run = twoMinutes();
        PaceTally.Lap second = run.lap("", 1000 + 2400, Map.of(METALLIC, 160f, ICE, 5f));
        assertEquals("lap 2", second.label(), "an unlabelled lap is numbered");
        assertEquals(120.0, second.atSeconds());
        assertEquals(60.0, second.seconds());
        assertEquals(Map.of(METALLIC, 40.0), second.dust());
        assertEquals(Map.of("minecraft:raw_iron", 4L), second.items());
        assertEquals(Map.of("void_reclaimer:asteroid_silicate", 1L, "void_reclaimer:asteroid_ice", 1L), second.blocks());
        assertEquals(List.of("Pace lap 2: 1:00 of game time (at 2:00)", "  dust: metallic 40 (40/min)", "  items picked up: raw_iron 4 (4/min)",
                "  blocks broken: asteroid_ice 1 (1/min), asteroid_silicate 1 (1/min)"), PaceTally.lapLines(second));
    }

    @Test
    void ratesAreAMinutesWorthOfGameTime() {
        assertEquals(Map.of("a", 5.0, "b", 0.333), PaceTally.perMinute(Map.of("a", 15L, "b", 1L), 180.0));
        assertTrue(PaceTally.perMinute(Map.of("a", 1L), 0.0).isEmpty(), "no time, no rate");
        PaceTally run = twoMinutes();
        assertEquals(List.of("Pace since start: 2:00 of game time, 1:30 real, 1 lap", "  dust: metallic 60 (30/min)", "  items picked up: raw_iron 24 (12/min)",
                "  blocks broken: asteroid_silicate 2 (1/min), asteroid_ice 1 (0.50/min)"), run.totalLines(1000 + 2400, 50_000 + 90_000, Map.of(METALLIC, 160f)));
        assertEquals(List.of("Pace since start: 0:00 of game time, 0:00 real, 0 laps", "  nothing gathered, picked up or broken"),
                new PaceTally(5, 5, Map.of()).totalLines(5, 5, Map.of()));
    }

    @Test
    void aBreakCountsWhenNobodyCancelledItOrTheBlockIsGoneAnyway() {
        assertTrue(PaceTally.broken(false, true), "a plain break, the block still there until after the event");
        assertTrue(PaceTally.broken(true, false), "the drill grinding rock: cancelled, the block removed by hand");
        assertFalse(PaceTally.broken(true, true), "a refused break: cancelled, the block still there");
    }

    /** The file tools/pace.py --rates reads; tools/test_pace.py reads the same sample, so the two sides can't drift apart. */
    @Test
    void theFileIsTheSampleToolsPaceReads() throws IOException {
        PaceTally run = twoMinutes();
        JsonObject written = run.json(1000 + 2400, 50_000 + 90_000, Map.of(METALLIC, 160f, ICE, 5f));
        try (InputStream in = PaceTallyTest.class.getResourceAsStream("/pace-rates-sample.json")) {
            JsonObject sample = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals(sample, written);
        }
    }

    @Test
    void clockAndAmounts() {
        assertEquals("0:59", PaceTally.clock(59.4));
        assertEquals("1:01:05", PaceTally.clock(3665));
        assertEquals("12", PaceTally.amount(12.0));
        assertEquals("0.33", PaceTally.amount(0.333));
        assertEquals("rich_asteroid_ice", PaceTally.shortId("void_reclaimer:rich_asteroid_ice"));
        assertEquals("create:zinc_ore", PaceTally.shortId("create:zinc_ore"));
    }
}
