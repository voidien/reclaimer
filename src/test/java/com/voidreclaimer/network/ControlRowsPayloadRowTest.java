package com.voidreclaimer.network;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.control.GridRow;
import com.voidreclaimer.link.FarScreenRow;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** {@link ControlRowsPayload.Row#of}'s defaults and its {@code with} methods give what the record's full constructor gives. */
class ControlRowsPayloadRowTest {
    private static final GlobalPos PLACE = GlobalPos.of(ResourceKey.create(Registries.DIMENSION, VoidReclaimer.id("deep_space")), new BlockPos(3, 80, -7));
    private static final Optional<ResourceLocation> BLOCK = Optional.of(VoidReclaimer.id("gravity_generator"));

    @Test
    void ofIsABlockRowWithNoNameLinesIdOrSettings() {
        ControlRowsPayload.Row full = new ControlRowsPayload.Row(PLACE, BLOCK, GridRow.BLOCK, 12.5, FarScreenRow.READY, 0.75f, Optional.empty(),
                List.of(), Optional.empty(), List.of());
        assertEquals(full, ControlRowsPayload.Row.of(PLACE, BLOCK, 12.5, FarScreenRow.READY, 0.75f), "Row.of's defaults differ from the full constructor's");
        assertEquals(full, ControlRowsPayload.Row.of(new FarScreenRow(PLACE, BLOCK, 12.5, FarScreenRow.READY, 0.75f)),
                "Row.of a far list row differs from the full constructor's");
    }

    @Test
    void eachWithSetsOnlyItsOwnField() {
        ResourceLocation kind = ResourceLocation.fromNamespaceAndPath("an_addon", "pipe");
        Optional<UUID> id = Optional.of(new UUID(4, 2));
        List<ControlRowsPayload.Setting> settings = List.of(new ControlRowsPayload.Setting(VoidReclaimer.id("gravity_generator/on"),
                new ControlRowsPayload.Kind.Toggle(true), Component.literal("On"), true));
        ControlRowsPayload.Row base = ControlRowsPayload.Row.of(PLACE, Optional.empty(), -1, FarScreenRow.NOT_LOADED, 0f);
        assertEquals(row(kind, Optional.empty(), List.of(), Optional.empty(), List.of()), base.withKind(kind), "withKind set more than the kind");
        assertEquals(row(GridRow.BLOCK, Optional.of("Deck Gravity"), List.of(), Optional.empty(), List.of()), base.withName("Deck Gravity"),
                "withName set more than the name");
        assertEquals(row(GridRow.BLOCK, Optional.empty(), List.of("Pull: 0.80 g"), Optional.empty(), List.of()), base.withLines(List.of("Pull: 0.80 g")),
                "withLines set more than the lines");
        assertEquals(row(GridRow.BLOCK, Optional.empty(), List.of(), id, List.of()), base.withId(id), "withId set more than the id");
        assertEquals(row(GridRow.BLOCK, Optional.empty(), List.of(), Optional.empty(), settings), base.withSettings(settings),
                "withSettings set more than the settings");
        assertEquals(row(kind, Optional.of("Deck Gravity"), List.of("Pull: 0.80 g"), id, settings), base.withSettings(settings).withId(id)
                .withLines(List.of("Pull: 0.80 g")).withName("Deck Gravity").withKind(kind), "a with dropped a field another had set");
    }

    private static ControlRowsPayload.Row row(ResourceLocation kind, Optional<String> name, List<String> lines, Optional<UUID> id,
            List<ControlRowsPayload.Setting> settings) {
        return new ControlRowsPayload.Row(PLACE, Optional.empty(), kind, -1, FarScreenRow.NOT_LOADED, 0f, name, lines, id, settings);
    }
}
