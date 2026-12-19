package com.voidreclaimer.gametest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The test hooks ship in the mod's jar (n1201a-r-tests-in-jar: the tests move out of it before the first public release), so each must
 * stay off in a normal game: a dedicated or integrated server that is no GameTest server and was given no test property. Several hook
 * classes every such game runs: {@code ChunkMap.save}, which a hook can cancel, {@code ServerChunkCache.pollTask},
 * {@code LevelChunk.isTicking} and {@code MinecraftServer.stopServer}.
 *
 * <p>The hooks are found by a rule, not a list, so a new one cannot slip past: a hook is a mixin of the mod that reaches the GameTest code
 * ({@code com.voidreclaimer.gametest}) or the GameTest framework. A hook on a framework class acts only where tests run. A hook on any
 * other class checks, in each of its handlers, for the GameTest server or asks the GameTest code, and everything that code answers here,
 * in a JVM with no test property, must be off: false, 0, empty or null, for every input tried.
 */
class TestHooksOffInANormalGameTest {
    /** Where the GameTest framework lives: Minecraft's runner and NeoForge's hooks, which add tests only where they are enabled. */
    private static final List<String> FRAMEWORK = List.of("net.minecraft.gametest.", "net.neoforged.neoforge.gametest.");
    private static final String TEST_CODE = "com.voidreclaimer.gametest.";
    private static final Pattern TEST_PROPERTY = Pattern.compile("\"(void_reclaimer\\.gametest\\w*)\"");
    private static final Pattern IMPORT = Pattern.compile("(?m)^import\\s+([\\w.]+)\\.(\\w+)\\s*;");
    private static final Pattern MIXIN = Pattern.compile("@Mixin\\s*\\(([^)]*)\\)");
    /** The annotations of Mixin's injection package that mark no handler. Its others, MixinExtras' injectors and @Overwrite do. */
    private static final Set<String> NOT_INJECTORS = Set.of("At", "Slice", "Constant", "Coerce", "Group", "Desc");
    /** Ticks tried on a gate that takes one: more than any chunk delay a run has asked for. */
    private static final int TICKS = 240;

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private static String code(Path file) throws IOException {
        // Without comments: a doc comment that names the test code is no hook.
        return Files.readString(file).replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("(?m)//.*$", "");
    }

    @Test
    void noTestPropertyIsSetHere() throws IOException {
        Set<String> properties = new TreeSet<>();
        try (Stream<Path> files = Files.walk(root().resolve("src/main/java"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                Matcher matcher = TEST_PROPERTY.matcher(Files.readString(file));
                while (matcher.find()) {
                    properties.add(matcher.group(1));
                }
            }
        }
        assertTrue(properties.contains(GameTestFilter.SKIP_SAVES_PROPERTY), "the test properties are found: " + properties);
        for (String property : properties) {
            // This JVM stands in for a player's game below: one with a test property set would check nothing.
            assertNull(System.getProperty(property), "a test property set in the unit tests' JVM: " + property);
        }
    }

    @Test
    void onlyAGameTestServerRunIsGivenATestProperty() throws IOException {
        String gradle = Files.readString(root().resolve("build.gradle"));
        int runs = gradle.indexOf("    runs {");
        assertTrue(runs >= 0, "build.gradle's runs block");
        int open = gradle.indexOf('{', runs);
        int end = closing(gradle, open);
        int at = open + 1;
        int checked = 0;
        while (true) {
            int start = gradle.indexOf('{', at);
            if (start < 0 || start > end) {
                break;
            }
            int stop = closing(gradle, start);
            String name = gradle.substring(gradle.lastIndexOf('\n', start) + 1, start).strip();
            String run = gradle.substring(start, stop);
            if (run.contains("void_reclaimer.gametest")) {
                assertTrue(run.contains("type = 'gameTestServer'"), "the run '" + name + "' sets a test property but is no GameTest server");
                checked++;
            }
            at = stop + 1;
        }
        assertTrue(checked > 0, "no run sets a test property: has build.gradle's layout changed?");
    }

    private static int closing(String text, int open) {
        int depth = 0;
        for (int i = open; i < text.length(); i++) {
            if (text.charAt(i) == '{') {
                depth++;
            } else if (text.charAt(i) == '}' && --depth == 0) {
                return i;
            }
        }
        throw new IllegalStateException("no closing brace for the one at " + open);
    }

    /** Every mixin of the mod's mixin configs, by name, with its source file. */
    private static Map<String, Path> mixins() throws IOException {
        Map<String, Path> mixins = new TreeMap<>();
        Pattern list = Pattern.compile("\"(?:mixins|client|server)\"\\s*:\\s*\\[([^\\]]*)\\]");
        Pattern name = Pattern.compile("\"([\\w.$]+)\"");
        try (Stream<Path> configs = Files.list(root().resolve("src/main/resources"))) {
            for (Path config : configs.filter(path -> path.toString().endsWith(".mixins.json")).toList()) {
                String json = Files.readString(config);
                Matcher pkg = Pattern.compile("\"package\"\\s*:\\s*\"([\\w.]+)\"").matcher(json);
                assertTrue(pkg.find(), "the package of " + config.getFileName());
                Matcher lists = list.matcher(json);
                while (lists.find()) {
                    Matcher names = name.matcher(lists.group(1));
                    while (names.find()) {
                        String mixin = names.group(1);
                        mixins.put(mixin, root().resolve("src/main/java")
                                .resolve((pkg.group(1) + "." + mixin).replace('.', '/') + ".java"));
                    }
                }
            }
        }
        return mixins;
    }

    private static boolean reachesTests(String code) {
        return code.contains(TEST_CODE) || FRAMEWORK.stream().anyMatch(code::contains);
    }

    /** The mixins that reach the GameTest code or framework. */
    private static Map<String, String> hooks() throws IOException {
        Map<String, String> hooks = new TreeMap<>();
        for (Map.Entry<String, Path> mixin : mixins().entrySet()) {
            String code = code(mixin.getValue());
            if (reachesTests(code)) {
                hooks.put(mixin.getKey(), code);
            }
        }
        return hooks;
    }

    @Test
    void everyHookIsFoundAndNamedSo() throws IOException {
        Set<String> hooks = hooks().keySet();
        Set<String> named = new TreeSet<>();
        for (String mixin : mixins().keySet()) {
            if (mixin.substring(mixin.lastIndexOf('.') + 1).startsWith("GameTest")) {
                named.add(mixin);
            }
        }
        assertTrue(hooks.contains("GameTestChunkSaveMixin"), "the rule finds the hook that can cancel a chunk save: " + hooks);
        // Both ways: a GameTest* mixin the rule misses is a hole in the rule, and a hook named otherwise is easy to miss in a review.
        assertEquals(named, hooks, "the mixins named GameTest* and the mixins that reach the GameTest code or framework");
    }

    @Test
    void noOtherGameCodeReachesTheTestCode() throws IOException {
        Path main = root().resolve("src/main/java");
        Path tests = main.resolve("com/voidreclaimer/gametest");
        Collection<Path> hooks = new ArrayList<>();
        Set<String> named = hooks().keySet();
        for (Map.Entry<String, Path> mixin : mixins().entrySet()) {
            if (named.contains(mixin.getKey())) {
                hooks.add(mixin.getValue());
            }
        }
        Set<String> reaching = new TreeSet<>();
        try (Stream<Path> files = Files.walk(main)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (!file.startsWith(tests) && !hooks.contains(file) && code(file).contains(TEST_CODE)) {
                    reaching.add(main.relativize(file).toString());
                }
            }
        }
        // Only a hook, checked below, may call into the GameTest code from the game's own.
        assertEquals(Set.of(), reaching, "game code outside the GameTest package and its hooks that uses the GameTest code");
    }

    @Test
    void everyHookIsOffInANormalGame() throws IOException {
        List<String> failures = new ArrayList<>();
        int onGameClasses = 0;
        for (Map.Entry<String, String> hook : hooks().entrySet()) {
            String name = hook.getKey();
            String code = hook.getValue();
            Map<String, String> imports = imports(code);
            List<String> targets = targets(code, imports);
            if (targets.isEmpty()) {
                failures.add(name + ": no @Mixin target found");
                continue;
            }
            if (targets.stream().allMatch(TestHooksOffInANormalGameTest::inFramework)) {
                continue; // a class of the GameTest framework runs only where tests run
            }
            onGameClasses++;
            List<String> handlers = handlers(code, imports);
            if (handlers.isEmpty()) {
                failures.add(name + ": a hook on " + targets + " with no handler this test knows: teach it the injector");
            }
            for (String handler : handlers) {
                String first = handler.lines().findFirst().orElse("").strip();
                boolean gated = false;
                Matcher check = Pattern.compile("instanceof\\s+(\\w+)").matcher(handler);
                while (check.find()) {
                    gated |= inFramework(imports.getOrDefault(check.group(1), ""));
                }
                Matcher call = Pattern.compile("\\b(\\w+)\\.(\\w+)\\s*\\(").matcher(handler);
                while (call.find()) {
                    String type = imports.get(call.group(1));
                    if (type != null && type.startsWith(TEST_CODE)) {
                        gated = true;
                        offEverywhere(name, type, call.group(2), failures);
                    }
                }
                if (!gated) {
                    failures.add(name + ": a handler on " + targets + " that neither checks for the GameTest server nor asks the GameTest code: "
                            + first);
                }
            }
        }
        assertTrue(onGameClasses > 0, "no hook on a class a normal game runs: has the rule stopped finding them?");
        assertEquals(List.of(), failures, "test hooks that could act in a normal game");
    }

    private static boolean inFramework(String type) {
        return FRAMEWORK.stream().anyMatch(type::startsWith);
    }

    private static Map<String, String> imports(String code) {
        Map<String, String> imports = new HashMap<>();
        Matcher matcher = IMPORT.matcher(code);
        while (matcher.find()) {
            imports.put(matcher.group(2), matcher.group(1) + "." + matcher.group(2));
        }
        return imports;
    }

    /** The classes a mixin targets, fully named where an import says; a name no import gives counts as a class the game runs. */
    private static List<String> targets(String code, Map<String, String> imports) {
        List<String> targets = new ArrayList<>();
        Matcher mixin = MIXIN.matcher(code);
        if (mixin.find()) {
            Matcher classes = Pattern.compile("(\\w+)\\.class").matcher(mixin.group(1));
            while (classes.find()) {
                targets.add(imports.getOrDefault(classes.group(1), classes.group(1)));
            }
            Matcher strings = Pattern.compile("\"([\\w.$/]+)\"").matcher(mixin.group(1));
            while (strings.find()) {
                targets.add(strings.group(1).replace('/', '.'));
            }
        }
        return targets;
    }

    /** Each handler's text, from its injector annotation to the next one. */
    private static List<String> handlers(String code, Map<String, String> imports) {
        Set<String> injectors = new TreeSet<>();
        imports.forEach((simple, type) -> {
            String pkg = type.substring(0, type.lastIndexOf('.'));
            if (pkg.equals("org.spongepowered.asm.mixin.injection") && !NOT_INJECTORS.contains(simple)
                    || pkg.startsWith("com.llamalad7.mixinextras.injector")
                    || type.equals("org.spongepowered.asm.mixin.Overwrite")) {
                injectors.add(simple);
            }
        });
        List<String> handlers = new ArrayList<>();
        if (injectors.isEmpty()) {
            return handlers;
        }
        Matcher at = Pattern.compile("@(" + String.join("|", injectors) + ")\\b").matcher(code);
        List<Integer> starts = new ArrayList<>();
        while (at.find()) {
            starts.add(at.start());
        }
        for (int i = 0; i < starts.size(); i++) {
            handlers.add(code.substring(starts.get(i), i + 1 < starts.size() ? starts.get(i + 1) : code.length()));
        }
        return handlers;
    }

    /** Calls every public static {@code method} of the GameTest class {@code type} with every input tried, and notes each answer not off. */
    private static void offEverywhere(String hook, String type, String method, List<String> failures) {
        Class<?> owner;
        try {
            owner = Class.forName(type);
        } catch (ClassNotFoundException | LinkageError e) {
            failures.add(hook + ": " + type + " can't be loaded here to ask " + method + ": " + e);
            return;
        }
        List<Method> overloads = Stream.of(owner.getMethods())
                .filter(each -> each.getName().equals(method) && Modifier.isStatic(each.getModifiers()))
                .toList();
        if (overloads.isEmpty()) {
            failures.add(hook + ": " + owner.getSimpleName() + "." + method + " is no public static method this test can ask");
        }
        for (Method each : overloads) {
            List<Object[]> inputs = inputs(each.getParameterTypes());
            if (inputs == null) {
                failures.add(hook + ": " + owner.getSimpleName() + "." + method + " takes inputs this test can't make: "
                        + List.of(each.getParameterTypes()) + "; teach it");
                continue;
            }
            for (Object[] args : inputs) {
                Object answer;
                try {
                    answer = each.invoke(null, args);
                } catch (IllegalAccessException | InvocationTargetException e) {
                    failures.add(hook + ": " + owner.getSimpleName() + "." + method + List.of(args) + " threw " + e.getCause());
                    break;
                }
                if (!off(answer)) {
                    failures.add(hook + ": " + owner.getSimpleName() + "." + method + List.of(args) + " is " + answer
                            + " in a JVM with no test property");
                    break;
                }
            }
        }
    }

    /** Every input tried: both of a flag, ticks 0 to {@value #TICKS} of a number, none (null) for a game or test object; null for a type this test can't make. */
    private static List<Object[]> inputs(Class<?>[] types) {
        List<Object[]> inputs = new ArrayList<>();
        inputs.add(new Object[0]);
        for (Class<?> type : types) {
            List<Object> values = new ArrayList<>();
            if (type == boolean.class) {
                values.addAll(List.of(false, true));
            } else if (type == int.class) {
                for (int tick = 0; tick < TICKS; tick++) {
                    values.add(tick);
                }
            } else if (type == long.class) {
                for (long tick = 0; tick < TICKS; tick++) {
                    values.add(tick);
                }
            } else if (type.getName().startsWith("net.minecraft.") || type.getName().startsWith(TEST_CODE)) {
                // A game object or a test type (the level's DistanceManager, a Ticket, a TestTickets.Change): none, as a hook that
                // only reports what it saw is handed, and with nothing asked for it must do nothing (TestTickets.seen).
                values.add(null);
            } else {
                return null;
            }
            List<Object[]> longer = new ArrayList<>();
            for (Object[] start : inputs) {
                for (Object value : values) {
                    Object[] next = Arrays.copyOf(start, start.length + 1);
                    next[start.length] = value;
                    longer.add(next);
                }
            }
            inputs = longer;
        }
        return inputs;
    }

    private static boolean off(Object answer) {
        return answer == null
                || Boolean.FALSE.equals(answer)
                || answer instanceof Number number && number.doubleValue() == 0
                || answer instanceof Optional<?> optional && optional.isEmpty()
                || answer instanceof OptionalInt optional && optional.isEmpty()
                || answer instanceof OptionalLong optional && optional.isEmpty()
                || answer instanceof OptionalDouble optional && optional.isEmpty()
                || answer instanceof Collection<?> collection && collection.isEmpty();
    }

    @Test
    void theChunkSaveHookIsOffForEveryChunk() {
        // The hook the audit found least covered: whatever the chunk, a normal game saves it.
        assertFalse(GameTestFilter.skipsChunkSave(true, 0L), "a whole chunk");
        assertFalse(GameTestFilter.skipsChunkSave(false, 0L), "a chunk still being generated");
        assertFalse(GameTestFilter.isTestRun(), "a normal game is no test run");
    }
}
