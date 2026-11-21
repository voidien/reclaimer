package com.voidreclaimer.command;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.VoidReclaimer;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** A debug command's bare id is ours when only ours is known (first-hour pass, 2026-11-21: "No design minecraft:skiff"). */
class BareIdsTest {
    private static final ResourceLocation SKIFF = VoidReclaimer.id("skiff");
    private static final ResourceLocation STONE = ResourceLocation.withDefaultNamespace("stone");

    @Test
    void aBareNameOnlyOursKnowsIsOurs() {
        assertEquals(SKIFF, BareIds.ours(ResourceLocation.withDefaultNamespace("skiff"), Set.of(SKIFF)::contains));
    }

    @Test
    void anIdAlreadyKnownStaysAsTyped() {
        assertEquals(SKIFF, BareIds.ours(SKIFF, Set.of(SKIFF)::contains));
        assertEquals(STONE, BareIds.ours(STONE, Set.of(STONE, VoidReclaimer.id("stone"))::contains), "vanilla's own wins over ours");
    }

    @Test
    void anUnknownNameOrAnotherModsIdStaysAsTyped() {
        ResourceLocation typo = ResourceLocation.withDefaultNamespace("skif");
        assertEquals(typo, BareIds.ours(typo, Set.of(SKIFF)::contains), "the failure names what was typed");
        ResourceLocation packs = ResourceLocation.fromNamespaceAndPath("a_pack", "skiff");
        assertEquals(packs, BareIds.ours(packs, Set.of(SKIFF)::contains), "another mod's id is never turned into ours");
    }
}
