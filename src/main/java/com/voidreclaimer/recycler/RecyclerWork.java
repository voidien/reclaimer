package com.voidreclaimer.recycler;

import com.voidreclaimer.replicator.DustCost;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import javax.annotation.Nullable;

/** What a Recycler does with the item in its slot and why it stands still, with no game in it. What an item gives is {@link RecycleRules}'. */
public final class RecyclerWork {
    /** Items its buffer holds the power for. */
    public static final int ITEMS_HELD = 40;
    /** Ticks between two looks at an item it refused: a listener, a setting or a pack may say otherwise by then. */
    public static final int ASK_AGAIN_TICKS = 100;

    /** What it does, as its goggles and a computer read it: the end of a {@code goggles.void_reclaimer.recycler.*} key. */
    public static final String RECYCLING = "recycling", TAKING_ISSUED = "taking_issued", EMPTY = "empty", FULL = "full", NO_POWER = "no_power",
            REDSTONE = "redstone", SWITCHED_OFF = "switched_off", DISABLED = "disabled";
    /** Why the item in its slot stays there. */
    public static final String HOLDS_SOMETHING = "holds_something", NO_WORTH = "no_worth", KEPT_OUT = "kept_out", REFUSED = "refused", TOO_MUCH = "too_much";

    private RecyclerWork() {}

    /** The last word on the item in the slot: why it is {@code refused}, or null and the {@code dust} one of it gives, none for an issued part. */
    public record Verdict(@Nullable String refused, DustCost dust) {
        public boolean taken() {
            return refused == null;
        }
    }

    /**
     * The rules' {@code answer}, then what the event left of it ({@code cancelled}, {@code dust}), then whether an empty tank of {@code capacity}
     * a kind could hold it. Nothing is taken for no dust but what the rules take for nothing.
     */
    public static Verdict verdict(RecycleRules.Answer answer, boolean cancelled, DustCost dust, float capacity) {
        if (!answer.outcome().taken()) {
            return refuse(answer.outcome().name().toLowerCase(Locale.ROOT));
        }
        if (cancelled || dust.isFree() && answer.outcome() == RecycleRules.Outcome.GIVES_DUST) {
            return refuse(REFUSED);
        }
        return dust.amounts().values().stream().anyMatch(amount -> amount > capacity) ? refuse(TOO_MUCH) : new Verdict(null, dust);
    }

    private static Verdict refuse(String why) {
        return new Verdict(why, DustCost.NONE);
    }

    /** The Forge Energy it holds: {@link #ITEMS_HELD} items of {@code ticks} at {@code perTick}. */
    public static int capacity(int perTick, int ticks) {
        return (int) Math.min(Integer.MAX_VALUE, (long) perTick * ticks * ITEMS_HELD);
    }

    /**
     * What it does this tick, the first of these that holds: {@code allowed} in the settings, {@code enabled} by a computer, something in its
     * slot ({@code verdict} is null for nothing) that it takes, no redstone signal (asked only by then, as it reads the blocks round it),
     * {@code room} in its tank for all of the dust, power.
     */
    public static String status(boolean allowed, boolean enabled, @Nullable Verdict verdict, BooleanSupplier signal, boolean room, boolean powered) {
        if (!allowed) {
            return DISABLED;
        }
        if (!enabled) {
            return SWITCHED_OFF;
        }
        if (verdict == null) {
            return EMPTY;
        }
        if (!verdict.taken()) {
            return verdict.refused();
        }
        if (signal.getAsBoolean()) {
            return REDSTONE;
        }
        if (!room) {
            return FULL;
        }
        if (!powered) {
            return NO_POWER;
        }
        return verdict.dust().isFree() ? TAKING_ISSUED : RECYCLING;
    }

    /** Whether {@code status} is of a Recycler at work. */
    public static boolean working(String status) {
        return status.equals(RECYCLING) || status.equals(TAKING_ISSUED);
    }
}
