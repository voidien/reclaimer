package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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

    @Test
    void theDeathScreenHidesTheMarksAndTheBootLinesAndNothingElse() {
        for (ResourceLocation mark : HiddenLayers.MARKS) {
            assertTrue(HiddenLayers.hiddenOnTheDeathScreen(mark, true), mark + " shows through the death screen");
            assertFalse(HiddenLayers.hiddenOnTheDeathScreen(mark, false), mark + " is hidden with no death screen");
        }
        assertEquals(BootLayer.ID, HiddenLayers.BOOT, "the boot lines' layer id moved");
        assertTrue(HiddenLayers.hiddenOnTheDeathScreen(BootLayer.ID, true), "SYSTEMS ONLINE shows through the death screen");
        assertFalse(HiddenLayers.hiddenOnTheDeathScreen(BootLayer.ID, false), "the boot lines are hidden with no death screen");
        for (String other : List.of("void_reclaimer:dust_meter", "void_reclaimer:top_centre", "void_reclaimer:pilot", "minecraft:chat")) {
            assertFalse(HiddenLayers.hiddenOnTheDeathScreen(ResourceLocation.parse(other), true), other + " is not a mark");
        }
    }

    private static final Pattern OVER_BOSS_BARS = Pattern.compile("registerAbove\\(VanillaGuiLayers\\.BOSS_OVERLAY, ([^,]+), .*?(\\w+)::render\\)");
    private static final Pattern OUR_ID = Pattern.compile("VoidReclaimer\\.id\\(\"(\\w+)\"\\)");

    /**
     * Every layer over the boss bars that marks a place on the screen, by ScreenProjection or drawn by the marker layers' base (MarkLayer),
     * is a mark the death screen hides.
     */
    @Test
    void everyMarkerLayerIsAMark() throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("CLAUDE.md"))) {
            root = root.getParent();
        }
        Path hud = root.resolve("src/main/java/com/voidreclaimer/client/hud");
        String marks = Files.readString(hud.resolve("HiddenLayers.java"));
        List<String> found = new ArrayList<>();
        for (String line : Files.readAllLines(root.resolve("src/main/java/com/voidreclaimer/VoidReclaimerClient.java"))) {
            Matcher layer = OVER_BOSS_BARS.matcher(line);
            if (!layer.find() || !marksPlaces(Files.readString(hud.resolve(layer.group(2) + ".java")))) {
                continue;
            }
            Matcher id = OUR_ID.matcher(layer.group(1));
            boolean listed = id.matches() ? HiddenLayers.MARKS.contains(ResourceLocation.fromNamespaceAndPath("void_reclaimer", id.group(1)))
                    : marks.contains(layer.group(1).replace("com.voidreclaimer.client.hud.", ""));
            assertTrue(listed, layer.group(2) + " marks places but is not in HiddenLayers.MARKS");
            found.add(layer.group(2));
        }
        assertEquals(HiddenLayers.MARKS.size(), found.size(), "the marker layers found: " + found);
    }

    /** Whether a layer's source marks places: it projects them itself, or a MarkLayer (which projects them) draws its marks. */
    static boolean marksPlaces(String source) {
        return source.contains("ScreenProjection.project") || source.contains("new MarkLayer(");
    }

    @Test
    void aLayerDrawnByTheBaseMarksPlaces() throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("CLAUDE.md"))) {
            root = root.getParent();
        }
        assertTrue(Files.readString(root.resolve("src/main/java/com/voidreclaimer/client/hud/MarkLayer.java")).contains("ScreenProjection.project"),
                "the base projects its marks");
        assertTrue(marksPlaces("private static final MarkLayer LAYER = new MarkLayer(new StationMarkerLayer());"));
        assertFalse(marksPlaces("TopCentreLayer.render(graphics);"));
    }
}
