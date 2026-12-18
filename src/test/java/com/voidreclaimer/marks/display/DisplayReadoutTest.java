package com.voidreclaimer.marks.display;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.marks.ProgramPanel;
import com.voidreclaimer.marks.ar.ArGroup;
import com.voidreclaimer.marks.ar.ArLimits;
import com.voidreclaimer.marks.ar.ArShape;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * The lines of {@code /vrclient ar} and {@code /vrclient ar pick} ({@code ar-debug}): the world display by computer and layer against the
 * limits with its last change, the HUD's panels, and why the picker takes the object on the look or not.
 */
class DisplayReadoutTest {
    private static final ArLimits LIMITS = new ArLimits(256, 8_192, 64, 20, 512);

    private static ArGroup group(ArGroup.Frame frame, ArGroup.Anchor anchor, boolean shown, Map<String, ArShape> shapes) {
        return new ArGroup(frame, anchor, null, 10, 80.5, -20, 0, 0, 0, 1, shown, shapes);
    }

    @Test
    void nothingHeldSaysSo() {
        assertEquals(List.of("world: nothing held"), DisplayReadout.world(Map.of(), Map.of(), 100, LIMITS, true));
        assertEquals(List.of("hud: nothing held"), DisplayReadout.hud(List.of(), 16, 8));
    }

    @Test
    void theWorldIsReadByComputerAndLayerAgainstTheLimits() {
        Map<String, ArShape> shapes = new LinkedHashMap<>();
        shapes.put("dock", new ArShape(new ArShape.Box(0, 0, 0, 1, 1, 1), 0xFFFFFF, 1, false, true));
        shapes.put("ring", ArShape.of(new ArShape.Sphere(0, 0, 0, 2)));
        shapes.put("b2", ArShape.of(new ArShape.Box(1, 0, 0, 1, 1, 1)));
        Map<String, ArGroup> first = new LinkedHashMap<>();
        first.put("marks", group(ArGroup.Frame.WORLD, ArGroup.Anchor.BODY, true, shapes));
        first.put("hat", group(ArGroup.Frame.PLAYER, ArGroup.Anchor.HEAD, false, Map.of()));
        Map<Integer, Map<String, ArGroup>> computers = new LinkedHashMap<>();
        computers.put(7, first);
        computers.put(9, Map.of("v", group(ArGroup.Frame.VESSEL, ArGroup.Anchor.BODY, true, Map.of())));
        List<String> lines = DisplayReadout.world(computers, Map.of(7, 60L), 100, LIMITS, true);
        assertEquals("  v: vessel (its own) at 10 80.50 -20, shown, 0 objects, 0 interact", lines.get(lines.size() - 1));
        assertEquals(List.of("world: 2 computers, 3 layers, 3 objects",
                "#7: layers 2/64, objects 3/256, triangles 216/8192, changed 40 ticks ago (tick 60)",
                "  marks: world at 10 80.50 -20, shown, 3 objects (box 2, sphere 1), 1 interact",
                "  hat: head at 10 80.50 -20, hidden, 0 objects, 0 interact",
                "#9: layers 1/64, objects 0/256, triangles 0/8192, no change seen"), lines.subList(0, lines.size() - 1));
        assertEquals(List.of("world: 1 computer, 1 layer, 0 objects", "#9: layers 1/64, objects 0/256, triangles 0/8192, no change seen"),
                DisplayReadout.world(Map.of(9, computers.get(9)), Map.of(), 0, LIMITS, false));
    }

    @Test
    void theHudCountsLinesAndGaugesOverEveryPanel() {
        List<ProgramPanel> panels = List.of(
                new ProgramPanel(3, "Miner", List.of(new ProgramPanel.Line(0, "a", -1), new ProgramPanel.Line(1, "b", -1)),
                        List.of(new ProgramPanel.Gauge(0, "fuel", 0.5f, -1))),
                new ProgramPanel(4, "Computer #4", List.of(new ProgramPanel.Line(0, "c", -1)), List.of()));
        assertEquals(List.of("hud: 2 panels, lines 3/16, gauges 1/8", "#3 \"Miner\": 2 lines, 1 gauge", "#4 \"Computer #4\": 1 line, 0 gauges"),
                DisplayReadout.hud(panels, 16, 8));
    }

    @Test
    void thePickSaysWhyThePickerTakesItOrNot() {
        String picker = "picker: looks at #7 ui/button; last look sent none";
        assertEquals(List.of("pick: #7 ui/button (box) at 3.25 blocks, interact yes, through no", "  takes look and click events", picker),
                DisplayReadout.pick(new DisplayReadout.Probe(7, "ui", "button", "box", 3.25, true, false, false), 512,
                        DisplayReadout.name(7, "ui", "button"), null));
        assertEquals("  no events: it was put without interact = true",
                DisplayReadout.pick(new DisplayReadout.Probe(7, "ui", "label", "text", 3, false, false, true), 512, null, null).get(1));
        assertEquals("  no events: the block looked at is nearer, and it is not through = true",
                DisplayReadout.pick(new DisplayReadout.Probe(7, "ui", "button", "box", 3, true, false, true), 512, null, null).get(1));
        assertEquals(List.of("pick: no object on the look within 64 blocks", "picker: looks at nothing; last look sent #7 ui/button"),
                DisplayReadout.pick(null, 64, null, "#7 ui/button"));
    }
}
