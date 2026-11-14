package com.voidreclaimer.relic;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;

/**
 * The old scripts the earlier AIs left behind (the CC track's item 11): Lua files in the data folder {@code found_scripts}, each saved on the data
 * cores and log shards of one kind beside one of its logs. A script shows on a disk once the world has decoded that log, as a program a computer can
 * run or read.
 *
 * <p>A script's place says what it is, so a datapack adds one by putting a file there and replaces one by putting a file at the same place:
 * {@code data/<ns>/found_scripts/<kind namespace>/<kind path>/<log order>/<name>.lua}. {@code found_scripts/void_reclaimer/ship/4/shelter.lua} is the
 * program {@code shelter}, on the ship kind's disks from its fourth log on. The kind's path may hold slashes; the last two parts are always the log's
 * order and the file. The path is read here with no Minecraft class beyond the id, so it is unit tested; {@link ArchiveDisk} puts the scripts on the
 * disk.
 */
public final class FoundScripts {
    /** The data folder the scripts live in. */
    public static final String FOLDER = "found_scripts";
    /** What a script's file name may be: a program name, then the extension CC runs. */
    private static final Pattern NAME = Pattern.compile("([a-z0-9_-]+)\\.lua");
    private static final Logger LOGGER = LogUtils.getLogger();

    /** One script: the kind whose disks hold it, the log it comes with, the program's name (without {@code .lua}) and where its text is. */
    public record Script(ResourceLocation kind, int order, String name, ResourceLocation file) {
        /** The file as a computer sees it. */
        public String fileName() {
            return name + ".lua";
        }
    }

    private FoundScripts() {}

    /** The script at {@code file}, or empty if the place does not read as one: no kind, no order, an order under 1, or a name CC could not run. */
    public static Optional<Script> parse(ResourceLocation file) {
        String path = file.getPath();
        String prefix = FOLDER + "/";
        if (!path.startsWith(prefix)) {
            return Optional.empty();
        }
        String[] parts = path.substring(prefix.length()).split("/");
        if (parts.length < 4) {
            return Optional.empty();
        }
        Matcher name = NAME.matcher(parts[parts.length - 1]);
        if (!name.matches()) {
            return Optional.empty();
        }
        int order;
        try {
            order = Integer.parseInt(parts[parts.length - 2]);
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
        if (order < 1 || !parts[parts.length - 2].equals(Integer.toString(order))) {
            return Optional.empty();
        }
        String kindPath = String.join("/", java.util.Arrays.copyOfRange(parts, 1, parts.length - 2));
        ResourceLocation kind = ResourceLocation.tryBuild(parts[0], kindPath);
        return kind == null ? Optional.empty() : Optional.of(new Script(kind, order, name.group(1), file));
    }

    /**
     * Every script the loaded packs hold, by kind, then log, then name. A file under the folder that does not read as a script is left out with a
     * line in the log, because a misplaced file would otherwise just never show. Two files of one kind with the same name keep the lower log.
     */
    public static List<Script> all(ResourceManager manager) {
        List<Script> scripts = new ArrayList<>();
        for (ResourceLocation file : manager.listResources(FOLDER, location -> location.getPath().endsWith(".lua")).keySet()) {
            Optional<Script> script = parse(file);
            if (script.isPresent()) {
                scripts.add(script.get());
            } else {
                LOGGER.warn("{} is not a found script: expected {}/<kind namespace>/<kind path>/<log order from 1>/<name>.lua", file, FOLDER);
            }
        }
        return sorted(scripts);
    }

    /** {@code scripts} by kind, then log, then name, with only the first of a kind's scripts of one name. */
    static List<Script> sorted(List<Script> scripts) {
        List<Script> sorted = new ArrayList<>(scripts);
        sorted.sort(Comparator.comparing((Script s) -> s.kind().toString()).thenComparingInt(Script::order).thenComparing(Script::name));
        List<Script> kept = new ArrayList<>();
        for (Script script : sorted) {
            if (kept.stream().noneMatch(other -> other.kind().equals(script.kind()) && other.name().equals(script.name()))) {
                kept.add(script);
            }
        }
        return kept;
    }

    /** The scripts of {@code kind}, in the order {@link #all} lists them. */
    public static List<Script> of(List<Script> all, ResourceLocation kind) {
        return all.stream().filter(script -> script.kind().equals(kind)).toList();
    }

    /** The text of {@code script}: UTF-8, as the file holds it. A file that cannot be read says so in a comment, which is still a Lua file. */
    public static String read(ResourceManager manager, Script script) {
        Optional<Resource> resource = manager.getResource(script.file());
        if (resource.isEmpty()) {
            return "-- this program is gone from the archive\n";
        }
        try (InputStream in = resource.get().open()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.warn("Could not read the found script {}", script.file(), e);
            return "-- this program could not be read from the archive\n";
        }
    }
}
