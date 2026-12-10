package com.voidreclaimer.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * No new plain list or map in a saved attachment's codec unless the list below names its file. A plain {@code listOf()} or
 * {@code unboundedMap} fails whole on one entry it can't read, and the attachment then loads empty or not at all; the lenient ones
 * ({@code ModCodecs.eachOnItsOwn}, {@code eachInItsPlace}, {@code eachEntryOnItsOwn}, {@code keepingUnread}, {@code keepingFirst}) keep
 * the rest (CLAUDE.md "Extensibility" rule 9). Reads the sources, so it needs no game.
 *
 * <p>From each {@code .serialize(...)} in {@link ModAttachments} it follows every codec of ours named there ({@code X.CODEC},
 * {@code X.SOME_CODEC}) to its file, and on from there, and counts the plain lists and maps in each file it reaches. A file's count must
 * match the list, so a new one fails and a moved one takes its file's number down. A file is counted whole, so a plain list in a codec
 * that is never saved counts too: it is listed with why.
 */
class AttachmentListsTest {
    private static final Path ROOT = root();
    private static final Path OURS = ROOT.resolve("src/main/java/com/voidreclaimer");
    private static final Path ATTACHMENTS = OURS.resolve("registry/ModAttachments.java");

    /** A file's path under {@code com/voidreclaimer/}, its plain lists and maps allowed, and why. */
    private record Allowed(int plain, String why) {}

    private static final String TO_MOVE = "a strict list saved before this test; to move to a lenient one";

    private static final Map<String, Allowed> ALLOWED = Map.ofEntries(
            Map.entry("registry/ModAttachments.java", new Allowed(6, "cargo_crates, dust_spills, railgun_flights, probe_flights and"
                    + " debug_attractor: " + TO_MOVE + "; unread_effects holds compounds kept as saved, which fail only if not compounds")),
            Map.entry("body/BodyData.java", new Allowed(2, "the parts map and each kind's stack list: " + TO_MOVE)),
            Map.entry("body/Cosmetics.java", new Allowed(1, "the section paints: " + TO_MOVE)),
            Map.entry("link/LinkState.java", new Allowed(1, "a dock's frame effects, compounds kept as saved")),
            Map.entry("core/BackupCoreList.java", new Allowed(2, "the cores and the waiting list: " + TO_MOVE)),
            Map.entry("replicator/ReplicatorData.java", new Allowed(3, "milestones, items made and dimensions visited: " + TO_MOVE)),
            Map.entry("dust/DustData.java", new Allowed(1, "the dust amounts by kind: " + TO_MOVE)),
            Map.entry("earth/PortalPanes.java", new Allowed(1, "the portal's pane positions: " + TO_MOVE)),
            Map.entry("fabricator/DustOwed.java", new Allowed(1, "the dust owed by player: " + TO_MOVE)),
            Map.entry("debug/showcase/ShowcaseState.java", new Allowed(1, "a debug showcase's built rigs: " + TO_MOVE)),
            Map.entry("railgun/RailgunFlight.java", new Allowed(1, "a flight's stacks, compounds kept as saved")),
            Map.entry("relic/Archive.java", new Allowed(1, "the archive's counts by relic: " + TO_MOVE)),
            Map.entry("dyson/DysonSphereData.java", new Allowed(1, "the swarm's launches: " + TO_MOVE)),
            Map.entry("space/RockWear.java", new Allowed(1, "writes with it only; its decode reads each entry on its own")));

    /** A plain list or map; {@code ModCodecs.listOf(List<Tag>)} is a helper that writes a list tag, not a codec. */
    private static final Pattern PLAIN = Pattern.compile("(?<!ModCodecs)\\.listOf\\(|\\bCodec\\.list\\(|\\bunboundedMap\\(");
    /** A codec of a class, written {@code X.CODEC}, {@code X.Y.CODEC}, {@code X.SOME_CODEC} or fully qualified. */
    private static final Pattern CODEC = Pattern.compile("\\b((?:com\\.voidreclaimer\\.[\\w.]+?\\.)?[A-Z]\\w*(?:\\.[A-Z]\\w*)*?)\\.(?:[A-Z_]+_)?CODEC\\b");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    @Test
    void noNewPlainListsInSavedAttachments() throws IOException {
        String attachments = Files.readString(ATTACHMENTS);
        Deque<Path> todo = new ArrayDeque<>();
        Set<Path> seen = new HashSet<>();
        Matcher serialize = Pattern.compile("\\.serialize\\(").matcher(attachments);
        StringBuilder saved = new StringBuilder();
        while (serialize.find()) {
            saved.append(balanced(attachments, serialize.end())).append('\n');
        }
        Map<String, Integer> found = new TreeMap<>();
        count(found, ATTACHMENTS, saved.toString());
        follow(saved.toString(), ATTACHMENTS, attachments, todo);
        seen.add(ATTACHMENTS);
        while (!todo.isEmpty()) {
            Path file = todo.pop();
            if (!seen.add(file)) {
                continue;
            }
            String source = Files.readString(file);
            count(found, file, source);
            follow(source, file, source, todo);
        }
        Map<String, Integer> allowed = new TreeMap<>();
        ALLOWED.forEach((file, entry) -> allowed.put(file, entry.plain()));
        assertEquals(allowed, found, "a plain listOf()/unboundedMap in a saved attachment's codec drops it whole on one bad entry: use"
                + " ModCodecs.eachOnItsOwn, eachEntryOnItsOwn or keepingUnread, or list the file here with why (a moved one lowers its number)");
    }

    /** The text inside the parentheses that open just before {@code start}. */
    private static String balanced(String source, int start) {
        int depth = 1;
        int at = start;
        while (depth > 0 && at < source.length()) {
            char c = source.charAt(at++);
            if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth--;
            }
        }
        return source.substring(start, at - 1);
    }

    private static void count(Map<String, Integer> found, Path file, String text) {
        int plain = 0;
        for (String line : text.split("\n")) {
            String code = line.strip();
            if (code.startsWith("*") || code.startsWith("/*") || code.startsWith("//")) {
                continue;
            }
            int comment = code.indexOf("//");
            plain += (int) PLAIN.matcher(comment < 0 ? code : code.substring(0, comment)).results().count();
        }
        if (plain > 0) {
            found.merge(OURS.relativize(file).toString().replace('\\', '/'), plain, Integer::sum);
        }
    }

    private static void follow(String text, Path from, String fromSource, Deque<Path> todo) {
        Matcher codec = CODEC.matcher(text);
        while (codec.find()) {
            Path file = resolve(codec.group(1), from, fromSource);
            if (file != null) {
                todo.push(file);
            }
        }
    }

    /** The file of ours that declares a class named in {@code from}, or null for another mod's or the game's. */
    private static Path resolve(String name, Path from, String fromSource) {
        String[] parts = name.split("\\.");
        if (name.startsWith("com.voidreclaimer.")) {
            for (int end = parts.length; end > 2; end--) {
                Path file = ROOT.resolve("src/main/java").resolve(String.join("/", List.of(parts).subList(0, end)) + ".java");
                if (Files.exists(file)) {
                    return file;
                }
            }
            return null;
        }
        String outer = parts[0];
        Matcher imported = Pattern.compile("import (com\\.voidreclaimer\\.[\\w.]*\\." + outer + ");").matcher(fromSource);
        if (imported.find()) {
            Path file = ROOT.resolve("src/main/java").resolve(imported.group(1).replace('.', '/') + ".java");
            return Files.exists(file) ? file : null;
        }
        Path sibling = from.resolveSibling(outer + ".java");
        if (Files.exists(sibling)) {
            return sibling;
        }
        return Pattern.compile("\\b(?:class|record|interface|enum) " + outer + "\\b").matcher(fromSource).find() ? from : null;
    }
}
