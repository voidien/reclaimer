package com.voidreclaimer.relic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import java.util.List;

class RelicsClearedTest {
    @Test
    void aClearedRegionIsRemembered() {
        RelicsCleared cleared = RelicsCleared.NONE.with(3, -7);
        assertTrue(cleared.has(3, -7));
        assertFalse(cleared.has(-7, 3));
        assertFalse(RelicsCleared.NONE.has(3, -7));
    }

    @Test
    void clearingTwiceChangesNothing() {
        RelicsCleared cleared = RelicsCleared.NONE.with(3, -7);
        assertSame(cleared, cleared.with(3, -7));
    }

    @Test
    void itSurvivesASave() {
        RelicsCleared cleared = RelicsCleared.NONE.with(3, -7).with(-1, -1);
        var saved = RelicsCleared.CODEC.encodeStart(JsonOps.INSTANCE, cleared).getOrThrow();
        assertEquals(cleared, RelicsCleared.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
    }

    @Test
    void aRegionThatCannotBeReadCostsOnlyItselfAndTheSaveLooksAsBefore() {
        RelicsCleared read = RelicsCleared.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("[5, \"not a region\", 7]")).getOrThrow();
        assertEquals(List.of(5L, 7L), read.regions(), "the good regions stay dark");
        Codec<RelicsCleared> before = Codec.LONG.listOf().xmap(RelicsCleared::new, RelicsCleared::regions);
        RelicsCleared cleared = RelicsCleared.NONE.with(3, -7).with(-1, -1);
        assertEquals(before.encodeStart(JsonOps.INSTANCE, cleared).getOrThrow(), RelicsCleared.CODEC.encodeStart(JsonOps.INSTANCE, cleared).getOrThrow(),
                "saved as the plain list always was");
    }
}
