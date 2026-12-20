package com.voidreclaimer.discovery.comet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.discovery.Discovery;
import com.voidreclaimer.discovery.DiscoverySky;
import com.voidreclaimer.discovery.NoticeDiscovery;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The tails of the comets under way, read from the synced runs: only a comet's run has one, and the densest wins. */
class CometTailsTest {
    private static final Vec3 TO_SUN = new Vec3(1, 0, 0);
    private static final ResourceLocation COMET = ResourceLocation.fromNamespaceAndPath("test", "comet");
    private static final ResourceLocation SHORT = ResourceLocation.fromNamespaceAndPath("test", "short_comet");
    private static final ResourceLocation NOTICE = ResourceLocation.fromNamespaceAndPath("test", "notice");
    private static final ResourceLocation GONE = ResourceLocation.fromNamespaceAndPath("test", "gone");

    private static Discovery entry(com.voidreclaimer.api.discovery.DiscoveryType.Settings settings) {
        return new Discovery(List.of(), Optional.empty(), 3600, 0.25f, 300, 600, 0, Optional.empty(), settings);
    }

    private static final Map<ResourceLocation, Discovery> ENTRIES = Map.of(
            COMET, entry(CometDiscovery.DEFAULTS),
            SHORT, entry(new CometDiscovery(6.0, 200, 600, 4, 160, 128, new CometTail(20, 2, 4))),
            NOTICE, entry(new NoticeDiscovery(Optional.empty())));

    private static DiscoverySky.Under run(ResourceLocation entry, Vec3 where) {
        return new DiscoverySky.Under(entry, 0, 12_000, where, 7L);
    }

    private static double density(List<DiscoverySky.Under> under, Vec3 point) {
        return CometTails.density(under, id -> Optional.ofNullable(ENTRIES.get(id)), TO_SUN, point);
    }

    @Test
    void noCometMeansNoTail() {
        assertEquals(0.0, density(List.of(), new Vec3(-10, 0, 0)));
        assertEquals(0.0, density(List.of(run(NOTICE, Vec3.ZERO)), new Vec3(-10, 0, 0)), "a notice has no tail");
        assertEquals(0.0, density(List.of(run(GONE, Vec3.ZERO)), new Vec3(-10, 0, 0)), "an entry no longer loaded has no tail");
    }

    @Test
    void aCometsTailLiesBehindItsHeadAwayFromTheSun() {
        Vec3 head = new Vec3(100, 50, -30);
        double behind = density(List.of(run(COMET, head)), head.add(-40, 0, 0));
        assertTrue(behind > 0.0, "40 blocks behind the head, away from the sun: " + behind);
        assertEquals(CometDiscovery.DEFAULTS.tail().density(head, TO_SUN, head.add(-40, 0, 0)), behind, 1e-9);
        assertEquals(0.0, density(List.of(run(COMET, head)), head.add(40, 0, 0)), "none on the sun's side");
        assertEquals(0.0, density(List.of(run(COMET, head)), head.add(-1000, 0, 0)), "none past its length");
    }

    @Test
    void theDensestTailWinsAndEachRunUsesItsOwnEntrysTail() {
        Vec3 point = new Vec3(-10, 0, 0);
        double big = density(List.of(run(COMET, Vec3.ZERO)), point);
        double small = density(List.of(run(SHORT, new Vec3(5, 0, 0))), point);
        assertTrue(big > small && small > 0.0, big + " vs " + small);
        assertEquals(big, density(List.of(run(SHORT, new Vec3(5, 0, 0)), run(COMET, Vec3.ZERO)), point), 1e-9);
        assertEquals(big, density(List.of(run(COMET, Vec3.ZERO), run(SHORT, new Vec3(5, 0, 0))), point), 1e-9);
        assertEquals(0.0, density(List.of(run(SHORT, Vec3.ZERO)), new Vec3(-30, 0, 0)), "the short comet's own 20-block tail ends first");
    }
}
