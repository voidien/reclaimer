package com.voidreclaimer.discovery.bloom;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.api.discovery.Discovery;
import com.voidreclaimer.discovery.DiscoverySky;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** A cloud bloom thickens a cloud near its spot, up over its ramp and down again, and leaves empty space empty. */
class CloudBloomsTest {
    private static final ResourceLocation BLOOM = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "cloud_bloom");
    private static final ResourceLocation OTHER = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "other");
    private static final Vec3 SPOT = new Vec3(1000, 100, -500);
    private static final long START = 10_000, END = START + 3600 * 20;
    private static final CloudBloomDiscovery SETTINGS = new CloudBloomDiscovery(160.0, 1.0, 300, 512.0);

    private static Optional<Discovery> entry(ResourceLocation id) {
        if (id.equals(OTHER)) {
            return Optional.of(new Discovery(List.of(), Optional.empty(), 0, 0f, 0, 3600, 0, Optional.empty(),
                    new com.voidreclaimer.discovery.NoticeDiscovery(Optional.empty())));
        }
        if (!id.equals(BLOOM)) {
            return Optional.empty();
        }
        return Optional.of(new Discovery(List.of(), Optional.empty(), 0, 0f, 0, 3600, 0, Optional.empty(), SETTINGS));
    }

    private static double at(long now, Vec3 point, double density, ResourceLocation... runs) {
        List<DiscoverySky.Under> under = java.util.Arrays.stream(runs).map(id -> new DiscoverySky.Under(id, START, END, SPOT, 0L)).toList();
        return CloudBlooms.boost(under, CloudBloomsTest::entry, now, point, density);
    }

    @Test
    void atItsHeightTheCloudAtItsSpotIsTwiceAsDense() {
        assertEquals(0.6, at(START + 300 * 20, SPOT, 0.3, BLOOM), 1e-9);
        assertEquals(0.6, at(END - 300 * 20, SPOT, 0.3, BLOOM), 1e-9);
    }

    @Test
    void itThickensOverItsRampAndThinsOverItAtTheEnd() {
        assertEquals(0.3, at(START, SPOT, 0.3, BLOOM), 1e-9);
        assertEquals(0.45, at(START + 150 * 20, SPOT, 0.3, BLOOM), 1e-9);
        assertEquals(0.45, at(END - 150 * 20, SPOT, 0.3, BLOOM), 1e-9);
        assertEquals(0.3, at(END, SPOT, 0.3, BLOOM), 1e-9);
        assertEquals(0.3, at(START - 1, SPOT, 0.3, BLOOM), 1e-9);
    }

    @Test
    void itFadesWithDistanceToNothingAtItsRadius() {
        long height = START + 600 * 20;
        assertEquals(0.3 * (1.0 + 0.75), at(height, SPOT.add(80, 0, 0), 0.3, BLOOM), 1e-9);
        assertEquals(0.3, at(height, SPOT.add(160, 0, 0), 0.3, BLOOM), 1e-9);
        assertEquals(0.3, at(height, SPOT.add(0, 300, 0), 0.3, BLOOM), 1e-9);
    }

    @Test
    void emptySpaceStaysEmptyAndFullDensityIsTheMost() {
        long height = START + 600 * 20;
        assertEquals(0.0, at(height, SPOT, 0.0, BLOOM), 1e-9);
        assertEquals(1.0, at(height, SPOT, 0.8, BLOOM), 1e-9);
    }

    /** Another kind of discovery under way, or one whose entry no pack has, thickens nothing. */
    @Test
    void onlyBloomsCount() {
        assertEquals(0.3, at(START + 600 * 20, SPOT, 0.3, OTHER), 1e-9);
        assertEquals(0.3, at(START + 600 * 20, SPOT, 0.3), 1e-9);
        assertEquals(0.3, at(START + 600 * 20, SPOT, 0.3, ResourceLocation.fromNamespaceAndPath("gone", "bloom")), 1e-9);
    }

    @Test
    void aRampOfNoneIsAtItsHeightAtOnce() {
        assertEquals(1.0, CloudBlooms.height(0, START, END, START), 1e-9);
        assertEquals(0.0, CloudBlooms.height(0, START, END, END), 1e-9);
    }

    /** Every field is optional, with the defaults; the shipped entry says the same numbers. */
    @Test
    void theFieldsDefault() {
        CloudBloomDiscovery read = CloudBloomDiscovery.CODEC.codec().parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow();
        assertEquals(CloudBloomDiscovery.DEFAULT, read);
        CloudBloomDiscovery some = CloudBloomDiscovery.CODEC.codec().parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"radius\": 64, \"strength\": 0.5, \"ramp_seconds\": 0, \"search\": 0}")).getOrThrow();
        assertEquals(new CloudBloomDiscovery(64.0, 0.5, 0, 0.0), some);
    }
}
