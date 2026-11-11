package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Hiding HUD layers by id (docs/design/ui.md, "Hiding a layer"). */
class HiddenLayersTest {
    @Test
    void layersAreNamedByIdAndABareNameIsOurs() {
        assertEquals(Set.of(ResourceLocation.parse("void_reclaimer:dust_meter"), ResourceLocation.parse("minecraft:experience_bar"),
                        ResourceLocation.parse("void_reclaimer:top_centre")),
                HiddenLayers.parse(List.of("void_reclaimer:dust_meter", "minecraft:experience_bar", " top_centre ")));
    }

    @Test
    void aHiddenStackLeavesNoRoomTaken() {
        RightOfHotbarLayer.clear(240);
        assertEquals(240, RightOfHotbarLayer.top(), "the chat makes no room over a hidden stack right of the hotbar");
        TopCentreLayer.start(320);
        assertEquals(0, TopCentreLayer.bottom(), "with no boss bars a hidden top centre ends at the top");
        assertEquals(320, TopCentreLayer.left(), "and starts at the screen's right");
    }

    @Test
    void whatIsNoIdIsLeftOut() {
        assertEquals(Set.of(), HiddenLayers.parse(List.of("Not An Id!", "", "minecraft:Bad Path")));
    }

    @Test
    void theGogglesReadoutGivesWayOnlyWhileAtTheHelm() {
        ResourceLocation goggles = ResourceLocation.parse("create:goggle_info");
        org.junit.jupiter.api.Assertions.assertTrue(HiddenLayers.hiddenAtTheHelm(goggles, true, false), "a pilot's rows are under the goggles' panel");
        org.junit.jupiter.api.Assertions.assertFalse(HiddenLayers.hiddenAtTheHelm(goggles, false, false), "on foot the goggles read blocks as ever");
        org.junit.jupiter.api.Assertions.assertFalse(HiddenLayers.hiddenAtTheHelm(goggles, true, true), "the option brings the readout back at the Helm");
        org.junit.jupiter.api.Assertions.assertFalse(HiddenLayers.hiddenAtTheHelm(ResourceLocation.parse("void_reclaimer:pilot"), true, false), "the pilot's own rows stay");
        org.junit.jupiter.api.Assertions.assertFalse(HiddenLayers.hiddenAtTheHelm(ResourceLocation.parse("create:toolbox"), true, false), "Create's other layers stay");
    }
}
