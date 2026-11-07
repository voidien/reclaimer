package com.voidreclaimer.replicator;

import com.voidreclaimer.dust.DustData;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Why an unlocked design can't be queued, as the Replicator's detail box says it (docs/design/ui.md, "Why not"): the first of the queue
 * being full, a price bigger than the body can hold, dust short, then an item short. Pure.
 */
public final class WhyNot {
    /** Dust amounts are floats; a hair under the price still pays it, as {@link DustCost#canAfford} has it. */
    private static final float SLACK = 1.0E-4f;

    private WhyNot() {}

    /** An item the job takes and how many more of it the player needs. */
    public record ItemShort(Component name, int missing) {}

    /**
     * The reason, or empty when the design can be queued. {@code kinds} is the dust kinds in the order the price shows them, {@code
     * capacity} how much of each kind the body holds, {@code items} the job's items the player is short of.
     */
    public static Optional<Component> of(boolean queueFull, DustCost cost, List<ResourceLocation> kinds, DustData dust, float capacity,
            Function<ResourceLocation, Component> kindName, List<ItemShort> items) {
        if (queueFull) {
            return Optional.of(Component.translatable("replicator.void_reclaimer.why.queue_full"));
        }
        for (ResourceLocation kind : kinds) {
            float price = cost.get(kind);
            if (price > capacity + SLACK) {
                return Optional.of(Component.translatable("replicator.void_reclaimer.why.storage", Mth.ceil(price), kindName.apply(kind), Mth.floor(capacity)));
            }
        }
        for (ResourceLocation kind : kinds) {
            float price = cost.get(kind);
            float held = dust.get(kind);
            if (held + SLACK < price) {
                return Optional.of(Component.translatable("replicator.void_reclaimer.why.dust", Mth.ceil(price - held), kindName.apply(kind)));
            }
        }
        for (ItemShort item : items) {
            if (item.missing() > 0) {
                return Optional.of(Component.translatable("replicator.void_reclaimer.why.items", item.missing(), item.name()));
            }
        }
        return Optional.empty();
    }
}
