package com.voidreclaimer.compat.cc;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.helper.RepairWork;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** A Repair Bay's {@code getNeeds()} table: every item, dust kind and the energy, each wanted against had and short, and whether all is to hand. */
class BayNeedsTest {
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
    void namesEveryItemDustKindAndTheEnergyWithWhatIsShort() {
        RepairWork.Bill bill = bill(Map.of(PLATING, 3L, STONE, 2L), Map.of(PLATING, 1L, STONE, 5L),
                Map.of(METALLIC, 0.45f, SILICATE, 0.15f), Map.of(METALLIC, 0.2f, SILICATE, 10f), 5, 1, 2, 1, 3);
        Map<String, Object> needs = BayNeeds.of("Tug", bill, 200, 500);
        assertEquals("Tug", needs.get("vessel"));
        assertEquals(Map.of("void_reclaimer:hull_plating", Map.of("need", 3L, "have", 1L, "short", 2L),
                "minecraft:stone", Map.of("need", 2L, "have", 5L, "short", 0L)), needs.get("items"));
        assertEquals(Map.of("void_reclaimer:metallic", Map.of("need", 0.45, "have", 0.2, "short", 0.25),
                "void_reclaimer:silicate", Map.of("need", 0.15, "have", 10.0, "short", 0.0)), needs.get("dust"));
        assertEquals(Map.of("need", 1600L, "have", 500L, "short", 1100L), needs.get("energy"), "8 steps of 200 FE against 500 stored");
        assertEquals("5 1 2 1 3 8", needs.get("ghosts") + " " + needs.get("unloaded") + " " + needs.get("notFromItems") + " "
                + needs.get("cracks") + " " + needs.get("stages") + " " + needs.get("steps"));
        assertEquals(false, needs.get("enough"));
    }

    @Test
    void isEnoughOnlyWhenNoItemDustOrEnergyIsShort() {
        RepairWork.Bill stocked = bill(Map.of(PLATING, 1L), Map.of(PLATING, 1L), Map.of(METALLIC, 0.45f), Map.of(METALLIC, 0.45f), 1, 0, 0, 1, 1);
        assertEquals(true, BayNeeds.of("", stocked, 100, 200).get("enough"), "everything to hand, two steps of 100 FE with 200 stored");
        assertEquals(false, BayNeeds.of("", stocked, 100, 199).get("enough"), "one FE short");
        RepairWork.Bill oneItemShort = bill(Map.of(PLATING, 2L), Map.of(PLATING, 1L), Map.of(), Map.of(), 2, 0, 0, 0, 0);
        assertEquals(false, BayNeeds.of("", oneItemShort, 0, 0).get("enough"), "a plating short");
        RepairWork.Bill dustShort = bill(Map.of(), Map.of(), Map.of(SILICATE, 0.15f), Map.of(SILICATE, 0.1f), 0, 0, 0, 1, 1);
        assertEquals(false, BayNeeds.of("", dustShort, 0, 0).get("enough"), "Silicate short");
    }

    @Test
    void anUnnamedVesselReadsEmptyAndNothingLeftIsEnough() {
        Map<String, Object> needs = BayNeeds.of(null, bill(Map.of(), Map.of(), Map.of(), Map.of(), 0, 0, 0, 0, 0), 200, 0);
        assertEquals("", needs.get("vessel"));
        assertEquals(Map.of(), needs.get("items"));
        assertEquals(Map.of("need", 0L, "have", 0L, "short", 0L), needs.get("energy"));
        assertEquals(true, needs.get("enough"));
    }
}
