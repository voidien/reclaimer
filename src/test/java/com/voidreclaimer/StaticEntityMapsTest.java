package com.voidreclaimer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * A static map or set keyed by an entity says which side it is for. An entity's {@code equals} and {@code hashCode} compare its id, and a
 * singleplayer host's own client player has its server player's id, so a static map keyed so is shared by the two: one side's write is the
 * other's read (BroughtIn's record had it, Drift's mark has it: docs/known-issues/drift-host-shared-map.md; idea n1201d-static-entity-maps).
 * Each such field, outside {@code client/}, either keys by the object itself ({@code IdentityHashMap}, Guava's {@code MapMaker().weakKeys()})
 * or has "Side: server", "Side: client" or "Side: both" in the comment just above it, "both" saying why sharing is meant or where it is a
 * known issue. A key type that is one side's own ({@code ServerPlayer}, {@code LocalPlayer}, {@code AbstractClientPlayer}) says it already.
 * A map keyed by a level (identity) holding entities is not looked at: the level keeps the sides apart. Reads the source; in fastTest.
 */
class StaticEntityMapsTest {
    private static final Path ROOT = root();
    private static final Pattern FIELD = Pattern.compile("\\bstatic\\s+(?:final\\s+)?(?:[\\w.]+\\.)?(\\w+)\\s*<\\s*(?:[\\w.]+\\.)?(\\w+)\\s*[,>]");
    private static final Pattern NAME = Pattern.compile("\\s+\\w+\\s*[=;]");
    private static final Pattern SIDE = Pattern.compile("Side: (server|client|both)\\b");
    private static final List<String> ONE_SIDES_OWN = List.of("ServerPlayer", "LocalPlayer", "AbstractClientPlayer", "RemotePlayer");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    /** An entity type by its simple name: Entity, a Player, a Mob, or a class named ...Entity that is not a block entity. */
    static boolean entityType(String name) {
        return name.equals("Entity") || name.equals("Mob") || name.equals("PathfinderMob") || name.endsWith("Player")
                || (name.endsWith("Entity") && !name.endsWith("BlockEntity"));
    }

    /** The static map and set fields keyed by an entity in {@code source} that neither key by identity nor say their side, by line. */
    static List<Integer> unsaid(String source) {
        List<Integer> out = new ArrayList<>();
        Matcher m = FIELD.matcher(source);
        while (m.find()) {
            String container = m.group(1);
            String key = m.group(2);
            if (!(container.endsWith("Map") || container.endsWith("Set") || container.endsWith("Multimap")) || !entityType(key)
                    || ONE_SIDES_OWN.contains(key)) {
                continue;
            }
            int close = closing(source, source.indexOf('<', m.start()));
            if (close < 0 || !NAME.matcher(source).region(close + 1, source.length()).lookingAt()) {
                continue; // a method's return type, not a field
            }
            int end = source.indexOf(';', close);
            String declaration = source.substring(m.start(), end < 0 ? source.length() : end);
            if (declaration.contains("IdentityHashMap") || declaration.contains(".weakKeys()")) {
                continue;
            }
            if (!SIDE.matcher(commentAbove(source, m.start())).find()) {
                out.add(source.substring(0, m.start()).split("\n", -1).length);
            }
        }
        return out;
    }

    private static int closing(String source, int open) {
        int depth = 0;
        for (int i = open; i < source.length(); i++) {
            char c = source.charAt(i);
            if (c == '<') {
                depth++;
            } else if (c == '>' && --depth == 0) {
                return i;
            }
        }
        return -1;
    }

    /** The comment lines (javadoc, line comments, annotations) right above the line at {@code at}. */
    private static String commentAbove(String source, int at) {
        String[] lines = source.substring(0, at).split("\n", -1);
        StringBuilder out = new StringBuilder(lines[lines.length - 1]);
        for (int i = lines.length - 2; i >= 0; i--) {
            String line = lines[i].trim();
            if (!(line.startsWith("*") || line.startsWith("/*") || line.startsWith("//") || line.startsWith("@"))) {
                break;
            }
            out.append(' ').append(line);
        }
        return out.toString();
    }

    @Test
    void everyStaticEntityMapSaysItsSide() throws IOException {
        Path main = ROOT.resolve("src/main/java/com/voidreclaimer");
        List<String> found = new ArrayList<>();
        try (Stream<Path> files = Files.walk(main)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".java")).sorted().toList()) {
                if (main.relativize(file).startsWith("client")) {
                    continue;
                }
                for (int line : unsaid(Files.readString(file))) {
                    found.add(ROOT.relativize(file) + ":" + line);
                }
            }
        }
        assertEquals(List.of(), found, "a static map or set keyed by an entity is shared by a singleplayer host's client and server players"
                + " (Entity.equals compares the id): key it by identity (IdentityHashMap, MapMaker().weakKeys()) or say \"Side: server\","
                + " \"Side: client\" or \"Side: both\" (with why) in the comment above it");
    }

    @Test
    void theRuleTellsKeysAndComments() {
        assertEquals(List.of(2), unsaid("class A {\n    private static final Map<Entity, Integer> A = new WeakHashMap<>();\n}"));
        assertEquals(List.of(), unsaid("class A {\n    /** Side: server. */\n    private static final Map<Entity, Integer> A = new WeakHashMap<>();\n}"));
        assertEquals(List.of(), unsaid("class A {\n    static final Map<Entity, Integer> A = new MapMaker().weakKeys().makeMap();\n}"));
        assertEquals(List.of(), unsaid("class A {\n    static final Map<ServerPlayer, Integer> A = new HashMap<>();\n}"));
        assertEquals(List.of(), unsaid("class A {\n    static final Map<HelmBlockEntity, Integer> A = new WeakHashMap<>();\n}"));
        assertEquals(List.of(), unsaid("class A {\n    static Map<Entity, Integer> waiting(Level level) {\n        return null;\n    }\n}"));
        assertEquals(List.of(2), unsaid("class A {\n    static final java.util.Set<net.minecraft.world.entity.Player> A = new HashSet<>();\n}"));
        assertTrue(entityType("ItemEntity") && !entityType("StationHeart"));
    }
}
