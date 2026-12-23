package com.voidreclaimer.datagen;

import com.voidreclaimer.VoidReclaimer;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.data.PackOutput;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.data.AdvancementProvider;
import net.neoforged.neoforge.data.event.GatherDataEvent;

@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class DataGenerators {
    private DataGenerators() {}

    @SubscribeEvent
    static void onGatherData(GatherDataEvent event) {
        DataGenerator generator = event.getGenerator();
        PackOutput output = generator.getPackOutput();
        generator.addProvider(event.includeClient(), new ModLangProvider(output));
        generator.addProvider(event.includeClient(), new ModSoundDefinitionsProvider(output, event.getExistingFileHelper()));
        generator.addProvider(event.includeClient(), new ModItemModelProvider(output, event.getExistingFileHelper()));
        generator.addProvider(event.includeClient(), new ModBlockStateProvider(output, event.getExistingFileHelper()));

        ModDatapackProvider datapack = generator.addProvider(event.includeServer(),
                new ModDatapackProvider(output, event.getLookupProvider()));
        CompletableFuture<HolderLookup.Provider> registries = datapack.getRegistryProvider();
        generator.addProvider(event.includeServer(), new ModRecipeProvider(output, registries));
        generator.addProvider(event.includeServer(), new ModCreateRecipeProvider(output));
        generator.addProvider(event.includeServer(), new ModDataMapProvider(output, registries));
        ModBlockTagsProvider blockTags = generator.addProvider(event.includeServer(),
                new ModBlockTagsProvider(output, registries, event.getExistingFileHelper()));
        generator.addProvider(event.includeServer(), new ModItemTagsProvider(output, registries, blockTags.contentsGetter(),
                event.getExistingFileHelper()));
        generator.addProvider(event.includeServer(), new ModShapeWeightProvider(output));
        generator.addProvider(event.includeServer(), new ModFluidTagsProvider(output, registries, event.getExistingFileHelper()));
        generator.addProvider(event.includeServer(), new ModEntityTypeTagsProvider(output, registries, event.getExistingFileHelper()));
        generator.addProvider(event.includeServer(), new ModDamageTypeTagsProvider(output, registries, event.getExistingFileHelper()));
        generator.addProvider(event.includeServer(), new ModMilestoneTagsProvider(output, registries, event.getExistingFileHelper()));
        generator.addProvider(event.includeServer(), new ModRelicTagsProvider(output, registries, event.getExistingFileHelper()));
        generator.addProvider(event.includeServer(), new AdvancementProvider(output, registries, event.getExistingFileHelper(),
                List.of(new ModAdvancementProvider())));
        generator.addProvider(event.includeServer(), new LootTableProvider(output, Set.of(),
                List.of(new LootTableProvider.SubProviderEntry(ModBlockLootProvider::new, LootContextParamSets.BLOCK),
                        new LootTableProvider.SubProviderEntry(ModTributeLootProvider::new, LootContextParamSets.EMPTY),
                        new LootTableProvider.SubProviderEntry(ModRewardLootProvider::new, LootContextParamSets.ADVANCEMENT_REWARD),
                        new LootTableProvider.SubProviderEntry(ModRelicLootProvider::new, LootContextParamSets.CHEST),
                        new LootTableProvider.SubProviderEntry(ModBlackHoleLootProvider::new, LootContextParamSets.CHEST)), registries));
    }
}
