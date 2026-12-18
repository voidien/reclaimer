package com.voidreclaimer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.client.ClientConfigStale;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** {@link ConfigStaleTest} for the client config: {@code client_config_defaults.txt} against {@link ClientConfig}'s defaults and {@link ClientConfigStale}'s lists. */
class ClientConfigStaleTest {
    private static final String SNAPSHOT = "/client_config_defaults.txt";

    /** The client's list options, whose default is empty and has no stale warning: any other string or list option fails the kind test. */
    private static final Set<String> LISTS = Set.of("hud.clusterScales", "hud.hiddenLayers");

    /**
     * Every numeric, yes-or-no and named-choice client option's default is in {@code client_config_defaults.txt}, and one that changed has
     * its old value on {@link ClientConfigStale#changed}, {@link ClientConfigStale#changedFlags} or {@link ClientConfigStale#changedEnums}.
     * When a default changes this fails until the line reads the new value, and the message names the entry to add.
     */
    @Test
    void everyChangedDefaultIsInTheSnapshotAndItsOldValueIsOnTheList() throws IOException {
        Map<String, String> now = new TreeMap<>();
        Set<String> named = new HashSet<>();
        ConfigStaleTest.defaults(ClientConfig.SPEC.getSpec(), new ArrayList<>(), now, named);
        Map<String, String> snapshot = ConfigStaleTest.snapshot(SNAPSHOT);
        List<String> problems = new ArrayList<>();
        for (Map.Entry<String, String> option : now.entrySet()) {
            String path = option.getKey();
            String was = snapshot.get(path);
            if (was == null) {
                problems.add(path + " is not in client_config_defaults.txt: add the line " + path + "=" + option.getValue());
            } else if (!was.equals(option.getValue())) {
                problems.add(problem(path, was, option.getValue(), named.contains(path)));
            }
        }
        for (String path : snapshot.keySet()) {
            if (!now.containsKey(path)) {
                problems.add(path + " is in client_config_defaults.txt and is no numeric, yes-or-no or named-choice option: delete the line"
                        + " (an option gone or renamed)");
            }
        }
        if (!problems.isEmpty()) {
            Path corrected = Path.of("build", "client_config_defaults.txt");
            Files.createDirectories(corrected.getParent());
            StringBuilder text = new StringBuilder(HEADER);
            now.forEach((path, value) -> text.append(path).append('=').append(value).append('\n'));
            Files.writeString(corrected, text.toString(), StandardCharsets.UTF_8);
            problems.add("the whole file for today's defaults is in " + corrected);
        }
        assertEquals(List.of(), problems);
    }

    /** What to do about a client option whose default is {@code now} and whose snapshot line reads {@code was}. */
    static String problem(String path, String was, String now, boolean named) {
        boolean flag = !named && (was.equals("true") || was.equals("false"));
        boolean listed = named
                ? ClientConfigStale.changedEnums().stream()
                        .anyMatch(changed -> String.join(".", changed.option().getPath()).equals(path) && changed.was().equals(was))
                : flag
                        ? ClientConfigStale.changedFlags().stream()
                                .anyMatch(changed -> String.join(".", changed.option().getPath()).equals(path) && changed.was() == Boolean.parseBoolean(was))
                        : ClientConfigStale.changed().stream()
                                .anyMatch(changed -> String.join(".", changed.option().getPath()).equals(path) && changed.was() == Double.parseDouble(was));
        String list = named ? "ClientConfigStale.changedEnums" : flag ? "ClientConfigStale.changedFlags" : "ClientConfigStale.changed";
        String entry = named ? "ChangedEnum(ClientConfig.<FIELD>, \"" + was + "\"" : (flag ? "ChangedFlag" : "Changed") + "(ClientConfig.<FIELD>, " + was;
        return path + " was " + was + " in client_config_defaults.txt and is " + now + " now: "
                + (listed ? "its old value is on " + list + ", so set the line to " + now
                        : "add new ConfigStale." + entry + ", \"<today>\") to " + list + ", and set the line to " + now);
    }

    @Test
    void aChangedDefaultAsksForItsEntryOnTheClientList() throws IOException {
        assertEquals(ClientConfig.HUD_MODE.getDefault().name(), ConfigStaleTest.snapshot(SNAPSHOT).get("hud.mode"));
        assertEquals("sensor.cockpitCamera was false in client_config_defaults.txt and is true now: add new"
                + " ConfigStale.ChangedFlag(ClientConfig.<FIELD>, false, \"<today>\") to ClientConfigStale.changedFlags, and set the line to true",
                problem("sensor.cockpitCamera", "false", "true", false));
    }

    @Test
    void aValueLeftAtAnOldDefaultNamesTheClientFile() {
        assertEquals("Config hud.plateOpacityPercent is 100, its default before 2026-12-02; the default now is 50. Delete its line in"
                + " void_reclaimer-client.toml to take the new one.",
                ConfigStale.warning("hud.plateOpacityPercent", 100, 100, 50, "2026-12-02", ClientConfigStale.FILE));
        assertNull(ConfigStale.warning("hud.plateOpacityPercent", 50, 100, 50, "2026-12-02", ClientConfigStale.FILE), "at today's default");
    }

    @Test
    void everyOptionOnTheListsIsInTheSnapshotAndDiffersFromToday() throws IOException {
        Map<String, String> snapshot = ConfigStaleTest.snapshot(SNAPSHOT);
        for (ConfigStale.Changed changed : ClientConfigStale.changed()) {
            String path = String.join(".", changed.option().getPath());
            assertTrue(snapshot.containsKey(path), path + " is on ClientConfigStale.changed and not in client_config_defaults.txt");
            assertNotEquals(changed.was(), changed.option().getDefault().doubleValue(), path);
        }
        for (ConfigStale.ChangedFlag changed : ClientConfigStale.changedFlags()) {
            String path = String.join(".", changed.option().getPath());
            assertTrue(snapshot.containsKey(path), path + " is on ClientConfigStale.changedFlags and not in client_config_defaults.txt");
            assertNotEquals(changed.was(), changed.option().getDefault().booleanValue(), path);
        }
        for (ConfigStale.ChangedEnum changed : ClientConfigStale.changedEnums()) {
            String path = String.join(".", changed.option().getPath());
            assertTrue(snapshot.containsKey(path), path + " is on ClientConfigStale.changedEnums and not in client_config_defaults.txt");
            assertNotEquals(changed.was(), changed.option().getDefault().name(), path);
        }
    }

    /** Every client option is a number, a yes-or-no or a named choice, or one of the two known {@link #LISTS}: a new string or list option fails here. */
    @Test
    void everyOptionIsOfAKindTheSnapshotHolds() {
        List<String> unheld = new ArrayList<>();
        ConfigStaleTest.unheld(ClientConfig.SPEC.getSpec(), new ArrayList<>(), unheld);
        unheld.removeIf(option -> LISTS.contains(option.substring(0, option.indexOf(' '))));
        assertEquals(List.of(), unheld, "client options whose default client_config_defaults.txt and ClientConfigStale cannot hold (a string or a"
                + " list): give ConfigStale a Changed kind for it first, or add it to LISTS if an old default of it needs no warning");
    }

    private static final String HEADER = """
            # The default of every numeric, yes-or-no and named-choice option of the client config (ClientConfig.SPEC), one `path=default`
            # a line: ClientConfigStaleTest holds it against the code. When a default changes the test fails: add the old value to
            # ClientConfigStale.changed (a number), ClientConfigStale.changedFlags (true or false) or ClientConfigStale.changedEnums (a name),
            # so a client config file that kept it is warned about at load, then set the line here to the new one. A new option needs its
            # line too.
            """;
}
