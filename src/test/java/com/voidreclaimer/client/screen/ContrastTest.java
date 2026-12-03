package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The contrast floor for colours from data (the UI redo's one palette, docs/design/ui.md, "Redo (2026-12)"). */
class ContrastTest {
    /** The ion storm's colour in our data: 0x8000FF, which read at about 2.9:1 on the HUD's ground before the floor. */
    private static final int ION_STORM = 0xFF8000FF;

    @Test
    void aColourThatAlreadyReadsIsKeptAsItIs() {
        assertEquals(Kit.TEXT, Contrast.readable(Kit.TEXT, Kit.HUD_GROUND));
        assertEquals(Kit.CAUTION, Contrast.readable(Kit.CAUTION, Kit.HUD_GROUND));
    }

    @Test
    void theIonStormsPurpleIsLiftedUntilItReadsAndStaysPurple() {
        assertTrue(Contrast.ratio(ION_STORM, Kit.HUD_GROUND) < Contrast.READABLE, "the case this floor is for");
        int lifted = Contrast.readable(ION_STORM, Kit.HUD_GROUND);
        assertNotEquals(ION_STORM, lifted);
        assertTrue(Contrast.ratio(lifted, Kit.HUD_GROUND) >= Contrast.READABLE, String.format("%08X reads at %.2f:1", lifted,
                Contrast.ratio(lifted, Kit.HUD_GROUND)));
        int red = lifted >> 16 & 0xFF;
        int green = lifted >> 8 & 0xFF;
        int blue = lifted & 0xFF;
        assertTrue(blue > red && red > green, String.format("%08X is no longer a purple", lifted));
        assertTrue(lifted != (Kit.TEXT | 0xFF000000), "lifted all the way to plain text");
    }

    @Test
    void theLiftKeepsTheColoursAlpha() {
        int halfSeen = 0x80000000 | ION_STORM & 0xFFFFFF;
        assertEquals(0x80000000, Contrast.readable(halfSeen, Kit.HUD_GROUND) & 0xFF000000);
    }

    @Test
    void everySpaceWeathersColourReadsOnTheHudOnceLifted() throws IOException {
        Pattern colour = Pattern.compile("\"color\"\\s*:\\s*(\\d+)");
        List<String> files = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(root().resolve("src/main/resources"))) {
            for (Path file : walk.filter(p -> p.toString().contains("space_weather") && p.toString().endsWith(".json")).toList()) {
                Matcher match = colour.matcher(Files.readString(file));
                if (match.find()) {
                    files.add(file.getFileName().toString());
                    int lifted = Contrast.readable(0xFF000000 | Integer.parseInt(match.group(1)), Kit.HUD_GROUND);
                    assertTrue(Contrast.ratio(lifted, Kit.HUD_GROUND) >= Contrast.READABLE, file.getFileName() + " reads under the floor");
                }
            }
        }
        assertTrue(files.contains("ion_storm.json"), "found the weathers: " + files);
    }

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }
}
