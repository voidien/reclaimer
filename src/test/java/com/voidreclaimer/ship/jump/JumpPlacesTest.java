package com.voidreclaimer.ship.jump;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import com.voidreclaimer.VoidReclaimer;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class JumpPlacesTest {
    private static final ResourceKey<Level> SPACE = ResourceKey.create(Registries.DIMENSION, VoidReclaimer.id("deep_space"));

    private static JumpPlaces.Mark mark(String name, double x) {
        return new JumpPlaces.Mark(name, SPACE, new Vec3(x, 0, 0));
    }

    @Test
    void aMarkPastTheMostIsRefusedAndASameNamedOneIsMoved() {
        JumpPlaces places = JumpPlaces.EMPTY.withMark(mark("home", 1), 2).orElseThrow().withMark(mark("rock", 2), 2).orElseThrow();
        assertTrue(places.withMark(mark("third", 3), 2).isEmpty(), "a third mark past two is refused, none dropped for it");
        JumpPlaces moved = places.withMark(mark("HOME", 9), 2).orElseThrow();
        assertEquals(List.of("HOME", "rock"), moved.marks().stream().map(JumpPlaces.Mark::name).toList(), "a mark of the same name keeps its spot");
        assertEquals(9.0, moved.mark("home").orElseThrow().at().x, 1e-9);
        assertEquals(List.of("rock"), moved.withoutMark("Home").marks().stream().map(JumpPlaces.Mark::name).toList());
        assertSame(moved, moved.withoutMark("nowhere"));
    }

    @Test
    void aKnownPlaceIsKeptOnceAndTakesItsNewPlace() {
        UUID id = UUID.randomUUID();
        ResourceLocation station = VoidReclaimer.id("station");
        JumpPlaces.Known first = new JumpPlaces.Known(station, id, SPACE, "Dock", new Vec3(0, 0, 0));
        JumpPlaces places = JumpPlaces.EMPTY.withKnown(first).withKnown(new JumpPlaces.Known(VoidReclaimer.id("relay"), id, SPACE, "", Vec3.ZERO));
        assertEquals(2, places.known().size(), "a relay and a station with one id are two places");
        assertSame(places, places.withKnown(first), "seen again where it was: nothing changes");
        JumpPlaces moved = places.withKnown(new JumpPlaces.Known(station, id, SPACE, "Dock", new Vec3(50, 0, 0)));
        assertEquals(2, moved.known().size());
        assertEquals(50.0, moved.known().get(0).lastSeen().x, 1e-9, "the station moved, and keeps its spot in the list");
    }

    @Test
    void aSaveKeepsAKindNoModKnowsAndAMarkItCannotReadButDropsOnlyAKnownRowItCannotRead() {
        JumpPlaces places = JumpPlaces.EMPTY.withMark(mark("home", 1), 32).orElseThrow()
                .withKnown(new JumpPlaces.Known(ResourceLocation.fromNamespaceAndPath("gone_mod", "beacon"), UUID.randomUUID(), SPACE, "Far", Vec3.ZERO));
        var json = JumpPlaces.CODEC.encodeStart(JsonOps.INSTANCE, places).getOrThrow();
        assertEquals(places, JumpPlaces.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow(), "a round trip, a gone mod's kind kept as saved");
        json.getAsJsonObject().getAsJsonArray("marks").add("not a mark");
        json.getAsJsonObject().getAsJsonArray("known").add("not a place");
        JumpPlaces read = JumpPlaces.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(places.marks(), read.marks(), "an unreadable mark costs the others nothing");
        assertEquals(places.known(), read.known(), "an unreadable known place is dropped alone");
        assertEquals(1, read.unreadMarks().size(), "the unreadable mark is kept as saved");
        JumpPlaces moved = read.withMark(mark("rock", 2), 32).orElseThrow().withKnown(new JumpPlaces.Known(SPACE.location(), UUID.randomUUID(), SPACE, "", Vec3.ZERO));
        var again = JumpPlaces.CODEC.encodeStart(JsonOps.INSTANCE, moved).getOrThrow();
        assertEquals(3, again.getAsJsonObject().getAsJsonArray("marks").size(), "the unreadable mark was not written back beside the others");
        assertEquals("not a mark", again.getAsJsonObject().getAsJsonArray("marks").get(2).getAsString());
    }

    @Test
    void clearingEmptiesWhatThePlayerSeesAndKeepsAMarkNoOneCanReadNow() {
        ResourceKey<Level> gone = ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("gone_mod", "hollow"));
        JumpPlaces places = JumpPlaces.EMPTY.withMark(new JumpPlaces.Mark("Hollow", gone, new Vec3(5, 6, 7)), 32).orElseThrow()
                .withKnown(new JumpPlaces.Known(VoidReclaimer.id("station"), UUID.randomUUID(), SPACE, "Dock", Vec3.ZERO));
        var json = JumpPlaces.CODEC.encodeStart(JsonOps.INSTANCE, places).getOrThrow();
        json.getAsJsonObject().getAsJsonArray("marks").add("not a mark");
        JumpPlaces read = JumpPlaces.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(gone, read.mark("hollow").orElseThrow().dimension(), "a mark in a dimension no mod has now is kept as named");
        JumpPlaces cleared = read.cleared();
        assertTrue(cleared.marks().isEmpty() && cleared.known().isEmpty(), "the list the player sees is empty after a clear: " + cleared);
        assertEquals(read.unreadMarks(), cleared.unreadMarks(), "a mark that cannot be read is kept as saved, not thrown away by a clear");
        var again = JumpPlaces.CODEC.encodeStart(JsonOps.INSTANCE, cleared).getOrThrow();
        assertEquals("not a mark", again.getAsJsonObject().getAsJsonArray("marks").get(0).getAsString(), "and it is written back");
    }

    @Test
    void aNameIsKeptCleanAndOneWithNothingLeftIsRefused() {
        assertEquals("Home base", JumpPlaces.cleanName("  Home\u00a7a base\n "));
        assertEquals("", JumpPlaces.cleanName(" \u00a7 \t"));
        String longName = "\u6c34".repeat(30_000);
        assertEquals(JumpPlaces.LONGEST_NAME, JumpPlaces.cleanName(longName).length(), "a long name is cut to the longest");
        assertEquals(JumpPlaces.LONGEST_NAME, new JumpPlaces.Mark(longName, SPACE, Vec3.ZERO).name().length(), "a long saved name is cut, not lost");
        String pairs = "\uD83D\uDE80".repeat(60);
        assertEquals(JumpPlaces.LONGEST_NAME, JumpPlaces.cleanName(pairs).codePointCount(0, JumpPlaces.cleanName(pairs).length()), "a pair is never split");
        assertTrue(JumpPlaces.EMPTY.withMark(mark("   ", 1), 32).isEmpty(), "a blank mark was kept");
        assertEquals("Dock", new JumpPlaces.Known(SPACE.location(), UUID.randomUUID(), SPACE, "Dock\u0007", Vec3.ZERO).name());
    }

    @Test
    void aLookRoundLearnsWhatIsNearAndMovesWhatIsKnownButLearnsNothingFar() {
        UUID near = UUID.randomUUID(), far = UUID.randomUUID();
        JumpPlaces.Known dock = new JumpPlaces.Known(VoidReclaimer.id("station"), near, SPACE, "Dock", new Vec3(10, 0, 0));
        JumpPlaces.Known relay = new JumpPlaces.Known(VoidReclaimer.id("relay"), far, SPACE, "", new Vec3(9_000, 0, 0));
        JumpPlaces first = JumpPlaces.EMPTY.seen(List.of(dock), List.of(dock, relay));
        assertEquals(List.of(dock), first.known(), "only the place near is learnt");
        JumpPlaces.Known moved = new JumpPlaces.Known(VoidReclaimer.id("station"), near, SPACE, "Dock 2", new Vec3(500, 0, 0));
        JumpPlaces later = first.seen(List.of(), List.of(moved, relay));
        assertEquals(List.of(moved), later.known(), "a known station takes its new name and place, far off");
        assertSame(later, later.seen(List.of(), List.of(moved, relay)), "nothing new: the same");
    }
}
