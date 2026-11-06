package com.voidreclaimer.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * No block entity of ours saves under a key the game writes beside its own data: a chunk's save ({@code saveWithFullMetadata}) puts the
 * block entity's type under "id" and its place under "x", "y" and "z", its components under "components", and NeoForge its attachments
 * and data under theirs, each over whatever was there. The Backup Core and the Station Core both saved their own id under "id", so the
 * type took its place and every load made a new one (found 2026-11-06).
 */
class ReservedTagKeysTest {
    /** The keys a block entity's saved tag holds besides its own data. */
    private static final Set<String> RESERVED = Set.of("id", "x", "y", "z", "components", "NeoForgeData", "neoforge:attachments");
    private static final Pattern PUT = Pattern.compile("\\.put[A-Za-z]*\\(\\s*\"([^\"]+)\"");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    @Test
    void noBlockEntitySavesUnderAReservedKey() throws IOException {
        Path sources = root().resolve("src/main/java");
        Set<String> found = new TreeSet<>();
        try (Stream<Path> files = Files.walk(sources)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String text = Files.readString(file);
                // A block entity's own save (Create's write for its own), whose keys sit beside the game's in the chunk.
                if (!text.contains("BlockEntity") || !(text.contains("void saveAdditional(") || text.contains("void write(CompoundTag"))) {
                    continue;
                }
                Matcher put = PUT.matcher(text);
                while (put.find()) {
                    if (RESERVED.contains(put.group(1))) {
                        found.add(sources.relativize(file) + ": \"" + put.group(1) + "\"");
                    }
                }
            }
        }
        assertEquals(Set.of(), found, "block entities that save under a key the game writes over");
    }
}
