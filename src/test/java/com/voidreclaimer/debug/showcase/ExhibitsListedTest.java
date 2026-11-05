package com.voidreclaimer.debug.showcase;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Every showcase exhibit has a row in its wing's page (docs/showcase/<wing>.md), so the pages list what the showcase builds. */
class ExhibitsListedTest {
    private static final Path ROOT = root();

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    @Test
    void everyExhibitIsListedInItsWingsPage() throws IOException {
        List<String> missing = new java.util.ArrayList<>();
        for (Exhibit exhibit : Showcase.all()) {
            Path page = ROOT.resolve(exhibit.wing().docFile());
            String text = Files.exists(page) ? Files.readString(page) : "";
            if (!text.contains("`" + exhibit.id() + "`")) {
                missing.add(exhibit.id() + " in " + exhibit.wing().docFile());
            }
        }
        assertEquals(List.of(), missing);
    }

    @Test
    void everyWingHasAPage() {
        List<String> missing = java.util.Arrays.stream(Wing.values()).map(Wing::docFile).filter(file -> !Files.exists(ROOT.resolve(file))).toList();
        assertEquals(List.of(), missing);
    }
}
