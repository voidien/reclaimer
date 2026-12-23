package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.link.RelayGraph;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** The line {@code link status} gives of how far a link carries: a short-range one says it ends there, a seat's says what takes it on. */
class LinkReachReadoutTest {
    @Test
    void aPacksLinkSaysWhereItEnds() {
        assertEquals("The link carries 64 blocks from the main body and no further: no Relay passes it on; this body is 40.0 blocks off, signal 100%",
                LinkReachReadout.line(Optional.of(64.0), 512.0, Optional.of(40.0), new RelayGraph.Reading(true, 1.0, 0)));
    }

    @Test
    void aSeatsLinkGivesItsOwnRangeAndTheHops() {
        assertEquals("The link carries 512 blocks from the main body, and on from there over lit Relays and Range Modules; this body is 900.5 blocks off, signal 62% over 2 hops",
                LinkReachReadout.line(Optional.empty(), 512.0, Optional.of(900.5), new RelayGraph.Reading(true, 0.62, 2)));
        assertEquals("The link carries 512 blocks from the main body, and on from there over lit Relays and Range Modules; this body is 600.0 blocks off, signal 9% over 1 hop",
                LinkReachReadout.line(Optional.empty(), 512.0, Optional.of(600.0), new RelayGraph.Reading(true, 0.09, 1)));
    }

    @Test
    void aBodyOutOfReachOrInAnotherDimensionSaysSo() {
        assertEquals("The link carries 64 blocks from the main body and no further: no Relay passes it on; this body is 66.0 blocks off, out of reach",
                LinkReachReadout.line(Optional.of(64.0), 512.0, Optional.of(66.0), RelayGraph.Reading.NONE));
        assertEquals("The link carries 64 blocks from the main body and no further: no Relay passes it on; this body is in another dimension, out of reach",
                LinkReachReadout.line(Optional.of(64.0), 512.0, Optional.empty(), RelayGraph.Reading.NONE));
    }
}
