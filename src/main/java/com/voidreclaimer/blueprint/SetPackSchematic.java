package com.voidreclaimer.blueprint;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModCodecs;
import com.voidreclaimer.registry.ModLootFunctions;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.parameters.LootContextParam;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/**
 * Loot function {@code void_reclaimer:pack_schematic}: turns the stack into a Create schematic of {@code structure}, one a datapack or a mod
 * ships ({@link PackSchematics}), and keeps what functions before it set, such as a name. With no such structure it gives nothing, says so in
 * the log, and tells whoever asked ({@link #MISSING}).
 */
public class SetPackSchematic extends LootItemConditionalFunction {
    public static final MapCodec<SetPackSchematic> CODEC = RecordCodecBuilder.mapCodec(instance -> commonFields(instance).and(
            ModCodecs.ID.fieldOf("structure").forGetter(function -> function.structure)
    ).apply(instance, SetPackSchematic::new));

    /** Whoever rolls a table with this gets in it each structure that no datapack has: a milestone's reward then stays owed. */
    public static final LootContextParam<List<ResourceLocation>> MISSING = new LootContextParam<>(VoidReclaimer.id("missing_structures"));

    private final ResourceLocation structure;

    private SetPackSchematic(List<LootItemCondition> conditions, ResourceLocation structure) {
        super(conditions);
        this.structure = structure;
    }

    public static LootItemConditionalFunction.Builder<?> of(ResourceLocation structure) {
        return simpleBuilder(conditions -> new SetPackSchematic(conditions, structure));
    }

    @Override
    public LootItemFunctionType<SetPackSchematic> getType() {
        return ModLootFunctions.PACK_SCHEMATIC.get();
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext context) {
        ItemStack schematic = PackSchematics.of(context.getLevel(), structure);
        if (schematic.isEmpty()) {
            VoidReclaimer.LOGGER.warn("A loot table asks for a schematic of {}, but no datapack has that structure", structure);
            List<ResourceLocation> missing = context.getParamOrNull(MISSING);
            if (missing != null) {
                missing.add(structure);
            }
            return ItemStack.EMPTY;
        }
        schematic.applyComponents(stack.getComponentsPatch());
        return schematic;
    }
}
