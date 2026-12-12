package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.PlaytestFormat;
import com.voidreclaimer.debug.PlaytestRecorder;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestPlayers;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** {@code /void_reclaimer debug record}: a recording of a moving player is read back from its two files (debug-record, 2026-12-11). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PlaytestRecordGameTests {
    private PlaytestRecordGameTests() {}

    /** Blocks the test player is moved each tick: five a second. */
    private static final double STEP = 0.25;

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRecordingKeepsEachSecondOfAMovingPlayerAndItsMarks(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        AtomicReference<ServerPlayer> joined = new AtomicReference<>();
        AtomicReference<Path> folder = new AtomicReference<>();
        helper.startSequence()
                .thenExecute(() -> {
                    helper.assertFalse(PlaytestRecorder.recording(), "a recording was already running");
                    List<String> started = TestCommands.run(server, "void_reclaimer debug record start");
                    helper.assertTrue(PlaytestRecorder.recording(), "not started: " + started);
                    folder.set(PlaytestRecorder.folder());
                    joined.set(TestPlayers.survivalInDeepSpace(helper, 961_000, 120, 0));
                })
                .thenExecuteFor(70, () -> {
                    ServerPlayer player = joined.get();
                    player.setPos(player.getX() + STEP, player.getY(), player.getZ());
                })
                .thenExecute(() -> {
                    List<String> marked = TestCommands.run(server, "void_reclaimer debug record mark docking, try 2");
                    helper.assertTrue(marked.toString().contains("Marked: docking, try 2"), "mark said " + marked);
                    String status = String.join("\n", TestCommands.run(server, "void_reclaimer debug record status"));
                    helper.assertTrue(status.contains(folder.get().toString()) && status.contains(joined.get().getGameProfile().getName()),
                            "status names neither the folder nor the player: " + status);
                    TestPlayers.remove(joined.get());
                    TestCommands.run(server, "void_reclaimer debug record stop");
                    helper.assertFalse(PlaytestRecorder.recording(), "still recording after stop");
                    check(helper, folder.get(), joined.get().getGameProfile().getName());
                    delete(folder.get());
                })
                .thenSucceed();
    }

    /** A console {@code /tp} of a test player is written as a teleport line with where from, where to and the command as its cause. */
    // A batch of its own: one recording runs at a time, so it must not run beside the other recorder test.
    @GameTest(template = "empty", timeoutTicks = 100, batch = "playtest_record_teleport")
    public static void aTeleportCommandIsRecordedAsATeleport(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        AtomicReference<ServerPlayer> joined = new AtomicReference<>();
        AtomicReference<Path> folder = new AtomicReference<>();
        helper.startSequence()
                .thenExecute(() -> {
                    helper.assertFalse(PlaytestRecorder.recording(), "a recording was already running");
                    TestCommands.run(server, "void_reclaimer debug record start");
                    folder.set(PlaytestRecorder.folder());
                    joined.set(TestPlayers.survivalInDeepSpace(helper, 962_000, 120, 0));
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    ServerPlayer player = joined.get();
                    String name = player.getGameProfile().getName();
                    // Decimal coordinates, which the command does not move to a block's middle.
                    List<String> said = TestCommands.run(server, "execute in void_reclaimer:deep_space run tp " + name + " 962040.0 130.0 0.0");
                    net.minecraft.world.phys.Vec3 at = player.position();
                    TestPlayers.remove(player);
                    TestCommands.run(server, "void_reclaimer debug record stop");
                    helper.assertTrue(at.distanceTo(new net.minecraft.world.phys.Vec3(962_040, 130, 0)) < 0.01,
                            "the tp did not move the player: " + said + ", at " + at);
                    List<String> events;
                    try {
                        events = Files.readAllLines(folder.get().resolve("events.jsonl"), StandardCharsets.UTF_8);
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                    List<String> teleports = events.stream()
                            .filter(line -> line.contains("\"type\":\"teleport\"") && line.contains("\"player\":\"" + name + "\"")).toList();
                    helper.assertTrue(teleports.stream().anyMatch(line -> line.contains("\"cause\":\"command\"")
                                    && line.contains("\"site\":\"TeleportCommand.performTeleport\"") && line.contains("\"to\":\"962040.00 130.00 0.00\"")
                                    && line.contains("\"distance\":")),
                            "no command teleport line: " + teleports);
                    delete(folder.get());
                })
                .thenSucceed();
    }

    private static void check(GameTestHelper helper, Path folder, String name) {
        List<String> samples;
        List<String> events;
        try {
            samples = Files.readAllLines(folder.resolve("samples.csv"), StandardCharsets.UTF_8);
            events = Files.readAllLines(folder.resolve("events.jsonl"), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        helper.assertTrue(!samples.isEmpty() && samples.get(0).equals(PlaytestFormat.HEADER), "samples.csv header: " + samples);
        int columns = PlaytestFormat.HEADER.split(",").length;
        List<String[]> mine = samples.stream().skip(1).map(line -> line.split(",", -1)).filter(row -> row[2].equals(name)).toList();
        helper.assertTrue(mine.size() >= 3, "a second of each of 70 ticks: " + mine.size() + " rows for " + name);
        for (String[] row : mine) {
            helper.assertTrue(row.length == columns, "a row of " + row.length + " columns, not " + columns + ": " + String.join(",", row));
            helper.assertTrue(row[3].equals("void_reclaimer:deep_space"), "dim " + row[3]);
            helper.assertTrue(row[9].equals("0"), "not held: " + row[9]);
        }
        List<String> speeds = mine.stream().map(row -> row[7]).toList();
        helper.assertTrue(speeds.stream().anyMatch(speed -> !speed.isEmpty() && Math.abs(Double.parseDouble(speed) - STEP * 20.0) < 0.5),
                "no whole second at " + STEP * 20.0 + " blocks a second: " + speeds);
        helper.assertTrue(events.get(0).contains("\"type\":\"start\""), "first line: " + events.get(0));
        helper.assertTrue(events.get(events.size() - 1).contains("\"type\":\"stop\""), "last line: " + events.get(events.size() - 1));
        String player = "\"player\":\"" + name + "\"";
        helper.assertTrue(events.stream().anyMatch(line -> line.contains(player) && line.contains("\"type\":\"join\"")), "no join line: " + events);
        helper.assertTrue(events.stream().anyMatch(line -> line.contains(player) && line.contains("\"type\":\"leave\"")), "no leave line: " + events);
        helper.assertTrue(events.stream().anyMatch(line -> line.contains("\"type\":\"mark\"") && line.contains("\"text\":\"docking, try 2\"")),
                "no mark line: " + events);
    }

    private static void delete(Path folder) {
        try (Stream<Path> files = Files.walk(folder)) {
            for (Path file : files.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(file);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
