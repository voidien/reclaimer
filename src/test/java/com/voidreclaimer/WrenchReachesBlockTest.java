package com.voidreclaimer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The game asks a block about a click before it asks the item in the hand, so a block that answers every click ({@code useWithoutItem}: a screen,
 * a door, a readout) and has a use of its own for Create's wrench ({@code onWrenched}) must pass the wrench on from its {@code useItemOn}
 * ({@code hull/ShapedBlock.wrench}). Three blocks did not, and the wrench did nothing on them in the game while their tests, which called
 * {@code onWrenched} themselves, passed (2026-12-25). Reads the source: a method counts from the class itself or one of ours above it.
 */
class WrenchReachesBlockTest {
    private static final Pattern CLASS = Pattern.compile("\\bclass (\\w+)[^{]*?\\bextends (\\w+)");

    @Test
    void aWrenchReachesEveryBlockThatAnswersClicks() throws IOException {
        Map<String, String> sources = new HashMap<>();
        try (Stream<Path> files = Files.walk(root().resolve("src/main/java"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java") && !f.toString().contains("gametest")).toList()) {
                sources.put(file.getFileName().toString().replace(".java", ""), Files.readString(file));
            }
        }
        TreeSet<String> deaf = new TreeSet<>();
        int looked = 0;
        for (String name : sources.keySet()) {
            if (!sources.get(name).contains("InteractionResult onWrenched(") || !anywhere(sources, name, "InteractionResult useWithoutItem(")) {
                continue;
            }
            looked++;
            if (!anywhere(sources, name, "ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION")) {
                deaf.add(name);
            }
        }
        assertTrue(looked >= 2, "only " + looked + " blocks answer both a click and a wrench: were the methods renamed?");
        assertEquals(new TreeSet<String>(), deaf, "a wrench never reaches these blocks: pass it on from useItemOn, as hull/NavLightBlock does");
    }

    private static boolean anywhere(Map<String, String> sources, String name, String words) {
        for (String at = name; at != null && sources.containsKey(at); ) {
            String source = sources.get(at);
            if (source.contains(words)) {
                return true;
            }
            Matcher above = CLASS.matcher(source);
            at = above.find() && above.group(1).equals(at) ? above.group(2) : null;
        }
        return false;
    }

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }
}
