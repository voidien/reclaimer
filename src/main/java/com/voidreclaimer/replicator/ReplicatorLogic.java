package com.voidreclaimer.replicator;

import com.voidreclaimer.dust.DustData;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Pure Replicator queue rules, independent of players and the world so they can be unit tested. */
public final class ReplicatorLogic {
    private ReplicatorLogic() {}

    public enum QueueResult { QUEUED, LOCKED, QUEUE_FULL, NOT_ENOUGH_DUST, UNKNOWN_RECIPE, NOT_ENOUGH_ITEMS }

    /**
     * Whether a body can cancel a job. A job that took items gives them back to the body that paid, so they can't travel for free, and
     * only that body can cancel it. If that body has gone there is nowhere to wait for, so any body can.
     *
     * @param body      the shell doing this, or empty for the main body
     * @param bodyGone  whether a shell has gone for good
     */
    public static boolean canCancel(ReplicatorJob job, Optional<UUID> body, Predicate<UUID> bodyGone) {
        return !job.tookItems() || job.paidBy().equals(body) || job.paidBy().filter(bodyGone).isPresent();
    }

    /**
     * What a body that has gone leaves: the queue and dust without its jobs, and the items those jobs took.
     *
     * @param ended whether any job ended, so the data and dust are new: a job may have taken only items that can't be read, which go to
     *              the output's unread list in {@code data}, not into {@code items}
     */
    public record Lost(ReplicatorData data, DustData dust, List<ItemStack> items, boolean ended) {
        public static Lost nothing(ReplicatorData data, DustData dust) {
            return new Lost(data, dust, List.of(), false);
        }
    }

    /**
     * A body has gone, so the jobs it paid for with items end. The items go where the body's other things go, and the dust comes back,
     * because dust belongs to the mind. Jobs that took no items carry on: they can be finished or cancelled by any body.
     */
    public static Lost loseBody(ReplicatorData data, DustData dust, Optional<UUID> body, float capacity) {
        List<ReplicatorJob> kept = new ArrayList<>();
        List<ItemStack> items = new ArrayList<>();
        List<net.minecraft.nbt.Tag> unread = new ArrayList<>();
        DustData left = dust;
        for (ReplicatorJob job : data.jobs()) {
            if (job.tookItems() && job.paidBy().equals(body)) {
                items.addAll(job.items());
                // Unreadable items can't go into a wreck as stacks: they wait in the output's unread list, in the same save as the job's end.
                unread.addAll(job.unreadItems());
                left = job.paid().giveTo(left, capacity);
            } else {
                kept.add(job);
            }
        }
        boolean ended = kept.size() < data.jobs().size();
        return new Lost(ended ? data.withJobs(kept).withUnreadItems(unread) : data, left, items, ended);
    }

    /**
     * {@code now} with the jobs of {@code lost} ended. {@link #loseBody} worked on the data as it was then; the body has moved
     * since, and the move may have written to the data (a dimension seen for the first time), so only what losing a body changes,
     * the jobs and the unread items, is taken from {@code lost}. Everything else stays as it is now.
     */
    public static ReplicatorData endJobs(ReplicatorData now, Lost lost) {
        ReplicatorData then = lost.data();
        return new ReplicatorData(then.jobs(), now.buffer(), now.unlocked(), now.blocksPlaced(), now.itemsMade(), now.dimensionsVisited(),
                then.unreadJobs(), then.unreadItems());
    }

    /** Outcome of queueing: the result code and, when queued, the new data and dust. */
    public record Queued(QueueResult result, ReplicatorData data, DustData dust) {}

    /** A job that takes no items: the rules alone, for tests. The game goes through the one below, which knows what the player holds. */
    static Queued queue(ReplicatorData data, DustData dust, ResourceLocation id, @Nullable ReplicatorRecipe recipe) {
        return queue(data, dust, id, recipe, List.of(), Optional.empty());
    }

    /** As the one below, the new job named by the first id from 1 up that the queue has not given out: for tests. */
    public static Queued queue(ReplicatorData data, DustData dust, ResourceLocation id, @Nullable ReplicatorRecipe recipe, @Nullable List<ItemStack> items,
                               Optional<UUID> body) {
        return queue(data, dust, id, recipe, items, body, 1);
    }

    /**
     * {@code items} are what the job takes from the inventory, or null when the player hasn't got them; {@code body} is who pays. The new job
     * is named {@link #freshId freshId(jobs, idFrom)}: the game passes a random number, so a click the screen sent about a job that has since
     * finished can't name a new one (a counter would start again at 1 whenever the queue empties).
     */
    public static Queued queue(ReplicatorData data, DustData dust, ResourceLocation id, @Nullable ReplicatorRecipe recipe, @Nullable List<ItemStack> items,
                               Optional<UUID> body, int idFrom) {
        return queue(data, dust, id, recipe, items, body, idFrom, Optional.empty());
    }

    /**
     * As above; {@code fromCore} is the core a HUD Link among {@code items} was taken from ({@link CoreLinkPay}), kept with the job
     * ({@link ReplicatorJob#fromCore}) so what it makes, or the Link on a cancel, can go back there.
     */
    public static Queued queue(ReplicatorData data, DustData dust, ResourceLocation id, @Nullable ReplicatorRecipe recipe, @Nullable List<ItemStack> items,
                               Optional<UUID> body, int idFrom, Optional<com.voidreclaimer.body.HudLinks.Place> fromCore) {
        if (recipe == null) {
            return new Queued(QueueResult.UNKNOWN_RECIPE, data, dust);
        }
        if (!data.isUnlocked(recipe.milestone())) {
            return new Queued(QueueResult.LOCKED, data, dust);
        }
        if (data.queueFull()) {
            return new Queued(QueueResult.QUEUE_FULL, data, dust);
        }
        if (!recipe.cost().canAfford(dust)) {
            return new Queued(QueueResult.NOT_ENOUGH_DUST, data, dust);
        }
        if (items == null) {
            return new Queued(QueueResult.NOT_ENOUGH_ITEMS, data, dust);
        }
        List<ReplicatorJob> jobs = new ArrayList<>(data.jobs());
        jobs.add(new ReplicatorJob(id, recipe.results(), recipe.cost(), items, body, 0, recipe.ticks()).withId(freshId(data.jobs(), idFrom)).withFromCore(fromCore));
        return new Queued(QueueResult.QUEUED, data.withJobs(jobs), recipe.cost().takeFrom(dust));
    }

    /** Removes job {@code index} and refunds what it paid. Out-of-range indexes change nothing. */
    public static Queued cancel(ReplicatorData data, DustData dust, int index, float capacity) {
        if (index < 0 || index >= data.jobs().size()) {
            return new Queued(QueueResult.UNKNOWN_RECIPE, data, dust);
        }
        List<ReplicatorJob> jobs = new ArrayList<>(data.jobs());
        ReplicatorJob removed = jobs.remove(index);
        // What it took that can't be read waits in the output's unread list, as saved, for its mod.
        return new Queued(QueueResult.QUEUED, data.withJobs(jobs).withUnreadItems(removed.unreadItems()), removed.paid().giveTo(dust, capacity));
    }

    /** {@code from}, or the next number up from it that is neither {@link ReplicatorJob#NO_ID} nor a job's id in {@code jobs}. */
    public static int freshId(List<ReplicatorJob> jobs, int from) {
        int id = from;
        while (id == ReplicatorJob.NO_ID || has(jobs, id)) {
            id++;
        }
        return id;
    }

    /**
     * {@code jobs} with no id given twice (L132): a job whose id a job before it already has is given the first id from 1 up that no job in
     * the list has, so a cancel or move names one job and not whichever comes first ({@link #named}). Queueing never gives an id twice
     * ({@link #freshId}): only an edited or damaged save does, so the load calls this. Every job is kept, in its place; a job saved before
     * ids keeps {@link ReplicatorJob#NO_ID}, as it is named by its place and recipe.
     */
    public static List<ReplicatorJob> distinctIds(List<ReplicatorJob> jobs) {
        List<ReplicatorJob> out = new ArrayList<>(jobs);
        for (int i = 1; i < out.size(); i++) {
            int id = out.get(i).id();
            if (id != ReplicatorJob.NO_ID && has(out.subList(0, i), id)) {
                out.set(i, out.get(i).withId(freshId(out, 1)));
            }
        }
        return out;
    }

    /**
     * What {@link #distinctIds} mended, one line a job given a new id, for the load's log (n1201d-replicator-save-check): "job 2
     * (void_reclaimer:replicator/a) was saved with id 7, which job 1 has too: now 3". None when {@code before} and {@code after} agree.
     * Places count from 1, as a player reads the queue.
     */
    public static List<String> mendedLines(List<ReplicatorJob> before, List<ReplicatorJob> after) {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < Math.min(before.size(), after.size()); i++) {
            int was = before.get(i).id();
            if (was != after.get(i).id()) {
                int first = 0;
                while (before.get(first).id() != was) {
                    first++;
                }
                lines.add("job " + (i + 1) + " (" + before.get(i).recipe() + ") was saved with id " + was + ", which job " + (first + 1)
                        + " has too: now " + after.get(i).id());
            }
        }
        return lines;
    }

    private static boolean has(List<ReplicatorJob> jobs, int id) {
        for (ReplicatorJob job : jobs) {
            if (job.id() == id) {
                return true;
            }
        }
        return false;
    }

    /**
     * Where in {@code jobs} the job a screen's cancel or move named is now, or -1 when it is gone (i186): the job with {@code id} and
     * {@code recipe}, wherever the queue has moved it (an id whose job makes something else names nothing). A job saved before jobs had ids
     * is named by its place and recipe instead ({@code index} and {@code recipe}, the job the screen showed there): a click on a queue that
     * has moved on finds nothing rather than the job behind it, unless that one makes the same thing. A click with no id never names a job
     * that has one.
     */
    public static int named(List<ReplicatorJob> jobs, int index, ResourceLocation recipe, int id) {
        if (id != ReplicatorJob.NO_ID) {
            for (int i = 0; i < jobs.size(); i++) {
                if (jobs.get(i).id() == id) {
                    return jobs.get(i).recipe().equals(recipe) ? i : -1;
                }
            }
            return -1;
        }
        return index >= 0 && index < jobs.size() && jobs.get(index).id() == ReplicatorJob.NO_ID && jobs.get(index).recipe().equals(recipe) ? index : -1;
    }

    /**
     * Where a drag of {@code dragJob}, which the screen showed at {@code dragFrom} when the drag began, moves from when it is dropped on queue
     * place {@code row}, as the screen holds the queue now ({@code jobs}); or -1 when there is nothing to send: the job has gone, it is the
     * running job now, or it was dropped on its own row. The job is looked up where it is now ({@link #named}), so a queue that moved on
     * during the drag is counted here once, and the server makes up only for what moved while the move was on its way ({@link #moveNamed}).
     */
    public static int dragged(List<ReplicatorJob> jobs, int dragFrom, ReplicatorJob dragJob, int row) {
        int at = named(jobs, dragFrom, dragJob.recipe(), dragJob.id());
        return at >= 1 && row != at ? at : -1;
    }

    /**
     * Moves the job a screen named ({@link #named}) from {@code from}, where the screen saw it, to {@code to}. When the queue has moved on
     * since, the target moves with it: a job that went up one place because the one ahead finished still goes where the player put it among
     * the others. Returns {@code data} itself when the job is gone or nothing moves.
     */
    public static ReplicatorData moveNamed(ReplicatorData data, int from, int to, ResourceLocation recipe, int id) {
        int at = named(data.jobs(), from, recipe, id);
        return at < 0 ? data : reorder(data, at, Math.clamp((long) to + at - from, 0, data.jobs().size()));
    }

    /**
     * Moves queued job {@code from} to position {@code to} (clamped to the queue). The first job is being worked on and never
     * moves, and nothing moves in front of it, so progress is never lost. Anything invalid, or a move to the same place,
     * returns {@code data} itself.
     */
    public static ReplicatorData reorder(ReplicatorData data, int from, int to) {
        int size = data.jobs().size();
        if (from < 1 || from >= size) {
            return data;
        }
        int target = Math.max(1, Math.min(size - 1, to));
        if (target == from) {
            return data;
        }
        List<ReplicatorJob> jobs = new ArrayList<>(data.jobs());
        jobs.add(target, jobs.remove(from));
        return data.withJobs(jobs);
    }

    /**
     * Result of one work tick.
     *
     * @param data     updated data
     * @param finished items produced this tick that still need delivering (empty list when none)
     * @param worked   whether work was done (energy should be charged)
     */
    public record Tick(ReplicatorData data, List<ItemStack> finished, boolean worked) {}

    /**
     * Advances the first job by one tick when powered. A finished job is removed and its items returned for
     * delivery, unless the output buffer lacks room for all of them, in which case the finished job waits at the head
     * of the queue (no work, no energy) until there is room.
     */
    public static Tick tick(ReplicatorData data, boolean powered) {
        return tick(data, powered, 1);
    }

    /** As {@link #tick(ReplicatorData, boolean)}, making {@code steps} ticks of progress at once (a station's bonus). */
    public static Tick tick(ReplicatorData data, boolean powered, int steps) {
        ReplicatorJob job = data.current();
        if (job != null && job.waitsForMod()) {
            // What it makes is from a gone mod: it waits behind the jobs that can be made, for its mod to come back (i146).
            return new Tick(waitBehind(data), List.of(), false);
        }
        // A job that makes nothing at all waits to give back what it took (Replicator), and no work is spent on it.
        if (job == null || !powered || job.unreadable()) {
            return new Tick(data, List.of(), false);
        }
        if (job.isDone()) {
            if (!hasRoom(data, job)) {
                return new Tick(data, List.of(), false);
            }
            List<ReplicatorJob> jobs = new ArrayList<>(data.jobs());
            jobs.remove(0);
            return new Tick(data.withJobs(jobs).withUnreadItems(job.unreadResults()), job.results(), false);
        }
        List<ReplicatorJob> jobs = new ArrayList<>(data.jobs());
        ReplicatorJob advanced = job.advanced(Math.max(1, steps));
        jobs.set(0, advanced);
        ReplicatorData updated = data.withJobs(jobs);
        if (advanced.isDone() && hasRoom(updated, advanced)) {
            jobs.remove(0);
            // Results that can't be read wait in the output's unread list, as saved, for their mod.
            return new Tick(updated.withJobs(jobs).withUnreadItems(advanced.unreadResults()), advanced.results(), true);
        }
        return new Tick(updated, List.of(), true);
    }

    /**
     * The queue with every job that {@link ReplicatorJob#waitsForMod waits for its mod} moved behind the others, each group in its order
     * (i146); {@code data} itself when nothing moves, as when every job waits. A waiting job makes no progress, so none is lost.
     */
    public static ReplicatorData waitBehind(ReplicatorData data) {
        List<ReplicatorJob> ready = new ArrayList<>();
        List<ReplicatorJob> waiting = new ArrayList<>();
        for (ReplicatorJob job : data.jobs()) {
            (job.waitsForMod() ? waiting : ready).add(job);
        }
        if (ready.isEmpty() || waiting.isEmpty()) {
            return data;
        }
        ready.addAll(waiting);
        return ready.equals(data.jobs()) ? data : data.withJobs(ready);
    }

    private static boolean hasRoom(ReplicatorData data, ReplicatorJob job) {
        return data.buffer().size() + job.results().size() <= ReplicatorData.BUFFER_SLOTS;
    }

    /** Puts a stack that didn't fit in the inventory into the output buffer. */
    public static ReplicatorData toBuffer(ReplicatorData data, ItemStack leftover) {
        if (leftover.isEmpty()) {
            return data;
        }
        List<ItemStack> buffer = new ArrayList<>(data.buffer());
        buffer.add(leftover.copy());
        return data.withBuffer(buffer);
    }
}
