package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.helper.RepairWork;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The {@code debug bay bill} readout: each wanted line against what is held, what is short, and the energy for every step. */
class BayBillTest {
    private static final ResourceLocation PLATING = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "hull_plating");
    private static final ResourceLocation STONE = ResourceLocation.fromNamespaceAndPath("minecraft", "stone");
    private static final ResourceLocation METALLIC = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "metallic");
    private static final ResourceLocation SILICATE = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "silicate");

    private static RepairWork.Bill bill(Map<ResourceLocation, Long> items, Map<ResourceLocation, Long> held, Map<ResourceLocation, Float> dust,
                                        Map<ResourceLocation, Float> dustHeld, int ghosts, int unloaded, int notFromItems, int cracks, int stages) {
        return new RepairWork.Bill(new TreeMap<>(items), new TreeMap<>(held), new TreeMap<>(dust), new TreeMap<>(dustHeld),
                ghosts, unloaded, notFromItems, cracks, stages);
    }

    @Test
    void namesEveryShortItemDustAndTheEnergy() {
        RepairWork.Bill bill = bill(Map.of(PLATING, 3L, STONE, 2L), Map.of(PLATING, 1L, STONE, 5L),
                Map.of(METALLIC, 0.45f, SILICATE, 0.15f), Map.of(METALLIC, 0.2f, SILICATE, 10f), 5, 1, 2, 1, 3);
        List<String> lines = BayBill.lines("Repair Bay at 1 2 3 holds 'Tug' (abcdef12)", bill, 200, 500);
        assertEquals(List.of(
                "Repair Bay at 1 2 3 holds 'Tug' (abcdef12): 5 ghosts to put back (1 not loaded), 1 worn block in 3 stages: 8 steps;"
                        + " 2 more ghosts Create can't place from items, never put back",
                "  Item minecraft:stone: 2 wanted, 5 held",
                "  Item void_reclaimer:hull_plating: 3 wanted, 1 held, 2 short",
                "  Dust void_reclaimer:metallic: 0.45 wanted, 0.20 held, 0.25 short",
                "  Dust void_reclaimer:silicate: 0.15 wanted, 10.00 held",
                "  Energy: 8 steps x 200 FE = 1600 FE, 500 stored, 1100 short (fed as it works)",
                "  Short of: void_reclaimer:hull_plating, void_reclaimer:metallic dust, Forge Energy"), lines);
    }

    @Test
    void saysWhenAllIsToHand() {
        RepairWork.Bill bill = bill(Map.of(PLATING, 1L), Map.of(PLATING, 1L), Map.of(METALLIC, 0.45f), Map.of(METALLIC, 0.45f), 1, 0, 0, 1, 3);
        List<String> lines = BayBill.lines("Bay", bill, 200, 800);
        assertEquals("  Item void_reclaimer:hull_plating: 1 wanted, 1 held", lines.get(1));
        assertEquals("  Energy: 4 steps x 200 FE = 800 FE, 800 stored", lines.get(3));
        assertEquals("  Enough to hand for all of it", lines.get(4));
    }

    @Test
    void saysWhenNothingIsLeft() {
        RepairWork.Bill bill = bill(Map.of(), Map.of(), Map.of(), Map.of(), 0, 0, 0, 0, 0);
        assertEquals(List.of("Bay: 0 ghosts to put back (0 not loaded), 0 worn blocks in 0 stages: 0 steps", "  Items: none wanted",
                "  Dust: none wanted", "  Energy: 0 steps x 200 FE = 0 FE, 0 stored", "  Nothing left to repair"),
                BayBill.lines("Bay", bill, 200, 0));
    }
}
