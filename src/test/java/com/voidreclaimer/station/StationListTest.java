package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import com.google.gson.JsonArray;
import com.mojang.serialization.Codec;

class StationListTest {
    private static final UUID A = UUID.nameUUIDFromBytes("a".getBytes()), B = UUID.nameUUIDFromBytes("b".getBytes()), C = UUID.nameUUIDFromBytes("c".getBytes());
    private static final StationList LIST = new StationList(List.of(
            new StationList.Entry("Alpha", A, new Vec3(0, 0, 0), true, 2.0, StationList.Shares.FULL),
            new StationList.Entry("Beta", B, new Vec3(50, 0, 0), false, 1.5, new StationList.Shares(0.5, 0.25)),
            new StationList.Entry("Gamma", C, new Vec3(0, 0, 200), true, 1.5, new StationList.Shares(0.5, 0.25))));

    @Test
    void theNearestStationWithinRangeIsFound() {
        assertEquals("Alpha", LIST.nearest(new Vec3(3, 0, 0), 8).orElseThrow().name());
        assertEquals("Beta", LIST.nearest(new Vec3(45, 0, 0), 8).orElseThrow().name());
        assertTrue(LIST.nearest(new Vec3(25, 0, 0), 8).isEmpty(), "nothing within 8 blocks of the middle");
    }

    @Test
    void markersSkipTheStationYouAreAtAndComeNearestFirst() {
        List<StationList.Entry> marked = LIST.farthestFirstNearest(new Vec3(2, 0, 0), 24, 3);
        assertEquals(List.of("Beta", "Gamma"), marked.stream().map(StationList.Entry::name).toList());
        assertEquals(1, LIST.farthestFirstNearest(new Vec3(2, 0, 0), 24, 1).size(), "the count caps the markers");
    }

    @Test
    void theFastestStationWithinRangeSetsTheReplicatorSpeed() {
        assertEquals(2.0, LIST.fastest(new Vec3(3, 0, 0), 8));
        assertEquals(1.5, LIST.fastest(new Vec3(45, 0, 0), 8));
        assertEquals(2.0, LIST.fastest(new Vec3(25, 0, 0), 30), "both in range: the faster wins");
        assertEquals(1.0, LIST.fastest(new Vec3(25, 0, 0), 8), "no bonus with no station in range");
    }

    @Test
    void theLargestShareWithinRangeSetsAPerkAndNoStationGivesNone() {
        assertEquals(1.0, LIST.droneChargeShare(new Vec3(3, 0, 0), 8), "a Core gives all its drone charging");
        assertEquals(0.5, LIST.droneChargeShare(new Vec3(45, 0, 0), 8), "an Anchor gives half");
        assertEquals(0.25, LIST.seatShare(new Vec3(45, 0, 0), 8), "and a quarter of the seat perks");
        assertEquals(1.0, LIST.seatShare(new Vec3(25, 0, 0), 30), "both in range: the larger wins");
        assertEquals(0.0, LIST.droneChargeShare(new Vec3(25, 0, 0), 8), "none with no station in range");
        assertEquals(0.0, LIST.seatShare(new Vec3(25, 0, 0), 8), "none with no station in range");
    }

    @Test
    void sharesAreKeptBetweenNoneAndAll() {
        assertEquals(new StationList.Shares(1.0, 0.0), new StationList.Shares(3.0, -1.0));
        assertEquals(0.0, new StationList.Shares(Double.NaN, 0.5).droneCharge(), "not a number is none");
    }

    @Test
    void aListSavedBeforeSharesReadsAsACoresAndSharesRoundTrip() {
        JsonObject old = new JsonObject();
        old.addProperty("name", "Old");
        old.add("id", UUIDUtil.CODEC.encodeStart(JsonOps.INSTANCE, A).getOrThrow());
        old.add("position", Vec3.CODEC.encodeStart(JsonOps.INSTANCE, Vec3.ZERO).getOrThrow());
        assertEquals(StationList.Shares.FULL, StationList.Entry.CODEC.parse(JsonOps.INSTANCE, old).getOrThrow().shares());
        StationList.Entry anchor = LIST.stations().get(1);
        assertEquals(anchor, StationList.Entry.CODEC.parse(JsonOps.INSTANCE, StationList.Entry.CODEC.encodeStart(JsonOps.INSTANCE, anchor).getOrThrow()).getOrThrow());
    }

    @Test
    void theListRoundTripsThroughItsStreamCodec() {
        ByteBuf buf = Unpooled.buffer();
        StationList.STREAM_CODEC.encode(buf, LIST);
        assertEquals(LIST, StationList.STREAM_CODEC.decode(buf));
    }

    @Test
    void aStationThatCannotBeReadCostsOnlyItselfAndTheSaveLooksAsBefore() {
        Codec<StationList> before = StationList.Entry.CODEC.listOf().xmap(StationList::new, StationList::stations);
        JsonArray saved = before.encodeStart(JsonOps.INSTANCE, LIST).getOrThrow().getAsJsonArray();
        assertEquals(saved, StationList.CODEC.encodeStart(JsonOps.INSTANCE, LIST).getOrThrow(), "saved as the plain list always was");
        saved.get(1).getAsJsonObject().remove("id");
        StationList read = StationList.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();
        assertEquals(List.of("Alpha", "Gamma"), read.stations().stream().map(StationList.Entry::name).toList(), "the stations around it stay listed");
    }
}
