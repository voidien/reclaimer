package com.voidreclaimer.fabricator;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.registry.ModCodecs;
import com.voidreclaimer.registry.ModRecipeSerializers;
import com.voidreclaimer.registry.ModRecipeTypes;
import com.voidreclaimer.replicator.DustCost;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/**
 * One of the Fabricator's own recipes ({@code void_reclaimer:fabricating}, the owner's answers of 2026-11-04): items, dust and body
 * energy in, each recipe with its own time. Paid in full when queued, like a crafting job. It never matches a crafting grid; the
 * Fabricator finds it by id ({@link Fabricator#queue}).
 *
 * @param results   what it makes
 * @param inputs    items taken from the main inventory, then the offhand, each with a count
 * @param cost      dust taken from the body
 * @param energy    body energy one job takes (more than a crafting recipe's)
 * @param ticks     how long one job takes
 * @param milestone what the player must have reached first, if anything
 */
public record FabricatingRecipe(List<ItemStack> results, List<SizedIngredient> inputs, DustCost cost, float energy, int ticks,
                                Optional<ResourceKey<Milestone>> milestone) implements Recipe<CraftingInput> {
    public static final float DEFAULT_ENERGY = 5f;
    public static final int DEFAULT_TICKS = 100;

    public static final MapCodec<FabricatingRecipe> CODEC = RecordCodecBuilder.<FabricatingRecipe>mapCodec(instance -> instance.group(
            ItemStack.STRICT_CODEC.optionalFieldOf("result").forGetter(r -> r.results.size() == 1 ? Optional.of(r.results.get(0)) : Optional.empty()),
            ItemStack.STRICT_CODEC.listOf().optionalFieldOf("results").forGetter(r -> r.results.size() > 1 ? Optional.of(r.results) : Optional.empty()),
            SizedIngredient.NESTED_CODEC.listOf().optionalFieldOf("inputs", List.of()).forGetter(FabricatingRecipe::inputs),
            DustCost.CODEC.optionalFieldOf("cost", DustCost.NONE).forGetter(FabricatingRecipe::cost),
            Codec.floatRange(0f, Float.MAX_VALUE).optionalFieldOf("energy", DEFAULT_ENERGY).forGetter(FabricatingRecipe::energy),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("ticks", DEFAULT_TICKS).forGetter(FabricatingRecipe::ticks),
            ModCodecs.key(VoidReclaimerRegistries.MILESTONE).optionalFieldOf("milestone").forGetter(FabricatingRecipe::milestone)
    ).apply(instance, (single, list, inputs, cost, energy, ticks, milestone) -> single.isPresent() && list.isPresent()
            ? new FabricatingRecipe(List.of(), inputs, cost, energy, ticks, milestone)
            : new FabricatingRecipe(list.orElseGet(() -> single.map(List::of).orElse(List.of())), inputs, cost, energy, ticks, milestone)))
            // Both "result" and "results" read as no result, so the recipe is refused rather than one of them dropped in silence.
            .validate(recipe -> recipe.results.isEmpty() ? DataResult.error(() -> "a Fabricator recipe needs one of \"result\" or \"results\"")
                    : recipe.inputs.isEmpty() && recipe.cost.isFree() ? DataResult.error(() -> "a Fabricator recipe needs inputs or a dust cost")
                    : !FabricatorBlockEntity.fitsEmpty(recipe.results) ? DataResult.error(() -> "a Fabricator recipe's results must fit its nine output slots")
                    : DataResult.success(recipe));

    private static final StreamCodec<RegistryFriendlyByteBuf, List<ItemStack>> RESULTS = ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list());
    private static final StreamCodec<RegistryFriendlyByteBuf, List<SizedIngredient>> INPUTS = SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list());
    private static final StreamCodec<io.netty.buffer.ByteBuf, Optional<ResourceKey<Milestone>>> MILESTONE =
            ByteBufCodecs.optional(ResourceKey.streamCodec(VoidReclaimerRegistries.MILESTONE));

    /** Written by hand: {@code StreamCodec.composite} stops at six fields. */
    public static final StreamCodec<RegistryFriendlyByteBuf, FabricatingRecipe> STREAM_CODEC = StreamCodec.of(
            (buf, recipe) -> {
                RESULTS.encode(buf, recipe.results);
                INPUTS.encode(buf, recipe.inputs);
                DustCost.STREAM_CODEC.encode(buf, recipe.cost);
                ByteBufCodecs.FLOAT.encode(buf, recipe.energy);
                ByteBufCodecs.VAR_INT.encode(buf, recipe.ticks);
                MILESTONE.encode(buf, recipe.milestone);
            },
            buf -> new FabricatingRecipe(RESULTS.decode(buf), INPUTS.decode(buf), DustCost.STREAM_CODEC.decode(buf), ByteBufCodecs.FLOAT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf), MILESTONE.decode(buf)));

    public FabricatingRecipe {
        results = results.stream().map(ItemStack::copy).toList();
        inputs = List.copyOf(inputs);
        energy = Math.max(0f, energy);
        ticks = Math.max(1, ticks);
    }

    /** The first result, the one shown. */
    public ItemStack result() {
        return results.isEmpty() ? ItemStack.EMPTY : results.get(0);
    }

    /** Its inputs' ingredients, one each, for recipe viewers and tools that read a recipe's ingredients. */
    @Override
    public net.minecraft.core.NonNullList<net.minecraft.world.item.crafting.Ingredient> getIngredients() {
        net.minecraft.core.NonNullList<net.minecraft.world.item.crafting.Ingredient> list = net.minecraft.core.NonNullList.create();
        inputs.forEach(input -> list.add(input.ingredient()));
        return list;
    }

    /** Never: the Fabricator takes a recipe by id, and no crafting grid runs this type. */
    @Override
    public boolean matches(CraftingInput input, Level level) {
        return false;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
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

    /** Kept out of the vanilla recipe book, which has no tab for it. */
    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.FABRICATING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.FABRICATING.get();
    }

    public static final class Serializer implements RecipeSerializer<FabricatingRecipe> {
        @Override
        public MapCodec<FabricatingRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, FabricatingRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
