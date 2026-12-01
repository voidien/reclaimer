package com.voidreclaimer.compat.cc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Every block entity type of ours has a CC: Tweaked peripheral, or a line under "Blocks with no peripheral" in
 * {@code docs/CC_PERIPHERALS.md} saying why it has none (the owner's answer of 2026-11-30, n1201a-x-cc-coverage-tests): the Dense Core and the
 * Relic Core slipped by with neither. A type is covered by a generic source registered in {@code CCCompat.Sources.all()} with a
 * {@code @LuaFunction} whose first parameter is the type's class or one it extends or implements (so the Bio Engine is covered by the Chemical
 * Thruster's functions), or by an {@code IPeripheral} registered on CC's block capability for every block of the type
 * ({@code CCCompat.Sources.registerCapabilities}). Read from the sources, as {@code CCPeripheralsListedTest} is, so it needs no game; the list of
 * reasons lives only on the page, so the reason and the check cannot drift apart.
 */
class EveryBlockEntityHasAPeripheralOrAReasonTest {
    private static final String JAVA = "src/main/java/";
    private static final Pattern REGISTRATION = Pattern.compile(
            "register\\(\"([a-z0-9_]+)\",\\s*\\(\\)\\s*->\\s*BlockEntityType\\.Builder\\.of\\(([\\w.]+)::new,(.*?)\\.build\\(null\\)", Pattern.DOTALL);
    private static final Pattern BLOCK = Pattern.compile("ModBlocks\\.([A-Z0-9_]+)");
    private static final Pattern FIRST_PARAMETER = Pattern.compile("@LuaFunction[^\\n]*\\n\\s*public[^(]*\\(\\s*(?:final\\s+)?([\\w.]+)\\s+\\w+\\s*[,)]");
    private static final Pattern CREATED = Pattern.compile("new\\s+([\\w.]+)\\s*\\(");
    private static final Pattern REASON = Pattern.compile("(?m)^- \\*\\*[^*]+\\*\\* \\(`([a-z0-9_]+)`\\): (.+)$");
    private static final Pattern GENERICS = Pattern.compile("<[^<>]*>");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private record Registered(String id, Path source, String className, Set<String> blocks) {}

    @Test
    void everyBlockEntityTypeHasAPeripheralOrAWrittenReason() throws IOException {
        Path root = root();
        Path registry = root.resolve(JAVA + "com/voidreclaimer/registry/ModBlockEntities.java");
        List<Registered> types = new ArrayList<>();
        Set<String> unread = new TreeSet<>();
        Matcher registration = REGISTRATION.matcher(Files.readString(registry));
        while (registration.find()) {
            Path source = source(root, registration.group(2), registry);
            if (source == null) {
                unread.add(registration.group(1) + " (" + registration.group(2) + ")");
                continue;
            }
            types.add(new Registered(registration.group(1), source, simple(registration.group(2)), names(BLOCK, registration.group(3))));
        }
        assertTrue(types.size() >= 50, "the scan found only " + types.size() + " block entity types in ModBlockEntities, so it has stopped working");
        assertEquals(Set.of(), unread, "block entity classes whose source the scan could not find");

        String compat = Files.readString(root.resolve(JAVA + "com/voidreclaimer/compat/cc/CCCompat.java"));
        Set<String> registeredSources = names(CREATED, between(compat, "List<dan200.computercraft.api.lua.GenericSource> all()", "static void registerCapabilities"));
        Set<String> capabilityBlocks = names(BLOCK, between(compat, "PeripheralCapability.get();", "static void registerUpgradeTypes"));
        assertTrue(registeredSources.size() >= 30, "the scan found only " + registeredSources.size() + " generic sources in CCCompat.Sources.all()");
        assertTrue(!capabilityBlocks.isEmpty(), "the scan found no blocks in CCCompat.Sources.registerCapabilities");

        // The classes the Lua functions of a registered generic source take first: what CC hands them is a block entity of that class.
        Set<String> served = new HashSet<>();
        try (Stream<Path> files = Files.walk(root.resolve(JAVA + "com/voidreclaimer/compat/cc"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                String name = file.getFileName().toString().replace(".java", "");
                if (registeredSources.stream().noneMatch(source -> source.equals(name) || source.startsWith(name + "."))) {
                    continue;
                }
                Matcher parameter = FIRST_PARAMETER.matcher(Files.readString(file));
                while (parameter.find()) {
                    served.add(simple(parameter.group(1)));
                }
            }
        }

        String page = Files.readString(root.resolve("docs/CC_PERIPHERALS.md"));
        String section = between(page, "\n## Blocks with no peripheral\n", "\n## ");
        Map<String, String> reasons = new TreeMap<>();
        Matcher reason = REASON.matcher(section);
        while (reason.find()) {
            reasons.put(reason.group(1), reason.group(2));
        }
        assertTrue(!reasons.isEmpty(), "no reasons read under \"Blocks with no peripheral\" in docs/CC_PERIPHERALS.md: has the section moved?");

        Set<String> neither = new TreeSet<>();
        Map<String, String> coveredAnyway = new LinkedHashMap<>();
        Set<String> ids = new HashSet<>();
        for (Registered type : types) {
            ids.add(type.id());
            Set<String> lineage = lineage(root, type.source(), type.className());
            boolean generic = lineage.stream().anyMatch(served::contains);
            boolean capability = !type.blocks().isEmpty() && capabilityBlocks.containsAll(type.blocks());
            if (generic || capability) {
                if (reasons.containsKey(type.id())) {
                    coveredAnyway.put(type.id(), generic ? "a generic source takes one of " + lineage : "its blocks are on CC's block capability");
                }
            } else if (!reasons.containsKey(type.id())) {
                neither.add(type.id() + " (" + type.className() + ")");
            }
        }
        assertEquals(Set.of(), neither, "block entity types with no CC: Tweaked peripheral and no reason under \"Blocks with no peripheral\" in docs/CC_PERIPHERALS.md:"
                + " give each a peripheral (the new-block skill), or a line there saying why it has none");
        assertEquals(Map.of(), coveredAnyway, "lines under \"Blocks with no peripheral\" in docs/CC_PERIPHERALS.md for block entity types that have a peripheral");
        Set<String> unknown = new TreeSet<>(reasons.keySet());
        unknown.removeAll(ids);
        assertEquals(Set.of(), unknown, "lines under \"Blocks with no peripheral\" in docs/CC_PERIPHERALS.md naming no block entity type of ModBlockEntities");
        reasons.forEach((id, why) -> assertTrue(why.length() >= 40, "the reason for " + id + " is too short to be one: " + why));
    }

    /** The class and every class or interface of ours it extends or implements, by simple name, and the first outside class each names. */
    private static Set<String> lineage(Path root, Path source, String className) throws IOException {
        Set<String> names = new HashSet<>();
        List<Path> sources = new ArrayList<>(List.of(source));
        List<String> classNames = new ArrayList<>(List.of(className));
        while (!sources.isEmpty()) {
            Path file = sources.removeLast();
            String name = classNames.removeLast();
            if (!names.add(name)) {
                continue;
            }
            Matcher declaration = Pattern.compile("(?:class|interface)\\s+" + name + "\\b([^{]*)\\{").matcher(Files.readString(file));
            if (!declaration.find()) {
                continue;
            }
            String header = declaration.group(1);
            while (GENERICS.matcher(header).find()) {
                header = GENERICS.matcher(header).replaceAll("");
            }
            for (String supertype : header.replaceAll("\\b(extends|implements)\\b", ",").split(",")) {
                String type = supertype.strip();
                if (type.isEmpty()) {
                    continue;
                }
                Path found = source(root, type, file);
                if (found == null) {
                    names.add(simple(type));
                } else {
                    sources.add(found);
                    classNames.add(simple(type));
                }
            }
        }
        return names;
    }

    /** The source file of {@code type} as named in {@code from}: a full name, an import, or a class of the same package; null for one not ours. */
    private static Path source(Path root, String type, Path from) throws IOException {
        if (type.contains(".")) {
            Path path = root.resolve(JAVA + type.replace('.', '/') + ".java");
            return Files.exists(path) ? path : null;
        }
        Matcher imported = Pattern.compile("(?m)^import\\s+([\\w.]+\\." + type + ");").matcher(Files.readString(from));
        if (imported.find()) {
            return source(root, imported.group(1), from);
        }
        Path sibling = from.resolveSibling(type + ".java");
        return Files.exists(sibling) ? sibling : null;
    }

    private static String simple(String type) {
        return type.substring(type.lastIndexOf('.') + 1);
    }

    private static Set<String> names(Pattern pattern, String text) {
        Set<String> names = new TreeSet<>();
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            names.add(matcher.group(1));
        }
        return names;
    }

    private static String between(String text, String start, String end) {
        int from = text.indexOf(start);
        assertTrue(from >= 0, "not found: " + start);
        int to = text.indexOf(end, from + start.length());
        return text.substring(from + start.length(), to < 0 ? text.length() : to);
    }
}
