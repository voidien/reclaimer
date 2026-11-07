package com.voidreclaimer.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Asset mistakes the game only logs: an item texture with no item model (the item shows the purple and black checks) and a file whose
 * name is not a valid resource path (the game ignores it). Reads the source folders, so it needs no game.
 */
class AssetFilesTest {
    private static final Path ROOT = root();
    private static final Path ASSETS = ROOT.resolve("src/main/resources/assets/void_reclaimer");
    private static final Path GENERATED = ROOT.resolve("src/generated/resources/assets/void_reclaimer");
    /** What {@code ResourceLocation} allows in a path. */
    private static final Pattern VALID = Pattern.compile("[a-z0-9_./-]+");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    @Test
    void everyItemTextureHasAnItemModel() throws IOException {
        List<String> missing;
        try (Stream<Path> textures = Files.list(ASSETS.resolve("textures/item"))) {
            missing = textures.map(path -> path.getFileName().toString())
                    .filter(name -> name.endsWith(".png"))
                    .map(name -> name.substring(0, name.length() - 4))
                    .filter(name -> !Files.exists(GENERATED.resolve("models/item/" + name + ".json"))
                            && !Files.exists(ASSETS.resolve("models/item/" + name + ".json")))
                    .sorted().toList();
        }
        assertEquals(List.of(), missing, "item textures with no item model (add them to ModItemModelProvider and run runData)");
    }

    @Test
    void everyAssetFileHasAValidName() throws IOException {
        List<String> invalid;
        try (Stream<Path> files = Files.walk(ASSETS)) {
            invalid = files.filter(Files::isRegularFile)
                    .map(path -> ASSETS.relativize(path).toString().replace('\\', '/'))
                    .filter(name -> !VALID.matcher(name).matches())
                    .sorted().toList();
        }
        assertTrue(invalid.isEmpty(), "asset files the game ignores, their names not valid resource paths: " + invalid);
    }
}
