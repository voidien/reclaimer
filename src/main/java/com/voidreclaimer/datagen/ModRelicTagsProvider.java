package com.voidreclaimer.datagen;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.relic.RelicDesign;
import com.voidreclaimer.registry.ModTags;
import java.util.concurrent.CompletableFuture;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

/** Tags of relic designs, a datapack registry: which wrecks turn to face the nearest black hole. */
public final class ModRelicTagsProvider extends TagsProvider<RelicDesign> {
    public ModRelicTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries, @Nullable ExistingFileHelper helper) {
        super(output, VoidReclaimerRegistries.RELIC, registries, VoidReclaimer.MOD_ID, helper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        // relic-stories-minds: the watch post holds its bearing on the dark place it was set to watch.
        // swarm-derelicts: what a worn satellite of the AI's own swarm comes down as; never in a relic region.
        tag(ModTags.DERELICTS).add(ResourceKey.create(VoidReclaimerRegistries.RELIC, VoidReclaimer.id("derelict_satellite")));
        tag(ModTags.FACES_BLACK_HOLE).add(ResourceKey.create(VoidReclaimerRegistries.RELIC, VoidReclaimer.id("watch_post")));
    }
}
