package com.voidreclaimer.client.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** The twin sheet frees every panel whether its sheet is written or the write fails (the panels are off-heap images). */
class TwinSheetCloseTest {
    private static List<AutoCloseable> counted(AtomicInteger closed, int count) {
        return java.util.stream.IntStream.range(0, count).<AutoCloseable>mapToObj(i -> closed::incrementAndGet).toList();
    }

    @Test
    void everyPanelIsFreedAfterAWrite() throws IOException {
        AtomicInteger closed = new AtomicInteger();
        TwinSheet.closingAll(counted(closed, 3), () -> {});
        assertEquals(3, closed.get());
    }

    @Test
    void everyPanelIsFreedWhenTheWriteFails() {
        AtomicInteger closed = new AtomicInteger();
        assertThrows(IOException.class, () -> TwinSheet.closingAll(counted(closed, 3), () -> {
            throw new IOException("disk full");
        }));
        assertEquals(3, closed.get(), "a failed write left panels unfreed");
    }

    @Test
    void oneFailedCloseDoesNotKeepTheOthers() throws IOException {
        AtomicInteger closed = new AtomicInteger();
        List<AutoCloseable> panels = List.of(closed::incrementAndGet, () -> {
            throw new IllegalStateException("freed twice");
        }, closed::incrementAndGet);
        TwinSheet.closingAll(panels, () -> {});
        assertEquals(2, closed.get());
    }
}
