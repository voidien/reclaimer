package com.voidreclaimer.api;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The api jar holds {@code com.voidreclaimer.api} alone, so every class of ours outside it that the api package names is one an addon
 * can't reach through it (docs/design/extension-points.md, "The api jar"). This keeps that list where the doc says it is, so a new one is a
 * choice and not an accident.
 */
class ApiReachesTest {
    private static final Pattern OURS = Pattern.compile("com\\.voidreclaimer\\.(?!api\\.)((?:[a-z]\\w*\\.)*[A-Z]\\w*)");
    private static final Pattern LISTED = Pattern.compile("`([\\w.]+)`");
    private static final String DOC = "docs/design/extension-points.md";

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private static Set<String> reached(Path api) throws IOException {
        Set<String> found = new TreeSet<>();
        try (Stream<Path> files = Files.walk(api)) {
            files.filter(file -> file.toString().endsWith(".java")).forEach(file -> {
                try {
                    Matcher matcher = OURS.matcher(Files.readString(file));
                    while (matcher.find()) {
                        found.add(matcher.group(1));
                    }
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            });
        }
        return found;
    }

    private static Set<String> listed(String doc) {
        int start = doc.indexOf("<!-- api-reaches -->");
        int end = doc.indexOf("<!-- /api-reaches -->");
        Set<String> names = new TreeSet<>();
        Matcher matcher = LISTED.matcher(doc.substring(start, end));
        while (matcher.find()) {
            names.add(matcher.group(1));
        }
        return names;
    }

    @Test
    void theApiReachesOnlyTheListedClassesOfOurs() throws IOException {
        Path root = root();
        Set<String> reached = reached(root.resolve("src/main/java/com/voidreclaimer/api"));
        Set<String> listed = listed(Files.readString(root.resolve(DOC)));
        assertEquals(listed, reached, "com.voidreclaimer.api names these classes outside itself; an addon building against the api jar "
                + "can't reach them. Keep the list in " + DOC + " (\"The api jar\") the same: better, put an api type in front of a new one");
    }
}
