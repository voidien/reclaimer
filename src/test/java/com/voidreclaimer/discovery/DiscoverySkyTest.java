package com.voidreclaimer.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.discovery.Discovery;
import com.voidreclaimer.api.discovery.DiscoveryRun;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** What a level's clients are told of its discoveries ({@link DiscoverySky#of}): the warning window, the runs, what is left out. */
class DiscoverySkyTest {
    static final ResourceLocation COMET = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "comet");
    static final ResourceLocation SHOWER = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "rock_shower");
    static final ResourceLocation GONE = ResourceLocation.fromNamespaceAndPath("gone_mod", "thing");

    /** An entry warned of {@code warning} seconds ahead. */
    static Discovery entry(int warning) {
        return new Discovery(List.of(), Optional.empty(), 3600, 0f, warning, 600, 0xE6B8FF, Optional.empty(), new NoticeDiscovery(Optional.empty()));
    }

    static final Function<ResourceLocation, Optional<Discovery>> ENTRIES = id -> id.equals(COMET) ? Optional.of(entry(300))
            : id.equals(SHOWER) ? Optional.of(entry(0)) : Optional.empty();

    static DiscoveryRun run(ResourceLocation id, long start) {
        return new DiscoveryRun(id, start, start + 12_000, new Vec3(10, 20, 30), 42L, new CompoundTag());
    }

    @Test
    void anEntryShowsAsComingOnlyWithinItsOwnWarning() {
        long now = 1_000;
        Map<ResourceLocation, Long> next = Map.of(COMET, now + 300 * 20);
        assertEquals(List.of(new DiscoverySky.Coming(COMET, now + 6_000)),
                DiscoverySky.of(next, List.of(), now, ENTRIES, (r, e) -> r.spot()).coming(), "300 s ahead, the edge of its warning");
        assertTrue(DiscoverySky.of(Map.of(COMET, now + 6_001), List.of(), now, ENTRIES, (r, e) -> r.spot()).coming().isEmpty(),
                "a tick past its warning: not yet");
        assertTrue(DiscoverySky.of(Map.of(SHOWER, now + 20), List.of(), now, ENTRIES, (r, e) -> r.spot()).coming().isEmpty(),
                "an entry with no warning is never told ahead");
    }

    @Test
    void neverDueGoneAndUnderWayEntriesAreNotComing() {
        long now = 1_000;
        Map<ResourceLocation, Long> next = new LinkedHashMap<>();
        next.put(COMET, now + 100);
        next.put(GONE, now + 100);
        DiscoverySky sky = DiscoverySky.of(next, List.of(run(COMET, 500)), now, ENTRIES, (r, e) -> r.spot());
        assertTrue(sky.coming().isEmpty(), "the comet is under way, and the gone entry is not known");
        assertTrue(DiscoverySky.of(Map.of(COMET, DiscoverySchedule.NEVER), List.of(), now, ENTRIES, (r, e) -> r.spot()).coming().isEmpty());
        assertTrue(DiscoverySky.of(Map.of(COMET, now), List.of(), now, ENTRIES, (r, e) -> r.spot()).coming().isEmpty(), "due now is no warning");
    }

    @Test
    void comingIsSoonestFirst() {
        long now = 0;
        Function<ResourceLocation, Optional<Discovery>> both = id -> Optional.of(entry(300));
        Map<ResourceLocation, Long> next = new LinkedHashMap<>();
        next.put(COMET, 900L);
        next.put(SHOWER, 300L);
        DiscoverySky sky = DiscoverySky.of(next, List.of(), now, both, (r, e) -> r.spot());
        assertEquals(List.of(SHOWER, COMET), sky.coming().stream().map(DiscoverySky.Coming::entry).toList());
    }

    @Test
    void aRunShowsWhereItsTypeSaysAndAGoneEntrysRunNotAtAll() {
        Vec3 moved = new Vec3(400, 20, 30);
        DiscoverySky sky = DiscoverySky.of(Map.of(), List.of(run(COMET, 500), run(GONE, 500)), 1_000, ENTRIES, (r, e) -> moved);
        assertEquals(List.of(new DiscoverySky.Under(COMET, 500, 12_500, moved, 42L)), sky.under());
    }

    @Test
    void aSkyKeepsAtMostSixteenOfEach() {
        List<DiscoveryRun> runs = new java.util.ArrayList<>();
        for (int i = 0; i < 20; i++) {
            runs.add(run(COMET, i));
        }
        assertEquals(DiscoverySky.MOST, DiscoverySky.of(Map.of(), runs, 1_000, ENTRIES, (r, e) -> r.spot()).under().size());
    }
}
