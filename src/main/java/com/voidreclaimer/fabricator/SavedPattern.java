package com.voidreclaimer.fabricator;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModCodecs;
import net.minecraft.resources.ResourceLocation;

/**
 * A pattern a Fabricator has saved (Fabricator step 3, the owner's answer of 2026-11-14: "Trees use saved patterns only", many, kept on
 * the block, with a Patterns tab in its screen): a recipe it runs, named by id, that a whole tree of crafts may be planned from. Saving
 * one makes nothing by itself. Like a {@link StockOrder} it is saved with the block, never an item: not dropped, spent or reached by
 * pipes. An id no recipe has any more (a pack changed) stays in the list and does nothing, and what can't be read is kept as saved
 * (extensibility rule 9, {@link ModCodecs#keepingUnread}).
 *
 * <p>A record of one field, so a later field (which of an ingredient's alternatives to prefer, say) can join it without a new format.
 */
public record SavedPattern(ResourceLocation recipe) {
    public static final Codec<SavedPattern> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ModCodecs.ID.fieldOf("recipe").forGetter(SavedPattern::recipe)
    ).apply(instance, SavedPattern::new));
}
