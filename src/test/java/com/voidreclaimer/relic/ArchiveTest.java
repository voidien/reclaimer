package com.voidreclaimer.relic;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mojang.serialization.JsonOps;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class ArchiveTest {
    private static final ResourceLocation SHIP = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ship");
    private static final ResourceLocation GONE = ResourceLocation.fromNamespaceAndPath("gone_mod", "a_kind");

    @Test
    void itCountsEachKind() {
        Archive archive = Archive.EMPTY.with(SHIP).with(SHIP).with(GONE);
        assertEquals(2, archive.count(SHIP));
        assertEquals(1, archive.count(GONE));
        assertEquals(3, archive.total());
        assertEquals(0, Archive.EMPTY.count(SHIP));
    }

    @Test
    void aGapInAPacksOrderCostsNothing() {
        assertEquals(5, Archive.EMPTY.with(SHIP).at(SHIP, 5).count(SHIP));
        assertEquals(5, Archive.EMPTY.at(SHIP, 5).at(SHIP, 2).count(SHIP), "it never goes back");
    }

    @Test
    void itSurvivesASaveWithAKindNoPackKnows() {
        Archive archive = Archive.EMPTY.with(SHIP).with(GONE);
        assertEquals(archive, Archive.CODEC.parse(JsonOps.INSTANCE, Archive.CODEC.encodeStart(JsonOps.INSTANCE, archive).getOrThrow()).getOrThrow());
    }
}
