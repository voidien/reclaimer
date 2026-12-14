package com.voidreclaimer.marks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Optional;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class HudMarksTest {
    private static GlobalPos at(int x) {
        return GlobalPos.of(Level.OVERWORLD, new BlockPos(x, 64, 0));
    }

    private static HudMarks pinned(HudMarks marks, HudMarks.Pin pin) {
        return marks.with(pin).orElseThrow();
    }

    private static HudMarks saveAndLoad(HudMarks marks) {
        Tag saved = HudMarks.CODEC.encodeStart(NbtOps.INSTANCE, marks).getOrThrow();
        return HudMarks.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
    }

    @Test
    void aSeventeenthBlockIsRefusedAndAPinnedOneStillChanges() {
        HudMarks marks = HudMarks.NONE;
        for (int x = 0; x < HudMarks.MOST_PINS; x++) {
            assertFalse(marks.full());
            marks = pinned(marks, HudMarks.Pin.at(at(x)));
        }
        assertTrue(marks.full());
        assertTrue(marks.with(HudMarks.Pin.at(at(HudMarks.MOST_PINS))).isEmpty(), "a 17th block is refused");
        assertTrue(marks.has(HudMarks.Pin.at(at(0))), "the oldest is never dropped for it");
        HudMarks.Pin seen = new HudMarks.Pin(at(3), Optional.of(new UUID(1, 2)), Optional.empty(), Optional.empty());
        HudMarks updated = marks.with(seen).orElseThrow(() -> new AssertionError("a pinned block is refused at the cap"));
        assertEquals(seen, updated.pins().get(3), "a pinned block keeps its spot");
        assertEquals(HudMarks.MOST_PINS, updated.pins().size());
    }

    @Test
    void withAndWithout() {
        HudMarks marks = pinned(pinned(HudMarks.NONE, HudMarks.Pin.at(at(1))), HudMarks.Pin.at(at(2)));
        assertSame(marks, marks.with(HudMarks.Pin.at(at(1))).orElseThrow(), "the same pin changes nothing");
        assertEquals(List.of(at(1), at(2)), marks.pins().stream().map(HudMarks.Pin::place).toList());
        assertFalse(marks.without(HudMarks.Pin.at(at(1))).has(HudMarks.Pin.at(at(1))));
        assertTrue(marks.without(HudMarks.Pin.at(at(1))).has(HudMarks.Pin.at(at(2))));
        assertSame(marks, marks.without(HudMarks.Pin.at(at(3))), "a place not pinned changes nothing");

        UUID id = new UUID(5, 6);
        HudMarks withId = pinned(HudMarks.NONE, new HudMarks.Pin(at(1), Optional.of(id), Optional.empty(), Optional.empty()));
        HudMarks moved = pinned(withId, new HudMarks.Pin(at(9), Optional.of(id), Optional.of(new Vec3(1, 2, 3)), Optional.empty()));
        assertEquals(1, moved.pins().size(), "a block found at a new place by its id is the same pin");
        assertEquals(at(9), moved.pins().get(0).place());
        HudMarks other = pinned(withId, new HudMarks.Pin(at(1), Optional.of(new UUID(7, 8)), Optional.empty(), Optional.empty()));
        assertEquals(2, other.pins().size(), "another id at the same place is another block (a copy)");
    }

    @Test
    void hasAndWithoutFindABlockByItsIdAsWithDoes() {
        UUID id = new UUID(11, 12);
        UUID copy = new UUID(13, 14);
        HudMarks.Pin aboard = new HudMarks.Pin(at(1), Optional.of(id), Optional.empty(), Optional.empty());
        HudMarks.Pin itsCopy = new HudMarks.Pin(at(1), Optional.of(copy), Optional.empty(), Optional.empty());
        HudMarks marks = pinned(pinned(HudMarks.NONE, aboard), itsCopy);
        HudMarks.Pin setDown = new HudMarks.Pin(at(40), Optional.of(id), Optional.empty(), Optional.empty());
        assertTrue(marks.has(setDown), "a block found at a new place by its id still reads as pinned");
        HudMarks unpinned = marks.without(setDown);
        assertEquals(List.of(itsCopy), unpinned.pins(), "unpinned by its id from its new place, the copy at its old place kept");
        assertFalse(marks.has(new HudMarks.Pin(at(1), Optional.of(new UUID(15, 16)), Optional.empty(), Optional.empty())),
                "another id at a pinned place is another block");
        assertTrue(marks.has(HudMarks.Pin.at(at(1))), "a pin known by its place alone matches by place");
        HudMarks withUnread = new HudMarks(marks.pins(), List.of(new CompoundTag()), com.voidreclaimer.marks.Waypoints.NONE);
        assertEquals(1, withUnread.without(setDown).unread().size(), "the unread pins stay");
    }

    @Test
    void aPinItCantReadIsKeptAndDoesNotCount() {
        ResourceLocation gone = ResourceLocation.fromNamespaceAndPath("gone_mod", "machine");
        HudMarks marks = pinned(pinned(HudMarks.NONE,
                new HudMarks.Pin(at(5), Optional.of(new UUID(3, 4)), Optional.of(new Vec3(0.5, 1, -2)), Optional.of(gone))),
                HudMarks.Pin.at(at(6)));
        assertEquals(marks, saveAndLoad(marks), "every field comes back");

        CompoundTag saved = (CompoundTag) HudMarks.CODEC.encodeStart(NbtOps.INSTANCE, marks).getOrThrow();
        CompoundTag odd = new CompoundTag();
        odd.put("dimension", StringTag.valueOf("not a dimension!"));
        ((ListTag) saved.get("pins")).add(odd);
        HudMarks read = HudMarks.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        assertEquals(marks.pins(), read.pins());
        assertEquals(1, read.unread().size(), "the pin it couldn't read is kept");
        HudMarks again = saveAndLoad(pinned(read, HudMarks.Pin.at(at(7))));
        assertEquals(1, again.unread().size(), "and written back with the rest");
        assertTrue(again.has(HudMarks.Pin.at(at(7))));
        assertEquals(odd, again.unread().get(0), "as it was saved");

        HudMarks unreadOnly = new HudMarks(List.of(), List.of(odd, odd), com.voidreclaimer.marks.Waypoints.NONE);
        for (int x = 0; x < HudMarks.MOST_PINS; x++) {
            unreadOnly = pinned(unreadOnly, HudMarks.Pin.at(at(x)));
        }
        assertEquals(HudMarks.MOST_PINS, unreadOnly.pins().size(), "pins that can't be read take no room");
    }

    @Test
    void aBarePinAndASaveWithoutPinsRead() {
        CompoundTag bare = new CompoundTag();
        bare.putString("dimension", "gone_mod:elsewhere");
        bare.putIntArray("pos", new int[] {1, 2, 3});
        bare.putString("id", "not a uuid");
        ListTag pins = new ListTag();
        pins.add(bare);
        CompoundTag saved = new CompoundTag();
        saved.put("pins", pins);
        saved.put("points", new ListTag());
        HudMarks read = HudMarks.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        GlobalPos far = GlobalPos.of(ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("gone_mod", "elsewhere")),
                new BlockPos(1, 2, 3));
        assertEquals(List.of(HudMarks.Pin.at(far)), read.pins(), "a pin with no id or last point, in a gone mod's dimension, reads");
        assertTrue(read.unread().isEmpty());

        assertEquals(HudMarks.NONE, HudMarks.CODEC.parse(NbtOps.INSTANCE, new CompoundTag()).getOrThrow(), "a save without pins is none");
    }

    @Test
    void theClientIsSentThePinsThatShow() {
        HudMarks marks = pinned(HudMarks.NONE,
                new HudMarks.Pin(at(1), Optional.of(new UUID(9, 9)), Optional.of(new Vec3(1.25, -3, 7)), Optional.of(ResourceLocation.withDefaultNamespace("chest"))));
        marks = pinned(marks, HudMarks.Pin.at(at(2)));
        HudMarks withUnread = new HudMarks(marks.pins(), List.of(new CompoundTag()), com.voidreclaimer.marks.Waypoints.NONE);
        ByteBuf buffer = Unpooled.buffer();
        HudMarks.STREAM_CODEC.encode(buffer, withUnread);
        assertEquals(marks, HudMarks.STREAM_CODEC.decode(buffer), "the pins that show, and no unread ones");

        java.util.ArrayList<HudMarks.Pin> many = new java.util.ArrayList<>();
        for (int x = 0; x < HudMarks.MOST_PINS + 3; x++) {
            many.add(HudMarks.Pin.at(at(x)));
        }
        ByteBuf big = Unpooled.buffer();
        HudMarks.STREAM_CODEC.encode(big, new HudMarks(many, List.of(), com.voidreclaimer.marks.Waypoints.NONE));
        assertEquals(many.subList(0, HudMarks.MOST_PINS), HudMarks.STREAM_CODEC.decode(big).pins(),
                "a list grown past the cap sends the first 16");
    }

    @Test
    void aPinThatOnlyDriftedALittleIsNotSavedAgain() {
        UUID id = new UUID(4L, 2L);
        Optional<ResourceLocation> chest = Optional.of(ResourceLocation.withDefaultNamespace("chest"));
        HudMarks.Pin saved = new HudMarks.Pin(at(1), Optional.of(id), Optional.of(new Vec3(0.5, 64.5, 0.5)), chest);
        HudMarks.Pin drifted = saved.withLastWorld(new Vec3(7.5, 64.5, 0.5));
        assertSame(saved, saved.settled(drifted, 8.0), "a point moved 7 of 8 blocks keeps the saved pin");
        HudMarks.Pin far = saved.withLastWorld(new Vec3(8.5, 64.5, 0.5));
        assertEquals(far, saved.settled(far, 8.0), "a point moved 8 blocks is saved");
        HudMarks.Pin moved = new HudMarks.Pin(at(2), Optional.of(id), drifted.lastWorld(), chest);
        assertEquals(moved, saved.settled(moved, 8.0), "a new place is saved, however near its point");
        HudMarks.Pin renamed = new HudMarks.Pin(at(1), Optional.of(id), drifted.lastWorld(), Optional.of(ResourceLocation.withDefaultNamespace("barrel")));
        assertEquals(renamed, saved.settled(renamed, 8.0), "another block kind is saved");
        HudMarks.Pin newId = new HudMarks.Pin(at(1), Optional.of(new UUID(4L, 3L)), drifted.lastWorld(), chest);
        assertEquals(newId, saved.settled(newId, 8.0), "a new id is saved");
        HudMarks.Pin pointless = new HudMarks.Pin(at(1), Optional.of(id), Optional.empty(), chest);
        HudMarks.Pin first = pointless.withLastWorld(new Vec3(0.5, 64.5, 0.5));
        assertEquals(first, pointless.settled(first, 8.0), "a pin's first point is saved");
    }
}
