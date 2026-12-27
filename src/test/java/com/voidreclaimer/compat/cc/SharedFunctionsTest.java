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
import org.junit.jupiter.api.Test;

/**
 * The functions in {@code compat/functions} are for every computer mod, so they load and run with CC: Tweaked away: they name nothing of
 * CC's but the {@code @LuaFunction} mark (a mark whose class is missing is left out by Java, and nothing breaks), and nothing in
 * {@code compat/cc}. With the marks gone, a function is known by its shape alone: public, and the block entity first.
 */
class SharedFunctionsTest {
    private static final Pattern NAMES_CC = Pattern.compile("dan200\\.(?!computercraft\\.api\\.lua\\.LuaFunction;)[\\w.]+|com\\.voidreclaimer\\.compat\\.cc\\.\\w+");
    private static final Pattern PUBLIC = Pattern.compile("(?m)(@LuaFunction[^\\n]*\\n(?:\\s*@\\w+\\s*\\n)*)?^    public (?!static |class |record )([^(=]*?)(\\w+)\\(([^)]*)\\)");
    /** A block entity of ours, or an interface only block entities have. */
    private static final Pattern FIRST = Pattern.compile("(?:final )?(?:[\\w.]*(?:BlockEntity|Entity)|NamedBlock|RailgunEnd)\\b.*", Pattern.DOTALL);

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    @Test
    void sharedFunctionsNeedNoComputerMod() throws IOException {
        Path root = root();
        Set<String> wrong = new TreeSet<>();
        int functions = 0;
        for (Path file : LuaFunctionSources.all(root)) {
            if (!file.startsWith(root.resolve(LuaFunctionSources.FUNCTIONS))) {
                continue;
            }
            String name = file.getFileName().toString().replace(".java", "");
            String source = Files.readString(file);
            Matcher cc = NAMES_CC.matcher(source);
            while (cc.find()) {
                wrong.add(name + " names " + cc.group());
            }
            if (!name.endsWith("Functions")) {
                continue;
            }
            Matcher method = PUBLIC.matcher(source);
            while (method.find()) {
                functions++;
                if (method.group(1) == null) {
                    wrong.add(name + "." + method.group(3) + " is public with no @LuaFunction: a script would find it only without CC");
                }
                if (!method.group(2).startsWith("final ")) {
                    wrong.add(name + "." + method.group(3) + " is not final");
                }
                if (!FIRST.matcher(method.group(4)).matches()) {
                    wrong.add(name + "." + method.group(3) + " does not take its block entity first");
                }
            }
        }
        assertTrue(functions >= 130, "the scan found only " + functions + " shared functions, so it has stopped working");
        assertEquals(Set.of(), wrong, "in compat/functions");
    }
}
