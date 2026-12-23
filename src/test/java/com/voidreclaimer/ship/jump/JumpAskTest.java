package com.voidreclaimer.ship.jump;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class JumpAskTest {
    private static final UUID SHIP = new UUID(1, 1);
    private static final UUID STATION = new UUID(2, 2);
    private static final BlockPos TIE = new BlockPos(1, 2, 3);
    private static final int TICKS = 200;

    private static JumpAsk.Subject of(String place, Set<UUID> stations, Set<BlockPos> ties) {
        return new JumpAsk.Subject(SHIP, place, stations.isEmpty() ? Set.of(SHIP) : Set.of(SHIP, STATION), stations, ties);
    }

    private static final JumpAsk.Subject WITH_STATION = of("Far", Set.of(STATION), Set.of());
    private static final JumpAsk.Subject WITH_TIE = of("Far", Set.of(), Set.of(TIE));

    @Test
    void aPlainVesselIsAskedNothing() {
        assertNull(JumpAsk.choose(null, of("Far", Set.of(), Set.of()), 100, TICKS));
    }

    @Test
    void aStationIsAskedAboutTwiceAndGoesOnTheThirdChoice() {
        JumpAsk.Pending first = JumpAsk.choose(null, WITH_STATION, 100, TICKS);
        assertEquals(JumpAsk.Question.STATION, first.question());
        JumpAsk.Pending second = JumpAsk.choose(first, WITH_STATION, 150, TICKS);
        assertEquals(JumpAsk.Question.STATION_SURE, second.question());
        assertEquals(350, second.until(), "the second question has its whole time");
        assertNull(JumpAsk.choose(second, WITH_STATION, 200, TICKS), "the third choice goes");
    }

    @Test
    void aTieIsRefusedOnceAndBrokenOnTheSecondChoice() {
        JumpAsk.Pending first = JumpAsk.choose(null, WITH_TIE, 100, TICKS);
        assertEquals(JumpAsk.Question.TIED, first.question());
        assertNull(JumpAsk.choose(first, WITH_TIE, 130, TICKS));
    }

    @Test
    void aTieAndAStationAskAboutBoth() {
        assertEquals(List.of(JumpAsk.Question.TIED, JumpAsk.Question.STATION, JumpAsk.Question.STATION_SURE),
                of("Far", Set.of(STATION), Set.of(TIE)).questions());
    }

    @Test
    void anAnswerCountsUntilItsTimeIsUp() {
        JumpAsk.Pending asked = JumpAsk.choose(null, WITH_TIE, 100, TICKS);
        assertNull(JumpAsk.choose(asked, WITH_TIE, 300, TICKS), "on the last tick it still counts");
        JumpAsk.Pending late = JumpAsk.choose(asked, WITH_TIE, 301, TICKS);
        assertNotNull(late, "a tick later it is asked again");
        assertEquals(0, late.step());
        assertNotNull(JumpAsk.choose(asked, WITH_TIE, 50, TICKS), "a world whose time was set back answers nothing");
    }

    @Test
    void aDoubleClickAnswersNothing() {
        JumpAsk.Pending asked = JumpAsk.choose(null, WITH_TIE, 100, TICKS);
        assertSame(asked, JumpAsk.choose(asked, WITH_TIE, 100 + JumpAsk.SOONEST - 1, TICKS), "the same question stands");
        assertNull(JumpAsk.choose(asked, WITH_TIE, 100 + JumpAsk.SOONEST, TICKS));
    }

    @Test
    void anythingElseChosenOrAChangedChainStartsOver() {
        JumpAsk.Pending second = JumpAsk.choose(JumpAsk.choose(null, WITH_STATION, 100, TICKS), WITH_STATION, 120, TICKS);
        List<JumpAsk.Subject> others = List.of(
                of("Near", Set.of(STATION), Set.of()),
                of("Far", Set.of(STATION), Set.of(TIE)),
                new JumpAsk.Subject(STATION, "Far", Set.of(SHIP, STATION), Set.of(STATION), Set.of()),
                new JumpAsk.Subject(SHIP, "Far", Set.of(SHIP, STATION, new UUID(3, 3)), Set.of(STATION), Set.of()),
                new JumpAsk.Subject(SHIP, "Far", Set.of(SHIP, STATION), Set.of(STATION, SHIP), Set.of()));
        for (JumpAsk.Subject other : others) {
            JumpAsk.Pending asked = JumpAsk.choose(second, other, 140, TICKS);
            assertNotNull(asked, other.toString());
            assertEquals(0, asked.step(), other.toString());
        }
    }

    /** Every question has its line on the action bar, and its row in the list before and after it is put. */
    @Test
    void everyQuestionHasItsLines() throws IOException {
        JsonObject lang;
        try (Reader in = new InputStreamReader(JumpAskTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            lang = JsonParser.parseReader(in).getAsJsonObject();
        }
        String row = "screen.void_reclaimer.jump_list.reason." + JumpList.Row.ASKS;
        for (JumpAsk.Question question : JumpAsk.Question.values()) {
            assertTrue(lang.has("message.void_reclaimer.jump.ask_" + question.key()), question + " has a line");
            assertTrue(lang.has(row + question.key() + JumpList.Row.AGAIN), question + " has a row once it is put");
            assertTrue(lang.has(row + question.key() + ".tooltip"), question + " has a tooltip");
        }
        assertTrue(lang.has(row + "tied") && lang.has(row + "station"), "the two first questions have a row before they are put");
        assertTrue(lang.get("message.void_reclaimer.jump.ask_tied").getAsString().contains("break it and jump"), "the refusal says it can be forced");
    }
}
