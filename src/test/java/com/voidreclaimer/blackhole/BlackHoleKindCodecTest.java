package com.voidreclaimer.blackhole;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.api.blackhole.BlackHoleKind;
import com.voidreclaimer.api.blackhole.ExtractorYield;
import com.voidreclaimer.dust.DustKinds;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * A black hole kind's file: what a bare one means, bands that don't go out in order are refused, and what its {@code extractor} block
 * (black holes Phase 6) reads as.
 */
class BlackHoleKindCodecTest {
    private static com.mojang.serialization.DataResult<BlackHoleKind> read(String json) {
        return BlackHoleKind.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
    }

    @Test
    void aBareKindHasTheUsualPullAndBands() {
        assertEquals(BlackHoleKind.of(12.0, 1), read("{\"radius\": 12}").getOrThrow());
        assertEquals(new BlackHoleKind(12.0, 1, 1.0, 2.0, 10.0, 20.0), read("{\"radius\": 12}").getOrThrow());
    }

    @Test
    void bandsOutOfOrderAreRefused() {
        assertTrue(read("{\"radius\": 8, \"inner_band\": 10, \"working_band\": 10}").error().isPresent());
        assertTrue(read("{\"radius\": 8, \"working_band\": 30}").error().isPresent());
        assertTrue(read("{\"radius\": 8, \"working_band\": 30, \"reach\": 30}").result().isPresent());
    }

    @Test
    void theShippedKindsGrowInSizeAndRarity() {
        BlackHoleKind small = BuiltinBlackHoles.ALL.get(BuiltinBlackHoles.SMALL);
        BlackHoleKind medium = BuiltinBlackHoles.ALL.get(BuiltinBlackHoles.MEDIUM);
        BlackHoleKind large = BuiltinBlackHoles.ALL.get(BuiltinBlackHoles.LARGE);
        assertTrue(small.radius() < medium.radius() && medium.radius() < large.radius());
        assertTrue(small.weight() > medium.weight() && medium.weight() > large.weight() && large.weight() > 0);
        // The owner's weights of 2026-11-13 (Running page row n1113z-bh-weights): more medium ones.
        assertEquals(java.util.List.of(55, 35, 10), java.util.List.of(small.weight(), medium.weight(), large.weight()));
        // Seen from afar by kind, the owner's answer of 2026-11-14 (black holes Phase 3).
        assertEquals(java.util.List.of(4_000.0, 8_000.0, 16_000.0), java.util.List.of(small.sight(), medium.sight(), large.sight()));
    }

    @Test
    void aKindFileWithNoSightIsSeenFromTheUsualDistance() {
        assertEquals(BlackHoleKind.DEFAULT_SIGHT, read("{\"radius\": 12}").getOrThrow().sight());
        assertEquals(2_500.0, read("{\"radius\": 12, \"sight\": 2500}").getOrThrow().sight());
        assertEquals(0.0, read("{\"radius\": 12, \"sight\": 0}").getOrThrow().sight(), "0 is never seen from afar");
        assertTrue(read("{\"radius\": 12, \"sight\": 60000}").error().isPresent(), "a sight past the farthest is refused");
    }

    @Test
    void aKindFileWithNoExtractorBlockYieldsNothing() {
        assertEquals(Optional.empty(), read("{\"radius\": 12}").getOrThrow().extractor());
    }

    @Test
    void anExtractorBlockReadsBareIdsAsOursAndRollsTheKindsOwnTableWhenItNamesNone() {
        BlackHoleKind kind = read("{\"radius\": 12, \"extractor\": {\"rolls_per_minute\": 3,"
                + " \"dust_per_minute\": {\"metallic\": 20, \"other_mod:plasma\": 5}}}").getOrThrow();
        ExtractorYield extractor = kind.extractor().orElseThrow();
        assertEquals(3.0, extractor.rollsPerMinute());
        assertEquals(Map.of(DustKinds.METALLIC, 20f, ResourceLocation.fromNamespaceAndPath("other_mod", "plasma"), 5f), extractor.dustPerMinute());
        assertEquals(Optional.empty(), extractor.lootTable());
        assertEquals(ResourceLocation.fromNamespaceAndPath("a_pack", "black_hole/tiny"),
                extractor.lootTable(ResourceLocation.fromNamespaceAndPath("a_pack", "tiny")).location());
        ExtractorYield named = read("{\"radius\": 12, \"extractor\": {\"rolls_per_minute\": 1, \"loot_table\": \"rare_finds\"}}")
                .getOrThrow().extractor().orElseThrow();
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "rare_finds"),
                named.lootTable(ResourceLocation.fromNamespaceAndPath("a_pack", "tiny")).location(), "a named table, bare, is ours");
        assertEquals(Map.of(), named.dustPerMinute(), "no dust_per_minute is no dust");
    }

    @Test
    void anExtractorBlockNeedsItsRollsAndABadDustEntryCostsOnlyItself() {
        assertTrue(read("{\"radius\": 12, \"extractor\": {}}").error().isPresent(), "an extractor block with no rolls_per_minute");
        assertTrue(read("{\"radius\": 12, \"extractor\": {\"rolls_per_minute\": -1}}").error().isPresent(), "negative rolls");
        assertTrue(read("{\"radius\": 12, \"extractor\": {\"rolls_per_minute\": 5000}}").error().isPresent(), "past the most rolls");
        ExtractorYield extractor = read("{\"radius\": 12, \"extractor\": {\"rolls_per_minute\": 1,"
                + " \"dust_per_minute\": {\"metallic\": -4, \"ice\": 8}}}").getOrThrow().extractor().orElseThrow();
        assertEquals(Map.of(DustKinds.ICE, 8f), extractor.dustPerMinute());
    }

    @Test
    void anExtractorBlockWritesBackAsItReads() {
        BlackHoleKind kind = BlackHoleKind.of(12.0, 1).withExtractor(new ExtractorYield(Optional.of(ExtractorYield.defaultLootTable(
                ResourceLocation.fromNamespaceAndPath("a_pack", "elsewhere"))), 2.5, Map.of(DustKinds.CARBON, 7.5f)));
        var written = BlackHoleKind.CODEC.encodeStart(JsonOps.INSTANCE, kind).getOrThrow();
        assertEquals(kind, BlackHoleKind.CODEC.parse(JsonOps.INSTANCE, written).getOrThrow());
    }

    @Test
    void theShippedKindsYieldMoreTheBiggerTheyAreOfEveryShippedDust() {
        List<ExtractorYield> yields = List.of(BuiltinBlackHoles.SMALL, BuiltinBlackHoles.MEDIUM, BuiltinBlackHoles.LARGE).stream()
                .map(key -> BuiltinBlackHoles.ALL.get(key).extractor().orElseThrow()).toList();
        // The recommended numbers of row n1130a-bh6-rates: 4 / 8 / 16 rolls and 60 / 120 / 240 of each dust a minute.
        assertEquals(List.of(4.0, 8.0, 16.0), yields.stream().map(ExtractorYield::rollsPerMinute).toList());
        List<Float> dust = List.of(60f, 120f, 240f);
        for (int i = 0; i < yields.size(); i++) {
            assertEquals(java.util.Set.of(DustKinds.METALLIC, DustKinds.SILICATE, DustKinds.ICE, DustKinds.CARBON), yields.get(i).dustPerMinute().keySet(), "every cloud kind, and no Comet Dust");
            for (float each : yields.get(i).dustPerMinute().values()) {
                assertEquals(dust.get(i), each);
            }
            assertEquals(Optional.empty(), yields.get(i).lootTable(), "a shipped kind rolls its own table");
        }
    }
}
