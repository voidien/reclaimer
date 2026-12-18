package com.voidreclaimer.debug;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * One zip a play tester sends after the test ({@code /vrclient record bundle}, the client's {@code PlaytestRecorder}; and a server
 * operator's {@code /void_reclaimer debug record bundle}, {@link PlaytestRecorder}, which also takes the world's
 * {@code serverconfig/void_reclaimer*}): everything under
 * {@code <game dir>/void_reclaimer/playtest/} (the client's recordings, and a host's {@code debug record} folders, which an integrated
 * server writes there too), {@code logs/latest.log} and the newest {@link #EARLIER_LOGS} of
 * the earlier games' {@code logs/*.log.gz} (a game that crashed left its log there once the game started again), the crash reports and
 * earlier logs of the last {@link #CRASH_DAYS} days, our {@code config/void_reclaimer*}
 * files, and a {@code system.txt} the caller writes (game, Java, OS, GPU, loaded mods). Written to {@code void_reclaimer/playtest-bundles/},
 * outside the folder it reads, so a second bundle never holds the first. No Minecraft class here (it is shared by the client and the
 * server command): the command gathers the system text on the game thread and calls {@link #write} on its own thread.
 */
public final class PlaytestBundle {
    /** How old a crash report may be and still go in. */
    public static final long CRASH_DAYS = 3;
    /**
     * How many of the earlier games' logs go in, newest first: the log of a game that crashed is the newest once the tester starts the
     * game again to make the bundle, and one more covers a second start.
     */
    public static final int EARLIER_LOGS = 2;
    /** Where the zips go, under the game folder. */
    public static final String OUT = "void_reclaimer/playtest-bundles";
    /**
     * The client bundle's {@code /vrclient ar} and {@code /vrclient ar pick} readout as the bundle was asked for (the world display's
     * computers and layers, the hud display's panels, and the picker's state), so a display bug needs no command typed by the tester.
     */
    public static final String AR_READOUT = "ar.txt";

    /** What a bundle wrote: the zip, how many files went in (system.txt not counted), its size, and the files it could not read. */
    public record Result(Path zip, int files, long bytes, List<String> skipped) {
    }

    private PlaytestBundle() {
    }

    /** The files a bundle takes from GAME_DIR, relative to it with "/" between names, sorted. */
    public static List<String> pick(Path gameDir, long nowMs) throws IOException {
        return pick(gameDir, nowMs, null);
    }

    /**
     * As {@link #pick(Path, long)}, and the {@code serverconfig/void_reclaimer*} files of the world at WORLD_DIR when it lies inside
     * GAME_DIR (a dedicated server's {@code world/}, a LAN host's {@code saves/<name>/}); null or a world elsewhere adds nothing.
     */
    public static List<String> pick(Path gameDir, long nowMs, @Nullable Path worldDir) throws IOException {
        List<String> out = new ArrayList<>();
        Path playtest = gameDir.resolve("void_reclaimer").resolve("playtest");
        if (Files.isDirectory(playtest)) {
            try (Stream<Path> files = Files.walk(playtest)) {
                files.filter(Files::isRegularFile).forEach(p -> out.add(name(gameDir, p)));
            }
        }
        Path latest = gameDir.resolve("logs").resolve("latest.log");
        if (Files.isRegularFile(latest)) {
            out.add(name(gameDir, latest));
        }
        long oldest = nowMs - TimeUnit.DAYS.toMillis(CRASH_DAYS);
        Path logs = gameDir.resolve("logs");
        if (Files.isDirectory(logs)) {
            List<Path> earlier = new ArrayList<>();
            try (Stream<Path> files = Files.list(logs)) {
                for (Path p : (Iterable<Path>) files::iterator) {
                    String name = p.getFileName().toString();
                    // The game also rotates debug.log to debug-N.log.gz, at the same moment and far bigger: never those.
                    if (Files.isRegularFile(p) && name.endsWith(".log.gz") && !name.startsWith("debug") && modified(p) >= oldest) {
                        earlier.add(p);
                    }
                }
            }
            earlier.sort(Comparator.comparingLong(PlaytestBundle::modified).reversed().thenComparing(Comparator.reverseOrder()));
            earlier.stream().limit(EARLIER_LOGS).forEach(p -> out.add(name(gameDir, p)));
        }
        Path crashes = gameDir.resolve("crash-reports");
        if (Files.isDirectory(crashes)) {
            try (Stream<Path> files = Files.list(crashes)) {
                for (Path p : (Iterable<Path>) files::iterator) {
                    if (Files.isRegularFile(p) && p.getFileName().toString().endsWith(".txt") && Files.getLastModifiedTime(p).toMillis() >= oldest) {
                        out.add(name(gameDir, p));
                    }
                }
            }
        }
        Path config = gameDir.resolve("config");
        if (Files.isDirectory(config)) {
            try (Stream<Path> files = Files.list(config)) {
                files.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().startsWith("void_reclaimer"))
                        .forEach(p -> out.add(name(gameDir, p)));
            }
        }
        if (worldDir != null) {
            Path root = gameDir.toAbsolutePath().normalize();
            Path serverConfig = worldDir.toAbsolutePath().normalize().resolve("serverconfig");
            if (serverConfig.startsWith(root) && Files.isDirectory(serverConfig)) {
                try (Stream<Path> files = Files.list(serverConfig)) {
                    files.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().startsWith("void_reclaimer"))
                            .forEach(p -> out.add(name(root, p)));
                }
            }
        }
        out.sort(Comparator.naturalOrder());
        return out;
    }

    /** When P was last written, or 0 when that cannot be read (a file gone since it was listed). */
    private static long modified(Path p) {
        try {
            return Files.getLastModifiedTime(p).toMillis();
        } catch (IOException e) {
            return 0;
        }
    }

    /** The zip's file name: when it was made and whose game it is, the name kept to letters, digits, "_" and "-". */
    public static String zipName(String stamp, String player) {
        String safe = player == null || player.isEmpty() ? "player" : player.replaceAll("[^A-Za-z0-9_-]", "_");
        return stamp + "-" + safe + ".zip";
    }

    /**
     * The zip to write in DIR: {@link #zipName}, or with "-2", "-3" and so on before ".zip" when a zip of that name (or one being written,
     * its {@code .part}) is already there. The names go by the second, and two bundles in one second (a hand-made one beside the one an
     * autorecord stop makes) would otherwise leave only the last.
     */
    public static Path freeZip(Path dir, String stamp, String player) {
        String name = zipName(stamp, player);
        String base = name.substring(0, name.length() - ".zip".length());
        Path zip = dir.resolve(name);
        for (int n = 2; Files.exists(zip) || Files.exists(zip.resolveSibling(zip.getFileName() + ".part")); n++) {
            zip = dir.resolve(base + "-" + n + ".zip");
        }
        return zip;
    }

    /**
     * Writes FILES (as {@link #pick} names them) from GAME_DIR into a zip at ZIP, {@code system.txt} first. It is written beside ZIP as
     * {@code .part} and moved into place, so a half-written zip never has the final name. A file that cannot be read (gone since the pick)
     * is listed in {@code skipped.txt} and the rest still go in.
     */
    public static Result write(Path gameDir, Path zip, List<String> files, String system) throws IOException {
        return write(gameDir, zip, files, system, Map.of());
    }

    /**
     * As {@link #write(Path, Path, List, String)}, with TEXTS (a zip entry's name to its text, such as {@link #AR_READOUT}) written
     * right after {@code system.txt}, in TEXTS' order. Like {@code system.txt}, they are not counted in {@link Result#files}.
     */
    public static Result write(Path gameDir, Path zip, List<String> files, String system, Map<String, String> texts) throws IOException {
        Files.createDirectories(zip.getParent());
        Path part = zip.resolveSibling(zip.getFileName() + ".part");
        List<String> skipped = new ArrayList<>();
        int written = 0;
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(part))) {
            out.putNextEntry(new ZipEntry("system.txt"));
            out.write(system.getBytes(StandardCharsets.UTF_8));
            out.closeEntry();
            for (Map.Entry<String, String> text : texts.entrySet()) {
                out.putNextEntry(new ZipEntry(text.getKey()));
                out.write(text.getValue().getBytes(StandardCharsets.UTF_8));
                out.closeEntry();
            }
            for (String file : files) {
                byte[] bytes;
                try {
                    bytes = Files.readAllBytes(gameDir.resolve(file));
                } catch (IOException e) {
                    skipped.add(file + ": " + e.getClass().getSimpleName());
                    continue;
                }
                out.putNextEntry(new ZipEntry(file));
                out.write(bytes);
                out.closeEntry();
                written++;
            }
            if (!skipped.isEmpty()) {
                out.putNextEntry(new ZipEntry("skipped.txt"));
                out.write((String.join("\n", skipped) + "\n").getBytes(StandardCharsets.UTF_8));
                out.closeEntry();
            }
        }
        Files.move(part, zip, StandardCopyOption.REPLACE_EXISTING);
        return new Result(zip, written, Files.size(zip), List.copyOf(skipped));
    }

    private static String name(Path gameDir, Path file) {
        return gameDir.relativize(file).toString().replace('\\', '/');
    }
}
