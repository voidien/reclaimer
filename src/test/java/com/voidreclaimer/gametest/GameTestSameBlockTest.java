package com.voidreclaimer.gametest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * No two GameTests that can run side by side name the same far block. {@link GameTestSpotsTest} works out the cubes that
 * {@code TestAreas} clears, so a test that reaches its spot another way (its own forced chunks, a rig's helper) is left out there: two
 * railgun tests shared a block of deep space that way, and one took the other's Catcher away in the middle of its run. This one asks
 * less and misses less: every {@code new BlockPos} of three plain numbers far from the origin, written in a test of the same suite and
 * the same batch as another. A block named by a constant or a helper is left to {@link GameTestSpotsTest}.
 */
class GameTestSameBlockTest {
    /** Nearer the origin than this, a block is a template's own or an offset, not a spot. */
    private static final int FAR = 2_000;
    /** At least this many far blocks named in tests (1,900 on 2026-12-22), so a folder or a pattern that misses them fails. */
    private static final int FLOOR = 1_700;

    /** Blocks two tests may both name, and why neither can disturb the other. One that no two tests name any more is taken out. */
    private static final Map<String, String> SHARED = Map.of(
            "20000000, 80, 20000000", "both ask about a chunk that is never loaded",
            "196008, 300, 8", "GhostPrintGameTests: one of the two reads only its place",
            "98000, 200, 3000", "one is in deep space, the other over Ruined Earth",
            "99000, 200, 3000", "one is in deep space, the other over Ruined Earth",
            "108000, 200, 3000", "one is in deep space, the other over Ruined Earth");

    private static final Pattern COMMENT = Pattern.compile("(?s)/\\*.*?\\*/|//[^\\n]*");
    private static final Pattern HOLDER = Pattern.compile("@GameTestHolder\\(([^)]*)\\)");
    private static final Pattern TEST =
            Pattern.compile("@GameTest\\s*\\(([^)]*)\\)\\s*(?:@\\w+(?:\\([^)]*\\))?\\s*)*public\\s+static\\s+void\\s+(\\w+)\\s*\\(");
    private static final Pattern BATCH = Pattern.compile("\\bbatch\\s*=\\s*([^,)]+)");
    private static final Pattern MEMBER = Pattern.compile("(?m)^    (?:@|(?:public|private|protected|static)\\s)");
    private static final Pattern NUMBER_BLOCK =
            Pattern.compile("new\\s+(?:net\\.minecraft\\.core\\.)?BlockPos\\(\\s*(-?[\\d_]+)\\s*,\\s*(-?[\\d_]+)\\s*,\\s*(-?[\\d_]+)\\s*\\)");
    /** A wreck's plan is worked out for a place and nothing is placed there. */
    private static final Pattern PLAN_ONLY = Pattern.compile("new\\s+RelicField\\.Spot\\([^()]*$");

    /** The tests that name each far block, by suite, batch and block. */
    static Map<String, TreeSet<String>> named(Map<String, String> sources) {
        Map<String, TreeSet<String>> named = new LinkedHashMap<>();
        sources.forEach((name, source) -> {
            String code = COMMENT.matcher(source).replaceAll("");
            Matcher holder = HOLDER.matcher(code);
            String suite = holder.find() ? holder.group(1).strip() : "";
            Matcher test = TEST.matcher(code);
            while (test.find()) {
                if (test.group(2).endsWith("BeforeRestart") || test.group(2).endsWith("AfterRestart")) {
                    continue; // Each runs alone, on a world of its own.
                }
                Matcher batch = BATCH.matcher(test.group(1));
                String when = suite + "|" + (batch.find() ? batch.group(1).strip() : "");
                Matcher next = MEMBER.matcher(code);
                String body = code.substring(test.end(), next.find(test.end()) ? next.start() : code.length());
                Matcher block = NUMBER_BLOCK.matcher(body);
                while (block.find()) {
                    int x = number(block.group(1)), y = number(block.group(2)), z = number(block.group(3));
                    if (Math.abs(x) < FAR && Math.abs(z) < FAR || PLAN_ONLY.matcher(body.substring(0, block.start())).find()) {
                        continue;
                    }
                    named.computeIfAbsent(when + "|" + x + ", " + y + ", " + z, key -> new TreeSet<>()).add(name + "." + test.group(2));
                }
            }
        });
        return named;
    }

    private static int number(String written) {
        return Integer.parseInt(written.replace("_", ""));
    }

    /** The blocks that more than one test names, each as {@code block: tests}. */
    static List<String> shared(Map<String, TreeSet<String>> named) {
        List<String> shared = new ArrayList<>();
        named.forEach((key, tests) -> {
            if (tests.size() > 1) {
                shared.add(key.substring(key.lastIndexOf('|') + 1) + ": " + String.join(" and ", tests));
            }
        });
        return shared;
    }

    private static String test(String annotation, String name, String body) {
        return "    @GameTest(template = \"empty\"" + annotation + ")\n    public static void " + name + "(GameTestHelper helper) {\n        " + body + "\n    }\n\n";
    }

    private static List<String> sharedIn(String... classes) {
        Map<String, String> sources = new LinkedHashMap<>();
        for (int i = 0; i < classes.length; i++) {
            sources.put("C" + i, classes[i]);
        }
        return shared(named(sources));
    }

    @Test
    void twoTestsThatNameOneBlockAreFoundInOneClassOrInTwo() {
        String one = "@GameTestHolder(MAIN)\n" + test("", "first", "BlockPos at = new BlockPos(227_400, 80, 0);");
        String two = "@GameTestHolder(MAIN)\n" + test(", timeoutTicks = 300", "second", "Rig.at(helper, new BlockPos(227400, 80, 0), rig -> {});");
        assertEquals(List.of("227400, 80, 0: C0.first and C1.second"), sharedIn(one, two));
        assertEquals(List.of("227400, 80, 0: C0.first and C0.second"), sharedIn(one + two));
    }

    @Test
    void testsThatNeverRunTogetherMayShareABlock() {
        String body = "BlockPos at = new BlockPos(227_400, 80, 0);";
        String one = "@GameTestHolder(MAIN)\n" + test("", "first", body);
        assertEquals(List.of(), sharedIn(one, "@GameTestHolder(AERO)\n" + test("", "second", body)), "another suite");
        assertEquals(List.of(), sharedIn(one, "@GameTestHolder(MAIN)\n" + test(", batch = \"alone\"", "second", body)), "another batch");
        assertEquals(List.of(), sharedIn(one, "@GameTestHolder(MAIN)\n" + test("", "secondAfterRestart", body)), "a restart test");
        assertEquals(List.of(), sharedIn(one, "@GameTestHolder(MAIN)\n" + test("", "second", "// " + body)), "a comment");
        assertEquals(List.of(), sharedIn(one, "@GameTestHolder(MAIN)\n" + test("", "second", "new RelicField.Spot(0, 0, new BlockPos(227_400, 80, 0), 5L, 1);")), "a plan");
    }

    @Test
    void noTwoGameTestsNameTheSameBlock() throws IOException {
        Map<String, TreeSet<String>> named = named(GameTestSources.read(GameTestSources.folder()));
        assertTrue(named.size() >= FLOOR, "only " + named.size() + " far blocks were found in the tests");
        List<String> shared = shared(named);
        assertEquals("", String.join("\n", shared.stream().filter(line -> !SHARED.containsKey(line.substring(0, line.indexOf(':')))).toList()),
                "two GameTests name the same block: give one a spot of its own (tools/gametest_spot.py)");
        assertEquals(List.of(), SHARED.keySet().stream().filter(block -> shared.stream().noneMatch(line -> line.startsWith(block + ":"))).toList(),
                "no two tests name these any more: take them out of SHARED");
    }
}
