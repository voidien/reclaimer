package com.voidreclaimer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * No new {@code @Redirect} in our mixins unless the list below names it. Two mods that redirect the same call clash, and the game stops at
 * start; an {@code @WrapOperation} (MixinExtras, which NeoForge ships) or an inject chains with the others instead. Each redirect kept here
 * says why in one line, and a listed one that is gone fails too, so the list only shrinks. Reads the sources, so it needs no game.
 */
class NoNewRedirectsTest {
    private static final Path ROOT = root();
    private static final Path SOURCES = ROOT.resolve("src/main/java");

    /** {@code Class#handler} of each redirect kept, with why. */
    private static final Map<String, String> ALLOWED = Map.ofEntries(
            Map.entry("GameTestStopMixin#void_reclaimer$boundedChunkWork", "GameTest server only: bounds the stop's chunk work"),
            Map.entry("GameTestStopMixin#void_reclaimer$boundedTick", "GameTest server only: bounds the stop's chunk ticks"),
            Map.entry("GameTestHoldersMixin#void_reclaimer$loadWithoutComputerCraft", "test runs only: NeoForge's GameTest scan, which no addon patches"),
            Map.entry("GameTestHoldersMixin#void_reclaimer$withoutComputerCraft", "test runs only: NeoForge's GameTest scan, which no addon patches"),
            Map.entry("GameTestServerMixin#void_reclaimer$bakeWithDatapackDimensions", "GameTest server only: bakes datapack dimensions"),
            Map.entry("GameTestWarmMixin#void_reclaimer$stayUp", "warm GameTest server only (-PgametestWarm): keeps it up between runs"),
            Map.entry("StormInSpaceMixin#void_reclaimer$noStormInSpace", "the Create addon's storm client tick; nothing else patches that call yet"),
            Map.entry("StormSoundInSpaceMixin#void_reclaimer$noWindSoundInSpace", "the Create addon's wind sound; nothing else patches that call yet"));

    private static final Pattern REDIRECT = Pattern.compile("@(?:[\\w.]+\\.)?Redirect\\b");
    /** The handler a redirect annotates: the first method name after it, past the annotation's own parentheses. */
    private static final Pattern HANDLER = Pattern.compile("\\)\\s*(?:@\\w+\\s*)*(?:(?:private|public|protected|static|final)\\s+)*[\\w<>?,.\\[\\] ]+?\\s+([\\w$]+)\\s*\\(");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    @Test
    void everyRedirectIsOnTheList() throws IOException {
        Set<String> found = new TreeSet<>();
        List<Path> files;
        try (Stream<Path> walk = Files.walk(SOURCES)) {
            files = walk.filter(path -> path.toString().endsWith(".java")).sorted().toList();
        }
        for (Path file : files) {
            String source = Files.readString(file);
            String name = file.getFileName().toString().replace(".java", "");
            Matcher redirect = REDIRECT.matcher(source);
            while (redirect.find()) {
                Matcher handler = HANDLER.matcher(source);
                found.add(name + "#" + (handler.find(redirect.end()) ? handler.group(1) : "?" + redirect.start()));
            }
        }
        Set<String> added = new TreeSet<>(found);
        added.removeAll(ALLOWED.keySet());
        Set<String> gone = new TreeSet<>(ALLOWED.keySet());
        gone.removeAll(found);
        assertEquals(Set.of(), added, "a new @Redirect clashes with any other mod's on the same call: use @WrapOperation, or list it here with why");
        assertEquals(Set.of(), gone, "listed redirects that are gone: take them off the list");
    }
}
