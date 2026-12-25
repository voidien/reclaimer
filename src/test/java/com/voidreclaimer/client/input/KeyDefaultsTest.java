package com.voidreclaimer.client.input;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * No two of our default keys share a key where both can act, and none takes a key vanilla uses in the game, unless the share is listed
 * in {@link #KNOWN} with its reason. The Relic Scanner once shipped on a key another of ours had, and the roll keys landed on vanilla's
 * drop and inventory keys before anything made those step aside. This reads the source, so a new key is caught however it is added.
 */
class KeyDefaultsTest {
    private static final String SOURCE = "src/main/java/com/voidreclaimer/client/input/ModKeyMappings.java";

    /** Vanilla's in-game keys by their GLFW names (1.21.1's {@code Options}); mouse buttons and unbound keys are left out. */
    private static final Map<String, String> VANILLA = Map.ofEntries(
            Map.entry("W", "key.forward"), Map.entry("A", "key.left"), Map.entry("S", "key.back"), Map.entry("D", "key.right"),
            Map.entry("SPACE", "key.jump"), Map.entry("LEFT_SHIFT", "key.sneak"), Map.entry("LEFT_CONTROL", "key.sprint"),
            Map.entry("E", "key.inventory"), Map.entry("Q", "key.drop"), Map.entry("F", "key.swapOffhand"),
            Map.entry("T", "key.chat"), Map.entry("SLASH", "key.command"), Map.entry("TAB", "key.playerlist"),
            Map.entry("L", "key.advancements"), Map.entry("P", "key.socialInteractions"),
            Map.entry("C", "key.saveToolbarActivator"), Map.entry("X", "key.loadToolbarActivator"),
            Map.entry("F2", "key.screenshot"), Map.entry("F5", "key.togglePerspective"), Map.entry("F11", "key.fullscreen"),
            Map.entry("1", "key.hotbar.1"), Map.entry("2", "key.hotbar.2"), Map.entry("3", "key.hotbar.3"),
            Map.entry("4", "key.hotbar.4"), Map.entry("5", "key.hotbar.5"), Map.entry("6", "key.hotbar.6"),
            Map.entry("7", "key.hotbar.7"), Map.entry("8", "key.hotbar.8"), Map.entry("9", "key.hotbar.9"));

    /** Shares that are meant, each "first + second" in the order the test prints them, with why it is safe. */
    private static final Map<String, String> KNOWN = Map.ofEntries(
            Map.entry("fly_roll_left + key.drop", "ClientFlightRoll makes vanilla's drop step aside while thrusters are on"),
            Map.entry("fly_roll_right + key.inventory", "ClientFlightRoll makes vanilla's inventory key step aside while thrusters are on"),
            Map.entry("roll_left + key.drop", "at the Helm Q rolls; ClientPilotController keeps vanilla's drop from firing there"),
            Map.entry("roll_right + key.inventory", "at the Helm E rolls; ClientPilotController keeps vanilla's inventory key from firing there"),
            Map.entry("helm_cameras + key.saveToolbarActivator", "vanilla's C only acts in creative together with a number key"),
            Map.entry("toggle_rcs_lock + key.loadToolbarActivator", "vanilla's X only acts in creative together with a number key"),
            Map.entry("toggle_thrusters + key.loadToolbarActivator", "vanilla's X only acts in creative together with a number key"),
            Map.entry("toggle_parking_hold + key.socialInteractions", "vanilla's P opens a multiplayer screen; this mod is singleplayer"),
            Map.entry("fly_free_look + nanite_range", "meant (n1118g-nanite-scroll): the Swarm's scroll runs first and takes the wheel from Free Look's"
                    + " zoom; whether to keep Left Alt is the Running page's row n1119e-nanite-alt"),
            Map.entry("free_look + nanite_range", "meant, as fly_free_look's: at the Helm the Swarm's scroll acts only with the Swarm active in"
                    + " hand, and then takes the wheel first (n1119e-nanite-alt)"),
            Map.entry("module_wheel + shape_wheel", "the shape wheel opens only with a hull plate or a marking in hand, and never while the main hand is empty and a tool works from it"));

    private record Key(String name, String context, String modifier, String key) {}

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private static List<Key> keys() throws IOException {
        String source = Files.readString(root().resolve(SOURCE));
        Pattern mapping = Pattern.compile("new KeyMapping\\(\"key\\.void_reclaimer\\.([a-z_0-9]+)\",\\s*([\\w.]+),\\s*"
                + "(?:[\\w.]*KeyModifier\\.(\\w+),\\s*)?InputConstants\\.(?:Type\\.KEYSYM,\\s*GLFW\\.GLFW_KEY_(\\w+)|UNKNOWN),");
        List<Key> keys = new ArrayList<>();
        Matcher matcher = mapping.matcher(source);
        while (matcher.find()) {
            String key = matcher.group(4) == null ? "UNKNOWN" : matcher.group(4);
            keys.add(new Key(matcher.group(1), matcher.group(2), matcher.group(3) == null ? "NONE" : matcher.group(3), key));
        }
        return keys;
    }

    /** As {@code SeatKeyContext.conflicts}: the Helm's keys and the body's never act together; everything else can. */
    private static boolean together(String first, String second) {
        boolean seats = first.startsWith("SeatKeyContext.") && second.startsWith("SeatKeyContext.");
        return !seats || first.equals(second);
    }

    static Set<String> shares(List<Key> keys) {
        Set<String> shares = new TreeSet<>();
        for (Key first : keys) {
            if (first.key().equals("UNKNOWN")) {
                continue;
            }
            for (Key second : keys) {
                if (first.name().compareTo(second.name()) < 0 && first.key().equals(second.key())
                        && first.modifier().equals(second.modifier()) && together(first.context(), second.context())) {
                    shares.add(first.name() + " + " + second.name());
                }
            }
            if (first.modifier().equals("NONE") && VANILLA.containsKey(first.key())) {
                shares.add(first.name() + " + " + VANILLA.get(first.key()));
            }
        }
        return shares;
    }

    @Test
    void theReaderFindsEveryKey() throws IOException {
        String source = Files.readString(root().resolve(SOURCE));
        int made = source.split("new KeyMapping\\(", -1).length - 1;
        assertEquals(made, keys().size(), "a key in " + SOURCE + " is written in a shape this test can't read");
    }

    @Test
    void noDefaultKeySharesAKeyUnlessTheShareIsKnown() throws IOException {
        assertEquals(new TreeSet<>(KNOWN.keySet()), shares(keys()),
                "default keys that share a key: give the new one another key, or list the share in KNOWN with why it is safe");
    }

    @Test
    void aShareIsFound() {
        List<Key> keys = List.of(new Key("a", "KeyConflictContext.IN_GAME", "NONE", "J"), new Key("b", "SeatKeyContext.HELM", "NONE", "J"),
                new Key("c", "SeatKeyContext.BODY", "NONE", "J"), new Key("d", "SeatKeyContext.HELM", "CONTROL", "J"),
                new Key("e", "SeatKeyContext.BODY", "NONE", "T"), new Key("f", "KeyConflictContext.IN_GAME", "NONE", "UNKNOWN"),
                new Key("g", "KeyConflictContext.IN_GAME", "NONE", "UNKNOWN"));
        assertEquals(Set.of("a + b", "a + c", "e + key.chat"), shares(keys));
    }
}
