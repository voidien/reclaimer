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
 * Every Python tool test ({@code tools/test_*.py} and {@code tools/*}{@code /test_*.py}) is run by the full CI: its tool tests are the
 * lines of the "Tool tests" step of {@code .github/workflows/build.yml}, which {@code tools/ci-local.sh} reads. A tool test left off
 * that step runs only when {@code tools/verify.sh} happens to pick it, and {@code tools/test_stretch_status.py} ran nowhere at all for
 * a day (the owner, 2026-11-30, n1201a-t-tool-gaps).
 */
class ToolTestsListedTest {
    private static final Path ROOT = root();
    private static final String WORKFLOW = ".github/workflows/build.yml";
    private static final Pattern TOOL_TEST = Pattern.compile("tools/(?:[\\w-]+/)?test_\\w+\\.py");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    /**
     * The tool tests named in the "Tool tests" step's {@code run: |} block, read as {@code tools/ci-local.sh} reads it: from the step's
     * name to the next step.
     */
    static Set<String> listed(String workflow) {
        Set<String> names = new TreeSet<>();
        boolean inStep = false;
        boolean inRun = false;
        for (String line : workflow.split("\n")) {
            if (!inStep) {
                inStep = line.contains("name: Tool tests");
            } else if (!inRun) {
                inRun = line.matches(" *run: \\|\\s*");
            } else if (line.matches(" *- (name|uses):.*")) {
                break;
            } else {
                Matcher matcher = TOOL_TEST.matcher(line);
                while (matcher.find()) {
                    names.add(matcher.group());
                }
            }
        }
        return names;
    }

    /** Every Python tool test in {@code tools/} and the folders just under it, as a path from the repository's root. */
    static Set<String> onDisk() throws IOException {
        Set<String> names = new TreeSet<>();
        try (Stream<Path> files = Files.walk(ROOT.resolve("tools"), 2)) {
            for (Path file : files.toList()) {
                String name = ROOT.relativize(file).toString().replace('\\', '/');
                if (TOOL_TEST.matcher(name).matches()) {
                    names.add(name);
                }
            }
        }
        return names;
    }

    @Test
    void everyToolTestRunsInTheFullCi() throws IOException {
        Set<String> missing = new TreeSet<>(onDisk());
        missing.removeAll(listed(Files.readString(ROOT.resolve(WORKFLOW))));
        assertTrue(missing.isEmpty(), () -> missing + " not in the \"Tool tests\" step of " + WORKFLOW
                + ", so the full CI (tools/ci-local.sh) never runs them: add a line \"python3 <path>\" there, and a touches line in tools/verify.sh");
    }

    @Test
    void theStepIsReadOnlyToItsEnd() {
        String workflow = String.join("\n",
                "      - name: Build",
                "        run: python3 tools/test_before.py",
                "      - name: Tool tests (offline)",
                "        run: |",
                "          python3 tools/test_one.py",
                "          python3 tools/art/test_two.py",
                "",
                "      - name: GameTests",
                "        run: python3 tools/test_after.py");
        assertEquals(Set.of("tools/test_one.py", "tools/art/test_two.py"), listed(workflow));
    }

    @Test
    void theWalkFindsBothKinds() throws IOException {
        Set<String> found = onDisk();
        assertTrue(found.stream().anyMatch(name -> name.indexOf('/') == name.lastIndexOf('/')), "the walk found no tools/test_*.py: " + found);
        assertTrue(found.stream().anyMatch(name -> name.indexOf('/') != name.lastIndexOf('/')), "the walk found no tools/*/test_*.py: " + found);
    }
}
