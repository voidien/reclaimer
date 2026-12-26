package com.voidreclaimer.station;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.IntPredicate;
import java.util.function.LongFunction;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * A saved copy of a vessel, as a Repair Bay took it (crash plan PR 9, bay-copy): its blocks' places in the vessel's own plot, each a
 * long, and their states as an index into a palette of block state tags, written once each; and, by place, what a block entity holds
 * that is not items, fluids or energy ({@code data}, bay-copy-saved, the owner's answer of 2026-12-19: a chest comes back empty, never
 * full, so a copy dupes nothing). A palette entry is kept exactly as saved and only read when a ghost is made from it, so the block of a mod that is gone
 * stays in the copy and is put back as a ghost kept whole ({@code Ghosts.leaveSaved}). The pure part: the format and the diff
 * ({@link #missing}); {@link BayCopies} is the level's side.
 *
 * @param places the blocks' places (as {@link BlockPos#asLong}), in the vessel's plot
 * @param states each block's index into {@code palette}, as long as {@code places}
 * @param palette the block states, as {@code NbtUtils.writeBlockState} wrote them, or as an older save kept them
 * @param savedAt the level's game time the copy was taken at
 * @param owed whether the last diff left places it had no room to mark (the ghost cap): the next hold looks again
 * @param data by place, the block entity's saved data the copy puts back with the block ({@code BayCopies}' rule of what is kept)
 */
public record BayCopy(long[] places, int[] states, List<CompoundTag> palette, long savedAt, boolean owed, Map<Long, CompoundTag> data) {
    public BayCopy {
        if (places.length != states.length) {
            throw new IllegalArgumentException("a copy has " + places.length + " places and " + states.length + " states");
        }
        palette = List.copyOf(palette);
        data = Map.copyOf(data);
    }

    /** A copy with no block data. */
    public BayCopy(long[] places, int[] states, List<CompoundTag> palette, long savedAt, boolean owed) {
        this(places, states, palette, savedAt, owed, Map.of());
    }

    /** A copy of {@code blocks} (place to state tag, in the walk's order), taken at {@code savedAt}; equal tags share one palette entry. */
    public static BayCopy of(Map<Long, CompoundTag> blocks, long savedAt) {
        long[] places = new long[blocks.size()];
        int[] states = new int[blocks.size()];
        Map<CompoundTag, Integer> index = new LinkedHashMap<>();
        int at = 0;
        for (Map.Entry<Long, CompoundTag> block : blocks.entrySet()) {
            places[at] = block.getKey();
            states[at] = index.computeIfAbsent(block.getValue(), tag -> index.size());
            at++;
        }
        List<CompoundTag> palette = new ArrayList<>();
        index.keySet().forEach(tag -> palette.add(tag.copy()));
        return new BayCopy(places, states, palette, savedAt, false);
    }

    /**
     * {@code fresh} with the blocks of {@code old} whose palette entry can't be read now ({@code readable} false: their mod is gone) at
     * places {@code fresh} does not hold, kept as saved: with the mod gone its blocks read as air, so a copy taken again without them would
     * lose them for good (CLAUDE.md, "Extensibility", rule 9). So are its blocks at the places in {@code moving}, which a contraption
     * aboard holds just now: a copy taken while a propeller turns still has the propeller.
     */
    public static BayCopy keeping(BayCopy fresh, @javax.annotation.Nullable BayCopy old, IntPredicate readable, Set<Long> moving) {
        if (old == null) {
            return fresh;
        }
        Set<Long> held = new java.util.HashSet<>();
        for (long place : fresh.places) {
            held.add(place);
        }
        List<CompoundTag> palette = new ArrayList<>(fresh.palette);
        Map<Integer, Integer> moved = new HashMap<>();
        List<Long> places = new ArrayList<>();
        List<Integer> states = new ArrayList<>();
        for (int i = 0; i < old.places.length; i++) {
            if (readable.test(old.states[i]) && !moving.contains(old.places[i]) || held.contains(old.places[i])) {
                continue;
            }
            int index = moved.computeIfAbsent(old.states[i], was -> {
                palette.add(old.palette.get(was).copy());
                return palette.size() - 1;
            });
            places.add(old.places[i]);
            states.add(index);
        }
        if (places.isEmpty()) {
            return fresh;
        }
        long[] allPlaces = java.util.Arrays.copyOf(fresh.places, fresh.places.length + places.size());
        int[] allStates = java.util.Arrays.copyOf(fresh.states, fresh.states.length + states.size());
        for (int i = 0; i < places.size(); i++) {
            allPlaces[fresh.places.length + i] = places.get(i);
            allStates[fresh.states.length + i] = states.get(i);
        }
        Map<Long, CompoundTag> data = new HashMap<>(fresh.data);
        for (long place : places) {
            CompoundTag kept = old.data.get(place);
            if (kept != null) {
                data.put(place, kept);
            }
        }
        return new BayCopy(allPlaces, allStates, palette, fresh.savedAt, fresh.owed, data);
    }

    /**
     * Where a contraption set the block down that it had taken up, and the block's id ({@code Name} in its state tag), or null for a copied
     * block that was missing and goes where it would have landed, whichever it is.
     */
    public record Landing(long to, @javax.annotation.Nullable String block) {}

    /**
     * A piston, which stays in its cell while the head or a pole of its own goes into it and comes out again.
     *
     * @param place its cell
     * @param outAt the cell that what was inside it stands in now, or {@code place} when nothing came out
     * @param out the state of what came out
     * @param resting the piston's own saved state to the one it has now, or null for a state that is no piston's
     */
    public record Piston(long place, long outAt, CompoundTag out, UnaryOperator<CompoundTag> resting) {}

    /**
     * The copy after a contraption set its blocks down (bay-copy-follows): each copied block it had taken up, found by the cell it came from
     * ({@code landings}) and by its id, is in the cell it landed in, its state as {@code turned} gives it and its block data with it. All
     * move at once, so a door may slide over its own old cells. Where one lands on a copied block that did not move, the mover is kept: no place is
     * in a copy twice. What goes into the {@code piston} leaves the copy, and what comes out joins it, when the copy holds the piston. The
     * very same copy when nothing of it changed. An equal state is never added to the palette twice, so a door that opens and closes for ever
     * leaves it as long as it was. {@code moved} is told of each that is in the copy still: the cell it came from and the one it is in.
     */
    public BayCopy followed(Long2ObjectMap<Landing> landings, UnaryOperator<CompoundTag> turned, @javax.annotation.Nullable Piston piston,
            BiConsumer<Long, Long> moved) {
        BitSet movers = new BitSet();
        LongSet landed = new LongOpenHashSet();
        CompoundTag resting = null;
        for (int i = 0; i < places.length; i++) {
            if (piston != null && places[i] == piston.place) {
                resting = piston.resting.apply(state(i));
                continue;
            }
            Landing landing = landings.get(places[i]);
            if (landing != null && (landing.block == null || landing.block.equals(palette.get(states[i]).getString("Name")))) {
                movers.set(i);
                landed.add(landing.to);
            }
        }
        boolean out = resting != null && piston.outAt != piston.place;
        if (movers.isEmpty() && resting == null) {
            return this;
        }
        if (out) {
            landed.add(piston.outAt);
        }
        List<CompoundTag> newPalette = new ArrayList<>(palette);
        Map<Integer, Integer> turnedTo = new HashMap<>();
        LongArrayList newPlaces = new LongArrayList(places.length + 1);
        IntArrayList newStates = new IntArrayList(places.length + 1);
        Map<Long, CompoundTag> newData = new HashMap<>();
        for (int i = 0; i < places.length; i++) {
            long place = places[i];
            int state = states[i];
            if (piston != null && place == piston.place) {
                state = resting == null ? state : indexOf(newPalette, resting);
            } else if (movers.get(i)) {
                place = landings.get(place).to;
                if (piston != null && place == piston.place) {
                    continue;
                }
                moved.accept(places[i], place);
                state = turnedTo.computeIfAbsent(state, was -> indexOf(newPalette, turned.apply(palette.get(was).copy())));
            } else if (landed.contains(place)) {
                continue;
            }
            newPlaces.add(place);
            newStates.add(state);
            CompoundTag kept = data.isEmpty() ? null : data.get(places[i]);
            if (kept != null) {
                newData.put(place, kept);
            }
        }
        if (out) {
            newPlaces.add(piston.outAt);
            newStates.add(indexOf(newPalette, piston.out));
        }
        long[] allPlaces = newPlaces.toLongArray();
        int[] allStates = newStates.toIntArray();
        return java.util.Arrays.equals(allPlaces, places) && java.util.Arrays.equals(allStates, states) ? this
                : new BayCopy(allPlaces, allStates, newPalette, savedAt, owed, newData);
    }

    /** The index of {@code state} in {@code palette}, added at its end when no entry equals it. */
    private static int indexOf(List<CompoundTag> palette, CompoundTag state) {
        int index = palette.indexOf(state);
        if (index < 0) {
            palette.add(state);
            return palette.size() - 1;
        }
        return index;
    }

    /** How many blocks the copy holds. */
    public int size() {
        return places.length;
    }

    /** The state tag of block {@code i}, as saved (a copy). */
    public CompoundTag state(int i) {
        return palette.get(states[i]).copy();
    }

    /** The copy with {@code owed} set. */
    public BayCopy owing(boolean owes) {
        return owes == owed ? this : new BayCopy(places, states, palette, savedAt, owes, data);
    }

    /** The block entity data kept for block {@code i} (a copy), or null for none. */
    @javax.annotation.Nullable
    public CompoundTag data(int i) {
        CompoundTag kept = data.get(places[i]);
        return kept == null ? null : kept.copy();
    }

    /** The copy with {@code kept} as its block data, by place. */
    public BayCopy withData(Map<Long, CompoundTag> kept) {
        return new BayCopy(places, states, palette, savedAt, owed, kept);
    }

    /** Block {@code i}'s place. */
    public BlockPos place(int i) {
        return BlockPos.of(places[i]);
    }

    /** Writes the copy under {@code vessel}. */
    public CompoundTag save(UUID vessel) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("vessel", vessel);
        tag.putLong("saved_at", savedAt);
        if (owed) {
            tag.putBoolean("owed", true);
        }
        ListTag list = new ListTag();
        palette.forEach(state -> list.add(state.copy()));
        tag.put("palette", list);
        tag.putLongArray("places", places.clone());
        tag.putIntArray("states", states.clone());
        if (!data.isEmpty()) {
            ListTag blocks = new ListTag();
            data.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
                CompoundTag one = new CompoundTag();
                one.putLong("place", entry.getKey());
                one.put("tag", entry.getValue().copy());
                blocks.add(one);
            });
            tag.put("data", blocks);
        }
        return tag;
    }

    /**
     * The copies saved in {@code list}, by vessel. Tolerant: an entry with no vessel, or whose places and states differ in number, is
     * dropped (it can't be told which block goes where); a block whose state index points past the palette is dropped alone; a palette
     * entry is kept as saved whatever it holds, so a block no mod here knows is written back unchanged.
     */
    public static Map<UUID, BayCopy> load(ListTag list) {
        Map<UUID, BayCopy> out = new LinkedHashMap<>();
        for (Tag element : list) {
            if (!(element instanceof CompoundTag tag) || !tag.hasUUID("vessel") || !tag.contains("places", Tag.TAG_LONG_ARRAY)
                    || !tag.contains("states", Tag.TAG_INT_ARRAY)) {
                continue;
            }
            long[] places = tag.getLongArray("places").clone();
            int[] states = tag.getIntArray("states").clone();
            if (places.length != states.length) {
                continue;
            }
            List<CompoundTag> palette = new ArrayList<>();
            for (Tag state : tag.getList("palette", Tag.TAG_COMPOUND)) {
                palette.add((CompoundTag) state);
            }
            int kept = 0;
            for (int i = 0; i < places.length; i++) {
                if (states[i] >= 0 && states[i] < palette.size()) {
                    places[kept] = places[i];
                    states[kept] = states[i];
                    kept++;
                }
            }
            long[] keptPlaces = java.util.Arrays.copyOf(places, kept);
            Set<Long> at = new java.util.HashSet<>();
            for (long place : keptPlaces) {
                at.add(place);
            }
            // Block data for a place the copy no longer holds is dropped; an entry with no tag is left out.
            Map<Long, CompoundTag> data = new HashMap<>();
            for (Tag one : tag.getList("data", Tag.TAG_COMPOUND)) {
                CompoundTag entry = (CompoundTag) one;
                if (entry.contains("place", Tag.TAG_LONG) && entry.contains("tag", Tag.TAG_COMPOUND) && at.contains(entry.getLong("place"))) {
                    data.put(entry.getLong("place"), entry.getCompound("tag"));
                }
            }
            out.put(tag.getUUID("vessel"), new BayCopy(keptPlaces, java.util.Arrays.copyOf(states, kept), palette,
                    tag.getLong("saved_at"), tag.getBoolean("owed"), data));
        }
        return out;
    }

    /** What a place of the vessel holds now, for the diff. */
    public enum Cell {
        /** A block of the vessel. */
        BLOCK,
        /** Empty, in the vessel's plot. */
        EMPTY,
        /** Its chunk is not loaded: not judged now. */
        UNLOADED,
        /** Its chunk is no longer the vessel's: a ghost there could never be shown or filled. */
        NOT_ITS,
        /** Empty while a contraption aboard moves its block, which lands there again: not lost. */
        MOVING
    }

    /**
     * The diff's answer: the copy's blocks to leave a ghost of now (indices into the copy, nearest the hull first), whether any are
     * still owed (more than there was room for), and whether the vessel looks split off from the ship copied ({@code split}: it holds
     * fewer of the copied blocks than it lacks, so none are marked).
     */
    public record Missing(List<Integer> blocks, boolean owed, boolean split) {
        public Missing(List<Integer> blocks, boolean owed) {
            this(blocks, owed, false);
        }
    }

    /** As {@link #missing(BayCopy, LongFunction, Set, int, IntPredicate)}, every palette entry readable. */
    public static Missing missing(BayCopy copy, LongFunction<Cell> cell, Set<Long> ghosts, int room) {
        return missing(copy, cell, ghosts, room, index -> true);
    }

    /**
     * The copy's blocks the vessel lacks now that a ghost can stand for: an empty place, not a ghost already ({@code ghosts}), that reaches
     * a block of the vessel, touching one (or a place not loaded, as {@code Ghosts} judges) or through a ghost, or through other such
     * places, as a ghost must or {@code Ghosts} drops it as cut off. Those reaching nothing (a piece that broke off far from what is left,
     * across empty places the copy never held) are left out, and are not owed; so are places not loaded, and those whose block a contraption
     * aboard is moving. In order out from the hull, at
     * most {@code room}: the rest are owed. A block whose palette entry can't be read now ({@code readable} false for its index: its mod
     * is gone) is left out and kept in the copy: its ghost could not be filled, and would make the vessel look damaged at every hold.
     *
     * <p>When the vessel holds fewer of the copied blocks than it lacks (empty, no ghost), nothing is marked and {@code split} is set: Sable
     * keeps a vessel's id on whichever part it likes when it splits (measured 2026-11-19), so this may be a scrap piece that kept it, and
     * marking the whole ship's blocks on it would be wrong.
     */
    public static Missing missing(BayCopy copy, LongFunction<Cell> cell, Set<Long> ghosts, int room, IntPredicate readable) {
        Map<Long, Integer> open = new HashMap<>();
        int held = 0;
        for (int i = 0; i < copy.places.length; i++) {
            long place = copy.places[i];
            if (ghosts.contains(place)) {
                continue;
            }
            // A place not loaded is not judged now, and not owed either: a chunk that never loads again would hold the copy forever.
            Cell now = cell.apply(place);
            if (now == Cell.EMPTY && readable.test(copy.states[i])) {
                open.put(place, i);
            } else if (now == Cell.BLOCK) {
                held++;
            }
        }
        if (open.isEmpty()) {
            return new Missing(List.of(), false);
        }
        if (held < open.size()) {
            return new Missing(List.of(), false, true);
        }
        List<Integer> reached = new ArrayList<>();
        Set<Long> seen = new java.util.HashSet<>();
        ArrayDeque<Long> next = new ArrayDeque<>();
        // In the copy's order, so the walk is the same for the same vessel: the open places touching the hull, a ghost or the unknown.
        for (int i = 0; i < copy.places.length; i++) {
            long place = copy.places[i];
            if (open.containsKey(place) && !seen.contains(place) && touches(place, cell, ghosts)) {
                seen.add(place);
                next.add(place);
            }
        }
        while (!next.isEmpty()) {
            long place = next.poll();
            reached.add(open.get(place));
            BlockPos pos = BlockPos.of(place);
            for (Direction side : Direction.values()) {
                long beside = pos.relative(side).asLong();
                if (open.containsKey(beside) && seen.add(beside)) {
                    next.add(beside);
                }
            }
        }
        int most = Math.max(0, room);
        if (reached.size() > most) {
            return new Missing(Collections.unmodifiableList(new ArrayList<>(reached.subList(0, most))), true);
        }
        return new Missing(Collections.unmodifiableList(reached), false);
    }

    private static boolean touches(long place, LongFunction<Cell> cell, Set<Long> ghosts) {
        BlockPos pos = BlockPos.of(place);
        for (Direction side : Direction.values()) {
            long beside = pos.relative(side).asLong();
            if (ghosts.contains(beside)) {
                return true;
            }
            Cell there = cell.apply(beside);
            if (there == Cell.BLOCK || there == Cell.UNLOADED) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof BayCopy that && java.util.Arrays.equals(places, that.places) && java.util.Arrays.equals(states, that.states)
                && palette.equals(that.palette) && savedAt == that.savedAt && owed == that.owed && data.equals(that.data);
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(java.util.Arrays.hashCode(places), java.util.Arrays.hashCode(states), palette, savedAt, owed, data);
    }

    @Override
    public String toString() {
        return "BayCopy[" + places.length + " blocks, " + palette.size() + " states, " + data.size() + " with data, saved at " + savedAt + (owed ? ", owed" : "") + "]";
    }
}
