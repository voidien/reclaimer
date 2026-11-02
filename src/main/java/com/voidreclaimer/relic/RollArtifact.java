package com.voidreclaimer.relic;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModLootFunctions;
import java.util.List;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/** Turns a wreck's prize into an artifact: a part it could hold, of a tier its size gives, with traits rolled on the spot. */
public class RollArtifact extends LootItemConditionalFunction {
    public static final MapCodec<RollArtifact> CODEC = RecordCodecBuilder.mapCodec(instance -> commonFields(instance).and(
            com.mojang.serialization.Codec.intRange(ArtifactRolls.SMALL, ArtifactRolls.HUGE).fieldOf("wreck").forGetter(function -> function.wreck)
    ).apply(instance, RollArtifact::new));

    private final int wreck;

    private RollArtifact(List<LootItemCondition> conditions, int wreck) {
        super(conditions);
        this.wreck = wreck;
    }

    public static LootItemConditionalFunction.Builder<?> of(int wreck) {
        return simpleBuilder(conditions -> new RollArtifact(conditions, wreck));
    }

    @Override
    public LootItemFunctionType<RollArtifact> getType() {
        return ModLootFunctions.ROLL_ARTIFACT.get();
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext context) {
        RandomSource random = context.getRandom();
        List<Item> bases = Artifacts.bases(wreck + 1);
        if (bases.isEmpty()) {
            return stack;
        }
        ItemStack base = bases.get(random.nextInt(bases.size())).getDefaultInstance();
        return Artifacts.roll(base, ArtifactRolls.tierFor(wreck, random), Artifacts.traits(context.getLevel().registryAccess()), random);
    }
}
