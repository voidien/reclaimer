package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * A block entity renderer that draws beyond its own block says so with {@code shouldRenderOffScreen}, and every such renderer
 * also sets {@code getRenderBoundingBox} to cover what it draws. NeoForge's default box is the one block, and plain NeoForge
 * culls even a global block entity by that box, so a big model vanishes whenever its block leaves the view. Sodium skips that
 * * check, so neither a dev run nor the test client ever shows it: the Launch Complex and the Spire tower did this until
 * 2026-11-30.
 */
class RenderBoxesTest {
    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private static String read(Path path) {
        try {
            return Files.readString(path);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static List<Path> offScreenRenderers() throws IOException {
        try (Stream<Path> files = Files.walk(root().resolve("src/main/java"))) {
            return files.filter(path -> path.toString().endsWith(".java"))
                    .filter(path -> read(path).contains("boolean shouldRenderOffScreen("))
                    .toList();
        }
    }

    @Test
    void everyOffScreenRendererSetsItsBox() throws IOException {
        List<String> missing = offScreenRenderers().stream()
                .filter(path -> !read(path).contains("AABB getRenderBoundingBox("))
                .map(path -> root().relativize(path).toString())
                .toList();
        assertTrue(missing.isEmpty(), "these renderers draw beyond their block but keep NeoForge's one-block render box, "
                + "so the model vanishes when that block is off screen: override getRenderBoundingBox to cover the model: " + missing);
    }

    /** The scan finds the renderers it is meant for, so a moved folder or a renamed method cannot make it pass on nothing. */
    @Test
    void theScanFindsTheBigModels() throws IOException {
        List<String> names = offScreenRenderers().stream().map(path -> path.getFileName().toString()).toList();
        assertTrue(names.containsAll(List.of("LaunchComplexRenderer.java", "SpireTowerRenderer.java", "MonolithGhostRenderer.java")),
                "the scan should find the big-model renderers, found only: " + names);
    }
}
