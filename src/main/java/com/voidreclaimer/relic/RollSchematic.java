package com.voidreclaimer.relic;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.registry.ModCodecs;
import com.voidreclaimer.registry.ModLootFunctions;
import com.voidreclaimer.registry.ModMaterials;
import com.voidreclaimer.replicator.MilestoneCriteria;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import java.util.List;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/**
 * Picks what a schematic in a wreck teaches, from what that wreck can hold and the finder doesn't know yet, so a find is never wasted. With nothing
 * left to teach it turns into Void Alloy, as the owner chose. With no player looking, such as a funnel, it picks from them all.
 */
public class RollSchematic extends LootItemConditionalFunction {
    public static final MapCodec<RollSchematic> CODEC = RecordCodecBuilder.mapCodec(instance -> commonFields(instance).and(instance.group(
            ModCodecs.ID.fieldOf("kind").forGetter(function -> function.kind),
            com.mojang.serialization.Codec.INT.fieldOf("length").forGetter(function -> function.length)
    )).apply(instance, RollSchematic::new));

    private final ResourceLocation kind;
    private final int length;

    private RollSchematic(List<LootItemCondition> conditions, ResourceLocation kind, int length) {
        super(conditions);
        this.kind = kind;
        this.length = length;
    }

    public static LootItemConditionalFunction.Builder<?> of(ResourceLocation kind, int length) {
        return simpleBuilder(conditions -> new RollSchematic(conditions, kind, length));
    }

    @Override
    public LootItemFunctionType<RollSchematic> getType() {
        return ModLootFunctions.ROLL_SCHEMATIC.get();
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext context) {
        List<ResourceKey<Milestone>> here = Milestones.all(context.getLevel().registryAccess()).stream()
                .filter(entry -> entry.milestone().criterion() instanceof MilestoneCriteria.Taught taught && taught.liesIn(kind, length))
                .map(Milestones.Entry::key).toList();
        List<ResourceKey<Milestone>> unknown = context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof ServerPlayer player
                ? here.stream().filter(key -> !Replicator.data(player).isUnlocked(key)).toList() : here;
        if (unknown.isEmpty()) {
            return new ItemStack(ModMaterials.VOID_ALLOY.get());
        }
        return SchematicItem.of(stack.getItem(), unknown.get(context.getRandom().nextInt(unknown.size())));
    }
}
