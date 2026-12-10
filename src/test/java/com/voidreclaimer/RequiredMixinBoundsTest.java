package com.voidreclaimer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Every mod that a required mixin patches has an upper bound on its allowed version (the owner's answer n1201a-r-propulsion-range, 2026-11-30).
 * A required mixin that misses its target crashes the game at start, so a mod with an open range ({@code [1.1.5,)}) lets a player update
 * it past a rename and crash, where a capped range shows NeoForge's clear "wrong version" screen instead. The audit of 2026-11-30 found
 * Create Propulsion open while two required mixins and an accessor patch its thrusters.
 *
 * <p>This reads the mixin configs that {@code neoforge.mods.toml} lists, keeps the ones marked {@code "required": true} (the compat config
 * is optional and may miss), and collects every class each of their mixins names: the {@code @Mixin} targets and every class in a
 * descriptor string ({@code "Ldev/ryanhcode/sable/sublevel/ServerSubLevel;"}). Each class's package gives its mod (the table below), the
 * mods.toml template gives that mod's range property, and {@code gradle.properties} gives the range. A package the table doesn't know
 * fails too, so a mixin on a new mod is looked at once.
 */
class RequiredMixinBoundsTest {
    private static final Path ROOT = root();
    private static final String TEMPLATE = "src/main/templates/META-INF/neoforge.mods.toml";
    private static final String MIXIN_SOURCES = "src/main/java/com/voidreclaimer/mixin/";

    /**
     * Package to mod id, longest match wins. Minecraft is pinned to one version; NeoForge 21.1 runs only on that Minecraft, so its
     * classes go with it. Create bundles Flywheel, Ponder and Catnip, and Aeronautics bundles Simulated, at versions those mods' own
     * ranges choose.
     */
    private static final Map<String, String> MODS = new LinkedHashMap<>();

    static {
        MODS.put("net.minecraft", "minecraft");
        MODS.put("com.mojang", "minecraft");
        MODS.put("net.neoforged", "minecraft");
        MODS.put("com.simibubi.create", "create");
        MODS.put("dev.engine_room.flywheel", "create");
        MODS.put("net.createmod", "create");
        MODS.put("dev.ryanhcode.sable", "sable");
        MODS.put("dev.eriksonn.aeronautics", "aeronautics");
        MODS.put("dev.simulated_team.simulated", "aeronautics");
        MODS.put("dev.propulsionteam.propulsionsimulated", "createpropulsion");
        MODS.put("com.mrh0.createaddition", "createaddition");
        MODS.put("com.drmangotea.tfmg", "tfmg");
        MODS.put("de.nightstudio.light_bulb_addon_create_crafts_and__addions", "light_bulb_addon_create_crafts_and__addions");
        MODS.put("software.bernie.geckolib", "geckolib");
        MODS.put("mezz.jei", "jei");
        MODS.put("snownee.jade", "jade");
        MODS.put("dan200.computercraft", "computercraft");
    }

    private static final Pattern MIXIN = Pattern.compile("@Mixin\\s*\\(");
    private static final Pattern CLASS_LITERAL = Pattern.compile("([A-Za-z_][\\w.]*)\\.class\\b");
    private static final Pattern TARGETS = Pattern.compile("targets\\s*=\\s*(\\{[^}]*}|\"[^\"]*\")");
    private static final Pattern STRING = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final Pattern DESCRIPTOR = Pattern.compile("L([a-z_][\\w$]*(?:/[\\w$]+)+);");
    private static final Pattern IMPORT = Pattern.compile("(?m)^import\\s+([\\w.]+)\\s*;");
    private static final Pattern MIXIN_CONFIG = Pattern.compile("(?m)^config\\s*=\\s*\"\\$\\{mod_id}(\\.[\\w.]+)\"");
    private static final Pattern DEPENDENCY = Pattern.compile(
            "modId\\s*=\\s*\"([^\"]+)\"[^\\[]*?versionRange\\s*=\\s*\"\\$\\{([\\w]+)}\"");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    /** Whether a NeoForge (Maven) version range has a top: {@code [1.1.5,1.2)} and {@code [1.21.1]} do, {@code [1.1.5,)} doesn't. */
    static boolean hasUpperBound(String range) {
        String text = range.trim();
        if (text.isEmpty()) {
            return false;
        }
        char last = text.charAt(text.length() - 1);
        if (last != ']' && last != ')') {
            return false; // a bare version is a minimum only
        }
        int comma = text.lastIndexOf(',');
        int open = Math.max(text.lastIndexOf('['), text.lastIndexOf('('));
        if (comma < open) {
            return last == ']'; // [1.21.1] is exactly one version
        }
        return !text.substring(comma + 1, text.length() - 1).trim().isEmpty();
    }

    /** The mod id a class belongs to, or null when the table doesn't know its package. */
    static String modOf(String className) {
        String best = null;
        for (String prefix : MODS.keySet()) {
            if ((className.equals(prefix) || className.startsWith(prefix + "."))
                    && (best == null || prefix.length() > best.length())) {
                best = prefix;
            }
        }
        return best == null ? null : MODS.get(best);
    }

    /** The text of the first {@code @Mixin(...)}, its brackets matched. */
    private static String mixinAnnotation(String source) {
        Matcher matcher = MIXIN.matcher(source);
        if (!matcher.find()) {
            return null;
        }
        int depth = 1;
        int start = matcher.end();
        for (int i = start; i < source.length(); i++) {
            char c = source.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')' && --depth == 0) {
                return source.substring(start, i);
            }
        }
        return null;
    }

    /** Every class one mixin names: its targets and the classes in its descriptor strings. Problems go into {@code problems}. */
    private static Set<String> classesNamed(String mixin, String source, List<String> problems) {
        Set<String> classes = new TreeSet<>();
        String annotation = mixinAnnotation(source);
        if (annotation == null) {
            problems.add(mixin + " has no @Mixin to read");
            return classes;
        }
        Map<String, String> imports = new HashMap<>();
        Matcher importMatcher = IMPORT.matcher(source);
        while (importMatcher.find()) {
            String name = importMatcher.group(1);
            imports.put(name.substring(name.lastIndexOf('.') + 1), name);
        }
        Matcher literal = CLASS_LITERAL.matcher(annotation);
        while (literal.find()) {
            String written = literal.group(1);
            String first = written.contains(".") ? written.substring(0, written.indexOf('.')) : written;
            if (Character.isLowerCase(first.charAt(0))) {
                classes.add(written); // written out in full
            } else if (imports.containsKey(first)) {
                classes.add(imports.get(first) + written.substring(first.length()));
            } else {
                problems.add(mixin + " targets " + written + ", which this test can't find among its imports");
            }
        }
        Matcher targets = TARGETS.matcher(annotation);
        while (targets.find()) {
            Matcher string = STRING.matcher(targets.group(1));
            while (string.find()) {
                classes.add(string.group(1).replace('/', '.'));
            }
        }
        Matcher string = STRING.matcher(source);
        while (string.find()) {
            Matcher descriptor = DESCRIPTOR.matcher(string.group(1));
            while (descriptor.find()) {
                classes.add(descriptor.group(1).replace('/', '.'));
            }
        }
        return classes;
    }

    private static List<String> requiredMixins() throws IOException {
        return mixins(true);
    }

    /** The mixins of the configs {@code neoforge.mods.toml} lists whose {@code "required"} is {@code required}. */
    private static List<String> mixins(boolean required) throws IOException {
        String template = Files.readString(ROOT.resolve(TEMPLATE));
        List<String> mixins = new ArrayList<>();
        Matcher config = MIXIN_CONFIG.matcher(template);
        while (config.find()) {
            Path file = ROOT.resolve("src/main/resources/void_reclaimer" + config.group(1));
            JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            if ((json.has("required") && json.get("required").getAsBoolean()) != required) {
                continue;
            }
            assertEquals("com.voidreclaimer.mixin", json.get("package").getAsString(), file + ": this test reads mixins from " + MIXIN_SOURCES);
            for (String side : List.of("mixins", "client", "server")) {
                if (json.has(side)) {
                    JsonArray names = json.getAsJsonArray(side);
                    for (JsonElement name : names) {
                        mixins.add(name.getAsString());
                    }
                }
            }
        }
        return mixins;
    }

    @Test
    void everyModARequiredMixinPatchesHasAnUpperBound() throws IOException {
        Properties properties = new Properties();
        try (var reader = Files.newBufferedReader(ROOT.resolve("gradle.properties"))) {
            properties.load(reader);
        }
        Map<String, String> rangeProperty = new HashMap<>();
        Matcher dependency = DEPENDENCY.matcher(Files.readString(ROOT.resolve(TEMPLATE)));
        while (dependency.find()) {
            rangeProperty.put(dependency.group(1), dependency.group(2));
        }

        List<String> mixins = requiredMixins();
        assertTrue(mixins.size() > 10, "found only " + mixins.size() + " required mixins: the config moved?");
        List<String> problems = new ArrayList<>();
        Map<String, Set<String>> patchedBy = new TreeMap<>();
        for (String mixin : mixins) {
            Path source = ROOT.resolve(MIXIN_SOURCES + mixin.replace('.', '/') + ".java");
            if (!Files.exists(source)) {
                problems.add(mixin + " is in a required config but has no source at " + source);
                continue;
            }
            for (String className : classesNamed(mixin, Files.readString(source), problems)) {
                if (className.startsWith("java.") || className.startsWith("com.voidreclaimer.")) {
                    continue;
                }
                String mod = modOf(className);
                if (mod == null) {
                    problems.add(mixin + " names " + className + ", whose mod isn't in RequiredMixinBoundsTest's table: add its package");
                    continue;
                }
                patchedBy.computeIfAbsent(mod, key -> new TreeSet<>()).add(mixin);
            }
        }
        for (Map.Entry<String, Set<String>> entry : patchedBy.entrySet()) {
            String mod = entry.getKey();
            String property = rangeProperty.get(mod);
            if (property == null) {
                problems.add(mod + " is patched by " + entry.getValue() + " but has no versionRange in " + TEMPLATE);
                continue;
            }
            String range = properties.getProperty(property);
            if (range == null) {
                problems.add(mod + "'s range property " + property + " is not in gradle.properties");
            } else if (!hasUpperBound(range)) {
                problems.add(mod + " has no upper version bound (" + property + "=" + range + ") but required mixins patch it: "
                        + entry.getValue() + ". Cap it below the next minor version, or move the mixins to the compat config");
            }
        }
        assertTrue(patchedBy.containsKey("createpropulsion"), "the Propulsion hooks are no longer found: " + patchedBy.keySet());
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    /**
     * The optional hooks (the compat config, {@code "required": false}) on mods whose range has no top are said, not failed on
     * (n1201c-optional-hook-bounds): an optional mixin that misses its target after a rename stops applying without a word, so a mod
     * update past one shows up here as a line to check, printed and kept in {@code build/optional-mixin-bounds.txt}. A hook whose class
     * the package table does not know is said too. Fails only when the compat config can't be read or lists a required mixin.
     */
    @Test
    void optionalHooksOnModsWithNoUpperBoundAreLogged() throws IOException {
        List<String> optional = mixins(false);
        assertFalse(optional.isEmpty(), "found no optional mixins: the compat config moved?");
        List<String> required = requiredMixins();
        assertTrue(optional.stream().noneMatch(required::contains), "a mixin in both configs: " + optional);
        Properties properties = new Properties();
        try (var reader = Files.newBufferedReader(ROOT.resolve("gradle.properties"))) {
            properties.load(reader);
        }
        Map<String, String> rangeOf = new HashMap<>();
        Matcher dependency = DEPENDENCY.matcher(Files.readString(ROOT.resolve(TEMPLATE)));
        while (dependency.find()) {
            rangeOf.put(dependency.group(1), properties.getProperty(dependency.group(2), ""));
        }
        List<String> lines = new ArrayList<>();
        Map<String, Set<String>> patchedBy = new TreeMap<>();
        for (String mixin : optional) {
            Path source = ROOT.resolve(MIXIN_SOURCES + mixin.replace('.', '/') + ".java");
            assertTrue(Files.exists(source), mixin + " is in the compat config but has no source at " + source);
            for (String className : classesNamed(mixin, Files.readString(source), lines)) {
                if (className.startsWith("java.") || className.startsWith("com.voidreclaimer.")) {
                    continue;
                }
                String mod = modOf(className);
                if (mod == null) {
                    lines.add(mixin + " names " + className + ", whose mod isn't in RequiredMixinBoundsTest's table");
                } else {
                    patchedBy.computeIfAbsent(mod, key -> new TreeSet<>()).add(mixin);
                }
            }
        }
        lines.addAll(openRangeLines(patchedBy, rangeOf));
        String text = lines.isEmpty() ? "Every mod an optional hook patches has an upper version bound.\n" : String.join("\n", lines) + "\n";
        System.out.print("RequiredMixinBoundsTest, optional hooks (logged, not failed):\n" + text);
        Path out = ROOT.resolve("build/optional-mixin-bounds.txt");
        Files.createDirectories(out.getParent());
        Files.writeString(out, text);
    }

    /**
     * One line for each mod in {@code patchedBy} (mod to the optional hooks on it) whose range in {@code rangeOf} (mod to range, as
     * {@code gradle.properties} gives it) has no top, or that has no range at all; a capped mod gets none.
     */
    static List<String> openRangeLines(Map<String, Set<String>> patchedBy, Map<String, String> rangeOf) {
        List<String> lines = new ArrayList<>();
        for (Map.Entry<String, Set<String>> entry : new TreeMap<>(patchedBy).entrySet()) {
            String range = rangeOf.get(entry.getKey());
            if (range == null || range.isBlank()) {
                lines.add(entry.getKey() + " has no versionRange in " + TEMPLATE + ", and optional hooks patch it: " + entry.getValue());
            } else if (!hasUpperBound(range)) {
                lines.add(entry.getKey() + " has no upper version bound (" + range + ") and optional hooks patch it: " + entry.getValue()
                        + ". After an update, check each still applies (a missed target is skipped without a word)");
            }
        }
        return lines;
    }

    @Test
    void openRangeLinesNameOnlyTheModsWithNoTop() {
        Map<String, Set<String>> patchedBy = new TreeMap<>();
        patchedBy.put("capped", Set.of("AMixin"));
        patchedBy.put("open", Set.of("BMixin"));
        patchedBy.put("unlisted", Set.of("CMixin"));
        List<String> lines = openRangeLines(patchedBy, Map.of("capped", "[1.0,1.1)", "open", "[1.0,)"));
        assertEquals(2, lines.size(), lines.toString());
        assertTrue(lines.get(0).startsWith("open has no upper version bound ([1.0,)) and optional hooks patch it: [BMixin]"), lines.get(0));
        assertTrue(lines.get(1).startsWith("unlisted has no versionRange"), lines.get(1));
    }

    @Test
    void rangesWithAndWithoutATop() {
        assertTrue(hasUpperBound("[1.1.5,1.2)"));
        assertTrue(hasUpperBound("[1.21.1]"));
        assertTrue(hasUpperBound("(,2.0]"));
        assertTrue(hasUpperBound("[1.0,1.5),[2.0,2.1)"));
        assertFalse(hasUpperBound("[1.1.5,)"));
        assertFalse(hasUpperBound("[1.1.5, )"));
        assertFalse(hasUpperBound("1.1.5"));
        assertFalse(hasUpperBound("[1.0,1.5),[2.0,)"));
        assertFalse(hasUpperBound(""));
    }

    @Test
    void packagesFindTheirMods() {
        assertEquals("createpropulsion", modOf("dev.propulsionteam.propulsionsimulated.content.thruster.AbstractThrusterBlockEntity"));
        assertEquals("sable", modOf("dev.ryanhcode.sable.sublevel.ServerSubLevel"));
        assertEquals("minecraft", modOf("net.neoforged.neoforge.common.CommonHooks"));
        assertEquals(null, modOf("org.example.Thing"));
        assertEquals(null, modOf("com.simibubi.createx.Thing"));
    }
}
