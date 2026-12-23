package com.voidreclaimer.replicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.api.milestone.MilestoneContext;
import com.voidreclaimer.api.milestone.MilestoneCriterion;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustKinds;
import java.util.Optional;
import net.minecraft.resources.ResourceKey;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;

class ReplicatorLogicTest {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "replicator/test");
    private static final ReplicatorRecipe RECIPE = new ReplicatorRecipe(new ItemStack(Items.STONE, 8),
            DustCost.of(2, 8, 0, 0), 3, ReplicatorCategories.BLOCKS, Milestones.AWAKENING);
    private static final ReplicatorData UNLOCKED = ReplicatorData.EMPTY.withUnlocked(Milestones.AWAKENING);
    private static final DustData RICH = DustData.of(10, 10, 0, 0);

    @Test
    void missingItemsAreRefusedAfterDustAndChangeNothing() {
        var refused = ReplicatorLogic.queue(UNLOCKED, RICH, ID, RECIPE, null, java.util.Optional.empty());
        assertEquals(ReplicatorLogic.QueueResult.NOT_ENOUGH_ITEMS, refused.result());
        assertEquals(UNLOCKED, refused.data());
        assertEquals(RICH, refused.dust());
        assertEquals(ReplicatorLogic.QueueResult.NOT_ENOUGH_DUST, ReplicatorLogic.queue(UNLOCKED, DustData.of(0, 0, 0, 0), ID, RECIPE, null, java.util.Optional.empty()).result());
    }

    private static ReplicatorData queueOf(String... names) {
        ReplicatorData data = UNLOCKED;
        DustData dust = DustData.of(100, 100, 0, 0);
        for (String name : names) {
            ReplicatorLogic.Queued q = ReplicatorLogic.queue(data, dust, ResourceLocation.fromNamespaceAndPath("void_reclaimer", "replicator/" + name), RECIPE);
            data = q.data();
            dust = q.dust();
        }
        return data;
    }

    private static List<String> order(ReplicatorData data) {
        return data.jobs().stream().map(j -> j.recipe().getPath().substring("replicator/".length())).toList();
    }

    @Test
    void reorderMovesAWaitingJobAndNeverTheRunningOne() {
        ReplicatorData data = queueOf("a", "b", "c", "d");
        assertEquals(List.of("a", "d", "b", "c"), order(ReplicatorLogic.reorder(data, 3, 1)));
        assertEquals(List.of("a", "c", "b", "d"), order(ReplicatorLogic.reorder(data, 1, 2)));
        assertEquals(List.of("a", "c", "d", "b"), order(ReplicatorLogic.reorder(data, 1, 99)), "targets clamp to the end of the queue");
        assertEquals(List.of("a", "d", "b", "c"), order(ReplicatorLogic.reorder(data, 3, 0)), "nothing goes in front of the running job");
    }

    @Test
    void invalidOrUselessMovesChangeNothing() {
        ReplicatorData data = queueOf("a", "b", "c");
        assertSame(data, ReplicatorLogic.reorder(data, 0, 2), "the running job stays put");
        assertSame(data, ReplicatorLogic.reorder(data, -1, 1));
        assertSame(data, ReplicatorLogic.reorder(data, 3, 1), "out of range");
        assertSame(data, ReplicatorLogic.reorder(data, 1, 1), "same place");
    }

    private static ResourceLocation recipe(String name) {
        return ResourceLocation.fromNamespaceAndPath("void_reclaimer", "replicator/" + name);
    }

    private static ReplicatorJob job(String name) {
        return new ReplicatorJob(recipe(name), List.of(), DustCost.NONE, List.of(), Optional.empty(), 0, 1);
    }

    @Test
    void everyQueuedJobHasItsOwnId() {
        ReplicatorData data = queueOf("a", "b", "c");
        List<Integer> ids = data.jobs().stream().map(ReplicatorJob::id).toList();
        assertEquals(3, ids.stream().distinct().count(), "ids: " + ids);
        assertFalse(ids.contains(ReplicatorJob.NO_ID), "ids: " + ids);
        // The number the game draws may be one the queue holds already: the new job still gets its own.
        int held = data.jobs().get(1).id();
        ReplicatorData more = ReplicatorLogic.queue(data, DustData.of(100, 100, 0, 0), ID, RECIPE, List.of(), Optional.empty(), held).data();
        assertEquals(4, more.jobs().stream().mapToInt(ReplicatorJob::id).distinct().count(), "ids: " + more.jobs().stream().map(ReplicatorJob::id).toList());
        assertEquals(data.jobs().get(0).id(), ReplicatorLogic.tick(more, true).data().jobs().get(0).id(), "a tick of work changed the job's id");
    }

    @Test
    void aFreshIdSkipsNoIdAndTakenIds() {
        assertEquals(1, ReplicatorLogic.freshId(List.of(), ReplicatorJob.NO_ID));
        assertEquals(5, ReplicatorLogic.freshId(List.of(), 5));
        List<ReplicatorJob> jobs = List.of(job("a").withId(5), job("b").withId(6), job("c").withId(-1));
        assertEquals(7, ReplicatorLogic.freshId(jobs, 5));
        assertEquals(1, ReplicatorLogic.freshId(jobs, -1), "-1 is taken and 0 is no id");
        assertEquals(Integer.MIN_VALUE, ReplicatorLogic.freshId(List.of(job("d").withId(Integer.MAX_VALUE)), Integer.MAX_VALUE), "it wraps");
    }

    @Test
    void aClickNamesItsJobByIdWhereverItIsAndAnOldJobByPlaceAndRecipe() {
        List<ReplicatorJob> jobs = List.of(job("a").withId(10), job("b").withId(20), job("b").withId(30));
        assertEquals(2, ReplicatorLogic.named(jobs, 0, recipe("b"), 30), "by id, wherever the job is now");
        assertEquals(-1, ReplicatorLogic.named(jobs, 1, recipe("b"), 40), "an id no job has names nothing, not the job at its place");
        assertEquals(-1, ReplicatorLogic.named(jobs, 1, recipe("b"), ReplicatorJob.NO_ID), "a click with no id never names a job that has one");
        List<ReplicatorJob> old = List.of(job("a"), job("b"), job("b"));
        assertEquals(1, ReplicatorLogic.named(old, 1, recipe("b"), ReplicatorJob.NO_ID), "a job saved before ids, by its place and recipe");
        assertEquals(-1, ReplicatorLogic.named(old, 0, recipe("b"), ReplicatorJob.NO_ID), "another recipe at that place");
        assertEquals(-1, ReplicatorLogic.named(old, 3, recipe("b"), ReplicatorJob.NO_ID), "past the end");
        assertEquals(-1, ReplicatorLogic.named(old, -1, recipe("b"), ReplicatorJob.NO_ID), "before the start");
        assertEquals(-1, ReplicatorLogic.named(old, 1, recipe("b"), 20), "a click with an id never names a job saved without one");
        assertEquals(-1, ReplicatorLogic.named(jobs, 2, recipe("a"), 30), "an id whose job makes something else names nothing");
    }

    @Test
    void jobsSavedWithOneIdAreToldApartAsTheyLoad() {
        // L132: two jobs saved with one id (an edited or damaged save) both answer to it, and a cancel or move would name the first.
        ReplicatorData loaded = ReplicatorData.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
                {"jobs": [{"recipe": "void_reclaimer:replicator/a", "id": 7}, {"recipe": "void_reclaimer:replicator/a", "id": 7},
                          {"recipe": "void_reclaimer:replicator/b", "id": 1}, {"recipe": "void_reclaimer:replicator/c", "id": 2},
                          {"recipe": "void_reclaimer:replicator/d"}, {"recipe": "void_reclaimer:replicator/d"}]}""")).getOrThrow();
        assertEquals(List.of(recipe("a"), recipe("a"), recipe("b"), recipe("c"), recipe("d"), recipe("d")),
                loaded.jobs().stream().map(ReplicatorJob::recipe).toList(), "every job is kept, in its place");
        assertEquals(List.of(7, 3, 1, 2, ReplicatorJob.NO_ID, ReplicatorJob.NO_ID), ids(loaded),
                "the second 7 gets the first id no job has, a later job's too; jobs saved before ids keep none");
        assertEquals(1, ReplicatorLogic.named(loaded.jobs(), 1, recipe("a"), 3), "a click names the second job by its new id");
        List<ReplicatorJob> apart = List.of(job("a").withId(5), job("b").withId(6), job("c"));
        assertEquals(apart, ReplicatorLogic.distinctIds(apart), "a queue whose ids are its own is left as it is");
    }

    @Test
    void theLoadSaysEachJobGivenANewIdAndNothingForAQueueLeftAsItIs() {
        List<ReplicatorJob> saved = List.of(job("a").withId(7), job("a").withId(7), job("b").withId(1), job("c").withId(1), job("d"), job("d"));
        assertEquals(List.of(
                "job 2 (void_reclaimer:replicator/a) was saved with id 7, which job 1 has too: now 2",
                "job 4 (void_reclaimer:replicator/c) was saved with id 1, which job 3 has too: now 3"),
                ReplicatorLogic.mendedLines(saved, ReplicatorLogic.distinctIds(saved)));
        List<ReplicatorJob> apart = List.of(job("a").withId(5), job("b").withId(6), job("c"), job("c"));
        assertEquals(List.of(), ReplicatorLogic.mendedLines(apart, ReplicatorLogic.distinctIds(apart)), "ids of its own, or none, say nothing");
    }

    @Test
    void aDragThatSpansASyncCountsTheQueueMovingOnce() {
        ReplicatorJob a = job("a").withId(1), b = job("b").withId(2), c = job("c").withId(3), d = job("d").withId(4), e = job("e").withId(5);
        // The player grabs C at 2 in [A,B,C,D,E]; A finishes during the drag, so the screen holds [B,C,D,E] when C is dropped below E (3).
        List<ReplicatorJob> now = List.of(b, c, d, e);
        int from = ReplicatorLogic.dragged(now, 2, c, 3);
        assertEquals(1, from, "sent from where C is now, not where the drag began");
        assertEquals(List.of(2, 4, 5, 3), ids(ReplicatorLogic.moveNamed(UNLOCKED.withJobs(now), from, 3, c.recipe(), c.id())), "C goes below E");
        assertEquals(-1, ReplicatorLogic.dragged(now, 3, d, 2), "D, grabbed at 3, dropped on its own row (2 now): nothing to send");
        assertEquals(-1, ReplicatorLogic.dragged(now, 1, a, 2), "a job that has gone sends nothing");
        assertEquals(-1, ReplicatorLogic.dragged(List.of(c, d, e), 2, c, 2), "a job that is running now sends nothing");
        // A move on its way while the server's queue moves on: D, sent from 2 to 3 in [B,C,D,E], lands after B finished.
        assertEquals(List.of(3, 5, 4), ids(ReplicatorLogic.moveNamed(UNLOCKED.withJobs(List.of(c, d, e)), 2, 3, d.recipe(), d.id())),
                "D still goes last");
        assertEquals(List.of(2, 4, 5, 3), ids(ReplicatorLogic.moveNamed(UNLOCKED.withJobs(now), 0, Integer.MAX_VALUE, c.recipe(), c.id())),
                "a far target means last, and never wraps round");
        // A job saved before ids: by its place and recipe, so a queue that moved on ends the drag.
        List<ReplicatorJob> old = List.of(job("a"), job("b"), job("c"));
        assertEquals(1, ReplicatorLogic.dragged(old, 1, job("b"), 2), "an old job where the drag began");
        assertEquals(-1, ReplicatorLogic.dragged(List.of(job("b"), job("c")), 1, job("b"), 1), "an old job whose queue moved on");
    }

    @Test
    void aJobWhoseResultsAreFromAGoneModWaitsBehindTheOthers() {
        ReplicatorJob waiting = goneJob("gone").withId(1);
        ReplicatorJob ready = ReplicatorLogic.queue(UNLOCKED, RICH, ID, RECIPE).data().current().withId(2);
        ReplicatorJob next = ready.withId(3);
        assertTrue(waiting.waitsForMod() && waiting.unreadable(), "a gone mod's results: it waits");
        assertFalse(ready.waitsForMod(), "a job that makes something doesn't wait");
        assertFalse(job("nothing").waitsForMod(), "a job that makes nothing at all doesn't wait: it is given back (Replicator)");

        ReplicatorLogic.Tick tick = ReplicatorLogic.tick(UNLOCKED.withJobs(List.of(waiting, ready, next)), true);
        assertEquals(List.of(2, 3, 1), ids(tick.data()), "it goes behind the jobs that can be made, which keep their order");
        assertFalse(tick.worked(), "no work is spent on the tick it moves");
        assertTrue(tick.finished().isEmpty(), "it makes nothing");
        assertEquals(List.of(2, 3, 1), ids(ReplicatorLogic.tick(tick.data(), true).data()), "the next tick works the job in front");

        ReplicatorJob also = goneJob("gone2").withId(4);
        assertEquals(List.of(2, 1, 4), ids(ReplicatorLogic.waitBehind(UNLOCKED.withJobs(List.of(waiting, ready, also)))), "two waiting keep their order");
        ReplicatorData alone = UNLOCKED.withJobs(List.of(waiting, also));
        assertSame(alone, ReplicatorLogic.tick(alone, true).data(), "when every job waits, nothing moves");
        ReplicatorData behind = UNLOCKED.withJobs(List.of(ready, waiting));
        assertSame(behind, ReplicatorLogic.waitBehind(behind), "already behind: nothing moves");
    }

    /** A job whose one result is a gone mod's item, kept as saved. */
    private static ReplicatorJob goneJob(String name) {
        net.minecraft.nbt.CompoundTag gone = new net.minecraft.nbt.CompoundTag();
        gone.putString("id", "gone_mod:" + name);
        gone.putInt("count", 1);
        return new ReplicatorJob(recipe(name), List.of(), DustCost.NONE, List.of(), Optional.empty(), 0, 1, List.of(gone), List.of());
    }

    private static List<Integer> ids(ReplicatorData data) {
        return data.jobs().stream().map(ReplicatorJob::id).toList();
    }

    @Test
    void queuePaysDustUpFront() {
        ReplicatorLogic.Queued queued = ReplicatorLogic.queue(UNLOCKED, RICH, ID, RECIPE);
        assertEquals(ReplicatorLogic.QueueResult.QUEUED, queued.result());
        assertEquals(1, queued.data().jobs().size());
        assertEquals(DustData.of(8, 2, 0, 0), queued.dust());
        assertEquals(RECIPE.cost(), queued.data().jobs().get(0).paid());
    }

    @Test
    void queueRejections() {
        assertEquals(ReplicatorLogic.QueueResult.UNKNOWN_RECIPE, ReplicatorLogic.queue(UNLOCKED, RICH, ID, null).result());
        assertEquals(ReplicatorLogic.QueueResult.LOCKED, ReplicatorLogic.queue(ReplicatorData.EMPTY, RICH, ID, RECIPE).result());
        assertEquals(ReplicatorLogic.QueueResult.NOT_ENOUGH_DUST,
                ReplicatorLogic.queue(UNLOCKED, DustData.of(10, 7.9f, 0, 0), ID, RECIPE).result());

        ReplicatorData data = UNLOCKED;
        DustData dust = DustData.of(100, 100, 0, 0);
        for (int i = 0; i < ReplicatorData.MAX_JOBS; i++) {
            ReplicatorLogic.Queued queued = ReplicatorLogic.queue(data, dust, ID, RECIPE);
            data = queued.data();
            dust = queued.dust();
        }
        ReplicatorLogic.Queued full = ReplicatorLogic.queue(data, dust, ID, RECIPE);
        assertEquals(ReplicatorLogic.QueueResult.QUEUE_FULL, full.result());
        assertSame(dust, full.dust(), "rejected queue must not take dust");
    }

    @Test
    void cancelRefundsWithinCapacity() {
        ReplicatorLogic.Queued queued = ReplicatorLogic.queue(UNLOCKED, RICH, ID, RECIPE);
        ReplicatorLogic.Queued cancelled = ReplicatorLogic.cancel(queued.data(), queued.dust(), 0, 200f);
        assertTrue(cancelled.data().jobs().isEmpty());
        assertEquals(RICH, cancelled.dust());
        // A full reserve can't overflow past capacity on refund.
        ReplicatorLogic.Queued capped = ReplicatorLogic.cancel(queued.data(), DustData.of(9, 9, 0, 0), 0, 10f);
        assertEquals(DustData.of(10, 10, 0, 0), capped.dust());
        // Bad index changes nothing.
        assertSame(queued.data(), ReplicatorLogic.cancel(queued.data(), queued.dust(), 3, 200f).data());
    }

    @Test
    void anUnreadableJobMakesNothingAndSpendsNoWork() {
        ReplicatorJob unreadable = new ReplicatorJob(ID, List.of(), DustCost.of(2, 2, 0, 0), List.of(new ItemStack(Items.IRON_INGOT, 3)),
                Optional.empty(), 9, 10);
        assertTrue(unreadable.unreadable());
        ReplicatorData data = UNLOCKED.withJobs(List.of(unreadable));
        ReplicatorLogic.Tick tick = ReplicatorLogic.tick(data, true, 5);
        assertFalse(tick.worked(), "no work, no energy");
        assertTrue(tick.finished().isEmpty(), "nothing made");
        assertEquals(data, tick.data(), "it waits at the head to give back what it took");
        assertFalse(ReplicatorLogic.queue(UNLOCKED, RICH, ID, RECIPE).data().current().unreadable(), "a job that makes something is readable");
    }

    @Test
    void aStationsBonusMakesSeveralTicksOfProgressAtOnce() {
        ReplicatorData data = ReplicatorLogic.queue(UNLOCKED, RICH, ID, RECIPE).data();
        ReplicatorLogic.Tick boosted = ReplicatorLogic.tick(data, true, 2);
        assertTrue(boosted.worked());
        assertEquals(2, boosted.data().jobs().get(0).progress(), "two ticks of progress in one");
        ReplicatorLogic.Tick done = ReplicatorLogic.tick(boosted.data(), true, 5);
        assertEquals(1, done.finished().size(), "progress past the end finishes the job, nothing more");
        assertEquals(0, ReplicatorLogic.tick(data, false, 5).data().jobs().get(0).progress(), "no power, no bonus");
    }

    @Test
    void jobsRunOnlyWhenPoweredAndFinishInOrder() {
        ReplicatorData data = ReplicatorLogic.queue(UNLOCKED, RICH, ID, RECIPE).data();
        ReplicatorLogic.Tick unpowered = ReplicatorLogic.tick(data, false);
        assertFalse(unpowered.worked());
        assertEquals(0, unpowered.data().jobs().get(0).progress());

        ReplicatorLogic.Tick t1 = ReplicatorLogic.tick(data, true);
        ReplicatorLogic.Tick t2 = ReplicatorLogic.tick(t1.data(), true);
        assertTrue(t1.worked() && t2.worked());
        assertTrue(t2.finished().isEmpty());
        ReplicatorLogic.Tick t3 = ReplicatorLogic.tick(t2.data(), true);
        assertEquals(1, t3.finished().size());
        assertEquals(8, t3.finished().get(0).getCount());
        assertTrue(t3.finished().get(0).is(Items.STONE));
        assertTrue(t3.data().jobs().isEmpty());
        assertFalse(ReplicatorLogic.tick(t3.data(), true).worked(), "an empty queue does no work");
    }

    @Test
    void finishedJobWaitsWhileBufferIsFull() {
        List<ItemStack> buffer = new ArrayList<>();
        for (int i = 0; i < ReplicatorData.BUFFER_SLOTS; i++) {
            buffer.add(new ItemStack(Items.DIRT));
        }
        ReplicatorData data = ReplicatorLogic.queue(UNLOCKED, RICH, ID, RECIPE).data().withBuffer(buffer);
        for (int i = 0; i < 10; i++) {
            ReplicatorLogic.Tick tick = ReplicatorLogic.tick(data, true);
            assertTrue(tick.finished().isEmpty());
            data = tick.data();
        }
        assertEquals(1, data.jobs().size());
        assertTrue(data.jobs().get(0).isDone());
        // Once there's room it is delivered without more work or energy.
        ReplicatorLogic.Tick delivered = ReplicatorLogic.tick(data.withBuffer(List.of()), true);
        assertFalse(delivered.worked());
        assertEquals(8, delivered.finished().get(0).getCount());
    }

    @Test
    void kitsDeliverEveryPartAndNeedRoomForAll() {
        ReplicatorRecipe kit = new ReplicatorRecipe(List.of(new ItemStack(Items.STONE, 2), new ItemStack(Items.DIRT),
                new ItemStack(Items.GLASS)), DustCost.of(3, 0, 0, 0), 1, ReplicatorCategories.BLOCKS, Milestones.AWAKENING,
                Optional.empty());
        assertEquals(4, kit.totalCount());
        assertEquals(2, kit.count(Items.STONE));
        assertEquals(0, kit.count(Items.SAND));

        ReplicatorData queued = ReplicatorLogic.queue(UNLOCKED, RICH, ID, kit).data();
        ReplicatorLogic.Tick done = ReplicatorLogic.tick(queued, true);
        assertEquals(3, done.finished().size());
        assertTrue(done.finished().get(2).is(Items.GLASS));

        // Only two buffer slots free: the three-part kit waits rather than losing a part.
        List<ItemStack> buffer = new ArrayList<>();
        for (int i = 0; i < ReplicatorData.BUFFER_SLOTS - 2; i++) {
            buffer.add(new ItemStack(Items.DIRT));
        }
        ReplicatorLogic.Tick waiting = ReplicatorLogic.tick(queued.withBuffer(buffer), true);
        assertTrue(waiting.finished().isEmpty());
        assertEquals(1, waiting.data().jobs().size());
    }

    @Test
    void leftoversGoToTheBuffer() {
        ReplicatorData data = ReplicatorLogic.toBuffer(UNLOCKED, new ItemStack(Items.STONE, 3));
        assertEquals(1, data.buffer().size());
        assertSame(data, ReplicatorLogic.toBuffer(data, ItemStack.EMPTY));
    }

    @Test
    void dustMilestonesCountWhatWasGatheredNotWhatIsHeld() {
        DustData gift = DustData.of(25, 30, 0, 5);
        MilestoneContext gifted = new MilestoneContext(gift, DustData.EMPTY, 0, Float.MAX_VALUE, 0, java.util.Set.of());
        assertFalse(reached(Milestones.FIRST_DUST, gifted), "starter dust is not first dust");
        assertFalse(reached(Milestones.DIVERSIFIED, gifted), "starter dust does not make the AI diversified");
        MilestoneContext gathered = new MilestoneContext(DustData.EMPTY, DustData.of(1, 1, 0, 1), 0, Float.MAX_VALUE, 0, java.util.Set.of());
        assertTrue(reached(Milestones.FIRST_DUST, gathered), "gathered dust counts even after it was spent");
        assertTrue(reached(Milestones.DIVERSIFIED, gathered));
    }

    @Test
    void milestonesAndUnlockDiff() {
        assertTrue(reached(Milestones.AWAKENING, MilestoneContext.of(DustData.EMPTY)));
        assertFalse(reached(Milestones.FIRST_DUST, MilestoneContext.of(DustData.EMPTY)));
        assertTrue(reached(Milestones.FIRST_DUST, MilestoneContext.of(DustData.of(0, 0, 0.01f, 0))));

        // A first base: a Backup Core made, and ten blocks for its platform.
        java.util.Set<net.minecraft.resources.ResourceLocation> core = java.util.Set.of(com.voidreclaimer.VoidReclaimer.id("backup_core"));
        assertFalse(reached(Milestones.FIRST_STRUCTURE, new MilestoneContext(DustData.EMPTY, Milestones.STRUCTURE_BLOCKS)), "ten blocks with no core");
        assertFalse(reached(Milestones.FIRST_STRUCTURE, new MilestoneContext(DustData.EMPTY, Milestones.STRUCTURE_BLOCKS - 1, 200f, 0, core)), "a core on nine blocks");
        assertTrue(reached(Milestones.FIRST_STRUCTURE, new MilestoneContext(DustData.EMPTY, Milestones.STRUCTURE_BLOCKS, 200f, 0, core)));
        assertFalse(reached(Milestones.DIVERSIFIED, MilestoneContext.of(DustData.of(5, 0, 0, 0))));
        assertTrue(reached(Milestones.DIVERSIFIED, MilestoneContext.of(DustData.of(5, 0, 0, 0.1f))));

        ReplicatorData before = UNLOCKED;
        ReplicatorData after = before.withUnlocked(Milestones.FIRST_DUST);
        assertEquals(List.of(Milestones.FIRST_DUST), ReplicatorData.newlyUnlocked(before, after));
        assertEquals(List.of(), ReplicatorData.newlyUnlocked(null, after), "initial sync must not toast");
        assertSame(after, after.withUnlocked(Milestones.FIRST_DUST));
    }

    @Test
    void builtinCriteria() {
        java.util.Set<ResourceLocation> based = java.util.Set.of(Milestones.FIRST_STRUCTURE.location());
        assertFalse(reached(Milestones.EXPANSION, new MilestoneContext(DustData.of(199, 0, 0, 0), 0, 200).withReached(based)));
        assertTrue(reached(Milestones.EXPANSION, new MilestoneContext(DustData.of(0, 0, 200, 0), 0, 200).withReached(based)));
        assertFalse(reached(Milestones.EXPANSION, new MilestoneContext(DustData.of(0, 0, 200, 0), 0, 200)), "200 gathered, no first base yet");

        MilestoneContext some = MilestoneContext.of(DustData.of(5, 3, 0, 0));
        assertTrue(new MilestoneCriteria.DustCollected(Optional.empty(), 8).isReached(some), "total of all kinds");
        assertFalse(new MilestoneCriteria.DustCollected(Optional.of(DustKinds.METALLIC), 6).isReached(some));
        assertTrue(new MilestoneCriteria.DustCollected(Optional.of(DustKinds.METALLIC), 5).isReached(some));
        assertFalse(new MilestoneCriteria.DustFull(Optional.of(DustKinds.ICE)).isReached(
                new MilestoneContext(DustData.of(200, 0, 0, 0), 0, 200)), "full of the wrong kind");

        // The owner's answers of 2026-11-02: Expansion is 200 gathered of one kind, not of all together, and Diversified is two kinds.
        assertFalse(reached(Milestones.EXPANSION, MilestoneContext.of(DustData.of(150, 100, 0, 0)).withReached(based)), "200 spread over two kinds");
        assertTrue(new MilestoneCriteria.DustCollected(Optional.empty(), 200).isReached(MilestoneContext.of(DustData.of(150, 100, 0, 0))),
                "without of_one_kind it is still the total");
        assertTrue(reached(Milestones.DIVERSIFIED, MilestoneContext.of(DustData.of(1, 1, 0, 0))), "two kinds");
        assertFalse(reached(Milestones.DIVERSIFIED, MilestoneContext.of(DustData.of(5, 0, 0, 0))), "one kind");
    }

    @Test
    void starshipFollowsExpansion() {
        java.util.Set<ResourceLocation> plates = java.util.Set.of(com.voidreclaimer.VoidReclaimer.id("coolant_frame_plate"),
                com.voidreclaimer.VoidReclaimer.id("carbon_composite_plate"), com.voidreclaimer.VoidReclaimer.id("high_efficiency_solar_cell"),
                com.voidreclaimer.VoidReclaimer.id("micro_alloy_sheet"));
        MilestoneContext made = new MilestoneContext(DustData.of(0, 0, 0, 0), 0, 200, 0, plates);
        assertFalse(reached(Milestones.STARSHIP, made), "all four plates, no Expansion");
        assertTrue(reached(Milestones.STARSHIP, made.withReached(java.util.Set.of(Milestones.EXPANSION.location()))));
        assertFalse(reached(Milestones.STARSHIP, new MilestoneContext(DustData.of(0, 0, 0, 0), 0, 200, 0, java.util.Set.of())
                .withReached(java.util.Set.of(Milestones.EXPANSION.location()))), "Expansion, no plates");
    }

    @Test
    void whyExplainsEachPart() {
        MilestoneContext some = MilestoneContext.of(DustData.of(143, 20, 0, 0));
        List<String> expansion = MilestoneWhy.explain(Milestones.BUILTIN.get(Milestones.EXPANSION).criterion(), some);
        assertEquals(List.of("[ ]   all of these:", "  [ ]   milestone void_reclaimer:first_structure not reached yet",
                "  [ ]   dust gathered, the most of one kind: 143/200"), expansion);
        List<String> starship = MilestoneWhy.explain(Milestones.BUILTIN.get(Milestones.STARSHIP).criterion(),
                some.withReached(java.util.Set.of(Milestones.EXPANSION.location())));
        assertEquals(3, starship.size(), "all of, then its two parts: " + starship);
        assertTrue(starship.get(0).startsWith("[ ]   all of"), starship.get(0));
        assertTrue(starship.get(1).startsWith("  [met] milestone void_reclaimer:expansion reached"), starship.get(1));
        assertTrue(starship.get(2).startsWith("  [ ]   items made: 0/4, missing"), starship.get(2));
    }

    @Test
    void whyNamesTheCriteriaWithNoNumbersInWords() {
        MilestoneContext none = MilestoneContext.of(DustData.EMPTY);
        // The shield up with the archive not decoded, and the other way round, so neither line can read the other's flag.
        MilestoneContext up = new MilestoneContext(DustData.EMPTY, DustData.EMPTY, 0, Float.MAX_VALUE, 0, java.util.Set.of(), java.util.Set.of(), 0, true,
                java.util.Map.of(), false, java.util.Set.of(), 0L, 0L, java.util.Set.of());
        MilestoneContext decoded = new MilestoneContext(DustData.EMPTY, DustData.EMPTY, 0, Float.MAX_VALUE, 0, java.util.Set.of(), java.util.Set.of(), 0,
                false, java.util.Map.of(), true, java.util.Set.of(), 0L, 0L, java.util.Set.of());
        MilestoneCriterion shield = Milestones.BUILTIN.get(Milestones.CLIMATE_SHIELD).criterion();
        assertEquals(List.of("[ ]   the Climate Shield raised: not yet"), MilestoneWhy.explain(shield, none));
        assertEquals(List.of("[met] the Climate Shield raised"), MilestoneWhy.explain(shield, up));
        assertEquals(List.of("[ ]   the Climate Shield raised: not yet"), MilestoneWhy.explain(shield, decoded));
        assertEquals(List.of("[ ]   every log in the archive decoded: not yet"), MilestoneWhy.explain(new MilestoneCriteria.ArchiveComplete(), up));
        assertEquals(List.of("[met] every log in the archive decoded"), MilestoneWhy.explain(new MilestoneCriteria.ArchiveComplete(), decoded));
        assertEquals(List.of("[ ]   taught by a schematic found in a wreck"),
                MilestoneWhy.explain(new MilestoneCriteria.Taught(java.util.Optional.empty(), 0), none));
        assertEquals(List.of("[met] reached on coming online"), MilestoneWhy.explain(MilestoneCriteria.Always.INSTANCE, none));
        assertEquals(List.of("[ ]   granted by the game when it happens, never by a check"), MilestoneWhy.explain(MilestoneCriteria.Never.INSTANCE, none));
    }

    @Test
    void partsLookInsideAllOf() {
        MilestoneCriteria.BlocksPlaced blocks = new MilestoneCriteria.BlocksPlaced(5);
        MilestoneCriteria.AllOf inner = new MilestoneCriteria.AllOf(List.of(blocks));
        MilestoneCriteria.AllOf outer = new MilestoneCriteria.AllOf(List.of(new MilestoneCriteria.MilestoneReached(Milestones.EXPANSION.location()), inner));
        assertTrue(MilestoneCriteria.parts(outer).contains(blocks), "a part two deep");
        assertEquals(4, MilestoneCriteria.parts(outer).size());
        assertEquals(List.of(blocks), MilestoneCriteria.parts(blocks));
    }

    /** An addon's own combining criterion (an "any of", say) names its parts through {@code children()}, and they are seen. */
    @Test
    void partsLookInsideAnAddonsCombiningCriterion() {
        MilestoneCriteria.BlocksPlaced blocks = new MilestoneCriteria.BlocksPlaced(7);
        com.voidreclaimer.api.milestone.MilestoneCriterion anyOf = new com.voidreclaimer.api.milestone.MilestoneCriterion() {
            @Override
            public boolean isReached(com.voidreclaimer.api.milestone.MilestoneContext context) {
                return blocks.isReached(context);
            }

            @Override
            public com.mojang.serialization.MapCodec<? extends com.voidreclaimer.api.milestone.MilestoneCriterion> codec() {
                return MilestoneCriteria.BlocksPlaced.CODEC;
            }

            @Override
            public List<com.voidreclaimer.api.milestone.MilestoneCriterion> children() {
                return List.of(blocks);
            }
        };
        MilestoneCriteria.AllOf outer = new MilestoneCriteria.AllOf(List.of(anyOf));
        assertEquals(List.of(outer, anyOf, blocks), MilestoneCriteria.parts(outer));
        assertEquals(List.of(), blocks.children(), "a plain criterion has no parts");
    }

    private static boolean reached(ResourceKey<Milestone> key, MilestoneContext context) {
        return Milestones.BUILTIN.get(key).isReached(context);
    }

    @Test
    void dustCostArithmetic() {
        DustCost cost = DustCost.of(4, 2, 0, 1);
        assertTrue(cost.canAfford(DustData.of(4, 2, 0, 1)));
        assertFalse(cost.canAfford(DustData.of(4, 2, 0, 0.5f)));
        assertEquals(DustData.of(1, 0, 3, 0), cost.takeFrom(DustData.of(5, 2, 3, 1)));
        assertEquals(DustCost.of(2, 1, 0, 0.5f), cost.scale(0.5f));
        assertTrue(DustCost.NONE.isFree());
    }

    @Test
    void savedDataToleratesMissingAndBrokenFields() {
        // Old saves without newer fields load with defaults.
        ReplicatorData old = ReplicatorData.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
                "{\"unlocked\": [\"awakening\"]}")).getOrThrow();
        assertEquals(List.of(Milestones.AWAKENING), old.unlocked());
        assertEquals(0, old.blocksPlaced());
        // Unknown milestones are kept (a datapack may add them back); a field that no longer parses resets alone.
        ReplicatorData unknown = ReplicatorData.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
                "{\"unlocked\": [\"addon:no_such_milestone\"]}")).getOrThrow();
        assertEquals(1, unknown.unlocked().size());
        ReplicatorData broken = ReplicatorData.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
                "{\"unlocked\": [42], \"blocks_placed\": 7}")).getOrThrow();
        assertTrue(broken.unlocked().isEmpty());
        assertEquals(7, broken.blocksPlaced());
        assertEquals(com.voidreclaimer.flight.FlightSettings.DEFAULT,
                com.voidreclaimer.flight.FlightSettings.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow());
    }

    @Test
    void recipeJsonRoundTrips() {
        String json = """
                {"result": {"id": "minecraft:stone", "count": 8}, "cost": {"silicate": 8.0},
                 "ticks": 100, "category": "blocks", "milestone": "awakening"}""";
        ReplicatorRecipe parsed = ReplicatorRecipe.CODEC.codec().parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
        assertEquals(DustCost.of(0, 8, 0, 0), parsed.cost());
        assertEquals(100, parsed.ticks());
        assertEquals(Milestones.AWAKENING, parsed.milestone());
        assertTrue(ItemStack.matches(new ItemStack(Items.STONE, 8), parsed.result()));

        ReplicatorRecipe kit = ReplicatorRecipe.CODEC.codec().parse(JsonOps.INSTANCE, JsonParser.parseString("""
                {"results": [{"id": "minecraft:stone"}, {"id": "minecraft:dirt", "count": 2}], "cost": {"metallic": 1.0},
                 "ticks": 20, "category": "blocks", "milestone": "awakening", "title": {"text": "Kit"}}""")).getOrThrow();
        assertEquals(2, kit.results().size());
        assertEquals("Kit", kit.displayName().getString());
        assertTrue(ReplicatorRecipe.CODEC.codec().parse(JsonOps.INSTANCE, JsonParser.parseString("""
                {"results": [], "cost": {}, "ticks": 20, "category": "blocks", "milestone": "awakening"}""")).isError(),
                "a recipe must make something");
    }
    private static Milestones.Entry milestone(String name, int order, com.voidreclaimer.api.milestone.MilestoneCriterion criterion) {
        return new Milestones.Entry(net.minecraft.resources.ResourceKey.create(com.voidreclaimer.api.VoidReclaimerRegistries.MILESTONE,
                com.voidreclaimer.VoidReclaimer.id(name)), new com.voidreclaimer.api.milestone.Milestone(criterion, order));
    }

    private static MilestoneCriteria.MilestoneReached after(String name) {
        return new MilestoneCriteria.MilestoneReached(com.voidreclaimer.VoidReclaimer.id(name));
    }

    /** A datapack's typo in {@code milestone_reached} locks a milestone for good: the server says so as it starts. */
    @Test
    void aMilestoneThatWaitsForAnUnknownOrLaterOneIsReported() {
        Milestones.Entry first = milestone("first", 1, MilestoneCriteria.Always.INSTANCE);
        Milestones.Entry fine = milestone("fine", 2, after("first"));
        Milestones.Entry typo = milestone("typo", 3, new MilestoneCriteria.AllOf(List.of(new MilestoneCriteria.BlocksPlaced(1), after("frist"))));
        Milestones.Entry early = milestone("early", 4, after("late"));
        Milestones.Entry self = milestone("self", 5, after("self"));
        Milestones.Entry late = milestone("late", 6, MilestoneCriteria.Always.INSTANCE);
        List<String> problems = MilestoneChecks.problems(List.of(first, fine, typo, early, self, late));
        assertEquals(3, problems.size(), problems.toString());
        assertTrue(problems.get(0).startsWith("Milestone void_reclaimer:typo waits for void_reclaimer:frist, which does not exist"), problems.get(0));
        assertTrue(problems.get(1).startsWith("Milestone void_reclaimer:early waits for void_reclaimer:late, which is ordered after it"), problems.get(1));
        assertTrue(problems.get(2).startsWith("Milestone void_reclaimer:self waits for itself"), problems.get(2));
    }

    /** Our own milestones give the check nothing to say. */
    @Test
    void theBuiltInMilestonesWaitOnlyForEarlierOnes() {
        List<Milestones.Entry> builtin = Milestones.BUILTIN.entrySet().stream().map(e -> new Milestones.Entry(e.getKey(), e.getValue()))
                .sorted(java.util.Comparator.comparingInt((Milestones.Entry e) -> e.milestone().order()).thenComparing(e -> e.key().location()))
                .toList();
        assertTrue(builtin.size() > 5, "the built-in milestones were not read");
        assertEquals(List.of(), MilestoneChecks.problems(builtin));
    }
}
