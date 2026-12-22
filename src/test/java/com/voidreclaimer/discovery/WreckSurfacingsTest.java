package com.voidreclaimer.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.api.discovery.Discovery;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** A wreck surfacing thins the cloud round its spot to its {@code thin_to} at the deepest, over its ramp and back, and nowhere else. */
class WreckSurfacingsTest {
    private static final ResourceLocation SURFACING = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "wreck_surfacing");
    private static final ResourceLocation OTHER = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "other");
    private static final Vec3 SPOT = new Vec3(1000, 100, -500);
    private static final long START = 10_000, END = START + 1800 * 20;
    private static final WreckSurfacingDiscovery SETTINGS = WreckSurfacingDiscovery.DEFAULT;

    private static Optional<Discovery> entry(ResourceLocation id) {
        if (id.equals(OTHER)) {
            return Optional.of(new Discovery(List.of(), Optional.empty(), 0, 0f, 0, 1800, 0, Optional.empty(), new NoticeDiscovery(Optional.empty())));
        }
        return id.equals(SURFACING) ? Optional.of(new Discovery(List.of(), Optional.empty(), 0, 0f, 0, 1800, 0, Optional.empty(), SETTINGS)) : Optional.empty();
    }

    private static double at(long now, Vec3 point, double density, ResourceLocation... runs) {
        List<DiscoverySky.Under> under = java.util.Arrays.stream(runs).map(id -> new DiscoverySky.Under(id, START, END, SPOT, 0L)).toList();
        return WreckSurfacings.thin(under, WreckSurfacingsTest::entry, now, point, density);
    }

    @Test
    void atItsDeepestTheCloudAtItsSpotIsThinnedToItsShare() {
        assertEquals(0.24, at(START + 300 * 20, SPOT, 0.8, SURFACING), 1e-9);
        assertEquals(0.24, at(END - 300 * 20, SPOT, 0.8, SURFACING), 1e-9);
    }

    @Test
    void itThinsOverItsRampAndComesBackOverItAtTheEnd() {
        assertEquals(0.8, at(START, SPOT, 0.8, SURFACING), 1e-9);
        assertEquals(0.8 * 0.65, at(START + 150 * 20, SPOT, 0.8, SURFACING), 1e-9);
        assertEquals(0.8 * 0.65, at(END - 150 * 20, SPOT, 0.8, SURFACING), 1e-9);
        assertEquals(0.8, at(END, SPOT, 0.8, SURFACING), 1e-9);
        assertEquals(0.8, at(START - 1, SPOT, 0.8, SURFACING), 1e-9);
    }

    @Test
    void itFadesToNothingAtItsRadius() {
        long deep = START + 600 * 20;
        assertEquals(0.8, at(deep, SPOT.add(96, 0, 0), 0.8, SURFACING), 1e-9);
        assertEquals(0.8, at(deep, SPOT.add(0, 200, 0), 0.8, SURFACING), 1e-9);
        // Half the radius out: a quarter of the reach squared, so three quarters of the thinning.
        assertEquals(0.8 * (1 - 0.7 * 0.75), at(deep, SPOT.add(0, 0, 48), 0.8, SURFACING), 1e-9);
    }

    @Test
    void emptySpaceOtherTypesAndGoneEntriesAreLeftAlone() {
        long deep = START + 600 * 20;
        assertEquals(0.0, at(deep, SPOT, 0.0, SURFACING), 1e-9);
        assertEquals(0.8, at(deep, SPOT, 0.8, OTHER), 1e-9);
        assertEquals(0.8, at(deep, SPOT, 0.8, ResourceLocation.fromNamespaceAndPath("void_reclaimer", "gone")), 1e-9);
        assertEquals(0.24, at(deep, SPOT, 0.8, OTHER, SURFACING, SURFACING), 1e-9, "two runs over one spot thin it as the deeper, not twice");
    }

    @Test
    void anEmptyEntryTakesTheDefaultsAndTheShareStaysAPart() {
        var codec = WreckSurfacingDiscovery.CODEC.codec();
        assertEquals(WreckSurfacingDiscovery.DEFAULT, codec.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow());
        assertEquals(new WreckSurfacingDiscovery(64, 0.5, 0, 400, 100, 9, Optional.of(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "escape_pod"))),
                codec.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"radius\": 64, \"thin_to\": 0.5, \"ramp_seconds\": 0, \"search\": 400,"
                        + " \"build_distance\": 100, \"most_length\": 9, \"design\": \"escape_pod\"}")).getOrThrow());
        assertTrue(codec.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"thin_to\": 1.5}")).isError());
    }

    @Test
    void aBlockedWreckHasOtherPlacesNearestFirstAllWhereTheCloudThins() {
        List<Vec3> places = WreckSurfacingDiscovery.places(SPOT, 96.0);
        assertEquals(SPOT, places.get(0), "the spot itself comes first");
        assertEquals(19, places.stream().distinct().count());
        for (int i = 1; i < places.size(); i++) {
            assertTrue(places.get(i).distanceTo(SPOT) >= places.get(i - 1).distanceTo(SPOT) - 1e-9, "place " + i + " is nearer than the one before it");
            assertTrue(places.get(i).distanceTo(SPOT) < 96.0, "place " + i + " is where the cloud does not thin");
        }
    }
}
