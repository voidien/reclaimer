package com.voidreclaimer.component;

import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.replicator.DustCost;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * What a component costs in dust, all the way down, and how a recipe swaps dust for components (the reprice, the owner's answers of
 * 2026-11-05: "dust stays the raw stuff"). A recipe that takes a component pays that much less dust, so the reprice moves no recipe's
 * dust bill: what it adds is the ore the components need and the Fabricator's time. Datagen only; nothing here is read in play.
 * {@code ComponentPricesTest} holds every figure to the Fabricator's own recipes, so a change to one is a change to both.
 */
public final class ComponentPrices {
    private ComponentPrices() {}

    /**
     * One of each built-in kind, in dust: the Fabricator recipe's own dust plus the dust of the components it takes (a plate is half of
     * the 4 Metallic that make two). Ore and ingots are not dust and are left out.
     */
    public static final Map<ResourceLocation, DustCost> EQUIVALENT = equivalents();

    /** The dust one {@code kind} stands for; none for a kind a pack added (its recipes name their own price). */
    public static DustCost equivalent(ResourceLocation kind) {
        return EQUIVALENT.getOrDefault(kind, DustCost.NONE);
    }

    /** {@code base} less what the components in {@code take} stand for; each kind of dust is at least zero, or the take is too big for the recipe. */
    public static DustCost swap(DustCost base, Take take) {
        DustCost.Builder left = DustCost.builder();
        for (ResourceLocation dust : DustKinds.BUILTIN.keySet()) {
            float rest = base.get(dust);
            for (Map.Entry<ResourceLocation, Integer> entry : take.counts().entrySet()) {
                rest -= equivalent(entry.getKey()).get(dust) * entry.getValue();
            }
            if (rest < 0f) {
                throw new IllegalArgumentException("the components take " + (base.get(dust) - rest) + " " + dust.getPath() + " and the recipe has " + base.get(dust));
            }
            left.add(dust, rest);
        }
        return left.build();
    }

    /** How many of each component kind a recipe takes. */
    public static final class Take {
        private final Map<ResourceLocation, Integer> counts = new LinkedHashMap<>();

        public static Take none() {
            return new Take();
        }

        public Take plates(int count) {
            return of(ComponentKinds.PLATE, count);
        }

        public Take motors(int count) {
            return of(ComponentKinds.MOTOR, count);
        }

        public Take circuits(int count) {
            return of(ComponentKinds.CIRCUIT, count);
        }

        public Take cells(int count) {
            return of(ComponentKinds.POWER_CELL, count);
        }

        public Take superconductors(int count) {
            return of(ComponentKinds.SUPERCONDUCTOR, count);
        }

        public Take of(ResourceLocation kind, int count) {
            if (count <= 0) {
                throw new IllegalArgumentException("a recipe takes at least one of a component it names: " + kind);
            }
            counts.merge(kind, count, Integer::sum);
            return this;
        }

        /** The kinds and counts, in the order they were named. */
        public Map<ResourceLocation, Integer> counts() {
            return java.util.Collections.unmodifiableMap(counts);
        }
    }

    private static Map<ResourceLocation, DustCost> equivalents() {
        Map<ResourceLocation, DustCost> map = new LinkedHashMap<>();
        // Plate: 2 for 4 Metallic. Motor: 4 Metallic, 2 Silicate and 2 plates (and a Create part worth the 2 Metallic less: the owner's answers of 2026-11-15 and 2026-11-16). Circuit: 2 Metallic, 8 Silicate and a plate.
        map.put(ComponentKinds.PLATE, DustCost.of(2, 0, 0, 0));
        map.put(ComponentKinds.MOTOR, DustCost.of(8, 2, 0, 0));
        map.put(ComponentKinds.CIRCUIT, DustCost.of(4, 8, 0, 0));
        // Power cell: 10 Metallic, 10 Carbon, 2 plates and a circuit. Superconductor: 20 of each dust, a power cell and 2 circuits.
        map.put(ComponentKinds.POWER_CELL, DustCost.of(18, 8, 0, 10));
        map.put(ComponentKinds.SUPERCONDUCTOR, DustCost.of(46, 44, 20, 30));
        return java.util.Collections.unmodifiableMap(map);
    }
}
