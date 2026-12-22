package com.voidreclaimer.body.runner;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.simibubi.create.content.logistics.filter.FilterItem;
import com.simibubi.create.content.logistics.filter.FilterItemStack;
import java.util.function.Predicate;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * The two filters of a Runner ({@code runner_filters}). One of Create's filter items is the real item, taken from the hand and given back;
 * any other stack here is a picture of an item, which nothing gives back (the rule a Storage Label's slot goes by). An empty filter lets
 * nothing through. Read strictly: a pack with a filter from a mod that has gone is kept whole as saved (extensibility rule 9).
 *
 * @param bring    what the bot fetches from the storage
 * @param sendHome what it takes there
 */
public record RunnerFilters(ItemStack bring, ItemStack sendHome) {
    public static final RunnerFilters NONE = new RunnerFilters(ItemStack.EMPTY, ItemStack.EMPTY);
    /** The slots, in the menu's order. */
    public static final int BRING = 0;
    public static final int SEND_HOME = 1;
    public static final int SLOTS = 2;

    public static final Codec<RunnerFilters> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("bring", ItemStack.EMPTY).forGetter(RunnerFilters::bring),
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("send_home", ItemStack.EMPTY).forGetter(RunnerFilters::sendHome)
    ).apply(instance, RunnerFilters::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, RunnerFilters> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC, RunnerFilters::bring, ItemStack.OPTIONAL_STREAM_CODEC, RunnerFilters::sendHome, RunnerFilters::new);

    /** One of each at most: a filter is never more than one item. */
    public RunnerFilters {
        bring = bring.copyWithCount(1);
        sendHome = sendHome.copyWithCount(1);
    }

    /** The filter in {@code slot}, a copy. */
    public ItemStack in(int slot) {
        return (slot == BRING ? bring : sendHome).copy();
    }

    public RunnerFilters with(int slot, ItemStack filter) {
        return slot == BRING ? new RunnerFilters(filter, sendHome) : new RunnerFilters(bring, filter);
    }

    public boolean isEmpty() {
        return bring.isEmpty() && sendHome.isEmpty();
    }

    /** Whether {@code stack} in a slot is a real item, one of Create's filters, and not a picture of one. */
    public static boolean isFilterItem(ItemStack stack) {
        return stack.getItem() instanceof FilterItem;
    }

    /** What {@code filter} lets through, by Create's own test: a plain one the same item whatever its data, and an empty one nothing. */
    public static Predicate<ItemStack> test(Level level, ItemStack filter) {
        if (filter.isEmpty()) {
            return stack -> false;
        }
        FilterItemStack made = FilterItemStack.of(filter.copy());
        return stack -> !stack.isEmpty() && made.test(level, stack);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof RunnerFilters filters && ItemStack.matches(bring, filters.bring) && ItemStack.matches(sendHome, filters.sendHome);
    }

    @Override
    public int hashCode() {
        return 31 * ItemStack.hashItemAndComponents(bring) + ItemStack.hashItemAndComponents(sendHome);
    }
}
