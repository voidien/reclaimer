package com.voidreclaimer.fabricator;

import com.voidreclaimer.Config;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.replicator.RecipeInputs;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;

/**
 * Queues and cancels a Fabricator's jobs for a player. A job is paid in full when it's queued, from the body's inventory, then the storage
 * touching the Fabricator ({@link StorageLinks}), and the body's energy,
 * so a job in the queue never waits on its owner: the owner can fly off, link to a shell or log out, and it still finishes.
 */
public final class Fabricator {
    private Fabricator() {}

    /** What a job would take and make: the slots to take one item each from, and the item made with what the recipe leaves. */
    public record Payment(RecipeInputs.Plan plan, List<ItemStack> results) {}

    /**
     * The body has the items, but the grid laid out from them doesn't match the recipe: a mod's own shaped recipe that the Fabricator
     * can't see the shape of, or an ingredient the recipe book can't index. The Fabricator can't make it, which is what the player hears.
     */
    public static final Payment CANT_LAY_OUT = new Payment(RecipeInputs.NOTHING, List.of());

    /** The crafting recipe with this id, or null when there is none the Fabricator runs. */
    @Nullable
    @SuppressWarnings("unchecked")
    public static RecipeHolder<CraftingRecipe> recipe(Level level, ResourceLocation id) {
        return level.getRecipeManager().byKey(id)
                .filter(holder -> holder.value().getType() == RecipeType.CRAFTING && holder.value() instanceof CraftingRecipe crafting
                        && runs(crafting, level.registryAccess()))
                .map(holder -> (RecipeHolder<CraftingRecipe>) holder)
                .orElse(null);
    }

    /**
     * Whether the Fabricator runs a crafting recipe: one with fixed ingredients and a fixed result, not in {@code #void_reclaimer:not_fabricated}.
     * Special recipes (dyeing, map copies, fireworks) have neither, and need the crafting grid itself. The tag is how a pack, or the
     * progression, keeps an item out of it: it is then neither listed nor made, and the tag reaches the client, so the list agrees.
     */
    public static boolean runs(CraftingRecipe recipe, HolderLookup.Provider registries) {
        ItemStack result = recipe.getResultItem(registries);
        return !recipe.isSpecial() && recipe.getIngredients().stream().anyMatch(ingredient -> !ingredient.isEmpty())
                && !result.isEmpty() && !result.is(com.voidreclaimer.registry.ModTags.NOT_FABRICATED);
    }

    /** Every crafting recipe the Fabricator runs, for its screen's list. */
    @SuppressWarnings("unchecked")
    public static List<RecipeHolder<CraftingRecipe>> recipes(Level level) {
        List<RecipeHolder<CraftingRecipe>> recipes = new ArrayList<>();
        for (RecipeHolder<CraftingRecipe> holder : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            if (runs(holder.value(), level.registryAccess())) {
                recipes.add(holder);
            }
        }
        return recipes;
    }

    /** What the body holds, counted as the recipe book counts it, for {@link #affordable}: one count for a whole list of recipes. */
    public static StackedContents contents(List<ItemStack> inventory) {
        StackedContents contents = new StackedContents();
        for (ItemStack stack : inventory) {
            if (usable(stack)) {
                contents.accountStack(stack);
            }
        }
        return contents;
    }

    /** Whether the body holds what {@code recipe} takes, by the recipe book's count: what the screen lists first. */
    public static boolean affordable(StackedContents contents, CraftingRecipe recipe) {
        return contents.canCraft(recipe, null);
    }

    /**
     * One kind of ingredient a recipe takes: how many it needs, how many usable items the Fabricator can pay it from that it would take
     * ({@code held}, the body's and the storage's together), and how many of those are in the storage ({@code inStorage}), for the screen
     * to say "3 (+12 in storage)".
     */
    public record Need(Ingredient ingredient, int needed, int held, int inStorage) {
        /** A count with none of it in the storage. */
        public Need(Ingredient ingredient, int needed, int held) {
            this(ingredient, needed, held, 0);
        }

        /** How many more it needs than there is to pay from. */
        public int missing() {
            return Math.max(0, needed - held);
        }

        /** How many of {@link #held} are the body's. */
        public int inBody() {
            return held - inStorage;
        }
    }

    /**
     * What {@code recipe} takes, ingredient by ingredient (the same ingredient twice counts as one kind, needed twice), and what the body
     * holds of each, for the screen to say what's missing. Each kind is counted alone, so where two kinds share items it can look met when
     * the recipe isn't; {@link #plan} decides.
     */
    public static List<Need> needs(List<ItemStack> inventory, CraftingRecipe recipe) {
        return needs(inventory, 0, recipe);
    }

    /** {@link #needs}, counting apart what the first {@code storageSlots} stacks of {@code inventory} (the storage's, in {@link #slots}) hold. */
    public static List<Need> needs(List<ItemStack> inventory, int storageSlots, CraftingRecipe recipe) {
        List<Ingredient> kinds = new ArrayList<>();
        List<Integer> counts = new ArrayList<>();
        for (Ingredient ingredient : recipe.getIngredients()) {
            if (ingredient.isEmpty()) {
                continue;
            }
            int known = -1;
            for (int i = 0; i < kinds.size(); i++) {
                if (kinds.get(i).equals(ingredient)) {
                    known = i;
                }
            }
            if (known < 0) {
                kinds.add(ingredient);
                counts.add(1);
            } else {
                counts.set(known, counts.get(known) + 1);
            }
        }
        List<Need> needs = new ArrayList<>();
        for (int i = 0; i < kinds.size(); i++) {
            int held = 0;
            int stored = 0;
            for (int slot = 0; slot < inventory.size(); slot++) {
                ItemStack stack = inventory.get(slot);
                if (usable(stack) && kinds.get(i).test(stack)) {
                    held += stack.getCount();
                    stored += slot < storageSlots ? stack.getCount() : 0;
                }
            }
            needs.add(new Need(kinds.get(i), counts.get(i), held, stored));
        }
        return needs;
    }

    /**
     * Where a job looks for its items: the main inventory, then the offhand. Never the armour a body wears, as a crafting table never
     * takes it either.
     */
    public static List<ItemStack> slots(Inventory inventory) {
        List<ItemStack> slots = new ArrayList<>(inventory.items);
        slots.addAll(inventory.offhand);
        return slots;
    }

    /** {@code storage} (what the containers touching a Fabricator hold) and then {@link #slots}: the row a screen counts a job's items over. */
    public static List<ItemStack> slots(Inventory inventory, List<ItemStack> storage) {
        return slots(inventory, storage, PayFrom.BOTH);
    }

    /** The same, of what {@code pay} lets a Fabricator pay from: the storage and then the body, or only one of them. */
    public static List<ItemStack> slots(Inventory inventory, List<ItemStack> storage, PayFrom pay) {
        List<ItemStack> slots = new ArrayList<>(pay.usesStorage() ? storage : List.of());
        if (pay.usesBody()) {
            slots.addAll(slots(inventory));
        }
        return slots;
    }

    /**
     * The row a job at {@code fabricator} is paid from: the slots of the storage touching the Fabricator ({@link StorageLinks}), then the
     * body's, so what the storage holds is spent first and the body's pockets stay for flying; one of the two alone when the Fabricator's
     * {@link PayFrom} says so.
     */
    public static PayPool pool(ServerPlayer player, FabricatorBlockEntity fabricator) {
        PayFrom pay = fabricator.pay();
        return PayPool.of(pay.usesBody() ? slots(player.getInventory()) : List.of(),
                pay.usesStorage() ? StorageLinks.around(player.level(), fabricator.getBlockPos()) : List.of(), Config.FABRICATOR_STORAGE_SLOTS.get());
    }

    /** Where what a payment took from storage and could not put back goes: on the ground by the Fabricator, never lost. */
    private static java.util.function.Consumer<ItemStack> spillAt(ServerPlayer player, FabricatorBlockEntity fabricator) {
        return spillAt(player.level(), fabricator);
    }

    static java.util.function.Consumer<ItemStack> spillAt(Level level, FabricatorBlockEntity fabricator) {
        BlockPos at = fabricator.getBlockPos();
        return stack -> net.minecraft.world.Containers.dropItemStack(level, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, stack);
    }

    /**
     * Whether a stack can go into a recipe: as vanilla's recipe book counts them, so nothing worn, enchanted or named is spent, never an
     * artifact, which is one of a kind, and never an item that carries stacks its block kept and could not read, which would be lost with it
     * (the owner's answer of 2026-11-28, {@code n1128q-ingredient-carrying}).
     */
    public static boolean usable(ItemStack stack) {
        return !stack.isEmpty() && !stack.isDamaged() && !stack.isEnchanted() && !stack.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)
                && com.voidreclaimer.relic.Artifact.of(stack) == null && !com.voidreclaimer.registry.SavedStacks.carriesUnread(stack);
    }

    /**
     * How to pay for {@code recipe} from {@code inventory}, null when something is missing, or {@link #CANT_LAY_OUT}. Vanilla's recipe
     * book says whether it can be paid; each ingredient then takes its item as our own recipes spend a tagged input ({@link #byTagOrder}:
     * the first {@code first} slots, the storage, before the rest, and the ingredient's own order inside each part), never the one item
     * another ingredient needs. The grid it lays out must then really match the recipe, which also checks what the picker can't see, such
     * as an item's data. Changes nothing.
     */
    @Nullable
    public static Payment plan(List<ItemStack> inventory, CraftingRecipe recipe, Level level, int first) {
        StackedContents contents = new StackedContents();
        for (ItemStack stack : inventory) {
            if (usable(stack)) {
                contents.accountStack(stack);
            }
        }
        IntList picked = new IntArrayList();
        if (!contents.canCraft(recipe, picked)) {
            return null;
        }
        List<Ingredient> ingredients = recipe.getIngredients();
        int filled = (int) ingredients.stream().filter(ingredient -> !ingredient.isEmpty()).count();
        boolean shaped = recipe instanceof ShapedRecipe;
        int width = shaped ? ((ShapedRecipe) recipe).getWidth() : filled;
        int height = shaped ? ((ShapedRecipe) recipe).getHeight() : 1;
        if (picked.size() != ingredients.size() || (shaped && width * height != ingredients.size())) {
            return CANT_LAY_OUT;
        }
        List<ItemStack> grid = new ArrayList<>(Collections.nCopies(width * height, ItemStack.EMPTY));
        int[] spare = inventory.stream().mapToInt(ItemStack::getCount).toArray();
        Map<Integer, Integer> slots = new LinkedHashMap<>();
        List<ItemStack> items = new ArrayList<>();
        int[] chosen = byTagOrder(inventory, ingredients, first);
        int cell = 0;
        for (int i = 0; i < ingredients.size(); i++) {
            Ingredient ingredient = ingredients.get(i);
            if (ingredient.isEmpty()) {
                continue;
            }
            int slot = chosen != null ? chosen[i] : find(inventory, spare, picked.getInt(i), ingredient);
            if (slot < 0) {
                return null;
            }
            spare[slot]--;
            slots.merge(slot, 1, Integer::sum);
            ItemStack one = inventory.get(slot).copyWithCount(1);
            items.add(one);
            grid.set(shaped ? i : cell, one);
            cell++;
        }
        CraftingInput input = CraftingInput.of(width, height, grid);
        if (!recipe.matches(input, level)) {
            return CANT_LAY_OUT;
        }
        ItemStack made = recipe.assemble(input, level.registryAccess());
        if (made.isEmpty()) {
            return CANT_LAY_OUT;
        }
        List<ItemStack> results = new ArrayList<>();
        results.add(made);
        recipe.getRemainingItems(input).stream().filter(left -> !left.isEmpty()).forEach(results::add);
        return new Payment(new RecipeInputs.Plan(slots, items), results);
    }

    /**
     * The slot each of {@code ingredients} takes, in the order our own recipes spend a tagged input ({@code RecipeInputs}, pay-order,
     * 2026-11-23): every slot among the first {@code first} (the storage) before any after them, and inside each part the ingredient's own
     * list (a tag's order), slot order within one item. Each ingredient takes the first that leaves the rest of the recipe payable, so a
     * tag never takes the one item another ingredient needs. A crafting job picked by vanilla's recipe book alone, by item number
     * (known issue, pay-order, 2026-11-23). Null when no choice leaves the rest payable, where the recipe book counts differently: the
     * picker's own choice is taken then. An empty ingredient takes nothing (-1).
     */
    @Nullable
    private static int[] byTagOrder(List<ItemStack> inventory, List<Ingredient> ingredients, int first) {
        int[] spare = new int[inventory.size()];
        for (int slot = 0; slot < spare.length; slot++) {
            spare[slot] = usable(inventory.get(slot)) ? inventory.get(slot).getCount() : 0;
        }
        int[] chosen = new int[ingredients.size()];
        java.util.Arrays.fill(chosen, -1);
        for (int i = 0; i < ingredients.size(); i++) {
            Ingredient ingredient = ingredients.get(i);
            if (ingredient.isEmpty()) {
                continue;
            }
            List<Integer> payers = new ArrayList<>();
            for (int slot = 0; slot < spare.length; slot++) {
                if (spare[slot] > 0 && ingredient.test(inventory.get(slot))) {
                    payers.add(slot);
                }
            }
            ItemStack[] listed = ingredient.getItems();
            payers.sort(java.util.Comparator.<Integer>comparingInt(slot -> slot < first ? 0 : 1)
                    .thenComparingInt(slot -> RecipeInputs.rank(listed, inventory.get(slot))));
            NonNullList<Ingredient> rest = NonNullList.create();
            ingredients.subList(i + 1, ingredients.size()).stream().filter(left -> !left.isEmpty()).forEach(rest::add);
            // One item in one part answers the same whichever of its slots is tried, so a refused one is not tried again.
            java.util.Set<String> refused = new java.util.HashSet<>();
            for (int slot : payers) {
                String kind = (slot < first ? "storage " : "body ") + StackedContents.getStackingIndex(inventory.get(slot));
                if (refused.contains(kind)) {
                    continue;
                }
                spare[slot]--;
                if (payable(inventory, spare, rest)) {
                    chosen[i] = slot;
                    break;
                }
                spare[slot]++;
                refused.add(kind);
            }
            if (chosen[i] < 0) {
                return null;
            }
        }
        return chosen;
    }

    /** Whether what is {@code spare} in {@code inventory} pays every one of {@code ingredients}, by the recipe book's count. */
    private static boolean payable(List<ItemStack> inventory, int[] spare, NonNullList<Ingredient> ingredients) {
        if (ingredients.isEmpty()) {
            return true;
        }
        StackedContents contents = new StackedContents();
        for (int slot = 0; slot < spare.length; slot++) {
            if (spare[slot] > 0) {
                contents.accountStack(inventory.get(slot).copyWithCount(spare[slot]));
            }
        }
        return contents.canCraft(new net.minecraft.world.item.crafting.ShapelessRecipe("", net.minecraft.world.item.crafting.CraftingBookCategory.MISC,
                ItemStack.EMPTY, ingredients), null);
    }

    /** A slot with an item the picker chose ({@code item}, its registry number) that the ingredient takes and that has one to spare. */
    private static int find(List<ItemStack> inventory, int[] spare, int item, Ingredient ingredient) {
        for (int slot = 0; slot < inventory.size(); slot++) {
            ItemStack stack = inventory.get(slot);
            if (spare[slot] > 0 && usable(stack) && StackedContents.getStackingIndex(stack) == item && ingredient.test(stack)) {
                return slot;
            }
        }
        return -1;
    }

    /**
     * Queues recipe {@code id} at {@code fabricator} for {@code player}: takes its items from the body and its energy, and tells the
     * player what came of it.
     */
    public static FabricatorRules.Result queue(ServerPlayer player, FabricatorBlockEntity fabricator, ResourceLocation id) {
        return queue(player, fabricator, id, true);
    }

    /**
     * What {@link #queue} would answer for recipe {@code id} now, checked in the same order, without paying or asking addons (so
     * {@code REFUSED} is never foreseen). JEI's "+" asks it on the client, to grey out when the Fabricator would refuse and say why.
     *
     * @param known whether the player may craft a recipe: in a world that limits crafting to known recipes, only one they have learned.
     *              The rule and the recipe book are the server's or the client's player's own, so the caller says.
     * @param queued how many jobs the Fabricator holds now
     * @see #predict(net.minecraft.world.entity.player.Player, java.util.function.Predicate, int, ResourceLocation, List)
     */
    public static FabricatorRules.Result predict(net.minecraft.world.entity.player.Player player, java.util.function.Predicate<RecipeHolder<?>> known,
                                                 int queued, ResourceLocation id) {
        return predict(player, known, queued, id, List.of());
    }

    /** {@link #predict}, the Fabricator's storage counting as well: {@code stored} is what the containers touching it hold ({@link StorageLinks#stacks}). */
    public static FabricatorRules.Result predict(net.minecraft.world.entity.player.Player player, java.util.function.Predicate<RecipeHolder<?>> known,
                                                 int queued, ResourceLocation id, List<ItemStack> stored) {
        return predict(player, known, queued, id, stored, PayFrom.BOTH);
    }

    /** {@link #predict}, over what a Fabricator set to {@code pay} would pay from (the storage, the body, or both). */
    public static FabricatorRules.Result predict(net.minecraft.world.entity.player.Player player, java.util.function.Predicate<RecipeHolder<?>> known,
                                                 int queued, ResourceLocation id, List<ItemStack> stored, PayFrom pay) {
        Level level = player.level();
        EnergyData energy = player.getData(ModAttachments.ENERGY);
        List<ItemStack> inventory = slots(player.getInventory(), stored, pay);
        RecipeHolder<FabricatingRecipe> own = fabricating(level, id);
        if (own != null) {
            FabricatingRecipe recipe = own.value();
            FabricatorRules.Result result = FabricatorRules.check(true, unlocked(player, recipe), queued, Config.FABRICATOR_QUEUE.get(),
                    Energy.isExempt(player), energy.lowPower(), energy.energy(), recipe.energy());
            if (result != FabricatorRules.Result.QUEUED) {
                return result;
            }
            if (!recipe.cost().canAfford(player.getData(ModAttachments.DUST))) {
                return FabricatorRules.Result.MISSING_DUST;
            }
            if (planOwn(inventory, pay.usesStorage() ? stored.size() : 0, recipe) == null) {
                return FabricatorRules.Result.MISSING_ITEMS;
            }
            return FabricatorBlockEntity.fitsEmpty(recipe.results()) ? FabricatorRules.Result.QUEUED : FabricatorRules.Result.NOT_A_RECIPE;
        }
        RecipeHolder<CraftingRecipe> holder = recipe(level, id);
        FabricatorRules.Result result = FabricatorRules.check(holder != null, holder == null || known.test(holder), queued, Config.FABRICATOR_QUEUE.get(),
                Energy.isExempt(player), energy.lowPower(), energy.energy(), Config.FABRICATOR_ENERGY.get().floatValue());
        if (result != FabricatorRules.Result.QUEUED) {
            return result;
        }
        Payment payment = plan(inventory, holder.value(), level, pay.usesStorage() ? stored.size() : 0);
        if (payment == null) {
            return FabricatorRules.Result.MISSING_ITEMS;
        }
        return payment == CANT_LAY_OUT || !FabricatorBlockEntity.fitsEmpty(payment.results()) ? FabricatorRules.Result.NOT_A_RECIPE : FabricatorRules.Result.QUEUED;
    }

    /**
     * Whether a recipe slot that shows {@code shown} (the items an ingredient takes) is one the body is short of, by {@code needs}: some
     * ingredient short of items takes every item the slot shows. As {@link #needs} counts each kind alone, it is a hint for the eye.
     */
    public static boolean shortOf(List<Need> needs, List<ItemStack> shown) {
        if (shown.isEmpty()) {
            return false;
        }
        for (Need need : needs) {
            if (need.missing() > 0 && shown.stream().allMatch(need.ingredient())) {
                return true;
            }
        }
        return false;
    }

    /** {@link #queue}, saying what came of it only when {@code tell}: a batch says it once, at the end ({@link #tell}). */
    public static FabricatorRules.Result queue(ServerPlayer player, FabricatorBlockEntity fabricator, ResourceLocation id, boolean tell) {
        Level level = player.level();
        RecipeHolder<FabricatingRecipe> own = fabricating(level, id);
        if (own != null) {
            return queueOwn(player, fabricator, own, tell);
        }
        RecipeHolder<CraftingRecipe> holder = recipe(level, id);
        boolean known = holder == null || !level.getGameRules().getBoolean(GameRules.RULE_LIMITED_CRAFTING) || player.getRecipeBook().contains(holder);
        EnergyData energy = player.getData(ModAttachments.ENERGY);
        float cost = Config.FABRICATOR_ENERGY.get().floatValue();
        FabricatorRules.Result result = FabricatorRules.check(holder != null, known, fabricator.jobs().size(), Config.FABRICATOR_QUEUE.get(),
                Energy.isExempt(player), energy.lowPower(), energy.energy(), cost);
        PayPool pool = pool(player, fabricator);
        List<ItemStack> inventory = pool.stacks();
        Payment payment = result == FabricatorRules.Result.QUEUED ? plan(inventory, holder.value(), level, pool.storageSlots()) : null;
        if (result == FabricatorRules.Result.QUEUED && payment == null) {
            result = FabricatorRules.Result.MISSING_ITEMS;
        } else if (result == FabricatorRules.Result.QUEUED && (payment == CANT_LAY_OUT || !FabricatorBlockEntity.fitsEmpty(payment.results()))) {
            result = FabricatorRules.Result.NOT_A_RECIPE;
        }
        if (result != FabricatorRules.Result.QUEUED) {
            if (tell) {
                tell(player, result, ItemStack.EMPTY, 0);
            }
            return result;
        }
        List<ItemStack> results = asked(player, fabricator, id, payment.results());
        if (results == null) {
            if (tell) {
                tell(player, FabricatorRules.Result.REFUSED, ItemStack.EMPTY, 0);
            }
            return FabricatorRules.Result.REFUSED;
        }
        payment = new Payment(payment.plan(), results);
        List<ItemStack> fromStorage = pool.storagePart(payment.plan());
        if (!pool.take(payment.plan(), spillAt(player, fabricator))) {
            if (tell) {
                tell(player, FabricatorRules.Result.MISSING_ITEMS, ItemStack.EMPTY, 0);
            }
            return FabricatorRules.Result.MISSING_ITEMS;
        }
        Energy.consume(player, cost);
        ItemStack made = payment.results().get(0);
        // The recipe is learned now; the crafting stat and triggers wait for the item itself (credit), so a cancel can't farm them.
        player.awardRecipes(List.<RecipeHolder<?>>of(holder));
        fabricator.add(new FabricatorJob(id, payment.results(), payment.plan().items(), java.util.Optional.of(player.getUUID()),
                com.voidreclaimer.replicator.DustCost.NONE, 0, Config.FABRICATOR_CRAFT_TICKS.get(), fromStorage));
        if (tell) {
            tell(player, result, made, 1);
        }
        return result;
    }

    /** One of the Fabricator's own recipes with this id, or null. Its result may be kept out by {@code #void_reclaimer:not_fabricated} too. */
    @Nullable
    @SuppressWarnings("unchecked")
    public static RecipeHolder<FabricatingRecipe> fabricating(Level level, ResourceLocation id) {
        return level.getRecipeManager().byKey(id)
                .filter(holder -> holder.value() instanceof FabricatingRecipe recipe && !recipe.result().is(com.voidreclaimer.registry.ModTags.NOT_FABRICATED))
                .map(holder -> (RecipeHolder<FabricatingRecipe>) holder)
                .orElse(null);
    }

    /**
     * How to pay one of our recipes' items from {@code inventory}, or null. As for a crafting job, nothing worn, enchanted, named or damaged
     * is spent (those stacks are left out, their slots kept, so the plan still takes from the right slots), and the narrowest inputs go
     * first, so a tag never takes the one item a single-item input needs. The first {@code storageSlots} stacks of {@code inventory} are the
     * storage's ({@link PayPool#storageSlots}) and are spent before the body's; inside each part an input a tag can pay spends the items in
     * the tag's order ({@link RecipeInputs#plan(List, List, int)}).
     */
    @Nullable
    static RecipeInputs.Plan planOwn(List<ItemStack> inventory, int storageSlots, FabricatingRecipe recipe) {
        List<ItemStack> usable = inventory.stream().map(stack -> usable(stack) ? stack : ItemStack.EMPTY).toList();
        List<net.neoforged.neoforge.common.crafting.SizedIngredient> inputs = recipe.inputs().stream()
                .sorted(java.util.Comparator.comparingInt(input -> input.ingredient().getItems().length)).toList();
        return RecipeInputs.plan(usable, inputs, storageSlots);
    }

    /**
     * What each input of {@code recipe} would take as {@link #planOwn} pays it, one list for each of {@code recipe.inputs()} in their
     * own order, the stacks of one item joined: for the screen's line "1 x Plate (takes Brass Sheet; you have 4)". An input that is
     * short lists what there is of it.
     */
    public static List<List<ItemStack>> ownTakes(List<ItemStack> inventory, int storageSlots, FabricatingRecipe recipe) {
        List<ItemStack> usable = inventory.stream().map(stack -> usable(stack) ? stack : ItemStack.EMPTY).toList();
        List<net.neoforged.neoforge.common.crafting.SizedIngredient> inputs = recipe.inputs();
        // The same order planOwn pays in: the narrowest inputs first (a stable sort, as there).
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < inputs.size(); i++) {
            order.add(i);
        }
        order.sort(java.util.Comparator.comparingInt(i -> inputs.get(i).ingredient().getItems().length));
        List<List<ItemStack>> paid = RecipeInputs.shares(usable, order.stream().map(inputs::get).toList(), storageSlots);
        List<List<ItemStack>> takes = new ArrayList<>(java.util.Collections.nCopies(inputs.size(), List.of()));
        for (int at = 0; at < order.size(); at++) {
            List<ItemStack> joined = new ArrayList<>();
            for (ItemStack stack : paid.get(at)) {
                ItemStack same = joined.stream().filter(known -> ItemStack.isSameItem(known, stack)).findFirst().orElse(null);
                if (same == null) {
                    joined.add(stack.copy());
                } else {
                    same.grow(stack.getCount());
                }
            }
            takes.set(order.get(at), joined);
        }
        return takes;
    }

    /**
     * The items a line should name for an input that reads as {@code ingredient}'s first item ("Plate"): {@code taken} when any of it
     * is another item (a stand-in, which should never be spent unseen), else nothing.
     */
    public static List<ItemStack> standIns(Ingredient ingredient, List<ItemStack> taken) {
        ItemStack[] listed = ingredient.getItems();
        if (listed.length < 2) {
            return List.of();
        }
        return taken.stream().anyMatch(stack -> !stack.is(listed[0].getItem())) ? taken : List.of();
    }

    /** Every one of the Fabricator's own recipes it makes (none kept out by {@code #void_reclaimer:not_fabricated}), for its list and JEI. */
    public static List<RecipeHolder<FabricatingRecipe>> ownRecipes(Level level) {
        return level.getRecipeManager().getAllRecipesFor(com.voidreclaimer.registry.ModRecipeTypes.FABRICATING.get()).stream()
                .filter(holder -> !holder.value().result().is(com.voidreclaimer.registry.ModTags.NOT_FABRICATED)).toList();
    }

    /** Whether the body holds the dust and the items one of our recipes takes, as the queue would find them. */
    public static boolean ownAffordable(List<ItemStack> inventory, com.voidreclaimer.dust.DustData dust, FabricatingRecipe recipe) {
        return ownAffordable(inventory, 0, dust, recipe);
    }

    /** {@link #ownAffordable}, over a row whose first {@code storageSlots} stacks are the storage's (in {@link #slots}), spent first. */
    public static boolean ownAffordable(List<ItemStack> inventory, int storageSlots, com.voidreclaimer.dust.DustData dust, FabricatingRecipe recipe) {
        return recipe.cost().canAfford(dust) && planOwn(inventory, storageSlots, recipe) != null;
    }

    /** What one of our recipes takes, input by input, and what usable items the body holds of each, for the screen. */
    public static List<Need> ownNeeds(List<ItemStack> inventory, FabricatingRecipe recipe) {
        return ownNeeds(inventory, 0, recipe);
    }

    /** {@link #ownNeeds}, counting apart what the first {@code storageSlots} stacks of {@code inventory} (the storage's) hold. */
    public static List<Need> ownNeeds(List<ItemStack> inventory, int storageSlots, FabricatingRecipe recipe) {
        List<Need> needs = new ArrayList<>();
        for (net.neoforged.neoforge.common.crafting.SizedIngredient input : recipe.inputs()) {
            int held = 0;
            int stored = 0;
            for (int slot = 0; slot < inventory.size(); slot++) {
                ItemStack stack = inventory.get(slot);
                if (usable(stack) && input.ingredient().test(stack)) {
                    held += stack.getCount();
                    stored += slot < storageSlots ? stack.getCount() : 0;
                }
            }
            needs.add(new Need(input.ingredient(), input.count(), held, stored));
        }
        return needs;
    }

    /** Whether the player may run {@code recipe} yet: it has no milestone, or they have reached it. */
    public static boolean unlocked(net.minecraft.world.entity.player.Player player, FabricatingRecipe recipe) {
        return recipe.milestone().map(milestone -> player.getData(ModAttachments.REPLICATOR).isUnlocked(milestone)).orElse(true);
    }

    /**
     * Whether {@code player} may have the Fabricator save a pattern for {@code id}: it is a recipe the Fabricator runs that they could queue
     * (as {@link #queue} decides), so a pattern is never a way round a milestone or, in a world that limits crafting, a recipe not learned.
     */
    public static boolean mayPattern(ServerPlayer player, ResourceLocation id) {
        Level level = player.level();
        RecipeHolder<FabricatingRecipe> own = fabricating(level, id);
        if (own != null) {
            return unlocked(player, own.value());
        }
        RecipeHolder<CraftingRecipe> holder = recipe(level, id);
        return holder != null && (!level.getGameRules().getBoolean(GameRules.RULE_LIMITED_CRAFTING) || player.getRecipeBook().contains(holder));
    }

    /**
     * Gives {@code fabricator} a standing order, for the screen: keep {@code keep} (1 to {@link StockOrder#MAX_KEEP}) of what {@code id} makes.
     * Refused, and nothing changed, when the config switches orders off ({@code fabricator.stockOrders} is 0), when it would be more than that
     * many (orders it can't read count), when {@code keep} is out of range, and for a recipe the player could not queue now
     * ({@link #mayPattern}): an order crafts with no body at all, so it is never a way round a milestone either. True only when the list of
     * orders changed: the same order again changes nothing.
     */
    public static boolean setStock(ServerPlayer player, FabricatorBlockEntity fabricator, ResourceLocation id, int keep) {
        int most = Config.FABRICATOR_STOCK_ORDERS.get();
        if (most <= 0 || keep < 1 || keep > StockOrder.MAX_KEEP || !mayPattern(player, id)
                || !(player.level() instanceof ServerLevel level) || StockOrders.made(level, id).isEmpty()) {
            return false;
        }
        int before = fabricator.ordersRevision();
        fabricator.setOrder(new StockOrder(id, keep), most);
        return fabricator.ordersRevision() != before;
    }

    /**
     * Queues one of the Fabricator's own recipes: its milestone, the room, its energy, its dust, then its items, checked in that order and
     * paid in full together. The dust goes with the job, so a cancel gives it back.
     */
    private static FabricatorRules.Result queueOwn(ServerPlayer player, FabricatorBlockEntity fabricator, RecipeHolder<FabricatingRecipe> holder, boolean tell) {
        FabricatingRecipe recipe = holder.value();
        EnergyData energy = player.getData(ModAttachments.ENERGY);
        FabricatorRules.Result result = FabricatorRules.check(true, unlocked(player, recipe), fabricator.jobs().size(), Config.FABRICATOR_QUEUE.get(),
                Energy.isExempt(player), energy.lowPower(), energy.energy(), recipe.energy());
        com.voidreclaimer.dust.DustData dust = player.getData(ModAttachments.DUST);
        if (result == FabricatorRules.Result.QUEUED && !recipe.cost().canAfford(dust)) {
            result = FabricatorRules.Result.MISSING_DUST;
        }
        PayPool pool = pool(player, fabricator);
        List<ItemStack> inventory = pool.stacks();
        RecipeInputs.Plan plan = result == FabricatorRules.Result.QUEUED ? planOwn(inventory, pool.storageSlots(), recipe) : null;
        if (result == FabricatorRules.Result.QUEUED && plan == null) {
            result = FabricatorRules.Result.MISSING_ITEMS;
        } else if (result == FabricatorRules.Result.QUEUED && !FabricatorBlockEntity.fitsEmpty(recipe.results())) {
            result = FabricatorRules.Result.NOT_A_RECIPE;
        }
        if (result != FabricatorRules.Result.QUEUED) {
            if (tell && result == FabricatorRules.Result.LOCKED && recipe.milestone().isPresent()) {
                player.displayClientMessage(Component.translatable("message.void_reclaimer.fabricator.locked_until",
                        com.voidreclaimer.replicator.Milestones.title(player.registryAccess(), recipe.milestone().get())).withStyle(ChatFormatting.GRAY), true);
            } else if (tell) {
                tell(player, result, ItemStack.EMPTY, 0);
            }
            return result;
        }
        List<ItemStack> results = asked(player, fabricator, holder.id(), recipe.results());
        if (results == null) {
            if (tell) {
                tell(player, FabricatorRules.Result.REFUSED, ItemStack.EMPTY, 0);
            }
            return FabricatorRules.Result.REFUSED;
        }
        List<ItemStack> fromStorage = pool.storagePart(plan);
        if (!pool.take(plan, spillAt(player, fabricator))) {
            if (tell) {
                tell(player, FabricatorRules.Result.MISSING_ITEMS, ItemStack.EMPTY, 0);
            }
            return FabricatorRules.Result.MISSING_ITEMS;
        }
        player.setData(ModAttachments.DUST, recipe.cost().takeFrom(dust));
        Energy.consume(player, recipe.energy());
        fabricator.add(new FabricatorJob(holder.id(), results, plan.items(), java.util.Optional.of(player.getUUID()), recipe.cost(), 0, recipe.ticks(), fromStorage));
        if (tell) {
            tell(player, result, results.get(0), 1);
        }
        return result;
    }

    /**
     * Asks addons ({@link com.voidreclaimer.api.event.FabricatorJobQueuedEvent}) about a job about to be paid for: null if one cancelled
     * it, else what it will make, theirs if they changed it to something that fits the output, or {@code results} as it was.
     */
    @Nullable
    static List<ItemStack> asked(net.minecraft.world.entity.player.Player player, FabricatorBlockEntity fabricator, ResourceLocation id, List<ItemStack> results) {
        var event = net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
                new com.voidreclaimer.api.event.FabricatorJobQueuedEvent(player, fabricator.getBlockPos(), id, results));
        if (event.isCanceled()) {
            return null;
        }
        List<ItemStack> changed = event.getResults().stream().filter(stack -> !stack.isEmpty()).toList();
        return !changed.isEmpty() && FabricatorBlockEntity.fitsEmpty(changed) ? changed : results;
    }

    /** What a queue (or a batch of {@code queued} jobs making {@code made}) came to, on the action bar: what was queued, or why nothing was. */
    public static void tell(ServerPlayer player, FabricatorRules.Result last, ItemStack made, int queued) {
        tell(player, last, made, queued, false, PayFrom.BOTH);
    }

    /** As {@link #tell(ServerPlayer, FabricatorRules.Result, ItemStack, int)}, for a queue from a far screen ({@code far}) at a Fabricator set to {@code pay}. */
    public static void tell(ServerPlayer player, FabricatorRules.Result last, ItemStack made, int queued, boolean far, PayFrom pay) {
        Component line = queued > 1 ? Component.translatable("message.void_reclaimer.fabricator.queued_many", made.getHoverName(), queued)
                : queued == 1 ? Component.translatable("message.void_reclaimer.fabricator.queued", made.getHoverName())
                : Component.translatable(refusalKey(last, far, pay));
        player.displayClientMessage(line.copy().withStyle(ChatFormatting.GRAY), true);
    }

    /**
     * The lang key of the line a refused queue is told with. From afar a job is paid from the storage alone, so a Fabricator set to pay from
     * the body ({@link PayFrom#BODY}) has nothing to pay with: "missing items" there would send the player looking for items, when what
     * is wrong is the switch ({@code n1117i-far-body-pay-line}). Every other refusal keeps its own line.
     */
    public static String refusalKey(FabricatorRules.Result why, boolean far, PayFrom pay) {
        if (far && pay == PayFrom.BODY && why == FabricatorRules.Result.MISSING_ITEMS) {
            return FAR_PAY_BODY;
        }
        return "message.void_reclaimer.fabricator." + why.name().toLowerCase(Locale.ROOT);
    }

    /** The goggles' line for the items waiting to be taken ({@code goggles.void_reclaimer.<key>}): its own for one, so it reads "1 item to take", not "1 items". */
    public static String outputKey(int items) {
        return items == 1 ? "fabricator.output_one" : "fabricator.output";
    }

    /** The line for a job from afar at a Fabricator set to pay from the body ({@link #refusalKey}). */
    public static final String FAR_PAY_BODY = "message.void_reclaimer.fabricator.far_pay_body";

    /**
     * What a crafting table does for an item when it's taken, done when a job puts {@code made} into the output, for its owner if they're
     * online: the crafting stat, the item's own crafted hook, the recipe-crafted trigger and NeoForge's crafted event, for quest mods.
     */
    static void credit(ServerLevel level, FabricatorJob job, ItemStack made) {
        ServerPlayer owner = job.owner().map(level.getServer().getPlayerList()::getPlayer).orElse(null);
        if (owner == null) {
            return;
        }
        made.onCraftedBy(owner.level(), owner, made.getCount());
        level.getRecipeManager().byKey(job.recipe()).ifPresent(holder -> owner.triggerRecipeCrafted(holder, job.paid()));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerEvent.ItemCraftedEvent(
                owner, made, new net.minecraft.world.SimpleContainer(job.paid().stream().map(ItemStack::copy).toArray(ItemStack[]::new))));
    }

    /**
     * Cancels job {@code index} and gives what it took back to where it came from: what the storage paid goes back into the storage,
     * and the rest, with whatever the storage has no room for now, to {@code player}; what doesn't fit drops at their feet.
     */
    public static boolean cancel(ServerPlayer player, FabricatorBlockEntity fabricator, int index) {
        if (index < 0 || index >= fabricator.jobs().size()) {
            return false;
        }
        // Dust is a mind's own, not a shared pile: only who paid it can take a dust job back, as the Replicator lets only the paying body.
        FabricatorJob asked = fabricator.jobs().get(index);
        if (!asked.dust().isFree() && asked.owner().isPresent() && !asked.owner().get().equals(player.getUUID())) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.fabricator.not_yours").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        // A job nobody queued by hand (a computer's, a standing order's) was paid by blocks and by the players near it, and each has their own
        // back: what blocks paid goes into a block (the cancel is refused when none has room), never to whoever cancels; what a player paid
        // goes to that player, below.
        if (!asked.dust().isFree() && asked.owner().isEmpty()
                && !(fabricator.getLevel() instanceof ServerLevel level && JobDust.refundBlocks(level, fabricator.getBlockPos(), asked))) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.fabricator.no_room_for_dust").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        FabricatorJob job = fabricator.remove(index);
        for (ItemStack back : fabricator.giveBack(job)) {
            player.getInventory().placeItemBackInInventory(back);
        }
        // What it took that can't be read (its mod gone) can't go into a body: it waits with the output, as saved, for its mod.
        fabricator.keepUnread(job.unreadPaid());
        if (!job.dust().isFree() && job.owner().isEmpty()) {
            // Each player who paid has their own share back, now or at their next login; the blocks' part is already in a block.
            JobDust.owePlayers(player.server, job);
        } else if (!job.dust().isFree()) {
            // In full, past the body's capacity: it is the body's own dust, held a while, and a reserve that filled meanwhile mustn't eat it.
            player.setData(ModAttachments.DUST, job.dust().giveTo(player.getData(ModAttachments.DUST), Float.MAX_VALUE));
        }
        player.displayClientMessage(Component.translatable("message.void_reclaimer.fabricator.cancelled", job.result().getHoverName())
                .withStyle(ChatFormatting.GRAY), true);
        return true;
    }

    /** What became of a request for a whole tree of crafts ({@link #queueTree}): queued as one job, or why not. */
    public sealed interface TreeOutcome {
        /** Queued: {@code made} is the item asked for, {@code plan} the tree that makes it. */
        record Queued(ItemStack made, TreePlanner.Plan plan) implements TreeOutcome {}

        /** Refused for a reason any job can be: no room in the queue, no energy, no dust, no items, or an addon. */
        record Refused(FabricatorRules.Result reason) implements TreeOutcome {}

        /** The tree can't be planned: no pattern makes something it is short of, the patterns loop, or it is too big. */
        record Cannot(TreePlanner.Result why) implements TreeOutcome {}

        /** What it makes would not fit the output. */
        record NoRoom() implements TreeOutcome {}
    }

    /**
     * Queues a whole tree of crafts as ONE job (the owner's answers of 2026-11-14: "a tree is one entry in the queue", queued all or
     * nothing): {@code count} of {@code item}, made through the Fabricator's saved patterns ({@link TreeRecipes}). Everything the tree takes
     * from what is held, and the body's energy and dust for all its runs, is paid now, so a cancel gives it back as for any job; the job
     * takes the time of all the runs and makes the item asked for with the surplus. A pattern is used only if the player could queue its
     * recipe now ({@link #mayPattern}). Tells the player what came of it when {@code tell}.
     */
    public static TreeOutcome queueTree(ServerPlayer player, FabricatorBlockEntity fabricator, ResourceLocation item, long count, boolean tell) {
        PayPool pool = pool(player, fabricator);
        TreeRecipes.Quote quote = TreeRecipes.quote(player.level(), fabricator.savedPatterns().stream().map(SavedPattern::recipe).toList(),
                id -> mayPattern(player, id), pool.stacks(), item, count);
        TreeOutcome outcome = switch (quote) {
            case TreeRecipes.Quote.Cannot cannot -> new TreeOutcome.Cannot(cannot.why());
            case TreeRecipes.Quote.NoRoom noRoom -> new TreeOutcome.NoRoom();
            case TreeRecipes.Quote.Short missing -> new TreeOutcome.Refused(FabricatorRules.Result.MISSING_ITEMS);
            case TreeRecipes.Quote.Ready ready -> payAndQueue(player, fabricator, pool, ready);
        };
        if (tell) {
            tellTree(player, outcome);
        }
        return outcome;
    }

    /** The checks any job passes, in the order a player wants to hear them, then the payment and the job. */
    private static TreeOutcome payAndQueue(ServerPlayer player, FabricatorBlockEntity fabricator, PayPool pool, TreeRecipes.Quote.Ready ready) {
        EnergyData energy = player.getData(ModAttachments.ENERGY);
        FabricatorRules.Result check = FabricatorRules.check(true, true, fabricator.jobs().size(), Config.FABRICATOR_QUEUE.get(),
                Energy.isExempt(player), energy.lowPower(), energy.energy(), ready.energy());
        if (check != FabricatorRules.Result.QUEUED) {
            return new TreeOutcome.Refused(check);
        }
        com.voidreclaimer.dust.DustData dust = player.getData(ModAttachments.DUST);
        if (!ready.dust().canAfford(dust)) {
            return new TreeOutcome.Refused(FabricatorRules.Result.MISSING_DUST);
        }
        List<ItemStack> results = asked(player, fabricator, ready.root(), ready.results());
        if (results == null) {
            return new TreeOutcome.Refused(FabricatorRules.Result.REFUSED);
        }
        List<ItemStack> fromStorage = pool.storagePart(ready.pay());
        if (!pool.take(ready.pay(), spillAt(player, fabricator))) {
            return new TreeOutcome.Refused(FabricatorRules.Result.MISSING_ITEMS);
        }
        if (!ready.dust().isFree()) {
            player.setData(ModAttachments.DUST, ready.dust().takeFrom(dust));
        }
        Energy.consume(player, ready.energy());
        // The crafting recipes it ran are learned, as a job of each would have; the stat and triggers wait for the item itself (credit).
        List<RecipeHolder<?>> learned = new ArrayList<>();
        for (TreeRecipes.Used used : ready.steps()) {
            if (used.known().holder().value() instanceof CraftingRecipe) {
                learned.add(used.known().holder());
            }
        }
        player.awardRecipes(learned);
        fabricator.add(new FabricatorJob(ready.root(), results, ready.pay().items(), java.util.Optional.of(player.getUUID()), ready.dust(), 0,
                ready.ticks(), fromStorage));
        return new TreeOutcome.Queued(results.get(0), ready.plan());
    }

    /** What came of a request for a tree, on the action bar. */
    public static void tellTree(ServerPlayer player, TreeOutcome outcome) {
        tellTree(player, outcome, false, PayFrom.BOTH);
    }

    /** As {@link #tellTree(ServerPlayer, TreeOutcome)}, for a request from a far screen ({@code far}) at a Fabricator set to {@code pay}. */
    public static void tellTree(ServerPlayer player, TreeOutcome outcome, boolean far, PayFrom pay) {
        Component line = switch (outcome) {
            case TreeOutcome.Queued queued -> Component.translatable(queued.plan().runs() == 1 ? "message.void_reclaimer.fabricator.tree.queued_one"
                            : "message.void_reclaimer.fabricator.tree.queued", queued.plan().count(),
                    queued.made().getHoverName(), queued.plan().runs());
            case TreeOutcome.Refused refused -> Component.translatable(refusalKey(refused.reason(), far, pay));
            case TreeOutcome.NoRoom noRoom -> Component.translatable("message.void_reclaimer.fabricator.tree.no_room");
            case TreeOutcome.Cannot cannot -> cannotText(cannot.why(), far, pay, item -> madeHere(player.level(), player).contains(item),
                    item -> MadeBy.route(player.level(), item));
        };
        player.displayClientMessage(line.copy().withStyle(ChatFormatting.GRAY), true);
    }

    /**
     * Whether a tree that can't be planned can't be because a job from afar ({@code far}) at a Fabricator set to {@code pay} from the body has
     * nothing to pay with: the planner then finds every raw item short and says "no saved pattern makes it", which is true of the pattern
     * list it was given but not why the tree can't be made ({@code n1117i-far-body-pay-line}, {@code t1120d-far-tree-panel-line}).
     */
    public static boolean farBodyPays(TreePlanner.Result why, boolean far, PayFrom pay) {
        return far && pay == PayFrom.BODY && why instanceof TreePlanner.Result.NoPattern;
    }

    /**
     * Why a tree can't be planned, in words, for a request from a far screen ({@code far}) at a Fabricator set to {@code pay}: what a player
     * is told on the action bar and what the screen's tree panel shows, the same line in both.
     */
    public static Component cannotText(TreePlanner.Result why, boolean far, PayFrom pay, java.util.function.Predicate<String> listed) {
        return cannotText(why, far, pay, listed, item -> java.util.Optional.empty());
    }

    /** As {@link #cannotText(TreePlanner.Result, boolean, PayFrom, java.util.function.Predicate)}, naming how an unlisted item is made ({@code route}, {@link MadeBy#route}). */
    public static Component cannotText(TreePlanner.Result why, boolean far, PayFrom pay, java.util.function.Predicate<String> listed,
                                       java.util.function.Function<String, java.util.Optional<String>> route) {
        return farBodyPays(why, far, pay) ? Component.translatable(FAR_PAY_BODY) : cannotText(why, listed, route);
    }

    /** The line for a tree short of an item a recipe in the Fabricator's list makes, but no saved pattern: the star saves one. */
    public static final String TREE_NO_PATTERN = "message.void_reclaimer.fabricator.tree.no_pattern";
    /** The line for a tree short of an item no recipe in the Fabricator's list makes (Andesite Casing): there is no row to star. */
    public static final String TREE_NOT_MADE = "message.void_reclaimer.fabricator.tree.not_made";
    /** As {@link #TREE_NOT_MADE}, naming the recipe type that makes it elsewhere ({@link MadeBy}): "Item Application (Create)". */
    public static final String TREE_MADE_BY = "message.void_reclaimer.fabricator.tree.made_by";

    /**
     * The line for a tree short of an item no saved pattern makes: how to save one when a recipe in the list makes it ({@code listed}), or
     * that this Fabricator can't make it at all, since then the star's advice leads nowhere ({@code n1220c-da-fab-tree-not-made}).
     */
    public static String noPatternKey(boolean listed) {
        return listed ? TREE_NO_PATTERN : TREE_NOT_MADE;
    }

    /**
     * The ids of the items the recipes in {@code player}'s Fabricator list make (each recipe's first result): the crafting recipes it runs
     * and its own recipes {@code player} has opened, the list its screen shows.
     */
    public static java.util.Set<String> madeHere(Level level, net.minecraft.world.entity.player.Player player) {
        java.util.Set<String> made = new java.util.HashSet<>();
        for (RecipeHolder<CraftingRecipe> holder : recipes(level)) {
            made.add(TreeRecipes.idOf(holder.value().getResultItem(level.registryAccess())));
        }
        for (RecipeHolder<FabricatingRecipe> own : ownRecipes(level)) {
            if (unlocked(player, own.value())) {
                made.add(TreeRecipes.idOf(own.value().getResultItem(level.registryAccess())));
            }
        }
        return made;
    }

    /**
     * Why a tree can't be planned, in words: what a player is told, and what the screen's tree panel shows. {@code listed} says whether a
     * recipe in the Fabricator's list makes an item ({@link #madeHere}), for the line of a tree short of one.
     */
    public static Component cannotText(TreePlanner.Result why, java.util.function.Predicate<String> listed) {
        return cannotText(why, listed, item -> java.util.Optional.empty());
    }

    /**
     * As {@link #cannotText(TreePlanner.Result, java.util.function.Predicate)}; a tree short of an item no listed recipe makes names the way
     * it is made elsewhere when {@code route} knows one ({@link #TREE_MADE_BY}; n1220c-idea-planner-recipe-type).
     */
    public static Component cannotText(TreePlanner.Result why, java.util.function.Predicate<String> listed,
                                       java.util.function.Function<String, java.util.Optional<String>> route) {
        return switch (why) {
            case TreePlanner.Result.NoPattern none -> listed.test(none.item())
                    ? Component.translatable(TREE_NO_PATTERN, itemName(none.item()), none.missing())
                    : route.apply(none.item()).<Component>map(way -> Component.translatable(TREE_MADE_BY, itemName(none.item()), none.missing(), way))
                            .orElseGet(() -> Component.translatable(TREE_NOT_MADE, itemName(none.item()), none.missing()));
            case TreePlanner.Result.Cycle loop -> Component.translatable("message.void_reclaimer.fabricator.tree.cycle", itemName(loop.item()));
            case TreePlanner.Result.TooBig big -> Component.translatable("message.void_reclaimer.fabricator.tree.too_big", TreeRecipes.MOST_RUNS);
            case TreePlanner.Result.BadRequest bad -> Component.translatable("message.void_reclaimer.fabricator.tree.bad_request");
            // A planned tree is a Ready quote and never gets here.
            case TreePlanner.Result.Planned planned -> Component.translatable("message.void_reclaimer.fabricator.tree.bad_request");
        };
    }

    /** An item's name from the id the planner uses, or the id itself when no item has it. */
    public static Component itemName(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        return key == null ? Component.literal(id)
                : net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(key).map(item -> item.getDescription()).orElse(Component.literal(id));
    }
}
