package com.voidreclaimer.client.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class SoundStandInsTest {
    private static final ResourceLocation THRUSTER = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "thruster");
    private static final ResourceLocation CRUNCH = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "crash_crunch");
    private static final ResourceLocation HUM = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ambience_ship_hum");

    private static JsonObject json(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    @Test
    void vanillaSoundsAreStandInsAndOwnFilesAreOwn() {
        JsonObject sounds = json("""
                {"thruster": {"sounds": ["block.fire.ambient"], "subtitle": "subtitles.void_reclaimer.thruster"},
                 "crash_crunch": {"sounds": [{"name": "minecraft:entity.generic.explode"}, {"name": "void_reclaimer:crash/crunch1"}]}}
                """);
        List<SoundStandIns.Row> rows = SoundStandIns.rows(sounds, List.of(THRUSTER, CRUNCH, HUM));
        assertEquals(SoundStandIns.State.STAND_IN, rows.get(0).state());
        assertEquals(List.of("block.fire.ambient"), rows.get(0).plays());
        assertEquals("subtitles.void_reclaimer.thruster", rows.get(0).subtitle());
        assertEquals(SoundStandIns.State.OWN, rows.get(1).state(), "one sound of our own makes it own audio");
        assertEquals(List.of("minecraft:entity.generic.explode", "void_reclaimer:crash/crunch1"), rows.get(1).plays());
        assertEquals("", rows.get(1).subtitle());
        assertEquals(SoundStandIns.State.SILENT, rows.get(2).state(), "no entry plays nothing");
    }

    @Test
    void anEntryWithNoSoundsIsSilent() {
        List<SoundStandIns.Row> rows = SoundStandIns.rows(json("{\"thruster\": {\"sounds\": []}}"), List.of(THRUSTER));
        assertEquals(SoundStandIns.State.SILENT, rows.get(0).state());
    }

    @Test
    void aBareNameIsVanillaEvenWhenItLooksLikeOurs() {
        assertEquals(SoundStandIns.State.STAND_IN, SoundStandIns.state("void_reclaimer", List.of("void_reclaimer_thruster")));
        assertEquals(SoundStandIns.State.OWN, SoundStandIns.state("void_reclaimer", List.of("void_reclaimer:thruster")));
    }

    @Test
    void anotherNamespaceIsAStandIn() {
        assertEquals(SoundStandIns.State.STAND_IN, SoundStandIns.state("void_reclaimer", List.of("minecraft:block.fire.ambient")));
        assertEquals(SoundStandIns.State.STAND_IN, SoundStandIns.state("void_reclaimer", List.of("create:whistle")));
    }

    @Test
    void aPackAboveAddsSoundsUnlessItReplaces() {
        JsonObject base = json("{\"thruster\": {\"sounds\": [\"block.fire.ambient\"], \"subtitle\": \"a\"}, \"crash_crunch\": {\"sounds\": [\"x\"]}}");
        JsonObject adds = json("{\"thruster\": {\"sounds\": [\"void_reclaimer:thruster1\"]}}");
        JsonObject replaces = json("{\"crash_crunch\": {\"replace\": true, \"sounds\": [\"void_reclaimer:crunch\"], \"subtitle\": \"b\"}}");
        JsonObject merged = SoundStandIns.merged(List.of(base, adds, replaces));
        List<SoundStandIns.Row> rows = SoundStandIns.rows(merged, List.of(THRUSTER, CRUNCH));
        assertEquals(List.of("block.fire.ambient", "void_reclaimer:thruster1"), rows.get(0).plays());
        assertEquals("a", rows.get(0).subtitle(), "a subtitle below is kept when the pack above names none");
        assertEquals(List.of("void_reclaimer:crunch"), rows.get(1).plays());
        assertEquals("b", rows.get(1).subtitle());
    }

    @Test
    void linesCountEachStateAndPutSilentFirst() {
        JsonObject sounds = json("""
                {"thruster": {"sounds": ["block.fire.ambient"]}, "crash_crunch": {"sounds": ["void_reclaimer:crunch"], "subtitle": "s"}}
                """);
        List<String> lines = SoundStandIns.lines(SoundStandIns.rows(sounds, List.of(THRUSTER, CRUNCH, HUM)));
        assertEquals(List.of(
                "3 sound events: 1 own audio, 1 stand-in, 1 silent",
                "SILENT ambience_ship_hum (no subtitle)",
                "stand-in thruster -> block.fire.ambient (no subtitle)",
                "own crash_crunch -> void_reclaimer:crunch [s]"), lines);
    }

    @Test
    void theShippedSoundsJsonHasNoSilentEvent() throws Exception {
        java.nio.file.Path path = root().resolve("src/generated/resources/assets/void_reclaimer/sounds.json");
        JsonObject shipped = json(java.nio.file.Files.readString(path));
        List<ResourceLocation> events = shipped.keySet().stream()
                .map(k -> ResourceLocation.fromNamespaceAndPath("void_reclaimer", k)).toList();
        for (SoundStandIns.Row row : SoundStandIns.rows(shipped, events)) {
            org.junit.jupiter.api.Assertions.assertNotEquals(SoundStandIns.State.SILENT, row.state(), row.id() + " plays something");
        }
    }

    /** The checkout's root, found by its CLAUDE.md, so the test reads the same file from any working folder. */
    private static java.nio.file.Path root() {
        java.nio.file.Path path = java.nio.file.Path.of("").toAbsolutePath();
        while (!java.nio.file.Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }
}
