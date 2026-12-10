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
import net.minecraft.world.phys.Vec3;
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

    private static FarScreens.Row followed(GlobalPos place, UUID id, String name, Vec3 world) {
        ResourceLocation fabricator = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "fabricator");
        return new FarScreens.Row(place, Optional.of(fabricator), Optional.of(new UUID(9L, 9L)), Optional.of(id), Optional.of(name),
                Optional.of(world));
    }

    @Test
    void aRowsIdNameAndLastWorldAreSavedAndAnOlderRowReadsWithNone() {
        FarScreens screens = FarScreens.NONE.with(at(1)).seen(at(2), followed(at(2), new UUID(5L, 6L), "Ore line", new Vec3(1.5, 64.5, -3.25)));
        FarScreens read = saveAndLoad(screens);
        assertEquals(screens.rows(), read.rows(), "the id, the name and the last world point are saved");
        assertTrue(read.rows().getFirst().id().isEmpty() && read.rows().getFirst().name().isEmpty() && read.rows().getFirst().lastWorld().isEmpty(),
                "a row with none of them keeps none");

        ListTag saved = (ListTag) FarScreens.CODEC.encodeStart(NbtOps.INSTANCE, FarScreens.NONE.with(at(3), Optional.empty(), Optional.of(new UUID(1L, 1L)))).getOrThrow();
        CompoundTag older = saved.getCompound(0);
        assertFalse(older.contains("id") || older.contains("name") || older.contains("last_world"), "a row with no id writes none");
        FarScreens back = FarScreens.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        assertEquals(List.of(at(3)), back.places(), "a row saved before ids reads");
        assertTrue(back.unread().isEmpty(), "and is read, not kept aside");
    }

    @Test
    void aBadIdOrNameReadsAsNoneAndALongNameIsCut() {
        ListTag saved = (ListTag) FarScreens.CODEC.encodeStart(NbtOps.INSTANCE,
                FarScreens.NONE.seen(at(1), followed(at(1), new UUID(1L, 2L), "x", Vec3.ZERO))).getOrThrow();
        CompoundTag row = saved.getCompound(0);
        row.putString("id", "not an id");
        row.putInt("name", 4);
        FarScreens read = FarScreens.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        assertEquals(List.of(at(1)), read.places(), "a bad id or name keeps the row");
        assertTrue(read.rows().getFirst().id().isEmpty() && read.rows().getFirst().name().isEmpty());
        assertEquals(Optional.of(Vec3.ZERO), read.rows().getFirst().lastWorld(), "the rest of it is read");

        row.putString("name", "a".repeat(FarScreens.NAME_CHARS + 10));
        FarScreens longer = FarScreens.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        assertEquals(Optional.of("a".repeat(FarScreens.NAME_CHARS)), longer.rows().getFirst().name());
        assertTrue(new FarScreens.Row(at(2), Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(""), Optional.empty()).name().isEmpty(),
                "an empty name is none");
    }

    @Test
    void aRowSeenAtANewPlaceKeepsItsSpotAndOneMachineHasOneRow() {
        UUID id = new UUID(7L, 7L);
        FarScreens screens = FarScreens.NONE.with(at(1)).with(at(2)).with(at(3));
        FarScreens moved = screens.seen(at(2), followed(at(20), id, "Smelter", Vec3.ZERO));
        assertEquals(List.of(at(1), at(20), at(3)), moved.places(), "a row that followed its machine keeps its spot");
        assertSame(moved, moved.seen(at(20), followed(at(20), id, "Smelter", Vec3.ZERO)), "seen as it was changes nothing");
        FarScreens twice = moved.seen(at(3), followed(at(30), id, "Smelter", Vec3.ZERO));
        assertEquals(List.of(at(1), at(30)), twice.places(), "a second row holding the same id goes");
        FarScreens onto = moved.seen(at(1), followed(at(3), new UUID(8L, 8L), "Press", Vec3.ZERO));
        assertEquals(List.of(at(3), at(20)), onto.places(), "a row moved onto another's place takes it");
        FarScreens fresh = screens.seen(at(4), followed(at(4), new UUID(4L, 4L), "New", Vec3.ZERO));
        assertEquals(List.of(at(1), at(2), at(3), at(4)), fresh.places(), "a row not on the list joins last");
        assertEquals(Optional.of(id), moved.row(at(20)).flatMap(FarScreens.Row::id));
        assertEquals(Optional.of("Smelter"), moved.row(at(20)).flatMap(FarScreens.Row::name));
    }

    @Test
    void aKindOrShipSeenAgainKeepsTheIdNameAndLastWorld() {
        UUID id = new UUID(7L, 1L);
        FarScreens screens = FarScreens.NONE.seen(at(1), followed(at(1), id, "Kept", Vec3.ZERO));
        FarScreens again = screens.with(at(1), Optional.empty(), Optional.of(new UUID(2L, 2L)));
        FarScreens.Row row = again.rows().getFirst();
        assertEquals(Optional.of(id), row.id());
        assertEquals(Optional.of("Kept"), row.name());
        assertEquals(Optional.of(Vec3.ZERO), row.lastWorld());
    }
}
