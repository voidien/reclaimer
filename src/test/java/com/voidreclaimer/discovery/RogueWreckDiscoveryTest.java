package com.voidreclaimer.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.api.discovery.DiscoveryRun;
import com.voidreclaimer.discovery.comet.CometPath;
import com.voidreclaimer.relic.RelicScanner;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class RogueWreckDiscoveryTest {
    private record Design(String id, int length, int weight) {
        ResourceLocation key() {
            return ResourceLocation.fromNamespaceAndPath("void_reclaimer", id);
        }
    }

    private static final List<Design> DESIGNS = List.of(new Design("pod", 9, 5), new Design("skiff", 20, 10), new Design("hulk", 38, 2),
            new Design("ark", 62, 4));

    private static RogueWreckDiscovery parse(String json) {
        return RogueWreckDiscovery.CODEC.codec().parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    @Test
    void anEmptyEntryTakesTheDefaults() {
        RogueWreckDiscovery settings = parse("{}");
        assertEquals(new RogueWreckDiscovery(0.5, 48.0, 128.0, 160.0, 20, Optional.empty()), settings);
    }

    @Test
    void everyFieldReadsAndABareDesignIsOurs() {
        RogueWreckDiscovery settings = parse("{\"speed\": 1.5, \"nearest\": 10, \"farthest\": 20, \"build_distance\": 64, \"most_length\": 12, \"design\": \"escape_pod\"}");
        assertEquals(new RogueWreckDiscovery(1.5, 10, 20, 64, 12, Optional.of(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "escape_pod"))), settings);
    }

    @Test
    void aFarthestBelowTheNearestIsRefused() {
        assertTrue(RogueWreckDiscovery.CODEC.codec().parse(JsonOps.INSTANCE, JsonParser.parseString("{\"nearest\": 50, \"farthest\": 20}")).isError());
        assertTrue(RogueWreckDiscovery.CODEC.codec().parse(JsonOps.INSTANCE, JsonParser.parseString("{\"speed\": 0}")).isError());
    }

    @Test
    void theRunsPathGoesAtItsSpeedPastItsSpotWithinTheRangeForItsTime() {
        RogueWreckDiscovery settings = new RogueWreckDiscovery(0.5, 48, 128, 160, 20, Optional.empty());
        Vec3 spot = new Vec3(500.5, 200, -300.5);
        for (long seed = 0; seed < 100; seed++) {
            DiscoveryRun run = new DiscoveryRun(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "rogue_wreck"), 1000L, 1000L + 1800 * 20, spot, seed, new CompoundTag());
            CometPath path = settings.path(run);
            assertEquals(0.5, path.speed(), 1e-9, "seed " + seed);
            assertEquals(1000L, path.startTick());
            assertEquals(1000L + 1800 * 20, path.endTick());
            double miss = path.nearestDistance(spot);
            assertTrue(miss >= 48 - 1e-6 && miss <= 128 + 1e-6, "seed " + seed + ": passes " + miss + " blocks off");
            assertEquals(path.at(5000), settings.path(run).at(5000), "seed " + seed + ": the path is not the same from the same run");
        }
    }

    @Test
    void theDesignIsTheNamedOneOrAShortEnoughOneBySeed() {
        Set<String> seen = new HashSet<>();
        for (long seed = 0; seed < 200; seed++) {
            Design chosen = RogueWreckDiscovery.choose(seed, DESIGNS, Design::key, Design::length, Design::weight, Optional.empty(), 20);
            assertTrue(chosen.length() <= 20, "seed " + seed + " chose " + chosen);
            assertEquals(chosen, RogueWreckDiscovery.choose(seed, DESIGNS, Design::key, Design::length, Design::weight, Optional.empty(), 20));
            seen.add(chosen.id());
        }
        assertEquals(Set.of("pod", "skiff"), seen, "both short designs come up");
        Design named = RogueWreckDiscovery.choose(3, DESIGNS, Design::key, Design::length, Design::weight,
                Optional.of(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ark")), 20);
        assertEquals("ark", named.id(), "a named design drifts whatever its length");
        assertNull(RogueWreckDiscovery.choose(3, DESIGNS, Design::key, Design::length, Design::weight,
                Optional.of(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "gone")), 20));
        assertNull(RogueWreckDiscovery.choose(3, DESIGNS, Design::key, Design::length, Design::weight, Optional.empty(), 5));
    }

    @Test
    void itIsBuiltOnlyWithAPlayerWithinTheDistance() {
        Vec3 point = new Vec3(0, 100, 0);
        assertTrue(RogueWreckDiscovery.near(point, List.of(new Vec3(1000, 100, 0), new Vec3(0, 100, 159.9)), 160));
        assertTrue(RogueWreckDiscovery.near(point, List.of(new Vec3(0, 260, 0)), 160));
        assertFalse(RogueWreckDiscovery.near(point, List.of(new Vec3(0, 100, 160.1), new Vec3(120, 100, 120)), 160));
        assertFalse(RogueWreckDiscovery.near(point, List.of(), 160));
    }

    @Test
    void theScannerMarksTheNearestOfEachSizeBiggestFirstWithinRange() {
        ResourceLocation distress = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "distress");
        ResourceLocation anomaly = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "anomaly");
        BlockPos from = new BlockPos(0, 100, 0);
        List<RelicScanner.Candidate> found = List.of(
                new RelicScanner.Candidate(new BlockPos(900, 100, 0), 9, distress),
                new RelicScanner.Candidate(new BlockPos(30, 40, 0), 9, anomaly),
                new RelicScanner.Candidate(new BlockPos(0, 100, 500), 38, distress),
                new RelicScanner.Candidate(new BlockPos(0, 100, 5000), 120, distress));
        List<RelicScanner.Mark> marks = RelicScanner.nearestOfEachSize(found, from, 1000);
        assertEquals(List.of(new RelicScanner.Mark(new BlockPos(0, 100, 500), RelicScanner.Size.MEDIUM.ordinal(), distress),
                new RelicScanner.Mark(new BlockPos(30, 40, 0), RelicScanner.Size.SMALL.ordinal(), anomaly)), marks);
    }
}
