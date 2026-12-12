package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.PlaytestRecorder;
import com.voidreclaimer.debug.PlaytestServerBundle;
import com.voidreclaimer.gametest.TestCommands;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * With {@code -Dvoid_reclaimer.record=true} a recording's stop makes the operator's server bundle on its own, once (record-auto-bundle,
 * 2026-12-12); without it, none.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PlaytestAutoBundleGameTests {
    private PlaytestAutoBundleGameTests() {}

    /** The JVM property as it was before the test: the test sets it, and puts it back. */
    @Nullable
    private static final String BEFORE = System.getProperty(PlaytestRecorder.PROPERTY);

    // A batch of its own: it sets a JVM property, and one recording runs at a time.
    @GameTest(template = "empty", timeoutTicks = 100, batch = "playtest_record_auto_bundle")
    public static void anAutorecordStopMakesOneServerBundleAndAPlainStopNone(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        helper.assertFalse(PlaytestRecorder.recording(), "a recording was already running");
        try {
            System.clearProperty(PlaytestRecorder.PROPERTY);
            int before = PlaytestServerBundle.begun();
            TestCommands.run(server, "void_reclaimer debug record start");
            Path plain = PlaytestRecorder.folder();
            List<String> stopped = TestCommands.run(server, "void_reclaimer debug record stop");
            helper.assertTrue(PlaytestServerBundle.begun() == before, "a bundle without the property: " + stopped);
            helper.assertFalse(String.join("\n", stopped).contains("Autorecord"), "an autorecord line without the property: " + stopped);
            delete(plain);

            System.setProperty(PlaytestRecorder.PROPERTY, "true");
            TestCommands.run(server, "void_reclaimer debug record start");
            Path recorded = PlaytestRecorder.folder();
            List<String> auto = TestCommands.run(server, "void_reclaimer debug record stop");
            helper.assertTrue(PlaytestServerBundle.begun() == before + 1, "no bundle as the recording stopped: " + auto);
            helper.assertTrue(PlaytestServerBundle.await(PlaytestServerBundle.STOP_WAIT_MS), "the bundle was not written in time");
            String said = auto.stream().filter(line -> line.startsWith("Autorecord: making the server bundle, ")).findFirst().orElse("");
            helper.assertFalse(said.isEmpty(), "no line naming the zip: " + auto);
            Path zip = Path.of(said.substring("Autorecord: making the server bundle, ".length(), said.indexOf(" (the server log")));
            helper.assertTrue(Files.isRegularFile(zip), "no zip at " + zip);
            try {
                helper.assertTrue(Files.size(zip) > 0, "an empty zip at " + zip);
                Files.delete(zip);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }

            // The server's stop after the stop command, with nothing recording: still one bundle.
            TestCommands.run(server, "void_reclaimer debug record stop");
            PlaytestRecorder.stopAndBundle(server, "server stop", true, line -> {});
            helper.assertTrue(PlaytestServerBundle.begun() == before + 1, "a second bundle for one stop: " + (PlaytestServerBundle.begun() - before));
            delete(recorded);
        } finally {
            restore();
        }
        helper.succeed();
    }

    @AfterBatch(batch = "playtest_record_auto_bundle")
    public static void afterAutoBundle(ServerLevel level) {
        restore();
        PlaytestRecorder.stop("test");
    }

    private static void restore() {
        if (BEFORE == null) {
            System.clearProperty(PlaytestRecorder.PROPERTY);
        } else {
            System.setProperty(PlaytestRecorder.PROPERTY, BEFORE);
        }
    }

    private static void delete(@Nullable Path folder) {
        if (folder == null || !Files.exists(folder)) {
            return;
        }
        try (Stream<Path> files = Files.walk(folder)) {
            for (Path file : files.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(file);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
