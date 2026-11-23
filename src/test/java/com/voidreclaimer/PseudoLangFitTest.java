package com.voidreclaimer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * The lines whose width is pinned and that have no room to grow (idea t1122b-pseudo-lang-check). {@code docs/design/ui.md} says every string
 * has 40% room to grow, since a translation is often that long, and the test client's pseudo-language ({@code tools/client-test/pseudo_locale.py})
 * stretches every line of ours by that much to look at it. A look sees only what a screen shows; this reads the lang file for the three families
 * of lines the tests pin to a width (the goggles and Jade lines of {@code GoggleLineWidthTest} at 60, the block and item tooltips at 170, each
 * argument two characters) and writes, to {@code build/reports/pseudo-lang-tight.txt}, every one that the stretch would push past its width.
 * It does not fail on them: most are already near their pin, and a translation may wrap or be shortened; the list says which lines a
 * player's language will meet first. What it does fail on is the rule itself drifting from the tool's, and a family going missing.
 */
class PseudoLangFitTest {
    /** The tool's growth: each run of text between the format marks is this much longer (rounded up). */
    static final double GROW = 0.4;
    /** A Java format mark as the tool reads one: {@code %s}, {@code %1$s}, {@code %%}, {@code %-5.2f}. */
    private static final Pattern MARK = Pattern.compile("%(?:\\d+\\$)?[-#+ 0,(]*\\d*(?:\\.\\d+)?[a-zA-Z%]");

    /** One run of {@code n} characters, as long as the tool makes it. */
    static int grow(int n) {
        return n + (int) Math.ceil(n * GROW);
    }

    /** How wide the pseudo-language's version of {@code text} reads: its runs of text 40% longer, each format mark two characters ({@code %%} one). */
    static int grownWidth(String text) {
        Matcher marks = MARK.matcher(text);
        int width = 0;
        int last = 0;
        while (marks.find()) {
            width += grow(marks.start() - last) + (marks.group().equals("%%") ? 1 : 2);
            last = marks.end();
        }
        return width + grow(text.length() - last);
    }

    /** A family of lines pinned to a width: its name, the width, and which keys belong to it. */
    record Family(String name, int pin, Predicate<String> keys) {}

    static final List<Family> FAMILIES = List.of(
            new Family("goggles and Jade lines", 60, key -> key.startsWith("goggles.void_reclaimer.")),
            new Family("block item tooltips", 170, key -> key.startsWith("block.void_reclaimer.") && key.endsWith(".tooltip")),
            new Family("item tooltips", 170, key -> key.startsWith("item.void_reclaimer.") && key.endsWith(".tooltip")));

    /** The keys of {@code family} in {@code lang} whose line, grown, is wider than the pin, with that width, in key order. */
    static Map<String, Integer> tight(Map<String, String> lang, Family family) {
        Map<String, Integer> tight = new TreeMap<>();
        lang.forEach((key, text) -> {
            if (family.keys().test(key) && grownWidth(text) > family.pin()) {
                tight.put(key, grownWidth(text));
            }
        });
        return tight;
    }

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private static Map<String, String> lang() throws IOException {
        JsonObject json = JsonParser.parseString(Files.readString(root().resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json"))).getAsJsonObject();
        Map<String, String> lang = new TreeMap<>();
        json.entrySet().forEach(entry -> lang.put(entry.getKey(), entry.getValue().getAsString()));
        return lang;
    }

    /** The width of a line as {@code GoggleLineWidthTest} and the pins read it. */
    @Test
    void theGrownWidthIsTheRuleOfTheToolsLengthen() throws IOException {
        List<String> wrong = new ArrayList<>();
        int checked = 0;
        try (InputStream in = PseudoLangFitTest.class.getResourceAsStream("/pseudo_locale_widths.txt")) {
            assertTrue(in != null, "the shared fixture of the tool and this test is missing");
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n", -1)) {
                if (line.isEmpty()) {
                    continue;
                }
                int tab = line.indexOf('\t');
                int expected = Integer.parseInt(line.substring(0, tab));
                String text = line.substring(tab + 1);
                checked++;
                if (grownWidth(text) != expected) {
                    wrong.add("'" + text + "' grows to " + grownWidth(text) + ", the tool's to " + expected);
                }
            }
        }
        assertTrue(checked >= 15, "only " + checked + " lines in the fixture");
        assertTrue(wrong.isEmpty(), "this test's rule has drifted from tools/client-test/pseudo_locale.py (tools/test_pseudo_locale.py checks the same file):\n  " + String.join("\n  ", wrong));
    }

    @Test
    void aLineGrowsFortyPercentAndAMarkIsTwoCharacters() {
        assertEquals(0, grownWidth(""));
        assertEquals(2, grownWidth("%s"), "a mark does not grow");
        assertEquals(1, grownWidth("%%"), "an escaped percent is one character");
        assertEquals(14, grownWidth("0123456789"), "ten characters grow to fourteen");
        assertEquals(grow(5) + 2 + grow(4), grownWidth("Fuel %s end"), "the runs each side of a mark grow on their own");
    }

    @Test
    void aLineGrownPastItsPinIsTight() {
        Family pinned = new Family("test", 10, key -> key.startsWith("t."));
        Map<String, String> lang = Map.of("t.fits", "0123456", "t.tight", "01234567", "other.long", "this one is of no family and is far too long to fit");
        assertEquals(Map.of("t.tight", 12), tight(lang, pinned), "7 characters grow to 10 and fit; 8 grow to 12 and do not");
        assertFalse(tight(lang, pinned).containsKey("other.long"));
    }

    @Test
    void everyPinnedFamilyIsFoundAndTheTightLinesAreListed() throws IOException {
        Map<String, String> lang = lang();
        StringBuilder report = new StringBuilder("Lines pinned to a width that the pseudo-language's 40% growth would push past it (idea t1122b-pseudo-lang-check).\n"
                + "They are not errors: a translation may wrap or be shortened. They are the lines a player's language meets first.\n");
        for (Family family : FAMILIES) {
            long total = lang.keySet().stream().filter(family.keys()).count();
            Map<String, Integer> tight = tight(lang, family);
            assertTrue(total >= 40, family.name() + ": only " + total + " lines found: has the key prefix changed?");
            report.append('\n').append(family.name()).append(" (pinned at ").append(family.pin()).append("): ").append(tight.size()).append(" of ").append(total)
                    .append(" have no room to grow 40%\n");
            tight.forEach((key, width) -> report.append("  ").append(key).append(" (").append(width).append("): ").append(lang.get(key)).append('\n'));
            System.out.println("pseudo-lang: " + family.name() + ": " + tight.size() + " of " + total + " lines have no room to grow 40% inside " + family.pin());
        }
        Path file = root().resolve("build/reports/pseudo-lang-tight.txt");
        Files.createDirectories(file.getParent());
        Files.writeString(file, report.toString());
        assertTrue(Files.size(file) > 200, "the report is empty");
    }
}
