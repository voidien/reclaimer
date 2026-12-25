package com.voidreclaimer.gametest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * No GameTest gives a vessel or a station one of the names a new vessel is given by itself ({@code VesselNames}). A test finds its ship
 * by name, and which name another test's vessel gets hangs on how many were made before it: with a few tests added, a vessel of one test
 * was called "Homespun" by itself, and the dock test that had named its own so found that one, and removed it under the other test.
 */
class GameTestVesselNamesTest {
    private static final Pattern NAMING = Pattern.compile("\\b(?:renameVessel|setVesselName|setStationName|setName)\\([^;\"]*\"([^\"]*)\"");
    /** The names a second round gives: a word and a number. */
    private static final Pattern NUMBERED = Pattern.compile(" \\d+$");
    /** At least this many names given in tests (2026-12-25), so a pattern or a folder that misses them fails. */
    private static final int FLOOR = 30;

    private static Set<String> words() throws IOException {
        Set<String> words = new TreeSet<>();
        try (Stream<Path> files = Files.list(GameTestSources.root().resolve("src/main/resources/data/void_reclaimer/void_reclaimer/vessel_name_words"))) {
            for (Path file : files.toList()) {
                JsonParser.parseString(Files.readString(file)).getAsJsonObject().getAsJsonArray("words").forEach(word -> words.add(word.getAsString()));
            }
        }
        return words;
    }

    /** Every name given in {@code sources}, as "class: name". */
    private static List<String> given(Map<String, String> sources) {
        List<String> given = new ArrayList<>();
        sources.forEach((file, source) -> {
            Matcher naming = NAMING.matcher(source);
            while (naming.find()) {
                given.add(file + ": " + naming.group(1));
            }
        });
        return given;
    }

    private static List<String> clashes(List<String> given, Set<String> words) {
        return given.stream().filter(name -> words.contains(NUMBERED.matcher(name.substring(name.indexOf(": ") + 2)).replaceAll(""))).toList();
    }

    @Test
    void noTestGivesANameANewVesselMayGet() throws IOException {
        List<String> given = given(GameTestSources.read(GameTestSources.folder()));
        assertTrue(given.size() >= FLOOR, "only " + given.size() + " names found: the pattern or the folder misses them");
        assertEquals(List.of(), clashes(given, words()), "names a new vessel may be given by itself: put \"Test \" before them");
    }

    @Test
    void aClashIsFound() {
        List<String> given = given(Map.of("A", "helm.renameVessel(\"Wren\"); ship.setName(\"Wren 2\"); ship.setName(\"Test Wren\"); lua.setVesselName(plate, \"Wren\")"));
        assertEquals(List.of("A: Wren", "A: Wren 2", "A: Test Wren", "A: Wren"), given);
        assertEquals(List.of("A: Wren", "A: Wren 2", "A: Wren"), clashes(given, Set.of("Wren")));
    }
}
