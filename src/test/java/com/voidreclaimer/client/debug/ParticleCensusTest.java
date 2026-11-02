package com.voidreclaimer.client.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class ParticleCensusTest {
    @Test
    void itCountsEachKindMostFirst() {
        assertEquals(List.of("2 b", "1 a"), ParticleCensus.tally(List.of("b", "a", "b")));
    }

    @Test
    void nothingAliveIsNoLines() {
        assertEquals(List.of(), ParticleCensus.tally(List.of()));
    }
}
