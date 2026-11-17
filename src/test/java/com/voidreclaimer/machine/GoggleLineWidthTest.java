package com.voidreclaimer.machine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Every line our machines show under Create's goggles and in Jade fits in 60 characters (p1116-line-width, the owner, 2026-11-16), each
 * argument ({@code %s}, {@code %1$s}) counted as two digits: a longer line runs past a small window or stretches the whole tooltip. Every
 * such line is a {@code goggles.void_reclaimer.*} key ({@link MachineGoggles.Readout}; Jade shows the same lines), read here from the
 * generated English lang file, so this needs no game. A line meant to be long goes on {@link #LONG} with why. Run runData after changing
 * the lang provider.
 */
class GoggleLineWidthTest {
    static final int MOST = 60;
    private static final String PREFIX = "goggles.void_reclaimer.";
    /** Lines allowed past {@link #MOST}, each with why. None today. */
    private static final Map<String, String> LONG = Map.of();
    /** An argument as Minecraft's {@code TranslatableContents} reads one: {@code %s}, or {@code %2$s} by its place. */
    private static final Pattern ARGUMENT = Pattern.compile("%(\\d+\\$)?[A-Za-z]");

    /** How wide {@code text} reads: each argument as two digits, {@code %%} as the one sign it shows. */
    static int width(String text) {
        return ARGUMENT.matcher(text.replace("%%", "%")).replaceAll("00").length();
    }

    private static JsonObject lang() throws IOException {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return JsonParser.parseString(Files.readString(path.resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json"))).getAsJsonObject();
    }

    @Test
    void everyGoggleAndJadeLineFitsInSixtyCharacters() throws IOException {
        JsonObject lang = lang();
        List<String> wide = new ArrayList<>();
        int seen = 0;
        for (String key : lang.keySet()) {
            if (!key.startsWith(PREFIX)) {
                continue;
            }
            seen++;
            String text = lang.get(key).getAsString();
            if (width(text) > MOST && !LONG.containsKey(key)) {
                wide.add(key + " (" + width(text) + "): " + text);
            }
        }
        assertTrue(seen > 100, "only " + seen + " goggle lines found: has the prefix changed?");
        assertTrue(wide.isEmpty(), "goggle and Jade lines over " + MOST + " characters (an argument counts as two; shorten them, or put one on LONG with why):\n  "
                + String.join("\n  ", wide));
    }

    /** An entry on {@link #LONG} names a goggle line that is still there and still long, so the list cannot keep a pass nobody needs. */
    @Test
    void everyLongLineIsStillThereAndLong() throws IOException {
        JsonObject lang = lang();
        LONG.forEach((key, why) -> {
            assertTrue(key.startsWith(PREFIX) && lang.has(key), key + " is on LONG but is no goggle line");
            assertTrue(width(lang.get(key).getAsString()) > MOST, key + " is on LONG but fits now: take it off");
            assertTrue(!why.isBlank(), key + " is on LONG with no reason");
        });
    }

    @Test
    void anArgumentCountsAsTwoDigits() {
        assertEquals(2, width("%s"));
        assertEquals(9, width("Speed: %s"));
        assertEquals(8, width("%1$s of %2$s"));
        assertEquals(3, width("50%%"));
    }
}
