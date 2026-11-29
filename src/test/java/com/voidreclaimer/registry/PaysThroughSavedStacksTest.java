package com.voidreclaimer.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
 * A source check beside {@link PaysAsPlainTest}, apart from it so that it runs in {@code fastTest} (which leaves out the tests that
 * boot the game): no code matches a Create item requirement without {@link SavedStacks#pays} (the owner's answer of 2026-11-28,
 * {@code n1128q-pays-as-plain}).
 */
class PaysThroughSavedStacksTest {
    /** Create's match is by item alone: code that asks it directly, or compares by item, would pay away what an item carries. */
    @Test
    void noCodeMatchesACreateItemRequirementWithoutSavedStacksPays() throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("CLAUDE.md"))) {
            root = root.getParent();
        }
        Pattern bare = Pattern.compile("\\.matches\\(|ItemStack\\.isSameItem\\(");
        List<String> found = new ArrayList<>();
        int files = 0;
        try (Stream<Path> walk = Files.walk(root.resolve("src/main/java"))) {
            for (Path file : walk.filter(path -> path.toString().endsWith(".java")).toList()) {
                String name = root.relativize(file).toString();
                if (name.endsWith("registry/SavedStacks.java") || name.contains("/gametest/")) {
                    continue;
                }
                String source = Files.readString(file);
                if (!source.contains("ItemRequirement")) {
                    continue;
                }
                files++;
                List<String> lines = source.lines().toList();
                for (int i = 0; i < lines.size(); i++) {
                    if (bare.matcher(lines.get(i)).find()) {
                        found.add(name + ":" + (i + 1) + ": " + lines.get(i).strip());
                    }
                }
            }
        }
        assertTrue(files >= 3, "the files that pay for a print were not found: " + files);
        assertEquals(List.of(), found, "code that pays for a Create item requirement by item alone: ask SavedStacks.pays(one, stack)");
    }
}
