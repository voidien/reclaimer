package com.voidreclaimer.client.ponder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Every scene, structure and block entity is in {@code docs/ponder-catalog.md}. This reads the source, so a new one is caught however it is added. */
class PonderCatalogTest {
    private static final Path ROOT = root();

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    /** The names in {@code names} the catalog doesn't give as {@code `name`}. */
    private static Set<String> notListed(Set<String> names) throws IOException {
        String catalog = Files.readString(ROOT.resolve("docs/ponder-catalog.md"));
        Set<String> missing = new TreeSet<>(names);
        missing.removeIf(name -> catalog.contains("`" + name + "`"));
        return missing;
    }

    private static Set<String> found(String file, String pattern) throws IOException {
        Set<String> names = new TreeSet<>();
        Matcher matcher = Pattern.compile(pattern).matcher(Files.readString(ROOT.resolve(file)));
        while (matcher.find()) {
            names.add(matcher.group(1));
        }
        return names;
    }

    @Test
    void everyStructureIsListed() throws IOException {
        Set<String> names = new TreeSet<>();
        try (Stream<Path> files = Files.list(ROOT.resolve("src/main/resources/assets/void_reclaimer/ponder"))) {
            files.map(file -> file.getFileName().toString()).filter(name -> name.endsWith(".nbt"))
                    .forEach(name -> names.add(name.substring(0, name.length() - ".nbt".length())));
        }
        assertFalse(names.isEmpty(), "no structures found");
        assertEquals(Set.of(), notListed(names));
    }

    @Test
    void everySceneIsListed() throws IOException {
        Set<String> scenes = found("src/main/java/com/voidreclaimer/client/ponder/VoidReclaimerPonderPlugin.java", "addStoryBoard\\([^,]+,\\s*\"([a-z_0-9]+)\"");
        assertFalse(scenes.isEmpty(), "no scenes found");
        assertEquals(Set.of(), notListed(scenes));
    }

    @Test
    void everyBlockEntityIsListed() throws IOException {
        Set<String> blocks = found("src/main/java/com/voidreclaimer/registry/ModBlockEntities.java", "BLOCK_ENTITIES\\.register\\(\\s*\"([a-z_0-9]+)\"");
        assertFalse(blocks.isEmpty(), "no block entities found");
        assertEquals(Set.of(), notListed(blocks));
    }
}
