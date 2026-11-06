package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StationNamesTest {
    private static final List<String> WORDS = List.of("Vega", "Rigel", "Altair", "Deneb", "Alpha", "Beta", "Gamma", "Delta");

    @Test
    void aStationKeepsItsWordAndSide() {
        UUID id = UUID.nameUUIDFromBytes("station".getBytes());
        assertEquals(StationNames.pick(id, WORDS), StationNames.pick(new UUID(id.getMostSignificantBits(), id.getLeastSignificantBits()), WORDS));
    }

    @Test
    void stationsSpreadOverEveryWordAndBothSides() {
        Set<String> words = new HashSet<>();
        Set<Boolean> sides = new HashSet<>();
        for (int i = 0; i < 400; i++) {
            StationNames.Pick pick = StationNames.pick(UUID.nameUUIDFromBytes(("station " + i).getBytes()), WORDS);
            words.add(pick.word());
            sides.add(pick.before());
        }
        assertEquals(Set.copyOf(WORDS), words, "every word is someone's");
        assertEquals(Set.of(true, false), sides, "words go before and after");
    }

    @Test
    void neighbouringIdsDoNotShareAWord() {
        Set<String> words = new HashSet<>();
        for (long low = 0; low < 8; low++) {
            words.add(StationNames.pick(new UUID(0L, low), WORDS).word());
        }
        assertTrue(words.size() >= 4, "eight ids in a row took only " + words);
    }

    @Test
    void noWordsMeansNoPick() {
        assertNull(StationNames.pick(UUID.randomUUID(), List.of()));
    }
}
