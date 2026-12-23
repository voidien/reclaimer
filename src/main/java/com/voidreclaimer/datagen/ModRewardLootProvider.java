package com.voidreclaimer.datagen;

import com.simibubi.create.AllItems;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blueprint.PackSchematics;
import com.voidreclaimer.blueprint.SetPackSchematic;
import com.voidreclaimer.replicator.Milestones;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.loot.LootTableSubProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.ListOperation;
import net.minecraft.world.level.storage.loot.functions.SetLoreFunction;
import net.minecraft.world.level.storage.loot.functions.SetNameFunction;

/** What milestones give ({@code api.milestone.Milestone#reward}). */
public record ModRewardLootProvider(HolderLookup.Provider registries) implements LootTableSubProvider {
    @Override
    public void generate(BiConsumer<ResourceKey<LootTable>, LootTable.Builder> output) {
        // The first ship (first-ship-gift): a Create schematic, so the player still makes every block of it.
        output.accept(Milestones.STARSHIP_REWARD, LootTable.lootTable().withPool(LootPool.lootPool().add(LootItem.lootTableItem(AllItems.SCHEMATIC.get())
                .apply(SetNameFunction.setName(Component.translatable("schematic.void_reclaimer.first_ship"), SetNameFunction.Target.ITEM_NAME))
                .apply(SetLoreFunction.setLore().setMode(ListOperation.ReplaceAll.INSTANCE).addLine(line("what")).addLine(line("place", Component.translatable(PackSchematics.AIM_KEY))).addLine(line("print")))
                .apply(SetPackSchematic.of(VoidReclaimer.id("first_ship"))))));
    }

    private static MutableComponent line(String key, Object... args) {
        return Component.translatable("schematic.void_reclaimer.first_ship." + key, args).withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false));
    }
}
