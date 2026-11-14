package com.voidreclaimer.fabricator;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.registry.ModCodecs;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** {@link SavedPattern}: what a Fabricator saves of its patterns, and that one that can't be read is kept as saved (rule 9). */
class SavedPatternTest {
    private static final Codec<ModCodecs.Kept<SavedPattern>> LIST = ModCodecs.keepingUnread(SavedPattern.CODEC, "a Fabricator pattern");

    private static ResourceLocation vanilla(String path) {
        return ResourceLocation.fromNamespaceAndPath("minecraft", path);
    }

    @Test
    void aPatternRoundTripsWithItsFullId() {
        SavedPattern pattern = new SavedPattern(vanilla("stick"));
        Tag saved = SavedPattern.CODEC.encodeStart(NbtOps.INSTANCE, pattern).getOrThrow();
        assertEquals("minecraft:stick", ((CompoundTag) saved).getString("recipe"), "written with its full id");
        assertEquals(pattern, SavedPattern.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow());
    }

    @Test
    void aBareRecipeIdIsOurNamespace() {
        SavedPattern read = SavedPattern.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"recipe\": \"fabricator/motor\"}")).getOrThrow();
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "fabricator/motor"), read.recipe());
    }

    @Test
    void aPatternWithABrokenOrMissingIdIsKeptAsSavedAndWrittenBackAfterTheRest() {
        var saved = JsonParser.parseString("""
                [{"recipe": "minecraft:stick"},
                 {"recipe": "Not An Id!"},
                 {"recipe": {"deep": 1}},
                 {"colour": "red"},
                 {"recipe": "minecraft:chest"}]""");
        ModCodecs.Kept<SavedPattern> kept = LIST.parse(JsonOps.INSTANCE, saved).getOrThrow();
        assertEquals(List.of(new SavedPattern(vanilla("stick")), new SavedPattern(vanilla("chest"))), kept.read());
        assertEquals(3, kept.unread().size(), "none of the three is dropped");
        ListTag again = (ListTag) LIST.encodeStart(NbtOps.INSTANCE, kept).getOrThrow();
        assertEquals(5, again.size());
        assertEquals("Not An Id!", again.getCompound(2).getString("recipe"), "the broken ones come back as they were saved, after the two read");
        assertEquals("red", again.getCompound(4).getString("colour"));
        assertEquals(kept, LIST.parse(NbtOps.INSTANCE, again).getOrThrow(), "and read the same again");
    }

    @Test
    void anIdNoRecipeHasIsStillAPatternSoAPackThatBringsItBackFindsItThere() {
        var kept = LIST.parse(JsonOps.INSTANCE, JsonParser.parseString("[{\"recipe\": \"gone_mod:thing\"}]")).getOrThrow();
        assertEquals(List.of(new SavedPattern(ResourceLocation.fromNamespaceAndPath("gone_mod", "thing"))), kept.read());
        assertEquals(0, kept.unread().size());
    }
}
