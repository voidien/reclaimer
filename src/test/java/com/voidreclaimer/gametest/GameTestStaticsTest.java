package com.voidreclaimer.gametest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The warm GameTest server (docs/testing.md) runs test after test in one JVM, so a static a test leaves set is still set for the next run
 * (known issue "The warm GameTest server does not reset statics ..."). A class with such a field registers a reset that runs as each
 * warm run begins ({@code WarmRuns.onBegin}), or the field is listed here. This reads the source: a field of a class under
 * {@code gametest/} that is {@code static} and not {@code final}, in a class that never calls {@code WarmRuns.onBegin}, must be in
 * {@link #KNOWN}. A net, not a proof: it sees a field of the top-level class only (not of a nested one), and a {@code static final}
 * collection (about fifty, in {@code TestEventListeners} and {@code GameTestPack}, keyed by position or id) is not a field that can be set to
 * another value, so it is left to the tests that fill it.
 */
class GameTestStaticsTest {
    /**
     * The fields that stood when this test was written (2026-11-23), in classes with no {@code WarmRuns.onBegin}: each is set by a test and
     * put back by it. Each was looked at for a test that fails half way and leaves it set (2026-11-23, {@code warm-statics-looked-at}):
     * a config value read at the first setup is put back by an {@code @AfterBatch} hook, which runs after the batch, pass or fail; the
     * rest are put back in a {@code finally} or by a batch hook, or only fill a log line, or are {@code WarmRuns}' own. A field that is
     * reset in a {@code WarmRuns.onBegin} leaves this list; a new one is reset there and does not join it.
     */
    private static final Set<String> KNOWN = Set.of(
            "AssemblyRigGameTests.lastSeen",
            "GravityGameTests.farPlayer",
            "ShipCrashGameTests.mostBefore",
            "ShipCrashGameTests.pastBefore",
            "ShipCrashGameTests.safeBefore",
            "ShipCrashGameTests.breaksBefore",
            "ShipKeeperGameTests.precisionBefore",
            "ShipSpeedLimitGameTests.limitBefore",
            "ShipSpeedLimitGameTests.breaksBefore",
            "ShipSpeedLimitGameTests.benchLimitBefore",
            "ShipSpeedLimitGameTests.benchSweepBefore",
            "TestEventListeners.fieldAnswer",
            "TestEventListeners.noFractures",
            "TestEventListeners.SPIRE_COST_AT",
            "TestEventListeners.SPIRE_COST_MODE",
            "WarmRuns.run",
            "WarmRuns.listening");

    private static final Pattern COMMENT = Pattern.compile("(?s)/\\*.*?\\*/|//[^\\n]*");
    /** A field of the top-level class: four spaces in, modifiers, a type, a name, then {@code =} or {@code ;}. */
    private static final Pattern FIELD = Pattern.compile(
            "(?m)^    ((?:(?:public|private|protected|static|final|volatile|transient)\\s+)+)[\\w<>\\[\\].,? ]+?\\s+(\\w+)\\s*[=;]");
    private static final Pattern RESETS = Pattern.compile("\\bWarmRuns\\.onBegin\\s*\\(");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    /** The names of a class's {@code static} fields that are not {@code final}, or none if the class registers a warm reset. */
    static List<String> loose(String source) {
        String code = COMMENT.matcher(source).replaceAll("");
        List<String> names = new ArrayList<>();
        if (RESETS.matcher(code).find()) {
            return names;
        }
        Matcher field = FIELD.matcher(code);
        while (field.find()) {
            List<String> modifiers = List.of(field.group(1).trim().split("\\s+"));
            if (modifiers.contains("static") && !modifiers.contains("final")) {
                names.add(field.group(2));
            }
        }
        return names;
    }

    @Test
    void aNonFinalStaticOfATestClassIsResetAsAWarmRunBeginsOrListed() throws IOException {
        Set<String> found = new TreeSet<>();
        int classes = 0;
        try (Stream<Path> files = Files.list(root().resolve("src/main/java/com/voidreclaimer/gametest"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).sorted().toList()) {
                classes++;
                String name = file.getFileName().toString().replace(".java", "");
                loose(Files.readString(file)).forEach(field -> found.add(name + "." + field));
            }
        }
        assertTrue(classes > 100 && found.size() > 10, "the scan found " + found.size() + " fields in " + classes + " classes, so it has stopped working");
        Set<String> unlisted = new TreeSet<>(found);
        unlisted.removeAll(KNOWN);
        assertEquals(Set.of(), unlisted, "a static a GameTest sets is still set in the next run of a warm server: reset it in a WarmRuns.onBegin of its class"
                + " (see AeronauticsGameTests), or make it final");
        Set<String> gone = new TreeSet<>(KNOWN);
        gone.removeAll(found);
        assertEquals(Set.of(), gone, "listed here, but no longer a non-final static of a class with no WarmRuns.onBegin: take it off the list");
    }

    private static final String FIXTURE = """
            package com.voidreclaimer.gametest;

            // private static int inAComment;
            /** static int inADoc; */
            final class Fixture {
                private static final java.util.List<String> LOG = new java.util.ArrayList<>();
                private static volatile Double before;
                static boolean flag = false;
                public static net.minecraft.core.BlockPos at;
                private int perTest;
                private static int count() { return 0; }
                static final class Nested {
                    private static int deeper;
                }
                private static final int FIXED = 3;
            }
            """;

    @Test
    void theScanFindsAStaticThatIsNotFinalAndNothingElse() {
        assertEquals(List.of("before", "flag", "at"), loose(FIXTURE));
    }

    @Test
    void aClassThatRegistersAWarmResetIsLeftAlone() {
        assertEquals(List.of(), loose(FIXTURE.replace("private int perTest;", "static { WarmRuns.onBegin(() -> before = null); }")));
        assertEquals(List.of("before", "flag", "at"), loose(FIXTURE.replace("private int perTest;", "// WarmRuns.onBegin(reset)")));
    }
}
