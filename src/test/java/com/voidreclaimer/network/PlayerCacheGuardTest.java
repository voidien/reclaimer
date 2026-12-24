package com.voidreclaimer.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * No new sender keeps its own {@code static final Map<UUID, ...>} and forgets players in its own {@code PlayerLoggedOutEvent}
 * listener: {@link PlayerCache} does that (and empties itself when the server stops) for every cache made with {@code create(name)}
 * (the owner's idea t1121a-playercache-guard-test, the reviewer's of n1119i-near-sender; i112). This reads the sources, so a new one
 * is caught however it is written.
 */
class PlayerCacheGuardTest {
    /** A {@code static final} map keyed by a UUID: {@code Map<UUID, ...>}, or a {@code HashMap} and the like declared as such. */
    private static final Pattern UUID_MAP = Pattern.compile("\\bstatic\\s+final\\s+[\\w.]*Map<\\s*(?:[\\w.]*\\.)?UUID\\s*,");
    /** A listener for a player logging out: a method taking the event. */
    private static final Pattern LOGOUT_LISTENER = Pattern.compile("\\(\\s*(?:[\\w.]*\\.)?PlayerLoggedOutEvent\\s+\\w+\\s*\\)");

    /**
     * The files that kept their own map and listener before {@code PlayerCache} came (2026-11-21). Each moves over only where it fits
     * cleanly (i112), or stays: {@code ObjectivesSync} is one of the two senders {@code i144} does not force onto it. A file that stops
     * being one fails {@link #theOldOnesAreStillTheOnesToMove}, so this list only shrinks.
     */
    private static final Set<String> OLD = Set.of("body/Wear.java", "replicator/ObjectivesSync.java");
    /**
     * Files whose player map is not a cache of what a client was sent, so a {@code PlayerCache} does not fit: {@code CrewAway} (the LAN
     * guests' ledger, black holes Phase 5) reads a player's arm at their logout before it ends it, and its sweep walks the map each tick,
     * which a {@code PlayerCache} cannot. {@code SeatBack} keeps the players waiting to be seated again after a login: the tick walks the
     * map and ends each wait, one whose player left too, saying why in the log. Its logout listener is not there to forget them: it takes a
     * player off what they ride aboard.
     */
    private static final Set<String> NOT_SENDERS = Set.of("blackhole/CrewAway.java", "ship/SeatBack.java");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    /** {@code source} without its comments, so a map or a listener only talked about does not count. */
    static String withoutComments(String source) {
        return source.replaceAll("(?s)/\\*.*?\\*/", " ").replaceAll("//[^\\n]*", " ");
    }

    /** Whether {@code source} keeps a {@code static final Map<UUID, ...>} and has its own listener for a player logging out. */
    static boolean keepsItsOwnPlayerMap(String source) {
        String code = withoutComments(source);
        return UUID_MAP.matcher(code).find() && LOGOUT_LISTENER.matcher(code).find();
    }

    /** The files under {@code com/voidreclaimer} (as {@code body/Wear.java}) that {@link #keepsItsOwnPlayerMap}. */
    private static Set<String> found() throws IOException {
        Path base = root().resolve("src/main/java/com/voidreclaimer");
        Set<String> files = new TreeSet<>();
        int scanned = 0;
        try (Stream<Path> walk = Files.walk(base)) {
            for (Path file : walk.filter(path -> path.toString().endsWith(".java")).toList()) {
                scanned++;
                if (keepsItsOwnPlayerMap(Files.readString(file))) {
                    files.add(base.relativize(file).toString().replace('\\', '/'));
                }
            }
        }
        assertTrue(scanned > 500, "the scan read only " + scanned + " files, so it has stopped working");
        return files;
    }

    @Test
    void noNewSenderKeepsItsOwnPlayerMapAndLogoutListener() throws IOException {
        Set<String> fresh = new TreeSet<>(found());
        fresh.removeAll(OLD);
        fresh.removeAll(NOT_SENDERS);
        assertEquals(Set.of(), fresh, "these keep a static final Map<UUID, ...> and forget players in their own PlayerLoggedOutEvent"
                + " listener: make the map a PlayerCache (PlayerCache.create(name) in network/PlayerCache), which forgets a player at"
                + " logout and empties itself when the server stops");
    }

    @Test
    void theOldOnesAreStillTheOnesToMove() throws IOException {
        Set<String> gone = new TreeSet<>(OLD);
        gone.removeAll(found());
        assertEquals(Set.of(), gone, "these no longer keep their own map and listener: take them off OLD, so the list only shrinks");
    }

    @Test
    void theScanSeesTheShapeItGuardsAndNotTheRest() {
        String map = "private static final Map<UUID, Integer> SENT = new ConcurrentHashMap<>();\n";
        String listener = "@SubscribeEvent static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) { SENT.remove(x); }\n";
        assertTrue(keepsItsOwnPlayerMap(map + listener), "the shape the guard is for");
        assertTrue(keepsItsOwnPlayerMap("static final java.util.Map<java.util.UUID , List<String>> A = new HashMap<>();\n"
                + "void gone(PlayerLoggedOutEvent e) {}\n"), "full names, a space before the comma, a bare event name");
        assertTrue(keepsItsOwnPlayerMap("public static final ConcurrentHashMap<UUID, Long> A = new ConcurrentHashMap<>();\n"
                + "static void gone(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) {}\n"),
                "a map declared by its class");
        assertFalse(keepsItsOwnPlayerMap(map), "a map with no listener: ship and block maps are cleaned another way");
        assertFalse(keepsItsOwnPlayerMap(listener), "a listener with no map");
        assertFalse(keepsItsOwnPlayerMap(map.replace("Map<UUID", "Map<String") + listener), "a map keyed by something else");
        assertFalse(keepsItsOwnPlayerMap(map.replace("static final ", "") + listener), "a map that is not static final");
        assertFalse(keepsItsOwnPlayerMap("// " + map + "/* " + map + " */" + listener), "a map only in comments");
        assertFalse(keepsItsOwnPlayerMap(map + "// " + listener + "/* " + listener + " */"), "a listener only in comments");
        assertFalse(keepsItsOwnPlayerMap("private final Map<UUID, T> told = new HashMap<>();\n" + listener),
                "PlayerCache's own map is a field of each cache, not a static one");
    }
}
