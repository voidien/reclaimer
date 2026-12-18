package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlaytestBundleTest {
    private static final long NOW = 1_765_530_000_000L;

    @TempDir
    Path game;

    private Path file(String name, String text) throws IOException {
        Path p = game.resolve(name);
        Files.createDirectories(p.getParent());
        Files.writeString(p, text);
        return p;
    }

    private void aged(Path p, long days) throws IOException {
        Files.setLastModifiedTime(p, FileTime.fromMillis(NOW - TimeUnit.DAYS.toMillis(days)));
    }

    private void aWholeGameFolder() throws IOException {
        file("void_reclaimer/playtest/20261212-090507-client.csv", "t_ms\n1\n");
        file("void_reclaimer/playtest/20261212-090507-client-events.jsonl", "{}\n");
        file("void_reclaimer/playtest/20261212-090000/samples.csv", "server\n");
        file("void_reclaimer/playtest-bundles/20261211-200000-Ada.zip", "an earlier bundle");
        file("logs/latest.log", "the log\n");
        file("logs/debug.log", "too big to send\n");
        aged(file("crash-reports/crash-new-client.txt", "crash"), 1);
        aged(file("crash-reports/crash-old-client.txt", "old crash"), 4);
        file("config/void_reclaimer-common.toml", "a = 1\n");
        file("config/void_reclaimer-client.toml", "b = 2\n");
        file("config/sodium-options.json", "{}");
        file("saves/world/level.dat", "never");
    }

    @Test
    void theBundleTakesTheRecordingsTheLogRecentCrashesAndOurConfig() throws IOException {
        aWholeGameFolder();
        assertEquals(List.of(
                "config/void_reclaimer-client.toml",
                "config/void_reclaimer-common.toml",
                "crash-reports/crash-new-client.txt",
                "logs/latest.log",
                "void_reclaimer/playtest/20261212-090000/samples.csv",
                "void_reclaimer/playtest/20261212-090507-client-events.jsonl",
                "void_reclaimer/playtest/20261212-090507-client.csv"), PlaytestBundle.pick(game, NOW));
    }

    @Test
    void anEmptyGameFolderGivesNothingToPick() throws IOException {
        assertEquals(List.of(), PlaytestBundle.pick(game, NOW));
    }

    @Test
    void theZipHoldsSystemTextFirstAndEachFileAsItWas() throws IOException {
        aWholeGameFolder();
        Path zip = game.resolve(PlaytestBundle.OUT).resolve("b.zip");
        PlaytestBundle.Result made = PlaytestBundle.write(game, zip, PlaytestBundle.pick(game, NOW), "minecraft: 1.21.1\n");
        Map<String, String> read = read(zip);
        assertEquals("system.txt", read.keySet().iterator().next());
        assertEquals("minecraft: 1.21.1\n", read.get("system.txt"));
        assertEquals("t_ms\n1\n", read.get("void_reclaimer/playtest/20261212-090507-client.csv"));
        assertEquals("server\n", read.get("void_reclaimer/playtest/20261212-090000/samples.csv"));
        assertEquals(8, read.size());
        assertEquals(7, made.files());
        assertEquals(Files.size(zip), made.bytes());
        assertTrue(made.skipped().isEmpty());
        assertFalse(Files.exists(zip.resolveSibling("b.zip.part")));
    }

    @Test
    void theArReadoutGoesInRightAfterSystemTextAndIsNotCountedAsAFile() throws IOException {
        aWholeGameFolder();
        Path zip = game.resolve(PlaytestBundle.OUT).resolve("ar.zip");
        String readout = "world: 1 computer, 1 layer, 2 objects\npicker: looks at nothing; last look sent none\n";
        PlaytestBundle.Result made = PlaytestBundle.write(game, zip, PlaytestBundle.pick(game, NOW), "s\n",
                Map.of(PlaytestBundle.AR_READOUT, readout));
        Map<String, String> read = read(zip);
        assertEquals(List.of("system.txt", "ar.txt"), read.keySet().stream().limit(2).toList());
        assertEquals(readout, read.get(PlaytestBundle.AR_READOUT));
        assertEquals("t_ms\n1\n", read.get("void_reclaimer/playtest/20261212-090507-client.csv"));
        assertEquals(9, read.size());
        assertEquals(7, made.files());
    }

    @Test
    void aFileGoneSinceThePickIsListedAndTheRestStillGoIn() throws IOException {
        file("logs/latest.log", "the log\n");
        Path zip = game.resolve("out/b.zip");
        PlaytestBundle.Result made = PlaytestBundle.write(game, zip, List.of("logs/gone.log", "logs/latest.log"), "s");
        Map<String, String> read = read(zip);
        assertEquals("the log\n", read.get("logs/latest.log"));
        assertTrue(read.get("skipped.txt").startsWith("logs/gone.log: "), read.get("skipped.txt"));
        assertEquals(1, made.files());
        assertEquals(1, made.skipped().size());
    }

    @Test
    void aSecondBundleInTheSameSecondGetsItsOwnName() throws IOException {
        Path out = game.resolve("void_reclaimer/playtest-bundles");
        assertEquals(out.resolve("20261212-090507-server.zip"), PlaytestBundle.freeZip(out, "20261212-090507", "server"));
        Files.createDirectories(out);
        Files.writeString(out.resolve("20261212-090507-server.zip"), "one");
        assertEquals(out.resolve("20261212-090507-server-2.zip"), PlaytestBundle.freeZip(out, "20261212-090507", "server"));
        Files.writeString(out.resolve("20261212-090507-server-2.zip.part"), "being written");
        assertEquals(out.resolve("20261212-090507-server-3.zip"), PlaytestBundle.freeZip(out, "20261212-090507", "server"));
    }

    @Test
    void theZipIsNamedByWhenAndWhoseGame() {
        assertEquals("20261212-090507-Ada_1.zip", PlaytestBundle.zipName("20261212-090507", "Ada_1"));
        assertEquals("20261212-090507-a_b_.zip", PlaytestBundle.zipName("20261212-090507", "a/b:"));
        assertEquals("20261212-090507-player.zip", PlaytestBundle.zipName("20261212-090507", ""));
    }

    @Test
    void aServerBundleAlsoTakesItsWorldsServerconfigButNotAWorldElsewhere() throws IOException {
        aWholeGameFolder();
        file("world/serverconfig/void_reclaimer-server.toml", "c = 3\n");
        file("world/serverconfig/create-server.toml", "not ours\n");
        file("world/level.dat", "never");
        List<String> picked = PlaytestBundle.pick(game, NOW, game.resolve("world"));
        assertTrue(picked.contains("world/serverconfig/void_reclaimer-server.toml"), picked.toString());
        assertEquals(PlaytestBundle.pick(game, NOW).size() + 1, picked.size());
        file("srv/logs/latest.log", "the log\n");
        assertEquals(List.of("logs/latest.log"), PlaytestBundle.pick(game.resolve("srv"), NOW, game.resolve("world")));
    }

    @Test
    void theNewestTwoEarlierLogsOfTheLastThreeDaysGoInBesideTheLatest() throws IOException {
        file("logs/latest.log", "the game that makes the bundle\n");
        Files.setLastModifiedTime(file("logs/2026-12-12-3.log.gz", "the game that crashed"), FileTime.fromMillis(NOW - 60_000));
        Files.setLastModifiedTime(file("logs/debug-3.log.gz", "its debug log, far bigger"), FileTime.fromMillis(NOW - 30_000));
        Files.setLastModifiedTime(file("logs/2026-12-12-2.log.gz", "the game before"), FileTime.fromMillis(NOW - 3_600_000));
        Files.setLastModifiedTime(file("logs/2026-12-12-1.log.gz", "this morning's"), FileTime.fromMillis(NOW - 7_200_000));
        aged(file("logs/2026-12-08-1.log.gz", "last week's"), 4);
        file("logs/debug.log", "too big to send\n");
        assertEquals(List.of("logs/2026-12-12-2.log.gz", "logs/2026-12-12-3.log.gz", "logs/latest.log"), PlaytestBundle.pick(game, NOW));
        Files.delete(game.resolve("logs/2026-12-12-3.log.gz"));
        Files.delete(game.resolve("logs/2026-12-12-2.log.gz"));
        Files.delete(game.resolve("logs/2026-12-12-1.log.gz"));
        assertEquals(List.of("logs/latest.log"), PlaytestBundle.pick(game, NOW), "a log over three days old stays out");
    }

    @Test
    void aCrashReportJustInsideThreeDaysGoesInAndOneJustOutsideDoesNot() throws IOException {
        Path in = file("crash-reports/crash-in-server.txt", "x");
        Files.setLastModifiedTime(in, FileTime.fromMillis(NOW - TimeUnit.DAYS.toMillis(PlaytestBundle.CRASH_DAYS) + 1000));
        Path out = file("crash-reports/crash-out-server.txt", "x");
        Files.setLastModifiedTime(out, FileTime.fromMillis(NOW - TimeUnit.DAYS.toMillis(PlaytestBundle.CRASH_DAYS) - 1000));
        assertEquals(List.of("crash-reports/crash-in-server.txt"), PlaytestBundle.pick(game, NOW, game.resolve("world")));
    }

    @Test
    void theServerRepliesWarnWhileRecordingAndOnALanHost() {
        assertTrue(PlaytestServerBundle.startLine(true, true).contains("still recording"));
        assertFalse(PlaytestServerBundle.startLine(false, true).contains("still recording"));
        assertFalse(PlaytestServerBundle.startLine(false, true).contains("LAN host"));
        assertTrue(PlaytestServerBundle.startLine(false, false).contains("/vrclient record bundle"));
        String done = PlaytestServerBundle.doneLine(new PlaytestBundle.Result(game.resolve("b-server.zip"), 4, 2_097_152L, List.of("a: x")));
        assertTrue(done.startsWith("Server bundle: 4 files, 2.0 MB, 1 could not be read, in "), done);
        assertTrue(done.contains("b-server.zip"), done);
    }

    private static Map<String, String> read(Path zip) throws IOException {
        Map<String, String> out = new LinkedHashMap<>();
        try (ZipInputStream in = new ZipInputStream(Files.newInputStream(zip))) {
            for (ZipEntry e = in.getNextEntry(); e != null; e = in.getNextEntry()) {
                out.put(e.getName(), new String(in.readAllBytes(), StandardCharsets.UTF_8));
            }
        }
        return out;
    }
}
