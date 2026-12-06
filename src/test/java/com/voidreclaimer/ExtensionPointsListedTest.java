package com.voidreclaimer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Every extension point is in {@code docs/design/extension-points.md} (CLAUDE.md, "Extensibility", rule 8), and every enum is a fixed set
 * listed there (rule 2). The full mod review of 2026-11-06 found a registry, eight data components and twelve enums missing from it. This
 * reads the source, so a new one is caught however it is added.
 */
class ExtensionPointsListedTest {
    private static final Path ROOT = root();
    private static final String LIST = "docs/design/extension-points.md";
    private static final String FIXED = "## Fixed sets";

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private static String list() throws IOException {
        return Files.readString(ROOT.resolve(LIST));
    }

    private static String java(String path) throws IOException {
        return Files.readString(ROOT.resolve("src/main/java/com/voidreclaimer").resolve(path));
    }

    private static Set<String> found(Pattern pattern, String text) {
        Set<String> names = new TreeSet<>();
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            names.add(matcher.group(1));
        }
        return names;
    }

    private static int count(Pattern pattern, String text) {
        int count = 0;
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            count++;
        }
        return count;
    }

    /**
     * The names {@code name} finds in {@code file}, once each of the file's {@code call}s has given one: a call written in a form the
     * name pattern misses (the name on the next line, say) fails here instead of passing unlisted. The 2026-11-30 audit found four data
     * components the old pattern could not read.
     */
    private static Set<String> scanned(Pattern name, Pattern call, String file) throws IOException {
        String text = java(file);
        int calls = count(call, text);
        int names = count(name, text);
        assertEquals(calls, names, file + " makes " + calls + " calls, but the scan read a name in only " + names
                + ": one is written in a form the scan's pattern misses");
        return found(name, text);
    }

    /** The names that don't appear in the list as a whole word: {@code size_class} doesn't count inside {@code size_classes}. */
    private static Set<String> notListed(Set<String> names, String list) {
        Set<String> missing = new TreeSet<>();
        for (String name : names) {
            if (!Pattern.compile("(?<![\\w-])" + Pattern.quote(name) + "(?![\\w-])").matcher(list).find()) {
                missing.add(name);
            }
        }
        return missing;
    }

    @Test
    void everyRegistryIsListed() throws IOException {
        Set<String> registries = scanned(Pattern.compile("\\bkey\\(\\s*\"([a-z_0-9]+)\"\\s*\\)"), Pattern.compile("\\bkey\\((?!String\\b)"),
                "api/VoidReclaimerRegistries.java");
        assertTrue(registries.size() > 15, "the scan found only " + registries + ", so it has stopped working");
        assertEquals(Set.of(), notListed(registries, list()), "registries missing from " + LIST);
    }

    @Test
    void everyDataComponentIsListed() throws IOException {
        Set<String> components = scanned(Pattern.compile("register\\w*\\(\\s*\"([a-z_0-9/]+)\""), Pattern.compile("register\\w*\\("),
                "registry/ModDataComponents.java");
        assertTrue(components.size() > 10, "the scan found only " + components + ", so it has stopped working");
        assertEquals(Set.of(), notListed(components, list()), "data components missing from " + LIST);
    }

    /** An advancement trigger is listed as {@code `void_reclaimer:<name>` advancement trigger}: its bare name is too common a word. */
    @Test
    void everyAdvancementTriggerIsListed() throws IOException {
        Set<String> triggers = scanned(Pattern.compile("register\\w*\\(\\s*\"([a-z_0-9/]+)\""), Pattern.compile("register\\w*\\("),
                "registry/ModTriggers.java");
        assertTrue(!triggers.isEmpty(), "the scan found no trigger in registry/ModTriggers.java, so it has stopped working");
        String list = list();
        Set<String> missing = new TreeSet<>();
        for (String name : triggers) {
            if (!list.contains("`" + VoidReclaimer.MOD_ID + ":" + name + "` advancement trigger")) {
                missing.add(name);
            }
        }
        assertEquals(Set.of(), missing, "advancement triggers missing from " + LIST);
    }

    @Test
    void everyEventIsListed() throws IOException {
        Set<String> events = new TreeSet<>();
        try (Stream<Path> files = Files.list(ROOT.resolve("src/main/java/com/voidreclaimer/api/event"))) {
            files.map(path -> path.getFileName().toString()).filter(name -> name.endsWith(".java") && !name.equals("package-info.java"))
                    .map(name -> name.substring(0, name.length() - ".java".length())).forEach(events::add);
        }
        assertTrue(events.size() > 20, "the scan found only " + events + ", so it has stopped working");
        assertEquals(Set.of(), notListed(events, list()), "events missing from " + LIST);
    }

    /**
     * An enum is named in "Fixed sets" by its name ({@code `HostRole`}), with its file's class ({@code Archives.State}), or, after a
     * sibling from the same file, as {@code `.Action`}. A single-instance enum, whose one constant is {@code INSTANCE}, is the usual Java
     * singleton, not a set, and needs no line (n1205f-idea-extension-list-skip-singletons: a Jade provider cost a whole ship run).
     */
    @Test
    void everyEnumIsAFixedSet() throws IOException {
        String list = list();
        assertTrue(list.contains(FIXED), LIST + " has no \"" + FIXED + "\" section");
        String fixed = list.substring(list.indexOf(FIXED));
        Pattern declaration = Pattern.compile("(?m)^[^/*\\n]*\\benum\\s+(\\w+)");
        Pattern singleton = Pattern.compile("(?m)^[^/*\\n]*\\benum\\s+(\\w+)[^{;]*\\{\\s*INSTANCE\\s*;");
        Set<String> enums = new TreeSet<>();
        Set<String> missing = new TreeSet<>();
        Set<String> skipped = new TreeSet<>();
        try (Stream<Path> files = Files.walk(ROOT.resolve("src/main/java"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String owner = file.getFileName().toString().replace(".java", "");
                String text = Files.readString(file);
                Set<String> singletons = found(singleton, text);
                for (String name : found(declaration, text)) {
                    enums.add(name);
                    if (singletons.contains(name)) {
                        skipped.add(name);
                        continue;
                    }
                    boolean listed = fixed.contains("`" + name + "`") || fixed.contains(owner + "." + name)
                            || (fixed.contains("`." + name + "`") && fixed.contains(owner));
                    if (!listed) {
                        missing.add(ROOT.resolve("src/main/java").relativize(file) + ": " + name);
                    }
                }
            }
        }
        assertTrue(enums.size() > 30, "the scan found only " + enums + ", so it has stopped working");
        assertTrue(skipped.contains("MachineLines") && skipped.contains("WearLine"), "the singleton skip missed the Jade providers: " + skipped);
        assertEquals(Set.of(), missing, "enums that aren't a fixed set in " + LIST + " (make it a registry, or list it with why it is fixed)");
    }
}
