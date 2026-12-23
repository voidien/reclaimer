package com.voidreclaimer.ship.jump;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

class JumpRulesTest {
    private static final JumpRules.Facts READY = new JumpRules.Facts(true, true, false, false, false, 1, 900.0, 1_000.0, false, false, false, false, false, 50_000L, 40_000L, false);

    @Test
    void aChargedVesselInRangeOutsideEveryPullMayJump() {
        assertNull(JumpRules.refusal(READY));
        assertNull(JumpRules.refusal(with(1_000.0, 40_000L)), "a jump of exactly the range, with exactly the charge, goes");
    }

    @Test
    void eachRuleRefusesOnItsOwn() {
        assertEquals(JumpRefusal.NOT_DEEP_SPACE, JumpRules.refusal(new JumpRules.Facts(false, true, false, false, false, 1, 900.0, 1_000.0, false, false, false, false, false, 50_000L, 40_000L, false)));
        assertEquals(JumpRefusal.NO_DRIVE, JumpRules.refusal(new JumpRules.Facts(true, true, false, false, false, 0, 900.0, 1_000.0, false, false, false, false, false, 50_000L, 40_000L, false)));
        assertEquals(JumpRefusal.SPOOLING, JumpRules.refusal(new JumpRules.Facts(true, true, true, false, false, 1, 900.0, 1_000.0, false, false, false, false, false, 50_000L, 40_000L, false)));
        assertEquals(JumpRefusal.RESTING, JumpRules.refusal(new JumpRules.Facts(true, true, false, true, false, 1, 900.0, 1_000.0, false, false, false, false, false, 50_000L, 40_000L, false)));
        assertEquals(JumpRefusal.CATCHING_UP, JumpRules.refusal(new JumpRules.Facts(true, true, false, false, true, 1, 900.0, 1_000.0, false, false, false, false, false, 50_000L, 40_000L, false)),
                "a vessel an orbit catch-up has behind does not jump: it would leave an arriving guest where the jump carried them");
        assertEquals(JumpRefusal.OTHER_DIMENSION, JumpRules.refusal(new JumpRules.Facts(true, false, false, false, false, 1, 900.0, 1_000.0, false, false, false, false, false, 50_000L, 40_000L, false)));
        assertEquals(JumpRefusal.TOO_FAR, JumpRules.refusal(with(1_000.5, 40_000L)));
        assertEquals(JumpRefusal.TOO_FAR, JumpRules.refusal(with(Double.NaN, 40_000L)), "a distance that is no number is never in range");
        assertEquals(JumpRefusal.HOLDING, JumpRules.refusal(new JumpRules.Facts(true, true, false, false, false, 1, 900.0, 1_000.0, true, false, false, false, false, 50_000L, 40_000L, false)));
        assertEquals(JumpRefusal.TIED, JumpRules.refusal(new JumpRules.Facts(true, true, false, false, false, 1, 900.0, 1_000.0, false, true, false, false, false, 50_000L, 40_000L, false)));
        assertEquals(JumpRefusal.TOO_LONG, JumpRules.refusal(new JumpRules.Facts(true, true, false, false, false, 1, 900.0, 1_000.0, false, false, true, false, false, 50_000L, 40_000L, false)));
        assertEquals(JumpRefusal.IN_PULL, JumpRules.refusal(new JumpRules.Facts(true, true, false, false, false, 1, 900.0, 1_000.0, false, false, false, true, false, 50_000L, 40_000L, false)));
        assertEquals(JumpRefusal.TARGET_IN_PULL, JumpRules.refusal(new JumpRules.Facts(true, true, false, false, false, 1, 900.0, 1_000.0, false, false, false, false, true, 50_000L, 40_000L, false)));
        assertEquals(JumpRefusal.NOT_CHARGED, JumpRules.refusal(with(900.0, 50_001L)));
        assertEquals(JumpRefusal.STATION, JumpRules.refusal(new JumpRules.Facts(true, true, false, false, false, 1, 900.0, 1_000.0, false, false, false, false, false, 50_000L, 40_000L, true)));
    }

    @Test
    void theFirstRuleBrokenIsTheOneSaid() {
        assertEquals(JumpRefusal.NOT_DEEP_SPACE, JumpRules.refusal(new JumpRules.Facts(false, false, true, false, false, 0, 5_000.0, 1_000.0, true, true, false, true, true, 0L, 1L, false)));
        assertEquals(JumpRefusal.TOO_FAR, JumpRules.refusal(new JumpRules.Facts(true, true, false, false, false, 1, 5_000.0, 1_000.0, true, false, false, true, true, 0L, 1L, false)));
    }

    @Test
    void everyRuleBrokenIsListedInTheOrderTheyAreAsked() {
        JumpRules.Facts everything = new JumpRules.Facts(false, false, true, true, true, 0, 5_000.0, 1_000.0, true, true, true, true, true, 0L, 1L, true);
        assertEquals(JumpRules.RULES, JumpRules.broken(everything), "a vessel that breaks them all breaks each rule once, in the order they are asked");
        assertEquals(List.of(JumpRefusal.HOLDING, JumpRefusal.NOT_CHARGED),
                JumpRules.broken(new JumpRules.Facts(true, true, false, false, false, 1, 900.0, 1_000.0, true, false, false, false, false, 10L, 40_000L, false)));
        assertEquals(List.of(), JumpRules.broken(READY));
    }

    @Test
    void theRuleSaidIsTheFirstOfThoseBroken() {
        for (int bits = 0; bits < 1 << 13; bits++) {
            JumpRules.Facts facts = new JumpRules.Facts((bits & 1) == 0, (bits & 2) == 0, (bits & 4) != 0, (bits & 8) != 0, (bits & 512) != 0, (bits & 16) == 0 ? 1 : 0,
                    (bits & 32) == 0 ? 900.0 : 1_100.0, 1_000.0, (bits & 64) != 0, (bits & 1024) != 0, (bits & 2048) != 0, (bits & 128) != 0, (bits & 256) != 0, 100L, 50L, (bits & 4096) != 0);
            List<JumpRefusal> broken = JumpRules.broken(facts);
            assertEquals(broken.isEmpty() ? null : broken.get(0), JumpRules.refusal(facts), "bits " + bits);
        }
    }

    @Test
    void theNameAComputerReadsIsLowerCase() {
        assertEquals("target_in_pull", JumpRefusal.TARGET_IN_PULL.key());
        assertEquals("catching_up", JumpRefusal.CATCHING_UP.key());
    }

    @Test
    void everyRefusalHasALineThePlayerReads() throws IOException {
        JsonObject lang;
        try (Reader in = new InputStreamReader(JumpRulesTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            lang = JsonParser.parseReader(in).getAsJsonObject();
        }
        for (JumpRefusal refusal : JumpRefusal.values()) {
            assertTrue(lang.has("message.void_reclaimer.jump." + refusal.key()), refusal + " has a line in en_us.json");
            assertTrue(lang.has("screen.void_reclaimer.jump_list.reason." + refusal.key()), refusal + " has a short line for the jump list's rows");
        }
    }

    private static JumpRules.Facts with(double distance, long cost) {
        return new JumpRules.Facts(true, true, false, false, false, 1, distance, 1_000.0, false, false, false, false, false, 50_000L, cost, false);
    }
}
