package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The one set of text colours (UI plan step 4.3, the style guide in docs/design/ui.md). */
class KitColoursTest {
    /** The panel sprite's plain middle, the lightest ground text sits on (sampled from {@code kit/panel.png}). */
    private static final int PANEL_MIDDLE = 0x332934;
    /** WCAG's floor for body text. */
    private static final double READABLE = 4.5;
    /** The status red is the one red for text and marks too (the owner's answer of 2026-11-07); it must not get darker than it is. */
    private static final double CRITICAL_FLOOR = 2.5;

    @Test
    void everyTextColourReadsOnThePanelAndTheInset() {
        Map<String, Integer> colours = Map.of("TEXT", Kit.TEXT, "DIM", Kit.DIM, "ACCENT", Kit.ACCENT, "OK", Kit.OK,
                "CAUTION", Kit.CAUTION, "CRITICAL", Kit.CRITICAL);
        colours.forEach((name, colour) -> {
            for (int ground : new int[] {PANEL_MIDDLE, Kit.INSET, Kit.ROW}) {
                double ratio = contrast(colour, ground);
                assertTrue(ratio >= (name.equals("CRITICAL") ? CRITICAL_FLOOR : READABLE), String.format("Kit.%s on %06X reads at %.2f:1", name, ground & 0xFFFFFF, ratio));
            }
        });
    }

    @Test
    void noScreenKeepsItsOwnTextColours() throws IOException {
        // A screen that defines its own TEXT, DIM, ACCENT or WARN drifts from the set again (twelve did before 4.3).
        Pattern own = Pattern.compile("static final int (TEXT|DIM|ACCENT|WARN|TITLE) = 0x");
        // Purple broke "cyan is the AI's" and read as Carbon dust (the body's paint palette may still offer it: that is the player's choice).
        Pattern purple = Pattern.compile("0x(?:FF)?B9A2FF|0xFFC792EA", Pattern.CASE_INSENSITIVE);
        List<String> found = new ArrayList<>();
        try (Stream<Path> files = Files.walk(root().resolve("src/main/java/com/voidreclaimer/client/screen"))) {
            for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                if (file.endsWith("Kit.java")) {
                    continue;
                }
                String source = Files.readString(file);
                Matcher match = own.matcher(source);
                while (match.find()) {
                    found.add(file.getFileName() + ": its own " + match.group(1));
                }
                if (purple.matcher(source).find()) {
                    found.add(file.getFileName() + ": purple");
                }
            }
        }
        assertTrue(found.isEmpty(), "use Kit's text colours instead: " + found);
    }

    /** The checkout's root: the tests run from the run directory. */
    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private static double contrast(int a, int b) {
        double la = luminance(a);
        double lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static double luminance(int rgb) {
        return 0.2126 * channel(rgb >> 16) + 0.7152 * channel(rgb >> 8) + 0.0722 * channel(rgb);
    }

    private static double channel(int value) {
        double c = (value & 0xFF) / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }
}
