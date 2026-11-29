package com.voidreclaimer.fabricator;

import com.voidreclaimer.Config;
import com.voidreclaimer.replicator.RecipeInputs;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.GameRules;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/**
 * A job queued with no body, which is how a computer queues one ({@code FabricatorPeripheral}): paid from the storage touching the
 * Fabricator alone ({@link StorageLinks}). What it can do is what a player can, less what only a body has: a computer holds no dust, so a
 * recipe that takes dust is paid from the dust sources touching the Fabricator or aboard its ship (a Dust Tank: {@link DustLinks}) and refused
 * ({@code MISSING_DUST}) when they hold too little; it has reached no milestone and learned no recipe of its own, so it uses the
 * placer's: a recipe behind a milestone, or any crafting recipe in a world that limits crafting to known recipes, is {@code LOCKED}
 * unless the player who placed the Fabricator is in the game and has reached that milestone, or learned that recipe (the owner's
 * answers of 2026-11-14 and 2026-11-15, "Milestone recipes too, once the owner has reached the milestone"); and it has no body energy, so a job costs
 * Forge Energy instead (the owner's answer of 2026-11-14, "Charge the Fabricator's FE buffer per job"): {@code fabricator.fePerEnergy} for
 * each unit of energy the recipe would cost a body, taken when the job is queued from the buffer and, for what it lacks, from the
 * batteries touching the Fabricator ({@code LOW_POWER} when they hold too little); Forge Energy also makes the job faster, as for any job.
 * A job has no owner, so no one is credited with the crafting stat. The same
 * checks run in the same order as for a player's queue, and addons are asked ({@link com.voidreclaimer.api.event.FabricatorJobQueuedEvent})
 * with NeoForge's fake player, so one that refuses a job refuses a computer's as well.
 *
 * <p>A player at the Fabricator's screen from afar ({@link com.voidreclaimer.link.FarMenus}) queues the same way, paid from the storage, with
 * two differences, both theirs (the owner's answer of 2026-11-18, {@code n1117h-far-fab-computer}: "Use my milestones from afar, still paying
 * from the storage"): the milestones and known recipes are the opener's, not the placer's, so a Fabricator nobody placed works from afar as
 * at the block; and the dust comes from the blocks alone ({@link DustLinks#blocksAround}), never a body, the placer's included, so nothing
 * moves to or from a body. Addons are still asked with NeoForge's fake player.
 */
public final class StorageCrafting {
    private StorageCrafting() {}

    /** The Forge Energy a job of cost {@code fe} has to pay with, for {@link FabricatorRules#check}: nothing is looked up when it costs none. */
    private static float held(FabricatorBlockEntity fabricator, int fe) {
        return fe <= 0 ? 0f : (float) fabricator.availableEnergy();
    }

    /** The row a computer's job is paid from: the storage touching {@code fabricator}, no body. */
    private static PayPool pool(ServerLevel level, FabricatorBlockEntity fabricator) {
        // A Fabricator set to pay from the body alone has no storage for a computer to pay from.
        return PayPool.of(List.of(), fabricator.pay().usesStorage() ? StorageLinks.around(level, fabricator.getBlockPos()) : List.of(),
                Config.FABRICATOR_STORAGE_SLOTS.get());
    }

    /** The dust sources a job is paid from: for a computer, every one touching it, the placer's body near it last; from afar, the blocks alone. */
    private static List<com.voidreclaimer.api.dust.DustSource> dust(ServerLevel level, FabricatorBlockEntity fabricator, @Nullable ServerPlayer opener) {
        return opener != null ? DustLinks.blocksAround(level, fabricator.getBlockPos()) : DustLinks.around(level, fabricator.getBlockPos());
    }

    /**
     * Queues recipe {@code id} at {@code fabricator} for a computer, paid from its storage, when {@code pay}; else only answers what that
     * would be, and changes nothing (addons are not asked). {@code QUEUED} when it was (or would be).
     */
    public static FabricatorRules.Result craft(ServerLevel level, FabricatorBlockEntity fabricator, ResourceLocation id, boolean pay) {
        return craft(level, fabricator, id, pay, null);
    }

    /**
     * As {@link #craft(ServerLevel, FabricatorBlockEntity, ResourceLocation, boolean)}, for {@code opener} at the screen from afar: their
     * milestones and known recipes, and dust from the blocks alone. A null opener is a computer.
     */
    public static FabricatorRules.Result craft(ServerLevel level, FabricatorBlockEntity fabricator, ResourceLocation id, boolean pay, @Nullable ServerPlayer opener) {
        int queued = fabricator.jobs().size();
        int most = Config.FABRICATOR_QUEUE.get();
        PayPool pool = pool(level, fabricator);
        RecipeHolder<FabricatingRecipe> own = Fabricator.fabricating(level, id);
        FabricatorRules.Result result;
        List<ItemStack> results;
        RecipeInputs.Plan plan;
        com.voidreclaimer.replicator.DustCost cost;
        int ticks;
        int fe;
        if (own != null) {
            FabricatingRecipe recipe = own.value();
            fe = FabricatorRules.feCost(recipe.energy(), Config.FABRICATOR_FE_PER_ENERGY.get());
            result = FabricatorRules.check(true, reached(level, fabricator, recipe, opener), queued, most, false, false, held(fabricator, fe), fe);
            if (result == FabricatorRules.Result.QUEUED && !DustPay.canPay(dust(level, fabricator, opener), recipe.cost())) {
                result = FabricatorRules.Result.MISSING_DUST;
            }
            plan = result == FabricatorRules.Result.QUEUED ? Fabricator.planOwn(pool.stacks(), pool.storageSlots(), recipe) : null;
            if (result == FabricatorRules.Result.QUEUED && plan == null) {
                result = FabricatorRules.Result.MISSING_ITEMS;
            } else if (result == FabricatorRules.Result.QUEUED && !FabricatorBlockEntity.fitsEmpty(recipe.results())) {
                result = FabricatorRules.Result.NOT_A_RECIPE;
            }
            results = recipe.results();
            cost = recipe.cost();
            ticks = recipe.ticks();
        } else {
            RecipeHolder<CraftingRecipe> holder = Fabricator.recipe(level, id);
            boolean known = holder == null || !level.getGameRules().getBoolean(GameRules.RULE_LIMITED_CRAFTING) || knows(level, fabricator, id, opener);
            fe = FabricatorRules.feCost(Config.FABRICATOR_ENERGY.get().floatValue(), Config.FABRICATOR_FE_PER_ENERGY.get());
            result = FabricatorRules.check(holder != null, known, queued, most, false, false, held(fabricator, fe), fe);
            Fabricator.Payment payment = result == FabricatorRules.Result.QUEUED ? Fabricator.plan(pool.stacks(), holder.value(), level, pool.storageSlots()) : null;
            if (result == FabricatorRules.Result.QUEUED && payment == null) {
                result = FabricatorRules.Result.MISSING_ITEMS;
            } else if (result == FabricatorRules.Result.QUEUED && (payment == Fabricator.CANT_LAY_OUT || !FabricatorBlockEntity.fitsEmpty(payment.results()))) {
                result = FabricatorRules.Result.NOT_A_RECIPE;
            }
            plan = payment == null || payment == Fabricator.CANT_LAY_OUT ? null : payment.plan();
            results = payment == null || payment == Fabricator.CANT_LAY_OUT ? List.of() : payment.results();
            cost = com.voidreclaimer.replicator.DustCost.NONE;
            ticks = Config.FABRICATOR_CRAFT_TICKS.get();
        }
        if (result != FabricatorRules.Result.QUEUED || !pay) {
            return result;
        }
        List<ItemStack> asked = Fabricator.asked(FakePlayerFactory.getMinecraft(level), fabricator, id, results);
        if (asked == null) {
            return FabricatorRules.Result.REFUSED;
        }
        // Forge Energy next, from the buffer and the batteries touching it: a computer has no body to pay energy with. Put back if the rest fails.
        if (!fabricator.spendEnergy(fe)) {
            return FabricatorRules.Result.LOW_POWER;
        }
        // Dust, from the sources touching it or aboard (a Dust Tank): a computer has none of its own. Put back if the items fail.
        List<com.voidreclaimer.api.dust.DustSource> sources = cost.isFree() ? List.of() : dust(level, fabricator, opener);
        var paidDust = DustPay.pay(sources, cost);
        if (paidDust == null) {
            fabricator.refundEnergy(fe);
            return FabricatorRules.Result.MISSING_DUST;
        }
        // What the storage pays, noted before the pool is taken from: a cancel gives each item back to where it came from.
        List<ItemStack> fromStorage = pool.storagePart(plan);
        if (!pool.take(plan, Fabricator.spillAt(level, fabricator))) {
            DustPay.unpay(sources, paidDust);
            fabricator.refundEnergy(fe);
            return FabricatorRules.Result.MISSING_ITEMS;
        }
        fabricator.add(new FabricatorJob(id, asked, plan.items(), Optional.empty(), cost, 0, ticks, fromStorage, BodyDust.shares(sources, paidDust)));
        return FabricatorRules.Result.QUEUED;
    }

    /**
     * What the storage is short of for recipe {@code id}: one {@link Fabricator.Need} for each ingredient it hasn't enough of, each with
     * what is missing. Empty when it has it all, or the id is no recipe the Fabricator runs. Dust is not counted: the dust sources are asked at the queue.
     */
    public static List<Fabricator.Need> missing(ServerLevel level, FabricatorBlockEntity fabricator, ResourceLocation id) {
        List<ItemStack> stored = pool(level, fabricator).stacks();
        RecipeHolder<FabricatingRecipe> own = Fabricator.fabricating(level, id);
        List<Fabricator.Need> needs;
        if (own != null) {
            needs = Fabricator.ownNeeds(stored, own.value());
        } else {
            RecipeHolder<CraftingRecipe> holder = Fabricator.recipe(level, id);
            needs = holder == null ? List.of() : Fabricator.needs(stored, holder.value());
        }
        return needs.stream().filter(need -> need.missing() > 0).toList();
    }

    /**
     * Whether a computer may use the pattern for recipe {@code id}: it has reached no milestone and learned no recipe, so it uses the
     * placer's (from afar, the opener's). One of ours behind a milestone is out of its reach unless that player has reached it
     * ({@link #reached}), and so is any crafting recipe in a world that limits crafting to known recipes unless they have learned it
     * ({@link #knows}).
     */
    private static boolean computerMay(ServerLevel level, FabricatorBlockEntity fabricator, ResourceLocation id, @Nullable ServerPlayer opener) {
        RecipeHolder<FabricatingRecipe> own = Fabricator.fabricating(level, id);
        if (own != null) {
            return reached(level, fabricator, own.value(), opener);
        }
        return !level.getGameRules().getBoolean(GameRules.RULE_LIMITED_CRAFTING) || knows(level, fabricator, id, opener);
    }

    /** Whose milestones and known recipes a job uses: the opener from afar, else (a computer's) the placer when in the game, else null. */
    @Nullable
    private static ServerPlayer whose(ServerLevel level, FabricatorBlockEntity fabricator, @Nullable ServerPlayer opener) {
        return opener != null ? opener : placer(level, fabricator);
    }

    /** The player who placed the Fabricator, when they are in the game; else null (nobody placed it, or they are away). */
    @Nullable
    private static ServerPlayer placer(ServerLevel level, FabricatorBlockEntity fabricator) {
        java.util.Optional<java.util.UUID> owner = fabricator.owner();
        if (owner.isEmpty() || level.getServer() == null) {
            return null;
        }
        return level.getServer().getPlayerList().getPlayer(owner.get());
    }

    /**
     * Whether a computer may run our recipe {@code recipe}: it has no milestone, or the player who placed the Fabricator is in the game
     * and has reached it (the owner's answer of 2026-11-15: "Milestone recipes too, once the owner has reached the milestone"). A
     * Fabricator nobody placed, or placed before it remembered, or whose placer is away, leaves a computer only the recipes with none.
     * From afar it is the opener who must have reached it.
     */
    private static boolean reached(ServerLevel level, FabricatorBlockEntity fabricator, FabricatingRecipe recipe, @Nullable ServerPlayer opener) {
        if (recipe.milestone().isEmpty()) {
            return true;
        }
        ServerPlayer player = whose(level, fabricator, opener);
        return player != null && Fabricator.unlocked(player, recipe);
    }

    /**
     * Whether the player who placed the Fabricator is in the game and has learned crafting recipe {@code id}: what a computer's job may use
     * in a world that limits crafting to known recipes (the owner's answer of 2026-11-14). Nobody placed it, or they are away: no. From
     * afar it is the opener who must have learned it.
     */
    private static boolean knows(ServerLevel level, FabricatorBlockEntity fabricator, ResourceLocation id, @Nullable ServerPlayer opener) {
        ServerPlayer player = whose(level, fabricator, opener);
        return player != null && player.getRecipeBook().contains(id);
    }

    private static List<ResourceLocation> savedRecipes(FabricatorBlockEntity fabricator) {
        return fabricator.savedPatterns().stream().map(SavedPattern::recipe).toList();
    }

    /**
     * What a tree of {@code count} of {@code item} would come to for a computer: planned from the Fabricator's saved patterns over what the
     * storage touching it holds, the patterns a computer may use ({@link #computerMay}). Changes nothing, and does not look at the queue
     * or the dust sources, which {@link #queueTree} asks.
     */
    public static TreeRecipes.Quote quoteTree(ServerLevel level, FabricatorBlockEntity fabricator, ResourceLocation item, long count) {
        return TreeRecipes.quote(level, savedRecipes(fabricator), id -> computerMay(level, fabricator, id, null), pool(level, fabricator).stacks(), item, count);
    }

    /**
     * Queues the tree as ONE job, as a player's is ({@link Fabricator#queueTree}), but paid as a computer pays: from the storage touching
     * the Fabricator alone, the dust from the sources touching it or aboard its ship, and no body energy; the job has no owner. The queue's
     * room is checked first, then the dust, then addons (asked as for a player's job, with NeoForge's fake player), then the payment, and
     * nothing is taken when any step fails.
     */
    public static Fabricator.TreeOutcome queueTree(ServerLevel level, FabricatorBlockEntity fabricator, ResourceLocation item, long count) {
        return queueTree(level, fabricator, item, count, null);
    }

    /**
     * As {@link #queueTree(ServerLevel, FabricatorBlockEntity, ResourceLocation, long)}, for {@code opener} at the screen from afar: their
     * milestones and known recipes, and dust from the blocks alone. A null opener is a computer.
     */
    public static Fabricator.TreeOutcome queueTree(ServerLevel level, FabricatorBlockEntity fabricator, ResourceLocation item, long count,
            @Nullable ServerPlayer opener) {
        PayPool pool = pool(level, fabricator);
        TreeRecipes.Quote quote = TreeRecipes.quote(level, savedRecipes(fabricator), id -> computerMay(level, fabricator, id, opener), pool.stacks(), item, count);
        if (quote instanceof TreeRecipes.Quote.Cannot cannot) {
            return new Fabricator.TreeOutcome.Cannot(cannot.why());
        }
        if (quote instanceof TreeRecipes.Quote.NoRoom) {
            return new Fabricator.TreeOutcome.NoRoom();
        }
        if (!(quote instanceof TreeRecipes.Quote.Ready ready)) {
            return new Fabricator.TreeOutcome.Refused(FabricatorRules.Result.MISSING_ITEMS);
        }
        int fe = FabricatorRules.feCost(ready.energy(), Config.FABRICATOR_FE_PER_ENERGY.get());
        FabricatorRules.Result check = FabricatorRules.check(true, true, fabricator.jobs().size(), Config.FABRICATOR_QUEUE.get(), false, false, held(fabricator, fe), fe);
        if (check != FabricatorRules.Result.QUEUED) {
            return new Fabricator.TreeOutcome.Refused(check);
        }
        List<com.voidreclaimer.api.dust.DustSource> sources = ready.dust().isFree() ? List.of() : dust(level, fabricator, opener);
        if (!DustPay.canPay(sources, ready.dust())) {
            return new Fabricator.TreeOutcome.Refused(FabricatorRules.Result.MISSING_DUST);
        }
        List<ItemStack> asked = Fabricator.asked(FakePlayerFactory.getMinecraft(level), fabricator, ready.root(), ready.results());
        if (asked == null) {
            return new Fabricator.TreeOutcome.Refused(FabricatorRules.Result.REFUSED);
        }
        if (!fabricator.spendEnergy(fe)) {
            return new Fabricator.TreeOutcome.Refused(FabricatorRules.Result.LOW_POWER);
        }
        var paidDust = DustPay.pay(sources, ready.dust());
        if (paidDust == null) {
            fabricator.refundEnergy(fe);
            return new Fabricator.TreeOutcome.Refused(FabricatorRules.Result.MISSING_DUST);
        }
        List<ItemStack> fromStorage = pool.storagePart(ready.pay());
        if (!pool.take(ready.pay(), Fabricator.spillAt(level, fabricator))) {
            DustPay.unpay(sources, paidDust);
            fabricator.refundEnergy(fe);
            return new Fabricator.TreeOutcome.Refused(FabricatorRules.Result.MISSING_ITEMS);
        }
        fabricator.add(new FabricatorJob(ready.root(), asked, ready.pay().items(), Optional.empty(), ready.dust(), 0, ready.ticks(), fromStorage,
                BodyDust.shares(sources, paidDust)));
        return new Fabricator.TreeOutcome.Queued(asked.get(0), ready.plan());
    }
}
