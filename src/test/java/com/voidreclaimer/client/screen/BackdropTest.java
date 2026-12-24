package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.client.debug.BackdropCheck;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The backdrop behind our screens (the UI redo, row n1202k-ui-backdrop: no blur, a light tint) and its stand-in scenes. */
class BackdropTest {
    @Test
    void theTintIsALightBlackSoTheWorldShowsThrough() {
        int alpha = Kit.BACKDROP_TINT >>> 24;
        assertEquals(0, Kit.BACKDROP_TINT & 0xFFFFFF, "the tint darkens and colours nothing");
        assertTrue(alpha > 0 && alpha <= 0x40, String.format("a light tint is a quarter black at most, not %02X", alpha));
    }

    @Test
    void theStandInsRunFromTheDarkestToTheBrightest() {
        assertEquals(Set.of("space", "sky", "sun"), BackdropCheck.SCENES.keySet());
        double space = Contrast.ratio(BackdropCheck.SCENES.get("space")[0], 0xFF000000);
        double sky = Contrast.ratio(BackdropCheck.SCENES.get("sky")[0], 0xFF000000);
        double sun = Contrast.ratio(BackdropCheck.SCENES.get("sun")[0], 0xFF000000);
        assertTrue(space < 1.1 && sky > 5 && sun > sky, String.format("space %.2f, sky %.2f, sun %.2f against black", space, sky, sun));
    }

    /** A class of ours on vanilla's container screens: its {@code renderBackground} draws the gradient and then {@code renderBg}. */
    private static final Pattern CONTAINER_SCREEN = Pattern.compile("extends\\s+[\\w.]*(?:AbstractContainerScreen|EffectRenderingInventoryScreen)\\s*<");
    private static final Pattern DEAD_OVERRIDE = Pattern.compile("void\\s+(renderMenuBackground|renderBlurredBackground)\\s*\\(");

    @Test
    void noContainerScreenOverridesWhatAContainerScreenNeverCalls() throws IOException {
        List<Path> screens = containerScreens();
        assertTrue(screens.stream().anyMatch(p -> p.endsWith("MatterExtractorScreen.java")), "the scan finds the container screens: " + screens);
        for (Path screen : screens) {
            Matcher dead = DEAD_OVERRIDE.matcher(Files.readString(screen));
            assertFalse(dead.find(), () -> screen.getFileName() + " overrides " + dead.group(1)
                    + ", which a container screen in a world never calls: draw Kit.backdrop from renderTransparentBackground");
        }
    }

    @Test
    void theMatterExtractorDrawsKitsTintInPlaceOfVanillasGradient() throws IOException {
        String source = Files.readString(root().resolve("src/main/java/com/voidreclaimer/client/screen/MatterExtractorScreen.java"));
        Matcher method = Pattern.compile("public void renderTransparentBackground\\(GuiGraphics \\w+\\) \\{(.*?)\\n    }", Pattern.DOTALL).matcher(source);
        assertTrue(method.find(), "MatterExtractorScreen overrides renderTransparentBackground");
        String body = method.group(1);
        assertTrue(body.contains("Kit.backdrop("), "it draws Kit's backdrop: " + body);
        assertFalse(body.contains("super."), "and not vanilla's dark gradient as well: " + body);
    }

    /** Every plain screen of ours that asks vanilla for its background turns the blur off and draws Kit's tint (no-blur-left). */
    @Test
    void noScreenOfOursBlursTheWorld() throws IOException {
        List<Path> containers = containerScreens();
        List<String> asked = new java.util.ArrayList<>();
        try (Stream<Path> files = Files.walk(root().resolve("src/main/java/com/voidreclaimer/client"))) {
            for (Path file : files.filter(p -> p.toString().endsWith("Screen.java") && !containers.contains(p)).toList()) {
                String source = Files.readString(file);
                if (!source.contains("super.renderBackground(")) {
                    continue;
                }
                asked.add(file.getFileName().toString());
                Matcher blur = Pattern.compile("void renderBlurredBackground\\(float \\w+\\) \\{(.*?)\\n    }", Pattern.DOTALL).matcher(source);
                assertTrue(blur.find() && !blur.group(1).contains("super."), file.getFileName() + " blurs the world behind it");
                assertTrue(Pattern.compile("void renderMenuBackground\\(").matcher(source).find() && source.contains("Kit.backdrop("),
                        file.getFileName() + " draws vanilla's dark menu texture behind it");
            }
        }
        assertTrue(asked.containsAll(List.of("BackupCoreScreen.java", "JumpListScreen.java", "ReplicatorScreen.java")), "the scan finds them: " + asked);
    }

    private static List<Path> containerScreens() throws IOException {
        try (Stream<Path> files = Files.walk(root().resolve("src/main/java/com/voidreclaimer"))) {
            return files.filter(p -> p.toString().endsWith(".java")).filter(p -> {
                try {
                    return CONTAINER_SCREEN.matcher(Files.readString(p)).find();
                } catch (IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            }).toList();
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
