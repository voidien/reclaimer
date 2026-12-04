package com.voidreclaimer.gametest;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * No two real computers, turtles or pocket computers in one suite's GameTests share an id (t1118a-unique-computer-ids). CC keeps a
 * computer's files in the world's {@code computer/<id>} folder, so two tests that give one id to two computers in one world share an
 * {@code out.txt}, a {@code stop} file or a startup script, and fail only now and then, as the order of the tests falls. The main and the
 * Aeronautics suites run in separate worlds ({@code run/} and {@code run-aero/}), but a test moved from one to the other would bring its
 * id with it, so ids are kept apart across both. Read from the sources, as {@link GameTestSpotsTest} reads the spots: every
 * {@code int *_COMPUTER|_TURTLE|_POCKET... = 5_226_020;} constant of a class that is a {@code @GameTestHolder}, with a value of a million
 * or more (the small ones are tick counts). A computer whose id is computed or passed in is left out, so this is a net, not a proof.
 */
class GameTestComputerIdsTest {
    private static final Pattern ID = Pattern.compile("\\bint\\s+([A-Z][A-Z0-9_]*(?:COMPUTER|TURTLE|POCKET)[A-Z0-9_]*)\\s*=\\s*(\\d[\\d_]*)\\s*;");
    /** What a real id is at least: the ids in use are 5_226_000 and up, and a tick count or a size is far below. */
    private static final long LEAST_ID = 1_000_000;

    /** At least this many ids over every class (55 on 2026-12-04), so a folder the scan misses fails. */
    private static final int FLOOR_IDS = 52;

    /** Every id constant of the sources given as (file name, text), by the id it holds. */
    static Map<Long, List<String>> idsIn(Map<String, String> files) {
        Map<Long, List<String>> byId = new TreeMap<>();
        for (Map.Entry<String, String> file : files.entrySet()) {
            Matcher match = ID.matcher(file.getValue());
            while (match.find()) {
                long id = Long.parseLong(match.group(2).replace("_", ""));
                if (id >= LEAST_ID) {
                    byId.computeIfAbsent(id, k -> new ArrayList<>()).add(file.getKey() + "." + match.group(1));
                }
            }
        }
        return byId;
    }

    /** The ids that more than one constant holds, each with the constants that hold it, as one line each. */
    static List<String> repeats(Map<String, String> files) {
        List<String> lines = new ArrayList<>();
        for (Map.Entry<Long, List<String>> entry : idsIn(files).entrySet()) {
            if (entry.getValue().size() > 1) {
                lines.add(String.format("%,d is held by %s", entry.getKey(), String.join(" and ", entry.getValue())));
            }
        }
        return lines;
    }

    @Test
    void noTwoComputersOfTheGameTestsShareAnId() throws IOException {
        Map<String, String> files = GameTestSources.read(GameTestSources.folder());
        // The net must see the ids it is for: the real computers, turtles and pocket computers are about forty.
        assertTrue(idsIn(files).size() >= FLOOR_IDS, "the scan found only " + idsIn(files).size() + " ids: has the way ids are declared changed?");
        List<String> repeated = repeats(files);
        assertTrue(repeated.isEmpty(), "a computer id is given to two computers (they would share one world folder): " + String.join("; ", repeated));
    }

    @Test
    void aRepeatedIdIsFoundAndATickCountIsNot() {
        Map<String, String> files = new TreeMap<>(Map.of(
                "A", "private static final int DOCK_COMPUTER = 5_226_004;\nprivate static final int SETTLE_TICKS = 40;\n",
                "B", "private static final int OTHER_COMPUTER = 5_226_004;\nprivate static final int WAIT_TURTLE_TICKS = 40;\n",
                "C", "private static final int ALONE_TURTLE = 5_227_000;\nprivate static final int WAIT_COMPUTER_TICKS = 40;\n"));
        List<String> repeated = repeats(files);
        assertTrue(repeated.size() == 1 && repeated.get(0).contains("A.DOCK_COMPUTER and B.OTHER_COMPUTER"), "found " + repeated);
    }

    @Test
    void anIdInAnAreaFolderIsReadLikeOneAtTheRoot(@TempDir Path dir) throws IOException {
        // Since gametest-walk-recursive (2026-12-04) the classes may sit in area folders (gametest/cc/): an id there is read too.
        Files.writeString(dir.resolve("RootGameTests.java"), "private static final int DOCK_COMPUTER = 5_226_004;\n");
        Files.createDirectories(dir.resolve("cc"));
        Files.writeString(dir.resolve("cc/CCRealGameTests.java"), "private static final int OTHER_COMPUTER = 5_226_004;\n");
        List<String> repeated = repeats(GameTestSources.read(dir));
        assertTrue(repeated.size() == 1 && repeated.get(0).contains("CCRealGameTests.OTHER_COMPUTER and RootGameTests.DOCK_COMPUTER"),
                "found " + repeated);
    }
}
