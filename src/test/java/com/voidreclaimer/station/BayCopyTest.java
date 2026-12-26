package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.LongFunction;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;

/** The Repair Bay's saved copy (bay-copy): the format both ways, its tolerant load, and the diff that turns what a vessel lacks into ghosts. */
class BayCopyTest {
    private static final UUID A = new UUID(0, 1);
    private static final UUID B = new UUID(0, 2);

    private static CompoundTag state(String name) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Name", name);
        return tag;
    }

    private static long at(int x) {
        return new BlockPos(x, 64, 0).asLong();
    }

    /** A copy of a row of blocks along x, in the order given. */
    private static BayCopy row(int... xs) {
        Map<Long, CompoundTag> blocks = new LinkedHashMap<>();
        for (int x : xs) {
            blocks.put(at(x), state("minecraft:iron_block"));
        }
        return BayCopy.of(blocks, 100);
    }

    private static int indexOf(BayCopy copy, int x) {
        for (int i = 0; i < copy.size(); i++) {
            if (copy.places()[i] == at(x)) {
                return i;
            }
        }
        throw new AssertionError("no block at " + x);
    }

    @Test
    void aCopyComesBackAsItWasSavedWithOneEntryAState() {
        Map<Long, CompoundTag> blocks = new LinkedHashMap<>();
        blocks.put(at(0), state("minecraft:iron_block"));
        blocks.put(at(1), state("minecraft:glass"));
        blocks.put(at(2), state("minecraft:iron_block"));
        BayCopy copy = BayCopy.of(blocks, 1234).owing(true);
        assertEquals(2, copy.palette().size(), "equal states share one palette entry");
        ListTag list = new ListTag();
        list.add(copy.save(A));
        Map<UUID, BayCopy> back = BayCopy.load(list);
        assertEquals(Map.of(A, copy), back);
        assertEquals("minecraft:glass", back.get(A).state(1).getString("Name"));
        assertEquals(1234, back.get(A).savedAt());
        assertTrue(back.get(A).owed());
    }

    @Test
    void aBlocksDataComesBackWithItsPlaceAndDataForAPlaceNotHeldIsDropped() {
        CompoundTag sign = new CompoundTag();
        sign.putString("text", "VR");
        BayCopy copy = row(0, 1, 2).withData(Map.of(at(1), sign));
        assertEquals(sign, copy.data(indexOf(copy, 1)));
        assertEquals(null, copy.data(indexOf(copy, 0)), "a block with no data has none");
        copy.data(indexOf(copy, 1)).putString("text", "changed");
        assertEquals("VR", copy.data(indexOf(copy, 1)).getString("text"), "data is handed out as a copy");
        ListTag list = new ListTag();
        CompoundTag saved = copy.save(A);
        CompoundTag stray = new CompoundTag();
        stray.putLong("place", at(9));
        stray.put("tag", sign.copy());
        saved.getList("data", net.minecraft.nbt.Tag.TAG_COMPOUND).add(stray);
        list.add(saved);
        BayCopy back = BayCopy.load(list).get(A);
        assertEquals(copy, back, "the data at a place the copy holds comes back; the stray at x 9 is dropped");
        assertEquals("VR", back.data(indexOf(back, 1)).getString("text"));
        assertFalse(row(0, 1, 2).save(A).contains("data"), "a copy with no block data writes no list");
    }

    @Test
    void aLoadKeepsAStateItCantReadAndDropsOnlyWhatItCantPlace() {
        CompoundTag gone = state("gone_mod:hull");
        CompoundTag properties = new CompoundTag();
        properties.putString("facing", "north");
        gone.put("Properties", properties);
        Map<Long, CompoundTag> blocks = new LinkedHashMap<>();
        blocks.put(at(0), state("minecraft:iron_block"));
        blocks.put(at(1), gone);
        ListTag list = new ListTag();
        // A good entry, with a block whose mod is gone.
        list.add(BayCopy.of(blocks, 7).save(A));
        // No vessel: skipped.
        CompoundTag noVessel = BayCopy.of(blocks, 7).save(B);
        noVessel.remove("vessel");
        list.add(noVessel);
        // Places and states that differ in number: which block goes where can't be told, so it is dropped.
        UUID broken = new UUID(0, 3);
        CompoundTag uneven = BayCopy.of(blocks, 7).save(broken);
        uneven.putIntArray("states", new int[] {0});
        list.add(uneven);
        // One block pointing past the palette: that block alone is dropped.
        UUID past = new UUID(0, 4);
        CompoundTag pastPalette = BayCopy.of(blocks, 7).save(past);
        pastPalette.putIntArray("states", new int[] {0, 5});
        list.add(pastPalette);
        Map<UUID, BayCopy> back = BayCopy.load(list);
        assertEquals(Set.of(A, past), back.keySet());
        assertEquals(gone, back.get(A).state(1), "a block no mod here knows is kept whole as saved");
        ListTag again = new ListTag();
        again.add(back.get(A).save(A));
        assertEquals(back.get(A), BayCopy.load(again).get(A), "and written back unchanged");
        assertEquals(1, back.get(past).size());
        assertEquals(at(0), back.get(past).places()[0]);
    }

    /** The hull holds x 0 to 2; anything else the copy names is empty unless {@code cells} says otherwise. */
    private static LongFunction<BayCopy.Cell> hull(Map<Long, BayCopy.Cell> cells) {
        return place -> cells.getOrDefault(place, BlockPos.of(place).getX() >= 0 && BlockPos.of(place).getX() <= 2
                && BlockPos.of(place).getY() == 64 && BlockPos.of(place).getZ() == 0 ? BayCopy.Cell.BLOCK : BayCopy.Cell.EMPTY);
    }

    @Test
    void whatBrokeOffComesBackNearestTheHullFirstAndAGhostIsNotDoubled() {
        // The copy names its far end first: the diff still goes out from the hull.
        BayCopy copy = row(5, 4, 3, 2, 1, 0);
        BayCopy.Missing missing = BayCopy.missing(copy, hull(Map.of()), Set.of(), 100);
        assertEquals(List.of(indexOf(copy, 3), indexOf(copy, 4), indexOf(copy, 5)), missing.blocks());
        assertFalse(missing.owed());
        // A ghost already at 3: it is reached through, and not left again.
        missing = BayCopy.missing(copy, hull(Map.of()), Set.of(at(3)), 100);
        assertEquals(List.of(indexOf(copy, 4), indexOf(copy, 5)), missing.blocks());
    }

    @Test
    void aPlaceReachingNothingIsLeftOutAndNotOwed() {
        // 9 is in the copy, 6 to 8 are not: a ghost at 9 would hang from nothing, and Ghosts would drop it.
        BayCopy copy = row(0, 1, 2, 3, 9);
        BayCopy.Missing missing = BayCopy.missing(copy, hull(Map.of()), Set.of(), 100);
        assertEquals(List.of(indexOf(copy, 3)), missing.blocks());
        assertFalse(missing.owed());
    }

    @Test
    void whatTheGhostsHaveNoRoomForIsOwed() {
        BayCopy copy = row(0, 1, 2, 3, 4, 5);
        BayCopy.Missing missing = BayCopy.missing(copy, hull(Map.of()), Set.of(), 2);
        assertEquals(List.of(indexOf(copy, 3), indexOf(copy, 4)), missing.blocks());
        assertTrue(missing.owed());
        missing = BayCopy.missing(copy, hull(Map.of()), Set.of(), 0);
        assertEquals(List.of(), missing.blocks());
        assertTrue(missing.owed());
    }

    @Test
    void aPlaceNotLoadedOrNoLongerTheVesselsIsLeftOutAndNotOwed() {
        BayCopy copy = row(0, 1, 2, 3, 4);
        BayCopy.Missing missing = BayCopy.missing(copy, hull(Map.of(at(4), BayCopy.Cell.UNLOADED)), Set.of(), 100);
        assertEquals(List.of(indexOf(copy, 3)), missing.blocks());
        assertFalse(missing.owed(), "a place not loaded is not judged, and owing it could keep the copy from being taken again for good");
        missing = BayCopy.missing(copy, hull(Map.of(at(4), BayCopy.Cell.NOT_ITS)), Set.of(), 100);
        assertEquals(List.of(indexOf(copy, 3)), missing.blocks());
        assertFalse(missing.owed(), "a place in a chunk the vessel no longer holds could never be put back");
        // A place beside one not loaded counts as reaching, as Ghosts judges it.
        missing = BayCopy.missing(row(0, 1, 2, 7), hull(Map.of(at(6), BayCopy.Cell.UNLOADED)), Set.of(), 100);
        assertEquals(1, missing.blocks().size());
    }

    @Test
    void aBlockAContraptionIsMovingIsNotLackedAndDoesNotCountAsASplit() {
        BayCopy copy = row(0, 1, 2, 3, 4, 5, 6);
        Map<Long, BayCopy.Cell> now = new LinkedHashMap<>(Map.of(at(0), BayCopy.Cell.BLOCK, at(1), BayCopy.Cell.BLOCK, at(2), BayCopy.Cell.EMPTY));
        for (int i = 3; i < 7; i++) {
            now.put(at(i), BayCopy.Cell.MOVING);
        }
        BayCopy.Missing missing = BayCopy.missing(copy, hull(now), Set.of(), 100);
        assertEquals(List.of(2), missing.blocks());
        assertFalse(missing.split() || missing.owed(), "the turning blocks counted as lost: " + missing);
    }

    @Test
    void aCopyTakenAgainKeepsTheOldCopysBlocksThatAreMoving() {
        BayCopy old = row(0, 1, 2, 3);
        // 1 is turning on a bearing; 2 was taken away by the builder; 3 is turning too, and another block stands in its place.
        BayCopy kept = BayCopy.keeping(row(0, 3), old, index -> true, Set.of(at(1), at(3)));
        assertEquals(3, kept.size(), "the turning block is kept, the one taken away is not: " + kept);
        assertEquals(at(1), kept.places()[2]);
    }

    @Test
    void anUndamagedVesselLacksNothing() {
        BayCopy copy = row(0, 1, 2);
        BayCopy.Missing missing = BayCopy.missing(copy, hull(Map.of()), Set.of(), 100);
        assertEquals(List.of(), missing.blocks());
        assertFalse(missing.owed());
    }

    @Test
    void aVesselHoldingLessOfTheCopyThanItLacksIsASplitAndNothingIsMarked() {
        // The hull holds 0 to 2 of a ten-block copy: a scrap piece that kept the ship's id, not a ship that lost seven blocks.
        BayCopy copy = row(0, 1, 2, 3, 4, 5, 6, 7, 8, 9);
        BayCopy.Missing missing = BayCopy.missing(copy, hull(Map.of()), Set.of(), 100);
        assertTrue(missing.split());
        assertEquals(List.of(), missing.blocks());
        assertFalse(missing.owed());
        // As many held as lacking is still the ship.
        assertFalse(BayCopy.missing(row(0, 1, 2, 3, 4, 5), hull(Map.of()), Set.of(), 100).split());
    }

    /** A row of iron along x, but the block at {@code gone} is of a mod that is gone. */
    private static BayCopy rowWithGone(int gone, int... xs) {
        Map<Long, CompoundTag> blocks = new LinkedHashMap<>();
        for (int x : xs) {
            blocks.put(at(x), state(x == gone ? "gone_mod:hull" : "minecraft:iron_block"));
        }
        return BayCopy.of(blocks, 100);
    }

    private static boolean known(BayCopy copy, int index) {
        return !copy.palette().get(index).getString("Name").startsWith("gone_mod");
    }

    @Test
    void aBlockWhoseModIsGoneIsNotMarked() {
        BayCopy copy = rowWithGone(4, 0, 1, 2, 3, 4);
        BayCopy.Missing missing = BayCopy.missing(copy, hull(Map.of()), Set.of(), 100, index -> known(copy, index));
        assertEquals(List.of(indexOf(copy, 3)), missing.blocks());
        assertFalse(missing.owed());
    }

    @Test
    void aCopyTakenAgainKeepsTheOldCopysBlocksWhoseModIsGone() {
        // The old copy had 0 to 2, 1 and 2 of a gone mod; with the mod gone they read as air, so the fresh copy holds only 0 (and 5, new).
        Map<Long, CompoundTag> oldBlocks = new LinkedHashMap<>();
        oldBlocks.put(at(0), state("minecraft:iron_block"));
        oldBlocks.put(at(1), state("gone_mod:hull"));
        oldBlocks.put(at(2), state("gone_mod:hull"));
        oldBlocks.put(at(3), state("minecraft:glass"));
        BayCopy old = BayCopy.of(oldBlocks, 50);
        BayCopy fresh = row(0, 5);
        BayCopy kept = BayCopy.keeping(fresh, old, index -> known(old, index), Set.of());
        assertEquals(4, kept.size(), "the gone mod's two blocks are carried over, the glass taken away since is not: " + kept);
        assertEquals(at(1), kept.places()[2]);
        assertEquals(state("gone_mod:hull"), kept.state(2));
        assertEquals(state("gone_mod:hull"), kept.state(3));
        assertEquals(2, kept.palette().size(), "the gone block's entry is carried once");
        assertEquals(fresh.savedAt(), kept.savedAt());
        assertEquals(fresh, BayCopy.keeping(fresh, null, index -> true, Set.of()));
        // A place the fresh copy holds again is not doubled.
        BayCopy back = BayCopy.keeping(row(0, 1, 2), old, index -> known(old, index), Set.of());
        assertEquals(3, back.size());
    }

    private static final String IRON = "minecraft:iron_block";
    private static final long PISTON = at(0);

    private static BayCopy follow(BayCopy copy, Long2ObjectMap<BayCopy.Landing> landings, UnaryOperator<CompoundTag> turned, BayCopy.Piston piston) {
        return copy.followed(landings, turned, piston, (from, to) -> {});
    }

    /** Landings of iron, each {from, to} along x. */
    private static Long2ObjectMap<BayCopy.Landing> iron(int[]... moves) {
        Long2ObjectMap<BayCopy.Landing> landings = new Long2ObjectOpenHashMap<>();
        for (int[] move : moves) {
            landings.put(at(move[0]), new BayCopy.Landing(at(move[1]), IRON));
        }
        return landings;
    }

    /** What a copy holds, by place along x; fails when a place is in it twice. */
    private static Map<Integer, String> held(BayCopy copy) {
        Map<Integer, String> out = new TreeMap<>();
        for (int i = 0; i < copy.size(); i++) {
            assertNull(out.put(copy.place(i).getX(), copy.state(i).getString("Name")), "a place is in the copy twice: " + copy.place(i));
        }
        return out;
    }

    private static BayCopy of(Map<Integer, String> blocks) {
        Map<Long, CompoundTag> at = new LinkedHashMap<>();
        blocks.forEach((x, name) -> at.put(at(x), state(name)));
        return BayCopy.of(at, 100);
    }

    /** The piston at 0: what was in it, a {@code out}, stands at {@code outAt} now, and its own state is {@code rest}. */
    private static BayCopy.Piston piston(int outAt, String out, String rest) {
        return new BayCopy.Piston(PISTON, at(outAt), state(out), saved -> saved.getString("Name").startsWith("piston") ? state(rest) : null);
    }

    @Test
    void aDoorThatSlidOverItsOwnCellsIsWhereItLanded() {
        // 3 to 5 slide by one: 4 and 5 are left by one block and taken by the next.
        BayCopy copy = row(0, 3, 4, 5).owing(true);
        BayCopy now = follow(copy, iron(new int[] {3, 4}, new int[] {4, 5}, new int[] {5, 6}), UnaryOperator.identity(), null);
        assertEquals(Set.of(0, 4, 5, 6), held(now).keySet());
        assertEquals(copy.savedAt(), now.savedAt());
        assertTrue(now.owed());
    }

    @Test
    void aCopyNothingMovedInIsTheSameOne() {
        BayCopy copy = of(Map.of(0, IRON, 1, "minecraft:glass"));
        assertSame(copy, follow(copy, iron(new int[] {7, 8}), UnaryOperator.identity(), null), "no copied block moved");
        assertSame(copy, follow(copy, iron(new int[] {1, 2}), UnaryOperator.identity(), null), "the copy has another block there");
        assertSame(copy, follow(copy, iron(new int[] {0, 0}), UnaryOperator.identity(), null), "it landed where it was");
        assertSame(copy, follow(copy, iron(), UnaryOperator.identity(), piston(1, "head", "piston_out")), "the copy has no piston there");
    }

    @Test
    void aBlockLandingOnACopiedOneThatDidNotMoveTakesItsPlace() {
        BayCopy copy = of(Map.of(1, IRON, 2, "minecraft:glass", 3, "minecraft:glass"))
                .withData(Map.of(at(2), state("glass_data"), at(3), state("kept_data")));
        BayCopy now = follow(copy, iron(new int[] {1, 2}), UnaryOperator.identity(), null);
        assertEquals(Map.of(2, IRON, 3, "minecraft:glass"), held(now));
        assertEquals(Map.of(at(3), state("kept_data")), now.data(), "the glass's data went with it");
    }

    @Test
    void aMovedBlocksDataGoesWithIt() {
        BayCopy copy = row(0, 1, 2).withData(Map.of(at(0), state("still"), at(1), state("first"), at(2), state("second")));
        BayCopy now = follow(copy, iron(new int[] {1, 2}, new int[] {2, 3}), UnaryOperator.identity(), null);
        assertEquals(Map.of(at(0), state("still"), at(2), state("first"), at(3), state("second")), now.data());
    }

    @Test
    void aBlockOfAGoneModIsKeptAsSaved() {
        BayCopy copy = rowWithGone(2, 0, 1, 2);
        BayCopy now = follow(copy, iron(new int[] {1, 5}, new int[] {2, 6}), saved -> {
            assertEquals(IRON, saved.getString("Name"), "only a block that moved is read");
            return saved;
        }, null);
        assertEquals(Map.of(0, IRON, 2, "gone_mod:hull", 5, IRON), held(now));
    }

    @Test
    void aDoorTurnedForEverLeavesNoNewStates() {
        BayCopy copy = of(Map.of(0, "minecraft:glass", 1, IRON));
        UnaryOperator<CompoundTag> quarter = saved -> {
            saved.putInt("turn", (saved.getInt("turn") + 1) % 4);
            return saved;
        };
        for (int i = 0; i < 1001; i++) {
            copy = follow(copy, iron(new int[] {1, 1}), quarter, null);
        }
        assertEquals(1, copy.state(indexOf(copy, 1)).getInt("turn"), "250 times round and a quarter");
        assertTrue(copy.palette().size() <= 6, "glass, iron as saved and its four turns: " + copy.palette());
        assertEquals("minecraft:glass", held(copy).get(0));
    }

    @Test
    void aPistonsHeadComesOutOfItAndGoesBackIn() {
        // The piston at 0 with a pole behind it, pulled in, and the block it pushes.
        BayCopy in = of(Map.of(-1, "pole", 0, "piston_in", 1, IRON));
        Long2ObjectMap<BayCopy.Landing> pushed = iron(new int[] {1, 2});
        pushed.put(at(-1), new BayCopy.Landing(at(0), "pole"));
        BayCopy out = follow(in, pushed, UnaryOperator.identity(), piston(1, "head", "piston_out"));
        assertEquals(Map.of(0, "piston_out", 1, "head", 2, IRON), held(out), "the pole is inside it now and the head is out");

        Long2ObjectMap<BayCopy.Landing> pulled = iron(new int[] {2, 1});
        pulled.put(at(1), new BayCopy.Landing(at(0), "head"));
        BayCopy back = follow(out, pulled, UnaryOperator.identity(), piston(-1, "pole", "piston_in"));
        assertEquals(held(in), held(back));

        int states = back.palette().size();
        for (int i = 0; i < 1000; i++) {
            back = follow(back, pushed, UnaryOperator.identity(), piston(1, "head", "piston_out"));
            back = follow(back, pulled, UnaryOperator.identity(), piston(-1, "pole", "piston_in"));
        }
        assertEquals(states, back.palette().size(), "a door that opens and closes for ever adds no state");
        assertEquals(held(in), held(back));
    }

    @Test
    void whatMovedIsToldAndAMissingBlockGoesAlongWhateverItIs() {
        BayCopy copy = of(Map.of(0, "pole", 1, "piston_in", 3, IRON, 4, "minecraft:glass", 5, "minecraft:glass"));
        Long2ObjectMap<BayCopy.Landing> landings = iron(new int[] {3, 6}, new int[] {5, 8});
        landings.put(at(4), new BayCopy.Landing(at(7), null));
        Map<Long, Long> moved = new LinkedHashMap<>();
        BayCopy now = copy.followed(landings, UnaryOperator.identity(), null, moved::put);
        assertEquals(Map.of(0, "pole", 1, "piston_in", 5, "minecraft:glass", 6, IRON, 7, "minecraft:glass"), held(now));
        assertEquals(Map.of(at(3), at(6), at(4), at(7)), moved, "the glass at 5 is no iron: it did not move");
    }
}
