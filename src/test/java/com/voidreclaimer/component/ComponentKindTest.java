package com.voidreclaimer.component;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.component.ComponentKind;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** A component kind's file, the tag that says what counts as one, and the shipped kinds. */
class ComponentKindTest {
    private static DataResult<ComponentKind> read(String json) {
        return ComponentKind.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
    }

    @Test
    void aBareKindNamesOnlyItsItem() {
        ComponentKind kind = read("{\"item\": \"plate\"}").getOrThrow();
        assertEquals(new ComponentKind(VoidReclaimer.id("plate"), 1, Optional.empty(), ComponentKind.DEFAULT_ORDER), kind);
        assertEquals(ResourceLocation.fromNamespaceAndPath("other", "thing"), read("{\"item\": \"other:thing\"}").getOrThrow().item());
    }

    @Test
    void aKindNeedsAnItemAndATierFromOne() {
        assertTrue(read("{}").error().isPresent());
        assertTrue(read("{\"item\": \"plate\", \"tier\": 0}").error().isPresent());
        assertTrue(read("{\"item\": \"plate\", \"tier\": " + (ComponentKind.MAX_TIER + 1) + "}").error().isPresent());
        assertEquals(3, read("{\"item\": \"plate\", \"tier\": 3}").getOrThrow().tier());
    }

    @Test
    void aKindIsWrittenAndReadBack() {
        ComponentKind kind = new ComponentKind(ResourceLocation.fromNamespaceAndPath("pack", "cell"), 2, 7);
        var json = ComponentKind.CODEC.encodeStart(JsonOps.INSTANCE, kind).getOrThrow();
        assertEquals(kind, ComponentKind.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
    }

    @Test
    void whatCountsIsTheTagNamedFromTheKind() {
        assertEquals(VoidReclaimer.id("components/plate"), ComponentKinds.tag(ComponentKinds.PLATE).location());
        assertEquals(ResourceLocation.fromNamespaceAndPath("pack", "components/cell"),
                ComponentKinds.tag(ResourceLocation.fromNamespaceAndPath("pack", "cell")).location());
    }

    @Test
    void theShippedKindsRiseByTierAndAreInOrder() {
        List<ComponentKinds.Entry> entries = ComponentKinds.BUILTIN.entrySet().stream()
                .map(e -> new ComponentKinds.Entry(e.getKey(), e.getValue())).sorted(ComponentKinds.ORDER).toList();
        assertEquals(List.of(ComponentKinds.PLATE, ComponentKinds.MOTOR, ComponentKinds.CIRCUIT, ComponentKinds.POWER_CELL, ComponentKinds.SUPERCONDUCTOR),
                entries.stream().map(ComponentKinds.Entry::id).toList());
        assertEquals(List.of(1, 1, 1, 2, 3), entries.stream().map(entry -> entry.kind().tier()).toList(), "plates, motors and circuits are tier 1, a power cell 2, a superconductor 3");
        entries.forEach(entry -> assertEquals(entry.id(), entry.kind().item(), "a shipped kind's item has the kind's own name"));
    }

    @Test
    void kindsOfTheSameOrderSortByName() {
        ComponentKind a = new ComponentKind(VoidReclaimer.id("a"), 1, 5);
        ComponentKind b = new ComponentKind(VoidReclaimer.id("b"), 1, 5);
        List<ResourceLocation> sorted = java.util.stream.Stream.of(new ComponentKinds.Entry(VoidReclaimer.id("b"), b), new ComponentKinds.Entry(VoidReclaimer.id("a"), a))
                .sorted(ComponentKinds.ORDER).map(ComponentKinds.Entry::id).toList();
        assertEquals(List.of(VoidReclaimer.id("a"), VoidReclaimer.id("b")), sorted);
    }
}
