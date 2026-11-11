package com.voidreclaimer.terraform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class SpireClaimsTest {
    private static final BlockPos A = new BlockPos(20, 200, 300);
    private static final BlockPos B = new BlockPos(200, 64, 480);

    @Test
    void aSectorHasOneHolder() {
        SpireClaims claims = SpireClaims.EMPTY.with(14, A).with(3, B);
        assertEquals(Optional.of(A), claims.holder(14));
        assertEquals(Optional.of(B), claims.holder(3));
        assertTrue(claims.holder(4).isEmpty());
        assertEquals(Optional.of(B), claims.with(14, B).holder(14), "a new holder takes the old one's place");
        assertEquals(2, claims.with(14, B).claims().size());
    }

    @Test
    void lettingGoIsBySectorOrByHolder() {
        SpireClaims claims = SpireClaims.EMPTY.with(14, A).with(3, B).with(5, A);
        assertEquals(SpireClaims.EMPTY.with(3, B).with(5, A), claims.without(14));
        assertEquals(SpireClaims.EMPTY.with(3, B), claims.withoutHolder(A));
        assertEquals(claims, claims.withoutHolder(BlockPos.ZERO));
    }

    @Test
    void itComesBackFromASaveAsItWent() {
        SpireClaims claims = SpireClaims.EMPTY.with(14, A).with(3, B);
        var saved = SpireClaims.CODEC.encodeStart(JsonOps.INSTANCE, claims).getOrThrow();
        assertEquals(claims, SpireClaims.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
    }

    @Test
    void aRowThatCannotBeReadCostsThatRowAlone() {
        var saved = JsonParser.parseString("{\"claims\":[{\"sector\":14,\"pos\":[20,200,300]},{\"sector\":\"north\"},{\"sector\":3,\"pos\":[200,64,480]}],\"later\":1}");
        assertEquals(SpireClaims.EMPTY.with(14, A).with(3, B), SpireClaims.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
        assertEquals(SpireClaims.EMPTY, SpireClaims.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow());
    }
}
