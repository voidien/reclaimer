package com.voidreclaimer.fabricator;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModCodecs;
import net.minecraft.resources.ResourceLocation;

/**
 * A standing order of a Fabricator: keep {@code keep} of what {@code recipe} makes in the storage touching it, and queue a job whenever
 * there is less ({@link StockOrders}). The recipe is any the Fabricator runs, a crafting recipe or one of its own, named by id. An id no
 * recipe has any more (a pack changed) stays in the list and does nothing, and what can't be read is kept as saved (extensibility rule 9,
 * {@link ModCodecs#keepingUnread}).
 */
public record StockOrder(ResourceLocation recipe, int keep) {
    /** The most one order asks to keep: a bound for what a script or a save may say, well above what any storage holds. */
    public static final int MAX_KEEP = 1_000_000;

    public static final Codec<StockOrder> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ModCodecs.ID.fieldOf("recipe").forGetter(StockOrder::recipe),
            Codec.intRange(1, MAX_KEEP).fieldOf("keep").forGetter(StockOrder::keep)
    ).apply(instance, StockOrder::new));

    public StockOrder {
        if (keep < 1 || keep > MAX_KEEP) {
            throw new IllegalArgumentException("A stock order keeps 1 to " + MAX_KEEP + ", not " + keep);
        }
    }
}
