package com.voidreclaimer.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.discovery.DiscoveryRun;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class DiscoveryScheduleTest {
    private static final int THREE_DAYS = 3 * 20 * 60;

    @Test
    void theMeanGapIsTheEntrysSecondsInTicks() {
        assertEquals(THREE_DAYS * 20L, DiscoverySchedule.gapTicks(THREE_DAYS, 0.0, 1.0, 0.9));
        assertEquals(THREE_DAYS * 20L, DiscoverySchedule.gapTicks(THREE_DAYS, 0.5, 1.0, 0.5));
    }

    @Test
    void jitterStraysEitherWayByItsShare() {
        assertEquals(500 * 20L, DiscoverySchedule.gapTicks(1000, 0.5, 1.0, 0.0));
        assertEquals(1500 * 20L, DiscoverySchedule.gapTicks(1000, 0.5, 1.0, 1.0));
        assertEquals(1250 * 20L, DiscoverySchedule.gapTicks(1000, 0.5, 1.0, 0.75));
        // A jitter over 1 is held at 1: never a gap below nothing.
        assertEquals(20L, DiscoverySchedule.gapTicks(1000, 3.0, 1.0, 0.0));
    }

    @Test
    void theRateScaleMultipliesTheGap() {
        assertEquals(2000 * 20L, DiscoverySchedule.gapTicks(1000, 0.0, 2.0, 0.3));
        assertEquals(250 * 20L, DiscoverySchedule.gapTicks(1000, 0.0, 0.25, 0.3));
    }

    @Test
    void zeroSecondsOrAZeroScaleNeverComesByItself() {
        assertEquals(DiscoverySchedule.NEVER, DiscoverySchedule.gapTicks(0, 0.5, 1.0, 0.5));
        assertEquals(DiscoverySchedule.NEVER, DiscoverySchedule.gapTicks(1000, 0.5, 0.0, 0.5));
        assertFalse(DiscoverySchedule.due(DiscoverySchedule.NEVER, Long.MAX_VALUE));
    }

    @Test
    void anEntryIsPlannedAnewAsTheScaleGoesToZeroAndBack() {
        assertTrue(DiscoverySchedule.replan(null, 0, 1.0), "one never planned");
        assertFalse(DiscoverySchedule.replan(500L, 1000, 1.0), "a plan that stands");
        assertTrue(DiscoverySchedule.replan(500L, 1000, 0.0), "planned, and the scale is now 0");
        assertFalse(DiscoverySchedule.replan(DiscoverySchedule.NEVER, 1000, 0.0), "never, and the scale is still 0");
        assertTrue(DiscoverySchedule.replan(DiscoverySchedule.NEVER, 1000, 1.0), "never, and the scale is back");
        assertFalse(DiscoverySchedule.replan(DiscoverySchedule.NEVER, 0, 1.0), "an entry of 0 seconds never comes by itself");
        assertFalse(DiscoverySchedule.replan(500L, 0, 1.0), "an entry of 0 seconds planned by a command");
    }

    @Test
    void aGapIsAtLeastASecondAndDueFromItsTick() {
        assertEquals(20L, DiscoverySchedule.gapTicks(1, 0.0, 0.01, 0.5));
        assertFalse(DiscoverySchedule.due(100, 99));
        assertTrue(DiscoverySchedule.due(100, 100));
        assertTrue(DiscoverySchedule.due(100, 5000));
        assertEquals(1000 + 2 * 20, DiscoverySchedule.endTick(1000, 2));
    }

    @Test
    void aSavedRowNoPackHasComesBackAsSaved() {
        ResourceLocation known = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "comet");
        ResourceLocation gone = ResourceLocation.fromNamespaceAndPath("some_gone_pack", "rift");
        CompoundTag state = new CompoundTag();
        state.putInt("rocks", 7);
        Map<ResourceLocation, Long> next = new LinkedHashMap<>();
        next.put(known, 1234L);
        next.put(gone, 99L);
        DiscoveryClock.Saved saved = new DiscoveryClock.Saved(next,
                List.of(new DiscoveryRun(gone, 10L, 50L, new Vec3(1.5, 2, -3), 42L, state)));
        Tag written = DiscoveryClock.Saved.CODEC.encodeStart(NbtOps.INSTANCE, saved).getOrThrow();
        DiscoveryClock.Saved read = DiscoveryClock.Saved.CODEC.parse(NbtOps.INSTANCE, written).getOrThrow();
        assertEquals(saved.next(), read.next());
        assertEquals(saved.runs(), read.runs());
        assertEquals(7, read.runs().get(0).state().getInt("rocks"));
    }
}
