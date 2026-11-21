package com.voidreclaimer.registry;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * A plain item that says what it is for: a gray line under its name, the lang key {@code item.void_reclaimer.<name>.tooltip}, shown only
 * when the language has it. The materials of {@link ModMaterials} are these; the parts and modules ({@code SectionItem},
 * {@code ModuleItem}) and the Scrap use {@link #describe} for the same line.
 */
public class DescribedItem extends Item {
    public DescribedItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        describe(this, tooltip);
    }

    /** Adds {@code item}'s description line to {@code tooltip}, if its language has one. */
    public static void describe(Item item, List<Component> tooltip) {
        line(item.getDescriptionId(), key -> Language.getInstance().has(key)).ifPresent(tooltip::add);
    }

    /** The lang key of an item's description, from its {@code getDescriptionId()}. */
    static String key(String descriptionId) {
        return descriptionId + ".tooltip";
    }

    /** The gray description line of the item named {@code descriptionId}, if {@code has} says the language holds its key. */
    static Optional<Component> line(String descriptionId, Predicate<String> has) {
        String key = key(descriptionId);
        return has.test(key) ? Optional.of(Component.translatable(key).withStyle(ChatFormatting.GRAY)) : Optional.empty();
    }
}
