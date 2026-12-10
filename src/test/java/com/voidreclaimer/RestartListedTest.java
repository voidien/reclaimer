package com.voidreclaimer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Every GameTest that spans a restart ({@code <name>BeforeRestart} and {@code <name>AfterRestart}, run by {@code tools/restart-test.sh})
 * is run by CI, and so by {@code tools/ci-local.sh}, which reads the same list: a normal GameTest run skips them (GameTestFilter), so a
 * restart test left off {@code .github/workflows/build.yml} is never run at all. The list there is the {@code restart:} job's matrix,
 * plus a {@code tools/restart-test.sh aero <name>} step for the Aeronautics suite's.
 *
 * <p>The ones whose first half ends normally (so the server stops and saves) run together in CI here, as one pair of servers a suite
 * ({@code tools/restart-batch.sh}, the list {@code tools/restart-batch.txt}). A test that ends the JVM in its first half ({@code
 * RestartTests.crash()}) cannot be in the group: it would end the group's JVM, and the others' second halves would find no saved world.
 */
class RestartListedTest {
    private static final Path ROOT = root();
    private static final String WORKFLOW = ".github/workflows/build.yml";
    private static final Pattern BEFORE = Pattern.compile("void (\\w+)BeforeRestart\\s*\\(");
    private static final Pattern AFTER = Pattern.compile("void (\\w+)AfterRestart\\s*\\(");
    private static final Pattern AERO_STEP = Pattern.compile("tools/restart-test\\.sh aero (\\w+)");
    private static final String BATCH = "tools/restart-batch.txt";
    private static final Set<String> KEYWORDS = Set.of("if", "for", "while", "switch", "catch", "synchronized", "try", "return", "new");
    private static final Pattern CALL = Pattern.compile("\\b(\\w+)\\s*\\(");
    /**
     * A save of the level's data that does not wait for the disk: {@code getDataStorage().save()} hands the writes to NeoForge's saving
     * thread, and {@code level.save(null, false, false)} likewise; a crash right after can lose them ({@code RestartTests.saveLevelData}).
     */
    private static final Pattern BARE_SAVE = Pattern.compile("getDataStorage\\(\\)\\s*\\.\\s*save\\s*\\(|\\.save\\s*\\(\\s*null\\s*,");
    /**
     * The first halves that saved bare before the check came (known issue bare-saves-in-restart-tests): each is moved to
     * {@code RestartTests.saveLevelData} on its own, checked that it still keeps what it saved, and taken off this list. A name here that no
     * longer saves bare fails the check too, so the list only shrinks.
     */
    private static final Set<String> SAVED_BARE_BEFORE = Set.of(
            "aCrateThatCameDownIsNotCaughtAgain",
            "aCrateThatCrashedBesideACatcherIsNotCaughtOnceItIsCharged",
            "aCrateThatCrashedBesideAFullCatcherIsNotCaughtOnceItHasRoom",
            "aDroneOutboxOutlivesACrash",
            "aDroneRowOutlivesACrash",
            "aFlownDroneOutlivesACrash",
            "aHopFromADroneOutlivesACrash",
            "aHopOutlivesACrash",
            "aKilledShellStaysAWreckAfterACrash",
            "aMainBodysWreckSalvagedInPartDriftsOnAfterACrash",
            "aNewerShellWinsAClash",
            "aSalvagedOldWreckIsNotDoubled",
            "aSalvagedSavedWreckIsNotDoubled",
            "aSalvagedWreckIsNotDoubledByACrash",
            "aScrappedShellStaysAWreckAfterACrash",
            "aShellTheEdgeTookStaysGoneAfterACrash",
            "aStuckDroneBodysThingsOutliveACrash",
            "anOldCopyIsRecovered",
            "anOldShellGoesAfterACrash");
    private static final Pattern CRASH_CALL = Pattern.compile("(?<![\\w.])crash\\s*\\(|\\bRestartTests\\.(crash|unloadOnly)\\s*\\(");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    /** The names of every method in the mod's source matching {@code pattern}. */
    private static Set<String> inSource(Pattern pattern) throws IOException {
        Set<String> names = new TreeSet<>();
        try (Stream<Path> files = Files.walk(ROOT.resolve("src/main/java"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                Matcher matcher = pattern.matcher(Files.readString(file));
                while (matcher.find()) {
                    names.add(matcher.group(1));
                }
            }
        }
        return names;
    }

    /** The names CI runs across a restart: the {@code restart:} job's matrix (as tools/ci-local.sh reads it), and the aero steps. */
    static Set<String> listed(String workflow) {
        Set<String> names = new TreeSet<>(matrix(workflow));
        names.addAll(aeroSteps(workflow));
        return names;
    }

    /** The main suite's tests: the {@code restart:} job's matrix. */
    static Set<String> matrix(String workflow) {
        Set<String> names = new TreeSet<>();
        boolean inRestart = false;
        for (String line : workflow.split("\n")) {
            if (line.equals("  restart:")) {
                inRestart = true;
            } else if (inRestart && line.trim().equals("steps:")) {
                inRestart = false;
            } else if (inRestart && line.matches(" *- [A-Za-z]+")) {
                names.add(line.trim().substring(2));
            }
        }
        return names;
    }

    /** The Aeronautics suite's tests: one {@code tools/restart-test.sh aero <name>} step each. */
    static Set<String> aeroSteps(String workflow) {
        Set<String> names = new TreeSet<>();
        Matcher aero = AERO_STEP.matcher(workflow);
        while (aero.find()) {
            names.add(aero.group(1));
        }
        return names;
    }

    /** The names of one suite in a batch list: lines of {@code suite name}, comments starting with a hash. */
    static Set<String> batched(String list, String suite) {
        Set<String> names = new TreeSet<>();
        for (String line : list.split("\n")) {
            String[] words = line.trim().split("\\s+");
            if (!line.trim().startsWith("#") && words.length == 2 && words[0].equals(suite)) {
                names.add(words[1]);
            }
        }
        return names;
    }

    /** The text between the braces of the method {@code name} declared in {@code source}, or null if it declares none. */
    static String body(String source, String name) {
        Matcher declaration = Pattern.compile("\\b" + Pattern.quote(name) + "\\s*\\([^;{}()]*(?:\\([^;{}()]*\\)[^;{}()]*)*\\)\\s*(?:throws [\\w., ]+)?\\{").matcher(source);
        if (!declaration.find()) {
            return null;
        }
        int depth = 0;
        for (int i = declaration.end() - 1; i < source.length(); i++) {
            char c = source.charAt(i);
            if (c == '"' || c == '\'') {
                i = endOfLiteral(source, i);
            } else if (source.startsWith("//", i)) {
                i = Math.max(source.indexOf('\n', i), i);
            } else if (source.startsWith("/*", i)) {
                i = Math.max(source.indexOf("*/", i + 2) + 1, i);
            } else {
                depth += c == '{' ? 1 : c == '}' ? -1 : 0;
                if (depth == 0) {
                    return source.substring(declaration.end(), i);
                }
            }
        }
        return source.substring(declaration.end());
    }

    /** The index of the last character of the string, text block or char literal that starts at {@code from}. */
    private static int endOfLiteral(String source, int from) {
        char quote = source.charAt(from);
        String close = source.startsWith("\"\"\"", from) ? "\"\"\"" : String.valueOf(quote);
        for (int i = from + close.length(); i < source.length(); i++) {
            if (source.charAt(i) == '\\') {
                i++;
            } else if (source.startsWith(close, i)) {
                return i + close.length() - 1;
            }
        }
        return source.length() - 1;
    }

    /**
     * Whether the method {@code name} of {@code source} ends the JVM ({@code RestartTests.crash()}), itself or through a method of the same
     * file that it calls, however deep. A half that does so cannot be in a batch.
     */
    static boolean crashes(String source, String name) {
        return reaches(source, name, CRASH_CALL);
    }

    /** Whether {@code name}'s body, or a method of the same file it calls on the way, saves the level's data without waiting for it. */
    static boolean savesBare(String source, String name) {
        return reaches(source, name, BARE_SAVE);
    }

    /** Whether {@code name}'s body, or any method of the same file it calls on the way down, has a match of {@code pattern}. */
    static boolean reaches(String source, String name, Pattern pattern) {
        Set<String> seen = new HashSet<>();
        Deque<String> todo = new ArrayDeque<>();
        todo.push(name);
        while (!todo.isEmpty()) {
            String next = todo.pop();
            String body = KEYWORDS.contains(next) || !seen.add(next) ? null : body(source, next);
            if (body == null) {
                continue;
            }
            if (pattern.matcher(body).find()) {
                return true;
            }
            Matcher call = CALL.matcher(body);
            while (call.find()) {
                todo.push(call.group(1));
            }
        }
        return false;
    }

    private static String workflow() throws IOException {
        return Files.readString(ROOT.resolve(WORKFLOW));
    }

    @Test
    void everyRestartTestIsRunByCi() throws IOException {
        Set<String> missing = new TreeSet<>(inSource(BEFORE));
        missing.removeAll(listed(workflow()));
        assertTrue(missing.isEmpty(), "restart tests no CI job runs (add each to the restart: matrix in " + WORKFLOW + "): " + missing);
    }

    @Test
    void everyListedRestartTestExists() throws IOException {
        Set<String> before = inSource(BEFORE);
        Set<String> stale = new TreeSet<>(listed(workflow()));
        stale.removeAll(before);
        assertTrue(stale.isEmpty(), "listed in " + WORKFLOW + " with no <name>BeforeRestart test: " + stale);
    }

    @Test
    void everyRestartTestHasBothHalves() throws IOException {
        assertEquals(inSource(BEFORE), inSource(AFTER), "a restart test needs both <name>BeforeRestart and <name>AfterRestart");
    }

    private static String batchList() throws IOException {
        return Files.readString(ROOT.resolve(BATCH));
    }

    @Test
    void everyBatchedTestIsInItsSuitesWorkflowList() throws IOException {
        Set<String> main = new TreeSet<>(batched(batchList(), "main"));
        main.removeAll(matrix(workflow()));
        Set<String> aero = new TreeSet<>(batched(batchList(), "aero"));
        aero.removeAll(aeroSteps(workflow()));
        assertTrue(main.isEmpty() && aero.isEmpty(), BATCH + " names tests " + WORKFLOW + " does not run in that suite (main " + main + ", aero " + aero + ")");
    }

    @Test
    void everyLineOfTheBatchListIsASuiteAndAName() throws IOException {
        for (String line : batchList().split("\n")) {
            String[] words = line.trim().split("\\s+");
            assertTrue(line.isBlank() || line.trim().startsWith("#") || words.length == 2 && (words[0].equals("main") || words[0].equals("aero")),
                    BATCH + ": a line is 'main name' or 'aero name' (tools/restart-batch.sh and tools/ci-lanes.sh skip any other): " + line);
        }
    }

    @Test
    void noBatchedTestEndsTheServerInItsFirstHalf() throws IOException {
        Set<String> inBatch = new TreeSet<>(batched(batchList(), "main"));
        inBatch.addAll(batched(batchList(), "aero"));
        Set<String> crashing = new TreeSet<>();
        Set<String> found = new TreeSet<>();
        try (Stream<Path> files = Files.walk(ROOT.resolve("src/main/java"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String source = Files.readString(file);
                for (String name : inBatch) {
                    if (source.contains("void " + name + "BeforeRestart(")) {
                        found.add(name);
                        if (crashes(source, name + "BeforeRestart")) {
                            crashing.add(name);
                        }
                    }
                }
            }
        }
        assertEquals(inBatch, found, "listed in " + BATCH + " with no <name>BeforeRestart test");
        assertTrue(crashing.isEmpty(), "in " + BATCH + ", and their first half ends the JVM with RestartTests.crash(), which would end the group's server: take them out of it " + crashing);
    }

    /**
     * A first half saves the level's data with {@code RestartTests.saveLevelData}, which waits for the disk, never with a bare
     * {@code getDataStorage().save()} or {@code level.save(null, false, false)}, whose writes a crash right after can lose (the owner's
     * "Build it" on n1209n-idea-bare-save-check; restart-save-waits).
     */
    @Test
    void noFirstHalfSavesTheLevelsDataWithoutWaiting() throws IOException {
        Set<String> bare = new TreeSet<>();
        try (Stream<Path> files = Files.walk(ROOT.resolve("src/main/java"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String source = Files.readString(file);
                Matcher before = BEFORE.matcher(source);
                while (before.find()) {
                    if (savesBare(source, before.group(1) + "BeforeRestart")) {
                        bare.add(before.group(1));
                    }
                }
            }
        }
        Set<String> added = new TreeSet<>(bare);
        added.removeAll(SAVED_BARE_BEFORE);
        assertTrue(added.isEmpty(), "their first half saves the level's data without waiting for the disk: use RestartTests.saveLevelData(level) " + added);
        Set<String> moved = new TreeSet<>(SAVED_BARE_BEFORE);
        moved.removeAll(bare);
        assertTrue(moved.isEmpty(), "no longer save bare (or are gone): take them off SAVED_BARE_BEFORE " + moved);
    }

    @Test
    void theBareSaveReaderFindsOneOnTheWay() {
        String source = """
                class T {
                    void aBeforeRestart(Helper h) { level.getDataStorage().save(); RestartTests.crash(); }
                    void bBeforeRestart(Helper h) { RestartTests.saveLevelData(level); RestartTests.crash(); }
                    void cBeforeRestart(Helper h) { keep(h); }
                    void dBeforeRestart(Helper h) { player.save(tag); }
                    private void keep(Helper h) { level.save(null, false, false); }
                }
                """;
        assertTrue(savesBare(source, "aBeforeRestart"), "getDataStorage().save() in the method");
        assertFalse(savesBare(source, "bBeforeRestart"), "RestartTests.saveLevelData, which waits");
        assertTrue(savesBare(source, "cBeforeRestart"), "level.save(null, false, false) one call down");
        assertFalse(savesBare(source, "dBeforeRestart"), "an entity's save, which is not the level's");
    }

    @Test
    void theCrashReaderFindsACrashOnTheWay() {
        String source = """
                class T {
                    void aBeforeRestart(Helper h) { prepare(h); h.go(() -> { RestartTests.crash(); }); }
                    void bBeforeRestart(Helper h) { prepare(h); save(h); }
                    void cBeforeRestart(Helper h) { viaHelper(h); }
                    void dBeforeRestart(Helper h) { RestartTests.crash(); }
                    void fBeforeRestart(Helper h) { RestartTests.unloadOnly(h, h.startSequence(), level, chunk).thenSucceed(); }
                    private void prepare(Helper h) { h.set(1); }
                    private void save(Helper h) { h.save("a { b"); }
                    private void viaHelper(Helper h) { deeper(h); }
                    private void deeper(Helper h) throws Exception { RestartTests.crash(); }
                }
                """;
        assertTrue(crashes(source, "aBeforeRestart"), "a crash in a lambda of the method");
        assertFalse(crashes(source, "bBeforeRestart"), "a method that crashes nowhere on its way");
        assertTrue(crashes(source, "cBeforeRestart"), "a crash two calls down, in the same file");
        assertTrue(crashes(source, "dBeforeRestart"), "a crash in the method itself");
        assertFalse(crashes(source, "eBeforeRestart"), "a method the file does not declare");
        assertTrue(crashes(source, "fBeforeRestart"), "RestartTests.unloadOnly, which ends in a crash");
    }

    @Test
    void theBatchListIsRead() throws IOException {
        // A change to the list's layout that the reader no longer follows would pass the checks above with an empty list.
        assertTrue(batched(batchList(), "main").size() >= 5 && batched(batchList(), "aero").size() >= 2,
                "the restart tests read from " + BATCH + ": " + batched(batchList(), "main") + " " + batched(batchList(), "aero"));
    }

    @Test
    void theListIsRead() throws IOException {
        // A change to the workflow's layout that the reader no longer follows would pass the checks above with an empty list.
        Set<String> listed = listed(workflow());
        assertTrue(listed.size() >= 20 && listed.contains("aCrashKeepsOnlyWhatWasSaved") && listed.contains("aHeldShipLoadsItself"),
                "the restart tests read from " + WORKFLOW + ": " + listed);
    }
}
