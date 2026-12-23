package com.voidreclaimer.body;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.api.body.SectionStats;
import com.voidreclaimer.api.body.SizeClass;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The test pack's big flying bodies for a unit test, read from their files with no game started: the same bodies {@code
 * gametest.TestBodies} gives a GameTest, which says what each is. A chassis here has no name and no basic body, which need the game's
 * registries; its basic sections' numbers are in {@link #sections}.
 */
public final class TestBigBodies {
    /** Scale 2, two hull boxes; a copy of the Shuttle the mod had. */
    public static final TestBigBodies SKIFF = new TestBigBodies("skiff");
    /** Scale 3, 31 sockets, mirrored pairs, trim; a copy of the Frigate the mod had. */
    public static final TestBigBodies FREIGHTER = new TestBigBodies("freighter");
    /** The leviathan's: scale 8, rank 3, 19 boxes, one core. */
    public static final TestBigBodies LEVIATHAN = new TestBigBodies("leviathan");

    public final Chassis chassis;
    public final SizeClass size;
    /** The numbers of the basic section in each socket, in the layout's order. */
    public final Map<String, SectionStats> sections;

    private TestBigBodies(String name) {
        JsonObject chassis = read("chassis", name);
        Map<String, SectionStats> stats = new LinkedHashMap<>();
        chassis.remove("basic_body").getAsJsonObject().getAsJsonObject("sections").entrySet().forEach(entry -> stats.put(entry.getKey(),
                SectionStats.CODEC.parse(JsonOps.INSTANCE, section(entry.getValue())).getOrThrow()));
        JsonObject size = read("size_class", name);
        size.remove("name");
        this.chassis = Chassis.CODEC.parse(JsonOps.INSTANCE, chassis).getOrThrow();
        this.size = SizeClass.CODEC.parse(JsonOps.INSTANCE, size).getOrThrow();
        this.sections = java.util.Collections.unmodifiableMap(stats);
    }

    private static JsonElement section(JsonElement stack) {
        return stack.getAsJsonObject().getAsJsonObject("components").get("void_reclaimer:section");
    }

    private static JsonObject read(String kind, String name) {
        try {
            return JsonParser.parseString(Files.readString(root().resolve("src/main/resources/gametest_pack/data/void_reclaimer_test/void_reclaimer")
                            .resolve(kind).resolve(name + ".json")))
                    .getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The project's folder, looked for upwards: the test task runs in a folder of its own. */
    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }
}
