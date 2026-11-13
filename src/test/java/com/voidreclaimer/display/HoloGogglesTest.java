package com.voidreclaimer.display;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class HoloGogglesTest {
    private static List<String> keys(HoloDisplay display) {
        return keys(display, null);
    }

    private static List<String> keys(HoloDisplay display, Vec3i pin) {
        List<Component> lines = new ArrayList<>();
        HoloGoggles.lines(display, pin, lines);
        return lines.stream().map(line -> ((TranslatableContents) line.getContents()).getKey().replace("goggles.void_reclaimer.holo.", "")).toList();
    }

    @Test
    void anEmptyProjectorSaysSoAndHowToMoveOn() {
        assertEquals(List.of("empty", "next"), keys(HoloDisplay.EMPTY));
        assertEquals(List.of("text", "next"), keys(HoloDisplay.EMPTY.withTexts(List.of("HELLO", "WORLD"))));
        assertEquals(List.of("text_one", "next"), keys(HoloDisplay.EMPTY.withTexts(List.of("HELLO"))));
    }

    @Test
    void eachModeSaysWhatItShows() {
        assertEquals("readout", keys(HoloDisplay.EMPTY.withSource(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "clock"))).get(0));
        assertEquals("body", keys(HoloDisplay.EMPTY.withBody()).get(0));
        assertEquals("ship", keys(HoloDisplay.EMPTY.withShip()).get(0));
        assertEquals("map", keys(HoloDisplay.EMPTY.withMap()).get(0));
        assertEquals("network", keys(HoloDisplay.EMPTY.withNetworkMap()).get(0));
        assertEquals("model", keys(HoloDisplay.EMPTY.withModel(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "drone"))).get(0));
    }

    @Test
    void aReadoutIsNamedFromTheLangFileOrItsId() {
        List<Component> lines = new ArrayList<>();
        HoloGoggles.lines(HoloDisplay.EMPTY.withSource(ResourceLocation.fromNamespaceAndPath("addon", "gauge")), null, lines);
        Component name = (Component) ((TranslatableContents) lines.get(0).getContents()).getArgs()[0];
        TranslatableContents named = (TranslatableContents) name.getContents();
        assertEquals("holo_readout.addon.gauge", named.getKey());
        assertEquals("addon:gauge", named.getFallback());
    }

    @Test
    void anAddonsModeIsNamedByItsId() {
        HoloDisplay radar = HoloDisplay.EMPTY.withMode(ResourceLocation.fromNamespaceAndPath("addon", "radar"), "");
        assertEquals(List.of("mode", "next"), keys(radar));
    }

    @Test
    void aPinnedReadoutSaysWhichBlockItReads() {
        HoloDisplay clock = HoloDisplay.EMPTY.withSource(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "clock"));
        assertEquals(List.of("readout", "pinned", "next"), keys(clock, new Vec3i(2, 0, -1)));
        assertEquals(List.of("readout", "next"), keys(clock, null));
        // A pin kept while the projector shows something else says nothing there.
        assertEquals(List.of("body", "next"), keys(HoloDisplay.EMPTY.withBody(), new Vec3i(2, 0, -1)));
    }
}
