package com.voidreclaimer;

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
 * "Is the same ship still at this place" is asked through {@code Ships.sameShipAt} only (the owner's answer
 * {@code n1209n-idea-same-ship-at}): a removed ship's plot is reused by the next ship, and a bare comparison of a kept ship id with
 * {@code Ships.idAt} beside other code has met that three times (the Helm seat, the far-list row, the drone's link). This reads the source
 * and refuses the bare comparison anywhere but {@code ship/Ships.java}. Reading the id to keep it ({@code Ships.idAt} alone) stays fine.
 */
class SameShipAtLintTest {
    /** A kept id compared with the id at a place: {@code x.equals(Ships.idAt(...))}, {@code Ships.idAt(...).equals(x)}, {@code Objects.equals}. */
    static final Pattern BARE = Pattern.compile(
            "\\.equals\\(\\s*(?:com\\.voidreclaimer\\.ship\\.)?Ships\\.idAt\\("
                    + "|Ships\\.idAt\\([^;()]*(?:\\([^;()]*\\)[^;()]*)*\\)\\s*\\.equals\\("
                    + "|Objects\\.equals\\([^;]*Ships\\.idAt\\(");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    @Test
    void theBareComparisonIsCaughtInEachForm() {
        assertTrue(BARE.matcher("vessel.equals(Ships.idAt(level, pos))").find());
        assertTrue(BARE.matcher("ship.equals(com.voidreclaimer.ship.Ships.idAt(level, pos))").find());
        assertTrue(BARE.matcher("Ships.idAt(level, place.pos()).equals(ship)").find());
        assertTrue(BARE.matcher("java.util.Objects.equals(ship, Ships.idAt(level, pos))").find());
        assertFalse(BARE.matcher("UUID ship = Ships.idAt(level, pos);").find());
        assertFalse(BARE.matcher("Ships.sameShipAt(level, pos, ship)").find());
    }

    @Test
    void noCodeButShipsComparesAKeptShipIdWithTheIdAtAPlace() throws IOException {
        Path main = root().resolve("src/main/java");
        List<String> bare = new ArrayList<>();
        try (Stream<Path> files = Files.walk(main)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java") && !f.endsWith(Path.of("com/voidreclaimer/ship/Ships.java"))).toList()) {
                List<String> lines = Files.readAllLines(file);
                for (int i = 0; i < lines.size(); i++) {
                    if (BARE.matcher(lines.get(i)).find()) {
                        bare.add(main.relativize(file) + ":" + (i + 1));
                    }
                }
            }
        }
        assertEquals(List.of(), bare, "use Ships.sameShipAt(level, pos, ship): a reused plot holds another ship");
    }
}
