package com.voidreclaimer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.junit.jupiter.api.Test;

class ConfigStaleTest {
    private static final String SNAPSHOT = "/config_defaults.txt";

    /**
     * Every numeric, yes-or-no and named-choice option's default is in {@code config_defaults.txt}, and one that changed has its old value on
     * {@link ConfigStale#changed}, {@link ConfigStale#changedFlags} or {@link ConfigStale#changedEnums}: a default changed with no entry would leave an old config file on
     * it with no warning (the idea t1123b-config-stale-pair; twelve defaults had changed that way before it, config-stale-fill). The
     * common config has no string or list option, and {@link #everyOptionIsOfAKindTheSnapshotHolds} keeps it so. The snapshot is a file to keep current: when a default changes this fails until the line reads the
     * new value, and the message names the entry to add.
     */
    @Test
    void everyChangedDefaultIsInTheSnapshotAndItsOldValueIsOnTheList() throws IOException {
        Map<String, String> now = new TreeMap<>();
        Set<String> named = new HashSet<>();
        defaults(Config.SPEC.getSpec(), new ArrayList<>(), now, named);
        Map<String, String> snapshot = snapshot();
        List<String> problems = new ArrayList<>();
        for (Map.Entry<String, String> option : now.entrySet()) {
            String path = option.getKey();
            String was = snapshot.get(path);
            if (was == null) {
                problems.add(path + " is not in config_defaults.txt: add the line " + path + "=" + option.getValue());
            } else if (!was.equals(option.getValue())) {
                problems.add(problem(path, was, option.getValue(), named.contains(path)));
            }
        }
        for (String path : snapshot.keySet()) {
            if (!now.containsKey(path)) {
                problems.add(path + " is in config_defaults.txt and is no numeric, yes-or-no or named-choice option: delete the line (an option gone or renamed)");
            }
        }
        if (!problems.isEmpty()) {
            Path corrected = Path.of("build", "config_defaults.txt");
            Files.createDirectories(corrected.getParent());
            Files.writeString(corrected, text(now), StandardCharsets.UTF_8);
            problems.add("the whole file for today's defaults is in " + corrected);
        }
        assertEquals(List.of(), problems);
    }

    /**
     * What to do about an option whose default is {@code now} and whose snapshot line reads {@code was}: which list its old value
     * belongs on (by the kind of the option: {@code named} for a named choice, else true or false, else a number), and whether it is there.
     */
    static String problem(String path, String was, String now, boolean named) {
        boolean flag = !named && (was.equals("true") || was.equals("false"));
        boolean listed = named
                ? ConfigStale.changedEnums().stream()
                        .anyMatch(changed -> String.join(".", changed.option().getPath()).equals(path) && changed.was().equals(was))
                : flag
                        ? ConfigStale.changedFlags().stream()
                                .anyMatch(changed -> String.join(".", changed.option().getPath()).equals(path) && changed.was() == Boolean.parseBoolean(was))
                        : ConfigStale.changed().stream()
                                .anyMatch(changed -> String.join(".", changed.option().getPath()).equals(path) && changed.was() == Double.parseDouble(was));
        String list = named ? "ConfigStale.changedEnums" : flag ? "ConfigStale.changedFlags" : "ConfigStale.changed";
        String entry = named ? "ChangedEnum(Config.<FIELD>, \"" + was + "\"" : (flag ? "ChangedFlag" : "Changed") + "(Config.<FIELD>, " + was;
        return path + " was " + was + " in config_defaults.txt and is " + now + " now: "
                + (listed ? "its old value is on " + list + ", so set the line to " + now
                        : "add new " + entry + ", \"<today>\") to " + list + ", and set the line to " + now);
    }

    @Test
    void aNamedChoiceIsHeldInTheSnapshotAndAChangedOneAsksForItsEntry() throws IOException {
        // link.shellPrices is the one named choice today: its default is a line of the snapshot like any number's.
        assertEquals(Config.LINK_SHELL_PRICES.getDefault().name(), snapshot().get("link.shellPrices"));
        assertEquals("link.shellPrices was DUST in config_defaults.txt and is PARTS now: add new ChangedEnum(Config.<FIELD>, \"DUST\","
                + " \"<today>\") to ConfigStale.changedEnums, and set the line to PARTS", problem("link.shellPrices", "DUST", "PARTS", true));
    }

    @Test
    void aNamedChoiceLeftAtItsOldDefaultIsNamedWithTheNewOne() {
        assertEquals("Config link.shellPrices is DUST, its default before 2026-11-27; the default now is PARTS. Delete its line in"
                + " void_reclaimer-common.toml to take the new one.", ConfigStale.warning("link.shellPrices", "DUST", "DUST", "PARTS", "2026-11-27"));
        assertNull(ConfigStale.warning("link.shellPrices", "PARTS", "DUST", "PARTS", "2026-11-27"), "at today's default");
        assertNull(ConfigStale.warning("link.shellPrices", "DUST", "DUST", "DUST", "2026-11-27"), "a default changed back");
        for (ConfigStale.ChangedEnum changed : ConfigStale.changedEnums()) {
            assertNotEquals(changed.was(), changed.option().getDefault().name(), String.join(".", changed.option().getPath()));
        }
    }

    @Test
    void everyOptionOnTheListIsInTheSnapshot() throws IOException {
        Map<String, String> snapshot = snapshot();
        for (ConfigStale.Changed changed : ConfigStale.changed()) {
            String path = String.join(".", changed.option().getPath());
            assertTrue(snapshot.containsKey(path), path + " is on ConfigStale.changed and not in config_defaults.txt");
        }
        for (ConfigStale.ChangedFlag changed : ConfigStale.changedFlags()) {
            String path = String.join(".", changed.option().getPath());
            assertTrue(snapshot.containsKey(path), path + " is on ConfigStale.changedFlags and not in config_defaults.txt");
        }
        for (ConfigStale.ChangedEnum changed : ConfigStale.changedEnums()) {
            String path = String.join(".", changed.option().getPath());
            assertTrue(snapshot.containsKey(path), path + " is on ConfigStale.changedEnums and not in config_defaults.txt");
        }
    }

    /**
     * Every option of the common config is a number, a yes-or-no or a named choice, the kinds {@code config_defaults.txt} and
     * {@link ConfigStale} hold (known issue L219, closed by this test): a string or list option would be in neither, so an old file keeping
     * its old default would get no warning. The first such option fails here until a kind for it is added to both.
     */
    @Test
    void everyOptionIsOfAKindTheSnapshotHolds() {
        List<String> unheld = new ArrayList<>();
        unheld(Config.SPEC.getSpec(), new ArrayList<>(), unheld);
        assertEquals(List.of(), unheld, "options whose default config_defaults.txt and ConfigStale cannot hold (a string or a list): give"
                + " ConfigStale a Changed kind for it, with its list, its warning at load and its line in config_defaults.txt, first");
    }

    /** The path and default type of every option whose default is not a number, a yes-or-no or a named choice. */
    static void unheld(UnmodifiableConfig level, List<String> path, List<String> into) {
        for (Map.Entry<String, Object> entry : level.valueMap().entrySet()) {
            List<String> at = new ArrayList<>(path);
            at.add(entry.getKey());
            if (entry.getValue() instanceof UnmodifiableConfig section) {
                unheld(section, at, into);
            } else if (entry.getValue() instanceof ModConfigSpec.ValueSpec value
                    && !(value.getDefault() instanceof Number || value.getDefault() instanceof Boolean || value.getDefault() instanceof Enum<?>)) {
                into.add(String.join(".", at) + " (" + (value.getDefault() == null ? "no default" : value.getDefault().getClass().getSimpleName()) + ")");
            }
        }
    }

    /** The path and default of every option whose default is a number, a yes-or-no or a named choice ({@code named} takes those paths). */
    static void defaults(UnmodifiableConfig level, List<String> path, Map<String, String> into, Set<String> named) {
        for (Map.Entry<String, Object> entry : level.valueMap().entrySet()) {
            List<String> at = new ArrayList<>(path);
            at.add(entry.getKey());
            if (entry.getValue() instanceof UnmodifiableConfig section) {
                defaults(section, at, into, named);
            } else if (entry.getValue() instanceof ModConfigSpec.ValueSpec value && (value.getDefault() instanceof Number || value.getDefault() instanceof Boolean)) {
                into.put(String.join(".", at), value.getDefault().toString());
            } else if (entry.getValue() instanceof ModConfigSpec.ValueSpec value && value.getDefault() instanceof Enum<?> choice) {
                into.put(String.join(".", at), choice.name());
                named.add(String.join(".", at));
            }
        }
    }

    private static Map<String, String> snapshot() throws IOException {
        return snapshot(SNAPSHOT);
    }

    /** The {@code path=default} lines of the snapshot at {@code resource}, a test resource. */
    static Map<String, String> snapshot(String resource) throws IOException {
        Map<String, String> snapshot = new TreeMap<>();
        try (InputStream in = ConfigStaleTest.class.getResourceAsStream(resource)) {
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
                if (!line.isBlank() && !line.startsWith("#")) {
                    int equals = line.indexOf('=');
                    snapshot.put(line.substring(0, equals), line.substring(equals + 1).strip());
                }
            }
        }
        return snapshot;
    }

    private static String text(Map<String, String> defaults) {
        StringBuilder text = new StringBuilder(HEADER);
        defaults.forEach((path, value) -> text.append(path).append('=').append(value).append('\n'));
        return text.toString();
    }

    private static final String HEADER = """
            # The default of every numeric, yes-or-no and named-choice option of the common config (Config.SPEC), one `path=default` a
            # line: ConfigStaleTest holds it against the code. When a default changes the test fails: add the old value to
            # ConfigStale.changed (a number), ConfigStale.changedFlags (true or false) or ConfigStale.changedEnums (a name), so a config
            # file that kept it is warned about at load, then set the line here to the new one. A new option needs its line too.
            """;

    @Test
    void aValueLeftAtAnOldDefaultIsNamedWithTheNewOne() {
        assertEquals("Config spin.spinThreshold is 0.1, its default before 2026-11-10; the default now is 0.25. Delete its line in"
                + " void_reclaimer-common.toml to take the new one.", ConfigStale.warning("spin.spinThreshold", 0.1, 0.1, 0.25, "2026-11-10"));
        assertEquals("Config station.coreChestSlots is 27, its default before 2026-11-11; the default now is 16. Delete its line in"
                + " void_reclaimer-common.toml to take the new one.", ConfigStale.warning("station.coreChestSlots", 27, 27, 16, "2026-11-11"));
        assertNull(ConfigStale.warning("spin.spinThreshold", 0.25, 0.1, 0.25, "2026-11-10"), "at today's default");
        assertNull(ConfigStale.warning("spin.spinThreshold", 0.5, 0.1, 0.25, "2026-11-10"), "a value of the player's own");
        assertNull(ConfigStale.warning("spin.spinThreshold", 0.1, 0.1, 0.1, "2026-11-10"), "a default changed back");
    }

    @Test
    void aYesOrNoLeftAtItsOldDefaultIsNamedWithTheNewOne() {
        assertEquals("Config crash.wearsFirst is true, its default before 2026-11-13; the default now is false. Delete its line in"
                + " void_reclaimer-common.toml to take the new one.", ConfigStale.warning("crash.wearsFirst", true, true, false, "2026-11-13"));
        assertEquals("Config x.y is false, its default before 2026-11-20; the default now is true. Delete its line in"
                + " void_reclaimer-common.toml to take the new one.", ConfigStale.warning("x.y", false, false, true, "2026-11-20"));
        assertNull(ConfigStale.warning("crash.wearsFirst", false, true, false, "2026-11-13"), "at today's default");
        assertNull(ConfigStale.warning("crash.wearsFirst", true, true, true, "2026-11-13"), "a default changed back");
    }

    @Test
    void everyOldYesOrNoListedDiffersFromTodays() {
        for (ConfigStale.ChangedFlag changed : ConfigStale.changedFlags()) {
            assertNotEquals(changed.was(), changed.option().getDefault().booleanValue(), String.join(".", changed.option().getPath()));
        }
    }

    @Test
    void crashWearsFirstIsOnTheListWithItsOldDefault() {
        // It was off from 2026-11-13 (5002525f4) and is on again (the owner's answer of 2026-12-13): a file written then keeps it off.
        boolean listed = ConfigStale.changedFlags().stream().anyMatch(changed -> changed.option() == Config.CRASH_WEARS_FIRST && !changed.was());
        assertTrue(listed, "crash.wearsFirst (false before 2026-12-13) is not on ConfigStale.changedFlags");
    }

    @Test
    void everyOldDefaultListedDiffersFromTodays() {
        for (ConfigStale.Changed changed : ConfigStale.changed()) {
            assertNotEquals(changed.was(), changed.option().getDefault().doubleValue(), String.join(".", changed.option().getPath()));
        }
    }
}
