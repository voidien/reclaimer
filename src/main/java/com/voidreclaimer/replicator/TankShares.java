package com.voidreclaimer.replicator;

import com.voidreclaimer.api.dust.DustView;
import com.voidreclaimer.dust.DustData;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * How a Replicator price is split between the body's own store and the dust stores near it (the owner's answer of 2026-12-21, row
 * {@code n1221b-tank-to-replicator}: "your Replicator pays from Dust Tanks within 8 b, after your own store"). The body pays first, each kind
 * up to what it holds; the rest comes from the stores in the order given, nearest first, each up to what it holds. Pure.
 */
public final class TankShares {
    private TankShares() {}

    /** The body's store after paying, and what each store pays, in the stores' order (an empty map for one that pays nothing). */
    public record Split(DustData body, List<Map<ResourceLocation, Float>> stores) {}

    /** The body's store and the stores' together: what a price can be paid from. */
    public static DustData pooled(DustData body, List<? extends DustView> stores) {
        Map<ResourceLocation, Float> sum = new LinkedHashMap<>(body.amounts());
        for (DustView store : stores) {
            store.amounts().forEach((kind, amount) -> {
                if (amount > 0f) {
                    sum.merge(kind, amount, Float::sum);
                }
            });
        }
        return new DustData(sum);
    }

    /** The split of {@code cost}, which the pool must cover ({@link DustCost#canAfford}); a hair it cannot is left unpaid, as a float sum may. */
    public static Split split(DustCost cost, DustData body, List<? extends DustView> stores) {
        DustData bodyAfter = body;
        List<Map<ResourceLocation, Float>> shares = new ArrayList<>();
        for (int i = 0; i < stores.size(); i++) {
            shares.add(new LinkedHashMap<>());
        }
        for (Map.Entry<ResourceLocation, Float> price : cost.amounts().entrySet()) {
            ResourceLocation kind = price.getKey();
            float fromBody = Math.min(body.get(kind), price.getValue());
            bodyAfter = bodyAfter.with(kind, Math.max(0f, body.get(kind) - fromBody));
            float left = price.getValue() - fromBody;
            for (int i = 0; i < stores.size() && left > 0f; i++) {
                float paid = Math.min(stores.get(i).get(kind), left);
                if (paid > 0f) {
                    shares.get(i).put(kind, paid);
                    left -= paid;
                }
            }
        }
        return new Split(bodyAfter, shares);
    }
}
