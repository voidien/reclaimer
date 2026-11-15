package com.voidreclaimer.compat.cc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Every function a computer can call on one of our peripherals is in {@code docs/CC_PERIPHERALS.md}, where script writers look: a
 * {@code @LuaFunction} the page does not name is one nobody can find. Read from the sources, as {@code DebugCommandsListedTest} reads
 * the debug commands.
 */
class CCPeripheralsListedTest {
    private static final Pattern FUNCTION = Pattern.compile("@LuaFunction[^\\n]*\\n\\s*public[^(]*\\s(\\w+)\\s*\\(");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    @Test
    void everyLuaFunctionIsOnTheScriptWritersPage() throws IOException {
        Path root = root();
        String page = Files.readString(root.resolve("docs/CC_PERIPHERALS.md"));
        Set<String> missing = new TreeSet<>();
        int found = 0;
        try (Stream<Path> files = Files.walk(root.resolve("src/main/java/com/voidreclaimer/compat/cc"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                Matcher function = FUNCTION.matcher(Files.readString(file));
                while (function.find()) {
                    found++;
                    String name = function.group(1);
                    if (!Pattern.compile("\\b" + name + "\\(").matcher(page).find()) {
                        missing.add(file.getFileName().toString().replace(".java", "") + "." + name);
                    }
                }
            }
        }
        assertTrue(found >= 300, "the scan found only " + found + " functions, so it has stopped working");
        assertEquals(Set.of(), missing, "functions a computer can call that docs/CC_PERIPHERALS.md does not name");
    }
}
