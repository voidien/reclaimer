package com.voidreclaimer.gametest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The GameTest package ships in the mod's jar, so a class in it that subscribes itself to an event bus runs in every player's game.
 * {@code TestEventListeners} once did: it refused crates and shells at test heights and kept every probe and collision in a list. Only
 * {@code GameTestPack} subscribes itself, and each of its handlers checks for the GameTest server first.
 */
class TestHooksStayInTestsTest {
    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    @Test
    void onlyTheGameTestPackSubscribesItself() throws IOException {
        Path tests = root().resolve("src/main/java/com/voidreclaimer/gametest");
        Set<String> subscribers = new TreeSet<>();
        try (Stream<Path> files = Files.walk(tests)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                // The bare name, so a fully qualified annotation or an import is caught too.
                if (Files.readString(file).contains("EventBusSubscriber")) {
                    subscribers.add(tests.relativize(file).toString());
                }
            }
        }
        assertEquals(Set.of("GameTestPack.java"), subscribers, "classes in gametest/ that subscribe themselves to an event bus");
    }

    @Test
    void everyHandlerOfTheGameTestPackChecksForTheGameTestServer() throws IOException {
        String pack = Files.readString(root().resolve("src/main/java/com/voidreclaimer/gametest/GameTestPack.java"));
        List<String> handlers = List.of(pack.split("@SubscribeEvent")).subList(1, pack.split("@SubscribeEvent").length);
        for (String handler : handlers) {
            String body = handler.substring(handler.indexOf('{') + 1);
            assertEquals(true, body.strip().startsWith("if (GameTestHooks.isGametestServer())"),
                    "a GameTestPack handler that doesn't check for the GameTest server first: " + handler.strip().lines().findFirst().orElse(""));
        }
    }
}
