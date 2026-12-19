package com.voidreclaimer.compat.cc;

import com.voidreclaimer.helper.RepairWork;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * The table a Repair Bay's {@code getNeeds()} answers ({@link RepairBayPeripheral}; the owner's "Build it" on n1219b-idea-bay-needs-cc):
 * everything the rest of the work on the held vessel wants against what is to hand now, the whole of what {@code getStatus}'s
 * {@code lack} names the first of. Built from a {@link RepairWork.Bill}, as {@code debug bay bill} reads it; no CC class here, so a unit
 * test builds it.
 */
public final class BayNeeds {
    /** Less dust short than this counts as none: the bill's sums are floats. */
    static final double DUST_EPSILON = 1e-4;

    private BayNeeds() {}

    /**
     * {@code vessel} (its name, "" for an unnamed one); {@code items}, by item id, and {@code dust}, by dust kind, each
     * {@code {need, have, short}}; {@code energy} {@code {need, have, short}} in Forge Energy, {@code need} a step's
     * {@code fePerBlock} for each step left and {@code have} the {@code stored} now; the counts {@code ghosts} (to put back),
     * {@code unloaded} (of them, in a place not loaded now), {@code notFromItems} (ghosts never put back), {@code cracks} (worn blocks),
     * {@code stages} (their stages to mend) and {@code steps} (ghosts and stages: one block's work each); and {@code enough}, true when
     * nothing is short.
     */
    public static Map<String, Object> of(String vessel, RepairWork.Bill bill, int fePerBlock, long stored) {
        Map<String, Object> out = new HashMap<>();
        boolean enough = true;
        Map<String, Object> items = new HashMap<>();
        for (Map.Entry<ResourceLocation, Long> item : bill.items().entrySet()) {
            long need = item.getValue();
            long have = bill.itemsHeld().getOrDefault(item.getKey(), 0L);
            long lack = Math.max(0L, need - have);
            items.put(item.getKey().toString(), Map.of("need", need, "have", have, "short", lack));
            enough &= lack == 0L;
        }
        Map<String, Object> dust = new HashMap<>();
        for (Map.Entry<ResourceLocation, Float> kind : bill.dust().entrySet()) {
            double need = kind.getValue();
            double have = bill.dustHeld().getOrDefault(kind.getKey(), 0f);
            double lack = need - have > DUST_EPSILON ? need - have : 0.0;
            dust.put(kind.getKey().toString(), Map.of("need", round(need), "have", round(have), "short", round(lack)));
            enough &= lack == 0.0;
        }
        long fe = (long) bill.steps() * fePerBlock;
        long feLack = Math.max(0L, fe - stored);
        out.put("vessel", vessel == null ? "" : vessel);
        out.put("items", items);
        out.put("dust", dust);
        out.put("energy", Map.of("need", fe, "have", stored, "short", feLack));
        out.put("ghosts", bill.ghosts());
        out.put("unloaded", bill.unloaded());
        out.put("notFromItems", bill.notFromItems());
        out.put("cracks", bill.cracks());
        out.put("stages", bill.stages());
        out.put("steps", bill.steps());
        out.put("enough", enough && feLack == 0L);
        return out;
    }

    /** To four places, so 0.45 reads 0.45 and not a float's 0.44999998. */
    private static double round(double value) {
        return Math.round(value * 10_000.0) / 10_000.0;
    }
}
