package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The play-test recorder's text and its per-second arithmetic ({@link PlaytestFormat}, {@link PlaytestSampler}). */
class PlaytestRecordTest {
    private static final UUID A = UUID.fromString("12345678-0000-0000-0000-000000000001");

    @Test
    void theHeaderNamesTheColumnsTheReportReads() {
        assertEquals("t_ms,tick,player,dim,x,y,z,speed_bps,top_bps,held,vessel,pullbacks,ping_ms,tps,mspt,riding", PlaytestFormat.HEADER);
    }

    @Test
    void aRowHasOneFieldPerColumnAndAnEmptySpeedWithNoSecondToMeasure() {
        String row = PlaytestFormat.row(new PlaytestFormat.Row(1700000000123L, 4020, "Steve", "void_reclaimer:deep_space", 10.004, -64.5, -0.001,
                Double.NaN, 31.5, true, "", 3, 42, 19.876, 12.345, ""));
        assertEquals("1700000000123,4020,Steve,void_reclaimer:deep_space,10.00,-64.50,0.00,,31.50,1,,3,42,19.88,12.35,", row);
        assertEquals(PlaytestFormat.HEADER.split(",").length, row.split(",", -1).length);
    }

    @Test
    void aRiderNamesWhatItRidesInTheLastColumn() {
        String row = PlaytestFormat.row(new PlaytestFormat.Row(1, 2, "Dev", "x", 0, 0, 0, 18.6, 10.0, false, "", 0, 0, 20, 1,
                "void_reclaimer:helm_seat"));
        assertTrue(row.endsWith(",20.00,1.00,void_reclaimer:helm_seat"), row);
        assertEquals(PlaytestFormat.HEADER.split(",").length, row.split(",", -1).length);
    }

    @Test
    void aFieldWithACommaOrQuoteIsQuoted() {
        String row = PlaytestFormat.row(new PlaytestFormat.Row(1, 2, "a,\"b\"", "x", 0, 0, 0, 1.0, 2.0, false, "v", 0, 0, 20, 1, ""));
        assertTrue(row.startsWith("1,2,\"a,\"\"b\"\"\",x,"), row);
        assertTrue(row.contains(",0,v,0,0,"), row);
    }

    @Test
    void anEventLineIsOneJsonObjectWithItsDataEscaped() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("text", "look \"here\"\n\\");
        data.put("gap", 9.87654);
        data.put("held", false);
        data.put("since", -1L);
        data.put("none", null);
        data.put("bad", Double.NaN);
        assertEquals("{\"t\":5,\"tick\":6,\"player\":\"Alex\",\"type\":\"pullback\",\"data\":{\"text\":\"look \\\"here\\\"\\n\\\\\",\"gap\":9.877,"
                + "\"held\":false,\"since\":-1,\"none\":null,\"bad\":null}}", PlaytestFormat.event(5, 6, "Alex", "pullback", data));
        assertEquals("{\"t\":1,\"tick\":2,\"player\":\"\",\"type\":\"start\",\"data\":{}}", PlaytestFormat.event(1, 2, "", "start", Map.of()));
    }

    @Test
    void theFolderIsNamedForTheStart() {
        assertEquals("20261212-090507", PlaytestFormat.folder(LocalDateTime.of(2026, 12, 12, 9, 5, 7)));
    }

    @Test
    void aSampleIsDueEveryTwentyTicksFromTheStart() {
        PlaytestSampler sampler = new PlaytestSampler(1005, 0L);
        assertFalse(sampler.due(1005), "not on the start's own tick");
        assertFalse(sampler.due(1024));
        assertTrue(sampler.due(1025));
        assertFalse(sampler.due(1026));
        assertTrue(sampler.due(1045));
    }

    @Test
    void theSecondCountsTicksByTheClockAndTheirMeanTime() {
        PlaytestSampler sampler = new PlaytestSampler(0, 0L);
        long t = 0L;
        for (int i = 0; i < 10; i++) {
            sampler.tickStart(t);
            sampler.tickEnd(t + 4_000_000L);
            t += 100_000_000L;
        }
        PlaytestSampler.Second second = sampler.second(1_000_000_000L);
        assertEquals(10.0, second.tps(), 1e-9);
        assertEquals(4.0, second.mspt(), 1e-9);
        sampler.tickEnd(2_000_000_000L);
        PlaytestSampler.Second empty = sampler.second(1_500_000_000L);
        assertEquals(0.0, empty.tps(), "an end with no start is not a tick");
        assertEquals(0.0, empty.mspt());
    }

    @Test
    void speedIsTheDistanceSinceTheLastSampleOverItsTicks() {
        PlaytestSampler sampler = new PlaytestSampler(0, 0L);
        assertTrue(Double.isNaN(sampler.speed(A, "d", 0, 0, 0, 20)), "no last sample");
        assertEquals(5.0, sampler.speed(A, "d", 3, 4, 0, 40), 1e-9);
        assertEquals(10.0, sampler.speed(A, "d", 3, 4, 20, 80), 1e-9, "twenty blocks over two seconds");
        assertTrue(Double.isNaN(sampler.speed(A, "other", 3, 4, 20, 100)), "a change of dimension is not a move");
        sampler.forget(A);
        assertTrue(Double.isNaN(sampler.speed(A, "other", 50, 4, 10, 120)), "a player who left starts over");
    }

    @Test
    void linesGoThroughTheQueueToTheWriterThreadAndAStopDrainsThem() throws Exception {
        CountDownLatch gate = new CountDownLatch(1);
        List<String> written = new ArrayList<>();
        List<String> threads = new ArrayList<>();
        PlaytestWriter writer = new PlaytestWriter(new PlaytestWriter.Sink() {
            @Override
            public void open() throws java.io.IOException {
                threads.add(Thread.currentThread().getName());
                try {
                    gate.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    throw new java.io.IOException(e);
                }
            }

            @Override
            public void write(boolean samples, String line) {
                threads.add(Thread.currentThread().getName());
                written.add((samples ? "s:" : "e:") + line);
            }

            @Override
            public void flush() {
                written.add("flush");
            }

            @Override
            public void close() {
                written.add("close");
            }
        });
        long before = System.nanoTime();
        writer.sample("row 1");
        writer.event("line 1");
        writer.flush();
        writer.sample("row 2");
        assertTrue(System.nanoTime() - before < TimeUnit.SECONDS.toNanos(1), "an offer waited on the disk");
        assertEquals(4, writer.waiting(), "the lines wait in the queue while the writer is busy");
        assertTrue(written.isEmpty(), "nothing is written on the caller's thread");
        gate.countDown();
        assertTrue(writer.close(5000), "the stop drained the queue");
        assertEquals(List.of("s:row 1", "e:line 1", "flush", "s:row 2", "close"), written);
        assertTrue(threads.stream().allMatch(PlaytestWriter.THREAD::equals), "written on " + threads);
        assertEquals(null, writer.error());
    }

    @Test
    void aLeavesReasonIsTheTextThePlayerReadAndItsKey() {
        Map<String, Object> kicked = new LinkedHashMap<>();
        PlaytestRecorder.putReason(kicked, net.minecraft.network.chat.Component.translatable("multiplayer.disconnect.flying"));
        assertEquals("multiplayer.disconnect.flying", kicked.get("reason_key"));
        assertEquals(net.minecraft.network.chat.Component.translatable("multiplayer.disconnect.flying").getString(), kicked.get("reason"));
        Map<String, Object> literal = new LinkedHashMap<>();
        PlaytestRecorder.putReason(literal, net.minecraft.network.chat.Component.literal("Kicked by an operator"));
        assertEquals(Map.of("reason", "Kicked by an operator", "reason_key", ""), literal);
        Map<String, Object> unknown = new LinkedHashMap<>();
        PlaytestRecorder.putReason(unknown, null);
        assertTrue(unknown.isEmpty(), "no reason known writes none: " + unknown);
    }
}
