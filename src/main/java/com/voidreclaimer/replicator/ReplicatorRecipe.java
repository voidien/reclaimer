package com.voidreclaimer.replicator;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.api.replicator.ReplicatorCategory;
import com.voidreclaimer.registry.ModCodecs;
import com.voidreclaimer.registry.ModRecipeSerializers;
import com.voidreclaimer.registry.ModRecipeTypes;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/**
 * A Replicator recipe: turns dust from the AI's reserve into items over time.
 *
 * <p>JSON takes {@code "result": stack} for one output or {@code "results": [stacks]} for several (kits); files from
 * before multi-output recipes still load.
 *
 * @param results   items produced (at least one); the first is the one shown
 * @param cost      dust paid when the job is queued (refunded if cancelled)
 * @param ticks     build time
 * @param category  Replicator screen tab (an entry of {@code void_reclaimer:replicator_category})
 * @param milestone milestone that unlocks the recipe
 * @param title     name shown instead of the first result's (kits)
 * @param inputs    items taken from the inventory when the job is queued (refunded if cancelled), as well as the dust
 * @param dustOnly  a second price for a recipe that takes {@code inputs}: dust alone, nothing else, paid when the body holds none of the
 *                  items (the owner's answer of 2026-11-15, "One row with two prices"). Absent for a recipe with one price, which is every
 *                  recipe a pack wrote before this field and any it does not opt in. {@link ReplicatorPrices} picks the cheaper price the body can pay
 */
public record ReplicatorRecipe(List<ItemStack> results, DustCost cost, int ticks, ResourceKey<ReplicatorCategory> category,
                               ResourceKey<Milestone> milestone, Optional<Component> title, Optional<Component> description, List<SizedIngredient> inputs,
                               Optional<DustCost> dustOnly) implements Recipe<ReplicatorInput> {

    public static final MapCodec<ReplicatorRecipe> CODEC = RecordCodecBuilder.<ReplicatorRecipe>mapCodec(instance -> instance.group(
            ItemStack.STRICT_CODEC.optionalFieldOf("result").forGetter(r -> r.results.size() == 1 ? Optional.of(r.results.get(0)) : Optional.empty()),
            ItemStack.STRICT_CODEC.listOf().optionalFieldOf("results").forGetter(r -> r.results.size() > 1 ? Optional.of(r.results) : Optional.empty()),
            DustCost.CODEC.fieldOf("cost").forGetter(ReplicatorRecipe::cost),
            ExtraCodecs.POSITIVE_INT.fieldOf("ticks").forGetter(ReplicatorRecipe::ticks),
            ModCodecs.key(VoidReclaimerRegistries.REPLICATOR_CATEGORY).fieldOf("category").forGetter(ReplicatorRecipe::category),
            ModCodecs.key(VoidReclaimerRegistries.MILESTONE).fieldOf("milestone").forGetter(ReplicatorRecipe::milestone),
            ComponentSerialization.CODEC.optionalFieldOf("title").forGetter(ReplicatorRecipe::title),
            ComponentSerialization.CODEC.optionalFieldOf("description").forGetter(ReplicatorRecipe::description),
            SizedIngredient.NESTED_CODEC.listOf().optionalFieldOf("inputs", List.of()).forGetter(ReplicatorRecipe::inputs),
            DustCost.CODEC.optionalFieldOf("dust_only").forGetter(ReplicatorRecipe::dustOnly)
    ).apply(instance, (single, list, cost, ticks, category, milestone, title, description, inputs, dustOnly) -> new ReplicatorRecipe(
            list.orElseGet(() -> single.map(List::of).orElse(List.of())), cost, ticks, category, milestone, title, description, inputs, dustOnly)))
            .validate(recipe -> recipe.results.isEmpty() ? DataResult.error(() -> "a Replicator recipe needs a result")
                    : recipe.dustOnly.isPresent() && recipe.inputs.isEmpty() ? DataResult.error(() -> "a Replicator recipe with no inputs has one price, so it has no dust_only")
                    : DataResult.success(recipe));

    private static final StreamCodec<RegistryFriendlyByteBuf, List<ItemStack>> RESULTS = ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list());
    private static final StreamCodec<io.netty.buffer.ByteBuf, ResourceKey<ReplicatorCategory>> CATEGORY =
            ResourceKey.streamCodec(VoidReclaimerRegistries.REPLICATOR_CATEGORY);
    private static final StreamCodec<io.netty.buffer.ByteBuf, ResourceKey<Milestone>> MILESTONE =
            ResourceKey.streamCodec(VoidReclaimerRegistries.MILESTONE);
    private static final StreamCodec<RegistryFriendlyByteBuf, Optional<Component>> TEXT =
            ByteBufCodecs.optional(ComponentSerialization.TRUSTED_STREAM_CODEC);
    private static final StreamCodec<RegistryFriendlyByteBuf, List<SizedIngredient>> INPUTS = SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list());
    private static final StreamCodec<io.netty.buffer.ByteBuf, Optional<DustCost>> DUST_ONLY = ByteBufCodecs.optional(DustCost.STREAM_CODEC);

    /** Written by hand: {@code StreamCodec.composite} stops at six fields. */
    public static final StreamCodec<RegistryFriendlyByteBuf, ReplicatorRecipe> STREAM_CODEC = StreamCodec.of(
            (buf, recipe) -> {
                RESULTS.encode(buf, recipe.results);
                DustCost.STREAM_CODEC.encode(buf, recipe.cost);
                ByteBufCodecs.VAR_INT.encode(buf, recipe.ticks);
                CATEGORY.encode(buf, recipe.category);
                MILESTONE.encode(buf, recipe.milestone);
                TEXT.encode(buf, recipe.title);
                TEXT.encode(buf, recipe.description);
                INPUTS.encode(buf, recipe.inputs);
                DUST_ONLY.encode(buf, recipe.dustOnly);
            },
            buf -> new ReplicatorRecipe(RESULTS.decode(buf), DustCost.STREAM_CODEC.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    CATEGORY.decode(buf), MILESTONE.decode(buf), TEXT.decode(buf), TEXT.decode(buf), INPUTS.decode(buf), DUST_ONLY.decode(buf)));

    public ReplicatorRecipe {
        results = results.stream().map(ItemStack::copy).toList();
        inputs = List.copyOf(inputs);
    }

    /** A recipe with one price, the dust and the {@code inputs} it takes. */
    public ReplicatorRecipe(List<ItemStack> results, DustCost cost, int ticks, ResourceKey<ReplicatorCategory> category,
                            ResourceKey<Milestone> milestone, Optional<Component> title, Optional<Component> description, List<SizedIngredient> inputs) {
        this(results, cost, ticks, category, milestone, title, description, inputs, Optional.empty());
    }

    public ReplicatorRecipe(List<ItemStack> results, DustCost cost, int ticks, ResourceKey<ReplicatorCategory> category,
                            ResourceKey<Milestone> milestone, Optional<Component> title) {
        this(results, cost, ticks, category, milestone, title, Optional.empty(), List.of(), Optional.empty());
    }

    public ReplicatorRecipe(ItemStack result, DustCost cost, int ticks, ResourceKey<ReplicatorCategory> category, ResourceKey<Milestone> milestone) {
        this(List.of(result), cost, ticks, category, milestone, Optional.empty(), Optional.empty(), List.of(), Optional.empty());
    }

    /** This recipe with a second price, dust alone ({@code dustOnly}); the recipe must take items, or it has one price. */
    public ReplicatorRecipe withDustOnly(DustCost dustOnly) {
        return new ReplicatorRecipe(results, cost, ticks, category, milestone, title, description, inputs, Optional.of(dustOnly));
    }

    /** The second price as a recipe of its own: the dust alone, no items, and no second price. Itself when there is none. */
    public ReplicatorRecipe asDustOnly() {
        return dustOnly.map(price -> new ReplicatorRecipe(results, price, ticks, category, milestone, title, description, List.of(), Optional.empty())).orElse(this);
    }

    /** What a body with no items to spare pays in dust: the second price when there is one, else the only one (a recipe that takes items has none to give). */
    public Optional<DustCost> priceInDustAlone() {
        return dustOnly.or(() -> inputs.isEmpty() ? Optional.of(cost) : Optional.empty());
    }

    /**
     * Translation key of a built-in recipe's description: {@code replicator.<namespace>.description.<name>}, where the recipe
     * id is {@code <namespace>:replicator/<name>}. A recipe's own {@code description} overrides it.
     */
    public static String descriptionKey(net.minecraft.resources.ResourceLocation recipeId) {
        String path = recipeId.getPath();
        return "replicator." + recipeId.getNamespace() + ".description." + (path.startsWith("replicator/") ? path.substring("replicator/".length()) : path);
    }

    /** The first result (the one shown). */
    public ItemStack result() {
        return results.get(0);
    }

    /** How many of {@code item} one job makes. */
    public int count(Item item) {
        int count = 0;
        for (ItemStack stack : results) {
            if (stack.is(item)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    /**
     * Whether this recipe is a way to make {@code item}: it gives some and takes none. One that takes the item it gives (the Orbital
     * Computer's, which puts an upgrade on a Gravimeter) is an upgrade of the item, and never prices or makes it: a part's salvage refund and
     * repair cost ({@code salvage/Salvage.refundFor}) and a blueprint's queue pass over it.
     */
    public boolean makes(Item item) {
        if (count(item) <= 0) {
            return false;
        }
        for (SizedIngredient input : inputs) {
            for (ItemStack stack : input.ingredient().getItems()) {
                if (stack.is(item)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Items one job makes, in total. */
    public int totalCount() {
        int count = 0;
        for (ItemStack stack : results) {
            count += stack.getCount();
        }
        return count;
    }

    /** The title, or the first result's name. */
    public Component displayName() {
        return title.orElseGet(() -> result().getHoverName());
    }

    /** Affordable with the given reserve (unlocking is checked separately, per player). */
    @Override
    public boolean matches(ReplicatorInput input, Level level) {
        return cost.canAfford(input.dust());
    }

    @Override
    public ItemStack assemble(ReplicatorInput input, HolderLookup.Provider registries) {
        return result().copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result();
    }

    /** Keeps the vanilla recipe book out of it (it has no category for this type). */
    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.REPLICATOR.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.REPLICATOR.get();
    }

    public static final class Serializer implements RecipeSerializer<ReplicatorRecipe> {
        @Override
        public MapCodec<ReplicatorRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, ReplicatorRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
