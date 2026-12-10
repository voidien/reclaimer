package com.voidreclaimer.replicator;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.registry.ModCodecs;
import net.minecraft.resources.ResourceKey;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import javax.annotation.Nullable;
import org.slf4j.Logger;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Per-player Replicator state: the job queue (first job is the one being worked on), the output buffer for
 * finished items that didn't fit in the inventory, the milestones reached in order (which is also the log), and
 * progress counters that milestones look at (blocks placed, and the ids of the items the player has ever held).
 * Immutable; every change produces a new instance.
 */
public record ReplicatorData(List<ReplicatorJob> jobs, List<ItemStack> buffer, List<ResourceKey<Milestone>> unlocked, int blocksPlaced,
                             List<ResourceLocation> itemsMade, List<ResourceLocation> dimensionsVisited, List<Tag> unreadJobs, List<Tag> unreadItems) {
    public static final int MAX_JOBS = 5;
    public static final int BUFFER_SLOTS = 9;

    private static final Logger LOGGER = LogUtils.getLogger();

    public static final ReplicatorData EMPTY = new ReplicatorData(List.of(), List.of(), List.of(), 0, List.of(), List.of());

    public static final Codec<ReplicatorData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            // Lenient: a field that no longer parses (e.g. an item from a removed mod) resets instead of failing the load. Jobs and the
            // buffer hold the player's own things, so one bad entry costs that entry and not the list.
            // A job or an output item that can't be read (its mod gone) is kept as saved, after the rest, so it comes back with its mod.
            ModCodecs.keepingUnread(ReplicatorJob.CODEC, "a Replicator job").lenientOptionalFieldOf("jobs", ModCodecs.Kept.none())
                    .forGetter(data -> new ModCodecs.Kept<>(data.jobs, data.unreadJobs)),
            ModCodecs.keepingUnread(ItemStack.CODEC, "an item in the Replicator's output").lenientOptionalFieldOf("buffer", ModCodecs.Kept.none())
                    .forGetter(data -> new ModCodecs.Kept<>(data.buffer, data.unreadItems)),
            ModCodecs.key(VoidReclaimerRegistries.MILESTONE).listOf().lenientOptionalFieldOf("unlocked", List.of()).forGetter(ReplicatorData::unlocked),
            Codec.INT.lenientOptionalFieldOf("blocks_placed", 0).forGetter(ReplicatorData::blocksPlaced),
            ModCodecs.ID.listOf().lenientOptionalFieldOf("items_made", List.of()).forGetter(ReplicatorData::itemsMade),
            ModCodecs.ID.listOf().lenientOptionalFieldOf("dimensions_visited", List.of()).forGetter(ReplicatorData::dimensionsVisited)
    ).apply(instance, (jobs, buffer, unlocked, blocksPlaced, itemsMade, dimensionsVisited) -> new ReplicatorData(
            // Two jobs saved with one id (an edited or damaged save) are told apart as they load, so a click names one of them (L132).
            mended(jobs.read()), buffer.read(), unlocked,
            blocksPlaced, itemsMade, dimensionsVisited, jobs.unread(), buffer.unread())));

    /**
     * {@code jobs} with no id given twice ({@link ReplicatorLogic#distinctIds}), saying in the log each job given a new id, so a damaged
     * or edited save shows in a check's log rather than being mended unseen (n1201d-replicator-save-check). The codec is not told whose
     * data it reads, so the line names the jobs, not the player.
     */
    private static List<ReplicatorJob> mended(List<ReplicatorJob> jobs) {
        List<ReplicatorJob> out = ReplicatorLogic.distinctIds(jobs);
        List<String> lines = ReplicatorLogic.mendedLines(jobs, out);
        if (!lines.isEmpty()) {
            LOGGER.warn("A loaded Replicator queue had a job id twice (an edited or damaged save); given new ids: {}", String.join("; ", lines));
        }
        return out;
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, ReplicatorData> STREAM_CODEC = StreamCodec.composite(
            ReplicatorJob.STREAM_CODEC.apply(ByteBufCodecs.list()), ReplicatorData::jobs,
            ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list()), ReplicatorData::buffer,
            ResourceKey.streamCodec(VoidReclaimerRegistries.MILESTONE).apply(ByteBufCodecs.list()), ReplicatorData::unlocked,
            ByteBufCodecs.VAR_INT, ReplicatorData::blocksPlaced,
            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()), ReplicatorData::itemsMade,
            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()), ReplicatorData::dimensionsVisited,
            ReplicatorData::new);

    /**
     * Client hook called when synced data arrives, with the previous value (null on the initial sync). The client
     * entrypoint installs it to toast new milestones; common code never references client classes.
     */
    public static volatile BiConsumer<ReplicatorData, ReplicatorData> clientSyncListener = (previous, current) -> {};

    /** Data with nothing kept unread: a new player's, and what the client is sent (only the server keeps and saves the rest). */
    public ReplicatorData(List<ReplicatorJob> jobs, List<ItemStack> buffer, List<ResourceKey<Milestone>> unlocked, int blocksPlaced,
                          List<ResourceLocation> itemsMade, List<ResourceLocation> dimensionsVisited) {
        this(jobs, buffer, unlocked, blocksPlaced, itemsMade, dimensionsVisited, List.of(), List.of());
    }

    public ReplicatorData {
        jobs = List.copyOf(jobs);
        buffer = List.copyOf(buffer);
        unreadJobs = unreadJobs.stream().map(Tag::copy).toList();
        unreadItems = unreadItems.stream().map(Tag::copy).toList();
        unlocked = List.copyOf(unlocked);
        itemsMade = List.copyOf(itemsMade);
        dimensionsVisited = List.copyOf(dimensionsVisited);
    }

    public boolean isUnlocked(ResourceKey<Milestone> milestone) {
        return unlocked.contains(milestone);
    }

    public boolean queueFull() {
        return jobs.size() >= MAX_JOBS;
    }

    @Nullable
    public ReplicatorJob current() {
        return jobs.isEmpty() ? null : jobs.get(0);
    }

    public ReplicatorData withJobs(List<ReplicatorJob> newJobs) {
        return new ReplicatorData(newJobs, buffer, unlocked, blocksPlaced, itemsMade, dimensionsVisited, unreadJobs, unreadItems);
    }

    public ReplicatorData withBuffer(List<ItemStack> newBuffer) {
        return new ReplicatorData(jobs, newBuffer, unlocked, blocksPlaced, itemsMade, dimensionsVisited, unreadJobs, unreadItems);
    }

    public ReplicatorData withUnlocked(ResourceKey<Milestone> milestone) {
        if (unlocked.contains(milestone)) {
            return this;
        }
        List<ResourceKey<Milestone>> list = new ArrayList<>(unlocked);
        list.add(milestone);
        return new ReplicatorData(jobs, buffer, list, blocksPlaced, itemsMade, dimensionsVisited, unreadJobs, unreadItems);
    }

    public ReplicatorData withoutUnlocked(ResourceKey<Milestone> milestone) {
        if (!unlocked.contains(milestone)) {
            return this;
        }
        List<ResourceKey<Milestone>> list = new ArrayList<>(unlocked);
        list.remove(milestone);
        return new ReplicatorData(jobs, buffer, list, blocksPlaced, itemsMade, dimensionsVisited, unreadJobs, unreadItems);
    }

    /** Adds items that can't be read, as saved, to the output's unread list: a cancelled, finished or lost job's. */
    public ReplicatorData withUnreadItems(List<Tag> more) {
        if (more.isEmpty()) {
            return this;
        }
        List<Tag> all = new ArrayList<>(unreadItems);
        all.addAll(more);
        return new ReplicatorData(jobs, buffer, unlocked, blocksPlaced, itemsMade, dimensionsVisited, unreadJobs, all);
    }

    public ReplicatorData withBlocksPlaced(int count) {
        return new ReplicatorData(jobs, buffer, unlocked, count, itemsMade, dimensionsVisited, unreadJobs, unreadItems);
    }

    /** Remembers that the player has had the item {@code id}; a no-op when already recorded. */
    public ReplicatorData withDimensionVisited(ResourceLocation id) {
        if (dimensionsVisited.contains(id)) {
            return this;
        }
        List<ResourceLocation> list = new ArrayList<>(dimensionsVisited);
        list.add(id);
        return new ReplicatorData(jobs, buffer, unlocked, blocksPlaced, itemsMade, list, unreadJobs, unreadItems);
    }

    public ReplicatorData withItemMade(ResourceLocation id) {
        if (itemsMade.contains(id)) {
            return this;
        }
        List<ResourceLocation> list = new ArrayList<>(itemsMade);
        list.add(id);
        return new ReplicatorData(jobs, buffer, unlocked, blocksPlaced, list, dimensionsVisited, unreadJobs, unreadItems);
    }

    /** Milestones present in {@code current} but not in {@code previous}, in unlock order. */
    public static List<ResourceKey<Milestone>> newlyUnlocked(@Nullable ReplicatorData previous, ReplicatorData current) {
        if (previous == null) {
            return List.of();
        }
        return current.unlocked().stream().filter(m -> !previous.unlocked().contains(m)).toList();
    }
}
