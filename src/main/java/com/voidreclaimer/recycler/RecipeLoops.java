package com.voidreclaimer.recycler;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;

/**
 * Whether making things and recycling them can pay: over every way to make something, the least dust its inputs can be had for against
 * the dust its outputs give back. Pure, over any kind of thing {@code K}, for the unit tests; {@code RecyclerLoopGameTests} feeds it every
 * recipe the game has loaded.
 *
 * <p>Two questions are asked of each way. Can it be fed from dust alone, each input by the cheapest chain of ways that starts from nothing
 * but dust, and give back more than that took? Then it is a LOOP, dust out of dust for ever. And if it can't: does it give more than its own
 * dust and what its inputs would give recycled as they are? Then something no dust pays for (an ingot, water, a dye) made up the rest: FREE
 * dust, listed under that input. No chain of ways can win dust without one step that does, so listing the steps leaves no chain out.
 */
public final class RecipeLoops {
    /** Below this a difference is rounding. */
    public static final double LEAST = 1.0e-4;
    private static final int MOST_ROUNDS = 256;

    private RecipeLoops() {}

    /** An amount of dust by kind; kinds may go below zero in a difference. */
    public record Dust(Map<ResourceLocation, Double> kinds) {
        public static final Dust NONE = new Dust(Map.of());

        public Dust plus(Dust other, double times) {
            if (other.kinds.isEmpty() || times == 0) {
                return this;
            }
            Map<ResourceLocation, Double> sum = new TreeMap<>(kinds);
            other.kinds.forEach((kind, amount) -> sum.merge(kind, amount * times, Double::sum));
            return new Dust(sum);
        }

        public double total() {
            return kinds.values().stream().mapToDouble(Double::doubleValue).sum();
        }

        public double get(ResourceLocation kind) {
            return kinds.getOrDefault(kind, 0.0);
        }
    }

    /** One thing that fills an input, and what is handed back once it is used (an empty bucket, or itself), if anything. */
    public record Option<K>(K item, @Nullable K back) {}

    /** An input: {@code count} of any one of {@code anyOf}. */
    public record Input<K>(List<Option<K>> anyOf, double count) {}

    /** {@code count} made on average (a chance counts as its share), each giving {@code recycled} in the Recycler. */
    public record Output<K>(K item, double count, Dust recycled) {}

    /** One way to make things: {@code dust} and {@code inputs} in, {@code outputs} out. */
    public record Way<K>(String id, Dust dust, List<Input<K>> inputs, List<Output<K>> outputs) {}

    /**
     * A way with what went in and what comes back. {@code free} holds the inputs that give the Recycler nothing, when the way can't be fed
     * from dust alone; {@code in} is then its own dust and what its other inputs would give recycled.
     */
    public record Finding<K>(Way<K> way, Dust in, Dust out, Set<K> free) {
        public double gain() {
            return out.total() - in.total();
        }

        public boolean pays() {
            return gain() > LEAST;
        }

        /** The kinds it gives more of than went in. */
        public Set<ResourceLocation> grows() {
            Set<ResourceLocation> more = new TreeSet<>();
            out.kinds().forEach((kind, amount) -> {
                if (amount - in.get(kind) > LEAST) {
                    more.add(kind);
                }
            });
            return more;
        }
    }

    /**
     * What the search found, each list by the most dust gained first.
     *
     * @param loops    pay from dust alone
     * @param free     give dust for a free input
     * @param better   can be fed from dust and don't pay, but give more than their inputs recycled: they pay only on inputs found, not made
     * @param turns    pay nothing in all, but turn one kind of dust into another
     * @param fromDust the least dust each thing can be made for, from dust alone
     */
    public record Result<K>(List<Finding<K>> loops, List<Finding<K>> free, List<Finding<K>> better, List<Finding<K>> turns, Map<K, Dust> fromDust) {}

    /** Every way judged; {@code recycled} is what one of an input gives in the Recycler. */
    public static <K> Result<K> judge(List<Way<K>> ways, Function<K, Dust> recycled) {
        Map<K, Dust> fromDust = search(ways);
        List<Finding<K>> loops = new ArrayList<>();
        List<Finding<K>> free = new ArrayList<>();
        List<Finding<K>> better = new ArrayList<>();
        List<Finding<K>> turns = new ArrayList<>();
        for (Way<K> way : ways) {
            Dust out = Dust.NONE;
            for (Output<K> output : way.outputs()) {
                out = out.plus(output.recycled(), output.count());
            }
            if (out.total() <= LEAST) {
                continue;
            }
            Dust made = inputs(way, fromDust);
            Finding<K> strict = made == null ? null : new Finding<>(way, made, out, Set.of());
            if (strict != null && strict.pays()) {
                loops.add(strict);
                continue;
            }
            Finding<K> asIs = recycledInputs(way, out, recycled);
            if (asIs.pays()) {
                (strict == null ? free : better).add(asIs);
            }
            Finding<K> judged = strict == null ? asIs : strict;
            if (!judged.pays() && !judged.grows().isEmpty()) {
                turns.add(judged);
            }
        }
        Comparator<Finding<K>> most = Comparator.<Finding<K>>comparingDouble(Finding::gain).reversed().thenComparing(finding -> finding.way().id());
        List.of(loops, free, better, turns).forEach(list -> list.sort(most));
        return new Result<>(loops, free, better, turns, fromDust);
    }

    /** The way against its inputs recycled as they are, each by the option that gives the least. */
    private static <K> Finding<K> recycledInputs(Way<K> way, Dust out, Function<K, Dust> recycled) {
        Dust sum = way.dust();
        Set<K> free = new LinkedHashSet<>();
        for (Input<K> input : way.inputs()) {
            K least = null;
            Dust gives = null;
            for (Option<K> option : input.anyOf()) {
                Dust one = option.item().equals(option.back()) ? Dust.NONE : recycled.apply(option.item());
                if (gives == null || one.total() < gives.total()) {
                    least = option.item().equals(option.back()) ? null : option.item();
                    gives = one;
                }
            }
            if (gives != null) {
                sum = sum.plus(gives, input.count());
                if (least != null && gives.total() <= 0) {
                    free.add(least);
                }
            }
        }
        return new Finding<>(way, sum, out, free);
    }

    /**
     * The least dust each thing can be made for, round by round until nothing gets cheaper. What a way makes beside the one thing priced
     * counts for that thing: the rest can be recycled, so its dust comes off the price.
     */
    private static <K> Map<K, Dust> search(List<Way<K>> ways) {
        Map<K, Dust> prices = new HashMap<>();
        boolean changed = true;
        for (int round = 0; changed && round < MOST_ROUNDS; round++) {
            changed = false;
            for (Way<K> way : ways) {
                Dust in = inputs(way, prices);
                if (in == null) {
                    continue;
                }
                for (Output<K> output : way.outputs()) {
                    double count = 0;
                    Dust rest = in;
                    for (Output<K> other : way.outputs()) {
                        if (other.item().equals(output.item())) {
                            count += other.count();
                        } else {
                            rest = rest.plus(other.recycled(), -other.count());
                        }
                    }
                    if (count <= 0) {
                        continue;
                    }
                    // Never below nothing: a way whose other outputs pay for it alone is a finding of its own.
                    Dust each = rest.total() <= 0 ? Dust.NONE : Dust.NONE.plus(rest, 1 / count);
                    Dust had = prices.get(output.item());
                    if (had == null || each.total() < had.total() - 1.0e-7) {
                        prices.put(output.item(), each);
                        changed = true;
                    }
                }
            }
        }
        return prices;
    }

    /** What all of a way's inputs and its own dust come to, each input by its cheapest option; null when one has no price. */
    @Nullable
    private static <K> Dust inputs(Way<K> way, Map<K, Dust> prices) {
        Dust sum = way.dust();
        for (Input<K> input : way.inputs()) {
            Dust cheapest = null;
            for (Option<K> option : input.anyOf()) {
                Dust price = price(option, prices);
                if (price != null && (cheapest == null || price.total() < cheapest.total())) {
                    cheapest = price;
                }
            }
            if (cheapest == null) {
                return null;
            }
            sum = sum.plus(cheapest, input.count());
        }
        return sum;
    }

    /** What using {@code option} up costs: nothing for a thing handed back as it was, and less the price of what is handed back. */
    @Nullable
    private static <K> Dust price(Option<K> option, Map<K, Dust> prices) {
        if (option.item().equals(option.back())) {
            return Dust.NONE;
        }
        Dust price = prices.get(option.item());
        Dust back = price == null || option.back() == null ? null : prices.get(option.back());
        if (back == null) {
            return price;
        }
        Dust left = price.plus(back, -1);
        return left.total() <= 0 ? Dust.NONE : left;
    }

    /** The findings under each free thing they stand on. */
    public static <K> Map<String, List<Finding<K>>> byFree(List<Finding<K>> findings, Function<K, String> name) {
        Map<String, List<Finding<K>>> under = new TreeMap<>();
        for (Finding<K> finding : findings) {
            finding.free().forEach(item -> under.computeIfAbsent(name.apply(item), key -> new ArrayList<>()).add(finding));
        }
        return under;
    }
}
