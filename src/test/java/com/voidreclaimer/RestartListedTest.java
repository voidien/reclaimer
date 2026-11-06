package com.voidreclaimer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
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
 */
class RestartListedTest {
    private static final Path ROOT = root();
    private static final String WORKFLOW = ".github/workflows/build.yml";
    private static final Pattern BEFORE = Pattern.compile("void (\\w+)BeforeRestart\\s*\\(");
    private static final Pattern AFTER = Pattern.compile("void (\\w+)AfterRestart\\s*\\(");
    private static final Pattern AERO_STEP = Pattern.compile("tools/restart-test\\.sh aero (\\w+)");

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
        Matcher aero = AERO_STEP.matcher(workflow);
        while (aero.find()) {
            names.add(aero.group(1));
        }
        return names;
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

    @Test
    void theListIsRead() throws IOException {
        // A change to the workflow's layout that the reader no longer follows would pass the checks above with an empty list.
        Set<String> listed = listed(workflow());
        assertTrue(listed.size() >= 20 && listed.contains("aCrashKeepsOnlyWhatWasSaved") && listed.contains("aHeldShipLoadsItself"),
                "the restart tests read from " + WORKFLOW + ": " + listed);
    }
}
