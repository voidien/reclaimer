package com.voidreclaimer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Game code that writes a level's saved data on purpose goes through {@code Links.saveLevelDataNow}, which waits for the disk:
 * {@code getDataStorage().save()} alone, or {@code level.save(null, ...)}, only hands the writes to NeoForge's saving thread, and a crash
 * right after loses them (the railgun shot review's finding, twice; backlog {@code t1128a-saves-util}). The GameTests are left out: their
 * restart halves are held to {@code RestartTests.saveLevelData} by {@link RestartListedTest}, and their other saves test a save itself.
 */
class GameSaveWaitsTest {
    private static final Path ROOT = root();
    private static final Path MAIN = ROOT.resolve("src/main/java/com/voidreclaimer");
    /** The same bare saves {@link RestartListedTest} looks for. */
    private static final Pattern BARE_SAVE = Pattern.compile("getDataStorage\\(\\)\\s*\\.\\s*save\\s*\\(|\\.save\\s*\\(\\s*null\\s*,");
    /** The one place a bare save is right: the helper itself, which waits for the saving thread on the next line. */
    private static final String HELPER = "link/Links.java";
    private static final String WAIT = "IOUtilities.waitUntilIOWorkerComplete()";

    @Test
    void gameCodeSavesLevelDataOnlyThroughTheHelperThatWaits() throws IOException {
        List<String> bare = new ArrayList<>();
        List<Path> files;
        try (Stream<Path> walk = Files.walk(MAIN)) {
            files = walk.filter(path -> path.toString().endsWith(".java")).filter(path -> !MAIN.relativize(path).startsWith("gametest")).toList();
        }
        for (Path file : files) {
            String name = MAIN.relativize(file).toString().replace('\\', '/');
            List<String> lines = Files.readAllLines(file);
            for (int i = 0; i < lines.size(); i++) {
                String line = code(lines.get(i));
                if (!BARE_SAVE.matcher(line).find()) {
                    continue;
                }
                boolean waits = name.equals(HELPER) && i + 1 < lines.size() && lines.get(i + 1).contains(WAIT);
                if (!waits) {
                    bare.add(name + ":" + (i + 1) + ": " + line.strip());
                }
            }
        }
        assertEquals(List.of(), bare, "a save of the level's data that does not wait for the disk: call Links.saveLevelDataNow instead");
    }

    @Test
    void theHelperStillWaitsForTheDisk() throws IOException {
        String helper = Files.readString(MAIN.resolve(HELPER));
        assertTrue(Pattern.compile("getDataStorage\\(\\)\\.save\\(\\);\\s*\\n\\s*net\\.neoforged\\.neoforge\\.common\\." + Pattern.quote(WAIT)).matcher(helper).find(),
                "Links.saveLevelDataNow saves and then waits for NeoForge's saving thread");
    }

    /** The line without a line comment and outside a Javadoc or block comment's own lines (which name the bare call to warn of it). */
    private static String code(String line) {
        String stripped = line.strip();
        if (stripped.startsWith("*") || stripped.startsWith("/*") || stripped.startsWith("//")) {
            return "";
        }
        int comment = line.indexOf("//");
        return comment >= 0 ? line.substring(0, comment) : line;
    }

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }
}
