package com.voidreclaimer.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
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
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Every registry alias of ours ({@code ITEMS.addAlias(old, new)}) points at an id that is still registered, and its old id is no longer
 * one. An alias whose target was renamed or removed fails quietly: the old worlds' items read as air with no error. Reads the sources
 * and the generated names, so it needs no game.
 *
 * <p>A target is either a holder's {@code X.getId()}, resolved through {@code X}'s declaration in the register's own file (its first
 * string literal, or the {@code ModBlocks} holder a block item wraps), or a written {@code VoidReclaimer.id("name")}. The registered ids
 * are the names the generated lang file gives ({@code item.void_reclaimer.*} for items, {@code block.void_reclaimer.*} for blocks) and,
 * for items, the generated item models: every registered item has one or the other. An alias in any other register, or a target in
 * another form, fails until this test learns it.
 */
class AliasTargetsTest {
    private static final Path ROOT = root();
    private static final Path SOURCES = ROOT.resolve("src/main/java/com/voidreclaimer");
    private static final Path GENERATED = ROOT.resolve("src/generated/resources/assets/void_reclaimer");
    private static final Path MOD_ITEMS = SOURCES.resolve("registry/ModItems.java");
    private static final Path MOD_BLOCKS = SOURCES.resolve("registry/ModBlocks.java");
    /** The registers this test knows, each with the file that declares its holders. */
    private static final Map<String, Path> FILES = Map.of("ITEMS", MOD_ITEMS, "BLOCKS", MOD_BLOCKS);

    private static final Pattern ALIAS = Pattern.compile("(\\w+)\\.addAlias\\(\\s*(.+?)\\s*,\\s*(.+?)\\s*\\);", Pattern.DOTALL);
    private static final Pattern WRITTEN_ID = Pattern.compile("VoidReclaimer\\.id\\(\"([a-z0-9_./-]+)\"\\)");
    private static final Pattern HOLDER_ID = Pattern.compile("(?:(\\w+)\\.)?(\\w+)\\.getId\\(\\)");
    private static final Pattern LITERAL = Pattern.compile("\"([a-z0-9_./-]+)\"");
    private static final Pattern BLOCK_ITEM = Pattern.compile("registerSimpleBlockItem\\(\\s*ModBlocks\\.(\\w+)\\s*\\)");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    @Test
    void everyAliasPointsAtARegisteredIdAndLeavesAGoneOne() throws IOException {
        Set<String> items = new TreeSet<>();
        Set<String> blocks = new TreeSet<>();
        JsonObject lang = JsonParser.parseString(Files.readString(GENERATED.resolve("lang/en_us.json"))).getAsJsonObject();
        for (String key : lang.keySet()) {
            String[] parts = key.split("\\.");
            if (parts.length == 3 && parts[1].equals("void_reclaimer")) {
                if (parts[0].equals("item")) {
                    items.add(parts[2]);
                } else if (parts[0].equals("block")) {
                    blocks.add(parts[2]);
                }
            }
        }
        try (Stream<Path> models = Files.list(GENERATED.resolve("models/item"))) {
            models.map(path -> path.getFileName().toString()).filter(name -> name.endsWith(".json"))
                    .forEach(name -> items.add(name.substring(0, name.length() - 5)));
        }
        Map<String, Set<String>> registered = Map.of("ITEMS", items, "BLOCKS", blocks);

        List<String> problems = new ArrayList<>();
        List<Path> files;
        try (Stream<Path> walk = Files.walk(SOURCES)) {
            // A GameTest's own alias (a stand-in's old name) is no name a save of ours can hold.
            files = walk.filter(path -> path.toString().endsWith(".java") && !path.startsWith(SOURCES.resolve("gametest"))).sorted().toList();
        }
        for (Path file : files) {
            String source = Files.readString(file);
            Matcher alias = ALIAS.matcher(source);
            while (alias.find()) {
                String where = ROOT.relativize(file) + ": " + alias.group(0).replaceAll("\\s+", " ");
                String register = alias.group(1);
                if (!FILES.containsKey(register)) {
                    problems.add(where + " (an alias in a register this test doesn't know: teach it the register's ids)");
                    continue;
                }
                String from = written(alias.group(2));
                String to = target(register, alias.group(3));
                if (from == null) {
                    problems.add(where + " (the old id isn't a written VoidReclaimer.id(\"...\"))");
                } else if (registered.get(register).contains(from)) {
                    problems.add(where + " (the old id '" + from + "' is still registered, so the alias never applies)");
                }
                if (to == null) {
                    problems.add(where + " (can't read the target: use a holder's getId() or VoidReclaimer.id(\"...\"))");
                } else if (!registered.get(register).contains(to)) {
                    problems.add(where + " (the target '" + to + "' isn't a registered id in " + register + ")");
                }
            }
        }
        // None is registered now (the frames' went with the old saves, 2026-12-22), so the pattern is held by a written one.
        Matcher written = ALIAS.matcher("ITEMS.addAlias(VoidReclaimer.id(\"old_name\"), DRONE_HULL.getId());");
        assertTrue(written.find() && "old_name".equals(written(written.group(2))) && "drone_hull".equals(target("ITEMS", written.group(3))),
                "the pattern no longer reads an alias");
        assertEquals(List.of(), problems, "registry aliases whose target is gone or whose old id is live");
    }

    private static String written(String expression) {
        Matcher id = WRITTEN_ID.matcher(expression);
        return id.matches() ? id.group(1) : null;
    }

    /** The id an alias target names, or null when it can't be read. */
    private static String target(String register, String expression) throws IOException {
        String written = written(expression);
        if (written != null) {
            return written;
        }
        Matcher holder = HOLDER_ID.matcher(expression);
        if (!holder.matches()) {
            return null;
        }
        Path file = holder.group(1) == null ? FILES.get(register) : SOURCES.resolve("registry/" + holder.group(1) + ".java");
        if (!Files.exists(file)) {
            return null;
        }
        return declaredId(file, holder.group(2));
    }

    /** The id a holder field is registered under: its declaration's first string literal, or the block a block item wraps. */
    private static String declaredId(Path file, String field) throws IOException {
        Matcher declaration = Pattern.compile("\\b" + field + "\\s*=\\s*([^;]*);", Pattern.DOTALL).matcher(Files.readString(file));
        if (!declaration.find()) {
            return null;
        }
        String body = declaration.group(1);
        Matcher blockItem = BLOCK_ITEM.matcher(body);
        if (blockItem.find()) {
            return declaredId(MOD_BLOCKS, blockItem.group(1));
        }
        Matcher literal = LITERAL.matcher(body);
        return literal.find() ? literal.group(1) : null;
    }
}
