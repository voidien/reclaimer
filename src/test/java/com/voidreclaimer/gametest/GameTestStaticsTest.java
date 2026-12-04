package com.voidreclaimer.gametest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The warm GameTest server (docs/testing.md) runs test after test in one JVM, so a static a test leaves set is still set for the next run
 * (known issue "The warm GameTest server does not reset statics ..."). A class with such a field registers a reset that runs as each
 * warm run begins ({@code WarmRuns.onBegin}), or the field is listed here. This reads the source: a field of a class under
 * {@code gametest/} that is {@code static} and not {@code final}, in a class that never calls {@code WarmRuns.onBegin}, must be in
 * {@link #KNOWN}. A net, not a proof: a nested class's field is found by its indent and listed under the file's class
 * (since 2026-11-27; none stands today), and a {@code static final}
 * collection (68 on 2026-11-27, in {@code TestEventListeners} and {@code GameTestPack}, keyed by position or id) is not a field that can be set to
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
    /**
     * A field of the top-level class or of a nested one: four spaces in or a multiple of it, modifiers, a type, a name, then {@code =}
     * or {@code ;}. A local of a method is never {@code static}, so the deeper indents add no false find.
     */
    private static final Pattern FIELD = Pattern.compile(
            "(?m)^(?:    )+((?:(?:public|private|protected|static|final|volatile|transient)\\s+)+)[\\w<>\\[\\].,? ]+?\\s+(\\w+)\\s*[=;]");
    private static final Pattern RESETS = Pattern.compile("\\bWarmRuns\\.onBegin\\s*\\(");

    /** At least this many classes under {@code gametest/} and its area folders (363 on 2026-12-04; the smallest area, cc, holds 17), so a folder the scan misses fails. */
    private static final int FLOOR_CLASSES = 355;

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

    /** Every loose static of the sources given as (class name, text), as {@code Class.field}. */
    static Set<String> looseIn(Map<String, String> sources) {
        Set<String> found = new TreeSet<>();
        sources.forEach((name, source) -> loose(source).forEach(field -> found.add(name + "." + field)));
        return found;
    }

    @Test
    void aNonFinalStaticOfATestClassIsResetAsAWarmRunBeginsOrListed() throws IOException {
        Map<String, String> sources = GameTestSources.read(GameTestSources.folder());
        int classes = sources.size();
        Set<String> found = looseIn(sources);
        assertTrue(classes >= FLOOR_CLASSES && found.size() > 10, "the scan found " + found.size() + " fields in " + classes + " classes, so it has stopped working");
        Set<String> unlisted = new TreeSet<>(found);
        unlisted.removeAll(KNOWN);
        assertEquals(Set.of(), unlisted, "a static a GameTest sets is still set in the next run of a warm server: reset it in a WarmRuns.onBegin of its class"
                + " (see AeronauticsGameTests), or make it final");
        Set<String> gone = new TreeSet<>(KNOWN);
        gone.removeAll(found);
        assertEquals(Set.of(), gone, "listed here, but no longer a non-final static of a class with no WarmRuns.onBegin: take it off the list");
    }

    private static final Pattern MARKED = Pattern.compile("(?m)^    (?=@(?:net\\.minecraft\\.gametest\\.framework\\.)?(?:GameTest|AfterBatch|BeforeBatch)\\b)");
    private static final Pattern MARK = Pattern.compile("^@(?:net\\.minecraft\\.gametest\\.framework\\.)?(\\w+)(?:\\(([^)]*)\\))?");
    private static final Pattern BATCH = Pattern.compile("batch\\s*=\\s*(\"[^\"]+\"|\\w+)");
    private static final Pattern SETS = Pattern.compile("\\bsweepSetup\\s*\\(|\\bShipCrashGameTests\\.setup\\s*\\(");
    private static final Pattern OWN_SETUP = Pattern.compile("(?<![.\\w])setup\\s*\\(\\)");

    /** A batch as an annotation names it: the text in quotes, or a {@code String} constant of the same class. */
    private static String batch(String arguments, String code) {
        Matcher batch = BATCH.matcher(arguments);
        if (!batch.find()) {
            return null;
        }
        String named = batch.group(1);
        if (named.startsWith("\"")) {
            return named.substring(1, named.length() - 1);
        }
        Matcher constant = Pattern.compile("String\\s+" + named + "\\s*=\\s*\"([^\"]+)\"").matcher(code);
        return constant.find() ? constant.group(1) : named;
    }

    /**
     * The batches of one class whose tests call the sweep's or the crash tests' setup (into {@code setting}, as {@code Class: batch}),
     * and every batch the class has an {@code @AfterBatch} hook for (into {@code hooked}). A test is read from its annotation to the
     * next one, so a helper under a test counts as that test's. A net, not a proof: a hook is taken to put the settings back.
     */
    static void settingBatches(String name, String source, Set<String> setting, Set<String> hooked) {
        String code = COMMENT.matcher(source).replaceAll("");
        String[] parts = MARKED.split(code);
        for (int i = 1; i < parts.length; i++) {
            Matcher mark = MARK.matcher(parts[i]);
            if (!mark.find()) {
                continue;
            }
            String batch = batch(mark.group(2) == null ? "" : mark.group(2), code);
            if (mark.group(1).equals("AfterBatch")) {
                hooked.add(batch);
            } else if (mark.group(1).equals("GameTest")
                    && (SETS.matcher(parts[i]).find() || name.equals("ShipCrashGameTests") && OWN_SETUP.matcher(parts[i]).find())) {
                setting.add(name + ": " + (batch == null ? "no batch of its own" : batch));
            }
        }
    }

    /**
     * {@code ShipSpeedLimitGameTests.sweepSetup} and {@code ShipCrashGameTests.setup} change config values for the tests of a batch;
     * only an {@code @AfterBatch} hook puts them back when a test fails half way (a restore at the test's end is skipped by a failure).
     * {@code AsteroidTugBench} had none until 2026-11-27.
     */
    @Test
    void everyBatchThatSetsTheSweepsConfigHasAHookAfterIt() throws IOException {
        Set<String> setting = new TreeSet<>();
        Set<String> hooked = new TreeSet<>();
        GameTestSources.read(GameTestSources.folder()).forEach((name, source) -> settingBatches(name, source, setting, hooked));
        assertTrue(setting.size() > 20 && setting.contains("AsteroidTugBench: bench_tug"), "the scan found " + setting + ", so it has stopped working");
        Set<String> bare = new TreeSet<>();
        for (String entry : setting) {
            if (!hooked.contains(entry.substring(entry.indexOf(": ") + 2))) {
                bare.add(entry);
            }
        }
        assertEquals(Set.of(), bare, "a test that sets the sweep's or the crash tests' config and fails leaves it set for the rest of the run:"
                + " give its batch an @AfterBatch hook that calls sweepRestore (or afterCrashes)");
    }

    private static final String SETTING_FIXTURE = """
            final class Fixture {
                private static final String BATCH = "named";
                @GameTest(template = "empty", batch = "plain")
                public static void plain(GameTestHelper helper) { helper.succeed(); }
                @GameTest(template = "empty", batch = "sets")
                public static void sets(GameTestHelper helper) { ShipSpeedLimitGameTests.sweepSetup(); }
                @GameTest(template = "empty", batch = BATCH)
                public static void crash(GameTestHelper helper) { ShipCrashGameTests.setup(); }
                @GameTest(template = "empty")
                public static void none(GameTestHelper helper) { ShipSpeedLimitGameTests.sweepSetup(); }
                // @GameTest(batch = "commented") sweepSetup();
                @AfterBatch(batch = BATCH)
                public static void after(ServerLevel level) { ShipSpeedLimitGameTests.sweepRestore(); }
            }
            """;

    @Test
    void theScanFindsTheBatchesThatSetAndTheOnesWithAHook() {
        Set<String> setting = new TreeSet<>();
        Set<String> hooked = new TreeSet<>();
        settingBatches("Fixture", SETTING_FIXTURE, setting, hooked);
        assertEquals(Set.of("Fixture: sets", "Fixture: named", "Fixture: no batch of its own"), setting);
        assertEquals(Set.of("named"), hooked);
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
                private static int count() { final int local = 1; return local; }
                static final class Nested {
                    private static int deeper;
                    private static final int NESTED_FIXED = 4;
                    static final class Inner {
                        static String deepest = "";
                    }
                }
                private static final int FIXED = 3;
            }
            """;

    @Test
    void theScanFindsAStaticThatIsNotFinalAndNothingElse() {
        assertEquals(List.of("before", "flag", "at", "deeper", "deepest"), loose(FIXTURE));
    }

    @Test
    void aClassThatRegistersAWarmResetIsLeftAlone() {
        assertEquals(List.of(), loose(FIXTURE.replace("private int perTest;", "static { WarmRuns.onBegin(() -> before = null); }")));
        assertEquals(List.of("before", "flag", "at", "deeper", "deepest"), loose(FIXTURE.replace("private int perTest;", "// WarmRuns.onBegin(reset)")));
    }

    @Test
    void aClassInAnAreaFolderIsReadLikeOneAtTheRoot(@TempDir Path dir) throws IOException {
        // Since gametest-walk-recursive (2026-12-04) the classes may sit in area folders (gametest/cc/, gametest/ships/): each is read.
        Files.writeString(dir.resolve("RootGameTests.java"), "final class RootGameTests {\n    static int rootCount;\n}\n");
        Files.createDirectories(dir.resolve("ships/held"));
        Files.writeString(dir.resolve("ships/held/ShipCrashGameTests.java"), """
                final class ShipCrashGameTests {
                    private static double mostBefore;
                    @GameTest(template = "empty", batch = "crash")
                    public static void crashes(GameTestHelper helper) { setup(); }
                }
                """);
        Files.createDirectories(dir.resolve("cc"));
        Files.writeString(dir.resolve("cc/CCCrashGameTests.java"), """
                final class CCCrashGameTests {
                    @GameTest(template = "empty", batch = "cc_crash")
                    public static void crashes(GameTestHelper helper) { ShipCrashGameTests.setup(); }
                }
                """);
        Map<String, String> sources = GameTestSources.read(dir);
        assertEquals(Set.of("RootGameTests.rootCount", "ShipCrashGameTests.mostBefore"), looseIn(sources));
        Set<String> setting = new TreeSet<>();
        Set<String> hooked = new TreeSet<>();
        sources.forEach((name, source) -> settingBatches(name, source, setting, hooked));
        assertEquals(Set.of("CCCrashGameTests: cc_crash", "ShipCrashGameTests: crash"), setting, "SETS and OWN_SETUP read a nested file too");
    }
}
