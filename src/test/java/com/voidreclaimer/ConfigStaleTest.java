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
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.junit.jupiter.api.Test;

class ConfigStaleTest {
    private static final String SNAPSHOT = "/config_defaults.txt";

    /**
     * Every numeric option's default is in {@code config_defaults.txt}, and one that changed has its old value on
     * {@link ConfigStale#changed}: a default changed with no entry would leave an old config file on it with no warning (the idea
     * t1123b-config-stale-pair; twelve defaults had changed that way before it, config-stale-fill). The snapshot is a file to keep
     * current: when a default changes this fails until the line reads the new value, and the message names the entry to add.
     */
    @Test
    void everyChangedDefaultIsInTheSnapshotAndItsOldValueIsOnTheList() throws IOException {
        Map<String, String> now = new TreeMap<>();
        defaults(Config.SPEC.getSpec(), new ArrayList<>(), now);
        Map<String, String> snapshot = snapshot();
        List<String> problems = new ArrayList<>();
        for (Map.Entry<String, String> option : now.entrySet()) {
            String path = option.getKey();
            String was = snapshot.get(path);
            if (was == null) {
                problems.add(path + " is not in config_defaults.txt: add the line " + path + "=" + option.getValue());
            } else if (!was.equals(option.getValue())) {
                boolean listed = ConfigStale.changed().stream()
                        .anyMatch(changed -> String.join(".", changed.option().getPath()).equals(path) && changed.was() == Double.parseDouble(was));
                problems.add(path + " was " + was + " in config_defaults.txt and is " + option.getValue() + " now: "
                        + (listed ? "its old value is on ConfigStale.changed, so set the line to " + option.getValue()
                                : "add new Changed(Config.<FIELD>, " + was + ", \"<today>\") to ConfigStale.changed, and set the line to " + option.getValue()));
            }
        }
        for (String path : snapshot.keySet()) {
            if (!now.containsKey(path)) {
                problems.add(path + " is in config_defaults.txt and is no numeric option: delete the line (an option gone or renamed)");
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

    @Test
    void everyOptionOnTheListIsInTheSnapshot() throws IOException {
        Map<String, String> snapshot = snapshot();
        for (ConfigStale.Changed changed : ConfigStale.changed()) {
            String path = String.join(".", changed.option().getPath());
            assertTrue(snapshot.containsKey(path), path + " is on ConfigStale.changed and not in config_defaults.txt");
        }
    }

    /** The path and default of every option whose default is a number, in the order of the file. */
    private static void defaults(UnmodifiableConfig level, List<String> path, Map<String, String> into) {
        for (Map.Entry<String, Object> entry : level.valueMap().entrySet()) {
            List<String> at = new ArrayList<>(path);
            at.add(entry.getKey());
            if (entry.getValue() instanceof UnmodifiableConfig section) {
                defaults(section, at, into);
            } else if (entry.getValue() instanceof ModConfigSpec.ValueSpec value && value.getDefault() instanceof Number number) {
                into.put(String.join(".", at), number.toString());
            }
        }
    }

    private static Map<String, String> snapshot() throws IOException {
        Map<String, String> snapshot = new TreeMap<>();
        try (InputStream in = ConfigStaleTest.class.getResourceAsStream(SNAPSHOT)) {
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
            # The default of every numeric option of the common config (Config.SPEC), one `path=default` a line: ConfigStaleTest holds
            # it against the code. When a default changes the test fails: add the old value to ConfigStale.changed (so a config file
            # that kept it is warned about at load), then set the line here to the new one. A new option needs its line too.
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
    void everyOldDefaultListedDiffersFromTodays() {
        for (ConfigStale.Changed changed : ConfigStale.changed()) {
            assertNotEquals(changed.was(), changed.option().getDefault().doubleValue(), String.join(".", changed.option().getPath()));
        }
    }
}
