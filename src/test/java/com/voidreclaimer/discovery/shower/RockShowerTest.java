package com.voidreclaimer.discovery.shower;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** A rock shower: its settings' codec, its plan and its ore ({@link RockShowerDiscovery}, {@link ShowerPlan}). */
class RockShowerTest {
    private static final Path ROOT = root();
    private static final Path BUILT_IN = ROOT.resolve("src/main/resources/data/void_reclaimer/void_reclaimer/discovery/rock_shower.json");
    private static final Path TEST_PACK = ROOT.resolve("src/main/resources/gametest_pack/data/void_reclaimer/void_reclaimer/discovery/rock_shower.json");
    private static final Vec3 SPOT = new Vec3(5000.5, 240, -3000.5);

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private static RockShowerDiscovery decode(JsonObject json) {
        return RockShowerDiscovery.CODEC.codec().parse(JsonOps.INSTANCE, json).getOrThrow();
    }

    private static List<ShowerPlan.Rock> plan(long seed) {
        RockShowerDiscovery d = RockShowerDiscovery.DEFAULTS;
        return ShowerPlan.plan(SPOT, seed, d.countMin(), d.countMax(), d.radiusMin(), d.radiusMax(), d.distance(), d.spread(), d.speed(), 1000L);
    }

    @Test
    void anEmptyFileTakesTheDefaultsAndSettingsComeBackWhole() {
        RockShowerDiscovery empty = decode(new JsonObject());
        assertEquals(RockShowerDiscovery.DEFAULTS, empty);
        assertEquals(6, empty.countMin());
        assertEquals(12, empty.countMax());
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "shower_ores"), empty.ores().location());
        var json = RockShowerDiscovery.CODEC.codec().encodeStart(JsonOps.INSTANCE, RockShowerDiscovery.DEFAULTS).getOrThrow();
        assertEquals(RockShowerDiscovery.DEFAULTS, RockShowerDiscovery.CODEC.codec().parse(JsonOps.INSTANCE, json).getOrThrow());
        JsonObject bare = new JsonObject();
        bare.addProperty("ores", "shower_ores");
        assertEquals("void_reclaimer:shower_ores", decode(bare).ores().location().toString(), "a bare tag id is not ours");
    }

    @Test
    void aMostBelowTheFewestIsRefused() {
        JsonObject count = new JsonObject();
        count.addProperty("count_min", 8);
        count.addProperty("count_max", 4);
        assertTrue(RockShowerDiscovery.CODEC.codec().parse(JsonOps.INSTANCE, count).error().isPresent());
        JsonObject radius = new JsonObject();
        radius.addProperty("radius_min", 3);
        radius.addProperty("radius_max", 2);
        assertTrue(RockShowerDiscovery.CODEC.codec().parse(JsonOps.INSTANCE, radius).error().isPresent());
    }

    @Test
    void theGameTestPacksShowerIsTheBuiltInOneComingOnlyByCommand() throws IOException {
        JsonObject builtIn = JsonParser.parseString(Files.readString(BUILT_IN)).getAsJsonObject();
        JsonObject test = JsonParser.parseString(Files.readString(TEST_PACK)).getAsJsonObject();
        assertEquals(10800, builtIn.get("every_seconds").getAsInt(), "about one every 3 hours of play");
        assertEquals(0, test.get("every_seconds").getAsInt(), "the GameTest server's shower must come only by command");
        test.addProperty("every_seconds", 10800);
        assertEquals(builtIn, test, "the GameTest pack's shower strays from the built-in one");
        assertEquals(RockShowerDiscovery.DEFAULTS, decode(builtIn), "the built-in shower's file and the code's defaults disagree");
    }

    @Test
    void aShowerIsItsSeedsCountAndSizeStartingUpstreamOfTheSpot() {
        RockShowerDiscovery d = RockShowerDiscovery.DEFAULTS;
        boolean fewest = false;
        boolean most = false;
        for (long seed = 0; seed < 300; seed++) {
            List<ShowerPlan.Rock> rocks = plan(seed);
            assertEquals(rocks, plan(seed), "seed " + seed + " planned two showers");
            assertTrue(rocks.size() >= d.countMin() && rocks.size() <= d.countMax(), "seed " + seed + ": " + rocks.size() + " rocks");
            fewest |= rocks.size() == d.countMin();
            most |= rocks.size() == d.countMax();
            Vec3 way = rocks.get(0).velocity().normalize();
            for (ShowerPlan.Rock rock : rocks) {
                assertTrue(rock.radius() >= d.radiusMin() && rock.radius() <= d.radiusMax(), "seed " + seed + ": radius " + rock.radius());
                Vec3 off = rock.start().subtract(SPOT);
                double upstream = -off.dot(way);
                assertTrue(upstream > d.distance() - d.spread(), "seed " + seed + ": a rock starts " + upstream + " upstream");
                assertTrue(off.length() < d.distance() + 2 * d.spread(), "seed " + seed + ": a rock starts " + off.length() + " off");
                double speed = rock.velocity().length() * 20;
                assertTrue(Math.abs(speed - d.speed()) <= d.speed() * ShowerPlan.SPEED_STRAY + 1e-9, "seed " + seed + ": speed " + speed);
                assertTrue(rock.velocity().normalize().dot(way) > 0.98, "seed " + seed + ": the rocks' ways are not roughly parallel");
                assertEquals(rock.start(), rock.at(1000L));
                assertTrue(rock.at(1000L + 20 * 60).distanceTo(rock.start()) > 0.9 * 60 * d.speed(), "a minute is not a minute's flight");
            }
            // The shower passes the spot: a minute and a half on, the rocks' middle is past it, close beside it.
            Vec3 later = RockShowerDiscovery.middle(rocks.stream().map(r -> r.at(1000L + 20 * 48)).toList(), SPOT);
            assertTrue(later.distanceTo(SPOT) < d.spread() * 1.5, "seed " + seed + ": the shower passes " + later.distanceTo(SPOT) + " off");
        }
        assertTrue(fewest && most, "the count never reached one of its ends");
        assertNotEquals(plan(1), plan(2));
        assertThrows(IllegalArgumentException.class, () -> ShowerPlan.plan(SPOT, 1, 5, 4, 1, 2, 10, 10, 1, 0));
    }

    @Test
    void aboutTheOreShareOfARockIsOreOfOneKind() {
        long ore = 0;
        long all = 0;
        for (int x = -10; x <= 10; x++) {
            for (int y = -10; y <= 10; y++) {
                for (int z = -10; z <= 10; z++) {
                    all++;
                    if (ShowerPlan.ore(new BlockPos(x, y, z), 99L, 0.15)) {
                        ore++;
                    }
                }
            }
        }
        double share = ore / (double) all;
        assertTrue(share > 0.12 && share < 0.18, "ore share " + share);
        assertEquals(ShowerPlan.ore(new BlockPos(1, 2, 3), 5L, 0.5), ShowerPlan.ore(new BlockPos(1, 2, 3), 5L, 0.5));
        assertTrue(java.util.stream.IntStream.range(0, 100).noneMatch(i -> ShowerPlan.ore(new BlockPos(i, 0, 0), 7L, 0)), "ore with a share of 0");
        int[] seen = new int[12];
        for (long seed = 0; seed < 1200; seed++) {
            int kind = ShowerPlan.oreKind(seed, 12);
            assertTrue(kind >= 0 && kind < 12);
            seen[kind]++;
        }
        for (int count : seen) {
            assertTrue(count > 50, "an ore kind came " + count + " times in 1,200");
        }
        assertEquals(-1, ShowerPlan.oreKind(3L, 0), "a rock of an empty tag has no ore");
    }
    @Test
    void aShowersOresAreTheEarlyOnesFoundInRocksOfAnySize() throws IOException {
        Path tags = ROOT.resolve("src/generated/resources/data/void_reclaimer/tags/block");
        List<String> shower = values(tags.resolve("shower_ores.json"));
        List<String> all = values(tags.resolve("asteroid_ores.json"));
        assertTrue(!shower.isEmpty(), "a shower needs some ore");
        for (String ore : shower) {
            assertTrue(all.contains(ore), ore + " is not an asteroid ore");
            var vein = com.voidreclaimer.asteroid.BuiltinVeins.ALL.values().stream().filter(v -> v.block().toString().equals(ore)).findFirst();
            assertTrue(vein.isPresent(), ore + " has no built-in vein");
            assertEquals(0.0, vein.get().minRadius(), 1e-9, ore + " comes only in big rocks, so it is not an early ore");
        }
        for (var vein : com.voidreclaimer.asteroid.BuiltinVeins.ALL.values()) {
            String ore = vein.block().toString();
            if (all.contains(ore) && vein.minRadius() == 0.0 && vein.depth() == 0.0) {
                assertTrue(shower.contains(ore), ore + " comes in rocks of any size but a shower never brings it");
            }
        }
    }

    private static List<String> values(Path tag) throws IOException {
        List<String> out = new java.util.ArrayList<>();
        JsonParser.parseString(Files.readString(tag)).getAsJsonObject().getAsJsonArray("values").forEach(v -> out.add(v.getAsString()));
        return out;
    }
}
