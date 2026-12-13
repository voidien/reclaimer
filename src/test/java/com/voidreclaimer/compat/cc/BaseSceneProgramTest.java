package com.voidreclaimer.compat.cc;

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
 * {@code scene base}'s {@code patrol} and {@code dockmaster} programs ({@link BaseSceneComputer}) is Lua in a Java string, which no compiler reads: a Helm or
 * clamp function renamed would leave it calling nothing. Every function it calls on either is one the peripheral offers.
 */
class BaseSceneProgramTest {
    private static final Pattern OFFERED = Pattern.compile("@LuaFunction[^\\n]*\\n\\s*public final [\\w<>, ]+ (\\w+)\\(");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private static Set<String> all(Pattern pattern, String text) {
        Set<String> found = new TreeSet<>();
        Matcher m = pattern.matcher(text);
        while (m.find()) {
            found.add(m.group(1));
        }
        return found;
    }

    private static void callsOnly(String variable, String peripheral, int least) throws IOException {
        Set<String> called = all(Pattern.compile("\\b" + variable + "\\.(\\w+)\\("), BaseSceneComputer.PATROL + BaseSceneComputer.DOCKMASTER);
        Set<String> offered = all(OFFERED, Files.readString(root().resolve("src/main/java/com/voidreclaimer/compat/cc/" + peripheral + ".java")));
        assertTrue(called.size() >= least, "the pattern still finds the program's calls on " + variable + ": " + called);
        Set<String> missing = new TreeSet<>(called);
        missing.removeAll(offered);
        assertTrue(missing.isEmpty(), "patrol calls " + peripheral + " functions that do not exist: " + missing);
    }

    @Test
    void everyHelmFunctionPatrolCallsIsOne() throws IOException {
        callsOnly("helm", "HelmPeripheral", 6);
    }

    @Test
    void everyClampFunctionPatrolCallsIsOne() throws IOException {
        callsOnly("clamp", "DockingClampPeripheral", 1);
    }

    @Test
    void itFindsBothByTheirPeripheralTypes() {
        assertTrue(BaseSceneComputer.PATROL.contains("peripheral.find(\"void_reclaimer:helm\")"), "finds the Helm by type");
        assertTrue(BaseSceneComputer.DOCKMASTER.contains("peripheral.find(\"void_reclaimer:docking_clamp\")"), "the dockmaster finds the clamp by type");
        assertTrue(BaseSceneComputer.PATROL.contains("rednet.lookup(\"base_dock\", \"dockmaster\")")
                && BaseSceneComputer.DOCKMASTER.contains("rednet.host(\"base_dock\", \"dockmaster\")"), "patrol looks up the host the dockmaster names");
    }

    @Test
    void startupFliesOnAfterTheNoteAndPatrolLeavesIt() {
        assertTrue(BaseSceneComputer.STARTUP.contains("fs.exists(\"" + BaseSceneComputer.NOTE + "\")"), "startup reads the note");
        assertTrue(BaseSceneComputer.PATROL.contains("fs.open(\"" + BaseSceneComputer.NOTE + "\", \"w\")"), "patrol leaves the note");
        assertTrue(BaseSceneComputer.STARTUP.contains("shell.run(\"" + BaseSceneComputer.PROGRAM_NAME + "\", \"fly\")"), "startup runs patrol");
    }
}
