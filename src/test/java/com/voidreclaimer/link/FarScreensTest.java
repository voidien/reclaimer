package com.voidreclaimer.link;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

class FarScreensTest {
    private static GlobalPos at(int x) {
        return GlobalPos.of(Level.OVERWORLD, new BlockPos(x, 64, 0));
    }

    private static FarScreens saveAndLoad(FarScreens screens) {
        Tag saved = FarScreens.CODEC.encodeStart(NbtOps.INSTANCE, screens).getOrThrow();
        return FarScreens.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
    }

    @Test
    void aPlaceJoinsOnceAndLeaves() {
        FarScreens screens = FarScreens.NONE.with(at(1)).with(at(2));
        assertSame(screens, screens.with(at(1)), "a place already on the list changes nothing");
        assertEquals(List.of(at(1), at(2)), screens.places());
        assertFalse(screens.without(at(1)).has(at(1)));
        assertTrue(screens.without(at(1)).has(at(2)));
        assertSame(screens, screens.without(at(3)), "a place not on the list changes nothing");
    }

    @Test
    void theOldestGoesPastTheMost() {
        FarScreens screens = FarScreens.NONE;
        for (int x = 0; x <= FarScreens.MOST; x++) {
            screens = screens.with(at(x));
        }
        assertEquals(FarScreens.MOST, screens.places().size());
        assertFalse(screens.has(at(0)), "the oldest place went");
        assertTrue(screens.has(at(FarScreens.MOST)), "the newest place stayed");
    }

    @Test
    void theListIsSavedAndARowItCantReadIsKept() {
        FarScreens screens = FarScreens.NONE.with(at(5)).with(at(6));
        assertEquals(screens.places(), saveAndLoad(screens).places());

        ListTag saved = (ListTag) FarScreens.CODEC.encodeStart(NbtOps.INSTANCE, screens).getOrThrow();
        CompoundTag odd = new CompoundTag();
        odd.put("dimension", StringTag.valueOf("not a dimension!"));
        saved.add(odd);
        FarScreens read = FarScreens.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        assertEquals(screens.places(), read.places());
        assertEquals(1, read.unread().size(), "the row it couldn't read is kept");
        FarScreens again = saveAndLoad(read.with(at(7)));
        assertEquals(1, again.unread().size(), "and written back with the rest");
        assertTrue(again.has(at(7)));
    }

    @Test
    void eachRowKeepsItsKindAndATakenKindKeepsItsSpot() {
        ResourceLocation core = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "station_core");
        ResourceLocation gone = ResourceLocation.fromNamespaceAndPath("gone_mod", "machine");
        FarScreens screens = FarScreens.NONE.with(at(1)).with(at(2), Optional.of(gone));
        assertTrue(screens.kind(at(1)).isEmpty());
        FarScreens seen = screens.with(at(1), Optional.of(core));
        assertEquals(List.of(at(1), at(2)), seen.places(), "a place seen again keeps its spot");
        assertEquals(Optional.of(core), seen.kind(at(1)));
        assertSame(seen, seen.with(at(1), Optional.of(core)), "the same kind changes nothing");
        assertSame(seen, seen.with(at(1)), "no kind given keeps the one known");
        FarScreens read = saveAndLoad(seen);
        assertEquals(seen.rows(), read.rows(), "the kinds are saved, a gone mod's id among them");
        assertEquals(Optional.empty(), read.kind(at(3)));
    }

    @Test
    void aRowSavedAsABarePlaceReadsWithNoKind() {
        ListTag saved = new ListTag();
        saved.add(GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, at(4)).getOrThrow());
        FarScreens read = FarScreens.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        assertEquals(List.of(at(4)), read.places());
        assertTrue(read.kind(at(4)).isEmpty());
        assertTrue(read.unread().isEmpty(), "an older row is read, not kept aside");
    }

    @Test
    void aRowAboardAShipKeepsItsShipAndAnOlderRowReadsWithNone() {
        ResourceLocation launcher = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "probe_launcher");
        UUID ship = new UUID(1L, 2L);
        UUID other = new UUID(3L, 4L);
        FarScreens screens = FarScreens.NONE.with(at(1), Optional.of(launcher), Optional.of(ship)).with(at(2), Optional.of(launcher));
        assertEquals(Optional.of(ship), screens.ship(at(1)));
        assertTrue(screens.ship(at(2)).isEmpty(), "a row in the normal world has no ship");
        assertSame(screens, screens.with(at(1), Optional.of(launcher), Optional.of(ship)), "the same ship changes nothing");
        assertSame(screens, screens.with(at(1), Optional.empty(), Optional.empty()), "no ship given keeps the one known");
        FarScreens moved = screens.with(at(1), Optional.empty(), Optional.of(other));
        assertEquals(Optional.of(other), moved.ship(at(1)), "a ship given is taken");
        assertEquals(Optional.of(launcher), moved.kind(at(1)), "and the kind is kept");
        assertEquals(List.of(at(1), at(2)), moved.places(), "in its spot");
        FarScreens read = saveAndLoad(screens);
        assertEquals(screens.rows(), read.rows(), "the ship is saved");

        ListTag saved = (ListTag) FarScreens.CODEC.encodeStart(NbtOps.INSTANCE, FarScreens.NONE.with(at(3), Optional.of(launcher))).getOrThrow();
        FarScreens older = FarScreens.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        assertTrue(older.ship(at(3)).isEmpty(), "a row saved with no ship reads with none");
        assertTrue(older.unread().isEmpty(), "and is read, not kept aside");
    }
}
