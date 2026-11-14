package com.voidreclaimer.fabricator;

import com.voidreclaimer.api.dust.DustSource;
import com.voidreclaimer.replicator.DustCost;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;

/**
 * Paying a job's dust from the {@link DustSource}s a Fabricator can reach (a Dust Tank touching it, or aboard its ship), for a job with no
 * body to pay it: a computer's, or a standing order's. Pure, over the interface, so it is tested with plain stand-ins. A job is paid in
 * full from the sources together or not at all.
 */
public final class DustPay {
    /** Dust is counted in floats: a source holding what a cost asks for to within this much holds it. */
    private static final float EPSILON = 1.0E-4f;

    private DustPay() {}

    /**
     * What each source gives, in order, so that together they pay {@code cost}: one map of kind to amount for each source (empty for one
     * that gives nothing), the first sources emptied of a kind before the next is asked. Null when they hold too little of any kind.
     * Changes nothing.
     */
    @Nullable
    public static List<Map<ResourceLocation, Float>> allocate(List<? extends DustSource> sources, DustCost cost) {
        List<Map<ResourceLocation, Float>> shares = new ArrayList<>();
        for (int i = 0; i < sources.size(); i++) {
            shares.add(new HashMap<>());
        }
        for (Map.Entry<ResourceLocation, Float> need : cost.amounts().entrySet()) {
            float left = need.getValue();
            for (int i = 0; i < sources.size() && left > EPSILON; i++) {
                float give = Math.min(left, sources.get(i).held().get(need.getKey()));
                if (give > 0f) {
                    shares.get(i).put(need.getKey(), give);
                    left -= give;
                }
            }
            if (left > EPSILON) {
                return null;
            }
        }
        return shares;
    }

    /** Whether the sources together could pay {@code cost}. Changes nothing. */
    public static boolean canPay(List<? extends DustSource> sources, DustCost cost) {
        return cost.isFree() || allocate(sources, cost) != null;
    }

    /**
     * Takes {@code cost} from the sources, in full or not at all. Returns what each gave (as {@link #allocate} does, for {@link #unpay}), or
     * null, with nothing taken, when they hold too little or when one refuses what it said it held (what was taken from the others is
     * put back). A free cost takes nothing and returns an empty list.
     */
    @Nullable
    public static List<Map<ResourceLocation, Float>> pay(List<? extends DustSource> sources, DustCost cost) {
        if (cost.isFree()) {
            return List.of();
        }
        List<Map<ResourceLocation, Float>> shares = allocate(sources, cost);
        if (shares == null) {
            return null;
        }
        for (int i = 0; i < sources.size(); i++) {
            if (!shares.get(i).isEmpty() && !sources.get(i).take(shares.get(i), true)) {
                return null;
            }
        }
        List<Integer> taken = new ArrayList<>();
        for (int i = 0; i < sources.size(); i++) {
            if (shares.get(i).isEmpty()) {
                continue;
            }
            if (!sources.get(i).take(shares.get(i), false)) {
                for (int back : taken) {
                    putBack(sources.get(back), shares.get(back));
                }
                return null;
            }
            taken.add(i);
        }
        return shares;
    }

    /** Puts back what {@link #pay} took, each source its own share: for a payment that something else then stopped. */
    public static void unpay(List<? extends DustSource> sources, List<Map<ResourceLocation, Float>> shares) {
        for (int i = 0; i < shares.size() && i < sources.size(); i++) {
            if (!shares.get(i).isEmpty()) {
                putBack(sources.get(i), shares.get(i));
            }
        }
    }

    /** What a source paid goes back to it: a player's reserve past its capacity (it is their own dust), any other source by its own rule. */
    private static void putBack(DustSource source, Map<ResourceLocation, Float> paid) {
        if (source instanceof BodyDust body) {
            body.giveBack(paid);
        } else {
            source.give(paid, false);
        }
    }

    /**
     * Puts {@code dust} (a cancelled job's) back into the first source with room for all of it: false, with nothing put, when none has.
     * Dust is not split up on the way back, so a job's dust is never spread over tanks it was not taken from.
     */
    public static boolean refund(List<? extends DustSource> sources, DustCost dust) {
        if (dust.isFree()) {
            return true;
        }
        for (DustSource source : sources) {
            if (source.give(dust.amounts(), true) && source.give(dust.amounts(), false)) {
                return true;
            }
        }
        return false;
    }
}
