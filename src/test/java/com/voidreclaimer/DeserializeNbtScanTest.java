package com.voidreclaimer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * No new {@code deserializeNBT(...)} call in our sources unless the list below names its file. An item handler's {@code deserializeNBT}
 * skips a stack it can't read (an item of a mod gone), and the next save writes the handler without it: the stack is lost. A block entity
 * loads its stacks through {@code SavedStacks.loadHandler}, which keeps them as saved (CLAUDE.md, "Extensibility" rule 9). Each file kept
 * here says why in one line, with its number of calls; a file whose calls went fails too, so the list only shrinks. Reads the sources.
 */
class DeserializeNbtScanTest {
    private static final Path ROOT = root();
    private static final Path SOURCES = ROOT.resolve("src/main/java");

    /** A file's path under {@code src/main/java/com/voidreclaimer/}, its calls allowed, and why. */
    private record Allowed(int calls, String why) {}

    private static final Map<String, Allowed> ALLOWED = Map.of(
            "registry/SavedStacks.java", new Allowed(1, "the safe reader itself: it hands the handler a tag cleaned of what it can't read"),
            "fabricator/FabricatorBlockEntity.java", new Allowed(1,
                    "the output reads whole, then unreadableInOutput keeps from the same tag what it skipped; moving to loadHandler is left"));

    /** A call, not a declaration ({@code void deserializeNBT(}) or a comment. */
    private static final Pattern CALL = Pattern.compile("(?<!void )\\bdeserializeNBT\\s*\\(");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    @Test
    void noNewDeserializeNbtCalls() throws IOException {
        Path ours = SOURCES.resolve("com/voidreclaimer");
        List<Path> files;
        try (Stream<Path> walk = Files.walk(ours)) {
            files = walk.filter(path -> path.toString().endsWith(".java")).sorted().toList();
        }
        Map<String, Integer> found = new TreeMap<>();
        for (Path file : files) {
            int calls = 0;
            for (String line : Files.readAllLines(file)) {
                String code = line.strip();
                if (code.startsWith("*") || code.startsWith("/*") || code.startsWith("//")) {
                    continue;
                }
                int comment = code.indexOf("//");
                calls += (int) CALL.matcher(comment < 0 ? code : code.substring(0, comment)).results().count();
            }
            if (calls > 0) {
                found.put(ours.relativize(file).toString().replace('\\', '/'), calls);
            }
        }
        Map<String, Integer> allowed = new TreeMap<>();
        ALLOWED.forEach((file, entry) -> allowed.put(file, entry.calls()));
        assertEquals(allowed, found, "deserializeNBT drops a stack it can't read: load through SavedStacks.loadHandler, or list the file"
                + " here with why (a file whose calls went comes off the list)");
    }
}
