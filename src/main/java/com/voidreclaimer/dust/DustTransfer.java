package com.voidreclaimer.dust;

import com.voidreclaimer.api.dust.DustView;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * Moving dust between two stores, as a Dust Tank does with a body's reserve and with a Fabricator's job: what fits, and takes and gives
 * that are all or nothing. Config-free, so it is unit-tested ({@code DustTransferTest}).
 */
public final class DustTransfer {
    /** Slack for sums of floats, as the Replicator's own check of a price ({@code DustCost.canAfford}). */
    static final float SLACK = 1.0E-4f;

    private DustTransfer() {}

    /**
     * Whether there is a map, every kind in it is named and every amount is a finite number, none negative: a take or give with any
     * other is refused whole (the {@code DustSource} contract).
     */
    public static boolean valid(Map<ResourceLocation, Float> amounts) {
        if (amounts == null) {
            return false;
        }
        for (Map.Entry<ResourceLocation, Float> entry : amounts.entrySet()) {
            Float amount = entry.getValue();
            if (entry.getKey() == null || amount == null || !Float.isFinite(amount) || amount < 0f) {
                return false;
            }
        }
        return true;
    }

    /** Whether {@code held} has at least every one of {@code amounts}. */
    public static boolean covers(DustView held, Map<ResourceLocation, Float> amounts) {
        for (Map.Entry<ResourceLocation, Float> want : amounts.entrySet()) {
            if (held.get(want.getKey()) + SLACK < want.getValue()) {
                return false;
            }
        }
        return true;
    }

    /** Whether {@code held} plus {@code amounts} stays within {@code capacity} of each kind. A kind given none is never in the way. */
    public static boolean fits(DustView held, Map<ResourceLocation, Float> amounts, float capacity) {
        for (Map.Entry<ResourceLocation, Float> put : amounts.entrySet()) {
            if (put.getValue() > 0f && held.get(put.getKey()) + put.getValue() > capacity + SLACK) {
                return false;
            }
        }
        return true;
    }

    /** {@code held} less {@code amounts}, never below none of a kind. */
    public static DustData minus(DustView held, Map<ResourceLocation, Float> amounts) {
        Map<ResourceLocation, Float> result = new HashMap<>(held.amounts());
        amounts.forEach((kind, amount) -> {
            if (amount > 0f) {
                result.put(kind, Math.max(0f, held.get(kind) - amount));
            }
        });
        return new DustData(result);
    }

    /** {@code held} plus {@code amounts}, never above {@code capacity} of a kind it is given any of. */
    public static DustData plus(DustView held, Map<ResourceLocation, Float> amounts, float capacity) {
        Map<ResourceLocation, Float> result = new HashMap<>(held.amounts());
        amounts.forEach((kind, amount) -> {
            if (amount > 0f) {
                result.put(kind, Math.min(capacity, held.get(kind) + amount));
            }
        });
        return new DustData(result);
    }

    /**
     * What of {@code from} fits into {@code to}, per kind: all {@code from} holds of it, or the room {@code to} has left under
     * {@code capacity}, whichever is less. Kinds that move nothing are left out, so an empty map means nothing moves.
     */
    public static Map<ResourceLocation, Float> whatFits(DustView from, DustView to, float capacity) {
        Map<ResourceLocation, Float> moved = new HashMap<>();
        from.amounts().forEach((kind, amount) -> {
            float move = Math.min(amount, Math.max(0f, capacity - to.get(kind)));
            if (move > 0f) {
                moved.put(kind, move);
            }
        });
        return moved;
    }

    /** The total of {@code amounts}. */
    public static float total(Map<ResourceLocation, Float> amounts) {
        float total = 0f;
        for (float amount : amounts.values()) {
            total += amount;
        }
        return total;
    }

    /** An amount for the player to read: whole when it is, else to a tenth, rounded down so it never claims more than there is. */
    public static String shown(float amount) {
        long tenths = (long) Math.floor(amount * 10.0 + 1.0E-3);
        return tenths % 10 == 0 ? Long.toString(tenths / 10) : String.format(java.util.Locale.ROOT, "%d.%d", tenths / 10, tenths % 10);
    }
}
