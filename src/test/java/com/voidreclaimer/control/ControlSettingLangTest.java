package com.voidreclaimer.control;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Every setting of ours, and each option of a choice, is named in the lang (a Control Panel row shows the name, and a choice its option's).
 * Reads the {@code SETTINGS.register("<id>", ...)} calls of {@code control/ControlSettings.java} and the option ids of each one's
 * {@code List.of("...")} from its source, so it needs no game boot and runs in {@code fastTest}. The keys:
 * {@code control_setting.void_reclaimer.<id, / as .>} and {@code ...<id>.<option>}.
 */
class ControlSettingLangTest {
    private static final String SOURCE = "src/main/java/com/voidreclaimer/control/ControlSettings.java";
    private static final String LANG = "src/generated/resources/assets/void_reclaimer/lang/en_us.json";
    private static final Pattern REGISTER = Pattern.compile("\\bregister\\(\\s*\"([a-z0-9_./-]+)\"");
    private static final Pattern OPTIONS = Pattern.compile("\\bList\\.of\\(([^)]*)\\)");
    private static final Pattern STRING = Pattern.compile("\"([^\"]*)\"");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    /** Each registered id with its options, none for a setting that is no choice; a register call runs to the next. */
    static Map<String, List<String>> settings(String source) {
        String code = source.replaceAll("(?s)/\\*.*?\\*/|//[^\\n]*", "");
        Map<String, List<String>> found = new LinkedHashMap<>();
        Matcher register = REGISTER.matcher(code);
        List<int[]> spans = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        while (register.find()) {
            ids.add(register.group(1));
            spans.add(new int[] {register.end(), code.length()});
        }
        for (int i = 0; i < ids.size(); i++) {
            int end = i + 1 < ids.size() ? spans.get(i + 1)[0] : code.length();
            List<String> options = new ArrayList<>();
            Matcher list = OPTIONS.matcher(code.substring(spans.get(i)[0], end));
            while (list.find()) {
                Matcher string = STRING.matcher(list.group(1));
                while (string.find()) {
                    options.add(string.group(1));
                }
            }
            found.put(ids.get(i), options);
        }
        return found;
    }

    /** The lang keys the settings need. */
    static List<String> keys(Map<String, List<String>> settings) {
        List<String> keys = new ArrayList<>();
        settings.forEach((id, options) -> {
            String key = "control_setting.void_reclaimer." + id.replace('/', '.');
            keys.add(key);
            options.forEach(option -> keys.add(key + "." + option));
        });
        return keys;
    }

    @Test
    void theScanFindsRegisteredSettingsAndTheirOptions() {
        String sample = """
                // SETTINGS.register("commented/out", () -> null);
                public static final DeferredHolder<ControlSetting<?>, ControlSetting<?>> ON = SETTINGS.register("lamp/on", () -> new ControlSetting.Toggle<>(
                        Lamp.class, 0, Lamp::on, Lamp::setOn, lamp -> true, lamp -> true, Lamp::onText));
                public static final DeferredHolder<ControlSetting<?>, ControlSetting<?>> MODE = SETTINGS.register(
                        "lamp/mode", () -> new ControlSetting.Choice<>(Lamp.class, 10, List.of("steady", "blink"), Lamp::mode, Lamp::setMode,
                        lamp -> true, lamp -> true, Lamp::modeText));
                """;
        Map<String, List<String>> found = settings(sample);
        assertEquals(Map.of("lamp/on", List.of(), "lamp/mode", List.of("steady", "blink")), found);
        assertEquals(List.of("control_setting.void_reclaimer.lamp.on", "control_setting.void_reclaimer.lamp.mode",
                "control_setting.void_reclaimer.lamp.mode.steady", "control_setting.void_reclaimer.lamp.mode.blink"), keys(found));
    }

    @Test
    void everySettingOfOursAndEachOptionIsNamedInTheLang() throws IOException {
        Path root = root();
        JsonObject lang = JsonParser.parseString(Files.readString(root.resolve(LANG))).getAsJsonObject();
        List<String> missing = keys(settings(Files.readString(root.resolve(SOURCE)))).stream().filter(key -> !lang.has(key)).toList();
        assertEquals(List.of(), missing, "settings in " + SOURCE + " with no name in " + LANG + " (add them to ModLangProvider and run runData)");
    }
}
