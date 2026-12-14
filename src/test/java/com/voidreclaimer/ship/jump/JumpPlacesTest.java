package com.voidreclaimer.ship.jump;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
    void aSaveKeepsAKindNoModKnowsButDropsOnlyAKnownRowItCannotRead() {
        JumpPlaces places = JumpPlaces.EMPTY
                .withKnown(new JumpPlaces.Known(ResourceLocation.fromNamespaceAndPath("gone_mod", "beacon"), UUID.randomUUID(), SPACE, "Far", Vec3.ZERO));
        var json = JumpPlaces.CODEC.encodeStart(JsonOps.INSTANCE, places).getOrThrow();
        assertEquals(places, JumpPlaces.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow(), "a round trip, a gone mod's kind kept as saved");
        json.getAsJsonObject().getAsJsonArray("known").add("not a place");
        JumpPlaces read = JumpPlaces.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(places.known(), read.known(), "an unreadable known place is dropped alone");
        assertFalse(read.hasOldMarks(), "a list made since the waypoints has no old marks");
    }

    @Test
    void clearingEmptiesTheKnownPlacesAndKeepsOldMarksStillToJoin() {
        JumpPlaces places = new JumpPlaces(List.of(new JumpPlaces.Known(VoidReclaimer.id("station"), UUID.randomUUID(), SPACE, "Dock", Vec3.ZERO)),
                List.of(com.voidreclaimer.marks.Waypoint.mark("Home", SPACE, Vec3.ZERO)), List.of());
        JumpPlaces cleared = places.cleared();
        assertTrue(cleared.known().isEmpty(), "a clear left known places: " + cleared);
        assertEquals(places.oldMarks(), cleared.oldMarks(), "a clear threw away marks still waiting to join the waypoints");
    }

    @Test
    void aNameIsKeptCleanAndOneWithNothingLeftIsRefused() {
        assertEquals("Home base", JumpPlaces.cleanName("  Home\u00a7a base\n "));
        assertEquals("", JumpPlaces.cleanName(" \u00a7 \t"));
        String longName = "\u6c34".repeat(30_000);
        assertEquals(JumpPlaces.LONGEST_NAME, JumpPlaces.cleanName(longName).length(), "a long name is cut to the longest");
        assertEquals(JumpPlaces.LONGEST_NAME, com.voidreclaimer.marks.Waypoint.mark(longName, SPACE, Vec3.ZERO).name().length(), "a long saved name is cut, not lost");
        String pairs = "\uD83D\uDE80".repeat(60);
        assertEquals(JumpPlaces.LONGEST_NAME, JumpPlaces.cleanName(pairs).codePointCount(0, JumpPlaces.cleanName(pairs).length()), "a pair is never split");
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
