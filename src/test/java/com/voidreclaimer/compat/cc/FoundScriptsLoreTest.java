package com.voidreclaimer.compat.cc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.relic.FoundScripts;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * The lore of the old scripts (CC track, item 11: "the lore lives in the code: comments and notes by the AI that wrote it, matching the wreck it
 * came from"). Each script is saved with one log of the archive, and its header says so in the writer's own voice, naming the log by its title. A
 * log renamed or renumbered, or a script moved to another log's folder, would leave a program whose story belongs to a different wreck, and no
 * player-facing test would notice. This reads each file's first lines against the log it ships with (its kind and order from the data folder,
 * the title from {@code Milestones} and the lang provider), as {@link FoundScriptsShippedTest} reads each program against the peripherals.
 */
class FoundScriptsLoreTest {
    private static final Path ROOT = root();
    private static final String SCRIPTS = "src/main/resources/data/void_reclaimer/found_scripts/";
    private static final Pattern SAVED_WITH = Pattern.compile("^-- Saved with the log called \"([^\"]+)\"");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private static String read(String file) throws IOException {
        return Files.readString(ROOT.resolve(file));
    }

    /** Every log with a place in a kind's story: "ship 6" is "Last Burn". Read from the source, the milestone calls and the English names beside them. */
    private static Map<String, String> logTitles() throws IOException {
        Map<String, String> names = new HashMap<>();
        Matcher lang = Pattern.compile("add\\(\"milestone\\.void_reclaimer\\.relic_log_(\\w+)\", \"([^\"]+)\"\\)").matcher(read("src/main/java/com/voidreclaimer/datagen/ModLangProvider.java"));
        while (lang.find()) {
            names.put(lang.group(1), lang.group(2));
        }
        Map<String, String> titles = new HashMap<>();
        Matcher logs = Pattern.compile("relicLog\\(map, \"(\\w+)\", Relics\\.(\\w+), (\\d+)\\)").matcher(read("src/main/java/com/voidreclaimer/replicator/Milestones.java"));
        while (logs.find()) {
            String title = names.get(logs.group(1));
            assertTrue(title != null, "the log " + logs.group(1) + " has an English title in the lang provider");
            titles.put(logs.group(2).toLowerCase() + " " + logs.group(3), title);
        }
        return titles;
    }

    private static List<Path> scripts() throws IOException {
        try (Stream<Path> walk = Files.walk(ROOT.resolve(SCRIPTS))) {
            return walk.filter(Files::isRegularFile).sorted().toList();
        }
    }

    @Test
    void theLogTitlesAreFoundInTheSource() throws IOException {
        Map<String, String> titles = logTitles();
        assertEquals("The Count", titles.get("ship 1"));
        assertEquals("Last Burn", titles.get("ship 6"));
        assertEquals("Watch", titles.get("mind 3"), "the lang provider calls the third mind's log \"Watch\"");
    }

    @Test
    void everyScriptIsSavedWithTheLogOfItsFolderAndSaysSoInItsFirstLines() throws IOException {
        Map<String, String> titles = logTitles();
        for (Path file : scripts()) {
            String relative = ROOT.resolve(SCRIPTS).relativize(file).toString().replace('\\', '/');
            FoundScripts.Script script = FoundScripts.parse(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "found_scripts/" + relative)).orElseThrow();
            String log = titles.get(script.kind().getPath() + " " + script.order());
            assertTrue(log != null, relative + " sits in a folder that is no log of the archive: " + script.kind() + " " + script.order());
            List<String> lines = Files.readAllLines(file);
            String name = file.getFileName().toString().replaceFirst("\\.lua$", "");
            assertEquals("-- " + name, lines.get(0), relative + " opens with its own name");
            assertEquals("--", lines.get(1), relative + " leaves a line after its name");
            Matcher saved = SAVED_WITH.matcher(lines.get(2));
            assertTrue(saved.find(), relative + " says in its third line which log it was saved with: " + lines.get(2));
            assertEquals(log, saved.group(1), relative + " names the log of its folder");
        }
    }
}
