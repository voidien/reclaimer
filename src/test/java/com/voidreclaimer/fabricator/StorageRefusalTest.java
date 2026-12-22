package com.voidreclaimer.fabricator;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Which reason a put that left something over is told by ({@link StorageRefusal#of}), and the names a computer and a client read. */
class StorageRefusalTest {
    @Test
    void theReasonIsTheFirstThatHolds() {
        assertEquals(StorageRefusal.NONE, StorageRefusal.of(false, true, true), "it all went in, though one container on the way was full");
        assertEquals(StorageRefusal.NONE, StorageRefusal.of(false, false, false));
        assertEquals(StorageRefusal.NO_STORAGE, StorageRefusal.of(true, false, false));
        assertEquals(StorageRefusal.NO_PLACE, StorageRefusal.of(true, true, false));
        assertEquals(StorageRefusal.FULL, StorageRefusal.of(true, true, true));
    }

    @Test
    void everyIdReadsBackAndAnUnknownOneIsNone() {
        for (StorageRefusal why : StorageRefusal.values()) {
            assertEquals(why, StorageRefusal.byId(why.id()));
        }
        assertEquals(StorageRefusal.NONE, StorageRefusal.byId("a_later_one"));
        assertEquals(StorageRefusal.NONE, StorageRefusal.byId(""));
    }
}
