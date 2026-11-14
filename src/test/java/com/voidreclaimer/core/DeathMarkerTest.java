package com.voidreclaimer.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The death marker's saved form: a marker from before the black hole's reads as an ordinary one, and what took a body is kept as saved. */
class DeathMarkerTest {
    private static final GlobalPos AT = GlobalPos.of(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("void_reclaimer:deep_space")),
            new BlockPos(1, 2, 3));
    private static final String POS = "{\"dimension\": \"void_reclaimer:deep_space\", \"pos\": [1, 2, 3]}";

    private static DeathMarker read(String json) {
        return DeathMarker.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    private static JsonObject write(DeathMarker marker) {
        return DeathMarker.CODEC.encodeStart(JsonOps.INSTANCE, marker).getOrThrow().getAsJsonObject();
    }

    @Test
    void aMarkerFromBeforeReadsAsAnOrdinaryOne() {
        UUID wreck = UUID.randomUUID();
        // A wreck's id is saved as four ints, as UUIDUtil.CODEC writes it.
        String saved = UUIDUtil.CODEC.encodeStart(JsonOps.INSTANCE, wreck).getOrThrow().toString();
        DeathMarker marker = read("{\"pos\": " + POS + ", \"wreck\": " + saved + "}");
        assertEquals(new DeathMarker(Optional.of(AT), Optional.of(wreck)), marker);
        assertTrue(marker.cause().isEmpty());
        assertEquals(DeathMarker.ARRIVE_DISTANCE, marker.arrive());
    }

    @Test
    void anOrdinaryMarkerIsWrittenAsBefore() {
        JsonObject json = write(new DeathMarker(Optional.of(AT), Optional.empty()));
        assertFalse(json.has("cause"), json.toString());
        assertFalse(json.has("arrive"), json.toString());
    }

    @Test
    void aBlackHolesMarkerKeepsItsCauseAndReach() {
        DeathMarker marker = new DeathMarker(Optional.of(AT), Optional.empty(), Optional.of(ResourceLocation.parse("void_reclaimer:black_hole")), 480.0);
        assertEquals(marker, DeathMarker.CODEC.parse(JsonOps.INSTANCE, write(marker)).getOrThrow());
    }

    @Test
    void aCauseFromAGoneModIsKeptAndABareOneIsOurs() {
        assertEquals(Optional.of(ResourceLocation.parse("gone_mod:acid")), read("{\"pos\": " + POS + ", \"cause\": \"gone_mod:acid\"}").cause());
        assertEquals(Optional.of(ResourceLocation.parse("void_reclaimer:black_hole")), read("{\"pos\": " + POS + ", \"cause\": \"black_hole\"}").cause());
    }

    @Test
    void aBadFieldReadsAsItsDefaultAndKeepsTheRest() {
        DeathMarker far = read("{\"pos\": " + POS + ", \"cause\": \"black_hole\", \"arrive\": 1e9}");
        assertEquals(DeathMarker.ARRIVE_DISTANCE, far.arrive());
        assertEquals(Optional.of(AT), far.pos());
        DeathMarker badCause = read("{\"pos\": " + POS + ", \"cause\": \"Not An Id!\", \"arrive\": 160}");
        assertTrue(badCause.cause().isEmpty());
        assertEquals(160.0, badCause.arrive());
        assertEquals(Optional.of(AT), badCause.pos());
    }

    @Test
    void aDistanceOutOfRangeIsTheOrdinaryOneAndCanBeSaved() {
        for (double bad : new double[] {Double.NaN, -1.0, DeathMarker.MOST_ARRIVE + 1.0, Double.POSITIVE_INFINITY}) {
            DeathMarker marker = new DeathMarker(Optional.of(AT), Optional.empty(), Optional.empty(), bad);
            assertEquals(DeathMarker.ARRIVE_DISTANCE, marker.arrive(), "for " + bad);
            assertEquals(marker, DeathMarker.CODEC.parse(JsonOps.INSTANCE, write(marker)).getOrThrow());
        }
        assertEquals(DeathMarker.MOST_ARRIVE, new DeathMarker(Optional.of(AT), Optional.empty(), Optional.empty(), DeathMarker.MOST_ARRIVE).arrive());
    }

    @Test
    void aBodyArrivesWithinTheMarkersDistance() {
        Vec3 marked = new Vec3(100, 0, 0);
        assertTrue(DeathMarker.arrived(new Vec3(100, 0, 8), marked, DeathMarker.ARRIVE_DISTANCE));
        assertFalse(DeathMarker.arrived(new Vec3(100, 0, 8.01), marked, DeathMarker.ARRIVE_DISTANCE));
        assertTrue(DeathMarker.arrived(new Vec3(-379, 0, 0), marked, 480.0));
        assertFalse(DeathMarker.arrived(new Vec3(-381, 0, 0), marked, 480.0));
    }

    @Test
    void theNetworkFormCarriesBothNewFields() {
        DeathMarker marker = new DeathMarker(Optional.of(AT), Optional.empty(), Optional.of(ResourceLocation.parse("void_reclaimer:black_hole")), 1280.0);
        io.netty.buffer.ByteBuf buf = io.netty.buffer.Unpooled.buffer();
        DeathMarker.STREAM_CODEC.encode(buf, marker);
        assertEquals(marker, DeathMarker.STREAM_CODEC.decode(buf));
    }
}
