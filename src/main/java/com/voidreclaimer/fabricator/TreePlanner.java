package com.voidreclaimer.fabricator;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToLongFunction;

/**
 * Plans a tree of crafts (Fabricator step 3, the owner's answers of 2026-11-14: "ask for an item and a count, and the whole tree is shown
 * first and queued all or nothing", "trees use saved patterns only"): which patterns to run, how many times each, and what to take from
 * what is held. Pure logic with no Minecraft types, so its rules are tested alone. An item is a string, its registry id; the caller says
 * what makes it ({@code patternFor}: the first saved pattern whose result it is) and how many of it are held ({@code held}).
 *
 * <p>The rules, which the screen and a computer both show:
 * <ul>
 * <li>What an item needs is taken from what is held first, and only what is short is made, by the item's pattern, in as many runs as it
 * takes. All the demand for one item is added up before its runs are counted, so two parts that both need sticks share their runs.
 * <li>What a run makes beyond what was needed is surplus, and so are a pattern's extras (the buckets a cake gives back). Both are kept.
 * <li>The item asked for is always made new, whatever is held of it.
 * <li>An ingredient that several items satisfy takes the one that has the most held beyond what the tree has already asked of it; if
 * none has any to spare, the first that has a pattern; if none has, the first (it then fails there, saying what is short).
 * <li>It fails at an item that is short with no pattern that makes it ({@link Result.NoPattern}), at patterns that loop, such as blocks
 * made from ingots and ingots from blocks with too few of either held ({@link Result.Cycle}), and at more runs than the caller allows
 * ({@link Result.TooBig}).
 * </ul>
 *
 * <p>The plan lists its steps so that a step's made inputs come before it, and says what to take from what is held; it changes nothing.
 * Paying, running and giving back are the Fabricator's.
 */
public final class TreePlanner {
    /** The most runs a plan may be asked to hold, however a caller sets {@code maxRuns}, so no count below can overflow. */
    public static final long RUNS_LIMIT = 1_000_000_000L;

    private TreePlanner() {}

    /** One input of a pattern: {@code count} of any one of {@code items} (all of the same registry kind, at least one). */
    public record Input(List<String> items, int count) {
        public Input {
            items = List.copyOf(items);
            if (items.isEmpty() || count < 1) {
                throw new IllegalArgumentException("an input needs an item and a count of at least 1: " + items + " x " + count);
            }
        }
    }

    /** What a run makes besides its main result, or an extra it gives back. */
    public record Made(String item, int count) {
        public Made {
            if (count < 1) {
                throw new IllegalArgumentException("a made item needs a count of at least 1: " + item + " x " + count);
            }
        }
    }

    /** A saved pattern as the planner sees it: one run of {@code recipe} takes {@code inputs} and makes {@code made} of {@code item}, and {@code extras}. */
    public record Pattern(String recipe, String item, int made, List<Made> extras, List<Input> inputs) {
        public Pattern {
            if (made < 1) {
                throw new IllegalArgumentException("a pattern has to make at least 1: " + recipe);
            }
            extras = List.copyOf(extras);
            inputs = List.copyOf(inputs);
        }

        public Pattern(String recipe, String item, int made, List<Input> inputs) {
            this(recipe, item, made, List.of(), inputs);
        }
    }

    /** One line of a plan: run {@code recipe} {@code runs} times, which makes {@code runs * made} of {@code item}. */
    public record Step(String recipe, String item, int made, long runs) {
        public long total() {
            return runs * made;
        }
    }

    /**
     * What to do: the steps in the order to run them (what a step takes that is made comes before it, the item asked for is last), what to
     * take from what is held ({@code take}), and what is left over ({@code surplus}).
     */
    public record Plan(String item, long count, List<Step> steps, Map<String, Long> take, Map<String, Long> surplus) {
        public Plan {
            steps = List.copyOf(steps);
            take = Collections.unmodifiableMap(new LinkedHashMap<>(take));
            surplus = Collections.unmodifiableMap(new LinkedHashMap<>(surplus));
        }

        /** How many runs there are in all. */
        public long runs() {
            long total = 0;
            for (Step step : steps) {
                total += step.runs();
            }
            return total;
        }
    }

    /** The plan, or why there is none. */
    public sealed interface Result {
        /** The tree can be made. */
        record Planned(Plan plan) implements Result {}

        /** {@code item} is short by {@code missing} and no pattern makes it. */
        record NoPattern(String item, long missing) implements Result {}

        /** {@code item} would have to be made from itself, through the patterns it and what it makes use. */
        record Cycle(String item) implements Result {}

        /** The tree takes more runs than the limit: {@code runs} had been counted when it stopped. */
        record TooBig(long runs) implements Result {}

        /** Nothing was asked for: no item, or a count or a limit below 1. */
        record BadRequest() implements Result {}
    }

    /**
     * Plans {@code count} of {@code item}.
     *
     * @param patternFor the first saved pattern that makes an item, or null for none
     * @param held       how many of an item are held (below 0 counts as none)
     * @param maxRuns    the most runs a plan may hold, all items together (capped at {@link #RUNS_LIMIT})
     */
    public static Result plan(String item, long count, Function<String, Pattern> patternFor, ToLongFunction<String> held, long maxRuns) {
        if (item == null || item.isEmpty() || count < 1 || maxRuns < 1) {
            return new Result.BadRequest();
        }
        return new Walk(item, count, patternFor, held, Math.min(maxRuns, RUNS_LIMIT)).run();
    }

    /** One planning: the demand for each item, added up as the patterns are opened, until nothing more is short. */
    private static final class Walk {
        private final String root;
        private final long count;
        private final Function<String, Pattern> patternFor;
        private final ToLongFunction<String> heldFor;
        private final long maxRuns;
        private final Map<String, Pattern> patterns = new HashMap<>();
        private final Map<String, Long> held = new HashMap<>();
        /** How many of each item the tree asks for in all, what is held of it included. */
        private final Map<String, Long> need = new LinkedHashMap<>();
        /** How many runs of each made item's pattern there are. */
        private final Map<String, Long> runs = new LinkedHashMap<>();
        /** Who asked for an item: the made items whose patterns take it. */
        private final Map<String, Set<String>> demandedBy = new HashMap<>();
        /** What a made item's pattern takes that is itself made. */
        private final Map<String, Set<String>> madeFrom = new LinkedHashMap<>();
        private final Deque<String> work = new ArrayDeque<>();
        private long totalRuns;

        Walk(String root, long count, Function<String, Pattern> patternFor, ToLongFunction<String> heldFor, long maxRuns) {
            this.root = root;
            this.count = count;
            this.patternFor = patternFor;
            this.heldFor = heldFor;
            this.maxRuns = maxRuns;
        }

        Result run() {
            if (patternOf(root) == null) {
                return new Result.NoPattern(root, count);
            }
            need.put(root, count);
            work.add(root);
            while (!work.isEmpty()) {
                Result failed = settle(work.poll());
                if (failed != null) {
                    return failed;
                }
            }
            return new Result.Planned(finish());
        }

        private Pattern patternOf(String item) {
            if (!patterns.containsKey(item)) {
                patterns.put(item, patternFor.apply(item));
            }
            return patterns.get(item);
        }

        /** What is held of an item; of the item asked for, none, so it is made new. */
        private long heldOf(String item) {
            if (item.equals(root)) {
                return 0;
            }
            return held.computeIfAbsent(item, key -> Math.max(0, heldFor.applyAsLong(key)));
        }

        /** Makes what is short of {@code item}, if anything is: null while all is well, else why the tree can't be planned. */
        private Result settle(String item) {
            long lacking = need.get(item) - heldOf(item);
            if (lacking <= 0) {
                return null;
            }
            Pattern pattern = patternOf(item);
            if (pattern == null) {
                return new Result.NoPattern(item, lacking);
            }
            for (String parent : demandedBy.getOrDefault(item, Set.of())) {
                madeFrom.computeIfAbsent(parent, key -> new LinkedHashSet<>()).add(item);
                if (reaches(item, parent)) {
                    return new Result.Cycle(item);
                }
            }
            long wanted = Math.ceilDiv(lacking, (long) pattern.made());
            long have = runs.getOrDefault(item, 0L);
            if (wanted <= have) {
                return null;
            }
            long more = wanted - have;
            totalRuns += more;
            if (totalRuns > maxRuns) {
                return new Result.TooBig(totalRuns);
            }
            runs.put(item, wanted);
            for (Input input : pattern.inputs()) {
                String chosen = choose(input);
                try {
                    need.merge(chosen, Math.multiplyExact(more, (long) input.count()), Math::addExact);
                } catch (ArithmeticException tooMuch) {
                    return new Result.TooBig(totalRuns);
                }
                demandedBy.computeIfAbsent(chosen, key -> new LinkedHashSet<>()).add(item);
                work.add(chosen);
            }
            return null;
        }

        /** Whether {@code target} is {@code from}, or something {@code from}'s pattern takes, or something that takes, and so on. */
        private boolean reaches(String from, String target) {
            Deque<String> toLook = new ArrayDeque<>();
            Set<String> seen = new HashSet<>();
            toLook.add(from);
            while (!toLook.isEmpty()) {
                String at = toLook.poll();
                if (at.equals(target)) {
                    return true;
                }
                if (seen.add(at)) {
                    toLook.addAll(madeFrom.getOrDefault(at, Set.of()));
                }
            }
            return false;
        }

        /** Which of an input's items to ask for: the one with the most held to spare, else the first that has a pattern, else the first. */
        private String choose(Input input) {
            String best = null;
            long spare = 0;
            for (String alternative : input.items()) {
                long over = heldOf(alternative) - need.getOrDefault(alternative, 0L);
                if (over > spare) {
                    best = alternative;
                    spare = over;
                }
            }
            if (best != null) {
                return best;
            }
            for (String alternative : input.items()) {
                if (patternOf(alternative) != null) {
                    return alternative;
                }
            }
            return input.items().get(0);
        }

        private Plan finish() {
            Map<String, Long> take = new LinkedHashMap<>();
            for (Map.Entry<String, Long> entry : need.entrySet()) {
                long used = Math.min(entry.getValue(), heldOf(entry.getKey()));
                if (used > 0) {
                    take.put(entry.getKey(), used);
                }
            }
            Map<String, Long> surplus = new LinkedHashMap<>();
            for (Map.Entry<String, Long> entry : runs.entrySet()) {
                String item = entry.getKey();
                Pattern pattern = patterns.get(item);
                long left = entry.getValue() * pattern.made() - (need.get(item) - heldOf(item));
                if (left > 0) {
                    surplus.merge(item, left, Long::sum);
                }
                for (Made extra : pattern.extras()) {
                    surplus.merge(extra.item(), entry.getValue() * extra.count(), Long::sum);
                }
            }
            return new Plan(root, count, order(), take, surplus);
        }

        /** The steps with what each takes that is made before it: a walk down from the item asked for, a step written when all below it is. */
        private List<Step> order() {
            List<Step> steps = new ArrayList<>();
            Set<String> seen = new HashSet<>();
            Deque<String> path = new ArrayDeque<>();
            Deque<Iterator<String>> below = new ArrayDeque<>();
            seen.add(root);
            path.push(root);
            below.push(madeFrom.getOrDefault(root, Set.of()).iterator());
            while (!path.isEmpty()) {
                Iterator<String> next = below.peek();
                if (next.hasNext()) {
                    String child = next.next();
                    if (seen.add(child)) {
                        path.push(child);
                        below.push(madeFrom.getOrDefault(child, Set.of()).iterator());
                    }
                } else {
                    String item = path.pop();
                    below.pop();
                    Pattern pattern = patterns.get(item);
                    steps.add(new Step(pattern.recipe(), item, pattern.made(), runs.get(item)));
                }
            }
            return steps;
        }
    }
}
