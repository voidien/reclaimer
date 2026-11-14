package com.voidreclaimer.datagen;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.replicator.Milestones;
import java.util.concurrent.CompletableFuture;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.TagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

/** Tags of milestones, a datapack registry: which logs find a black hole when decoded. */
public final class ModMilestoneTagsProvider extends TagsProvider<Milestone> {
    public ModMilestoneTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries, @Nullable ExistingFileHelper helper) {
        super(output, VoidReclaimerRegistries.MILESTONE, registries, VoidReclaimer.MOD_ID, helper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        // Black holes Phase 3 PR 5: the third earlier mind's log marks the black hole it was set to watch.
        tag(ModTags.FINDS_BLACK_HOLE).add(Milestones.LOG_THE_WATCH);
    }
}
