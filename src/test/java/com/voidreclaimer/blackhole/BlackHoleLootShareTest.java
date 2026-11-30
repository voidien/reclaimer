package com.voidreclaimer.blackhole;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * A Matter Extractor's roll leans to our own materials (the owner's answer on row {@code n1130a-bh6-loot}, 2026-11-30: "more of our own
 * materials, fewer vanilla ores"): in each built-in black hole kind's table, Void Alloy and Exotic Matter are at least one roll in seven,
 * and a bigger kind gives them a bigger share. Reads the generated data, so it needs no game.
 */
class BlackHoleLootShareTest {
    private static final Set<String> OURS = Set.of("void_reclaimer:void_alloy", "void_reclaimer:exotic_matter");
    private static final List<String> KINDS = List.of("small", "medium", "large");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    /** The share of a kind's roll weight that is our own materials. */
    private static double oursShare(String kind) throws IOException {
        Path file = root().resolve("src/generated/resources/data/void_reclaimer/loot_table/black_hole/" + kind + ".json");
        JsonObject table = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        double all = 0;
        double ours = 0;
        for (JsonElement pool : table.getAsJsonArray("pools")) {
            for (JsonElement element : pool.getAsJsonObject().getAsJsonArray("entries")) {
                JsonObject entry = element.getAsJsonObject();
                int weight = entry.has("weight") ? entry.get("weight").getAsInt() : 1;
                all += weight;
                if (OURS.contains(entry.get("name").getAsString())) {
                    ours += weight;
                }
            }
        }
        return ours / all;
    }

    @Test
    void ourOwnMaterialsAreAtLeastOneRollInSevenAndMoreInEachBiggerKind() throws IOException {
        double below = 0;
        for (String kind : KINDS) {
            double share = oursShare(kind);
            assertTrue(share >= 1.0 / 7, kind + ": Void Alloy and Exotic Matter are " + Math.round(share * 100) + "% of the rolls, under one in seven");
            assertTrue(share > below, kind + ": our own materials' share, " + Math.round(share * 100) + "%, is no more than the smaller kind's");
            below = share;
        }
    }
}
