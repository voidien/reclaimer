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
 * A Lua function that reads a vessel runs on the server's thread ({@code mainThread = true}): Sable's lists of vessels are the server's own
 * and change while a computer's thread reads them. A function left off it runs on CC's thread, where a read can catch a list mid-change
 * (the Ore Prospector's {@code getFacing} did, row n1201a-g-cc-holo-facing). Read from the sources, as {@link CCPeripheralsListedTest} reads
 * the functions: a body that names {@code Ships.} or a {@code SubLevel} is a read of a vessel, unless it is in what the body hands to the
 * server's thread. A read through some other helper is not seen.
 */
class ShipReadsOnServerThreadTest {
    private static final Pattern FUNCTION = Pattern.compile("@LuaFunction([^\\n]*)\\n\\s*public[^(]*\\s(\\w+)\\s*\\(");
    private static final Pattern READS_A_VESSEL = Pattern.compile("\\bShips\\.|SubLevel\\b");
    private static final String HOP = "getServer().execute(";

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    /** The text between the first {@code open} at or after {@code from} and the one that closes it, comments, strings and chars skipped. */
    private static String enclosed(String source, int from, char open, char close) {
        int start = source.indexOf(open, from);
        int depth = 0;
        for (int i = start; i < source.length(); i++) {
            char c = source.charAt(i);
            if (source.startsWith("//", i)) {
                i = source.indexOf('\n', i);
            } else if (source.startsWith("/*", i)) {
                i = source.indexOf("*/", i + 2) + 1;
            } else if (source.startsWith("\"\"\"", i)) {
                i = source.indexOf("\"\"\"", i + 3) + 2;
            } else if (c == '"' || c == '\'') {
                for (i++; i < source.length() && source.charAt(i) != c; i++) {
                    if (source.charAt(i) == '\\') {
                        i++;
                    }
                }
            } else if (c == open) {
                depth++;
            } else if (c == close && --depth == 0) {
                return source.substring(start, i + 1);
            }
        }
        throw new IllegalStateException("no closing " + close + " after " + from);
    }

    /**
     * The function's body with what it hands to the server's thread left out ({@code getServer().execute(...)}): that part runs on the
     * server's thread whatever the function's own thread is (the Helm's {@code listen} reads its clamp's vessel so).
     */
    private static String ownThreadPart(String source, int from) {
        String body = enclosed(source, from, '{', '}');
        for (int hop = body.indexOf(HOP); hop >= 0; hop = body.indexOf(HOP)) {
            int args = hop + HOP.length() - 1;
            body = body.substring(0, hop) + body.substring(args + enclosed(body, args, '(', ')').length());
        }
        return body;
    }

    @Test
    void everyLuaFunctionThatReadsAVesselRunsOnTheServersThread() throws IOException {
        Set<String> offThread = new TreeSet<>();
        int reads = 0;
        try (Stream<Path> files = Files.walk(root().resolve("src/main/java/com/voidreclaimer/compat/cc"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                String source = Files.readString(file);
                Matcher function = FUNCTION.matcher(source);
                while (function.find()) {
                    if (!READS_A_VESSEL.matcher(ownThreadPart(source, function.end())).find()) {
                        continue;
                    }
                    reads++;
                    if (!function.group(1).contains("mainThread = true")) {
                        offThread.add(file.getFileName().toString().replace(".java", "") + "." + function.group(2));
                    }
                }
            }
        }
        assertTrue(reads >= 5, "the scan found only " + reads + " functions that read a vessel, so it has stopped working");
        assertEquals(Set.of(), offThread, "Lua functions that read a vessel off the server's thread");
    }
}
