package com.voidreclaimer.client.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.input.ClientPilotController;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.debug.CamCheckRecording;
import com.voidreclaimer.flight.ThrusterFlight;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;

/**
 * {@code /vrclient camcheck record start|stop} (camcheck-replay, 2026-12-14, row n1213a-idea-camcheck-replay): records the player's own
 * mouse and keys ({@link CamCheckRecording}) to {@code void_reclaimer/camcheck/recordings/<date-time>.txt} in the game folder, for
 * {@code /vrclient camcheck replay FILE} to play back through the camera checks. The cursor is read each frame at the first level stage,
 * as {@link CamCheck} reads the camera, the keys each client tick. Client only, read only: it changes nothing and sends nothing. Called
 * from {@link CamCheck}'s own tick and stage handlers. Stops itself after {@link #MAX_TICKS} and on leaving the world.
 */
public final class CamCheckRecorder {
    /** Five minutes at most. */
    static final int MAX_TICKS = 6000;
    private static final DateTimeFormatter NAME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.ROOT);

    private static CamCheckRecording rec;
    private static long startNanos;
    private static int tick;
    private static double lastX;
    private static double lastY;
    private static boolean grabbed;

    private CamCheckRecorder() {}

    static boolean recording() {
        return rec != null;
    }

    static Path folder() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("void_reclaimer").resolve("camcheck").resolve("recordings");
    }

    /** The recordings' file names, newest first. */
    static List<String> names() {
        Path dir = folder();
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(dir)) {
            return files.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".txt")).sorted(java.util.Comparator.reverseOrder()).toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    /** {@code file} as a recording's path: a name in the recordings folder (with or without {@code .txt}), else a path as given. */
    static Path resolve(String file) {
        Path dir = folder();
        for (String name : List.of(file, file + ".txt")) {
            if (!name.contains("/") && !name.contains("\\") && Files.isRegularFile(dir.resolve(name))) {
                return dir.resolve(name);
            }
        }
        return Path.of(file);
    }

    static int command(CommandSourceStack source, String what, boolean checkRunning) {
        switch (what) {
            case "start" -> {
                if (rec != null) {
                    source.sendFailure(Component.literal("Already recording (" + tick + " ticks)."));
                    return 0;
                }
                if (checkRunning) {
                    source.sendFailure(Component.literal("A camera check is running: wait for it."));
                    return 0;
                }
                Minecraft mc = Minecraft.getInstance();
                LocalPlayer player = mc.player;
                if (player == null) {
                    return 0;
                }
                boolean helm = ClientPilotController.seat(player) != null;
                rec = new CamCheckRecording(helm, mc.options.getCameraType() != CameraType.FIRST_PERSON, mc.options.sensitivity().get());
                startNanos = System.nanoTime();
                tick = 0;
                grabbed = false;
                String seat = helm ? "at a Helm" : player.isPassenger() ? "in a seat (replayed free on thrusters: only a Helm's seat is set up again)"
                        : "free (replayed on thrusters)";
                say(source, "Recording your mouse and keys, " + seat + "; /vrclient camcheck record stop ends it (at most " + MAX_TICKS / 20 + " s).");
                return 1;
            }
            case "stop" -> {
                if (rec == null) {
                    source.sendFailure(Component.literal("No camcheck recording is running."));
                    return 0;
                }
                return stop(source);
            }
            case "" -> {
                say(source, rec == null ? "Not recording. Recordings: " + (names().isEmpty() ? "none" : String.join(", ", names()))
                        : "Recording, " + tick + " ticks.");
                return 1;
            }
            default -> {
                source.sendFailure(Component.literal("camcheck record start, record stop or record"));
                return 0;
            }
        }
    }

    private static int stop(CommandSourceStack source) {
        CamCheckRecording done = rec;
        rec = null;
        String name = LocalDateTime.now().format(NAME) + ".txt";
        try {
            Files.createDirectories(folder());
            Files.writeString(folder().resolve(name), done.write());
        } catch (IOException e) {
            String line = "Could not write the recording: " + e.getMessage();
            if (source != null) {
                source.sendFailure(Component.literal(line));
            }
            VoidReclaimer.LOGGER.warn("[camcheck] {}", line);
            return 0;
        }
        double[] total = done.cursorTotal();
        String line = String.format(Locale.ROOT, "Recorded %d ticks, %d cursor moves (%.0f px across, %.0f down) to %s; play it back with"
                + " /vrclient camcheck replay %s", done.ticks(), done.moves().size(), total[0], total[1], folder().resolve(name), name);
        if (source != null) {
            say(source, line);
        } else {
            VoidReclaimer.LOGGER.info("[camcheck] {}", line);
            if (Minecraft.getInstance().player != null) {
                Minecraft.getInstance().player.displayClientMessage(Component.literal("[camcheck] " + line), false);
            }
        }
        return 1;
    }

    private static void say(CommandSourceStack source, String line) {
        source.sendSuccess(() -> Component.literal(line), false);
        VoidReclaimer.LOGGER.info("[camcheck] {}", line);
    }

    /** Each client tick: the keys held. */
    static void tick() {
        if (rec == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            stop(null);
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        Options o = mc.options;
        boolean screen = mc.screen != null;
        int bits = screen ? 0 : bit(o.keyUp.isDown(), CamCheckRecording.FORWARD) | bit(o.keyDown.isDown(), CamCheckRecording.BACK)
                | bit(o.keyLeft.isDown(), CamCheckRecording.LEFT) | bit(o.keyRight.isDown(), CamCheckRecording.RIGHT)
                | bit(o.keyJump.isDown(), CamCheckRecording.UP) | bit(o.keyShift.isDown(), CamCheckRecording.DOWN)
                | bit(ModKeyMappings.FLY_ROLL_LEFT.isDown() || ModKeyMappings.ROLL_LEFT.isDown(), CamCheckRecording.ROLL_LEFT)
                | bit(ModKeyMappings.FLY_ROLL_RIGHT.isDown() || ModKeyMappings.ROLL_RIGHT.isDown(), CamCheckRecording.ROLL_RIGHT)
                | bit(ModKeyMappings.FLY_FREE_LOOK.isDown(), CamCheckRecording.FREE_LOOK);
        bits |= bit(!ThrusterFlight.switchedOff(player), CamCheckRecording.THRUSTERS);
        rec.keys(tick++, bits);
        if (tick >= MAX_TICKS) {
            stop(null);
        }
    }

    /** Each frame, at the first level stage: the cursor's move since the frame before, while the game has the mouse. */
    static void frame() {
        if (rec == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        double x = mc.mouseHandler.xpos();
        double y = mc.mouseHandler.ypos();
        boolean nowGrabbed = mc.mouseHandler.isMouseGrabbed() && mc.screen == null;
        if (grabbed && nowGrabbed) {
            rec.move((System.nanoTime() - startNanos) / 1.0e6, x - lastX, y - lastY);
        }
        grabbed = nowGrabbed;
        lastX = x;
        lastY = y;
    }

    private static int bit(boolean on, int bit) {
        return on ? bit : 0;
    }
}
