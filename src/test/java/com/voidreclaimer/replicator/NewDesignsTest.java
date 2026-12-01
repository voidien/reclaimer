package com.voidreclaimer.replicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.VoidReclaimer;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class NewDesignsTest {
    private static final ResourceLocation A = VoidReclaimer.id("a");
    private static final ResourceLocation B = VoidReclaimer.id("b");

    @Test
    void aBareIdIsOursAndAnUnknownOneIsKept() {
        NewDesigns read = NewDesigns.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"recipes\": [\"a\", \"other_mod:gone\"]}")).getOrThrow();
        assertEquals(Set.of(A, ResourceLocation.fromNamespaceAndPath("other_mod", "gone")), read.recipes());
    }

    @Test
    void anOldSaveHasNoNewDesigns() {
        assertEquals(NewDesigns.EMPTY, NewDesigns.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow());
    }

    @Test
    void itSurvivesASave() {
        NewDesigns data = NewDesigns.EMPTY.with(List.of(B, A));
        assertEquals(data, NewDesigns.CODEC.parse(JsonOps.INSTANCE, NewDesigns.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow()).getOrThrow());
    }

    @Test
    void withAndWithoutChangeOnlyWhatTheyName() {
        NewDesigns data = NewDesigns.EMPTY.with(List.of(A, B));
        assertTrue(data.has(A) && data.has(B));
        assertEquals(Set.of(B), data.without(List.of(A, VoidReclaimer.id("c"))).recipes());
        assertSame(data, data.without(List.of(VoidReclaimer.id("c"))), "removing nothing keeps the same data, so nothing is synced");
        assertSame(data, data.with(List.of(A)));
    }

    @Test
    void anIdThatCannotBeReadCostsOnlyItselfAndTheSaveLooksAsBefore() {
        NewDesigns read = NewDesigns.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"recipes\": [\"a\", \"Not An Id!\", \"b\"]}")).getOrThrow();
        assertEquals(List.of(A, B), List.copyOf(read.recipes()), "the good ids stay, in order");
        assertEquals("{\"recipes\":[\"void_reclaimer:a\",\"void_reclaimer:b\"]}", NewDesigns.CODEC.encodeStart(JsonOps.INSTANCE, read).getOrThrow().toString(),
                "saved as the plain list always was");
    }
}
