package com.voidreclaimer.replicator;

import com.voidreclaimer.dust.DustData;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Why an unlocked design can't be queued, as the Replicator's detail box says it (docs/design/ui.md, "Why not"): the first of the queue
 * being full, a price bigger than the body can hold, dust short (every kind that is, in one line), then an item short. Pure.
 */
public final class WhyNot {
    /** Dust amounts are floats; a hair under the price still pays it, as {@link DustCost#canAfford} has it. */
    private static final float SLACK = 1.0E-4f;

    private WhyNot() {}

    /** A kind of dust the price asks more of than is held, and how much more, rounded up. */
    public record DustShort(ResourceLocation kind, int missing) {}

    /** Every kind the reserve is short of for this price, in the order the price shows them: the line names them all, not the first. */
    public static List<DustShort> shortOf(DustCost cost, List<ResourceLocation> kinds, DustData dust) {
        List<DustShort> shortOf = new ArrayList<>();
        for (ResourceLocation kind : kinds) {
            float price = cost.get(kind);
            float held = dust.get(kind);
            if (held + SLACK < price) {
                shortOf.add(new DustShort(kind, Mth.ceil(price - held)));
            }
        }
        return shortOf;
    }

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
        List<DustShort> shortOf = shortOf(cost, kinds, dust);
        if (shortOf.size() == 1) {
            DustShort only = shortOf.get(0);
            return Optional.of(Component.translatable("replicator.void_reclaimer.why.dust", only.missing(), kindName.apply(only.kind())));
        }
        if (!shortOf.isEmpty()) {
            List<Component> parts = new ArrayList<>();
            for (DustShort one : shortOf) {
                parts.add(Component.translatable("replicator.void_reclaimer.why.dust_part", one.missing(), kindName.apply(one.kind())));
            }
            return Optional.of(Component.translatable("replicator.void_reclaimer.why.dusts", ComponentUtils.formatList(parts, Component.literal(", "))));
        }
        for (ItemShort item : items) {
            if (item.missing() > 0) {
                return Optional.of(Component.translatable("replicator.void_reclaimer.why.items", item.missing(), item.name()));
            }
        }
        return Optional.empty();
    }
}
