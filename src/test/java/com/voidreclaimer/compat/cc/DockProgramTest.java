package com.voidreclaimer.compat.cc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
 * The {@code dock} program we put in CC: Tweaked's ROM (i168) is Lua, which no Java compiler reads: a Helm function renamed, or an
 * end reason renamed, would leave it calling nothing, and only a player at a clamp would find out. This reads the program beside the
 * sources it talks to. The program's own paths are run against a mock Helm by hand (the PR's note); no Lua runs here.
 */
class DockProgramTest {
    private static final Path ROOT = root();
    private static final String ROM = "src/main/resources/data/computercraft/lua/rom/";
    private static final String PROGRAM = ROM + "programs/dock.lua";
    private static final String HELP = ROM + "help/dock.txt";
    private static final String HELM = "src/main/java/com/voidreclaimer/compat/cc/HelmPeripheral.java";
    private static final String BRIDGE = "src/main/java/com/voidreclaimer/compat/cc/CCEventBridge.java";
    private static final String ENDS = "src/main/java/com/voidreclaimer/api/event/HelmAutopilotEndedEvent.java";

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private static String read(String file) throws IOException {
        return Files.readString(ROOT.resolve(file));
    }

    private static Set<String> all(Pattern pattern, String text) {
        Set<String> found = new TreeSet<>();
        Matcher m = pattern.matcher(text);
        while (m.find()) {
            found.add(m.group(1));
        }
        return found;
    }

    @Test
    void theProgramAndItsHelpAreInTheRomPath() throws IOException {
        assertTrue(Files.isRegularFile(ROOT.resolve(PROGRAM)), "CC: Tweaked builds its ROM from data/computercraft/lua/rom: " + PROGRAM);
        assertTrue(read(HELP).startsWith("dock "), "the help page, which CC's help program shows for 'help dock', names the program first");
    }

    @Test
    void itFindsTheHelmByItsPeripheralType() throws IOException {
        assertTrue(read(PROGRAM).contains("peripheral.find(\"void_reclaimer:helm\")"), "the program finds the Helm by type");
        assertTrue(read(HELM).contains("return VoidReclaimer.id(\"helm\").toString();"), "the Helm's peripheral type is void_reclaimer:helm");
    }

    @Test
    void everyHelmFunctionItCallsIsOne() throws IOException {
        Set<String> called = all(Pattern.compile("\\bhelm\\.(\\w+)\\("), read(PROGRAM));
        Set<String> offered = all(Pattern.compile("@LuaFunction[^\\n]*\\n\\s*public final [\\w<>, ]+ (\\w+)\\("), read(HELM));
        assertTrue(called.size() >= 10, "the pattern still finds the program's calls: " + called);
        Set<String> missing = new TreeSet<>(called);
        missing.removeAll(offered);
        assertTrue(missing.isEmpty(), "dock.lua calls Helm functions that do not exist: " + missing + " (the Helm offers " + offered + ")");
    }

    @Test
    void itHearsTheAutopilotsEndByItsRealNameAndReasons() throws IOException {
        String program = read(PROGRAM);
        assertTrue(read(BRIDGE).contains("AUTOPILOT_DONE = \"vr_autopilot_done\""), "the bridge's event name");
        assertTrue(program.contains("event == \"vr_autopilot_done\" and a2 == \"approachDock\""), "the program waits for that event");

        Matcher table = Pattern.compile("local ends = \\{(.*?)\\n}", Pattern.DOTALL).matcher(program);
        assertTrue(table.find(), "the program's table of ends");
        Set<String> handled = all(Pattern.compile("\\n\\s*(\\w+) = \""), table.group(1));
        Set<String> reasons = all(Pattern.compile("public static final String \\w+ = \"(\\w+)\";"), read(ENDS));
        assertFalse(reasons.isEmpty(), "HelmAutopilotEndedEvent's reasons");
        Set<String> unknown = new TreeSet<>(handled);
        unknown.removeAll(reasons);
        assertTrue(unknown.isEmpty(), "dock.lua names end reasons the Helm never gives: " + unknown);
        Set<String> unhandled = new TreeSet<>(reasons);
        unhandled.removeAll(handled);
        assertEquals(Set.of(), unhandled, "an end reason dock.lua has no words for (it still ends, but says only the bare word)");
    }
}
