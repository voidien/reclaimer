package com.voidreclaimer.client.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class PlaytestWriterTest {
    @Test
    void linesReachTheirFilesOnTheWriterThreadInOrder() {
        StringWriter csv = new StringWriter();
        StringWriter events = new StringWriter();
        AtomicReference<String> openedOn = new AtomicReference<>();
        PlaytestWriter writer = new PlaytestWriter(() -> {
            openedOn.set(Thread.currentThread().getName());
            return csv;
        }, () -> events, 5_000L);
        writer.csv("h");
        writer.event("{\"a\":1}");
        writer.csv("r1");
        writer.flushSoon();
        writer.csv("r2");
        assertTrue(writer.finish(2_000L));
        assertEquals("h\nr1\nr2\n", csv.toString());
        assertEquals("{\"a\":1}\n", events.toString());
        assertEquals("void_reclaimer-client-record", openedOn.get());
        assertNull(writer.failure());
    }

    @Test
    void aFileThatCannotOpenIsAFailureNotACrash() {
        PlaytestWriter writer = new PlaytestWriter(() -> {
            throw new java.io.UncheckedIOException(new IOException("read-only"));
        }, StringWriter::new, 5_000L);
        writer.csv("h");
        assertTrue(writer.finish(2_000L));
        assertTrue(writer.failure().contains("read-only"), writer.failure());
    }

    /** The per-frame and per-second parts run on the render and tick threads: they never name a file or stream class. */
    @Test
    void theAggregatorAndLinesNeverTouchTheFileApi() throws IOException {
        for (Class<?> type : new Class<?>[] {PlaytestSecond.class, PlaytestSecond.Numbers.class, PlaytestLines.class}) {
            String name = type.getName().replace('.', '/') + ".class";
            try (InputStream in = type.getClassLoader().getResourceAsStream(name)) {
                String code = new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
                assertFalse(code.contains("java/io/"), name + " names java.io");
                assertFalse(code.contains("java/nio/"), name + " names java.nio");
            }
        }
    }
}
