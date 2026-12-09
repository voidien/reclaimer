package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** {@link SignalWords}: a signal's fragment fills in as the body closes in, from its far-heard words to all of it. */
class SignalWordsTest {
    private static final String MARKED = "*To anyone* receiving: forty-one *aboard*, no fuel. *Please take the seeds.*";
    private static final String WHOLE = "To anyone receiving: forty-one aboard, no fuel. Please take the seeds.";

    @Test
    void fromFarOnlyTheMarkedWordsComeThrough() {
        assertEquals("To anyone ---------: -----_--- aboard, -- ----. Please take the seeds.".replace('_', '-'), SignalWords.heard(MARKED, 0.0));
    }

    @Test
    void onTopOfTheWreckItIsWhole() {
        assertEquals(WHOLE, SignalWords.heard(MARKED, 1.0));
    }

    /** Closer always hears at least what farther did, the same each time, and about the share of the letters its closeness says. */
    @Test
    void theWordsFillInSteadilyAsTheBodyClosesIn() {
        String before = SignalWords.heard(MARKED, 0.0);
        for (int step = 1; step <= 20; step++) {
            double closeness = step / 20.0;
            String now = SignalWords.heard(MARKED, closeness);
            assertEquals(now, SignalWords.heard(MARKED, closeness), "the same every time");
            assertEquals(WHOLE.length(), now.length(), "the shape of the words stays");
            for (int i = 0; i < now.length(); i++) {
                if (before.charAt(i) != SignalWords.HIDDEN) {
                    assertEquals(before.charAt(i), now.charAt(i), "a letter heard at " + closeness + " was lost");
                }
            }
            before = now;
        }
        int hidden = 0;
        int letters = 0;
        String half = SignalWords.heard("abcdefghijklmnopqrstuvwxyz".repeat(8), 0.5);
        for (char c : half.toCharArray()) {
            letters++;
            hidden += c == SignalWords.HIDDEN ? 1 : 0;
        }
        assertEquals(letters / 2.0, hidden, letters * 0.12, "half the letters at half the closeness");
    }

    @Test
    void closenessRunsFromTheRangeToTheWreck() {
        assertEquals(0.0, SignalWords.closeness(5_000, 4_000));
        assertEquals(0.0, SignalWords.closeness(4_000, 4_000));
        assertEquals(0.75, SignalWords.closeness(1_000, 4_000), 1e-9);
        assertEquals(1.0, SignalWords.closeness(0, 4_000));
    }

    /** Each built-in signal kind has its words in the lang file, marked in pairs with some heard from far and some not. */
    @Test
    void everyBuiltInSignalHasItsWords() throws Exception {
        JsonObject lang = JsonParser.parseString(Files.readString(root().resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json"))).getAsJsonObject();
        for (String kind : new String[] {"distress", "industrial", "anomaly"}) {
            String key = "hud.void_reclaimer.signal_words.void_reclaimer." + kind;
            assertTrue(lang.has(key), key);
            String marked = lang.get(key).getAsString();
            assertEquals(0, marked.chars().filter(c -> c == SignalWords.HEARD_FAR).count() % 2, key + " has an unpaired mark");
            String far = SignalWords.heard(marked, 0.0);
            assertTrue(far.indexOf(SignalWords.HIDDEN) >= 0 && !far.replace(String.valueOf(SignalWords.HIDDEN), "").isBlank(), key + " is all heard or all hidden from far");
        }
    }

    /** The checkout's top folder: the full build runs the tests from another working folder than fastTest does. */
    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }
}
