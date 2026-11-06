package com.voidreclaimer.fabricator;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModCodecs;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * One job in a Fabricator's queue. It keeps what it will make and what it took, so it finishes (or gives back) the same even if the
 * recipe changes or goes with a datapack reload.
 *
 * @param recipe   the crafting recipe's id, for the screen and for Lua
 * @param results  what goes into the output when it's done: the item made first, then what the recipe leaves, such as an empty bucket
 * @param paid     the items taken from the body when it was queued, given back on a cancel or when the block is broken
 * @param owner    who queued it: they get the crafting stat and triggers when it's done, as a crafting table gives them on taking
 * @param dust     the dust it took, for one of the Fabricator's own recipes; given back on a cancel
 * @param progress ticks of work done
 * @param total    ticks of work it needs
 * @param unreadResults what it makes that can't be read (an item's mod gone), as saved: written back, so it comes back with its mod
 *                 (extensibility rule 9), and handed to the Fabricator's unread list with the rest of what it delivers
 * @param unreadPaid what it took that can't be read, as saved: written back, and handed to the Fabricator's unread list on a cancel
 */
public record FabricatorJob(ResourceLocation recipe, List<ItemStack> results, List<ItemStack> paid, Optional<UUID> owner,
                            com.voidreclaimer.replicator.DustCost dust, int progress, int total, List<Tag> unreadResults, List<Tag> unreadPaid) {
    /** A stack that can't be read (an item from a mod that has gone) is kept as saved, on its own; the job and the rest of it stay. */
    public static final Codec<FabricatorJob> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("recipe").forGetter(FabricatorJob::recipe),
            ModCodecs.keepingUnread(ItemStack.CODEC, "an item a Fabricator job makes").optionalFieldOf("results", ModCodecs.Kept.none())
                    .forGetter(job -> new ModCodecs.Kept<>(job.results, job.unreadResults)),
            ModCodecs.keepingUnread(ItemStack.CODEC, "an item a Fabricator job took").optionalFieldOf("paid", ModCodecs.Kept.none())
                    .forGetter(job -> new ModCodecs.Kept<>(job.paid, job.unreadPaid)),
            UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(FabricatorJob::owner),
            com.voidreclaimer.replicator.DustCost.CODEC.optionalFieldOf("dust", com.voidreclaimer.replicator.DustCost.NONE).forGetter(FabricatorJob::dust),
            Codec.INT.optionalFieldOf("progress", 0).forGetter(FabricatorJob::progress),
            Codec.INT.optionalFieldOf("total", 1).forGetter(FabricatorJob::total)
    ).apply(instance, (recipe, results, paid, owner, dust, progress, total) -> new FabricatorJob(recipe, results.read(), paid.read(), owner, dust,
            progress, total, results.unread(), paid.unread())));

    /** A job with nothing kept unread: every new one. */
    public FabricatorJob(ResourceLocation recipe, List<ItemStack> results, List<ItemStack> paid, Optional<UUID> owner,
                         com.voidreclaimer.replicator.DustCost dust, int progress, int total) {
        this(recipe, results, paid, owner, dust, progress, total, List.of(), List.of());
    }

    public FabricatorJob {
        results = results.stream().filter(stack -> !stack.isEmpty()).map(ItemStack::copy).toList();
        paid = paid.stream().filter(stack -> !stack.isEmpty()).map(ItemStack::copy).toList();
        unreadResults = unreadResults.stream().map(Tag::copy).toList();
        unreadPaid = unreadPaid.stream().map(Tag::copy).toList();
        total = Math.max(1, total);
        progress = Math.max(0, Math.min(total, progress));
    }

    /** The item it makes, or empty when that item could not be read back. */
    public ItemStack result() {
        return results.isEmpty() ? ItemStack.EMPTY : results.get(0);
    }

    /**
     * What goes into the output when it's done: what it makes, or, when that could not be read back (an item from a mod that has gone),
     * what it took, so the player loses nothing.
     */
    public List<ItemStack> delivers() {
        return results.isEmpty() ? paid : results;
    }

    /** What can't be read, as saved, that goes with {@link #delivers}: to the Fabricator's unread list, to wait for its mod. */
    public List<Tag> unreadDelivers() {
        return results.isEmpty() ? unreadPaid : unreadResults;
    }

    /** The same job without what can't be read: what the client is sent, which shows the queue and keeps nothing. */
    public FabricatorJob withoutUnread() {
        return unreadResults.isEmpty() && unreadPaid.isEmpty() ? this : new FabricatorJob(recipe, results, paid, owner, dust, progress, total);
    }

    public boolean isDone() {
        return FabricatorRules.done(progress, total);
    }

    public float share() {
        return FabricatorRules.share(progress, total);
    }

    FabricatorJob advanced(int speed) {
        return new FabricatorJob(recipe, results, paid, owner, dust, FabricatorRules.advance(progress, total, speed), total, unreadResults, unreadPaid);
    }
}
