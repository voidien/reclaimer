package com.voidreclaimer.gametest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * No two GameTests clear the same blocks (the owner's yes of 2026-11-12). {@code TestAreas.inLoadedArea} and
 * {@code inEntityTickingArea} set a whole cube to air before the body runs, and the tests of a batch run side by side, so a test
 * whose cube reaches into another's wipes that test's blocks in the middle of its run: a failure that comes and goes with the
 * order the server starts them in. Tests in batches of different names never run together, and a restart test
 * ({@code BeforeRestart}, {@code AfterRestart}) runs alone on a world of its own, so those may share a spot. This reads the source and works out each spot it can: a {@code new BlockPos} of numbers, a
 * local or a class constant holding one, and {@code east}, {@code offset} and the like on those. A helper's parameter is worked out
 * from the tests that call the helper, straight or through other helpers of the class. A spot it cannot work out (a cloud's centre,
 * another class's constant, a helper only another class calls) is left out, so this is a net, not a proof.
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

    /** At least this many spots worked out over every class (1,697 on 2026-12-04), so a folder the scan misses fails. */
    private static final int FLOOR_SPOTS = 1_650;

    private static final class Unresolved extends RuntimeException {
        Unresolved(String what) {
            super(what, null, false, false);
        }
    }

    private static final Pattern CALL = Pattern.compile("\\b(inLoadedArea|inEntityTickingArea|clearArea|anchorStation|farShell)\\s*\\(");
    /**
     * {@code LinkReachGameTests.farShell(helper, origin, far, test)} holds the chunks round {@code origin} as
     * {@code inEntityTickingArea(helper, origin, 1)} does, and fails at once when the chunk of {@code far} is loaded already: so {@code far}
     * is a spot no other test of the batch may load. A forced 3 x 3 loads two more chunks round it, so another test's area within about
     * four chunks loads the far one; this many blocks each way round {@code far} stand for that (spots-far-shells, 2026-12-10).
     */
    static final long FAR_RADIUS = 64;
    private static final long FAR_ORIGIN_RADIUS = 1;
    /**
     * What {@code AeronauticsGameTests.clearArea(server, level, pos)} empties: the cube of this many blocks each way round {@code pos}.
     * {@code StationRigs.anchorStation(server, level, pos, ...)} clears the same cube first, so it reads as one (station-rig-helper).
     */
    private static final long CLEAR_RADIUS = 10;
    private static final Pattern METHOD =
            Pattern.compile("(?m)^    (?:(?:public|private|protected|static|final)\\s+)+[\\w<>\\[\\].,? ]+?\\s+(\\w+)\\s*\\(");
    private static final Pattern TEST = Pattern.compile("@GameTest\\s*\\(([^)]*)\\)([^{};]*)$");
    private static final Pattern BATCH = Pattern.compile("\\bbatch\\s*=\\s*([^,)]+)");
    private static final Pattern CONSTANT =
            Pattern.compile("static\\s+final\\s+(?:int|long|(?:net\\.minecraft\\.core\\.)?BlockPos)\\s+(\\w+)\\s*=\\s*([^;]+);");
    private static final Pattern LOCAL =
            Pattern.compile("\\b(?:int|long|double|var|(?:net\\.minecraft\\.core\\.)?BlockPos|(?:net\\.minecraft\\.world\\.phys\\.)?Vec3)\\s+(\\w+)\\s*=\\s*([^;]+);");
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
            declare(constants, constant.group(1), constant.group(2));
        }
        List<int[]> methods = new ArrayList<>();
        List<String> names = new ArrayList<>();
        List<String> batches = new ArrayList<>();
        List<Boolean> tests = new ArrayList<>();
        Matcher method = METHOD.matcher(code);
        int before = 0;
        while (method.find()) {
            methods.add(new int[] {method.start(), method.end()});
            names.add(method.group(1));
            Matcher test = TEST.matcher(code.substring(before, method.start()));
            boolean annotated = test.find();
            tests.add(annotated);
            Matcher batch = BATCH.matcher(annotated ? test.group(1) : "");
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
            if (call.group(1).equals("farShell")) {
                Scan far = farShell(new Source(code, methods, names, batches, tests, constants), in, call.start(), arguments, name);
                spots.addAll(far.spots());
                leftOut += far.leftOut();
                continue;
            }
            boolean clear = call.group(1).equals("clearArea") || call.group(1).equals("anchorStation");
            boolean ownLevel = !clear && arguments.size() >= 5;
            if (arguments.size() < 3) {
                leftOut++;
                continue;
            }
            Map<String, String> known = new HashMap<>(constants);
            Matcher local = LOCAL.matcher(code).region(methods.get(in)[1], call.start());
            while (local.find()) {
                declare(known, local.group(1), local.group(2));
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
                // A helper's own parameter holds the spot: its callers, in the tests, say where it is.
                Scan through = throughCallers(new Source(code, methods, names, batches, tests, constants), in, call.start(), arguments, clear, ownLevel, levels, name);
                spots.addAll(through.spots());
                leftOut += through.leftOut();
            }
        }
        return new Scan(spots, leftOut);
    }

    /**
     * The two spots of a {@code farShell} call: its origin's cube, and the far spot, worked out from the test's locals (the seat's range
     * from {@code Config} is the config's default, as every GameTest run uses) or, in a helper, from the tests that call it.
     */
    private static Scan farShell(Source source, int in, int callAt, List<String> arguments, String name) {
        if (arguments.size() < 3) {
            return new Scan(List.of(), 1);
        }
        List<Map<String, String>> ways = new ArrayList<>();
        List<Integer> testsOf = new ArrayList<>();
        int leftOut = 0;
        if (source.tests().get(in)) {
            ways.add(new HashMap<>(source.constants()));
            testsOf.add(in);
        } else {
            Reached reached = reached(source, in, 0);
            leftOut += reached.leftOut();
            for (Reach reach : reached.ways()) {
                Map<String, String> known = new HashMap<>(source.constants());
                known.putAll(reach.held());
                ways.add(known);
                testsOf.add(reach.test());
            }
        }
        List<Spot> spots = new ArrayList<>();
        for (int i = 0; i < ways.size(); i++) {
            Map<String, String> known = ways.get(i);
            Matcher local = LOCAL.matcher(source.code()).region(source.methods().get(in)[1], callAt);
            while (local.find()) {
                declare(known, local.group(1), local.group(2));
            }
            int test = testsOf.get(i);
            String testName = name + "." + source.names().get(test);
            for (int argument = 1; argument <= 2; argument++) {
                try {
                    long[] at = new Expression(arguments.get(argument), known, 0).wholePosition();
                    spots.add(new Spot(testName, source.batches().get(test), "deep space", at[0], at[1], at[2], argument == 1 ? FAR_ORIGIN_RADIUS : FAR_RADIUS));
                } catch (Unresolved e) {
                    leftOut++;
                }
            }
        }
        return new Scan(spots, leftOut);
    }

    /**
     * Each config value's default as {@code Config.java} writes it, by its field's name: a GameTest run deletes the config file, so a test
     * that reads {@code Config.X.get()} reads this. A default that is not a plain number (another class's constant) is left out.
     */
    static Map<String, String> configDefaults(String config) {
        Map<String, String> defaults = new HashMap<>();
        Matcher field = Pattern.compile("\\b([A-Z][A-Z0-9_]*)\\s*=\\s*BUILDER\\b").matcher(config);
        Pattern define = Pattern.compile("\\.define\\w*\\(\\s*\"[^\"]*\"\\s*,\\s*(-?[\\d_]+(?:\\.\\d+)?)[dDfFL]?\\s*[,)]");
        // Each field's define lies before the next field's: a ';' in a comment ends nothing.
        List<int[]> fields = new ArrayList<>();
        List<String> names = new ArrayList<>();
        while (field.find()) {
            fields.add(new int[] {field.start(), field.end()});
            names.add(field.group(1));
        }
        for (int i = 0; i < fields.size(); i++) {
            int end = i + 1 < fields.size() ? fields.get(i + 1)[0] : config.length();
            Matcher value = define.matcher(config).region(fields.get(i)[1], end);
            if (value.find()) {
                defaults.put(names.get(i), value.group(1));
            }
        }
        return defaults;
    }

    private static Map<String, String> configDefaults;

    /** {@link #configDefaults(String)} of the repository's own {@code Config.java}, read once. */
    private static synchronized Map<String, String> configDefaults() {
        if (configDefaults == null) {
            try {
                configDefaults = configDefaults(Files.readString(GameTestSources.root().resolve("src/main/java/com/voidreclaimer/Config.java")));
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }
        return configDefaults;
    }

    /** One class's source, cut into its methods: where each begins and ends at its opening bracket, its name, batch and whether it is a test. */
    private record Source(String code, List<int[]> methods, List<String> names, List<String> batches, List<Boolean> tests, Map<String, String> constants) {}

    /**
     * The spots of a call in a helper whose position or radius is built on the helper's own parameters (a method's {@code pos}): one for
     * each way a test of this class reaches the helper, straight or through other helpers of the class (a test calls {@code catching},
     * which passes its {@code pos} on to {@code bodyAtAShip}, which clears it), with each parameter holding what that test gave it, as a
     * position or a number worked out from the locals on the way. A call from another class, or one that cannot be worked out, is left
     * out, one each; a helper nothing calls is one left out.
     */
    private static Scan throughCallers(Source source, int in, int callAt, List<String> arguments, boolean clear, boolean ownLevel,
            Map<String, String> levels, String name) {
        List<Spot> spots = new ArrayList<>();
        String position = arguments.get(clear || ownLevel ? 2 : 1);
        Reached reached = reached(source, in, 0);
        int leftOut = reached.leftOut();
        for (Reach reach : reached.ways()) {
            try {
                // Each parameter holds what the test gave it on the way here; the helper's own locals come after.
                Map<String, String> known = new HashMap<>(source.constants());
                known.putAll(reach.held());
                Matcher own = LOCAL.matcher(source.code()).region(source.methods().get(in)[1], callAt);
                while (own.find()) {
                    declare(known, own.group(1), own.group(2));
                }
                long[] at = new Expression(position, known, 0).wholePosition();
                long radius = clear ? CLEAR_RADIUS : new Expression(arguments.get(ownLevel ? 3 : 2), known, 0).wholeNumber();
                String level = clear || ownLevel ? level(arguments.get(1), levels) : "deep space";
                int test = reach.test();
                spots.add(new Spot(name + "." + source.names().get(test), source.batches().get(test), level, at[0], at[1], at[2], radius));
            } catch (Unresolved e) {
                leftOut++;
            }
        }
        return new Scan(spots, leftOut);
    }

    /** One way a test reaches a helper: the test's method, and what each of the helper's parameters holds there, written out. */
    private record Reach(int test, Map<String, String> held) {}

    /** Every way the tests of a class reach a helper, and how many calls on the way were left out. */
    private record Reached(List<Reach> ways, int leftOut) {}

    /** How many helpers deep a test's call is followed: far past any chain the tests write, and a stop for helpers that call each other. */
    private static final int HELPERS_DEEP = 4;

    /**
     * Every way the tests of the class reach method {@code in}: from each call of it in a test, and, through {@link #reached} again, from
     * each call of it in another helper that the tests reach. A call from a restart test is skipped (it runs alone); one from outside every
     * method, from the helper itself, or more than {@link #HELPERS_DEEP} helpers down is left out.
     */
    private static Reached reached(Source source, int in, int depth) {
        // A set: a test that reaches a helper the same way twice (through two overloads of the helper between) counts once.
        Set<Reach> ways = new LinkedHashSet<>();
        int leftOut = 0;
        List<String> parameters = parameters(source.code(), source.methods().get(in)[1]);
        boolean overloaded = source.names().stream().filter(source.names().get(in)::equals).count() > 1;
        Matcher caller = Pattern.compile("(?<![\\w.])" + Pattern.quote(source.names().get(in)) + "\\s*\\(").matcher(source.code());
        boolean called = false;
        while (caller.find()) {
            int from = -1;
            boolean declaration = false;
            for (int i = 0; i < source.methods().size(); i++) {
                if (source.methods().get(i)[1] <= caller.start()) {
                    from = i;
                }
                declaration |= caller.start() >= source.methods().get(i)[0] && caller.start() < source.methods().get(i)[1];
            }
            if (declaration) {
                continue; // The helper's own declaration, or another of the same name.
            }
            List<String> given = arguments(source.code(), caller.end());
            if (overloaded && given.size() != parameters.size()) {
                continue; // A call of another method of the same name, with its own parameters.
            }
            called = true;
            if (from >= 0 && (source.names().get(from).endsWith("BeforeRestart") || source.names().get(from).endsWith("AfterRestart"))) {
                continue; // A restart test runs alone.
            }
            if (from < 0 || from == in || (!source.tests().get(from) && depth >= HELPERS_DEEP)) {
                leftOut++;
                continue;
            }
            List<Reach> before;
            if (source.tests().get(from)) {
                before = List.of(new Reach(from, Map.of()));
            } else {
                Reached outer = reached(source, from, depth + 1);
                before = outer.ways();
                leftOut += outer.leftOut();
            }
            for (Reach reach : before) {
                // What the caller knows at the call: its own parameters as the test filled them, then its locals up to the call.
                Map<String, String> theirs = new HashMap<>(source.constants());
                theirs.putAll(reach.held());
                Matcher local = LOCAL.matcher(source.code()).region(source.methods().get(from)[1], caller.start());
                while (local.find()) {
                    declare(theirs, local.group(1), local.group(2));
                }
                Map<String, String> held = new HashMap<>();
                for (int i = 0; i < parameters.size() && i < given.size(); i++) {
                    String value = held(given.get(i), theirs);
                    if (value != null) {
                        held.put(parameters.get(i), value);
                    }
                }
                ways.add(new Reach(reach.test(), held));
            }
        }
        return new Reached(List.copyOf(ways), called ? leftOut : 1);
    }

    /** What a call's argument is, worked out with the caller's {@code known}: a position or a number written out, else null. */
    private static String held(String argument, Map<String, String> known) {
        try {
            long[] at = new Expression(argument, known, 0).wholePosition();
            return "new BlockPos(" + at[0] + ", " + at[1] + ", " + at[2] + ")";
        } catch (Unresolved notAPosition) {
            try {
                return Long.toString(new Expression(argument, known, 0).wholeNumber());
            } catch (Unresolved notANumber) {
                return null;
            }
        }
    }

    /**
     * The names of the parameters of the method whose brackets open at {@code from}. Type arguments go first, so the comma inside
     * {@code BiConsumer<ServerLevel, BlockPos> extra} splits no parameter.
     */
    private static List<String> parameters(String code, int from) {
        String list = code.substring(from, code.indexOf(')', from));
        for (String before = ""; !list.equals(before); ) {
            before = list;
            list = list.replaceAll("<[^<>]*>", "");
        }
        List<String> names = new ArrayList<>();
        for (String parameter : list.split(",")) {
            if (!parameter.isBlank()) {
                String[] words = parameter.strip().split("\\s+");
                names.add(words[words.length - 1]);
            }
        }
        return names;
    }

    /** Notes what a declaration gives: {@code int X = 1, Y = 2;} gives {@code X} and {@code Y}, the first named by the pattern. */
    private static void declare(Map<String, String> known, String name, String rest) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int depth = 0;
        for (char c : rest.toCharArray()) {
            if (depth == 0 && c == ',') {
                parts.add(current.toString());
                current.setLength(0);
                continue;
            }
            depth += c == '(' || c == '[' || c == '{' ? 1 : c == ')' || c == ']' || c == '}' ? -1 : 0;
            current.append(c);
        }
        parts.add(current.toString());
        known.put(name, parts.get(0).strip());
        for (String part : parts.subList(1, parts.size())) {
            int equals = part.indexOf('=');
            if (equals > 0 && part.substring(0, equals).strip().matches("\\w+")) {
                known.put(part.substring(0, equals).strip(), part.substring(equals + 1).strip());
            }
        }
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
            if (c == '"' || c == '\'') {
                // A comma in a string, as in a failure message, splits nothing.
                int end = i + 1;
                while (end < code.length() && code.charAt(end) != c) {
                    end += code.charAt(end) == '\\' ? 2 : 1;
                }
                current.append(code, i, Math.min(end + 1, code.length()));
                i = end;
                continue;
            }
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
            long number = whole(sum());
            end();
            return number;
        }

        /** A block's number: the block a position in it (a {@code Vec3}'s {@code 0.5}) lies in, as {@code BlockPos.containing} does. */
        private static long whole(double number) {
            return (long) Math.floor(number);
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
                take("net.minecraft.world.phys.");
                if (!take("BlockPos")) {
                    need("Vec3");
                }
                need("(");
                long x = whole(sum());
                need(",");
                long y = whole(sum());
                need(",");
                long z = whole(sum());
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
                    position[0] += whole(sum());
                    need(",");
                    position[1] += whole(sum());
                    need(",");
                    position[2] += whole(sum());
                    need(")");
                    continue;
                }
                long by = take(")") ? 1 : whole(sum());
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

        private double sum() {
            double total = product();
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

        private double product() {
            double total = factor();
            while (take("*")) {
                total *= factor();
            }
            return total;
        }

        private double factor() {
            if (take("-")) {
                return -factor();
            }
            if (take("(")) {
                double inner = sum();
                need(")");
                return inner;
            }
            space();
            if (at < text.length() && Character.isDigit(text.charAt(at))) {
                int start = at;
                while (at < text.length() && (Character.isDigit(text.charAt(at)) || text.charAt(at) == '_'
                        || text.charAt(at) == '.' && at + 1 < text.length() && Character.isDigit(text.charAt(at + 1)))) {
                    at++;
                }
                double number = Double.parseDouble(text.substring(start, at).replace("_", ""));
                if (at < text.length() && "dDfFL".indexOf(text.charAt(at)) >= 0) {
                    at++;
                }
                return number;
            }
            take("com.voidreclaimer.");
            String name = word();
            if (name.equals("Config") && take(".")) {
                // A config value: its default, which every GameTest run uses (tools/gametest.sh deletes the config file).
                String field = word();
                need(".");
                need("get");
                need("(");
                need(")");
                String value = configDefaults().get(field);
                if (value == null) {
                    throw new Unresolved(field);
                }
                return Double.parseDouble(value.replace("_", ""));
            }
            String value = known.get(name);
            if (value != null && take(".")) {
                // A position's own number: pos.getX().
                int axis = List.of("getX", "getY", "getZ").indexOf(word());
                if (axis < 0 || !take("(") || !take(")")) {
                    throw new Unresolved(name);
                }
                return new Expression(value, known, depth + 1).wholePosition()[axis];
            }
            if (value == null || take("(") || take("[")) {
                throw new Unresolved(name);
            }
            return new Expression(value, known, depth + 1).sumWhole();
        }

        /** The whole text as a number, not cut to a block: {@code beyond = range + 200.5} keeps its half. */
        private double sumWhole() {
            double number = sum();
            end();
            return number;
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

    /** Every test's spots under {@code dir}, its area folders included. */
    static Scan everyTest(Path dir) throws IOException {
        List<Spot> spots = new ArrayList<>();
        int leftOut = 0;
        for (Map.Entry<String, String> source : GameTestSources.read(dir).entrySet()) {
            Scan scan = scan(source.getKey(), source.getValue());
            spots.addAll(scan.spots());
            leftOut += scan.leftOut();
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
    void aCallThroughTestAreasIsReadLikeOneThroughNaniteGameTests() {
        // gametest-test-areas (2026-12-04) moved the area helpers to TestAreas; the moved classes call them there.
        String old = TWO_TESTS.formatted(13, ", batch = \"own\"");
        String throughTestAreas = old.replace("NaniteGameTests.", "TestAreas.");
        assertTrue(throughTestAreas.contains("TestAreas.inLoadedArea") && !throughTestAreas.contains("NaniteGameTests"));
        assertEquals(scan("Tests", old), scan("Tests", throughTestAreas));
        assertEquals(4, scan("Tests", throughTestAreas).spots().size());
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

                @GameTest(template = "empty")
                public static void rigsAStation(GameTestHelper helper) {
                    BlockPos pos = new BlockPos(2_045, 200, 3_000);
                    StationRigs.anchorStation(server, space, pos, "Rig", 3, (level, deck) -> {});
                }

                static void clearArea(MinecraftServer server, ServerLevel space, BlockPos pos) {
                    removeShipsFromEarlierRuns(server, space, pos);
                }
            }
            """;

    @Test
    void aClearAreaCallIsACubeOfTenAndItsLevelIsTheTestsOwn() {
        // A station rigged in one call (StationRigs.anchorStation) clears the same cube first, so it is read as one.
        Scan scan = scan("Tests", CLEARS);
        assertEquals(List.of(
                new Spot("Tests.clears", "", "deep space", 2_000, 200, 3_000, 10),
                new Spot("Tests.clears", "", "deep space", 2_030, 200, 3_000, 10),
                new Spot("Tests.clearsNear", "", "deep space", 2_015, 200, 3_000, 10),
                new Spot("Tests.clearsNearInItsOwnBatch", "\"own\"", "earth", 2_015, 200, 3_000, 10),
                new Spot("Tests.rigsAStation", "", "deep space", 2_045, 200, 3_000, 10)), scan.spots());
        assertEquals(0, scan.leftOut(), "the helper's own declaration is no call");
        // 2,015 is 15 from 2,000 and from 2,030, inside the 20 two cubes of 10 reach; the other level and batch never clash.
        assertEquals(Set.of("Tests.clears (2000, 200, 3000) radius 10 and Tests.clearsNear (2015, 200, 3000) radius 10",
                "Tests.clears (2030, 200, 3000) radius 10 and Tests.clearsNear (2015, 200, 3000) radius 10",
                "Tests.clears (2030, 200, 3000) radius 10 and Tests.rigsAStation (2045, 200, 3000) radius 10"), clashes(scan.spots()));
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

    private static final String HELPERS = """
            public final class Tests {
                private static final int X = 7_000, Y = 80, Z = 40;

                @GameTest(template = "empty")
                public static void viaAHelper(GameTestHelper helper) {
                    BlockPos pos = new BlockPos(X, Y, Z);
                    withDeck(helper, pos, 2);
                    withDeck(helper, pos.east(20), 1);
                }

                @GameTest(template = "empty", batch = "own")
                public static void viaAHelperInItsOwnBatch(GameTestHelper helper) {
                    withDeck(helper, new BlockPos(7_005, 80, 40), 2);
                }

                @GameTest(template = "empty")
                public static void viaAHelperBeforeRestart(GameTestHelper helper) {
                    withDeck(helper, new BlockPos(7_005, 80, 40), 2);
                }

                @GameTest(template = "empty")
                public static void viaTwoHelpers(GameTestHelper helper) {
                    outer(helper, new BlockPos(9_000, 80, 0));
                }

                private static void withDeck(GameTestHelper helper, BlockPos origin, int radius) {
                    withDeck(helper, origin, radius, "a plain deck, still", (level, top) -> {});
                }

                private static void withDeck(GameTestHelper helper, BlockPos origin, int radius, String what,
                        java.util.function.BiConsumer<ServerLevel, BlockPos> extra) {
                    BlockPos top = origin.above(3);
                    NaniteGameTests.inEntityTickingArea(helper, top, 2, () -> {});
                    AeronauticsGameTests.clearArea(server, space, origin);
                }

                private static void outer(GameTestHelper helper, BlockPos origin) {
                    withDeck(helper, origin.east(1), 2, "a deck, turned", (level, top) -> {});
                }

                private static void onlyAnUncalledHelperCallsThis(GameTestHelper helper, BlockPos origin) {
                    outer(helper, origin);
                }

                private static void nothingCallsThis(GameTestHelper helper, BlockPos origin) {
                    NaniteGameTests.inLoadedArea(helper, origin, 1, () -> {});
                }
            }
            """;

    @Test
    void aHelpersParameterIsWorkedOutFromTheTestsThatCallIt() {
        // The 2026-11-19 clash went unseen this way: a helper's own parameter held the spot, so its cubes were left out.
        // The 2026-11-30 one (row n1201a-t-spot-clash) through two: a test called catching, which passed its spot on to bodyAtAShip.
        Scan scan = scan("Tests", HELPERS);
        assertEquals(List.of(
                new Spot("Tests.viaAHelper", "", "deep space", 7_000, 83, 40, 2),
                new Spot("Tests.viaAHelper", "", "deep space", 7_020, 83, 40, 2),
                new Spot("Tests.viaAHelperInItsOwnBatch", "\"own\"", "deep space", 7_005, 83, 40, 2),
                new Spot("Tests.viaTwoHelpers", "", "deep space", 9_001, 83, 0, 2),
                new Spot("Tests.viaAHelper", "", "deep space", 7_000, 80, 40, 10),
                new Spot("Tests.viaAHelper", "", "deep space", 7_020, 80, 40, 10),
                new Spot("Tests.viaAHelperInItsOwnBatch", "\"own\"", "deep space", 7_005, 80, 40, 10),
                new Spot("Tests.viaTwoHelpers", "", "deep space", 9_001, 80, 0, 10)), scan.spots());
        // The tests reach the five-parameter withDeck through the three-parameter one: a call is matched to the method of its name with as
        // many parameters, the comma in a type argument or a string splitting neither. A restart test runs alone. Outer's own "origin" is the
        // test's spot, not withDeck's parameter of the same name. The helper nothing calls leaves out its one cube, and outer's caller that
        // nothing calls is one more left out for each of withDeck's two cubes.
        assertEquals(3, scan.leftOut());
    }

    private static final String FAR_SHELLS = """
            public final class Tests {
                @GameTest(template = "empty")
                public static void farAway(GameTestHelper helper) {
                    BlockPos pos = new BlockPos(148_000, 80, 0);
                    double beyond = Config.LINK_SEAT_RANGE.get() + 200.0;
                    LinkReachGameTests.farShell(helper, pos, new Vec3(pos.getX() + beyond, 80, 0.5), (player, id) -> {
                        helper.succeed();
                    });
                }

                @GameTest(template = "empty")
                public static void nearTheFarShell(GameTestHelper helper) {
                    NaniteGameTests.inEntityTickingArea(helper, new BlockPos(%d, 80, 0), 1, () -> {});
                }
            }
            """;

    @Test
    void aFarShellsSpotIsWorkedOutFromTheConfigsDefault() {
        // The far shell tests put their shell at the seat's range plus 200, read from Config: a test placed by it failed only at run time.
        long far = 148_000 + (long) Math.floor(Double.parseDouble(configDefaults().get("LINK_SEAT_RANGE"))) + 200;
        // The far spot stands for the four chunks round it another test must not load: 64 blocks, plus the other cube's 1.
        long clear = far + 66;
        Scan scan = scan("Tests", FAR_SHELLS.formatted(clear));
        assertEquals(List.of(
                new Spot("Tests.farAway", "", "deep space", 148_000, 80, 0, 1),
                new Spot("Tests.farAway", "", "deep space", far, 80, 0, FAR_RADIUS),
                new Spot("Tests.nearTheFarShell", "", "deep space", clear, 80, 0, 1)), scan.spots());
        assertEquals(0, scan.leftOut());
        assertEquals(Set.of(), clashes(scan.spots()));
        assertEquals(Set.of("Tests.farAway (" + far + ", 80, 0) radius " + FAR_RADIUS + " and Tests.nearTheFarShell (" + (clear - 1)
                + ", 80, 0) radius 1"), clashes(scan("Tests", FAR_SHELLS.formatted(clear - 1)).spots()));
    }

    @Test
    void aConfigDefaultIsReadAsWritten() {
        String config = """
                LINK_SEAT_RANGE = BUILDER.comment("Blocks a seat reaches; a note.").defineInRange("seatRange", 1_024.0, 1.0, 9.0);
                FOLLOW = BUILDER
                        .comment("Blocks.")
                        .define("follow", 24);
                TURN = BUILDER.defineInRange("turn", com.voidreclaimer.body.BodyHeading.TURN_FACTOR, 1.0, 9.0);
                """;
        assertEquals(Map.of("LINK_SEAT_RANGE", "1_024.0", "FOLLOW", "24"), configDefaults(config));
    }

    @Test
    void localsDeclaredTogetherAreEachWorkedOut() {
        // "int X = 7_000, Y = 80, Z = 40;" read as X holding "7_000, Y = 80, Z = 40", and every spot built on Y or Z was left out.
        Map<String, String> known = new HashMap<>();
        declare(known, "X", "7_000, Y = 80, Z = new BlockPos(1, 2, 3).east(4)");
        assertEquals(Map.of("X", "7_000", "Y", "80", "Z", "new BlockPos(1, 2, 3).east(4)"), known);
    }

    @Test
    void noTwoGameTestsClearTheSameBlocks() throws IOException {
        Scan scan = everyTest(GameTestSources.folder());
        assertEquals("", String.join("\n", clashes(scan.spots())), "two GameTests clear the same blocks: give each its own spot");
    }

    @Test
    void mostSpotsAreWorkedOut() throws IOException {
        // If the tests change how they write a spot, this net must learn it, not quietly catch less.
        Scan scan = everyTest(GameTestSources.folder());
        assertTrue(scan.spots().size() >= FLOOR_SPOTS && scan.leftOut() * 4 <= scan.spots().size(),
                scan.spots().size() + " spots worked out, " + scan.leftOut() + " left out");
    }

    @Test
    void aTestInAnAreaFolderIsReadLikeOneAtTheRoot(@TempDir Path dir) throws IOException {
        // Since gametest-walk-recursive (2026-12-04) the classes may sit in area folders: a root class's clash with a nested one is seen.
        Files.writeString(dir.resolve("Tests.java"), TWO_TESTS.formatted(13, ""));
        Files.createDirectories(dir.resolve("cc"));
        Files.writeString(dir.resolve("cc/CCTests.java"), TWO_TESTS.formatted(13, "").replace("class Tests", "class CCTests"));
        Scan scan = everyTest(dir);
        assertEquals(8, scan.spots().size(), "four spots from each file, the nested one too");
        Pattern rootFirst = Pattern.compile("(^|and )Tests\\.first");
        assertTrue(clashes(scan.spots()).stream().anyMatch(clash -> clash.contains("CCTests.first") && rootFirst.matcher(clash).find()),
                "the nested class's spot clashes with the root's: " + clashes(scan.spots()));
    }
}
