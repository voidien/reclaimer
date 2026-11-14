package com.voidreclaimer.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;

import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** {@link FabricatorPatternsPayload}: what a Fabricator's screen is sent of its saved patterns survives the wire, and is never more than it said. */
class FabricatorPatternsPayloadTest {
    private static final BlockPos AT = new BlockPos(-3, 70, 12);

    private static FabricatorPatternsPayload roundTrip(FabricatorPatternsPayload payload) {
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        FabricatorPatternsPayload.STREAM_CODEC.encode(buf, payload);
        FabricatorPatternsPayload back = FabricatorPatternsPayload.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes(), "bytes left over");
        return back;
    }

    @Test
    void thePatternsInOrderAndTheUnreadCountSurviveTheWire() {
        var payload = new FabricatorPatternsPayload(AT, List.of(ResourceLocation.withDefaultNamespace("stick"),
                ResourceLocation.fromNamespaceAndPath("void_reclaimer", "fabricator/plate"), ResourceLocation.withDefaultNamespace("bowl")), 5);
        assertEquals(payload, roundTrip(payload));
    }

    @Test
    void noPatternsAndNoneUnreadSurviveToo() {
        var payload = new FabricatorPatternsPayload(AT, List.of(), 0);
        assertEquals(payload, roundTrip(payload));
    }

    @Test
    void asManyAsTheMostASaveHoldsSurvive() {
        List<ResourceLocation> many = new ArrayList<>();
        for (int i = 0; i < 512; i++) {
            many.add(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "recipe/number_" + i));
        }
        var payload = new FabricatorPatternsPayload(AT, many, 3);
        assertEquals(payload, roundTrip(payload));
    }

    @Test
    void anUnreadCountBelowNoneIsNone() {
        assertEquals(0, new FabricatorPatternsPayload(AT, List.of(), -4).unread());
        assertEquals(0, roundTrip(new FabricatorPatternsPayload(AT, List.of(), -4)).unread());
    }

    @Test
    void theListIsACopyThatLaterChangesToTheSourceDoNotReach() {
        List<ResourceLocation> source = new ArrayList<>(List.of(ResourceLocation.withDefaultNamespace("stick")));
        var payload = new FabricatorPatternsPayload(AT, source, 0);
        source.add(ResourceLocation.withDefaultNamespace("bowl"));
        assertEquals(List.of(ResourceLocation.withDefaultNamespace("stick")), payload.recipes());
        assertNotSame(source, payload.recipes());
    }
}
