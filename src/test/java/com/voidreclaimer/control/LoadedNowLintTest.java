package com.voidreclaimer.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * A far place is read in {@code control/} and {@code network/} only if its chunk is loaded now ({@link LoadedNow}, the owner's answer
 * {@code n1209n-idea-loaded-chunk-now}): {@code isLoaded} and {@code hasChunkAt} count a chunk still loading, and a GameTest with an
 * unticketed chunk cannot tell them apart, so the names-look-sync review caught one in {@code network/} by reading. This reads the source.
 */
class LoadedNowLintTest {
    static final Pattern LOOSE = Pattern.compile("\\.(?:isLoaded|hasChunkAt|hasChunksAt)\\(");
    static final List<String> PACKAGES = List.of("control", "network");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    @Test
    void theLooseChecksAreCaughtAndTheHelperIsNot() {
        assertTrue(LOOSE.matcher("if (!level.isLoaded(pos)) {").find());
        assertTrue(LOOSE.matcher("level.hasChunkAt(pos)").find());
        assertFalse(LOOSE.matcher("LoadedNow.loaded(level, pos)").find());
        assertFalse(LOOSE.matcher("level.getChunkSource().getChunkNow(x, z)").find());
    }

    @Test
    void noFarReadInControlOrNetworkCountsAChunkStillLoading() throws IOException {
        Path main = root().resolve("src/main/java/com/voidreclaimer");
        List<String> loose = new ArrayList<>();
        for (String pkg : PACKAGES) {
            try (Stream<Path> files = Files.walk(main.resolve(pkg))) {
                for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                    List<String> lines = Files.readAllLines(file);
                    for (int i = 0; i < lines.size(); i++) {
                        if (LOOSE.matcher(lines.get(i)).find()) {
                            loose.add(main.relativize(file) + ":" + (i + 1));
                        }
                    }
                }
            }
        }
        assertEquals(List.of(), loose, "read a far place through control/LoadedNow: isLoaded counts a chunk still loading");
    }
}
