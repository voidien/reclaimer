package com.voidreclaimer.railgun;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.registry.ModCodecs;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** A Cargo Relay launches only with its two ends in two worlds, and the saved list keeps a row it can't read. */
class CargoRelayTest {
    private static final GlobalPos SPACE_GUN = at("void_reclaimer:deep_space", 1, 2, 3);
    private static final GlobalPos SPACE_CATCHER = at("void_reclaimer:deep_space", 4, 5, 6);
    private static final GlobalPos EARTH_CATCHER = at("void_reclaimer:ruined_earth", 7, 8, 9);

    private static GlobalPos at(String dimension, int x, int y, int z) {
        return GlobalPos.of(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(dimension)), new BlockPos(x, y, z));
    }

    @Test
    void onlyARailgunAndACatcherInTwoWorldsAreReady() {
        assertFalse(CargoRelayLink.NONE.ready());
        assertFalse(CargoRelayLink.NONE.withRailgun(SPACE_GUN).ready(), "a railgun alone");
        assertFalse(CargoRelayLink.NONE.withCatcher(EARTH_CATCHER).ready(), "a Catcher alone");
        CargoRelayLink oneWorld = CargoRelayLink.NONE.withRailgun(SPACE_GUN).withCatcher(SPACE_CATCHER);
        assertFalse(oneWorld.ready(), "both in one world");
        assertTrue(oneWorld.oneWorld());
        CargoRelayLink twoWorlds = oneWorld.withCatcher(EARTH_CATCHER);
        assertTrue(twoWorlds.ready(), "a new Catcher takes the old one's place");
        assertFalse(twoWorlds.oneWorld());
        assertEquals(EARTH_CATCHER, twoWorlds.catcher().orElseThrow());
    }

    @Test
    void aRelayWorksWhileItHasLifeOrNeverWears() {
        java.util.UUID id = new java.util.UUID(1L, 2L);
        assertTrue(new CargoRelay(id, SPACE_GUN, EARTH_CATCHER, 0L, 5L).live(), "one with life left");
        assertTrue(new CargoRelay(id, SPACE_GUN, EARTH_CATCHER, 0L, CargoRelay.NEVER_WEARS).live(), "one that never wears");
        assertFalse(new CargoRelay(id, SPACE_GUN, EARTH_CATCHER, 0L, 0L).live(), "one worn out");
    }

    @Test
    void onlyARelayGoingFromLiveToFailedCountsAsAFailure() {
        CargoRelay full = new CargoRelay(new UUID(1L, 2L), SPACE_GUN, EARTH_CATCHER, 0L, 1_300L);
        CargoRelay dead = new CargoRelay(new UUID(3L, 4L), SPACE_GUN, EARTH_CATCHER, 0L, 0L);
        CargoRelay forever = new CargoRelay(new UUID(5L, 6L), SPACE_GUN, EARTH_CATCHER, 0L, CargoRelay.NEVER_WEARS);
        List<CargoRelay> before = List.of(full, dead, forever);
        assertFalse(CargoRelays.failed(before, before.stream().map(relay -> relay.worn(1_200L)).toList()), "worn, none failed");
        assertFalse(CargoRelays.failed(List.of(dead), List.of(dead.worn(1_200L))), "one already failed");
        assertTrue(CargoRelays.failed(before, before.stream().map(relay -> relay.worn(1_300L)).toList()), "one worn to nothing");
    }

    @Test
    void wearTakesLifeDownToNothingAndLeavesANeverWearingOneAlone() {
        java.util.UUID id = new java.util.UUID(1L, 2L);
        CargoRelay relay = new CargoRelay(id, SPACE_GUN, EARTH_CATCHER, 0L, 1_300L);
        assertEquals(100L, relay.worn(1_200L).lifeLeft());
        assertEquals(0L, relay.worn(1_200L).worn(1_200L).lifeLeft(), "never below 0");
        assertFalse(relay.worn(1_200L).worn(1_200L).live());
        CargoRelay never = new CargoRelay(id, SPACE_GUN, EARTH_CATCHER, 0L, CargoRelay.NEVER_WEARS);
        assertEquals(CargoRelay.NEVER_WEARS, never.worn(1_200L).lifeLeft());
    }

    @Test
    void itWarnsOnceAsItsLifeFallsToTheWarning() {
        assertTrue(CargoRelay.warnsAt(73_200L, 72_000L, 72_000L), "falling to it");
        assertTrue(CargoRelay.warnsAt(72_600L, 71_400L, 72_000L), "falling past it");
        assertFalse(CargoRelay.warnsAt(72_000L, 70_800L, 72_000L), "already warned");
        assertFalse(CargoRelay.warnsAt(80_000L, 78_800L, 72_000L), "not yet");
        assertFalse(CargoRelay.warnsAt(1_000L, 0L, 72_000L), "failed");
        assertFalse(CargoRelay.warnsAt(CargoRelay.NEVER_WEARS, CargoRelay.NEVER_WEARS, 72_000L), "never wears");
        assertFalse(CargoRelay.warnsAt(73_200L, 72_000L, 0L), "no warning set");
    }

    @Test
    void aLifeOfNoneNeverWears() {
        assertEquals(CargoRelay.NEVER_WEARS, CargoRelay.lifeAtLaunch(0L));
        assertEquals(1_440_000L, CargoRelay.lifeAtLaunch(1_440_000L));
    }

    @Test
    void theSavedListKeepsARowItCantReadAndWritesItBack() {
        var codec = ModCodecs.keepingUnread(CargoRelay.CODEC, "a Cargo Relay");
        CargoRelay relay = new CargoRelay(new UUID(1L, 2L), SPACE_GUN, EARTH_CATCHER, 100L, 1_440_000L);
        Tag good = CargoRelay.CODEC.encodeStart(NbtOps.INSTANCE, relay).getOrThrow();
        CompoundTag broken = ((CompoundTag) good).copy();
        broken.getCompound("catcher").put("dimension", StringTag.valueOf("Not An Id!"));
        ListTag saved = new ListTag();
        saved.add(good);
        saved.add(broken);

        ModCodecs.Kept<CargoRelay> read = codec.parse(NbtOps.INSTANCE, saved).getOrThrow();
        assertEquals(List.of(relay), read.read());
        assertEquals(List.of(broken), read.unread());
        Tag written = codec.encodeStart(NbtOps.INSTANCE, read).getOrThrow();
        assertEquals(saved, written, "both rows go back to the disk");
    }
}
