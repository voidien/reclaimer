package com.voidreclaimer.control;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import org.junit.jupiter.api.Test;

/**
 * Whether a block entity's save keeps its id both ways ({@link BlockIdentity#keeps}): written under the attachments and read back by a
 * fresh block entity's load. One whose load skips {@code super} writes the id and loses it, and is refused (the {@code block-identity} review).
 */
class BlockIdentityTest {
    private static final UUID ID = new UUID(7L, 9L);

    private static CompoundTag saved(boolean withId) {
        CompoundTag attachments = new CompoundTag();
        if (withId) {
            attachments.put("void_reclaimer:block_id", StringTag.valueOf(ID.toString()));
        }
        CompoundTag tag = new CompoundTag();
        tag.put("neoforge:attachments", attachments);
        return tag;
    }

    @Test
    void aSaveThatWritesTheIdAndALoadThatReadsItBackKeepsIt() {
        assertTrue(BlockIdentity.keeps(saved(true), ID, tag -> Optional.of(ID)));
    }

    @Test
    void aLoadThatSkipsTheAttachmentsIsRefusedThoughTheSaveWroteTheId() {
        assertFalse(BlockIdentity.keeps(saved(true), ID, tag -> Optional.empty()));
        assertFalse(BlockIdentity.keeps(saved(true), ID, tag -> Optional.of(new UUID(1L, 1L))));
    }

    @Test
    void aSaveWithoutTheIdIsRefusedWhateverTheLoadSays() {
        assertFalse(BlockIdentity.keeps(saved(false), ID, tag -> Optional.of(ID)));
    }

    @Test
    void aLoadThatCannotBeTriedTrustsTheSave() {
        // Another mod's load that wants a level throws off it; a type that makes no fresh block entity gives null.
        assertTrue(BlockIdentity.keeps(saved(true), ID, tag -> {
            throw new IllegalStateException("no level");
        }));
        assertTrue(BlockIdentity.keeps(saved(true), ID, tag -> null));
    }
}
