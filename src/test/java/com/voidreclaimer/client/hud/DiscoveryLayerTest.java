package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.discovery.Discovery;
import com.voidreclaimer.discovery.DiscoverySky;
import com.voidreclaimer.discovery.NoticeDiscovery;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The HUD's discovery line and marks (exploration plan item 4): who sees what, and when. */
class DiscoveryLayerTest {
    private static final ResourceLocation COMET = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "comet");
    private static final ResourceLocation WRECK = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "rogue_wreck");
    private static final ResourceLocation LATE = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "late");
    private static final ResourceLocation MILESTONE = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "far_along");

    private static Discovery entry(Optional<ResourceLocation> milestone, int color) {
        return new Discovery(List.of(), milestone, 3600, 0f, 300, 600, color, Optional.empty(), new NoticeDiscovery(Optional.empty()));
    }

    private static final Function<ResourceLocation, Optional<Discovery>> ENTRIES = id -> id.equals(LATE)
            ? Optional.of(entry(Optional.of(MILESTONE), 0x00FF00)) : id.equals(WRECK) ? Optional.of(entry(Optional.empty(), 0x8888FF))
            : id.equals(COMET) ? Optional.of(entry(Optional.empty(), 0xE6B8FF)) : Optional.empty();
    /** A player who has not reached {@link #MILESTONE}. */
    private static final java.util.function.Predicate<Discovery> EARLY = entry -> entry.milestone().isEmpty();

    private static TranslatableContents text(DiscoveryLayer.Line line) {
        return (TranslatableContents) line.text().getContents();
    }

    @Test
    void aRunUnderWayShowsWithoutAScannerAndBeatsOneComing() {
        DiscoverySky sky = new DiscoverySky(List.of(new DiscoverySky.Coming(WRECK, 1_100)),
                List.of(new DiscoverySky.Under(COMET, 0, 12_000, Vec3.ZERO, 1L)));
        DiscoveryLayer.Line line = DiscoveryLayer.line(sky, 1_000, ENTRIES, EARLY, false).orElseThrow();
        assertEquals("hud.void_reclaimer.discovery.under", text(line).getKey());
        assertEquals(550L, text(line).getArgs()[1], "11,000 ticks left: 550 s");
        assertEquals(0xE6B8FF, line.colour());
        assertEquals("hud.void_reclaimer.discovery.under", text(DiscoveryLayer.line(sky, 1_000, ENTRIES, EARLY, true).orElseThrow()).getKey(),
                "the run under way first, scanner or not");
    }

    @Test
    void oneComingShowsOnlyWithAScanner() {
        DiscoverySky sky = new DiscoverySky(List.of(new DiscoverySky.Coming(WRECK, 1_101)), List.of());
        assertTrue(DiscoveryLayer.line(sky, 1_000, ENTRIES, EARLY, false).isEmpty());
        DiscoveryLayer.Line line = DiscoveryLayer.line(sky, 1_000, ENTRIES, EARLY, true).orElseThrow();
        assertEquals("hud.void_reclaimer.discovery.coming", text(line).getKey());
        assertEquals(6L, text(line).getArgs()[1], "101 ticks: 6 s, rounded up");
    }

    @Test
    void anEntryPastThePlayersMilestoneOrGoneShowsNothing() {
        DiscoverySky sky = new DiscoverySky(List.of(new DiscoverySky.Coming(LATE, 1_100)),
                List.of(new DiscoverySky.Under(LATE, 0, 2_000, Vec3.ZERO, 1L), new DiscoverySky.Under(GONE_ID, 0, 2_000, Vec3.ZERO, 1L)));
        assertTrue(DiscoveryLayer.line(sky, 1_000, ENTRIES, EARLY, true).isEmpty());
        assertTrue(DiscoveryLayer.marksOf(sky, ENTRIES, EARLY, Vec3.ZERO, c -> 10).isEmpty());
        assertTrue(DiscoveryLayer.line(sky, 1_000, ENTRIES, entry -> true, true).isPresent(), "a player past it sees it");
    }

    private static final ResourceLocation GONE_ID = ResourceLocation.fromNamespaceAndPath("gone_mod", "thing");

    @Test
    void theRunEndingSoonestHasTheLine() {
        DiscoverySky sky = new DiscoverySky(List.of(), List.of(new DiscoverySky.Under(COMET, 0, 9_000, Vec3.ZERO, 1L),
                new DiscoverySky.Under(WRECK, 0, 3_000, Vec3.ZERO, 1L)));
        assertEquals(0x8888FF, DiscoveryLayer.line(sky, 1_000, ENTRIES, EARLY, false).orElseThrow().colour());
    }

    @Test
    void secondsRoundUpAndNeverGoBelowNothing() {
        assertEquals(1, DiscoveryLayer.secondsTo(1_001, 1_000));
        assertEquals(1, DiscoveryLayer.secondsTo(1_020, 1_000));
        assertEquals(2, DiscoveryLayer.secondsTo(1_021, 1_000));
        assertEquals(0, DiscoveryLayer.secondsTo(900, 1_000));
    }

    @Test
    void theWeatherAndTheDiscoveryTakeTurnsOfThreeSeconds() {
        assertFalse(DiscoveryLayer.discoveryTurn(0));
        assertFalse(DiscoveryLayer.discoveryTurn(59));
        assertTrue(DiscoveryLayer.discoveryTurn(60));
        assertTrue(DiscoveryLayer.discoveryTurn(119));
        assertFalse(DiscoveryLayer.discoveryTurn(120));
    }

    @Test
    void aMarkStandsWhereEachRunIsNearestFirstLabelledWithNameAndDistance() {
        DiscoverySky sky = new DiscoverySky(List.of(), List.of(new DiscoverySky.Under(COMET, 0, 9_000, new Vec3(400, 0, 0), 1L),
                new DiscoverySky.Under(WRECK, 0, 9_000, new Vec3(0, 0, 100), 2L)));
        List<MarkSource.Mark> marks = DiscoveryLayer.marksOf(sky, ENTRIES, EARLY, Vec3.ZERO, c -> 10);
        assertEquals(2, marks.size());
        assertEquals(new Vec3(0, 0, 100), marks.get(0).at(), "the wreck, nearer, first");
        assertEquals(MarkerShape.DISCOVERY, marks.get(0).shape());
        TranslatableContents label = (TranslatableContents) marks.get(1).label().getContents();
        assertEquals("hud.void_reclaimer.discovery.mark", label.getKey());
        assertEquals(400L, label.getArgs()[1]);
        assertEquals(0xFF000000, marks.get(1).colour() & 0xFF000000, "opaque");
    }

    @Test
    void pastTheNearestThreeAMarkHasNoLabel() {
        List<DiscoverySky.Under> runs = new java.util.ArrayList<>();
        for (int i = 1; i <= 4; i++) {
            runs.add(new DiscoverySky.Under(COMET, 0, 9_000, new Vec3(i * 100, 0, 0), i));
        }
        List<MarkSource.Mark> marks = DiscoveryLayer.marksOf(new DiscoverySky(List.of(), runs), ENTRIES, EARLY, Vec3.ZERO, c -> 10);
        assertNull(marks.get(3).label());
    }
}
