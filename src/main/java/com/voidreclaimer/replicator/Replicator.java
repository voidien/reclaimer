package com.voidreclaimer.replicator;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.MilestoneReachedEvent;
import com.voidreclaimer.api.event.ReplicatorJobFinishedEvent;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.api.milestone.MilestoneContext;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.HudLinks;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dyson.DysonSphereData;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModRecipeTypes;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Server side of the AI's built-in Replicator. Dust is paid when a job is queued; the head of the queue is worked on
 * every tick while the AI has power, drawing energy per second of work; finished items go straight to the inventory,
 * or into the output buffer if it is full. Milestones are checked here too.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class Replicator {
    private static final int MILESTONE_CHECK_TICKS = 20;
    /**
     * No checks right after login or respawn: the client must have its initial copy of the data first, or a
     * milestone reached while offline (e.g. one added by an update) would arrive in that copy and never be toasted.
     */
    private static final int MILESTONE_GRACE_TICKS = 40;

    private Replicator() {}

    @Nullable
    public static ReplicatorRecipe recipe(ServerPlayer player, ResourceLocation id) {
        Optional<RecipeHolder<?>> holder = player.server.getRecipeManager().byKey(id);
        return holder.filter(h -> h.value().getType() == ModRecipeTypes.REPLICATOR.get())
                .map(h -> (ReplicatorRecipe) h.value())
                .orElse(null);
    }

    /** Queues {@code id} at the cheaper of its prices the player can pay ({@link ReplicatorPrices}), taking the items a price takes. */
    public static ReplicatorLogic.QueueResult queue(ServerPlayer player, ResourceLocation id) {
        return queue(player, id, true);
    }

    /**
     * As {@link #queue(ServerPlayer, ResourceLocation)}, but a recipe with two prices is paid in dust alone whatever the body holds (a held Shift
     * on Replicate, the owner's answer of 2026-11-16: the body keeps a rare part it could have paid with). A recipe with one price has no
     * choice, and is queued as ever.
     */
    public static ReplicatorLogic.QueueResult queueDustAlone(ServerPlayer player, ResourceLocation id) {
        ReplicatorRecipe recipe = recipe(player, id);
        return recipe != null && ReplicatorPrices.dustAlone(recipe) != null ? queue(player, id, false) : queue(player, id);
    }

    /**
     * As above; with {@code takeItems} false the player's items are not looked at, so a recipe with two prices is paid in dust alone (what a
     * blueprint does: it spends dust and never takes a player's items for them). A HUD Link the inventory lacks is taken from a working core
     * that carries one ({@link CoreLinkPay}), and the job keeps where it came from.
     */
    public static ReplicatorLogic.QueueResult queue(ServerPlayer player, ResourceLocation id, boolean takeItems) {
        ReplicatorRecipe recipe = recipe(player, id);
        Optional<HudLinks.Working> core = takeItems ? HudLinks.working(Bodies.data(player)) : Optional.empty();
        CoreLinkPay.Row row = CoreLinkPay.row(takeItems ? RecipeInputs.slots(player.getInventory()) : List.of(), core);
        // The body's store pays first, then the dust stores nearby (row n1221b-tank-to-replicator), so the price is chosen from both.
        DustData own = player.getData(ModAttachments.DUST);
        List<NearbyDust.Store> stores = NearbyDust.around(player.level(), player.position());
        List<com.voidreclaimer.api.dust.DustView> held = stores.stream().map(store -> store.source().held()).toList();
        DustData pool = TankShares.pooled(own, held);
        ReplicatorPrices.Chosen chosen = recipe == null ? null
                : ReplicatorPrices.choose(recipe, pool, row.stacks(), row.inventory());
        RecipeInputs.Plan plan = chosen == null ? RecipeInputs.NOTHING : chosen.plan();
        Optional<HudLinks.Place> fromCore = row.takesCore(plan) ? core.map(HudLinks.Working::place) : Optional.empty();
        ReplicatorLogic.Queued queued = ReplicatorLogic.queue(data(player), pool, id, chosen == null ? null : chosen.recipe(),
                plan == null ? null : plan.items(), currentBody(player), player.getRandom().nextInt(), fromCore);
        if (queued.result() == ReplicatorLogic.QueueResult.QUEUED) {
            TankShares.Split split = TankShares.split(chosen.recipe().cost(), own, held);
            for (int i = 0; i < stores.size(); i++) {
                java.util.Map<ResourceLocation, Float> share = split.stores().get(i);
                if (!share.isEmpty() && !stores.get(i).source().take(share, true)) {
                    // Read a moment ago in this tick, so this can't happen; if it does, nothing is taken or paid.
                    return ReplicatorLogic.QueueResult.NOT_ENOUGH_DUST;
                }
            }
            if (fromCore.isPresent() && HudLinks.takeFrom(player, fromCore.get()).isEmpty()) {
                // The core's Link was read a moment ago in this tick, so this can't happen; if it does, nothing is taken or paid.
                return ReplicatorLogic.QueueResult.NOT_ENOUGH_ITEMS;
            }
            for (int i = 0; i < stores.size(); i++) {
                java.util.Map<ResourceLocation, Float> share = split.stores().get(i);
                if (!share.isEmpty()) {
                    stores.get(i).source().take(share, false);
                }
            }
            plan.take(row.stacks());
            store(player, queued.data());
            player.setData(ModAttachments.DUST, split.body());
        } else {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.replicator."
                    + queued.result().name().toLowerCase(java.util.Locale.ROOT)).withStyle(ChatFormatting.GRAY), true);
        }
        return queued.result();
    }

    /** The shell the player is in, or empty for the main body. */
    private static Optional<UUID> currentBody(ServerPlayer player) {
        return Links.state(player).link().map(LinkState.Link::shell);
    }

    /** Whether a shell the player owned has gone for good, or is a wreck: it can't come back for what it paid. */
    private static boolean shellGone(ServerPlayer player, UUID shell) {
        return Links.state(player).shells().stream().filter(known -> known.shell().equals(shell)).findFirst()
                .map(known -> known.gone() || known.wrecked()).orElse(true);
    }

    /**
     * What {@code body} leaves behind if it has gone: its jobs that took items end, and the dust comes back. This changes nothing yet, so
     * the caller can put the items somewhere safe first, and then {@link #settle}. A shell's go in its snapshot, and so its wreck; the
     * main body's drop with its inventory, and will go in its wreck too.
     */
    public static ReplicatorLogic.Lost leftBy(ServerPlayer player, Optional<UUID> body) {
        return ReplicatorLogic.loseBody(data(player), player.getData(ModAttachments.DUST), body, DustData.capacity(player));
    }

    /** Ends the jobs of {@link #leftBy}, once what they took is safe. What was written to the data since {@code leftBy} stays. */
    public static void settle(ServerPlayer player, ReplicatorLogic.Lost lost) {
        if (lost.ended()) {
            store(player, ReplicatorLogic.endJobs(data(player), lost));
            player.setData(ModAttachments.DUST, lost.dust());
        }
    }

    /**
     * Queued items normally go into the main body's wreck ({@code Links.leaveWreck}), and stay in the queue when the game keeps
     * inventories. A body that could not be saved falls apart instead, and they drop with the rest. Last in line, so a mod that cancels
     * the drops leaves the job alone and its items safe.
     */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    static void onDrops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.serverLevel().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY)) {
            ReplicatorLogic.Lost lost = leftBy(player, Optional.empty());
            for (ItemStack item : lost.items()) {
                event.getDrops().add(new net.minecraft.world.entity.item.ItemEntity(player.serverLevel(), player.getX(), player.getEyeY(), player.getZ(), item));
            }
            settle(player, lost);
        }
    }

    public static boolean cancel(ServerPlayer player, int index) {
        ReplicatorData before = data(player);
        if (index >= 0 && index < before.jobs().size()
                && !ReplicatorLogic.canCancel(before.jobs().get(index), currentBody(player), shell -> shellGone(player, shell))) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.replicator.other_body").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        DustData dustBefore = player.getData(ModAttachments.DUST);
        ReplicatorLogic.Queued cancelled = ReplicatorLogic.cancel(before, dustBefore, index, DustData.capacity(player));
        if (cancelled.result() != ReplicatorLogic.QueueResult.QUEUED) {
            return false;
        }
        ReplicatorData after = cancelled.data();
        ReplicatorJob job = before.jobs().get(index);
        List<ItemStack> refund = new ArrayList<>(job.items().stream().map(ItemStack::copy).toList());
        refitLink(player, refund, CoreLinkPay.home(job, currentBody(player)));
        for (ItemStack item : refund) {
            putIn(player.getInventory(), item); // what doesn't fit waits in the output
            after = ReplicatorLogic.toBuffer(after, item);
        }
        store(player, after);
        player.setData(ModAttachments.DUST, cancelled.dust());
        refundOverflow(player, job.paid(), dustBefore, cancelled.dust());
        return true;
    }

    /**
     * What of a cancelled job's dust the body's store had no room for goes back to a dust store nearby (row n1221b-tank-to-replicator: a
     * job can be paid from one), each kind whole into the nearest that takes it; what none takes is lost, as with no store near.
     */
    private static void refundOverflow(ServerPlayer player, DustCost paid, DustData before, DustData after) {
        List<NearbyDust.Store> stores = null;
        for (java.util.Map.Entry<ResourceLocation, Float> entry : paid.amounts().entrySet()) {
            ResourceLocation kind = entry.getKey();
            float over = entry.getValue() - (after.get(kind) - before.get(kind));
            if (over <= 1.0e-4f) {
                continue;
            }
            if (stores == null) {
                stores = NearbyDust.around(player.level(), player.position());
            }
            java.util.Map<ResourceLocation, Float> back = java.util.Map.of(kind, over);
            for (NearbyDust.Store store : stores) {
                if (store.source().give(back, false)) {
                    break;
                }
            }
        }
    }

    /**
     * Fits the last HUD Link among {@code stacks} back on the core at {@code home}, when that core is still there, working and carries none
     * ({@link HudLinks#fitAt}); one that went in leaves the list. Returns whether one did.
     */
    private static boolean refitLink(ServerPlayer player, List<ItemStack> stacks, Optional<HudLinks.Place> home) {
        if (home.isEmpty()) {
            return false;
        }
        for (int i = stacks.size() - 1; i >= 0; i--) {
            if (com.voidreclaimer.api.body.HudLink.isLink(stacks.get(i))) {
                boolean fitted = HudLinks.fitAt(player, stacks.get(i), home.get());
                if (stacks.get(i).isEmpty()) {
                    stacks.remove(i);
                }
                return fitted;
            }
        }
        return false;
    }

    /**
     * Cancels the job the screen named: the one with {@code id} wherever it is now, so a click on a queue that has moved on since (a
     * double-click, the job ahead finishing) cancels that job or nothing, never the one behind it; a job saved before ids by its place
     * {@code index} and {@code recipe} ({@link ReplicatorLogic#named}).
     */
    public static boolean cancel(ServerPlayer player, int index, ResourceLocation recipe, int id) {
        int at = ReplicatorLogic.named(data(player).jobs(), index, recipe, id);
        return at >= 0 && cancel(player, at);
    }

    /**
     * Moves the job the screen named (as {@link #cancel(ServerPlayer, int, ResourceLocation, int)}) from {@code from}, where the screen saw it
     * as it sent the move, to {@code to} ({@link ReplicatorLogic#moveNamed}). Returns whether the queue changed.
     */
    public static boolean move(ServerPlayer player, int from, int to, ResourceLocation recipe, int id) {
        ReplicatorData data = data(player);
        ReplicatorData moved = ReplicatorLogic.moveNamed(data, from, to, recipe, id);
        if (moved == data) {
            return false;
        }
        store(player, moved);
        return true;
    }

    /** Moves queued job {@code from} to {@code to} (see {@link ReplicatorLogic#reorder}). Returns whether the queue changed. */
    public static boolean move(ServerPlayer player, int from, int to) {
        ReplicatorData data = data(player);
        ReplicatorData moved = ReplicatorLogic.reorder(data, from, to);
        if (moved == data) {
            return false;
        }
        store(player, moved);
        return true;
    }

    /**
     * Puts as much of {@code stack} in {@code inventory} as fits and shrinks it to the rest. One at a time: a creative player's own
     * {@code add} destroys what it has no room for.
     */
    static void putIn(Inventory inventory, ItemStack stack) {
        while (!stack.isEmpty() && (inventory.getFreeSlot() >= 0 || inventory.getSlotWithRemainingSpace(stack) >= 0)) {
            inventory.add(stack.split(1));
        }
    }

    /** Moves as much of the output buffer as fits into the inventory. */
    public static void collect(ServerPlayer player) {
        ReplicatorData data = data(player);
        List<ItemStack> remaining = new ArrayList<>();
        for (ItemStack stack : data.buffer()) {
            ItemStack copy = stack.copy();
            putIn(player.getInventory(), copy);
            if (!copy.isEmpty()) {
                remaining.add(copy);
            }
        }
        store(player, data.withBuffer(remaining));
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()) {
            return;
        }
        // On the death screen it waits: what a job finished there would go in the dead body's inventory, which the respawn does not bring.
        if (!player.isAlive()) {
            return;
        }
        if (player.tickCount >= MILESTONE_GRACE_TICKS && player.tickCount % MILESTONE_CHECK_TICKS == 0) {
            checkMilestones(player);
            ObjectivesSync.send(player);
        }
        ReplicatorData data = data(player);
        if (data.jobs().isEmpty()) {
            return;
        }
        ReplicatorJob job = data.current();
        if (job.unreadable() && !job.waitsForMod()) {
            // It makes nothing at all, so it can never finish: it gives back what it took, as a cancel does, once the body that paid can take it.
            // One whose results are a gone mod's waits for that mod instead (ReplicatorLogic.tick, i146).
            if (ReplicatorLogic.canCancel(job, currentBody(player), shell -> shellGone(player, shell)) && cancel(player, 0)) {
                player.displayClientMessage(Component.translatable("message.void_reclaimer.replicator.unreadable", job.recipe().toString())
                        .withStyle(ChatFormatting.GRAY), false);
            }
            return;
        }
        ReplicatorLogic.Tick tick = ReplicatorLogic.tick(data, Energy.canPowerSystems(player), com.voidreclaimer.station.Stations.replicatorSteps(player));
        if (tick.worked()) {
            Energy.consume(player, (float) (Config.REPLICATOR_ENERGY.get() / 20.0));
        }
        ReplicatorData updated = tick.data();
        if (!tick.finished().isEmpty() && job != null) {
            Component name = tick.finished().get(0).getHoverName();
            ReplicatorJobFinishedEvent finished = NeoForge.EVENT_BUS.post(
                    new ReplicatorJobFinishedEvent(player, job.recipe(), tick.finished()));
            List<ItemStack> outputs = new ArrayList<>(finished.getOutputs());
            // A job that took the core's HUD Link fits the Link it makes there (n1215l-mk2-core-fit).
            boolean fitted = refitLink(player, outputs, CoreLinkPay.home(job, currentBody(player)));
            for (ItemStack made : outputs) {
                ItemStack output = com.voidreclaimer.blueprint.PackSchematics.sized(player.server, made);
                putIn(player.getInventory(), output);
                updated = ReplicatorLogic.toBuffer(updated, output);
            }
            player.displayClientMessage(Component.translatable(fitted ? "message.void_reclaimer.replicator.done_fitted" : "message.void_reclaimer.replicator.done", name)
                    .withStyle(ChatFormatting.AQUA), true);
        }
        if (!updated.equals(data)) {
            // Progress is shown live in the open screen, so sync every change; it's one small packet per tick.
            store(player, updated);
        }
    }

    /** Gives {@code player} a milestone by other means than reaching it, with its toast and log. */
    public static void grant(ServerPlayer player, ResourceKey<Milestone> milestone) {
        ReplicatorData data = data(player);
        if (!data.isUnlocked(milestone)) {
            store(player, data.withUnlocked(milestone));
            NeoForge.EVENT_BUS.post(new MilestoneReachedEvent(player, milestone));
        }
    }

    /** What a milestone check sees for {@code player} with {@code data}: their dust, blocks, items and places, and the world's state. */
    public static MilestoneContext context(ServerPlayer player, ReplicatorData data) {
        com.voidreclaimer.relic.Archive archive = com.voidreclaimer.relic.Archives.of(player.server);
        java.util.Set<net.minecraft.resources.ResourceLocation> had = new java.util.HashSet<>();
        for (ResourceKey<Milestone> key : data.unlocked()) {
            had.add(key.location());
        }
        DysonSphereData sphere = DysonSphereData.of(player.serverLevel());
        return new MilestoneContext(player.getData(ModAttachments.DUST), player.getData(ModAttachments.DUST_COLLECTED), data.blocksPlaced(), DustData.capacity(player),
                sphere.tier(), java.util.Set.copyOf(data.itemsMade()), java.util.Set.copyOf(data.dimensionsVisited()),
                com.voidreclaimer.earth.EarthRestoration.map(player.server).count(),
                com.voidreclaimer.earth.ClimateShield.isUp(player.server), archive.decoded(), com.voidreclaimer.relic.Archives.complete(player.registryAccess(), archive), had)
                .withDysonTrusses(sphere.trusses()).withDysonLaunched(sphere.launched())
                .withDiscovered(java.util.Set.copyOf(player.getData(ModAttachments.DISCOVERY_FINDS).types()));
    }

    public static void checkMilestones(ServerPlayer player) {
        ReplicatorData data = trackItems(player, data(player));
        MilestoneContext context = context(player, data);
        ReplicatorData updated = data;
        List<ResourceKey<Milestone>> reached = new ArrayList<>();
        java.util.Set<net.minecraft.resources.ResourceLocation> had = new java.util.HashSet<>(context.reached());
        for (Milestones.Entry entry : Milestones.all(player.registryAccess())) {
            if (!updated.isUnlocked(entry.key()) && entry.milestone().isReached(context)) {
                updated = updated.withUnlocked(entry.key());
                reached.add(entry.key());
                // A milestone that follows this one can come in the same check: they are checked in order.
                had.add(entry.key().location());
                context = context.withReached(had);
            }
        }
        if (updated != data) {
            store(player, updated);
        }
        for (ResourceKey<Milestone> milestone : reached) {
            NeoForge.EVENT_BUS.post(new MilestoneReachedEvent(player, milestone));
        }
    }

    /** Records the items some unreached milestone asks for that the player is holding right now (inventory, armor, offhand). */
    private static ReplicatorData trackItems(ServerPlayer player, ReplicatorData data) {
        java.util.Set<net.minecraft.resources.ResourceLocation> wanted = Milestones.itemsWanted(player.registryAccess(), data::isUnlocked);
        wanted.removeAll(data.itemsMade());
        if (wanted.isEmpty()) {
            return data;
        }
        ReplicatorData updated = data;
        for (ItemStack stack : player.getInventory().items) {
            updated = noteItem(stack, wanted, updated);
        }
        for (ItemStack stack : player.getInventory().offhand) {
            updated = noteItem(stack, wanted, updated);
        }
        for (ItemStack stack : player.getInventory().armor) {
            updated = noteItem(stack, wanted, updated);
        }
        for (ItemStack stack : data.buffer()) {
            updated = noteItem(stack, wanted, updated);
        }
        if (updated != data) {
            store(player, updated);
        }
        return updated;
    }

    private static ReplicatorData noteItem(ItemStack stack, java.util.Set<net.minecraft.resources.ResourceLocation> wanted, ReplicatorData data) {
        if (stack.isEmpty()) {
            return data;
        }
        net.minecraft.resources.ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        return wanted.contains(id) ? data.withItemMade(id) : data;
    }

    /**
     * Records the dimension the player stands in, for milestones about setting foot somewhere. Only records: the
     * periodic check on the player tick grants the milestone, after the login grace period like every other one.
     */
    public static void noteDimension(ServerPlayer player) {
        ReplicatorData data = data(player);
        ReplicatorData updated = data.withDimensionVisited(player.level().dimension().location());
        if (updated != data) {
            store(player, updated);
        }
    }

    @SubscribeEvent
    static void onChangedDimension(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            noteDimension(player);
        }
    }

    @SubscribeEvent
    static void onLoggedIn(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            noteDimension(player);
        }
    }

    /** Counts a block the player placed, for block-placing milestones. Stops once every such milestone is satisfied. */
    public static void countBlockPlaced(ServerPlayer player) {
        ReplicatorData data = data(player);
        if (data.blocksPlaced() < Milestones.blocksNeeded(player.registryAccess())) {
            store(player, data.withBlocksPlaced(data.blocksPlaced() + 1));
        }
    }

    @SubscribeEvent
    static void onBlockPlaced(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            countBlockPlaced(player);
        }
    }

    public static ReplicatorData data(ServerPlayer player) {
        return player.getData(ModAttachments.REPLICATOR);
    }

    public static void store(ServerPlayer player, ReplicatorData data) {
        List<ResourceKey<Milestone>> before = player.getData(ModAttachments.REPLICATOR).unlocked();
        // Setting it sends it to the client: a sync after it sent the whole of it a second time (2026-12-01).
        player.setData(ModAttachments.REPLICATOR, data);
        // Every way a milestone comes or goes passes here (play, grant, commands), so its designs are marked new here.
        if (!before.equals(data.unlocked())) {
            NewDesigns.unlockedChanged(player, before, data.unlocked());
        }
    }
}
