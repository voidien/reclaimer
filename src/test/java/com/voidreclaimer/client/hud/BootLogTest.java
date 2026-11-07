package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** The AI's chat line when a frame or a sensor comes online (UI 3.2b, docs/design/ui.md, "Systems online"). */
class BootLogTest {
    @Test
    void everyBuiltInSensorHasItsOwnLine() throws Exception {
        String items = Files.readString(root().resolve("src/main/java/com/voidreclaimer/registry/ModItems.java"));
        Matcher sensor = Pattern.compile("\\(\"([a-z_0-9]+)\", ModuleStats\\.simple\\(ModuleKind\\.SENSOR\\b").matcher(items);
        List<String> sensors = new ArrayList<>();
        while (sensor.find()) {
            sensors.add(sensor.group(1));
        }
        // A frame's sensor mounts are ".mount(ModuleKind.SENSOR, n)"; a sensor module is "ModuleStats.simple(ModuleKind.SENSOR, ...)".
        int declared = items.split("ModuleStats\\.simple\\(ModuleKind\\.SENSOR\\b", -1).length - 1;
        assertEquals(declared, sensors.size(), "every sensor in ModItems is found: " + sensors);
        assertTrue(sensors.size() >= 7, "the seven built-in sensors at least: " + sensors);
        JsonObject lang = lang();
        for (String id : sensors) {
            String key = SystemsBoot.onlineKey("item.void_reclaimer." + id);
            assertTrue(lang.has(key), id + " has no line " + key);
            String line = lang.get(key).getAsString();
            assertEquals(SystemsBoot.keys(key).size(), line.split("%s", -1).length - 1, key + " has a placeholder for each key it is given: " + line);
            assertFalse(line.contains("%") && SystemsBoot.keys(key).isEmpty(), key + " takes no arguments");
            for (String mapping : SystemsBoot.keys(key)) {
                assertTrue(lang.has(mapping), key + " names a key mapping with no name: " + mapping);
            }
        }
    }

    @Test
    void ourLinesNameTheKeysThatWorkTheSensorAndNoOtherLineDoes() {
        assertEquals(List.of("key.void_reclaimer.relic_scan"), SystemsBoot.keys("item.void_reclaimer.relic_scanner.online"));
        assertEquals(List.of("key.void_reclaimer.signal_map"), SystemsBoot.keys("item.void_reclaimer.signal_mapper.online"));
        assertEquals(List.of("key.void_reclaimer.sensor_pulse"), SystemsBoot.keys("item.void_reclaimer.dust_sensor.online"));
        assertEquals(List.of(), SystemsBoot.keys("item.void_reclaimer.wreck_finder.online"), "the Wreck Finder has no key");
        assertEquals(List.of(), SystemsBoot.keys("item.addon.radar.online"), "an addon's line is given no key");
        assertEquals(List.of(), SystemsBoot.keys(BootLayer.FRAME_LOG));
    }

    @Test
    void theLineNamesWhatCameOnlineThenSaysWhatItShows() throws Exception {
        JsonObject lang = lang();
        String line = lang.get(BootLayer.LOG).getAsString();
        assertEquals(2, line.split("%s", -1).length - 1, line);
        assertTrue(line.indexOf("%s") < line.lastIndexOf("%s"), line);
        String frame = lang.get(BootLayer.FRAME_LOG).getAsString();
        assertFalse(frame.isBlank() || frame.contains("%"), frame);
    }

    @Test
    void itsOwnLineWinsThenTheFallbackThenNone() {
        Set<String> known = Set.of("item.void_reclaimer.wreck_finder.online", BootLayer.FRAME_LOG);
        assertEquals("item.void_reclaimer.wreck_finder.online",
                SystemsBoot.logKey("item.void_reclaimer.wreck_finder.online", null, known::contains));
        assertEquals("item.addon.radar.online", SystemsBoot.onlineKey("item.addon.radar"));
        assertNull(SystemsBoot.logKey("item.addon.radar.online", null, known::contains), "an addon's sensor with no line has none");
        assertEquals(BootLayer.FRAME_LOG, SystemsBoot.logKey("body.addon.size.cruiser.online", BootLayer.FRAME_LOG, known::contains),
                "a frame with no line of its own gets the frame line");
        Set<String> withOwn = Set.of("body.addon.size.cruiser.online", BootLayer.FRAME_LOG);
        assertEquals("body.addon.size.cruiser.online", SystemsBoot.logKey("body.addon.size.cruiser.online", BootLayer.FRAME_LOG, withOwn::contains));
    }

    private static Path root() {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("CLAUDE.md"))) {
            root = root.getParent();
        }
        return root;
    }

    private static JsonObject lang() throws Exception {
        try (Reader in = new InputStreamReader(BootLogTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"),
                StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }
}
