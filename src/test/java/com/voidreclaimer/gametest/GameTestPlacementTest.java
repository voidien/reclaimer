package com.voidreclaimer.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Where a GameTest class sits (gametest-placement-check, 2026-12-04, the last PR of the GameTest split). The GameTests live in area
 * folders under {@code gametest/}, one per Mission section ({@code tools/mission/sections.json}) plus that map's
 * {@code gametest_extra_folders} ({@code debug/}); the root keeps only the harness ({@link #HARNESS}). Test names use only a class's simple name, so two classes with one simple name in two folders would
 * share their test names: that is refused too. Each message names the folder to use and points at the gametest skill.
 */
class GameTestPlacementTest {
    /** The harness classes the root of {@code gametest/} keeps. A new harness class joins this list in the PR that adds it. */
    static final Set<String> HARNESS = Set.of("ChestRead", "GameTestFilter", "GameTestHolders", "GameTestMemoryTests", "GameTestPack",
            "GameTestShuffle", "GameTestWatchdog", "HeldDecks", "HeldKeys", "KeptHandlerChecks", "LeftAtGate", "LeftBehind", "LeftPlayers", "MenuFuzz",
            "RestartTests", "Rigs", "ShipWatch", "ShowcaseChecks", "StepThrows", "PlotTicks", "TestAreas", "TestBodies", "TestTickets", "TestEventListeners", "TestGrids",
            "TestCommands", "TestPlayers", "TickReporter", "VesselReloads", "WaitSpots", "WarmRuns", "Wedges");

    private static final String HINT = " (the gametest skill, \"Where a new class goes\"; `ls src/main/java/com/voidreclaimer/gametest/` lists them)";

    /**
     * What is wrong with these files, given as paths under {@code gametest/} with {@code /} between folders ({@code cc/CCTurtleGameTests.java}),
     * with these area folder names: one line for each file in the wrong place and each simple name used twice. Empty when all is well.
     */
    static List<String> problems(List<String> files, Set<String> areas) {
        List<String> found = new ArrayList<>();
        Map<String, List<String>> byName = new TreeMap<>();
        for (String file : files) {
            if (!file.endsWith(".java")) {
                continue;
            }
            String[] parts = file.split("/");
            String name = parts[parts.length - 1].replace(".java", "");
            byName.computeIfAbsent(name, n -> new ArrayList<>()).add(file);
            if (parts.length == 1) {
                if (!HARNESS.contains(name)) {
                    found.add(file + " sits at the root of gametest/, which keeps only the harness: move it to its area's folder, "
                            + "gametest/<area>/ with package com.voidreclaimer.gametest.<area>, one of " + new TreeSet<>(areas) + HINT
                            + ". A new harness class joins GameTestPlacementTest.HARNESS instead.");
                }
            } else if (parts.length > 2 || !areas.contains(parts[0])) {
                found.add(file + " is not in an area folder: a GameTest class goes straight in gametest/<area>/, one of "
                        + new TreeSet<>(areas) + HINT + ".");
            }
        }
        byName.forEach((name, where) -> {
            if (where.size() > 1) {
                found.add("two GameTest classes are named " + name + " (" + String.join(", ", where) + "): test names use only the simple "
                        + "class name, so the second's tests would clash with the first's. Give one another name" + HINT + ".");
            }
        });
        return found;
    }

    /**
     * The area folder names, all from {@code tools/mission/sections.json}: every section id, and every key of its
     * {@code gametest_extra_folders} (folders that are not a section, such as {@code debug/}; Mission maps each to the section named there,
     * so both read one list).
     */
    static Set<String> areas() throws IOException {
        return areas(Files.readString(GameTestSources.root().resolve("tools/mission/sections.json")));
    }

    static Set<String> areas(String map) {
        Set<String> areas = new TreeSet<>();
        Matcher id = Pattern.compile("\"id\"\\s*:\\s*\"([a-z]+)\"").matcher(map);
        while (id.find()) {
            areas.add(id.group(1));
        }
        Matcher extra = Pattern.compile("\"gametest_extra_folders\"\\s*:\\s*\\{([^}]*)}").matcher(map);
        if (extra.find()) {
            Matcher folder = Pattern.compile("\"([a-z]+)\"\\s*:").matcher(extra.group(1));
            while (folder.find()) {
                areas.add(folder.group(1));
            }
        }
        return areas;
    }

    /** Every {@code .java} file under {@code gametest/}, at any depth, as its path there with {@code /} between folders. */
    static List<String> files() throws IOException {
        Path dir = GameTestSources.folder();
        try (Stream<Path> walk = Files.walk(dir)) {
            return walk.filter(path -> path.toString().endsWith(".java")).map(path -> dir.relativize(path).toString().replace('\\', '/'))
                    .sorted().toList();
        }
    }

    @Test
    void everyGameTestClassSitsInItsAreaFolderAndNoTwoShareAName() throws IOException {
        List<String> files = files();
        assertTrue(files.size() > 330, "the walk found only " + files.size() + " files under gametest/");
        List<String> found = problems(files, areas());
        assertEquals("", String.join("\n", found));
    }

    @Test
    void theSectionMapGivesTheAreaFolders() throws IOException {
        Set<String> areas = areas();
        assertTrue(areas.containsAll(Set.of("cc", "ships", "world", "held", "body", "replicator", "debug", "perf")), "areas: " + areas);
    }

    @Test
    void theExtraFoldersComeFromTheSectionMapAndTheirSectionsAreNoAreas() {
        String map = "{\"gametest_extra_folders\": {\"debug\": \"tests\", \"bench\": \"perf\"}, \"sections\": [{\"id\": \"ships\"}]}";
        assertEquals(Set.of("ships", "debug", "bench"), areas(map));
        assertEquals(Set.of("ships"), areas("{\"sections\": [{\"id\": \"ships\"}]}"));
    }

    @Test
    void aGameTestsClassAtTheRootIsSentToAnAreaFolder() {
        List<String> found = problems(List.of("TestPlayers.java", "NewGameTests.java", "ships/ShipGameTests.java"), Set.of("ships", "world"));
        assertEquals(1, found.size(), String.join("\n", found));
        assertTrue(found.get(0).startsWith("NewGameTests.java sits at the root"), found.get(0));
        assertTrue(found.get(0).contains("gametest/<area>/") && found.get(0).contains("[ships, world]")
                && found.get(0).contains("the gametest skill"), found.get(0));
    }

    @Test
    void aBenchOrAnyOtherClassAtTheRootIsRefusedToo() {
        assertEquals(1, problems(List.of("NewBench.java"), Set.of("perf")).size());
        assertEquals(1, problems(List.of("SomeHelper.java"), Set.of("perf")).size());
    }

    @Test
    void aFolderThatIsNoAreaOrTwoDeepIsRefused() {
        List<String> found = problems(List.of("misc/AGameTests.java", "ships/held/BGameTests.java", "ships/CGameTests.java"), Set.of("ships"));
        assertEquals(2, found.size(), String.join("\n", found));
        assertTrue(found.get(0).startsWith("misc/AGameTests.java is not in an area folder"), found.get(0));
        assertTrue(found.get(1).startsWith("ships/held/BGameTests.java is not in an area folder"), found.get(1));
    }

    @Test
    void twoClassesWithOneSimpleNameAreRefused() {
        List<String> found = problems(List.of("ships/DockGameTests.java", "world/DockGameTests.java", "world/DustGameTests.java"),
                Set.of("ships", "world"));
        assertEquals(1, found.size(), String.join("\n", found));
        assertTrue(found.get(0).contains("two GameTest classes are named DockGameTests (ships/DockGameTests.java, world/DockGameTests.java)"),
                found.get(0));
        assertTrue(found.get(0).contains("the gametest skill"), found.get(0));
    }

    @Test
    void aHarnessClassAtTheRootIsFine() {
        assertEquals(List.of(), problems(List.of("TestAreas.java", "Rigs.java", "cc/CCTurtleGameTests.java"), Set.of("cc")));
    }
}
