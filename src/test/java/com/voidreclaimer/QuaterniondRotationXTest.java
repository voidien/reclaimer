package com.voidreclaimer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.joml.Quaterniond;
import org.junit.jupiter.api.Test;

/**
 * In JOML 1.10.5 (Minecraft's), {@code Quaterniond.rotationX} sets z where it should set w: a half turn about a tilted
 * axis, not a turn about X. {@code rotateX}, {@code rotationY}, {@code rotationZ} and {@code Quaternionf.rotationX} are
 * right. Two box tests used it for a box "tilted 45°" and checked a different box from the one they described.
 */
class QuaterniondRotationXTest {
    private static final Pattern USE = Pattern.compile("new Quaterniond\\([^)]*\\)\\s*\\.rotationX\\(");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    @Test
    void thisJomlStillHasIt() {
        Quaterniond wrong = new Quaterniond().rotationX(Math.toRadians(-45));
        // When this fails, Minecraft's JOML is fixed and this whole test can go.
        assertEquals(0.0, wrong.w, 1e-9, "Quaterniond.rotationX is right now: delete this test");
    }

    @Test
    void nothingUsesIt() throws IOException {
        List<String> users;
        try (Stream<Path> files = Stream.concat(Files.walk(root().resolve("src/main/java")), Files.walk(root().resolve("src/test/java")))) {
            users = files.filter(path -> path.toString().endsWith(".java"))
                    .filter(path -> !path.endsWith("QuaterniondRotationXTest.java"))
                    .filter(path -> {
                        try {
                            String text = Files.readString(path);
                            return USE.matcher(text).find();
                        } catch (IOException e) {
                            throw new RuntimeException(e);
                        }
                    })
                    .map(Path::toString)
                    .toList();
        }
        assertTrue(users.isEmpty(), "use rotateX on a new Quaterniond instead of rotationX: " + users);
    }
}
