package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class TicketsReadoutTest {
    @Test
    void countsSayOneOrManyAndIdsAreTheirFirstEightCharacters() {
        assertEquals("1 chunk", TicketsReadout.count(1, "chunk"));
        assertEquals("0 ships", TicketsReadout.count(0, "ship"));
        assertEquals("3 stations", TicketsReadout.count(3, "station"));
        assertEquals("0b5e6a1c", TicketsReadout.shortId(UUID.fromString("0b5e6a1c-2f4d-4c1a-9e3b-7d8f00a1c100")));
    }
}
