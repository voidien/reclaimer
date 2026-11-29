package com.voidreclaimer.gametest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * A GameTest that sets a config value has a batch of its own (the T14's idea, the owner's yes of 2026-11-12). The tests of a batch run side by side, and
 * most of the suite is in the one default batch, so a test that changes a value for its run changes it for every test running beside it: a failure that
 * comes and goes with what happens to share the batch. A test in a batch of its own can set what it likes. This reads the source: a {@code @GameTest}
 * method that calls {@code Config.X.set(...)}, or calls a helper of its class that does, must name a {@code batch}. A restart test (a name ending
 * {@code BeforeRestart} or {@code AfterRestart}) runs alone on a world of its own and a bench (a name ending {@code Bench}) runs only when a term names it
 * ({@code GameTestFilter}), so neither needs one. Tests that set the same values may share a batch, but only
 * when none puts a value back while another still needs it: each starts once its own chunks are ready, so one that tidies up at its tick 200
 * can end before another's tick 200 in some orders (HelperCollectGameTests, the full CI on 81b903ee8). A net, not a proof: config set through another class's
 * helper, or through a name, is not seen.
 */
class GameTestConfigBatchTest {
    private static final Pattern METHOD = Pattern.compile("(?m)^    (?:(?:public|private|protected|static|final)\\s+)+[\\w<>\\[\\].,? ]+?\\s+(\\w+)\\s*\\(");
    private static final Pattern TEST = Pattern.compile("@GameTest\\s*\\(([^)]*)\\)([^{};]*)$");
    private static final Pattern BATCH = Pattern.compile("\\bbatch\\s*=");
    private static final Pattern SETS = Pattern.compile("\\bConfig\\.[A-Z_0-9]+\\.set\\(");
    private static final Pattern COMMENT = Pattern.compile("(?s)/\\*.*?\\*/|//[^\\n]*");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    /** What one class's source gave: the GameTests that set config with no batch of their own, and how many that did set config at all. */
    record Scan(List<String> unbatched, int setting) {}

    static Scan scan(String source) {
        String code = COMMENT.matcher(source).replaceAll("");
        List<Integer> starts = new ArrayList<>();
        List<String> names = new ArrayList<>();
        List<Boolean> tests = new ArrayList<>();
        List<Boolean> batched = new ArrayList<>();
        Matcher method = METHOD.matcher(code);
        int before = 0;
        while (method.find()) {
            Matcher test = TEST.matcher(code.substring(before, method.start()));
            boolean isTest = test.find();
            starts.add(method.start());
            names.add(method.group(1));
            tests.add(isTest);
            batched.add(isTest && BATCH.matcher(test.group(1)).find());
            before = method.end();
        }
        List<String> bodies = new ArrayList<>();
        Set<String> helpers = new HashSet<>();
        for (int i = 0; i < starts.size(); i++) {
            String body = code.substring(starts.get(i), i + 1 < starts.size() ? starts.get(i + 1) : code.length());
            bodies.add(body);
            if (!tests.get(i) && SETS.matcher(body).find()) {
                helpers.add(names.get(i));
            }
        }
        List<String> unbatched = new ArrayList<>();
        int setting = 0;
        for (int i = 0; i < starts.size(); i++) {
            if (!tests.get(i) || names.get(i).endsWith("BeforeRestart") || names.get(i).endsWith("AfterRestart") || names.get(i).endsWith("Bench")) {
                continue;
            }
            String body = bodies.get(i);
            boolean sets = SETS.matcher(body).find() || helpers.stream().anyMatch(helper -> Pattern.compile("\\b" + helper + "\\s*\\(").matcher(body).find());
            if (sets) {
                setting++;
                if (!batched.get(i)) {
                    unbatched.add(names.get(i));
                }
            }
        }
        return new Scan(unbatched, setting);
    }

    @Test
    void everyGameTestThatSetsConfigHasABatchOfItsOwn() throws IOException {
        List<String> offenders = new ArrayList<>();
        int setting = 0;
        try (Stream<Path> files = Files.list(root().resolve("src/main/java/com/voidreclaimer/gametest"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).sorted().toList()) {
                Scan scan = scan(Files.readString(file));
                setting += scan.setting();
                scan.unbatched().forEach(test -> offenders.add(file.getFileName().toString().replace(".java", "") + "." + test));
            }
        }
        assertTrue(setting > 40, "the scan found only " + setting + " tests that set config, so it has stopped working");
        assertEquals(List.of(), offenders, "GameTests that set config and share the default batch with the rest of the suite: give each a batch = \"...\" of its own");
    }

    private static final String FIXTURE = """
            final class Fixture {
                @GameTest(template = "empty")
                public static void plain(GameTestHelper helper) {
                    helper.succeed();
                }

                @GameTest(template = "empty", timeoutTicks = 100)
                public static void setsIt(GameTestHelper helper) {
                    Config.HELPER_TANK.set(1.0);
                }

                @GameTest(template = "empty", batch = "own")
                public static void setsItInItsOwnBatch(GameTestHelper helper) {
                    Config.HELPER_TANK.set(1.0);
                }

                @GameTest(template = "empty")
                public static void setsItBeforeRestart(GameTestHelper helper) {
                    Config.HELPER_TANK.set(1.0);
                }

                @GameTest(template = "empty")
                public static void measuresWithItBench(GameTestHelper helper) {
                    Config.HELPER_TANK.set(1.0);
                }

                private static void setUp() {
                    com.voidreclaimer.Config.HELPER_RATE.set(2.0);
                }

                @GameTest(template = "empty")
                public static void throughAHelper(GameTestHelper helper) {
                    setUp();
                }

                @GameTest(template = "empty", batch = "own")
                public static void throughAHelperInItsOwnBatch(GameTestHelper helper) {
                    setUp();
                }

                @GameTest(template = "empty")
                public static void onlyInAComment(GameTestHelper helper) {
                    // Config.HELPER_TANK.set(9.0) in a comment sets nothing.
                    helper.succeed();
                }
            }
            """;

    @Test
    void theScanFlagsAConfigSettingTestWithNoBatchDirectlyOrThroughAHelper() {
        Scan scan = scan(FIXTURE);
        assertEquals(List.of("setsIt", "throughAHelper"), scan.unbatched());
        assertEquals(4, scan.setting(), "setsIt, setsItInItsOwnBatch, throughAHelper and throughAHelperInItsOwnBatch set config; a restart test is left out");
    }
}
