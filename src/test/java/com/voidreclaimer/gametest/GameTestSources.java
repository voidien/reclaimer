package com.voidreclaimer.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * The GameTest sources that the checks reading them share ({@link GameTestStaticsTest}, {@link GameTestSpotsTest},
 * {@link GameTestConfigBatchTest}, {@link GameTestComputerIdsTest}): every {@code .java} file under {@code gametest/}, its area
 * subfolders included (gametest-walk-recursive, 2026-12-04). They each listed the one flat folder before, so a class moved into
 * {@code gametest/cc/} would have dropped out of every check without a word; each check's own floor now sits near today's count, so a
 * subfolder missed fails loudly.
 */
final class GameTestSources {
    private GameTestSources() {
    }

    /** The repository's root: the folder that holds {@code CLAUDE.md}, from wherever the test runs. */
    static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    /** The GameTest source folder of the repository. */
    static Path folder() {
        return root().resolve("src/main/java/com/voidreclaimer/gametest");
    }

    /**
     * Every {@code .java} file under {@code dir}, at any depth, as its simple class name (the name the GameTest registry and the filters
     * use) to its text, in name order. Two files with one simple name in two folders are refused: the checks key a class by that name, and
     * the second would hide the first.
     */
    static Map<String, String> read(Path dir) throws IOException {
        Map<String, String> byName = new TreeMap<>();
        try (Stream<Path> files = Files.walk(dir)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).sorted().toList()) {
                String name = file.getFileName().toString().replace(".java", "");
                if (byName.put(name, Files.readString(file)) != null) {
                    throw new IllegalStateException("two GameTest sources are named " + name + ": give one another name");
                }
            }
        }
        return byName;
    }
}
