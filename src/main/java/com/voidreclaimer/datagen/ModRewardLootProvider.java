package com.voidreclaimer.datagen;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllItems;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blueprint.PackSchematics;
import com.voidreclaimer.blueprint.SetPackSchematic;
import com.voidreclaimer.replicator.Milestones;
import java.util.List;
import java.util.Optional;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.data.loot.LootTableSubProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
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

    /** The same schematic as a recipe's result (first-ship-copy): what {@code SchematicItem.create} sets, less the size, which the game fills in as it is made. */
    static ItemStack firstShip() {
        ItemStack schematic = AllItems.SCHEMATIC.asStack();
        schematic.set(DataComponents.ITEM_NAME, Component.translatable("schematic.void_reclaimer.first_ship"));
        schematic.set(DataComponents.LORE, new ItemLore(List.of(line("what"), line("place", Component.translatable(PackSchematics.AIM_KEY)), line("print"))));
        schematic.set(AllDataComponents.SCHEMATIC_DEPLOYED, false);
        schematic.set(AllDataComponents.SCHEMATIC_OWNER, PackSchematics.owner(VoidReclaimer.id("first_ship")));
        schematic.set(AllDataComponents.SCHEMATIC_FILE, PackSchematics.file(VoidReclaimer.id("first_ship")));
        schematic.set(AllDataComponents.SCHEMATIC_ANCHOR, BlockPos.ZERO);
        schematic.set(AllDataComponents.SCHEMATIC_ROTATION, Rotation.NONE);
        schematic.set(AllDataComponents.SCHEMATIC_MIRROR, Mirror.NONE);
        return schematic;
    }

    private static MutableComponent line(String key, Object... args) {
        return Component.translatable("schematic.void_reclaimer.first_ship." + key, args).withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false));
    }
}
