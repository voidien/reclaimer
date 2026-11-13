package com.voidreclaimer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Every translation key of ours that the code names in full, as in {@code Component.translatable("toast.void_reclaimer.logs")}, is in the English lang
 * file: a key that is not shows as itself, raw, to the player (First Green's log did, the first time a player healed a sector). A key built by joining
 * (a prefix and an id) is not a full name here, and the registries whose texts come from an id are checked on their own ({@code MilestoneTextTest}). Reads
 * the source and the generated lang file, so it needs no game; run runData after changing the lang provider.
 */
class TranslationKeysTest {
    private static final Path ROOT = root();
    private static final Pattern CALL = Pattern.compile("\\btranslatable\\s*\\(\\s*\"([A-Za-z0-9_.\\-]+)\"\\s*[,)]");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    @Test
    void everyKeyOfOursTheCodeNamesIsTranslated() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(ROOT.resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json"))).getAsJsonObject();
        List<String> missing = new ArrayList<>();
        int seen = 0;
        try (Stream<Path> files = Files.walk(ROOT.resolve("src/main/java"))) {
            // The lang provider is where the keys are written, not where they are used.
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).filter(path -> !path.toString().contains("/datagen/")).sorted().toList()) {
                List<String> lines = Files.readAllLines(file);
                for (int i = 0; i < lines.size(); i++) {
                    String line = lines.get(i).stripLeading();
                    if (line.startsWith("*") || line.startsWith("//") || line.startsWith("/*")) {
                        continue;
                    }
                    Matcher call = CALL.matcher(line);
                    while (call.find()) {
                        String key = call.group(1);
                        if (key.contains("void_reclaimer")) {
                            seen++;
                            if (!lang.has(key)) {
                                missing.add(key + " (" + ROOT.relativize(file) + ":" + (i + 1) + ")");
                            }
                        }
                    }
                }
            }
        }
        assertTrue(seen > 300, "the scan found only " + seen + " keys, so it has stopped working");
        assertEquals(List.of(), missing, "translation keys the code names that are not in en_us.json, so a player would read them raw");
    }
}
