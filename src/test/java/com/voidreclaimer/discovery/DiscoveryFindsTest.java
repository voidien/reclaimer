package com.voidreclaimer.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** A player's found kinds of discovery, as saved. */
class DiscoveryFindsTest {
    private static final ResourceLocation COMET = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "comet");
    private static final ResourceLocation GONE = ResourceLocation.fromNamespaceAndPath("gone_mod", "geyser");

    @Test
    void eachKindIsKeptOnceInTheOrderFound() {
        DiscoveryFinds finds = DiscoveryFinds.NONE.with(GONE).with(COMET);
        assertSame(finds, finds.with(COMET));
        assertEquals(List.of(GONE, COMET), finds.types());
        assertTrue(finds.has(COMET));
        assertFalse(DiscoveryFinds.NONE.has(COMET));
    }

    /** An id no mod registers any more is kept as saved; a bare one is ours. */
    @Test
    void theSaveKeepsUnknownIdsAndReadsBareOnesAsOurs() {
        DiscoveryFinds read = DiscoveryFinds.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("[\"comet\", \"gone_mod:geyser\"]")).getOrThrow();
        assertEquals(List.of(COMET, GONE), read.types());
        assertEquals(read, DiscoveryFinds.CODEC.parse(JsonOps.INSTANCE, DiscoveryFinds.CODEC.encodeStart(JsonOps.INSTANCE, read).getOrThrow()).getOrThrow());
    }

    /** One id that cannot be read costs that id alone, not the whole list. */
    @Test
    void aBadIdCostsOnlyItself() {
        DiscoveryFinds read = DiscoveryFinds.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("[\"comet\", \"Not An Id!\", \"gone_mod:geyser\"]")).getOrThrow();
        assertEquals(List.of(COMET, GONE), read.types());
    }

    @Test
    void foundWithinItsRangeOfWhereTheRunIsNow() {
        Vec3 where = new Vec3(100, 64, -40);
        assertTrue(DiscoveryFinds.near(where, where));
        assertTrue(DiscoveryFinds.near(where.add(DiscoveryFinds.RANGE, 0, 0), where));
        assertFalse(DiscoveryFinds.near(where.add(DiscoveryFinds.RANGE + 0.5, 0, 0), where));
        assertFalse(DiscoveryFinds.near(where.add(0, 200, 200), where));
    }
}
