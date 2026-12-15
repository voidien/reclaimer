package com.voidreclaimer.replicator;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.body.HudLinks;
import com.voidreclaimer.registry.ModCodecs;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * One queued Replicator job. Stores its result and the dust actually paid, so it completes (or refunds) correctly
 * even if the recipe changes or disappears with a datapack reload.
 *
 * @param recipe   recipe id (display and bookkeeping)
 * @param results  items produced on completion
 * @param paid     dust paid when queued; refunded on cancel
 * @param items    items taken from the inventory when queued; given back on cancel
 * @param paidBy   the shell that paid, or empty for the main body: only that body can cancel a job that took items
 * @param progress ticks of work done
 * @param total    ticks of work needed
 * @param unreadResults results that can't be read (an item's mod gone), as saved: written back, and sent to the output's unread
 *                 list when the job finishes, so they come back with their mod (extensibility rule 9)
 * @param unreadItems items it took that can't be read, as saved: written back, and sent to the output's unread list when the job
 *                 is cancelled or its body has gone; used up when it finishes, as the readable ones are
 * @param id       which job this is among the queue's (i186): a cancel or move from the screen names it, so it acts on this job wherever the
 *                 queue has moved it, and never on another job of the same recipe. Given when queued ({@link ReplicatorLogic#freshId}), never
 *                 {@link #NO_ID}; a job saved before ids came in has {@link #NO_ID}, and is named by its place and recipe as before
 * @param fromCore the core a HUD Link it took was fitted in, when it took the one from a working core for want of one in the inventory
 *                 (n1215l-idea-mk2-recipe-core): a Link it makes is fitted there when it finishes, and the one it took goes back there on a
 *                 cancel, each when that core is still there, working and carries none ({@link Replicator}). Empty for every other job,
 *                 and for one saved before (2026-12-15), which loads as it was
 */
public record ReplicatorJob(ResourceLocation recipe, List<ItemStack> results, DustCost paid, List<ItemStack> items, Optional<UUID> paidBy, int progress, int total,
                            List<Tag> unreadResults, List<Tag> unreadItems, int id, Optional<HudLinks.Place> fromCore) {
    /** The id of a job saved before jobs had ids (2026-11-13), and of one made by a test without one. */
    public static final int NO_ID = 0;

    public static final Codec<ReplicatorJob> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("recipe").forGetter(ReplicatorJob::recipe),
            // Jobs saved before multi-output recipes have a single "result": kept as saved, as the rest, when it can't be read.
            Codec.either(ItemStack.CODEC, net.minecraft.nbt.CompoundTag.CODEC).lenientOptionalFieldOf("result")
                    .forGetter(job -> Optional.empty()),
            // A job with a result that has gone stays in the queue, so a cancel can still give back what it took.
            ModCodecs.keepingUnread(ItemStack.CODEC, "a Replicator job's result").optionalFieldOf("results", ModCodecs.Kept.none())
                    .forGetter(job -> new ModCodecs.Kept<>(job.results, job.unreadResults)),
            DustCost.CODEC.optionalFieldOf("paid", DustCost.NONE).forGetter(ReplicatorJob::paid),
            ModCodecs.keepingUnread(ItemStack.CODEC, "an item a Replicator job took").optionalFieldOf("items", ModCodecs.Kept.none())
                    .forGetter(job -> new ModCodecs.Kept<>(job.items, job.unreadItems)),
            UUIDUtil.CODEC.optionalFieldOf("paid_by").forGetter(ReplicatorJob::paidBy),
            Codec.INT.optionalFieldOf("progress", 0).forGetter(ReplicatorJob::progress),
            Codec.INT.optionalFieldOf("total", 1).forGetter(ReplicatorJob::total),
            Codec.INT.optionalFieldOf("id", NO_ID).forGetter(ReplicatorJob::id),
            HudLinks.Place.CODEC.lenientOptionalFieldOf("from_core").forGetter(ReplicatorJob::fromCore)
    ).apply(instance, (recipe, single, results, paid, items, paidBy, progress, total, id, fromCore) -> new ReplicatorJob(recipe,
            legacy(results, single) ? single.flatMap(either -> either.left()).map(List::of).orElse(List.of()) : results.read(), paid, items.read(),
            paidBy, progress, total, legacy(results, single) ? single.flatMap(either -> either.right()).<List<Tag>>map(List::of).orElse(List.of())
                    : results.unread(), items.unread(), id, fromCore)));

    /** Whether a saved job has only the single "result" of before multi-output recipes. */
    private static boolean legacy(ModCodecs.Kept<ItemStack> results, Optional<?> single) {
        return results.read().isEmpty() && results.unread().isEmpty() && single.isPresent();
    }

    private static final StreamCodec<RegistryFriendlyByteBuf, List<ItemStack>> STACKS = ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list());
    private static final StreamCodec<io.netty.buffer.ByteBuf, Optional<UUID>> BODY = ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC);
    private static final StreamCodec<io.netty.buffer.ByteBuf, Optional<HudLinks.Place>> CORE = ByteBufCodecs.optional(HudLinks.Place.STREAM_CODEC);

    /** Written by hand: {@code StreamCodec.composite} stops at six fields. */
    public static final StreamCodec<RegistryFriendlyByteBuf, ReplicatorJob> STREAM_CODEC = StreamCodec.of(
            (buf, job) -> {
                ResourceLocation.STREAM_CODEC.encode(buf, job.recipe);
                STACKS.encode(buf, job.results);
                DustCost.STREAM_CODEC.encode(buf, job.paid);
                STACKS.encode(buf, job.items);
                BODY.encode(buf, job.paidBy);
                ByteBufCodecs.VAR_INT.encode(buf, job.progress);
                ByteBufCodecs.VAR_INT.encode(buf, job.total);
                ByteBufCodecs.INT.encode(buf, job.id);
                CORE.encode(buf, job.fromCore);
            },
            buf -> new ReplicatorJob(ResourceLocation.STREAM_CODEC.decode(buf), STACKS.decode(buf), DustCost.STREAM_CODEC.decode(buf), STACKS.decode(buf),
                    BODY.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), List.of(), List.of(),
                    ByteBufCodecs.INT.decode(buf), CORE.decode(buf)));

    /** A job with nothing kept unread and no id: a test's, or one {@link #withId} names next. */
    public ReplicatorJob(ResourceLocation recipe, List<ItemStack> results, DustCost paid, List<ItemStack> items, Optional<UUID> paidBy, int progress, int total) {
        this(recipe, results, paid, items, paidBy, progress, total, List.of(), List.of());
    }

    /** A job with no id: a test's. */
    public ReplicatorJob(ResourceLocation recipe, List<ItemStack> results, DustCost paid, List<ItemStack> items, Optional<UUID> paidBy, int progress, int total,
                         List<Tag> unreadResults, List<Tag> unreadItems) {
        this(recipe, results, paid, items, paidBy, progress, total, unreadResults, unreadItems, NO_ID);
    }

    /** A job that took no Link from a core. */
    public ReplicatorJob(ResourceLocation recipe, List<ItemStack> results, DustCost paid, List<ItemStack> items, Optional<UUID> paidBy, int progress, int total,
                         List<Tag> unreadResults, List<Tag> unreadItems, int id) {
        this(recipe, results, paid, items, paidBy, progress, total, unreadResults, unreadItems, id, Optional.empty());
    }

    /** This job named {@code id}. */
    public ReplicatorJob withId(int id) {
        return new ReplicatorJob(recipe, results, paid, items, paidBy, progress, total, unreadResults, unreadItems, id, fromCore);
    }

    /** This job as one that took the HUD Link fitted at {@code place} ({@link #fromCore}), or none. */
    public ReplicatorJob withFromCore(Optional<HudLinks.Place> place) {
        return new ReplicatorJob(recipe, results, paid, items, paidBy, progress, total, unreadResults, unreadItems, id, place);
    }

    public ReplicatorJob {
        results = results.stream().map(ItemStack::copy).toList();
        items = items.stream().map(ItemStack::copy).toList();
        unreadResults = unreadResults.stream().map(Tag::copy).toList();
        unreadItems = unreadItems.stream().map(Tag::copy).toList();
    }

    /** The first result (the one shown), or empty. */
    public ItemStack result() {
        return results.isEmpty() ? ItemStack.EMPTY : results.get(0);
    }

    public boolean isDone() {
        return progress >= total;
    }

    public float fraction() {
        return total <= 0 ? 1f : Math.min(1f, (float) progress / total);
    }

    ReplicatorJob advanced() {
        return advanced(1);
    }

    /** Whether it took any items, readable or not: then it gives them back only to the body that paid (see {@link ReplicatorLogic#canCancel}). */
    public boolean tookItems() {
        return !items.isEmpty() || !unreadItems.isEmpty();
    }

    /** This job at {@code progress} ticks of its {@link #total}, keeping its id and what it keeps unread (a test skipping ahead). */
    public ReplicatorJob withProgress(int progress) {
        return new ReplicatorJob(recipe, results, paid, items, paidBy, progress, total, unreadResults, unreadItems, id, fromCore);
    }

    ReplicatorJob advanced(int steps) {
        return new ReplicatorJob(recipe, results, paid, items, paidBy, Math.min(total, progress + steps), total, unreadResults, unreadItems, id, fromCore);
    }

    /**
     * Whether nothing this job makes could be read back (an item's mod gone, say). One that {@link #waitsForMod waits for its mod} stays
     * queued; one that makes nothing at all can never finish, so it gives back what it took when it reaches the front (Replicator).
     */
    public boolean unreadable() {
        return results.isEmpty();
    }

    /**
     * Whether everything this job makes is from a mod that has gone, kept as saved (i146): it can finish once that mod is back, so it waits
     * behind the jobs that can be made ({@link ReplicatorLogic#tick}), still queued, keeping what it took. Server side only: the
     * client is sent none of the unread results.
     */
    public boolean waitsForMod() {
        return results.isEmpty() && !unreadResults.isEmpty();
    }
}
