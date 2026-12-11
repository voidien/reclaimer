package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.client.debug.BackdropCheck;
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

/**
 * The one set of colours (UI plan step 4.3, the style guide in docs/design/ui.md), the HUD's too since the UI redo's one palette
 * (the owner's answer of 2026-12-02, row n1202k-ui-palette).
 */
class KitColoursTest {
    /** The panel sprite's plain middle, the lightest ground text sits on (sampled from {@code kit/panel.png}). */
    private static final int PANEL_MIDDLE = 0x332934;
    /** The status red is the one red for text and marks too (the owner's answer of 2026-11-07); it must not get darker than it is. */
    private static final double CRITICAL_FLOOR = 2.5;
    private static final Map<String, Integer> TEXT_COLOURS = Map.of("TEXT", Kit.TEXT, "DIM", Kit.DIM, "ACCENT", Kit.ACCENT, "OK",
            Kit.OK, "CAUTION", Kit.CAUTION, "CRITICAL", Kit.CRITICAL);

    @Test
    void everyTextColourReadsOnThePanelAndTheInset() {
        assertReads(new int[] {PANEL_MIDDLE, Kit.INSET, Kit.ROW});
    }

    @Test
    void everyTextColourReadsOnTheHudsGround() {
        assertReads(new int[] {Kit.HUD_GROUND});
    }

    @Test
    void everyTextColourReadsOnAPaneOfASeeThroughPanelOverTheBrightestBackdrop() {
        // A kit 3 panel at the default opacity over the brightest stand-in (looking into a sun), and a pane on it: what text sits on.
        int sun = BackdropCheck.SCENES.get("sun")[0];
        int tinted = Contrast.over(Kit.BACKDROP_TINT, sun);
        int panel = Contrast.over(ScreenOpacity.of(Kit.HUD_GROUND, ScreenOpacity.DEFAULT_PERCENT), tinted);
        int pane = Contrast.over(ScreenOpacity.of(Kit.HUD_GROUND, ScreenOpacity.DEFAULT_PERCENT), panel);
        assertReads(new int[] {pane});
    }

    @Test
    void everyTextColourReadsOnACardOverTheBrightestBackdrop() {
        // A toast or a hint card has no backdrop tint under it: its ground alone over a sun, at the screens' opacity at its lowest.
        int sun = BackdropCheck.SCENES.get("sun")[0];
        assertReads(new int[] {Contrast.over(Kit.cardGround(0), sun), Contrast.over(Kit.cardGround(ScreenOpacity.DEFAULT_PERCENT), sun)});
    }

    @Test
    void noScreenKeepsItsOwnTextColours() throws IOException {
        // A screen that defines its own TEXT, DIM, ACCENT or WARN drifts from the set again (twelve did before 4.3).
        Pattern own = Pattern.compile("static final int (TEXT|DIM|ACCENT|WARN|TITLE) = 0x");
        List<String> found = new ArrayList<>();
        for (Path file : sources("client/screen")) {
            if (file.endsWith("Kit.java")) {
                continue;
            }
            Matcher match = own.matcher(Files.readString(file));
            while (match.find()) {
                found.add(file.getFileName() + ": its own " + match.group(1));
            }
        }
        assertTrue(found.isEmpty(), "use Kit's text colours instead: " + found);
    }

    @Test
    void noScreenOrHudLayerUsesTheRetiredPurple() throws IOException {
        // Purple broke "cyan is the AI's" and read as Carbon dust (the body's paint palette may still offer it: that is the player's choice).
        Pattern purple = Pattern.compile("0x(?:FF)?B9A2FF|0xFFC792EA", Pattern.CASE_INSENSITIVE);
        List<String> found = new ArrayList<>();
        List<Path> files = new ArrayList<>(sources("client/screen"));
        files.addAll(sources("client/hud"));
        for (Path file : files) {
            if (purple.matcher(Files.readString(file)).find()) {
                found.add(file.getFileName() + ": purple");
            }
        }
        assertTrue(found.isEmpty(), "use Kit's colours instead: " + found);
    }

    @Test
    void noHudLayerKeepsTheHudsOldColours() throws IOException {
        // Before the redo the HUD had its own cyan, red, amber and grey, and five near-whites; a layer that writes one again drifts from Kit.
        Pattern old = Pattern.compile("0x[0-9A-Fa-f]{0,2}(9FE8FF|FF5050|FF5555|FFB040|FFAA33|FFAA40|6F8A99|DDE6EE|D8E8D0|CFE8FF|C8F2FF|E8F4FF)\\b",
                Pattern.CASE_INSENSITIVE);
        List<String> found = new ArrayList<>();
        for (Path file : sources("client/hud")) {
            Matcher match = old.matcher(Files.readString(file));
            while (match.find()) {
                found.add(file.getFileName() + ": " + match.group());
            }
        }
        assertTrue(found.isEmpty(), "use Kit's colours instead (TEXT, DIM, ACCENT, CYAN, CAUTION, CRITICAL): " + found);
    }

    private static void assertReads(int[] grounds) {
        TEXT_COLOURS.forEach((name, colour) -> {
            for (int ground : grounds) {
                double ratio = Contrast.ratio(colour, ground);
                assertTrue(ratio >= (name.equals("CRITICAL") ? CRITICAL_FLOOR : Contrast.READABLE),
                        String.format("Kit.%s on %06X reads at %.2f:1", name, ground & 0xFFFFFF, ratio));
            }
        });
    }

    private static List<Path> sources(String dir) throws IOException {
        try (Stream<Path> files = Files.walk(root().resolve("src/main/java/com/voidreclaimer/" + dir))) {
            return files.filter(p -> p.toString().endsWith(".java")).toList();
        }
    }

    /** The checkout's root: the tests run from the run directory. */
    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }
}
