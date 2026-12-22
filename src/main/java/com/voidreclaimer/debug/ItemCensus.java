package com.voidreclaimer.debug;

import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.runner.RunnerFilters;
import com.voidreclaimer.body.runner.RunnerTrip;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.link.BodySnapshot;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Counts items, by kind, so that a test or a person can say nothing appeared or vanished on the way from one place to another. A
 * kind is the item with its components, so an artifact or a worn section swapped for a plain one is a change. A stack that differs
 * from a plain one shows with a mark after its id, the same for the same stack.
 * It counts everything a body carries: armor, offhand, the stack on the cursor, and the sections, modules and pending items of
 * the body itself, and what the Replicator holds: items a queued job took, and its output. Dropped items are only counted when
 * asked for, with {@link #nearby}, which also counts what a Fabricator nearby holds. What they keep that can't be read (an item's mod gone)
 * is counted too, each stack by its id behind {@link #UNREAD}: a gone mod's items show in a change by name, and are not quietly left out.
 */
public record ItemCensus(Map<String, Integer> counts) {
    /** What a saved item that can't be read is counted as, before its id: {@code "unread gone_mod:part"}. */
    public static final String UNREAD = "unread ";

    public static ItemCensus of(ServerPlayer player) {
        Map<String, Integer> counts = new HashMap<>();
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            add(counts, inventory.getItem(slot));
        }
        add(counts, player.containerMenu.getCarried());
        add(counts, Bodies.data(player), player.registryAccess());
        com.voidreclaimer.replicator.ReplicatorData replicator = com.voidreclaimer.replicator.Replicator.data(player);
        replicator.jobs().forEach(job -> {
            job.items().forEach(stack -> add(counts, stack));
            job.unreadItems().forEach(saved -> addUnread(counts, saved));
        });
        replicator.buffer().forEach(stack -> add(counts, stack));
        replicator.unreadJobs().forEach(job -> addUnreadJob(counts, job));
        replicator.unreadItems().forEach(saved -> addUnread(counts, saved));
        return new ItemCensus(counts);
    }

    public static ItemCensus of(BodySnapshot snapshot, HolderLookup.Provider registries) {
        Map<String, Integer> counts = new HashMap<>();
        ListTag items = snapshot.items();
        for (int i = 0; i < items.size(); i++) {
            CompoundTag saved = items.getCompound(i);
            ItemStack.parse(registries, saved).ifPresentOrElse(stack -> add(counts, stack), () -> addUnread(counts, saved));
        }
        add(counts, snapshot.body(), registries);
        return new ItemCensus(counts);
    }

    /**
     * What waits in the main body while the player is in a shell or a drone (the owner's idea n1117h-census-counts-link): a link, a
     * hop or a wake moves items between the body flown and that one, so a count of the player alone shows them vanish. Nothing when
     * the player isn't linked. A main body that can't be read is still counted, from its saved items: each that can be read by kind,
     * the rest behind {@link #UNREAD}, as a docked body kept unread is.
     */
    public static ItemCensus inLink(ServerPlayer player) {
        var link = player.getData(com.voidreclaimer.registry.ModAttachments.LINK).link();
        if (link.isEmpty()) {
            return new ItemCensus(Map.of());
        }
        HolderLookup.Provider registries = player.registryAccess();
        CompoundTag home = link.get().home();
        var snapshot = BodySnapshot.load(home, registries);
        if (snapshot.isPresent()) {
            return of(snapshot.get(), registries);
        }
        Map<String, Integer> counts = new HashMap<>();
        List<Tag> saved = new java.util.ArrayList<>(home.getList("items", Tag.TAG_COMPOUND));
        saved.addAll(BodyData.savedItems(home.get("body")));
        saved.forEach(item -> ItemStack.parse(registries, item).ifPresentOrElse(stack -> add(counts, stack), () -> addUnread(counts, item)));
        return new ItemCensus(counts);
    }

    /**
     * Items within {@code range} blocks of {@code player}: a stack on the floor has not vanished, nor has one in a Fabricator, whose
     * queued jobs took it or whose output holds it (readable or not, as {@link #of(ServerPlayer)} counts the Replicator). Entity
     * lookups only see ticking chunks; a Fabricator is counted in any chunk already loaded, and none is loaded for it. One aboard a
     * ship counts where the ship carries it, not where its plot is (as {@code DebugCharge.near} finds blocks aboard).
     */
    public static ItemCensus nearby(ServerPlayer player, double range) {
        Map<String, Integer> counts = new HashMap<>();
        AABB area = player.getBoundingBox().inflate(range);
        ServerLevel level = player.serverLevel();
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, area)) {
            add(counts, item.getItem());
        }
        for (int x = SectionPos.blockToSectionCoord(area.minX); x <= SectionPos.blockToSectionCoord(area.maxX); x++) {
            for (int z = SectionPos.blockToSectionCoord(area.minZ); z <= SectionPos.blockToSectionCoord(area.maxZ); z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    if (entity instanceof FabricatorBlockEntity fabricator && area.contains(Vec3.atCenterOf(fabricator.getBlockPos()))
                            && !Ships.inPlots(level, fabricator.getBlockPos())) {
                        add(counts, fabricator);
                    }
                }
            }
        }
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container != null) {
            for (var any : List.copyOf(container.getAllSubLevels())) {
                if (!(any instanceof ServerSubLevel ship) || ship.isRemoved()) {
                    continue;
                }
                // Only the ship's loaded plot chunks, so this loads nothing either.
                for (BlockPos pos : Ships.blocksOf(level, ship)) {
                    if (area.contains(ship.logicalPose().transformPosition(Vec3.atCenterOf(pos)))
                            && level.getBlockEntity(pos) instanceof FabricatorBlockEntity fabricator) {
                        add(counts, fabricator);
                    }
                }
            }
        }
        return new ItemCensus(counts);
    }

    /** Both counted together: a swap moves things between two places, so only the total has to stay the same. */
    public ItemCensus plus(ItemCensus other) {
        Map<String, Integer> total = new HashMap<>(counts);
        other.counts.forEach((item, count) -> total.merge(item, count, Integer::sum));
        return new ItemCensus(total);
    }

    /** How many items in all. */
    public int total() {
        return counts.values().stream().mapToInt(Integer::intValue).sum();
    }

    /** What is different from {@code earlier}, kind by kind in a fixed order: positive for items that appeared, negative for items that vanished. */
    public Map<String, Integer> since(ItemCensus earlier) {
        Map<String, Integer> changes = new TreeMap<>();
        counts.forEach((item, count) -> changes.put(item, count));
        earlier.counts.forEach((item, count) -> changes.merge(item, -count, Integer::sum));
        changes.values().removeIf(change -> change == 0);
        return changes;
    }

    /**
     * A body's items, with those of the bodies docked in it, kept unread or not. An item of a docked body that can't be read is counted
     * by what it is when it can be read, as a wreck holding it counts it.
     */
    private static void add(Map<String, Integer> counts, BodyData outer, HolderLookup.Provider registries) {
        for (BodyData body : outer.bodies()) {
            body.sections().values().forEach(stack -> add(counts, stack));
            body.modules().values().forEach(stack -> add(counts, stack));
            body.pending().forEach(stack -> add(counts, stack));
            BodyData.Unread unread = body.unread();
            unread.sections().forEach(saved -> addUnread(counts, saved));
            unread.modules().forEach(saved -> addUnread(counts, saved));
            unread.pending().forEach(saved -> addUnread(counts, saved));
            unread.docked().forEach(saved -> BodyData.savedItems(saved).forEach(item -> ItemStack.parse(registries, item)
                    .ifPresentOrElse(stack -> add(counts, stack), () -> addUnread(counts, item))));
        }
    }

    /** What a Fabricator holds: what its jobs took (not what they make) and its output, with what of each it can't read. */
    private static void add(Map<String, Integer> counts, FabricatorBlockEntity fabricator) {
        fabricator.jobs().forEach(job -> {
            job.paid().forEach(stack -> add(counts, stack));
            job.unreadPaid().forEach(saved -> addUnread(counts, saved));
        });
        fabricator.unreadJobs().forEach(job -> {
            if (job instanceof CompoundTag compound) {
                addUnread(counts, compound.get("paid"));
            }
        });
        for (int slot = 0; slot < fabricator.output().getSlots(); slot++) {
            add(counts, fabricator.output().getStackInSlot(slot));
        }
        fabricator.unreadOutput().forEach(saved -> addUnread(counts, saved));
    }

    /**
     * Counts the saved items in {@code tag} that can't be read, as a body, the Replicator or a job keeps them: a compound with an {@code id} is one stack,
     * counted once whatever its components hold (as a readable stack is), and anything else is looked through, so an entry that holds an item under a key
     * and a list of items both count. A tag with no item in it counts nothing.
     */
    static void addUnread(Map<String, Integer> counts, @Nullable Tag tag) {
        if (tag instanceof CompoundTag compound) {
            if (compound.contains("id", Tag.TAG_STRING)) {
                int count = compound.contains("count", Tag.TAG_ANY_NUMERIC) ? Math.max(1, compound.getInt("count")) : 1;
                counts.merge(UNREAD + compound.getString("id"), count, Integer::sum);
            } else {
                compound.getAllKeys().forEach(key -> addUnread(counts, compound.get(key)));
            }
        } else if (tag instanceof ListTag list) {
            list.forEach(element -> addUnread(counts, element));
        }
    }

    /** What a Replicator job that can't be read took: its {@code items}, which is all the census counts of a readable one (not what it makes). */
    static void addUnreadJob(Map<String, Integer> counts, Tag job) {
        if (job instanceof CompoundTag compound) {
            addUnread(counts, compound.get("items"));
        }
    }

    /**
     * A stack, by its kind. A Runner pack counts without where its bot is and what its two filter slots show, and what is really in it on its
     * own: the stack on the bot's hooks, and a filter item in a slot (a picture of an item is none). So a stack the bot takes from the
     * inventory, or brings back, has not vanished or appeared, nor has the pack changed.
     */
    private static void add(Map<String, Integer> counts, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        RunnerTrip trip = stack.get(ModDataComponents.RUNNER_TRIP.get());
        RunnerFilters filters = stack.get(ModDataComponents.RUNNER_FILTERS.get());
        if (trip == null && filters == null) {
            counts.merge(kind(stack), stack.getCount(), Integer::sum);
            return;
        }
        ItemStack bare = stack.copy();
        bare.remove(ModDataComponents.RUNNER_TRIP.get());
        bare.remove(ModDataComponents.RUNNER_FILTERS.get());
        counts.merge(kind(bare), bare.getCount(), Integer::sum);
        if (trip != null) {
            add(counts, trip.carried());
        }
        for (int slot = 0; filters != null && slot < RunnerFilters.SLOTS; slot++) {
            if (RunnerFilters.isFilterItem(filters.in(slot))) {
                add(counts, filters.in(slot));
            }
        }
    }

    private static String kind(ItemStack stack) {
        String item = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        return stack.getComponentsPatch().isEmpty() ? item : item + " #" + Integer.toHexString(stack.getComponentsPatch().hashCode());
    }
}
