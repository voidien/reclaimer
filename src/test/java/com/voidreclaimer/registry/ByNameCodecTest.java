package com.voidreclaimer.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

/**
 * No data codec of ours reads one of our own registries with {@code byNameCodec()}: it reads a bare id as {@code minecraft:}, so
 * {@code "dust_collected"} names nothing, which is how the milestone criterion type broke (CLAUDE.md, "Extensibility", rule 9).
 * {@link ModCodecs#byName} reads a bare id as ours. A vanilla registry ({@code BuiltInRegistries.ITEM}) may keep {@code byNameCodec()}:
 * there a bare id is {@code minecraft:} by right. This reads the source, so a new use is caught wherever it is written.
 */
class ByNameCodecTest {
    private static final Pattern USE = Pattern.compile("([\\w.]*?)\\s*\\.\\s*byNameCodec\\s*\\(");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    /** The registries in {@code source} read with {@code byNameCodec()} that are not vanilla's, as written. */
    static List<String> offenders(String source) {
        List<String> found = new ArrayList<>();
        Matcher matcher = USE.matcher(source);
        while (matcher.find()) {
            String registry = matcher.group(1);
            if (!registry.startsWith("BuiltInRegistries.") && !registry.startsWith("net.minecraft.core.registries.BuiltInRegistries.")) {
                // Nothing before the dot is a cast or a call's result: not provably vanilla's, so it counts.
                found.add(registry.isEmpty() ? "(an expression)" : registry);
            }
        }
        return found;
    }

    @Test
    void aVanillaRegistryMayBeReadByName() {
        assertEquals(List.of(), offenders("BuiltInRegistries.ITEM.byNameCodec().fieldOf(\"item\")"));
        assertEquals(List.of(), offenders("net.minecraft.core.registries.BuiltInRegistries.BLOCK\n        .byNameCodec()"));
        assertEquals(List.of(), offenders("as with {@link Registry#byNameCodec()}"));
    }

    @Test
    void aRegistryOfOursReadByNameIsFound() {
        assertEquals(List.of("ModRegistries.MILESTONE_CRITERION_TYPE"),
                offenders("Codec<X> CODEC = ModRegistries.MILESTONE_CRITERION_TYPE.byNameCodec().dispatch(X::type, Y::codec);"));
        assertEquals(List.of("registry"), offenders("return registry.byNameCodec();"));
        assertEquals(List.of("(an expression)"), offenders("((Registry<Block>) BuiltInRegistries.BLOCK).byNameCodec()"));
    }

    @Test
    void noCodecOfOursReadsOurOwnRegistryWithByNameCodec() throws IOException {
        List<String> found = new ArrayList<>();
        Path main = root().resolve("src/main/java");
        try (Stream<Path> files = Files.walk(main)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                for (String registry : offenders(Files.readString(file))) {
                    found.add(main.relativize(file) + ": " + registry + ".byNameCodec()");
                }
            }
        }
        assertTrue(found.isEmpty(), "byNameCodec() reads a bare id as minecraft:; use ModCodecs.byName for our own registries: " + found);
    }
}
