package com.voidreclaimer.compat.cc;

import com.voidreclaimer.relic.ArchiveDisk;
import dan200.computercraft.api.filesystem.Mount;
import dan200.computercraft.api.media.IMedia;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/**
 * A data core or a log shard as a CC disk (the CC track's item 5): a disk drive takes it, and a computer reads the logs the world has decoded of its
 * kind as text files under the drive's mount ({@link ArchiveDisk}). Read-only, and it has no label of its own to set. The files are as the archive
 * stood when the disk went into the drive: take it out and put it back to see a log decoded since.
 */
final class ArchiveMedia implements IMedia {
    static final ArchiveMedia INSTANCE = new ArchiveMedia();

    private ArchiveMedia() {}

    @Nullable
    @Override
    public String getLabel(HolderLookup.Provider registries, ItemStack stack) {
        return stack.getHoverName().getString();
    }

    @Nullable
    @Override
    public Mount createDataMount(ItemStack stack, ServerLevel level) {
        return new TextMount(ArchiveDisk.files(level, stack));
    }
}
