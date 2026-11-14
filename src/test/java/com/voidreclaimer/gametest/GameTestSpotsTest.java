package com.voidreclaimer.gametest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * No two GameTests clear the same blocks (the owner's yes of 2026-11-12). {@code NaniteGameTests.inLoadedArea} and
 * {@code inEntityTickingArea} set a whole cube to air before the body runs, and the tests of a batch run side by side, so a test
 * whose cube reaches into another's wipes that test's blocks in the middle of its run: a failure that comes and goes with the
 * order the server starts them in. Tests in batches of different names never run together, and a restart test
 * ({@code BeforeRestart}, {@code AfterRestart}) runs alone on a world of its own, so those may share a spot. This reads the source and works out each spot it can: a {@code new BlockPos} of numbers, a
 * local or a class constant holding one, and {@code east}, {@code offset} and the like on those. A spot it cannot work out
 * (a method's parameter, a cloud's centre, another class's constant) is left out, so this is a net, not a proof.
 */
class GameTestSpotsTest {
    /**
     * One cleared cube: {@code radius} blocks each way around a block of {@code level}, as the test's source names that level.
     * {@code batch} is the test's batch as written, empty for none (and for a helper that tests share).
     */
    record Spot(String test, String batch, String level, long x, long y, long z, long radius) {
        boolean reaches(Spot other) {
            long reach = radius + other.radius;
            return batch.equals(other.batch) && level.equals(other.level) && Math.abs(x - other.x) <= reach && Math.abs(y - other.y) <= reach
                    && Math.abs(z - other.z) <= reach;
        }

        String at() {
            return "(" + x + ", " + y + ", " + z + ") radius " + radius;
        }
    }

    /** What one source file gave: the spots worked out, and how many calls were left out. */
    record Scan(List<Spot> spots, int leftOut) {}

    private static final class Unresolved extends RuntimeException {
        Unresolved(String what) {
            super(what, null, false, false);
        }
    }

    private static final Pattern CALL = Pattern.compile("\\b(inLoadedArea|inEntityTickingArea|clearArea)\\s*\\(");
    /** What {@code AeronauticsGameTests.clearArea(server, level, pos)} empties: the cube of this many blocks each way round {@code pos}. */
    private static final long CLEAR_RADIUS = 10;
    private static final Pattern METHOD =
            Pattern.compile("(?m)^    (?:(?:public|private|protected|static|final)\\s+)+[\\w<>\\[\\].,? ]+?\\s+(\\w+)\\s*\\(");
    private static final Pattern TEST = Pattern.compile("@GameTest\\s*\\(([^)]*)\\)([^{};]*)$");
    private static final Pattern BATCH = Pattern.compile("\\bbatch\\s*=\\s*([^,)]+)");
    private static final Pattern CONSTANT =
            Pattern.compile("static\\s+final\\s+(?:int|long|(?:net\\.minecraft\\.core\\.)?BlockPos)\\s+(\\w+)\\s*=\\s*([^;]+);");
    private static final Pattern LOCAL =
            Pattern.compile("\\b(?:int|long|var|(?:net\\.minecraft\\.core\\.)?BlockPos)\\s+(\\w+)\\s*=\\s*([^;]+);");
    private static final Pattern COMMENT = Pattern.compile("(?s)/\\*.*?\\*/|//[^\\n]*");
    private static final Pattern LEVEL_LOCAL =
            Pattern.compile("\\b(?:(?:net\\.minecraft\\.server\\.level\\.)?ServerLevel|var)\\s+(\\w+)\\s*=\\s*([^;]+);");
    private static final Pattern DEEP_SPACE = Pattern.compile("deepSpace\\s*\\(|DEEP_SPACE|^(?:\\w+\\.)?space\\s*\\(");
    private static final Pattern EARTH = Pattern.compile("RuinedEarth\\.DIMENSION|^(?:\\w+\\.)?earth\\s*\\(");

    /** The cleared cubes of one class's source. {@code name} is put before each test's name. */
    static Scan scan(String name, String source) {
        String code = COMMENT.matcher(source).replaceAll("");
        Map<String, String> constants = new HashMap<>();
        Matcher constant = CONSTANT.matcher(code);
        while (constant.find()) {
            constants.put(constant.group(1), constant.group(2));
        }
        List<int[]> methods = new ArrayList<>();
        List<String> names = new ArrayList<>();
        List<String> batches = new ArrayList<>();
        Matcher method = METHOD.matcher(code);
        int before = 0;
        while (method.find()) {
            methods.add(new int[] {method.start(), method.end()});
            names.add(method.group(1));
            Matcher test = TEST.matcher(code.substring(before, method.start()));
            Matcher batch = BATCH.matcher(test.find() ? test.group(1) : "");
            batches.add(batch.find() ? batch.group(1).strip() : "");
            before = method.end();
        }
        List<Spot> spots = new ArrayList<>();
        int leftOut = 0;
        Matcher call = CALL.matcher(code);
        while (call.find()) {
            if (code.substring(Math.max(0, call.start() - 10), call.start()).stripTrailing().endsWith("void")) {
                continue; // A helper's own declaration, "static void clearArea(...)", is no call.
            }
            int in = -1;
            for (int i = 0; i < methods.size(); i++) {
                if (methods.get(i)[1] <= call.start()) {
                    in = i;
                }
            }
            if (in < 0 || code.substring(methods.get(in)[0], call.start()).indexOf('{') < 0) {
                continue; // The helper's own declaration, not a call.
            }
            if (names.get(in).endsWith("BeforeRestart") || names.get(in).endsWith("AfterRestart")) {
                continue;
            }
            List<String> arguments = arguments(code, call.end());
            boolean clear = call.group(1).equals("clearArea");
            boolean ownLevel = !clear && arguments.size() >= 5;
            if (arguments.size() < 3) {
                leftOut++;
                continue;
            }
            Map<String, String> known = new HashMap<>(constants);
            Matcher local = LOCAL.matcher(code).region(methods.get(in)[1], call.start());
            while (local.find()) {
                known.put(local.group(1), local.group(2));
            }
            Map<String, String> levels = new HashMap<>();
            Matcher levelLocal = LEVEL_LOCAL.matcher(code).region(methods.get(in)[1], call.start());
            while (levelLocal.find()) {
                levels.put(levelLocal.group(1), levelLocal.group(2));
            }
            try {
                long[] at = new Expression(arguments.get(clear || ownLevel ? 2 : 1), known, 0).wholePosition();
                long radius = clear ? CLEAR_RADIUS : new Expression(arguments.get(ownLevel ? 3 : 2), known, 0).wholeNumber();
                // A call that names no level is in deep space (TestPlayers.deepSpace), and so is one naming it.
                String level = clear || ownLevel ? level(arguments.get(1), levels) : "deep space";
                spots.add(new Spot(name + "." + names.get(in), batches.get(in), level, at[0], at[1], at[2], radius));
            } catch (Unresolved e) {
                leftOut++;
            }
        }
        return new Scan(spots, leftOut);
    }

    /**
     * The place a call's level argument names: deep space or Ruined Earth when the local it names holds one of them (or it is that call
     * itself), and also for the names {@code space} and {@code earth} the tests give them; else the name as written.
     */
    static String level(String argument, Map<String, String> levels) {
        String value = levels.getOrDefault(argument, argument).strip();
        if (DEEP_SPACE.matcher(value).find() || argument.equals("space")) {
            return "deep space";
        }
        if (EARTH.matcher(value).find() || argument.equals("earth")) {
            return "earth";
        }
        return argument;
    }

    /** The call's arguments from {@code from}, just after its opening bracket, up to the body (a lambda) or the closing bracket. */
    private static List<String> arguments(String code, int from) {
        List<String> found = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int depth = 0;
        for (int i = from; i < code.length(); i++) {
            char c = code.charAt(i);
            if (depth == 0 && (c == ',' || c == ')')) {
                found.add(current.toString().strip());
                current.setLength(0);
                if (c == ')') {
                    break;
                }
                continue;
            }
            if (c == '(' || c == '[' || c == '{') {
                depth++;
            } else if (c == ')' || c == ']' || c == '}') {
                depth--;
            }
            current.append(c);
            if (depth == 0 && current.toString().strip().equals("() ->")) {
                found.add("() ->");
                break;
            }
        }
        return found;
    }

    /** A small reader of the position and number expressions the tests write. Anything else is {@link Unresolved}. */
    private static final class Expression {
        private final String text;
        private final Map<String, String> known;
        private final int depth;
        private int at;

        Expression(String text, Map<String, String> known, int depth) {
            if (depth > 8) {
                throw new Unresolved(text);
            }
            this.text = text;
            this.known = known;
            this.depth = depth;
        }

        long[] wholePosition() {
            long[] position = position();
            end();
            return position;
        }

        long wholeNumber() {
            long number = sum();
            end();
            return number;
        }

        private void end() {
            space();
            if (at != text.length()) {
                throw new Unresolved(text);
            }
        }

        private void space() {
            while (at < text.length() && Character.isWhitespace(text.charAt(at))) {
                at++;
            }
        }

        private boolean take(String token) {
            space();
            if (text.startsWith(token, at)) {
                at += token.length();
                return true;
            }
            return false;
        }

        private void need(String token) {
            if (!take(token)) {
                throw new Unresolved(text);
            }
        }

        private String word() {
            space();
            int start = at;
            while (at < text.length() && Character.isJavaIdentifierPart(text.charAt(at))) {
                at++;
            }
            if (start == at) {
                throw new Unresolved(text);
            }
            return text.substring(start, at);
        }

        private long[] position() {
            long[] position;
            space();
            if (text.startsWith("new ", at)) {
                at += 4;
                take("net.minecraft.core.");
                need("BlockPos");
                need("(");
                long x = sum();
                need(",");
                long y = sum();
                need(",");
                long z = sum();
                need(")");
                position = new long[] {x, y, z};
            } else {
                String name = word();
                String value = known.get(name);
                if (value == null) {
                    throw new Unresolved(name);
                }
                position = new Expression(value, known, depth + 1).wholePosition();
            }
            while (take(".")) {
                String step = word();
                need("(");
                if (step.equals("offset")) {
                    position[0] += sum();
                    need(",");
                    position[1] += sum();
                    need(",");
                    position[2] += sum();
                    need(")");
                    continue;
                }
                long by = take(")") ? 1 : sum();
                if (by != 1 || text.charAt(at - 1) != ')') {
                    need(")");
                }
                switch (step) {
                    case "east" -> position[0] += by;
                    case "west" -> position[0] -= by;
                    case "above" -> position[1] += by;
                    case "below" -> position[1] -= by;
                    case "south" -> position[2] += by;
                    case "north" -> position[2] -= by;
                    default -> throw new Unresolved(step);
                }
            }
            return position;
        }

        private long sum() {
            long total = product();
            while (true) {
                if (take("+")) {
                    total += product();
                } else if (take("-")) {
                    total -= product();
                } else {
                    return total;
                }
            }
        }

        private long product() {
            long total = factor();
            while (take("*")) {
                total *= factor();
            }
            return total;
        }

        private long factor() {
            if (take("-")) {
                return -factor();
            }
            if (take("(")) {
                long inner = sum();
                need(")");
                return inner;
            }
            space();
            if (at < text.length() && Character.isDigit(text.charAt(at))) {
                int start = at;
                while (at < text.length() && (Character.isDigit(text.charAt(at)) || text.charAt(at) == '_')) {
                    at++;
                }
                return Long.parseLong(text.substring(start, at).replace("_", ""));
            }
            String name = word();
            String value = known.get(name);
            if (value == null || take(".") || take("(") || take("[")) {
                throw new Unresolved(name);
            }
            return new Expression(value, known, depth + 1).wholeNumber();
        }
    }

    /** Each pair of different tests whose cubes share a block, as one line, in a steady order. */
    static Set<String> clashes(List<Spot> spots) {
        Set<String> found = new TreeSet<>();
        for (int i = 0; i < spots.size(); i++) {
            for (int j = i + 1; j < spots.size(); j++) {
                Spot one = spots.get(i);
                Spot other = spots.get(j);
                if (!one.test().equals(other.test()) && one.reaches(other)) {
                    boolean first = one.test().compareTo(other.test()) < 0;
                    Spot a = first ? one : other;
                    Spot b = first ? other : one;
                    found.add(a.test() + " " + a.at() + " and " + b.test() + " " + b.at());
                }
            }
        }
        return found;
    }

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private static Scan everyTest() throws IOException {
        List<Spot> spots = new ArrayList<>();
        int leftOut = 0;
        try (Stream<Path> files = Files.list(root().resolve("src/main/java/com/voidreclaimer/gametest"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).sorted().toList()) {
                Scan scan = scan(file.getFileName().toString().replace(".java", ""), Files.readString(file));
                spots.addAll(scan.spots());
                leftOut += scan.leftOut();
            }
        }
        return new Scan(spots, leftOut);
    }

    private static final String TWO_TESTS = """
            public final class Tests {
                private static final int Y = 80;
                private static final BlockPos AREA = new BlockPos(1_000, Y, 0);

                @GameTest(template = "empty")
                public static void first(GameTestHelper helper) {
                    BlockPos at = AREA.east(%d);
                    NaniteGameTests.inLoadedArea(helper, at, 2, () -> helper.succeed());
                }

                @GameTest(template = "empty"%s)
                public static void second(GameTestHelper helper) {
                    // inLoadedArea(helper, AREA, 9, () -> {}) in a comment is no call.
                    NaniteGameTests.inEntityTickingArea(helper, new net.minecraft.core.BlockPos(1_000 + 2 * 4, Y, 0).above(), 1 + 1, () -> {
                        NaniteGameTests.inLoadedArea(helper, AREA.offset(8, 2, 0), 1, helper::succeed);
                    });
                }

                private static void shared(GameTestHelper helper, BlockPos where, ServerLevel earth) {
                    NaniteGameTests.inEntityTickingArea(helper, where, 2, () -> {});
                    NaniteGameTests.inEntityTickingArea(helper, earth, AREA, 2, () -> {});
                }

                @GameTest(template = "empty")
                public static void savedBeforeRestart(GameTestHelper helper) {
                    NaniteGameTests.inLoadedArea(helper, AREA, 2, () -> {});
                }
            }
            """;

    @Test
    void aSpotIsWorkedOutFromLocalsConstantsAndSteps() {
        Scan scan = scan("Tests", TWO_TESTS.formatted(13, ", batch = \"own\""));
        assertEquals(List.of(
                new Spot("Tests.first", "", "deep space", 1_013, 80, 0, 2),
                new Spot("Tests.second", "\"own\"", "deep space", 1_008, 81, 0, 2),
                new Spot("Tests.second", "\"own\"", "deep space", 1_008, 82, 0, 1),
                new Spot("Tests.shared", "", "earth", 1_000, 80, 0, 2)), scan.spots());
        assertEquals(1, scan.leftOut(), "a parameter is no spot, and a restart test runs alone");
    }

    @Test
    void cubesThatShareABlockClashAndOneTestsOwnCubesDoNot() {
        // 1,013 - 2 is past 1,008 + 2: a block apart. Another level's cube at the same numbers is another place.
        assertEquals(Set.of(), clashes(scan("Tests", TWO_TESTS.formatted(13, "")).spots()));
        assertEquals(Set.of("Tests.first (1012, 80, 0) radius 2 and Tests.second (1008, 81, 0) radius 2"),
                clashes(scan("Tests", TWO_TESTS.formatted(12, "")).spots()));
        assertEquals(Set.of(), clashes(scan("Tests", TWO_TESTS.formatted(12, ", batch = \"own\"")).spots()),
                "batches of different names never run together");
    }

    private static final String CLEARS = """
            public final class Tests {
                @GameTest(template = "empty")
                public static void clears(GameTestHelper helper) {
                    BlockPos pos = new BlockPos(2_000, 200, 3_000);
                    AeronauticsGameTests.clearArea(server, space, pos);
                    clearArea(server, space, pos.east(30));
                }

                @GameTest(template = "empty")
                public static void clearsNear(GameTestHelper helper) {
                    BlockPos pos = new BlockPos(2_015, 200, 3_000);
                    clearArea(server, space, pos);
                }

                @GameTest(template = "empty", batch = "own")
                public static void clearsNearInItsOwnBatch(GameTestHelper helper) {
                    BlockPos pos = new BlockPos(2_015, 200, 3_000);
                    clearArea(server, earth, pos);
                }

                static void clearArea(MinecraftServer server, ServerLevel space, BlockPos pos) {
                    removeShipsFromEarlierRuns(server, space, pos);
                }
            }
            """;

    @Test
    void aClearAreaCallIsACubeOfTenAndItsLevelIsTheTestsOwn() {
        Scan scan = scan("Tests", CLEARS);
        assertEquals(List.of(
                new Spot("Tests.clears", "", "deep space", 2_000, 200, 3_000, 10),
                new Spot("Tests.clears", "", "deep space", 2_030, 200, 3_000, 10),
                new Spot("Tests.clearsNear", "", "deep space", 2_015, 200, 3_000, 10),
                new Spot("Tests.clearsNearInItsOwnBatch", "\"own\"", "earth", 2_015, 200, 3_000, 10)), scan.spots());
        assertEquals(0, scan.leftOut(), "the helper's own declaration is no call");
        // 2,015 is 15 from 2,000 and from 2,030, inside the 20 two cubes of 10 reach; the other level and batch never clash.
        assertEquals(Set.of("Tests.clears (2000, 200, 3000) radius 10 and Tests.clearsNear (2015, 200, 3000) radius 10",
                "Tests.clears (2030, 200, 3000) radius 10 and Tests.clearsNear (2015, 200, 3000) radius 10"), clashes(scan.spots()));
    }

    private static final String LEVELS = """
            public final class Tests {
                @GameTest(template = "empty")
                public static void plain(GameTestHelper helper) {
                    NaniteGameTests.inEntityTickingArea(helper, new BlockPos(5_000, 80, 0), 2, () -> {});
                }

                @GameTest(template = "empty")
                public static void namesItsLevel(GameTestHelper helper) {
                    ServerLevel level = TestPlayers.deepSpace(helper);
                    NaniteGameTests.inEntityTickingArea(helper, level, new BlockPos(5_003, 80, 0), 2, () -> {});
                    NaniteGameTests.inEntityTickingArea(helper, TestPlayers.deepSpace(helper), new BlockPos(5_000, 82, 0), 1, () -> {});
                }

                @GameTest(template = "empty")
                public static void onEarth(GameTestHelper helper) {
                    var ground = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
                    NaniteGameTests.inEntityTickingArea(helper, ground, new BlockPos(5_000, 80, 0), 2, () -> {});
                    NaniteGameTests.inEntityTickingArea(helper, other, new BlockPos(5_000, 80, 0), 2, () -> {});
                }
            }
            """;

    @Test
    void aLevelNamedByItsValueIsThatPlace() {
        // The GhostPrint clash of 2026-11-13 went unseen this way: a local holding deep space was filed as another level.
        Scan scan = scan("Tests", LEVELS);
        assertEquals(List.of(
                new Spot("Tests.plain", "", "deep space", 5_000, 80, 0, 2),
                new Spot("Tests.namesItsLevel", "", "deep space", 5_003, 80, 0, 2),
                new Spot("Tests.namesItsLevel", "", "deep space", 5_000, 82, 0, 1),
                new Spot("Tests.onEarth", "", "earth", 5_000, 80, 0, 2),
                new Spot("Tests.onEarth", "", "other", 5_000, 80, 0, 2)), scan.spots());
        assertEquals(Set.of("Tests.namesItsLevel (5003, 80, 0) radius 2 and Tests.plain (5000, 80, 0) radius 2",
                "Tests.namesItsLevel (5000, 82, 0) radius 1 and Tests.plain (5000, 80, 0) radius 2"), clashes(scan.spots()));
    }

    @Test
    void noTwoGameTestsClearTheSameBlocks() throws IOException {
        Scan scan = everyTest();
        assertEquals("", String.join("\n", clashes(scan.spots())), "two GameTests clear the same blocks: give each its own spot");
    }

    @Test
    void mostSpotsAreWorkedOut() throws IOException {
        // If the tests change how they write a spot, this net must learn it, not quietly catch less.
        Scan scan = everyTest();
        assertTrue(scan.spots().size() >= 400 && scan.leftOut() * 4 <= scan.spots().size(),
                scan.spots().size() + " spots worked out, " + scan.leftOut() + " left out");
    }
}
